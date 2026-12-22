"""Exercise SQLite rollback on disposable files. Never takes a database path."""
import argparse
from contextlib import closing
from multiprocessing import get_context
import os
from pathlib import Path
import sqlite3
import tempfile

from check_chat_schema import SCHEMA, migration_sql, shape


UPGRADE = "BEGIN IMMEDIATE;\n" + migration_sql(1, 3) + "\nPRAGMA user_version=3;"
INTERRUPTED = 27


def crash_before_commit(path):
    # Only the test child exits. A small cache forces dirty pages out to the file.
    db = sqlite3.connect(path)
    db.execute("PRAGMA cache_size=12")
    db.executescript(UPGRADE)
    if not db.in_transaction:
        raise RuntimeError("The test did not interrupt a transaction")
    os._exit(INTERRUPTED)


def seed(path, rows):
    original = (SCHEMA / "databases/1.db").as_uri() + "?mode=ro"
    with closing(sqlite3.connect(original, uri=True)) as src, closing(sqlite3.connect(path)) as db:
        src.backup(db)
        db.execute("INSERT INTO ChannelFolderEntity(id,name) VALUES ('f','test')")
        db.execute("INSERT INTO ChannelFolderMapping VALUES ('offline', 'f', 5)")
        db.execute("INSERT INTO MentionEntity VALUES ('m', 'offline', 'audit', 'Audit', NULL, 'offline', 42, 1)")
        db.executemany(
            """INSERT INTO MessageEntity(id,channelId,channelName,userId,username,displayName,message,timestamp)
               VALUES (?,?,?,?,?,?,?,?)""",
            ((str(i), str(i % 7), 'room' + str(i % 7), str(i % 103), 'demo', 'Demo',
              'offline ' + str(i), 1700000000000 + i // 4) for i in range(rows)),
        )
        db.commit()
        return shape(db)


def check(path, backup, rows, version, expected):
    with closing(sqlite3.connect(path)) as db:
        assert db.execute("PRAGMA user_version").fetchone() == (version,)
        assert db.execute("PRAGMA integrity_check").fetchall() == [("ok",)]
        if version == 3:
            assert db.execute("PRAGMA foreign_key_check").fetchall() == []
        assert shape(db) == expected
        assert db.execute("SELECT COUNT(*) FROM MessageEntity").fetchone() == (rows,)
        db.execute("ATTACH DATABASE ? AS original", (str(backup),))
        for table in ("MessageEntity", "ChannelFolderEntity", "ChannelFolderMapping", "MentionEntity"):
            for left, right in (("original", "main"), ("main", "original")):
                # Compare values and keys in both directions. Only constant identifiers above.
                mismatch = db.execute(
                    f"SELECT * FROM {left}.{table} EXCEPT SELECT * FROM {right}.{table} LIMIT 1"
                ).fetchone()
                assert mismatch is None, table


def verify_recovery(rows):
    with tempfile.TemporaryDirectory(prefix="chatone-rollback-") as directory:
        path, backup = (Path(directory) / name for name in ("work.db", "original.db"))
        legacy = seed(path, rows)
        with closing(sqlite3.connect(path)) as db, closing(sqlite3.connect(backup)) as copy:
            db.backup(copy)
            pages = db.execute("PRAGMA page_count").fetchone()[0]
            db.execute(f"PRAGMA max_page_count={pages}")
            try:
                db.executescript(UPGRADE)
            except sqlite3.Error as error:
                if error.sqlite_errorcode != sqlite3.SQLITE_FULL:
                    raise
                db.rollback()
            else:
                raise AssertionError("Page limit did not trigger SQLITE_FULL")
        check(path, backup, rows, 1, legacy)
        print(f"rows={rows} SQLITE_FULL rollback OK")
        child = get_context("spawn").Process(target=crash_before_commit, args=(path,))
        child.start()
        child.join()
        assert child.exitcode == INTERRUPTED, child.exitcode
        check(path, backup, rows, 1, legacy)
        print(f"rows={rows} process exit before commit rollback OK")
        with closing(sqlite3.connect(path)) as db:
            db.executescript(UPGRADE + "\nCOMMIT;")
            current = shape(db)
        check(path, backup, rows, 3, current)
        with closing(sqlite3.connect(backup)) as src, closing(sqlite3.connect(path)) as db:
            src.backup(db)
        check(path, backup, rows, 1, legacy)
        with closing(sqlite3.connect(path)) as db:
            db.executescript(UPGRADE + "\nCOMMIT;")
        check(path, backup, rows, 3, current)
        print(f"rows={rows} reopen, restore, upgrade and bidirectional row comparison OK")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--rows", type=int, default=5_000, choices=[5_000, 100_000, 1_000_000])
    verify_recovery(parser.parse_args().rows)
