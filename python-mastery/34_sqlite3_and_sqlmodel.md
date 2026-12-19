| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 33: Excel](33_excel_openpyxl_and_xlsxwriter.md) | [Module 35: ASGI Servers ➡️](35_asgi_servers_uvicorn_and_hypercorn.md) |
| :--- | :---: | ---: |

# 🗃️ Module 34: Embedded Databases & Type-Safe ORMs — `sqlite3` (WAL + FTS5) & `SQLModel`

### Detailed Plain-English Explanation

**What they are & what problem they solve:**
When a Python application needs to store structured data locally—such as user settings, cached records, or searchable documents—saving everything in plain `.json` or `.csv` files quickly breaks down: you have to rewrite the entire file on every tiny change, a crash mid-write can corrupt the file, and searching text requires scanning every record one by one.

* **`sqlite3`** (built directly into Python's standard library) is a **serverless, zero-setup relational database** that stores an entire SQL database in a single local file (or in memory). You do not need to install or run a separate database server like PostgreSQL or MySQL.
* **`SQLModel`** is a modern Python library (created by the author of FastAPI) that lets you define your database tables and your API data-validation rules using a **single Python class** with standard type hints, instead of writing duplicate classes for your database and your web API.

**Key Technical Terms Defined:**
* **Embedded Database & ACID Transactions:** An embedded database runs inside your own application process rather than as a separate network service. **ACID** guarantees that database writes are safe: either a change completes fully or rolls back cleanly on error, so a sudden crash will not leave your data half-written or corrupted.
* **WAL (Write-Ahead Logging):** A SQLite storage mode (`PRAGMA journal_mode=WAL`) that writes new changes to a separate append-only log file first instead of locking the whole database file. This allows multiple readers to query the database at the exact same time a writer is saving new rows.
* **FTS5 (Full-Text Search 5):** A built-in SQLite search engine extension that creates an **inverted index** (like a book's index mapping every word to the rows where it appears). Instead of slow `LIKE '%word%'` scans, FTS5 lets you run fast keyword searches, phrase matching, and relevance ranking (`BM25`).
* **ORM (Object-Relational Mapping) & `SQLModel`:** An ORM lets you work with database rows as regular Python objects instead of writing raw SQL strings everywhere. `SQLModel` combines **SQLAlchemy** (Python's industry-standard ORM) with **Pydantic** (Python's data validation library) so one class handles SQL tables, type checking, and JSON serialization together.

### For Java Developers

> **For Java Developers**: Think of **`sqlite3` (stdlib)** as **embedded H2 / SQLite via JDBC** (`Connection`, `PreparedStatement`, `ResultSet`) plus **embedded Apache Lucene** (via **FTS5**), and **`SQLModel`** as **Spring Data JPA + Jakarta Bean Validation (`@Entity` + `@Valid` DTOs unified into one class)** built directly on top of **SQLAlchemy 2.0** and **Pydantic v2**.

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without Libraries (Flat JSON/CSV + Linear Scan) vs With `sqlite3` / `SQLModel`](#2-without-libraries-vs-with-libraries)
3. [`sqlite3` Stdlib Deep Dive: WAL Mode, `row_factory`, Transactions & Parameterized Queries](#3-sqlite3-stdlib-deep-dive)
4. [SQLite FTS5 Full-Text Search Internals (`BM25`, `highlight`, Sync Triggers)](#4-sqlite-fts5-full-text-search-internals)
5. [`SQLModel` Deep Dive: Unifying SQLAlchemy 2.0 + Pydantic v2 & FastAPI Integration](#5-sqlmodel-deep-dive)
6. [Internals & Performance Comparison](#6-internals--performance-comparison)
7. [Final Real-Time Project: Embedded Local Metadata & FTS5 Search Store with FastAPI CRUD](#7-final-real-time-project)

---

## 1. Big-Picture Java-to-Python Mental Model

### Library Overview & Input/Output (I/O) Signatures

| Library | Role | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- |
| **`sqlite3`** (stdlib) | Zero-dependency embedded ACID relational database + FTS5 search engine | SQL strings + parameter tuples/dicts (`?`, `:name`), `PRAGMA` settings, file path or `":memory:"` | `sqlite3.Cursor`, `sqlite3.Row` dict-like records, `BM25`-ranked search results |
| **`SQLModel`** | Type-annotated ORM + Pydantic v2 validation layer (by FastAPI's creator) | `SQLModel` subclasses (`table=True` or schema-only), `Session`, `select(...)` statements | Validated Pydantic models, SQLAlchemy ORM entities, FastAPI JSON responses |

### Java $\leftrightarrow$ Python Translation Table

| Java Ecosystem (JDBC / H2 / Spring Data JPA) | Python Ecosystem (`sqlite3` / `SQLModel`) | Notes |
| :--- | :--- | :--- |
| `DriverManager.getConnection("jdbc:sqlite:app.db")` | `sqlite3.connect("app.db")` | Built into Python's standard library |
| `PreparedStatement` (`setString(1, val)`) | `cursor.execute("SELECT * FROM users WHERE id = ?", (uid,))` | Prevents SQL injection; never use f-strings for values |
| `ResultSet` | `conn.row_factory = sqlite3.Row` | Gives both index (`row[0]`) and column-name (`row["email"]`) access |
| `conn.setAutoCommit(false)` + `commit()`/`rollback()` | `with conn:` context manager | Auto-commits on clean exit, auto-rolls back on exception |
| `@Entity` + `@Valid` DTOs (Spring) | `class Hero(SQLModel, table=True): ...` | One class hierarchy for DB table + Pydantic validation + FastAPI schema |
| `JpaRepository.findById(id)` | `session.get(Hero, hero_id)` | Uses SQLAlchemy Identity Map |

---

## 2. Without Libraries vs With Libraries

### Without Libraries (Flat JSON File + Linear Scan)
Storing metadata in a `.json` file requires rewriting the **entire file** on every update, suffers from race conditions (torn writes on crash), and forces $O(N)$ linear scans for search.

```python
import json
from pathlib import Path

# Anti-pattern: O(N) full-file rewrite and O(N) linear substring search
def save_and_search_json(path: Path, new_doc: dict, query: str) -> list[dict]:
    docs = json.loads(path.read_text()) if path.exists() else []
    docs.append(new_doc)
    path.write_text(json.dumps(docs))  # Non-atomic! Crash mid-write corrupts entire DB
    return [d for d in docs if query.lower() in d["body"].lower()]
```

### With `sqlite3` (ACID + WAL + FTS5 Inverted Index)
- Atomic, crash-safe transactions via **Write-Ahead Logging (WAL)**.
- $O(\log N)$ B-tree primary/index lookups and **sub-millisecond inverted-index full-text search** with `BM25` relevance ranking.

---

## 3. `sqlite3` Stdlib Deep Dive

### 3.1 Production Connection Settings (WAL Mode & Foreign Keys)
By default, SQLite uses `DELETE` rollback journals (readers block writers and writers block readers) and has `foreign_keys = OFF`. Always configure these `PRAGMA`s on every connection:

```python
import sqlite3
from pathlib import Path


def get_sqlite_connection(db_path: Path) -> sqlite3.Connection:
    """Opens a production-configured SQLite connection."""
    conn = sqlite3.connect(
        db_path,
        timeout=15.0,               # Wait up to 15s for write lock instead of failing immediately
        check_same_thread=False,    # Required if shared across FastAPI threadpool workers
    )
    # Access columns by name: row["title"]
    conn.row_factory = sqlite3.Row

    # WAL mode: readers never block writers, writers never block readers!
    conn.execute("PRAGMA journal_mode = WAL;")
    # NORMAL is safe in WAL mode and ~3x faster than FULL fsyncs
    conn.execute("PRAGMA synchronous = NORMAL;")
    # Enforce ON DELETE CASCADE and foreign key constraints
    conn.execute("PRAGMA foreign_keys = ON;")
    # 64 MB page cache in memory (negative value = KiB)
    conn.execute("PRAGMA cache_size = -65536;")
    return conn
```

### 3.2 Parameterized Queries & Transaction Semantics
- **Positional (`?`)** and **Named (`:key`)** placeholders bind parameters safely at the C `sqlite3_bind_*` level.
- `with conn:` commits or rolls back the transaction, **it does NOT close the connection**! Use `contextlib.closing(conn)` or `try/finally: conn.close()` to close it.

```python
def transfer_credits(conn: sqlite3.Connection, from_id: int, to_id: int, amount: int) -> None:
    with conn:  # Begins transaction; rolls back automatically on ValueError or sqlite3.Error
        row = conn.execute(
            "SELECT balance FROM accounts WHERE id = :id",
            {"id": from_id},
        ).fetchone()
        if row is None or row["balance"] < amount:
            raise ValueError("Insufficient balance")

        conn.execute(
            "UPDATE accounts SET balance = balance - ? WHERE id = ?",
            (amount, from_id),
        )
        conn.execute(
            "UPDATE accounts SET balance = balance + ? WHERE id = ?",
            (amount, to_id),
        )
```

---

## 4. SQLite FTS5 Full-Text Search Internals

**FTS5** is SQLite's built-in virtual table module that builds an **inverted index** (token $\rightarrow$ document ID + positions) and ranks matches using **Okapi BM25**.

### External-Content FTS5 + Sync Triggers
Instead of duplicating text in both a normal table and an FTS5 table, use `content='documents', content_rowid='id'` with `INSERT`/`UPDATE`/`DELETE` triggers so the index stays automatically synchronized:

```python
import sqlite3


def setup_fts5_schema(conn: sqlite3.Connection) -> None:
    with conn:
        conn.executescript("""
            CREATE TABLE IF NOT EXISTS documents (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                tag TEXT NOT NULL DEFAULT 'general'
            );

            -- External-content FTS5 virtual table (porter stemming + unicode61)
            CREATE VIRTUAL TABLE IF NOT EXISTS documents_fts USING fts5(
                title,
                body,
                content='documents',
                content_rowid='id',
                tokenize='porter unicode61'
            );

            -- Keep FTS5 index synchronized automatically via triggers
            CREATE TRIGGER IF NOT EXISTS documents_ai AFTER INSERT ON documents BEGIN
                INSERT INTO documents_fts(rowid, title, body)
                VALUES (new.id, new.title, new.body);
            END;

            CREATE TRIGGER IF NOT EXISTS documents_ad AFTER DELETE ON documents BEGIN
                INSERT INTO documents_fts(documents_fts, rowid, title, body)
                VALUES ('delete', old.id, old.title, old.body);
            END;

            CREATE TRIGGER IF NOT EXISTS documents_au AFTER UPDATE ON documents BEGIN
                INSERT INTO documents_fts(documents_fts, rowid, title, body)
                VALUES ('delete', old.id, old.title, old.body);
                INSERT INTO documents_fts(rowid, title, body)
                VALUES (new.id, new.title, new.body);
            END;
        """)


def search_documents(conn: sqlite3.Connection, query: str, limit: int = 10) -> list[dict]:
    """Runs BM25-ranked FTS5 search with highlighted snippets."""
    sql = """
        SELECT
            d.id,
            d.title,
            d.tag,
            snippet(documents_fts, 1, '<b>', '</b>', '...', 12) AS excerpt,
            bm25(documents_fts, 2.0, 1.0) AS rank_score
        FROM documents_fts
        JOIN documents d ON d.id = documents_fts.rowid
        WHERE documents_fts MATCH ?
        ORDER BY rank_score ASC  -- Note: SQLite bm25() returns negative values; lower = better!
        LIMIT ?;
    """
    rows = conn.execute(sql, (query, limit)).fetchall()
    return [dict(r) for r in rows]
```

---

## 5. `SQLModel` Deep Dive

Install:
```bash
pip install sqlmodel fastapi uvicorn
```

### How `SQLModel` Works Under the Hood
A `SQLModel` class inherits from both **Pydantic `BaseModel`** and **SQLAlchemy `DeclarativeBase`** (when `table=True`):
- **`table=False` (default)**: Acts purely as a **Pydantic v2 schema** (used for API input/output DTOs like `ItemCreate`, `ItemPublic`, `ItemUpdate`).
- **`table=True`**: Registers a SQLAlchemy `Table` in `SQLModel.metadata` and maps columns/relationships.

### Best-Practice Multi-Model Pattern (Avoids Over-Posting & Exposing Internal Fields)

```python
from datetime import datetime, timezone
from typing import Optional
from sqlmodel import Field, Relationship, SQLModel


class WorkspaceBase(SQLModel):
    name: str = Field(index=True, min_length=2, max_length=80)
    description: str = Field(default="")


class Workspace(WorkspaceBase, table=True):
    id: Optional[int] = Field(default=None, primary_key=True)
    created_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
    notes: list["Note"] = Relationship(back_populates="workspace")


class NoteBase(SQLModel):
    title: str = Field(index=True, min_length=1, max_length=150)
    content: str
    tag: str = Field(default="general", index=True)


class Note(NoteBase, table=True):
    id: Optional[int] = Field(default=None, primary_key=True)
    workspace_id: int = Field(foreign_key="workspace.id", index=True)
    workspace: Optional[Workspace] = Relationship(back_populates="notes")


class NoteCreate(NoteBase):
    workspace_id: int


class NotePublic(NoteBase):
    id: int
    workspace_id: int


class NoteUpdate(SQLModel):
    title: Optional[str] = None
    content: Optional[str] = None
    tag: Optional[str] = None
```

---

## 6. Internals & Performance Comparison

### SQLite WAL Internals
- **Rollback Journal (default)**: Copies original pages to `-journal` before modifying `.db`. Readers see locks during commits.
- **WAL (`-wal` + `-shm`)**: Appends new pages sequentially to `app.db-wal`. Readers read a consistent snapshot up to a specific WAL frame index (`mxFrame` in `-shm` shared memory), enabling **concurrent reads during writes**. Checkpointing merges `-wal` back into `app.db` automatically every 1,000 pages.

### Performance Comparison

| Layer | Throughput (Single-Node Local) | Best Use Case |
| :--- | :--- | :--- |
| **Raw `sqlite3` (WAL + `executemany`)** | ~150,000 – 400,000 inserts/sec | Bulk ingestion, embedded telemetry, FTS5 search |
| **`SQLModel` / SQLAlchemy ORM** | ~12,000 – 30,000 inserts/sec | Web APIs, domain models, FastAPI CRUD + validation |
| **Java H2 / SQLite JDBC** | ~80,000 – 250,000 inserts/sec | JVM embedded persistence |

---

## 7. Final Real-Time Project

### Embedded Local Metadata & FTS5 Search Store with FastAPI CRUD

This production-ready application combines **SQLModel** (for structured `Workspace` and `Note` CRUD + Pydantic v2 validation) with **raw SQLite FTS5** (for sub-millisecond full-text search with `BM25` ranking and highlighted snippets), all running on **WAL mode**.

Save as `metadata_fts_store.py` and run:
```bash
pip install fastapi uvicorn sqlmodel
uvicorn metadata_fts_store:app --reload
```

```python
"""Embedded Local Metadata & FTS5 Search Store with FastAPI CRUD.

Run:
    pip install fastapi uvicorn sqlmodel
    uvicorn metadata_fts_store:app --reload
"""

from __future__ import annotations

from contextlib import asynccontextmanager
from typing import Annotated, Optional
from fastapi import Depends, FastAPI, HTTPException, Query
from sqlalchemy import event, text
from sqlmodel import Field, Session, SQLModel, create_engine, select

DATABASE_URL = "sqlite:///./local_metadata_store.db"
engine = create_engine(
    DATABASE_URL,
    connect_args={"check_same_thread": False, "timeout": 15.0},
)


# Enable WAL mode and foreign keys on every new SQLite DB-API connection
@event.listens_for(engine, "connect")
def _set_sqlite_pragmas(dbapi_conn, _connection_record) -> None:
    cursor = dbapi_conn.cursor()
    cursor.execute("PRAGMA journal_mode=WAL;")
    cursor.execute("PRAGMA synchronous=NORMAL;")
    cursor.execute("PRAGMA foreign_keys=ON;")
    cursor.close()


# ---------------------------------------------------------------------------
# SQLModel Entities & Schemas
# ---------------------------------------------------------------------------
class NoteBase(SQLModel):
    title: str = Field(index=True, min_length=1, max_length=160)
    body: str = Field(min_length=1)
    category: str = Field(default="engineering", index=True)


class Note(NoteBase, table=True):
    id: Optional[int] = Field(default=None, primary_key=True)


class NoteCreate(NoteBase):
    pass


class NotePublic(NoteBase):
    id: int


class SearchHit(SQLModel):
    id: int
    title: str
    category: str
    excerpt: str
    bm25_score: float


def init_db_and_fts5() -> None:
    SQLModel.metadata.create_all(engine)
    with Session(engine) as session:
        session.exec(text("""
            CREATE VIRTUAL TABLE IF NOT EXISTS note_fts USING fts5(
                title,
                body,
                content='note',
                content_rowid='id',
                tokenize='porter unicode61'
            );
        """))
        session.exec(text("""
            CREATE TRIGGER IF NOT EXISTS note_ai AFTER INSERT ON note BEGIN
                INSERT INTO note_fts(rowid, title, body) VALUES (new.id, new.title, new.body);
            END;
        """))
        session.exec(text("""
            CREATE TRIGGER IF NOT EXISTS note_ad AFTER DELETE ON note BEGIN
                INSERT INTO note_fts(note_fts, rowid, title, body)
                VALUES ('delete', old.id, old.title, old.body);
            END;
        """))
        session.exec(text("""
            CREATE TRIGGER IF NOT EXISTS note_au AFTER UPDATE ON note BEGIN
                INSERT INTO note_fts(note_fts, rowid, title, body)
                VALUES ('delete', old.id, old.title, old.body);
                INSERT INTO note_fts(rowid, title, body) VALUES (new.id, new.title, new.body);
            END;
        """))
        session.commit()


@asynccontextmanager
async def lifespan(_app: FastAPI):
    init_db_and_fts5()
    yield


app = FastAPI(title="Embedded Metadata & FTS5 Search Store", lifespan=lifespan)


def get_session():
    with Session(engine) as session:
        yield session


SessionDep = Annotated[Session, Depends(get_session)]


# ---------------------------------------------------------------------------
# CRUD & FTS5 Endpoints
# ---------------------------------------------------------------------------
@app.post("/notes", response_model=NotePublic, status_code=201)
def create_note(payload: NoteCreate, session: SessionDep) -> Note:
    note = Note.model_validate(payload)
    session.add(note)
    session.commit()
    session.refresh(note)
    return note


@app.get("/notes", response_model=list[NotePublic])
def list_notes(
    session: SessionDep,
    category: Optional[str] = None,
    offset: int = 0,
    limit: int = Query(default=20, le=100),
) -> list[Note]:
    stmt = select(Note)
    if category:
        stmt = stmt.where(Note.category == category)
    return list(session.exec(stmt.offset(offset).limit(limit)).all())


@app.get("/notes/search", response_model=list[SearchHit])
def search_notes(
    session: SessionDep,
    q: str = Query(..., min_length=1, description="FTS5 query (supports AND, OR, prefix*)"),
    limit: int = Query(default=10, le=50),
) -> list[SearchHit]:
    sql = text("""
        SELECT
            n.id,
            n.title,
            n.category,
            snippet(note_fts, 1, '[', ']', '...', 14) AS excerpt,
            bm25(note_fts, 2.0, 1.0) AS bm25_score
        FROM note_fts
        JOIN note n ON n.id = note_fts.rowid
        WHERE note_fts MATCH :q
        ORDER BY bm25_score ASC
        LIMIT :limit
    """)
    rows = session.exec(sql, params={"q": q, "limit": limit}).all()
    return [
        SearchHit(
            id=r[0],
            title=r[1],
            category=r[2],
            excerpt=r[3],
            bm25_score=round(float(r[4]), 4),
        )
        for r in rows
    ]


@app.delete("/notes/{note_id}", status_code=204)
def delete_note(note_id: int, session: SessionDep) -> None:
    note = session.get(Note, note_id)
    if not note:
        raise HTTPException(status_code=404, detail="Note not found")
    session.delete(note)
    session.commit()
```


---

## Deep Technical Internals: SQLite Storage Engine, WAL, FTS5 & SQLModel Metaclass

### 1. SQLite B-Tree Page Layout (4,096-Byte Pages)

Every SQLite database file is an array of fixed-size **pages** (default `4096` bytes, matching OS virtual memory pages and modern NVMe/SSD 4K sectors). Page 1 starts with a 100-byte database file header (magic string `"SQLite format 3\000"`, page size, schema cookie, encoding).

```mermaid
flowchart TD
    classDef hdr fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef btree fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef leaf fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    subgraph DB["SQLite Database File (Array of 4,096-byte Pages)"]
        P1["Page 1: [100-byte Header] + [B-Tree Interior/Leaf Page for sqlite_schema]"]:::hdr
        P2["Page 2: Table B-Tree Interior Page (Keys = rowid, Pointers = child pages) | Page Header + Cell Pointer Array (2B offsets) -> Cells"]:::btree
        P3["Page 3: Table B-Tree Leaf Page (rowid + serialized record payload; >~4050B spills to Linked Overflow Pages)"]:::leaf
        P4["Page 4: Index B-Tree Page (sorted index columns + rowid; no payload)"]:::btree
        P1 --> P2 --> P3
        P1 --> P4
    end
```

Key architectural consequences:
1. **Clustered `rowid` Index**: Standard SQLite tables are B-Trees keyed by a 64-bit signed integer `rowid`. `INTEGER PRIMARY KEY` aliases `rowid` directly—lookups by `id` require a **single** B-Tree traversal, whereas secondary indexes (`CREATE INDEX ...`) store `(indexed_col, rowid)` and require a secondary index lookup + `rowid` lookup (unless `COVERING INDEX` or `WITHOUT ROWID`).
2. **Overflow Pages**: Large `TEXT`/`BLOB` columns spill into linked overflow pages, degrading sequential scan cache locality. Store large blobs in a separate table or object storage if the main table is scanned frequently.
3. **`STRICT` Tables (SQLite 3.37+)**: By default SQLite uses **dynamic typing** (type affinity), allowing `"hello"` into an `INTEGER` column. Adding `STRICT` enforces `INT`, `INTEGER`, `REAL`, `TEXT`, `BLOB`, `ANY` at the storage engine level.

---

### 2. Rollback Journal vs Write-Ahead Logging (`-wal` & `-shm`)

| Mechanism | How Writes Work | Concurrency Model | Crash Recovery | Production Guidance |
| :--- | :--- | :--- | :--- | :--- |
| **Rollback Journal (`DELETE` mode, default)** | Copies original unmodified pages to `db.sqlite-journal` *before* modifying the main `.db` file. Commit deletes the journal. | **Writers block readers**, and **readers block writers** (`SHARED` -> `RESERVED` -> `PENDING` -> `EXCLUSIVE`). | Replays original pages from `-journal` back into `.db`. | Terrible for concurrent web apps; causes `SQLITE_BUSY` storms. |
| **Write-Ahead Log (`WAL` mode)** | Main `.db` file is untouched during writes. New pages are appended sequentially to `db.sqlite-wal`. | **Readers do NOT block writers**, and **writers do NOT block readers** (Snapshot Isolation via `-shm` wal-index). Still 1 writer at a time. | Ignores uncommitted frames in `-wal`; committed frames are checkpointed later. | **Mandatory** for multi-threaded/multi-process Python services. |

```mermaid
flowchart LR
    classDef reader fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef writer fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef store fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    RA["Reader A (snapshot @ frame 12)"]:::reader -->|"reads Page X (frame <= 12)"| MAIN["Main .db / -wal"]:::store
    WB["Writer B (appending frame 13)"]:::writer -->|"appends Page X' (never blocks Reader A)"| WAL["-wal File"]:::store
    SHM["-shm (Shared-Memory Wal-Index)"]:::store -->|"mmap hash table: (page_no -> wal_frame)"| MAIN
```

- **`PRAGMA wal_autocheckpoint = 1000`**: Automatically copies committed frames from `-wal` back into the main `.db` file once `-wal` reaches 1,000 pages (~4 MB).
- **Checkpointing Starvation**: If a long-running `SELECT` transaction stays open, SQLite **cannot** reset `-wal` past that reader's snapshot mark, causing `-wal` to grow unboundedly (gigabytes!) until the reader closes.

---

### 3. `SQLITE_BUSY` Locking States & Why `BEGIN IMMEDIATE` Prevents Deadlocks

SQLite's classic `DEFERRED` transaction (Python `sqlite3` default when `isolation_level=""` or `BEGIN`) starts as a **read** (`SHARED` lock) and only attempts to upgrade to a **write** (`RESERVED` -> `EXCLUSIVE` lock) on the first `INSERT`/`UPDATE`/`DELETE`.

**The Upgrade Deadlock**:
1. Connection A runs `BEGIN` -> `SELECT` (holds `SHARED` lock).
2. Connection B runs `BEGIN` -> `SELECT` (holds `SHARED` lock).
3. Connection A runs `UPDATE` -> wants `RESERVED`/`EXCLUSIVE`, waits for B to release `SHARED`.
4. Connection B runs `UPDATE` -> wants `RESERVED`/`EXCLUSIVE`, waits for A to release `SHARED`.
5. **Result**: Neither can ever proceed! SQLite detects this immediately and returns `SQLITE_BUSY` **without even waiting for `busy_timeout`**!

**The Fix**: Always start write transactions with `BEGIN IMMEDIATE`. It acquires the `RESERVED` write lock upfront, serializing writers cleanly through `busy_timeout` with zero upgrade deadlocks.

---

### 4. `FTS5` Inverted Index Internals

SQLite's `FTS5` virtual table builds an inverted index mapping normalized tokens -> `(doc_id, col_idx, offset)`:
- **Tokenizers**:
  - `unicode61` (default): Case-folds Unicode, strips diacritics (`remove_diacritics 1`), splits on punctuation.
  - `porter`: Wraps `unicode61` with Porter stemming (`"running"` -> `"run"`, `"databases"` -> `"databas"`).
  - `trigram` (SQLite 3.34+): Indexes 3-character substrings—enables fast `LIKE '%sub%'` and `GLOB` queries!
- **Ranking & Excerpts**:
  - `bm25(fts_table, w_col0, w_col1, ...)`: Returns **negative** BM25 scores (more negative = better match, so `ORDER BY bm25(...) ASC`).
  - `highlight(fts_table, col_idx, '<b>', '</b>')`: Returns full column text with matched tokens wrapped.
  - `snippet(fts_table, col_idx, '[', ']', '...', 12)`: Returns a compact N-token context window.
- **External Content Tables (`content='notes', content_rowid='id'`)**: Prevents duplicating gigabytes of text inside `FTS5` shadow tables; kept in sync via `AFTER INSERT/UPDATE/DELETE` triggers.

---

### 5. `SQLModel` `table=True` Dual Metaclass Internals

`SQLModel` subclasses **both** `pydantic.BaseModel` and SQLAlchemy's declarative registry via `SQLModelMetaclass`:
- **`table=False` (default)**: Pure Pydantic v2 `BaseModel`. Used for API request/response schemas (`NoteCreate`, `NotePublic`). No SQLAlchemy `Table` or mapper is created.
- **`table=True`**: `SQLModelMetaclass.__new__` inspects Pydantic `Field(...)` annotations, synthesizes SQLAlchemy `Column` objects (using `sa_column` / `sa_type` if provided), registers `__tablename__`, and wires `__mapper__`.
- **Crucial Gotcha**: Pydantic validators (`@field_validator`) run on `NoteCreate` during FastAPI request parsing, **not** automatically when instantiating `Note(table=True)` directly unless you call `Note.model_validate(payload)`!

---

### 6. Complete `PRAGMA`, `sqlite3` & `SQLModel` Reference Tables

#### Essential Production SQLite `PRAGMA`s
| `PRAGMA` | Recommended Value | Scope | Effect |
| :--- | :--- | :--- | :--- |
| `journal_mode` | `WAL` | Persistent (DB) | Enables concurrent readers + 1 writer via `-wal` & `-shm`. |
| `synchronous` | `NORMAL` | Per-Connection | Safe with `WAL` (fsyncs on checkpoint, not every commit); 5×–10× faster writes. |
| `busy_timeout` | `5000` (ms) | Per-Connection | Waits up to 5s on `SQLITE_BUSY` instead of failing immediately. |
| `foreign_keys` | `ON` | Per-Connection | **OFF by default in SQLite!** Must set on every connection to enforce `FK` & `ON DELETE CASCADE`. |
| `cache_size` | `-64000` (64 MB) | Per-Connection | Negative = KiB; positive = pages. Keeps hot B-Tree pages in RAM. |
| `temp_store` | `MEMORY` | Per-Connection | Keeps temp B-Trees for `ORDER BY` / `GROUP BY` in RAM. |
| `mmap_size` | `268435456` (256 MB) | Per-Connection | Memory-maps `.db` reads directly from OS page cache, avoiding `read()` syscalls. |
| `wal_autocheckpoint` | `1000` (pages) | Per-Connection | Checkpoints `-wal` to `.db` every ~4 MB. |
| `optimize` | `PRAGMA optimize` | Periodic / Close | Updates `sqlite_stat1` query planner statistics for indexed columns. |

#### Async Engine & Session Lifecycle (`aiosqlite` / `asyncpg`)
| Component | Configuration | Why |
| :--- | :--- | :--- |
| `create_async_engine` | `sqlite+aiosqlite:///app.db` or `postgresql+asyncpg://...` | Non-blocking I/O driver; never use sync `sqlite3` inside `async def` routes! |
| `async_sessionmaker` | `expire_on_commit=False` | Prevents `MissingGreenlet` errors when accessing attributes after `await session.commit()`. |
| SQLAlchemy `NullPool` (SQLite) | `poolclass=NullPool` (or single writer queue) | Avoids holding idle pooled connections that block WAL checkpoints. |

---

## Production War Room RCAs (Real-World Incidents)

### RCA 1: `sqlite3.OperationalError: database is locked` Under Mild API Load
- **Symptom**: A FastAPI service backed by SQLite threw `database is locked` errors at just 15 concurrent requests/sec.
- **Root Cause**: Default `journal_mode=DELETE`, `busy_timeout=0`, and `DEFERRED` transactions caused read-to-write lock upgrade deadlocks.
- **Fix**: Enabled `PRAGMA journal_mode=WAL`, `PRAGMA synchronous=NORMAL`, `PRAGMA busy_timeout=5000`, and used `BEGIN IMMEDIATE` for all write transactions.
- **Verification**: Load test at 150 req/s (80% reads, 20% writes) completed with 0 `SQLITE_BUSY` errors.

### RCA 2: `-wal` File Grew to 14 GB and Filled Container Disk
- **Symptom**: Production pod crashed with `ENOSPC` even though the main `app.db` was only 120 MB; `app.db-wal` had grown to 14 GB.
- **Root Cause**: A background analytics task opened a `read_only` connection, ran `SELECT * FROM events`, and kept the cursor/transaction open in an idle generator—pinning the WAL read mark and preventing `wal_autocheckpoint` from truncating `-wal`.
- **Fix**: Closed read transactions promptly (`with conn:` / short-lived sessions), added a periodic `PRAGMA wal_checkpoint(TRUNCATE)` health job, and set `max_wal_size` monitoring alerts.
- **Verification**: `-wal` stabilized under 8 MB.

### RCA 3: Orphaned Child Rows After Deleting Parent (`ON DELETE CASCADE` Ignored)
- **Symptom**: Deleting a `User` row left thousands of orphaned `Order` rows despite `FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE` in the DDL.
- **Root Cause**: SQLite disables foreign key enforcement by default on every new connection for backward compatibility.
- **Fix**: Added an SQLAlchemy `@event.listens_for(Engine, "connect")` listener executing `cursor.execute("PRAGMA foreign_keys=ON")` on every connection.
- **Verification**: Deleting a parent `User` cascaded cleanly to all `Order` rows.

### RCA 4: `MissingGreenlet: greenlet_spawn has not been called` in Async FastAPI
- **Symptom**: Returning a `SQLModel` object right after `await session.commit()` crashed with `sqlalchemy.exc.MissingGreenlet`.
- **Root Cause**: By default, `AsyncSession` expires all ORM attributes on `commit()`. Accessing `note.id` in the FastAPI response serializer triggered a lazy synchronous reload outside an async greenlet.
- **Fix**: Configured `async_sessionmaker(engine, expire_on_commit=False)` and explicitly `await session.refresh(obj)` when server-generated defaults were needed.
- **Verification**: Async CRUD endpoints serialized responses with zero lazy-load errors.

### RCA 5: `SQLModel` `Field(default_factory=...)` Mutated Across Requests or Bypassed Validation
- **Symptom**: Direct `Note(title="")` instantiation in a service layer bypassed `min_length=1` Pydantic validation.
- **Root Cause**: `SQLModel` classes with `table=True` skip Pydantic validation on `__init__` by design (for SQLAlchemy ORM performance).
- **Fix**: Used `Note.model_validate(payload)` when constructing `table=True` models from untrusted/API inputs, keeping `NoteCreate(SQLModel)` (`table=False`) as the validated DTO.
- **Verification**: Empty titles were rejected with `ValidationError` / HTTP 422.

### RCA 6: `FTS5` Index Out of Sync After Bulk `UPDATE` / `DELETE`
- **Symptom**: Full-text search returned deleted document titles or crashed with `database disk image is malformed` on `snippet()`.
- **Root Cause**: External-content `FTS5` table had `AFTER INSERT` trigger but was missing `AFTER UPDATE` and `AFTER DELETE` triggers using the special `'delete'` command (`INSERT INTO note_fts(note_fts, rowid, title, body) VALUES('delete', old.id, old.title, old.body)`).
- **Fix**: Added all three sync triggers (`INSERT`, `UPDATE`, `DELETE`) and ran `INSERT INTO note_fts(note_fts) VALUES('rebuild')`.
- **Verification**: `PRAGMA integrity_check` and `INSERT INTO note_fts(note_fts) VALUES('integrity-check')` passed.


---

## 18 Technical Deep-Dive Scenarios (Runnable Reference Code)

### Scenario 1: Inspecting SQLite 4,096-Byte File Header & B-Tree Page Count

```python
import sqlite3
import struct
import tempfile
from pathlib import Path


def inspect_sqlite_header(db_path: Path) -> None:
    """Reads the 100-byte SQLite database header directly from disk."""
    with sqlite3.connect(db_path) as conn:
        conn.execute("CREATE TABLE items(id INTEGER PRIMARY KEY, name TEXT)")
        conn.execute("INSERT INTO items(name) VALUES ('alpha'), ('beta')")
        conn.commit()

    raw = db_path.read_bytes()[:100]
    magic = raw[:16].decode("ascii")
    (page_size,) = struct.unpack(">H", raw[16:18])
    if page_size == 1:
        page_size = 65536
    (write_ver, read_ver) = struct.unpack("BB", raw[18:20])
    (page_count,) = struct.unpack(">I", raw[28:32])
    (schema_cookie,) = struct.unpack(">I", raw[40:44])

    print(f"Magic         : {magic!r}")
    print(f"Page Size     : {page_size} bytes")
    print(f"Format Version: write={write_ver}, read={read_ver} (2 = WAL)")
    print(f"Page Count    : {page_count} ({page_count * page_size} bytes)")
    print(f"Schema Cookie : {schema_cookie}")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        inspect_sqlite_header(Path(tmp) / "test.db")
```

---

### Scenario 2: WAL Mode (`-wal` & `-shm`) + `PRAGMA wal_checkpoint(TRUNCATE)`

Observe `-wal` growth during uncommitted/uncheckpointed writes and how `wal_checkpoint(TRUNCATE)` folds frames back into the main `.db` file.

```python
import sqlite3
import tempfile
from pathlib import Path


def demonstrate_wal_lifecycle(db_path: Path) -> None:
    conn = sqlite3.connect(db_path)
    conn.execute("PRAGMA journal_mode=WAL;")
    conn.execute("PRAGMA synchronous=NORMAL;")
    conn.execute("PRAGMA wal_autocheckpoint=0;")  # Disable auto-checkpoint for demo
    conn.execute("CREATE TABLE logs(id INTEGER PRIMARY KEY, payload TEXT);")

    # Insert 2,000 rows; frames accumulate in -wal
    with conn:
        conn.executemany(
            "INSERT INTO logs(payload) VALUES (?)",
            [(f"event-{i}-" + "x" * 200,) for i in range(2000)],
        )

    wal_path = Path(f"{db_path}-wal")
    shm_path = Path(f"{db_path}-shm")
    print(f"Before checkpoint: db={db_path.stat().st_size}B, wal={wal_path.stat().st_size}B, shm={shm_path.exists()}")

    # Fold WAL frames into main .db and truncate -wal to 0 bytes
    busy, log_frames, ckpt_frames = conn.execute("PRAGMA wal_checkpoint(TRUNCATE);").fetchone()
    print(f"Checkpoint result: busy={busy}, log_frames={log_frames}, checkpointed={ckpt_frames}")
    print(f"After checkpoint : db={db_path.stat().st_size}B, wal={wal_path.stat().st_size}B")
    conn.close()


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        demonstrate_wal_lifecycle(Path(tmp) / "wal_demo.db")
```

---

### Scenario 3: `BEGIN IMMEDIATE` Preventing `DEFERRED` Upgrade Deadlocks Under Concurrency

```python
import sqlite3
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path


def concurrent_counter_worker(db_path: Path, worker_id: int, iterations: int = 50) -> int:
    # isolation_level=None gives us explicit transaction control
    conn = sqlite3.connect(db_path, timeout=10.0, isolation_level=None)
    conn.execute("PRAGMA journal_mode=WAL;")
    conn.execute("PRAGMA busy_timeout=5000;")

    try:
        for _ in range(iterations):
            # BEGIN IMMEDIATE acquires RESERVED write lock upfront -> zero upgrade deadlocks!
            conn.execute("BEGIN IMMEDIATE;")
            try:
                cur = conn.execute("SELECT val FROM counters WHERE id = 1;").fetchone()
                conn.execute("UPDATE counters SET val = ? WHERE id = 1;", (cur[0] + 1,))
                conn.execute("COMMIT;")
            except Exception:
                conn.execute("ROLLBACK;")
                raise
    finally:
        conn.close()
    return worker_id


def run_concurrency_test() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        db = Path(tmp) / "counters.db"
        with sqlite3.connect(db) as c:
            c.execute("PRAGMA journal_mode=WAL;")
            c.execute("CREATE TABLE counters(id INTEGER PRIMARY KEY, val INTEGER NOT NULL);")
            c.execute("INSERT INTO counters(id, val) VALUES (1, 0);")

        with ThreadPoolExecutor(max_workers=8) as pool:
            list(pool.map(lambda wid: concurrent_counter_worker(db, wid), range(8)))

        with sqlite3.connect(db) as c:
            final_val = c.execute("SELECT val FROM counters WHERE id = 1;").fetchone()[0]
        print(f"Expected=400, Actual={final_val}")


if __name__ == "__main__":
    run_concurrency_test()
```

---

### Scenario 4: `STRICT` Tables & `WITHOUT ROWID` Clustered Primary Keys

```python
import sqlite3


def demo_strict_and_without_rowid() -> None:
    conn = sqlite3.connect(":memory:")
    # STRICT rejects dynamic-type mismatches; WITHOUT ROWID stores rows directly in PK B-Tree
    conn.execute("""
        CREATE TABLE kv_metrics (
            metric_key TEXT PRIMARY KEY,
            value REAL NOT NULL,
            updated_at INTEGER NOT NULL
        ) STRICT, WITHOUT ROWID;
    """)

    conn.execute("INSERT INTO kv_metrics VALUES ('cpu.p99', 0.84, 1700000000);")
    try:
        conn.execute("INSERT INTO kv_metrics VALUES ('bad', 'not-a-float', 1700000000);")
    except sqlite3.IntegrityError as exc:
        print("STRICT caught type violation:", exc)

    # EXPLAIN QUERY PLAN shows a single PK search without secondary rowid indirection
    plan = conn.execute(
        "EXPLAIN QUERY PLAN SELECT value FROM kv_metrics WHERE metric_key = 'cpu.p99';"
    ).fetchall()
    print("Query Plan:", plan)
    conn.close()


if __name__ == "__main__":
    demo_strict_and_without_rowid()
```

---

### Scenario 5: `FTS5` External Content Table + Sync Triggers + `highlight()` + `bm25()`

```python
import sqlite3


def demo_fts5_external_content() -> None:
    conn = sqlite3.connect(":memory:")
    conn.execute("""
        CREATE TABLE docs (
            id INTEGER PRIMARY KEY,
            title TEXT NOT NULL,
            body TEXT NOT NULL
        );
    """)
    # External content FTS5 avoids duplicating text; uses Porter stemmer + unicode61
    conn.execute("""
        CREATE VIRTUAL TABLE docs_fts USING fts5(
            title, body,
            content='docs',
            content_rowid='id',
            tokenize='porter unicode61'
        );
    """)
    # Keep FTS5 synchronized on INSERT, UPDATE, DELETE
    conn.executescript("""
        CREATE TRIGGER docs_ai AFTER INSERT ON docs BEGIN
            INSERT INTO docs_fts(rowid, title, body) VALUES (new.id, new.title, new.body);
        END;
        CREATE TRIGGER docs_ad AFTER DELETE ON docs BEGIN
            INSERT INTO docs_fts(docs_fts, rowid, title, body) VALUES ('delete', old.id, old.title, old.body);
        END;
        CREATE TRIGGER docs_au AFTER UPDATE ON docs BEGIN
            INSERT INTO docs_fts(docs_fts, rowid, title, body) VALUES ('delete', old.id, old.title, old.body);
            INSERT INTO docs_fts(rowid, title, body) VALUES (new.id, new.title, new.body);
        END;
    """)

    with conn:
        conn.execute("INSERT INTO docs(title, body) VALUES (?, ?)", ("WAL Internals", "Running checkpoints keeps WAL compact."))
        conn.execute("INSERT INTO docs(title, body) VALUES (?, ?)", ("B-Tree Tuning", "Covering indexes eliminate table lookups."))

    # Porter stemmer matches 'running' when searching 'run'!
    rows = conn.execute("""
        SELECT
            d.id,
            highlight(docs_fts, 0, '[', ']') AS hl_title,
            snippet(docs_fts, 1, '<<', '>>', '...', 8) AS excerpt,
            bm25(docs_fts, 2.0, 1.0) AS score
        FROM docs_fts
        JOIN docs d ON d.id = docs_fts.rowid
        WHERE docs_fts MATCH 'run'
        ORDER BY score ASC;
    """).fetchall()
    for r in rows:
        print(r)
    conn.close()


if __name__ == "__main__":
    demo_fts5_external_content()
```

---

### Scenario 6: `FTS5` `trigram` Tokenizer for Fast Substring (`LIKE '%err%'`) Search

```python
import sqlite3


def demo_fts5_trigram() -> None:
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE VIRTUAL TABLE log_search USING fts5(msg, tokenize='trigram');")
    with conn:
        conn.executemany(
            "INSERT INTO log_search(msg) VALUES (?)",
            [
                ("ConnectionResetError: peer closed socket",),
                ("TimeoutError: upstream 504",),
                ("Cache hit for user_9912",),
            ],
        )

    # FTS5 trigram accelerates arbitrary 3+ char substring matching
    hits = conn.execute("SELECT msg FROM log_search WHERE msg LIKE '%ResetErr%';").fetchall()
    print("Trigram substring hits:", hits)
    conn.close()


if __name__ == "__main__":
    demo_fts5_trigram()
```

---

### Scenario 7: Online Hot Backup (`conn.backup()`) While Writers Are Active

Never copy a live SQLite `.db` file with `shutil.copy()`—you will capture a torn page! Use SQLite's online backup API (`conn.backup()`), which copies pages incrementally and respects WAL locks.

```python
import sqlite3
import tempfile
from pathlib import Path


def hot_backup_database(src_db: Path, dst_db: Path) -> None:
    with sqlite3.connect(src_db) as src, sqlite3.connect(dst_db) as dst:
        # Copies 100 pages per step, sleeping briefly between steps so writers aren't starved
        src.backup(dst, pages=100, sleep=0.01)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        s, d = Path(tmp) / "live.db", Path(tmp) / "snapshot.db"
        with sqlite3.connect(s) as c:
            c.execute("PRAGMA journal_mode=WAL;")
            c.execute("CREATE TABLE t(x INT);")
            c.execute("INSERT INTO t VALUES (42);")
        hot_backup_database(s, d)
        with sqlite3.connect(d) as c:
            print("Backed up row:", c.execute("SELECT * FROM t;").fetchall())
```

---

### Scenario 8: JSON1 Generated Columns + Expression Indexes for Semi-Structured Data

```python
import json
import sqlite3


def demo_json_generated_index() -> None:
    conn = sqlite3.connect(":memory:")
    conn.execute("""
        CREATE TABLE events (
            id INTEGER PRIMARY KEY,
            payload TEXT NOT NULL,
            tenant_id TEXT GENERATED ALWAYS AS (json_extract(payload, '$.tenant')) STORED
        );
    """)
    conn.execute("CREATE INDEX idx_events_tenant ON events(tenant_id);")

    with conn:
        conn.execute(
            "INSERT INTO events(payload) VALUES (?)",
            (json.dumps({"tenant": "acme", "action": "login", "ms": 14}),),
        )

    plan = conn.execute("EXPLAIN QUERY PLAN SELECT id FROM events WHERE tenant_id = 'acme';").fetchall()
    print("Indexed JSON query plan:", plan)
    conn.close()


if __name__ == "__main__":
    demo_json_generated_index()
```

---

### Scenario 9: Covering Indexes & `EXPLAIN QUERY PLAN` Verification

```python
import sqlite3


def demo_covering_index() -> None:
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE orders(id INTEGER PRIMARY KEY, user_id INT, status TEXT, total REAL);")
    # Covering index includes all columns needed by the query -> "USING COVERING INDEX"
    conn.execute("CREATE INDEX idx_orders_user_cov ON orders(user_id, status, total);")

    plan = conn.execute(
        "EXPLAIN QUERY PLAN SELECT status, total FROM orders WHERE user_id = 7;"
    ).fetchall()
    print("Covering index plan:", plan)
    conn.close()


if __name__ == "__main__":
    demo_covering_index()
```

---

### Scenario 10: Keyset (Cursor) Pagination vs Slow `OFFSET`

`OFFSET 100000` forces SQLite to scan and discard 100,000 rows. Keyset pagination (`WHERE id > :last_id`) uses the B-Tree index in $O(\log N)$ time.

```python
import sqlite3


def keyset_paginate(conn: sqlite3.Connection, last_id: int = 0, page_size: int = 5) -> list[tuple[int, str]]:
    return conn.execute(
        "SELECT id, title FROM items WHERE id > ? ORDER BY id ASC LIMIT ?;",
        (last_id, page_size),
    ).fetchall()
```

---

### Scenario 11: Custom Python UDFs & Aggregate Functions in `sqlite3`

```python
import hashlib
import sqlite3


class MedianAgg:
    """Custom SQLite aggregate computing exact median."""

    def __init__(self) -> None:
        self.values: list[float] = []

    def step(self, value: float | None) -> None:
        if value is not None:
            self.values.append(float(value))

    def finalize(self) -> float | None:
        if not self.values:
            return None
        s = sorted(self.values)
        mid = len(s) // 2
        return s[mid] if len(s) % 2 else (s[mid - 1] + s[mid]) / 2.0


def demo_custom_functions() -> None:
    conn = sqlite3.connect(":memory:")
    conn.create_function("sha256_hex", 1, lambda s: hashlib.sha256(s.encode()).hexdigest(), deterministic=True)
    conn.create_aggregate("median", 1, MedianAgg)

    conn.execute("CREATE TABLE scores(val REAL);")
    conn.executemany("INSERT INTO scores VALUES (?)", [(10,), (20,), (100,), (15,)])
    print("Median:", conn.execute("SELECT median(val) FROM scores;").fetchone()[0])
    print("SHA256:", conn.execute("SELECT sha256_hex('hello');").fetchone()[0][:16])
    conn.close()


if __name__ == "__main__":
    demo_custom_functions()
```

---

### Scenario 12: `SQLModel` `table=True` Dual Metaclass & Pydantic Validation Trap

```python
from pydantic import ValidationError
from sqlmodel import Field, SQLModel


class UserCreate(SQLModel):  # table=False -> pure Pydantic validation
    email: str = Field(min_length=5, max_length=120)
    age: int = Field(ge=13)


class User(SQLModel, table=True):  # table=True -> SQLAlchemy ORM + Table
    id: int | None = Field(default=None, primary_key=True)
    email: str = Field(index=True, unique=True)
    age: int


if __name__ == "__main__":
    # Direct User(email="x", age=5) skips Pydantic validation!
    # Always validate via UserCreate or User.model_validate():
    try:
        dto = UserCreate(email="bad", age=5)
    except ValidationError as exc:
        print("Caught DTO validation error:", len(exc.errors()), "errors")

    valid_dto = UserCreate(email="alice@example.com", age=30)
    orm_user = User.model_validate(valid_dto)
    print("Validated ORM instance:", orm_user)
```

---

### Scenario 13: `SQLModel` One-to-Many & Many-to-Many (`link_model`) Relationships with `selectinload`

Avoid the N+1 query trap in `SQLModel` by eager-loading relationships with `sqlalchemy.orm.selectinload`.

```python
from sqlalchemy.orm import selectinload
from sqlmodel import Field, Relationship, Session, SQLModel, create_engine, select


class TagLink(SQLModel, table=True):
    article_id: int | None = Field(default=None, foreign_key="article.id", primary_key=True)
    tag_id: int | None = Field(default=None, foreign_key="tag.id", primary_key=True)


class Tag(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    name: str = Field(unique=True, index=True)
    articles: list["Article"] = Relationship(back_populates="tags", link_model=TagLink)


class Article(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    title: str
    tags: list[Tag] = Relationship(back_populates="articles", link_model=TagLink)


def demo_m2m_eager_load() -> None:
    engine = create_engine("sqlite:///:memory:")
    SQLModel.metadata.create_all(engine)

    with Session(engine) as session:
        t1, t2 = Tag(name="sqlite"), Tag(name="python")
        a1 = Article(title="WAL Internals", tags=[t1, t2])
        session.add(a1)
        session.commit()

    with Session(engine) as session:
        # selectinload issues 2 clean queries instead of N+1 lazy loads
        stmt = select(Article).options(selectinload(Article.tags))
        articles = session.exec(stmt).all()
        for art in articles:
            print(art.title, "->", [t.name for t in art.tags])


if __name__ == "__main__":
    demo_m2m_eager_load()
```

---

### Scenario 14: Async `aiosqlite` + `SQLModel` `AsyncSession` Lifecycle (`expire_on_commit=False`)

```python
import asyncio
from sqlalchemy.ext.asyncio import async_sessionmaker, create_async_engine
from sqlmodel import Field, SQLModel, select
from sqlmodel.ext.asyncio.session import AsyncSession


class TaskItem(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    title: str
    done: bool = False


async def async_sqlmodel_demo() -> None:
    engine = create_async_engine("sqlite+aiosqlite:///:memory:", echo=False)
    async with engine.begin() as conn:
        await conn.run_sync(SQLModel.metadata.create_all)

    # CRITICAL: expire_on_commit=False prevents MissingGreenlet after commit!
    async_session = async_sessionmaker(engine, class_=AsyncSession, expire_on_commit=False)

    async with async_session() as session:
        item = TaskItem(title="Verify WAL checkpoint")
        session.add(item)
        await session.commit()
        await session.refresh(item)
        print("Created async item ID:", item.id)

        rows = (await session.exec(select(TaskItem))).all()
        print("Queried async rows:", rows)

    await engine.dispose()


if __name__ == "__main__":
    asyncio.run(async_sqlmodel_demo())
```

---

### Scenario 15: SQLAlchemy Engine `connect` Event Listener for Production SQLite PRAGMAs

```python
from sqlalchemy import event
from sqlalchemy.engine import Engine
from sqlmodel import create_engine


def create_production_sqlite_engine(db_url: str) -> Engine:
    engine = create_engine(
        db_url,
        connect_args={"timeout": 10.0, "check_same_thread": False},
    )

    @event.listens_for(engine, "connect")
    def _set_sqlite_pragmas(dbapi_conn, _connection_record) -> None:
        cursor = dbapi_conn.cursor()
        cursor.execute("PRAGMA journal_mode=WAL;")
        cursor.execute("PRAGMA synchronous=NORMAL;")
        cursor.execute("PRAGMA busy_timeout=5000;")
        cursor.execute("PRAGMA foreign_keys=ON;")
        cursor.execute("PRAGMA cache_size=-64000;")
        cursor.execute("PRAGMA temp_store=MEMORY;")
        cursor.close()

    return engine
```

---

### Scenario 16: Optimistic Concurrency Control (`version` Column)

Prevent lost updates in read-modify-write web flows without holding long database locks.

```python
from sqlmodel import Field, Session, SQLModel, select, update


class Account(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    balance_cents: int
    version: int = Field(default=1)


def debit_account_optimistic(session: Session, account_id: int, amount_cents: int) -> bool:
    acct = session.get(Account, account_id)
    if not acct or acct.balance_cents < amount_cents:
        return False

    stmt = (
        update(Account)
        .where(Account.id == account_id, Account.version == acct.version)
        .values(balance_cents=acct.balance_cents - amount_cents, version=acct.version + 1)
    )
    result = session.exec(stmt)
    session.commit()
    # rowcount == 0 means another writer modified the row concurrently!
    return result.rowcount == 1
```

---

### Scenario 17: Batch `UPSERT` (`ON CONFLICT DO UPDATE`) in `sqlite3`

```python
import sqlite3


def bulk_upsert_metrics(conn: sqlite3.Connection, rows: list[tuple[str, float]]) -> None:
    with conn:
        conn.executemany(
            """
            INSERT INTO kv_metrics(metric_key, value)
            VALUES (?, ?)
            ON CONFLICT(metric_key) DO UPDATE SET
                value = excluded.value;
            """,
            rows,
        )
```

---

### Scenario 18: Schema Migration & `PRAGMA user_version` Lightweight Versioning

For embedded CLI tools or desktop apps where Alembic is overkill, `PRAGMA user_version` stores a 32-bit integer schema version directly in the SQLite file header (offset 60).

```python
import sqlite3


MIGRATIONS: list[tuple[int, str]] = [
    (1, "CREATE TABLE notes(id INTEGER PRIMARY KEY, body TEXT NOT NULL);"),
    (2, "ALTER TABLE notes ADD COLUMN created_at TEXT DEFAULT '';"),
]


def apply_migrations(conn: sqlite3.Connection) -> int:
    current_ver = conn.execute("PRAGMA user_version;").fetchone()[0]
    for target_ver, sql in MIGRATIONS:
        if target_ver > current_ver:
            with conn:
                conn.executescript(sql)
                conn.execute(f"PRAGMA user_version = {target_ver};")
            current_ver = target_ver
    return current_ver
```


---

## Deep Dive: Query Planner, Security Authorizer, Savepoints & SQLModel Inheritance

### 1. Python 3.12+ `sqlite3` `autocommit` Attribute vs Legacy `isolation_level`

Historically, Python's `sqlite3` module had a confusing implicit transaction state machine (`isolation_level=""` auto-issued `BEGIN` only before DML statements `INSERT`/`UPDATE`/`DELETE`, *not* before `SELECT` or DDL). Python 3.12 introduced the PEP 249-compliant `autocommit` parameter:

| Setting | Behavior | Production Recommendation |
| :--- | :--- | :--- |
| `autocommit=sqlite3.LEGACY_TRANSACTION_CONTROL` | Legacy `isolation_level` behavior (default for backward compatibility). | Avoid in new code; `DEFERRED` implicit `BEGIN` risks upgrade deadlocks. |
| `autocommit=False` | Always inside a transaction; `commit()`/`rollback()` immediately starts a new one. | Good for strict transactional scripts; pair with `BEGIN IMMEDIATE` for writes. |
| `autocommit=True` | Every statement auto-commits unless an explicit `BEGIN IMMEDIATE` is issued. | **Best for explicit control**: pair with a `write_tx(conn)` context manager issuing `BEGIN IMMEDIATE`. |

---

### 2. `SQLModel` Inheritance Hierarchy (`Base` -> `Table` -> `Create` -> `Public` -> `Update`)

To avoid duplicating field definitions across Pydantic schemas and SQLAlchemy tables, use a 4-class inheritance pyramid:

```mermaid
flowchart LR
    classDef base fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef tbl fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef dto fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7

    BASE["ItemBase (SQLModel, table=False): Shared validated fields (title, price)"]:::base
    BASE --> ITEM["Item (table=True): Adds id PK, created_at, relationships"]:::tbl
    BASE --> CREATE["ItemCreate (table=False): Request body for POST (all required)"]:::dto
    BASE --> PUB["ItemPublic (table=False): Response DTO (adds id)"]:::dto
    BASE --> UPD["ItemUpdate (table=False): Request body for PATCH (all Optional = None)"]:::dto
```

---

### Scenario 19: Nested Transactions with `SAVEPOINT` & `RELEASE`

SQLite does not support nested `BEGIN` statements, but it supports named `SAVEPOINT`s for partial rollbacks inside a larger transaction.

```python
import sqlite3
from contextlib import contextmanager
from collections.abc import Iterator


@contextmanager
def savepoint(conn: sqlite3.Connection, name: str) -> Iterator[None]:
    """Creates a named SAVEPOINT; rolls back only to that point on exception."""
    conn.execute(f"SAVEPOINT {name};")
    try:
        yield
    except Exception:
        conn.execute(f"ROLLBACK TO SAVEPOINT {name};")
        conn.execute(f"RELEASE SAVEPOINT {name};")
        raise
    else:
        conn.execute(f"RELEASE SAVEPOINT {name};")


if __name__ == "__main__":
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE ledger(id INTEGER PRIMARY KEY, note TEXT);")
    conn.execute("BEGIN;")
    conn.execute("INSERT INTO ledger(note) VALUES ('step-1-ok');")

    try:
        with savepoint(conn, "sp_risky"):
            conn.execute("INSERT INTO ledger(note) VALUES ('step-2-will-rollback');")
            raise RuntimeError("Simulated downstream validation error")
    except RuntimeError:
        pass

    conn.execute("COMMIT;")
    print("Committed rows:", conn.execute("SELECT note FROM ledger;").fetchall())
    conn.close()
```

---

### Scenario 20: Read-Only SQL Sandbox Using `conn.set_authorizer()`

If your app lets power users or LLM agents run ad-hoc `SELECT` queries against SQLite, `set_authorizer()` enforces compile-time SQL capability checks before any bytecode executes.

```python
import sqlite3

ALLOWED_ACTIONS = {
    sqlite3.SQLITE_SELECT,
    sqlite3.SQLITE_READ,
    sqlite3.SQLITE_FUNCTION,
}


def readonly_authorizer(
    action: int,
    arg1: str | None,
    arg2: str | None,
    db_name: str | None,
    trigger_name: str | None,
) -> int:
    if action in ALLOWED_ACTIONS:
        # Block access to sensitive internal or auth tables
        if action == sqlite3.SQLITE_READ and arg1 in {"api_keys", "users_secrets"}:
            return sqlite3.SQLITE_DENY
        return sqlite3.SQLITE_OK
    return sqlite3.SQLITE_DENY


if __name__ == "__main__":
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE public_metrics(k TEXT, v INT);")
    conn.execute("CREATE TABLE api_keys(secret TEXT);")
    conn.execute("INSERT INTO public_metrics VALUES ('rps', 1200);")

    conn.set_authorizer(readonly_authorizer)
    print("Allowed SELECT:", conn.execute("SELECT * FROM public_metrics;").fetchall())

    for bad_sql in ("DELETE FROM public_metrics;", "SELECT * FROM api_keys;"):
        try:
            conn.execute(bad_sql)
        except sqlite3.DatabaseError as exc:
            print(f"Blocked {bad_sql!r} -> {exc}")
    conn.close()
```

---

### Scenario 21: Partial Indexes (`WHERE` Clause) for Sparse Queue Tables

If a `jobs` table has 1,000,000 `'DONE'` rows and 200 `'PENDING'` rows, indexing the entire `status` column wastes disk and RAM. A **partial index** indexes only the `'PENDING'` rows!

```python
import sqlite3


def demo_partial_index() -> None:
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE jobs(id INTEGER PRIMARY KEY, status TEXT, priority INT);")
    # Partial index covers ONLY pending jobs
    conn.execute("CREATE INDEX idx_jobs_pending ON jobs(priority DESC) WHERE status = 'PENDING';")

    with conn:
        conn.executemany(
            "INSERT INTO jobs(status, priority) VALUES (?, ?)",
            [("DONE", 1)] * 5000 + [("PENDING", 10), ("PENDING", 5)],
        )

    plan = conn.execute(
        "EXPLAIN QUERY PLAN SELECT id FROM jobs WHERE status = 'PENDING' ORDER BY priority DESC;"
    ).fetchall()
    print("Partial index plan:", plan)
    conn.close()


if __name__ == "__main__":
    demo_partial_index()
```

---

### Scenario 22: Incremental `AUTO_VACUUM` vs Blocking Full `VACUUM`

Full `VACUUM` rewrites the entire database file, locking out all writers and requiring 2× free disk space. For large databases with frequent deletes, configure `PRAGMA auto_vacuum = INCREMENTAL` at table-creation time and reclaim pages in small batches.

```python
import sqlite3
import tempfile
from pathlib import Path


def demo_incremental_vacuum() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        db = Path(tmp) / "inc.db"
        conn = sqlite3.connect(db)
        # Must be set BEFORE creating any tables
        conn.execute("PRAGMA auto_vacuum = INCREMENTAL;")
        conn.execute("CREATE TABLE blobs(id INTEGER PRIMARY KEY, data BLOB);")
        with conn:
            conn.executemany("INSERT INTO blobs(data) VALUES (?)", [(b"x" * 4096,)] * 200)
        size_before = db.stat().st_size

        with conn:
            conn.execute("DELETE FROM blobs WHERE id <= 150;")
        # Reclaim up to 50 freelist pages without blocking indefinitely
        conn.execute("PRAGMA incremental_vacuum(50);")
        size_after = db.stat().st_size
        print(f"Size before={size_before}B -> after incremental_vacuum={size_after}B")
        conn.close()


if __name__ == "__main__":
    demo_incremental_vacuum()
```

---

### Scenario 23: `SQLModel` Partial `PATCH` Updates (`model_dump(exclude_unset=True)`)

```python
from sqlmodel import Field, Session, SQLModel, create_engine


class Item(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    name: str
    price_cents: int
    in_stock: bool = True


class ItemUpdate(SQLModel):
    name: str | None = None
    price_cents: int | None = None
    in_stock: bool | None = None


def patch_item(session: Session, item_id: int, patch: ItemUpdate) -> Item | None:
    db_item = session.get(Item, item_id)
    if not db_item:
        return None
    # exclude_unset=True ensures fields omitted by the client do NOT overwrite existing DB values with None
    update_data = patch.model_dump(exclude_unset=True)
    db_item.sqlmodel_update(update_data)
    session.add(db_item)
    session.commit()
    session.refresh(db_item)
    return db_item


if __name__ == "__main__":
    engine = create_engine("sqlite:///:memory:")
    SQLModel.metadata.create_all(engine)
    with Session(engine) as s:
        it = Item(name="Keyboard", price_cents=12900, in_stock=True)
        s.add(it)
        s.commit()
        s.refresh(it)

        updated = patch_item(s, it.id, ItemUpdate(price_cents=9900))
        print("Patched item:", updated)
```

---

### Scenario 24: `sqlite3.Row` & Dataclass Row Factory for Zero-ORM Speed

When you want fast, typed Python objects without SQLAlchemy ORM overhead, attach a custom `row_factory`.

```python
import sqlite3
from dataclasses import dataclass


@dataclass(slots=True)
class MetricRow:
    id: int
    name: str
    value: float


def metric_factory(cursor: sqlite3.Cursor, row: tuple) -> MetricRow:
    return MetricRow(*row)


if __name__ == "__main__":
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE m(id INTEGER PRIMARY KEY, name TEXT, value REAL);")
    conn.execute("INSERT INTO m VALUES (1, 'latency_ms', 12.4);")
    conn.row_factory = metric_factory
    rows = conn.execute("SELECT id, name, value FROM m;").fetchall()
    print("Typed dataclass row:", rows[0])
    conn.close()
```

---

### Scenario 25: `PRAGMA quick_check` & `FTS5` `integrity-check` CI Health Gate

```python
import sqlite3


def verify_database_health(conn: sqlite3.Connection, fts_table: str | None = None) -> bool:
    """Runs fast B-Tree and optional FTS5 integrity verification."""
    qc = conn.execute("PRAGMA quick_check;").fetchone()[0]
    if qc != "ok":
        raise RuntimeError(f"SQLite quick_check failed: {qc}")
    if fts_table:
        conn.execute(f"INSERT INTO {fts_table}({fts_table}) VALUES('integrity-check');")
    return True
```

---

### Scenario 26: Dual-Dialect Async Engine Factory (`aiosqlite` Local vs `asyncpg` Production)

```python
from sqlalchemy.ext.asyncio import AsyncEngine, create_async_engine
from sqlalchemy.pool import NullPool


def build_async_engine(database_url: str) -> AsyncEngine:
    """Configures pooling and timeouts appropriately for SQLite vs PostgreSQL."""
    if database_url.startswith("sqlite+aiosqlite"):
        return create_async_engine(
            database_url,
            connect_args={"timeout": 10.0},
            poolclass=NullPool,  # Avoids idle connections pinning WAL checkpoints
        )
    # PostgreSQL (asyncpg) production pool settings
    return create_async_engine(
        database_url,
        pool_size=20,
        max_overflow=10,
        pool_pre_ping=True,
        pool_recycle=1800,
    )
```

---

### Scenario 27: `PRAGMA optimize` Before Connection Close

SQLite's query planner relies on `sqlite_stat1` statistics to choose between competing indexes. Running `PRAGMA optimize` before closing long-lived connections automatically runs `ANALYZE` only on tables whose row counts changed significantly.

```python
import sqlite3


def close_with_optimize(conn: sqlite3.Connection) -> None:
    try:
        conn.execute("PRAGMA optimize;")
    finally:
        conn.close()
```


---

## Deep Dive: Recursive CTEs, `RETURNING` Queues, Query Timeouts & Testing Fixtures

### Scenario 28: Atomic Queue Pop with `UPDATE ... RETURNING` (SQLite 3.35+)

Eliminate separate `SELECT` + `UPDATE` round-trips when claiming a job from an embedded SQLite job queue.

```python
import sqlite3


def claim_next_job(conn: sqlite3.Connection, worker_id: str) -> tuple[int, str] | None:
    """Atomically claims the highest-priority pending job using RETURNING."""
    conn.execute("BEGIN IMMEDIATE;")
    try:
        row = conn.execute(
            """
            UPDATE jobs
            SET status = 'RUNNING', claimed_by = ?
            WHERE id = (
                SELECT id FROM jobs
                WHERE status = 'PENDING'
                ORDER BY priority DESC, id ASC
                LIMIT 1
            )
            RETURNING id, payload;
            """,
            (worker_id,),
        ).fetchone()
        conn.execute("COMMIT;")
        return row
    except Exception:
        conn.execute("ROLLBACK;")
        raise


if __name__ == "__main__":
    c = sqlite3.connect(":memory:", isolation_level=None)
    c.execute("CREATE TABLE jobs(id INTEGER PRIMARY KEY, status TEXT, priority INT, claimed_by TEXT, payload TEXT);")
    c.execute("INSERT INTO jobs(status, priority, payload) VALUES ('PENDING', 10, 'send-email'), ('PENDING', 5, 'cleanup');")
    print("Claimed:", claim_next_job(c, "worker-1"))
    print("Claimed:", claim_next_job(c, "worker-2"))
    print("Claimed:", claim_next_job(c, "worker-3"))
    c.close()
```

---

### Scenario 29: Recursive CTE (`WITH RECURSIVE`) for Tree & Graph Traversals

```python
import sqlite3


def demo_recursive_org_tree() -> None:
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE emp(id INT PRIMARY KEY, name TEXT, manager_id INT);")
    conn.executemany(
        "INSERT INTO emp VALUES (?, ?, ?)",
        [
            (1, "CEO", None),
            (2, "VP Eng", 1),
            (3, "Staff Eng", 2),
            (4, "Senior Eng", 3),
        ],
    )

    rows = conn.execute("""
        WITH RECURSIVE chain(id, name, depth, path) AS (
            SELECT id, name, 0, name FROM emp WHERE manager_id IS NULL
            UNION ALL
            SELECT e.id, e.name, c.depth + 1, c.path || ' -> ' || e.name
            FROM emp e
            JOIN chain c ON e.manager_id = c.id
        )
        SELECT depth, path FROM chain ORDER BY depth;
    """).fetchall()
    for depth, path in rows:
        print(f"depth={depth}: {path}")
    conn.close()


if __name__ == "__main__":
    demo_recursive_org_tree()
```

---

### Scenario 30: Killing Runaway Analytical Queries with `set_progress_handler()`

If user-supplied filters or complex `JOIN`s risk pegging a CPU core, `set_progress_handler(cb, N)` invokes your callback every `N` SQLite virtual machine opcodes. Returning non-zero aborts the query with `sqlite3.OperationalError: interrupted`.

```python
import sqlite3
import time


def execute_with_deadline(conn: sqlite3.Connection, sql: str, timeout_s: float = 0.25) -> list[tuple]:
    deadline = time.monotonic() + timeout_s

    def _check_timeout() -> int:
        return 1 if time.monotonic() > deadline else 0

    conn.set_progress_handler(_check_timeout, 10_000)
    try:
        return conn.execute(sql).fetchall()
    finally:
        # Always clear handler afterward so subsequent queries aren't penalized
        conn.set_progress_handler(None, 0)


if __name__ == "__main__":
    conn = sqlite3.connect(":memory:")
    try:
        # Deliberately expensive cross-join
        execute_with_deadline(
            conn,
            "WITH RECURSIVE r(x) AS (SELECT 1 UNION ALL SELECT x+1 FROM r WHERE x < 10000000) SELECT sum(x) FROM r;",
            timeout_s=0.05,
        )
    except sqlite3.OperationalError as exc:
        print("Query aborted cleanly:", exc)
    conn.close()
```

---

### Scenario 31: Window Functions (`ROW_NUMBER`, `LAG`, Running `SUM() OVER()`)

```python
import sqlite3


def demo_window_functions() -> None:
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE daily_rev(day TEXT, region TEXT, rev REAL);")
    conn.executemany(
        "INSERT INTO daily_rev VALUES (?, ?, ?)",
        [
            ("2025-01-01", "US", 100.0),
            ("2025-01-02", "US", 150.0),
            ("2025-01-03", "US", 120.0),
            ("2025-01-01", "EU", 80.0),
        ],
    )

    rows = conn.execute("""
        SELECT
            region,
            day,
            rev,
            SUM(rev) OVER (PARTITION BY region ORDER BY day) AS running_total,
            rev - LAG(rev, 1, rev) OVER (PARTITION BY region ORDER BY day) AS day_delta
        FROM daily_rev
        ORDER BY region, day;
    """).fetchall()
    for r in rows:
        print(r)
    conn.close()


if __name__ == "__main__":
    demo_window_functions()
```

---

### Scenario 32: Fast In-Memory `SQLModel` Test Fixture Using `StaticPool`

When testing `SQLModel` with `"sqlite:///:memory:"`, SQLAlchemy's default pool can open separate in-memory databases per connection unless `StaticPool` is used.

```python
import unittest
from sqlalchemy.pool import StaticPool
from sqlmodel import Field, Session, SQLModel, create_engine, select


class Widget(SQLModel, table=True):
    id: int | None = Field(default=None, primary_key=True)
    sku: str = Field(unique=True)


class TestWidgetStore(unittest.TestCase):
    def setUp(self) -> None:
        self.engine = create_engine(
            "sqlite:///:memory:",
            connect_args={"check_same_thread": False},
            poolclass=StaticPool,
        )
        SQLModel.metadata.create_all(self.engine)

    def tearDown(self) -> None:
        SQLModel.metadata.drop_all(self.engine)
        self.engine.dispose()

    def test_insert_and_query(self) -> None:
        with Session(self.engine) as session:
            session.add(Widget(sku="SKU-001"))
            session.commit()

        # Second session still sees the same :memory: DB thanks to StaticPool!
        with Session(self.engine) as session:
            found = session.exec(select(Widget).where(Widget.sku == "SKU-001")).one()
            self.assertEqual(found.sku, "SKU-001")


if __name__ == "__main__":
    unittest.main()
```

---

### Scenario 33: High-Throughput Batch Insert (`executemany` + Single Transaction vs Auto-Commit)

In SQLite, every individual `COMMIT` triggers an `fsync()` (~2–10 ms on SSD). Wrapping 10,000 inserts in **one** transaction vs 10,000 auto-commits is the difference between **0.02 seconds** and **45 seconds**.

```python
import sqlite3
import tempfile
import time
from pathlib import Path


def benchmark_batch_commit(n: int = 5000) -> None:
    with tempfile.TemporaryDirectory() as tmp:
        db = Path(tmp) / "bench.db"
        conn = sqlite3.connect(db)
        conn.execute("PRAGMA journal_mode=WAL;")
        conn.execute("PRAGMA synchronous=NORMAL;")
        conn.execute("CREATE TABLE pts(x INT, y INT);")

        t0 = time.perf_counter()
        with conn:
            conn.executemany("INSERT INTO pts VALUES (?, ?)", [(i, i * 2) for i in range(n)])
        elapsed = time.perf_counter() - t0
        print(f"Inserted {n:,} rows in single WAL transaction: {elapsed:.4f}s ({n / elapsed:,.0f} rows/s)")
        conn.close()


if __name__ == "__main__":
    benchmark_batch_commit()
```


---

### Scenario 34: `sa_column` Escape Hatch in `SQLModel` (Custom `DATETIME(timezone=True)` / `JSON` / `CheckConstraint`)

When `SQLModel`'s `Field(...)` isn't expressive enough (e.g., server-side `DEFAULT CURRENT_TIMESTAMP`, `CheckConstraint`, or PostgreSQL `JSONB`), use `Field(sa_column=Column(...))`. Note: do not pass `index=True` or `unique=True` to `Field()` when `sa_column` is set—put them inside `Column(...)` directly.

```python
from datetime import datetime, timezone
from sqlalchemy import JSON, CheckConstraint, Column, DateTime, func
from sqlmodel import Field, SQLModel


class AuditEvent(SQLModel, table=True):
    __table_args__ = (CheckConstraint("severity >= 1 AND severity <= 5", name="ck_severity_range"),)

    id: int | None = Field(default=None, primary_key=True)
    severity: int = Field(default=3)
    metadata_json: dict = Field(default_factory=dict, sa_column=Column(JSON, nullable=False))
    created_at: datetime = Field(
        default_factory=lambda: datetime.now(timezone.utc),
        sa_column=Column(DateTime(timezone=True), server_default=func.now(), nullable=False),
    )
```

---

### Scenario 35: Detecting & Recovering from `SQLITE_CORRUPT` via `.iterdump()`

If a power-loss or hardware fault corrupts a non-WAL database, `conn.iterdump()` can often salvage intact tables into a clean new SQLite file.

```python
import sqlite3
from pathlib import Path


def salvage_via_iterdump(corrupt_db: Path, clean_db: Path) -> None:
    src = sqlite3.connect(corrupt_db)
    dst = sqlite3.connect(clean_db)
    try:
        for sql_line in src.iterdump():
            dst.execute(sql_line)
        dst.commit()
    finally:
        src.close()
        dst.close()
```

---

### Scenario 36: Named Parameter Binding & Dynamic `IN (...)` Clause Safety

SQLite has a default `SQLITE_MAX_VARIABLE_NUMBER` limit (typically `32766` in modern SQLite, `999` in older builds). Never interpolate strings for `IN (...)`; use parameterized placeholders or chunk large lists.

```python
import sqlite3
from collections.abc import Iterable


def fetch_by_ids_chunked(
    conn: sqlite3.Connection, ids: Iterable[int], chunk_size: int = 500
) -> list[tuple]:
    id_list = list(ids)
    results: list[tuple] = []
    for i in range(0, len(id_list), chunk_size):
        batch = id_list[i : i + chunk_size]
        placeholders = ",".join("?" for _ in batch)
        rows = conn.execute(
            f"SELECT id, title FROM notes WHERE id IN ({placeholders});",
            batch,
        ).fetchall()
        results.extend(rows)
    return results
```

---

### Scenario 37: Production SQLite & `SQLModel` Pre-Flight Checklist

| Check | Target | Verification Command / Setting |
| :--- | :--- | :--- |
| Journal Mode | `wal` | `PRAGMA journal_mode;` -> `'wal'` |
| Synchronous Mode | `1` (`NORMAL`) | `PRAGMA synchronous;` -> `1` |
| Foreign Keys | `1` (`ON`) | `PRAGMA foreign_keys;` -> `1` |
| Busy Timeout | `>= 5000` ms | `PRAGMA busy_timeout;` -> `5000` |
| Write Transactions | `BEGIN IMMEDIATE` | Eliminates `DEFERRED` upgrade `SQLITE_BUSY` |
| Async Session | `expire_on_commit=False` | Prevents `MissingGreenlet` in `async def` routes |
| FTS5 Sync | `INSERT`/`UPDATE`/`DELETE` triggers + `integrity-check` | Prevents stale or corrupt inverted index |
| Backup Strategy | `conn.backup()` or `VACUUM INTO 'snap.db'` | Never `cp` a live `.db` without locking |


---

### Scenario 38: `VACUUM INTO` Atomic Snapshot Backups (SQLite 3.27+)

`VACUUM INTO 'snapshot.db'` creates a defragmented, standalone copy of a live WAL database in a single atomic SQL statement—ideal for scheduled S3 backups without stopping writers.

```python
import sqlite3
import tempfile
from pathlib import Path


def atomic_vacuum_snapshot(live_db: Path, snapshot_db: Path) -> None:
    if snapshot_db.exists():
        snapshot_db.unlink()
    with sqlite3.connect(live_db) as conn:
        conn.execute("VACUUM INTO ?;", (str(snapshot_db),))


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        live = Path(tmp) / "live.db"
        snap = Path(tmp) / "snap.db"
        with sqlite3.connect(live) as c:
            c.execute("PRAGMA journal_mode=WAL;")
            c.execute("CREATE TABLE t(id INTEGER PRIMARY KEY, v TEXT);")
            c.execute("INSERT INTO t(v) VALUES ('hello');")
        atomic_vacuum_snapshot(live, snap)
        with sqlite3.connect(snap) as c:
            print("Snapshot contents:", c.execute("SELECT * FROM t;").fetchall())
```

---

### Scenario 39: `sqlite3` `set_trace_callback` & Slow-Query Profiler

In staging/dev, log every SQL statement with its exact execution latency to catch N+1 queries and missing indexes before production.

```python
import sqlite3
import time


class SQLProfiler:
    def __init__(self, slow_ms: float = 5.0) -> None:
        self.slow_ms = slow_ms
        self._last_sql: str = ""
        self._t0: float = 0.0

    def trace_cb(self, sql: str) -> None:
        self._last_sql = sql
        self._t0 = time.perf_counter()

    def execute_timed(self, conn: sqlite3.Connection, sql: str, params: tuple = ()) -> list[tuple]:
        t0 = time.perf_counter()
        rows = conn.execute(sql, params).fetchall()
        dur_ms = (time.perf_counter() - t0) * 1000.0
        if dur_ms >= self.slow_ms:
            print(f"[SLOW SQL {dur_ms:.2f}ms] {sql}")
        return rows
```

---

### Scenario 40: `SQLModel` Read-Only Replica Routing (`Session` Bind Separation)

```python
from sqlmodel import Session, create_engine


def create_rw_ro_sessions(primary_url: str, replica_url: str) -> tuple[Session, Session]:
    """Separates write transactions (primary) from analytical reads (replica)."""
    primary_engine = create_engine(primary_url, pool_pre_ping=True)
    replica_engine = create_engine(replica_url, pool_pre_ping=True)
    return Session(primary_engine), Session(replica_engine)
```


---

### Scenario 41: `sqlite3` In-Memory URI Shared Cache (`file:memdb?mode=memory&cache=shared`)

When multiple threads or connections need to share a single in-memory SQLite database without using `StaticPool`, open it with `uri=True` and `cache=shared`.

```python
import sqlite3


def demo_shared_in_memory_uri() -> None:
    uri = "file:shared_analytics_db?mode=memory&cache=shared"
    conn_a = sqlite3.connect(uri, uri=True)
    conn_b = sqlite3.connect(uri, uri=True)
    try:
        conn_a.execute("CREATE TABLE kv(k TEXT PRIMARY KEY, v INT);")
        conn_a.execute("INSERT INTO kv VALUES ('hits', 99);")
        conn_a.commit()
        print("Conn B sees:", conn_b.execute("SELECT * FROM kv;").fetchall())
    finally:
        conn_a.close()
        conn_b.close()


if __name__ == "__main__":
    demo_shared_in_memory_uri()
```
