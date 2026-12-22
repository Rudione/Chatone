"""Compare Chatone message indexes using synthetic, disposable SQLite files only."""
import argparse
from contextlib import closing
import json
import math
import sqlite3
import statistics
import tempfile
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SQL = ROOT / "composeApp/src/commonMain/sqldelight"
V1 = SQL / "databases/1.db"
SOURCE = (SQL / "io/rudione/chatone/data/local/Message.sq").read_text(encoding="utf-8")


def statement(name):
    return SOURCE.split(name + ":", 1)[1].split(";", 1)[0].strip()


def measure_room_lookup(sizes, repeats):
    """Compare two v3 lookups for the same late batch, without I/O or insertion timings."""
    ids_sql = "(" + ",".join("?" * 64) + ")"
    scan = ("SELECT id, lower(channelName) AS login FROM MessageEntity WHERE id IN " + ids_sql +
            " AND channelId <> '' AND channelId NOT GLOB 'tab:*'")
    seek = statement("nextStoredRoom")
    select = statement("resolvedMessages").replace(":ids", ids_sql)

    def lookup(db, ids):
        rooms = []
        key = ""
        while row := db.execute(seek, {"previous": key}).fetchone():
            key = row[0]
            if not key.startswith("tab:"):
                rooms.append(key)
        assert len(rooms) == 7
        query = select.replace(":rooms", "(" + ",".join("?" * len(rooms)) + ")")
        return db.execute(query, (*rooms, *ids)).fetchall()

    with closing(sqlite3.connect(":memory:")) as db:
        db.executescript(SOURCE.split("insertMessage:", 1)[0])
        last = 0
        for size in sorted(set(sizes)):
            with db:
                db.executemany(
                    "INSERT INTO MessageEntity(id,channelId,channelName,userId,username,displayName,message,timestamp) "
                    "VALUES(?,?,?,'1','u','U','offline',1)",
                    ((str(i), str(i % 7), 'demo' + str(i % 7)) for i in range(last + 1, size + 1)))
            last = size
            batch = tuple(str(size - i) for i in range(64))
            expected = sorted(db.execute(scan, batch).fetchall())
            assert len(expected) == 64 and expected == sorted(lookup(db, batch))
            samples = {"scan": [], "seek": []}
            for n in range(repeats + 2):
                for name in (("scan", "seek") if n % 2 else ("seek", "scan")):
                    start = time.perf_counter_ns()
                    result = db.execute(scan, batch).fetchall() if name == "scan" else lookup(db, batch)
                    elapsed = time.perf_counter_ns() - start
                    assert sorted(result) == expected
                    if n >= 2:
                        samples[name].append(elapsed / 1e6)
            yield dict(rows=size, rooms=7, batch=64, repeats=repeats,
                       median_ms={k: round(statistics.median(v), 3) for k, v in samples.items()})


def measure(size, variant):
    with tempfile.TemporaryDirectory(prefix="chatone-bench-") as folder:
        path = Path(folder) / "bench.db"
        db = sqlite3.connect(path)
        try:
            if variant in ("current", "v2_candidate"):
                db.executescript(SOURCE.split("insertMessage:", 1)[0])
                if variant == "v2_candidate":
                    db.execute("DROP INDEX idx_message_channel_user")
                    db.execute("CREATE INDEX idx_message_channel_user_time ON MessageEntity(channelId,userId,timestamp DESC)")
            else:
                with sqlite3.connect(V1.as_uri() + "?mode=ro", uri=True) as original:
                    ddl = original.execute(
                        "SELECT sql FROM sqlite_master WHERE name='MessageEntity'"
                    ).fetchone()[0]
                original.close()
                db.execute(ddl)
                if variant == "base":
                    db.execute("CREATE INDEX idx_message_channel_user ON MessageEntity(channelId,userId)")
                elif variant == "candidate":
                    db.execute("CREATE INDEX idx_message_channel_user_time ON MessageEntity(channelId,userId,timestamp DESC)")
            db.execute("CREATE INDEX IF NOT EXISTS idx_message_channel_time ON MessageEntity(channelId,timestamp)")
            db.execute("PRAGMA journal_mode=WAL")
            db.execute("PRAGMA synchronous=NORMAL")
            insert = statement("insertMessage")
            select = statement("getMessagesByChannelAndUser")
            start = time.perf_counter()
            cpu = time.process_time()
            for offset in range(0, size, 64):
                batch = [(str(i), "42", "alice", str(i % 200), "user", "User", "hello " * 8,
                          1_700_000_000_000 + i, None, "[]", "[]", 0, 0, 0, 0, 0, 0, "[]")
                         for i in range(offset, min(offset + 64, size))]
                with db:
                    db.executemany(insert, batch)
            seconds = time.perf_counter() - start
            cpu_seconds = time.process_time() - cpu
            assert db.execute("SELECT COUNT(*) FROM MessageEntity").fetchone()[0] == size
            db.execute("ANALYZE")
            db.execute("PRAGMA wal_checkpoint(TRUNCATE)").fetchall()
            plan = [r[3] for r in db.execute("EXPLAIN QUERY PLAN " + select, ("42", "1", 500))]
            ms = []
            for i in range(220):
                params = ("42", str(i % 200), 500)
                start = time.perf_counter_ns()
                rows = db.execute(select, params).fetchall()
                elapsed = (time.perf_counter_ns() - start) / 1e6
                assert len(rows) == min(500, size // 200)
                assert rows[0][0] == str(size - 200 + i % 200)
                if i >= 20:
                    ms.append(elapsed)
            return dict(sqlite=sqlite3.sqlite_version, variant=variant, rows=size,
                        rows_s=round(size / seconds), cpu_s=round(cpu_seconds, 3),
                        bytes=path.stat().st_size, median_ms=round(statistics.median(ms), 3),
                        p95_ms=round(sorted(ms)[math.ceil(.95 * len(ms)) - 1], 3), plan=plan)
        finally:
            db.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--rows", nargs="+", type=int, default=[100_000],
                        choices=[5_000, 50_000, 100_000, 1_000_000])
    parser.add_argument("--variants", nargs="+", choices=["base", "candidate", "current", "v2_candidate"],
                        default=["base", "current", "v2_candidate"])
    parser.add_argument("--runs", type=int, default=3)
    parser.add_argument("--room-lookup", action="store_true", help="Compare scan vs indexed lookup in memory")
    args = parser.parse_args()
    if args.runs < 1:
        parser.error("--runs must be positive")
    if args.room_lookup:
        for report in measure_room_lookup(args.rows, args.runs):
            print(json.dumps(report), flush=True)
        raise SystemExit(0)
    for count in args.rows:
        for i in range(args.runs):
            for name in (args.variants if i % 2 == 0 else reversed(args.variants)):
                print(json.dumps(measure(count, name)), flush=True)
