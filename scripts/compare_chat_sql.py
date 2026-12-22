"""Replay the same inputs on Chatone 1.5.0 and the working tree, in memory only."""
from contextlib import closing
import json
import sqlite3
import subprocess

from check_chat_schema import LOCAL, SCHEMA, migration_sql

BASE = "f4d881e7e7863fa63690b4a4054f15307fceaa7c"
ROOT = SCHEMA.parents[3]


def source(table, current):
    path = LOCAL / (table + ".sq")
    if current:
        return path.read_text("utf-8")
    spec = BASE + ":" + path.relative_to(ROOT).as_posix()
    return subprocess.check_output(["git", "show", spec], cwd=ROOT, encoding="utf-8")


def statement(text, name):
    return text.split(name + ":", 1)[1].split(";", 1)[0].strip()


def compare(db, current):
    with closing(sqlite3.connect((SCHEMA / "databases/1.db").as_uri() + "?mode=ro", uri=True)) as fixture:
        fixture.backup(db)
    if current:
        db.executescript("BEGIN;\n" + migration_sql(1, 3) + "\nPRAGMA user_version=3;\nCOMMIT;")
    messages = source("Message", current)
    mentions = source("Mention", current)

    def add(room, key):
        db.execute(statement(messages, "insertMessage"),
                   (key, room, room, "7", "demo", "Demo", "offline", 1, None,
                    "[]", "[]", 0, 0, 0, 0, 0, 0, "[]"))

    add("42", "x")
    add("kick:42", "x")
    collisions = db.execute("SELECT COUNT(*) FROM MessageEntity").fetchone()[0]
    assert collisions == (2 if current else 1)
    db.execute("DELETE FROM MessageEntity")
    for channel in ("A", "B"):
        for i in range(1, 4):
            add(channel, channel + str(i))
    for _ in range(2):
        db.execute(statement(messages, "deleteOldMessages"),
                   {"channelId": "A", "keep": 2} if current else ("A", 2))
    remaining = db.execute("SELECT id FROM MessageEntity ORDER BY id").fetchall()
    keys = [r[0] for r in remaining]
    if current:
        assert keys == ["A2", "A3", "B1", "B2", "B3"]
    else:
        assert len(keys) == 2 and all(key.startswith("A") for key in keys)

    insert = statement(mentions, "insertMention")
    event = ("m", "alice", "demo", "Demo", None, "offline", 1, 0)
    db.execute(insert, event)
    db.execute(statement(mentions, "markAsRead"),
               {"channelLogin": "alice", "id": "m"} if current else ("m",))
    db.execute(insert, event)
    read = db.execute("SELECT isRead FROM MentionEntity").fetchone()[0]
    db.execute(insert, ("m", "kick:alice", *event[2:]))
    count = db.execute("SELECT COUNT(*) FROM MentionEntity").fetchone()[0]
    assert (read, count) == ((1, 2) if current else (0, 1))
    assert db.execute("PRAGMA integrity_check").fetchall() == [("ok",)]
    return dict(scenario="key_and_retention", variant="work" if current else "main",
                sqlite=sqlite3.sqlite_version, cross_platform_rows=collisions, retained=keys,
                read_after_replay=read, mentions=count)


if __name__ == "__main__":
    for work in (False, True):
        with closing(sqlite3.connect(":memory:")) as connection:
            print(json.dumps(compare(connection, work)))
