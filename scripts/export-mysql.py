"""Copy the SQLite database (prisma/dev.db) into a .sql file that MySQL Workbench can run.

    python scripts/export-mysql.py                       -> prisma/mysql-export.sql
    python scripts/export-mysql.py other.db out.sql

Running the file in MySQL creates (or replaces) the database `solo_grinding` with every table and row.
It is a one-way snapshot for looking at the data: the app keeps using dev.db, so run this again to refresh.

- DATETIME values: Prisma stores them as milliseconds since 1970 (UTC); they are written as UTC date-times.
- Session rows (login tokens) are left out; the table itself is created empty.
"""
import datetime
import sqlite3
import sys

SRC = sys.argv[1] if len(sys.argv) > 1 else "prisma/dev.db"
OUT = sys.argv[2] if len(sys.argv) > 2 else "prisma/mysql-export.sql"
DB_NAME = "solo_grinding"
SKIP_ROWS = {"Session"}


def q(name):
    return "`" + name.replace("`", "``") + "`"


def sql_string(value):
    escaped = value.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n").replace("\r", "\\r").replace("\0", "\\0")
    return "'" + escaped + "'"


def to_datetime(value):
    if isinstance(value, (int, float)):
        moment = datetime.datetime.fromtimestamp(value / 1000, tz=datetime.timezone.utc)
        return moment.strftime("%Y-%m-%d %H:%M:%S.") + f"{moment.microsecond // 1000:03d}"
    text = str(value).replace("T", " ").rstrip("Z")
    return text[:23]


def column_type(sqlite_type, max_len, keyed, has_default):
    t = sqlite_type.upper()
    if t.startswith("INT"):
        return "INT"
    if t in ("REAL", "FLOAT", "DOUBLE"):
        return "DOUBLE"
    if t == "BOOLEAN":
        return "TINYINT(1)"
    if t == "DATETIME":
        return "DATETIME(3)"
    # TEXT: keys and defaults need VARCHAR in MySQL; long values stay TEXT
    if keyed:
        return "VARCHAR(191)"
    if has_default or (max_len or 0) <= 255:
        return "VARCHAR(255)"
    return "TEXT"


def default_clause(default, mysql_type):
    if default is None:
        return ""
    d = default.strip()
    if d.upper() == "CURRENT_TIMESTAMP":
        return " DEFAULT CURRENT_TIMESTAMP(3)"
    if d.lower() in ("true", "false"):
        return " DEFAULT " + ("1" if d.lower() == "true" else "0")
    return " DEFAULT " + d  # numbers and 'quoted strings' are the same in both


def main():
    db = sqlite3.connect(SRC)
    tables = [r[0] for r in db.execute(
        "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY rowid")]
    out = [
        "-- Solo Grinding: copy of " + SRC + " made by scripts/export-mysql.py on "
        + datetime.datetime.now().strftime("%Y-%m-%d %H:%M"),
        "-- Times are UTC. Run the whole file in MySQL Workbench (lightning button).",
        f"DROP DATABASE IF EXISTS {q(DB_NAME)};",
        f"CREATE DATABASE {q(DB_NAME)} CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;",
        f"USE {q(DB_NAME)};",
        "SET FOREIGN_KEY_CHECKS = 0;",
        "",
    ]
    for table in tables:
        cols = list(db.execute(f'PRAGMA table_info("{table}")'))  # cid, name, type, notnull, default, pk
        fks = list(db.execute(f'PRAGMA foreign_key_list("{table}")'))  # id, seq, table, from, to, on_update, on_delete
        indexes = []
        for _, name, unique, origin, _ in db.execute(f'PRAGMA index_list("{table}")'):
            if origin == "c":  # made with CREATE INDEX (pk / unique-constraint ones are handled by the PK)
                idx_cols = [r[2] for r in db.execute(f'PRAGMA index_info("{name}")')]
                indexes.append((name, unique, idx_cols))
        keyed = {c[1] for c in cols if c[5]} | {fk[3] for fk in fks} | {c for _, _, ic in indexes for c in ic}
        pk_cols = [c[1] for c in sorted(cols, key=lambda c: c[5]) if c[5]]
        autoinc = len(pk_cols) == 1 and cols[[c[1] for c in cols].index(pk_cols[0])][2].upper() == "INTEGER"

        lines = []
        types = {}
        for _, name, ctype, notnull, default, pk in cols:
            max_len = db.execute(f'SELECT MAX(LENGTH("{name}")) FROM "{table}"').fetchone()[0]
            mtype = column_type(ctype, max_len, name in keyed, default is not None)
            types[name] = ctype.upper()
            line = f"  {q(name)} {mtype}" + (" NOT NULL" if notnull or pk else " NULL")
            line += " AUTO_INCREMENT" if autoinc and pk else default_clause(default, mtype)
            lines.append(line)
        lines.append("  PRIMARY KEY (" + ", ".join(q(c) for c in pk_cols) + ")")
        for name, unique, idx_cols in indexes:
            lines.append(f"  {'UNIQUE ' if unique else ''}KEY {q(name)} (" + ", ".join(q(c) for c in idx_cols) + ")")
        for fk_id in sorted({fk[0] for fk in fks}):
            parts = [fk for fk in fks if fk[0] == fk_id]
            ref = parts[0][2]
            lines.append(
                f"  CONSTRAINT {q(table + '_' + parts[0][3] + '_fkey')} FOREIGN KEY ("
                + ", ".join(q(p[3]) for p in parts) + f") REFERENCES {q(ref)} ("
                + ", ".join(q(p[4]) for p in parts) + f") ON DELETE {parts[0][6]} ON UPDATE {parts[0][5]}")
        out.append(f"CREATE TABLE {q(table)} (\n" + ",\n".join(lines) + "\n) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;")

        if table not in SKIP_ROWS:
            names = [c[1] for c in cols]
            rows = list(db.execute(f'SELECT * FROM "{table}"'))
            for start in range(0, len(rows), 200):
                values = []
                for row in rows[start:start + 200]:
                    cells = []
                    for name, v in zip(names, row):
                        if v is None:
                            cells.append("NULL")
                        elif types[name] == "DATETIME":
                            cells.append(sql_string(to_datetime(v)))
                        elif isinstance(v, (int, float)):
                            cells.append(repr(v))
                        elif isinstance(v, bytes):
                            cells.append("0x" + v.hex() if v else "''")
                        else:
                            cells.append(sql_string(v))
                    values.append("(" + ", ".join(cells) + ")")
                out.append(f"INSERT INTO {q(table)} (" + ", ".join(q(n) for n in names) + ") VALUES\n"
                           + ",\n".join(values) + ";")
            print(f"{table}: {len(rows)} rows")
        out.append("")

    out.append("SET FOREIGN_KEY_CHECKS = 1;")
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out) + "\n")
    print("Wrote", OUT)


if __name__ == "__main__":
    main()
