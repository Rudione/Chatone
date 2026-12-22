"""Compare empty SQLDelight DDL with an upgrade of disposable, synthetic data."""
from pathlib import Path
import re
import sqlite3

SCHEMA = Path(__file__).resolve().parents[1] / "composeApp/src/commonMain/sqldelight"
LOCAL = SCHEMA / "io/rudione/chatone/data/local"


def shape(db):
    result = {}
    for table, in db.execute("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name"):
        columns = db.execute("SELECT name,type,\"notnull\",dflt_value,pk FROM pragma_table_info(?)", (table,)).fetchall()
        fks = db.execute("SELECT * FROM pragma_foreign_key_list(?)", (table,)).fetchall()
        indexes = db.execute(
            "SELECT name,sql FROM sqlite_master WHERE type='index' AND tbl_name=? AND sql IS NOT NULL ORDER BY name",
            (table,)
        ).fetchall()
        result[table] = (columns, fks, [(name, re.sub(r'\s+', '', sql)) for name, sql in indexes])
    return result


def migration_sql(from_version, to_version):
    return "\n".join((LOCAL / f"{version}.sqm").read_text("utf-8")
                     for version in range(from_version, to_version))


def verify():
    compare_upgrade(1)
    return compare_upgrade(2)


def check_room_lookups(db):
    source = (LOCAL / "Message.sq").read_text("utf-8")
    for label, params in (("nextStoredRoom", ("",)), ("resolvedMessages", ("42", "m"))):
        query = source.split(label + ":", 1)[1].split(";", 1)[0].strip()
        query = query.replace(":previous", "?").replace(":rooms", "(?)").replace(":ids", "(?)")
        plan = list(db.execute("EXPLAIN QUERY PLAN " + query, params))
        assert any("SEARCH MessageEntity" in row[3] for row in plan), (label, plan)
        assert not any("SCAN MessageEntity" in row[3] for row in plan), (label, plan)


def compare_upgrade(version):
    fresh = sqlite3.connect(":memory:")
    upgraded = sqlite3.connect(":memory:")
    original = sqlite3.connect((SCHEMA / f"databases/{version}.db").as_uri() + "?mode=ro", uri=True)
    try:
        for path in sorted(LOCAL.glob("*.sq")):
            fresh.executescript(re.split(r"(?m)^\w+:", path.read_text("utf-8"), maxsplit=1)[0])
        original.backup(upgraded)
        old = shape(upgraded)
        assert upgraded.execute("PRAGMA user_version").fetchone() == (version,)
        # Every key and every value is checked, including the nullable fields.
        upgraded.execute("PRAGMA foreign_keys=OFF")
        expected = {}
        for table, (cols, _, _) in old.items():
            assert upgraded.execute(f'SELECT count(*) FROM "{table}"').fetchone() == (0,)
            values = tuple(i + 100 if typ == "INTEGER" else "demo-" + name
                           for i, (name, typ, *_) in enumerate(cols))
            if table == "ChannelFolderMapping":
                values = ("kick:alice", "demo-id", 2)
            upgraded.execute(f'INSERT INTO "{table}" VALUES ({",".join("?" for _ in cols)})', values)
            expected[table] = values
        upgraded.commit()
        upgraded.execute("PRAGMA foreign_keys=ON")
        upgraded.executescript("BEGIN;\n" + migration_sql(version, 3) + "\nPRAGMA user_version=3;\nCOMMIT;")
        current = shape(fresh)
        actual = shape(upgraded)
        assert set(actual) == set(current) == set(old)
        for table, values in expected.items():
            assert actual[table] == current[table], table
            assert upgraded.execute(f'SELECT * FROM "{table}"').fetchall() == [values], table
        assert upgraded.execute("PRAGMA integrity_check").fetchall() == [("ok",)]
        assert not upgraded.execute("PRAGMA foreign_key_check").fetchall()
        check_room_lookups(fresh)
        check_room_lookups(upgraded)
        print(f"SQLite {sqlite3.sqlite_version}: {len(current)} tables, "
              f"{sum(len(v[0]) for v in current.values())} columns, "
              f"{sum(len(v[2]) for v in current.values())} explicit indexes, "
              f"{sum(len(v[1]) for v in current.values())} FK. Upgrade from v{version} and fresh DDL match.")
        return current
    finally:
        original.close()
        upgraded.close()
        fresh.close()


if __name__ == "__main__":
    verify()
