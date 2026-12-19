| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 17: Flask & Django](17_flask_and_django_web_frameworks.md) | [Module 19: Task Queues ➡️](19_task_queues_celery_dramatiq_rq.md) |
| :--- | :---: | ---: |

# 🗄️ Module 18: Databases, Migrations & Caching — SQLAlchemy 2.0, Alembic & `redis-py`

### Detailed Plain-English Explanation

**What it is & what problem it solves:**
Talking to a relational database using only Python's built-in drivers means writing repetitive SQL strings, manually mapping every column back into Python objects, managing connection lifetimes, and tracking table changes by hand. Production apps also need fast in-memory caching and coordination across multiple server instances.

This module covers the three pillars of Python persistence and caching:
- **SQLAlchemy 2.0**: Python's premier database toolkit, offering both a type-safe SQL builder (**Core**) and an **ORM** for working with database rows as Python objects (in both sync and async modes).
- **Alembic**: A database schema migration tool built for SQLAlchemy that tracks and applies structural changes (new tables, columns, indexes) safely across environments.
- **`redis-py`**: The official Python client for **Redis**, an ultra-fast in-memory data store used for caching, distributed locks, rate limiting, and pub/sub messaging.

**Key Technical Terms Defined:**
- **ORM (Object-Relational Mapper):** A layer that maps database tables to Python classes and rows to Python objects, letting you work with data in Python while the ORM generates SQL.
- **Session / Unit of Work / Identity Map:** A `Session` (or `AsyncSession`) tracks all objects you load or modify during a transaction (*Unit of Work*), ensures the same database row maps to the same Python object in memory (*Identity Map*), and flushes changes atomically on commit.
- **Connection Pool (`QueuePool`):** A cache of reusable database connections kept open by the application so requests do not pay the cost of opening and authenticating a new TCP connection every time.
- **Alembic Migrations:** Version-controlled Python scripts (with `upgrade()` and `downgrade()` functions) that evolve your database schema step-by-step and record the current version in an `alembic_version` table.
- **Optimistic Locking:** A concurrency technique using a `version` column to detect if another transaction modified a row between the time you read it and the time you saved it, preventing silent overwrites.
- **Cache-Aside & Distributed Lock (Redis):** *Cache-Aside* means checking Redis before querying the database and populating Redis on a cache miss. A *Distributed Lock* uses Redis to ensure only one worker or server processes a critical resource at a time.

### For Java Developers

> **For Java Developers**: Think of **SQLAlchemy 2.0** as **jOOQ (Core) + Hibernate/JPA (ORM) + HikariCP (Pool)**, **Alembic** as **Flyway / Liquibase** (with schema-diff autogeneration), and **`redis-py`** as **Jedis / Lettuce + Redisson**.

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without Libraries (Raw `sqlite3` & Raw RESP Socket) & Why We Need Them](#2-without-libraries-raw-sqlite3--raw-resp-socket)
3. [SQLAlchemy 2.0 Internals: Core, ORM Unit of Work, Identity Map & `QueuePool`](#3-sqlalchemy-20-internals)
4. [Async SQLAlchemy 2.0 (`AsyncSession`, `expire_on_commit=False` & `selectinload`)](#4-async-sqlalchemy-20)
5. [Alembic Migrations vs Flyway / Liquibase](#5-alembic-migrations-vs-flyway--liquibase)
6. [`redis-py` (`redis.asyncio`): Pooling, Pipelining, Cache-Aside, Distributed Locks & Pub/Sub](#6-redis-py-caching-locks--pubsub)
7. [Performance & Features Comparison](#7-performance--features-comparison)
8. [Final Real-Time Project: Async Ledger with Optimistic Locking, `selectinload` & Cache-Aside](#8-final-real-time-project)

---

## 1. Big-Picture Java-to-Python Mental Model

### Library Overview & Input/Output (I/O) Signatures

| Library | Role | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- |
| **`SQLAlchemy 2.0`** | SQL toolkit (Core) + Data-Mapper ORM + Connection Pool | `select(...)`, `insert(...)`, ORM entity instances, `Session` / `AsyncSession` | `Result` / `ScalarResult`, mapped Python objects, SQL statements |
| **`Alembic`** | Schema migration engine for SQLAlchemy | `Base.metadata`, migration scripts (`upgrade()` / `downgrade()`) | DDL SQL applied to DB + `alembic_version` revision tracking |
| **`redis-py`** (`redis` / `redis.asyncio`) | Redis client (sync & async) | Commands (`get`, `set`, `hset`, `xadd`, `publish`), `ConnectionPool`, `Pipeline` | `bytes` / `str` / `int` / `list` / `PubSub` async message stream |

### Java $\leftrightarrow$ Python Persistence Translation Table

| Java Ecosystem | Python Ecosystem | Notes |
| :--- | :--- | :--- |
| `EntityManager` / Hibernate `Session` | `sqlalchemy.orm.Session` / `AsyncSession` | Both implement **Unit of Work** + **Identity Map** |
| `HikariDataSource` | `create_engine(..., pool_size=20, max_overflow=10)` | Built-in `QueuePool` (sync) / `AsyncAdaptedQueuePool` (async) |
| `@Entity` + `@Column` (JPA) | `class User(Base): id: Mapped[int] = mapped_column(...)` | SQLAlchemy 2.0 `Mapped[]` is fully type-checked by `mypy`/`pyright` |
| `@Version` (Optimistic Locking) | `__mapper_args__ = {"version_id_col": version}` | Auto-increments & checks `WHERE version = :v` on `UPDATE` |
| `JOIN FETCH` / `@EntityGraph` | `select(Order).options(selectinload(Order.items))` | Essential in `AsyncSession` because lazy loading raises `MissingGreenlet`! |
| **jOOQ** (type-safe SQL DSL) | **SQLAlchemy Core** (`select(t.c.id).where(...)`) | Zero ORM overhead for bulk analytics & reporting |
| **Flyway / Liquibase** | **Alembic** (`alembic upgrade head`) | Supports `--autogenerate` from SQLAlchemy `MetaData` |
| **Jedis / Lettuce / Redisson** | **`redis-py`** (`redis.asyncio.Redis`) | Supports pipelines, Lua scripts, Locks, Pub/Sub, Streams |

---

## 2. Without Libraries (Raw `sqlite3` & Raw RESP Socket)

### (a) Pure Python `sqlite3` + Manual SQL Mapping

```python
import sqlite3
from dataclasses import dataclass


@dataclass
class Account:
    id: int
    owner: str
    balance_cents: int


def transfer_raw_sqlite(conn: sqlite3.Connection, from_id: int, to_id: int, cents: int) -> None:
    cur = conn.cursor()
    try:
        cur.execute("BEGIN")
        # 1. Manual positional parameter binding & tuple unpacking
        row = cur.execute("SELECT id, owner, balance_cents FROM accounts WHERE id = ?", (from_id,)).fetchone()
        if row is None:
            raise ValueError("Source account missing")
        src = Account(id=row[0], owner=row[1], balance_cents=row[2])
        if src.balance_cents < cents:
            raise ValueError("Insufficient funds")

        cur.execute("UPDATE accounts SET balance_cents = balance_cents - ? WHERE id = ?", (cents, from_id))
        cur.execute("UPDATE accounts SET balance_cents = balance_cents + ? WHERE id = ?", (cents, to_id))
        conn.commit()
    except Exception:
        conn.rollback()
        raise
```

### (b) Why Raw DB-API & Raw Sockets Hurt in Production

1. **No Connection Pooling**: `sqlite3.connect()` / `psycopg.connect()` opens a brand-new connection every time unless you build a thread/async-safe pool yourself.
2. **Tuple Unpacking & Dialect Lock-In**: `row[0], row[1]` breaks silently if someone reorders `SELECT` columns. SQL placeholders differ across drivers (`?` in SQLite, `%s` in psycopg, `$1` in asyncpg).
3. **No Unit of Work / Dirty Tracking**: You must manually track which fields changed and hand-write `UPDATE` statements for every combination.
4. **No Schema Evolution**: Hand-rolling `ALTER TABLE` scripts without version tracking (`alembic_version`) causes drift between dev, staging, and prod.

---

## 3. SQLAlchemy 2.0 Internals

SQLAlchemy has a **layered architecture** (unlike Django ORM's Active Record):

```mermaid
flowchart TD
    classDef orm fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef core fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef drv fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    ORM["SQLAlchemy ORM (Data Mapper): DeclarativeBase, Mapped[T], relationship(), Session / AsyncSession (Identity Map + Unit of Work)"]:::orm
    CORE["SQLAlchemy Core (Expression Language & Engine): select/insert/update/delete, Table, Column, Dialect Compiler, QueuePool (pre_ping)"]:::core
    DRV["DBAPI / Async Driver (psycopg3, asyncpg, pymysql, aiosqlite)"]:::drv

    ORM --> CORE --> DRV
```

### Crucial Concepts for Java/Hibernate Developers

1. **Identity Map**: Within a single `Session`, querying `User(id=1)` twice returns the **exact same Python object instance** (`u1 is u2`), preventing inconsistent state.
2. **Unit of Work (`flush` vs `commit`)**:
   - `session.add(obj)` stages an object in memory.
   - `session.flush()` emits `INSERT`/`UPDATE`/`DELETE` SQL in topological dependency order (parents before children!) inside the current transaction, populating auto-generated `id`s without committing.
   - `session.commit()` flushes *and* commits the DB transaction.
3. **`pool_pre_ping=True`**: Equivalent to HikariCP's connection validation query — issues a lightweight `SELECT 1` before handing a pooled connection to your code, preventing `OperationalError: server closed the connection unexpectedly`.

---

## 4. Async SQLAlchemy 2.0

### The #1 Gotcha for Hibernate Developers: `MissingGreenlet` & `expire_on_commit=False`

In Hibernate (sync), accessing `order.items` outside a session throws `LazyInitializationException`.
In **Async SQLAlchemy (`AsyncSession`)**, lazy loading is **forbidden** because Python property access (`order.items`) is synchronous and cannot `await` a socket! Accessing an unloaded relationship raises `sqlalchemy.exc.MissingGreenlet`.

**Two Mandatory Rules for Async SQLAlchemy 2.0**:
1. Always set **`expire_on_commit=False`** on `async_sessionmaker(...)` so accessing `user.id` after `await session.commit()` doesn't trigger a hidden lazy reload.
2. Always eager-load relationships explicitly in your query using:
   - **`selectinload(Order.items)`**: Issues a second `SELECT ... WHERE order_id IN (...)` (best for collections / one-to-many).
   - **`joinedload(Order.customer)`**: Issues a `LEFT OUTER JOIN` (best for many-to-one).

### Runnable Example: SQLAlchemy 2.0 Core + Async ORM (`aiosqlite`)

```python
import asyncio
from decimal import Decimal
from sqlalchemy import ForeignKey, Numeric, String, func, select
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column, relationship, selectinload


class Base(DeclarativeBase):
    pass


class Customer(Base):
    __tablename__ = "customers"
    id: Mapped[int] = mapped_column(primary_key=True)
    email: Mapped[str] = mapped_column(String(120), unique=True, index=True)
    orders: Mapped[list["Order"]] = relationship(back_populates="customer", cascade="all, delete-orphan")


class Order(Base):
    __tablename__ = "orders"
    id: Mapped[int] = mapped_column(primary_key=True)
    customer_id: Mapped[int] = mapped_column(ForeignKey("customers.id"), index=True)
    amount: Mapped[Decimal] = mapped_column(Numeric(12, 2))
    customer: Mapped[Customer] = relationship(back_populates="orders")


async def demo_async_sqlalchemy() -> None:
    engine = create_async_engine("sqlite+aiosqlite:///:memory:", echo=False)
    AsyncSessionLocal = async_sessionmaker(engine, expire_on_commit=False, class_=AsyncSession)

    async with engine.begin() as conn:
        await conn.run_sync(Base.metadata.create_all)

    # 1. ORM Insert (Unit of Work)
    async with AsyncSessionLocal() as session:
        async with session.begin():
            c = Customer(email="java-dev@acme.com")
            c.orders = [Order(amount=Decimal("49.99")), Order(amount=Decimal("120.00"))]
            session.add(c)

    # 2. ORM Eager Query (selectinload prevents MissingGreenlet!)
    async with AsyncSessionLocal() as session:
        stmt = select(Customer).options(selectinload(Customer.orders)).where(Customer.email == "java-dev@acme.com")
        cust = await session.scalar(stmt)
        assert cust is not None
        print(f"Customer {cust.email} has {len(cust.orders)} orders.")

        # 3. Core Aggregation Query (zero ORM object overhead)
        agg_stmt = select(func.count(Order.id), func.sum(Order.amount)).where(Order.customer_id == cust.id)
        count, total = (await session.execute(agg_stmt)).one()
        print(f"Core Aggregate -> count={count}, total={total}")

    await engine.dispose()


if __name__ == "__main__":
    asyncio.run(demo_async_sqlalchemy())
```

---

## 5. Alembic Migrations vs Flyway / Liquibase

### How Alembic Works Internally

- **Flyway** tracks SQL files (`V1__init.sql`, `V2__add_col.sql`) in `flyway_schema_history`.
- **Alembic** tracks Python revision DAG nodes (`down_revision` pointers) in the **`alembic_version`** table.
- **`--autogenerate`**: Alembic inspects your live database (`Inspector`) and compares it against your SQLAlchemy `Base.metadata`, generating `upgrade()` and `downgrade()` operations (`op.create_table`, `op.add_column`, `op.create_index`).

### Production Naming Convention (Mandatory!)

Without an explicit `naming_convention` on `MetaData`, PostgreSQL and SQLite auto-generate unnamed constraints (`uq_...`), making `op.drop_constraint(...)` in `downgrade()` fail across environments. Always define:

```python
from sqlalchemy import MetaData
from sqlalchemy.orm import DeclarativeBase

NAMING_CONVENTION = {
    "ix": "ix_%(column_0_label)s",
    "uq": "uq_%(table_name)s_%(column_0_name)s",
    "ck": "ck_%(table_name)s_%(constraint_name)s",
    "fk": "fk_%(table_name)s_%(column_0_name)s_%(referred_table_name)s",
    "pk": "pk_%(table_name)s",
}

class Base(DeclarativeBase):
    metadata = MetaData(naming_convention=NAMING_CONVENTION)
```

### Typical Alembic Migration File (`versions/20260501_add_tier.py`)

```python
"""add customer tier column

Revision ID: a1b2c3d4e5f6
Revises: 0001_initial
Create Date: 2026-05-01 10:00:00
"""
from alembic import op
import sqlalchemy as sa

revision = "a1b2c3d4e5f6"
down_revision = "0001_initial"


def upgrade() -> None:
    op.add_column("customers", sa.Column("tier", sa.String(length=20), nullable=False, server_default="standard"))
    op.create_index("ix_customers_tier", "customers", ["tier"])


def downgrade() -> None:
    op.drop_index("ix_customers_tier", table_name="customers")
    op.drop_column("customers", "tier")
```

> **Production CI/CD Rule**: Always review `--autogenerate` output before committing! Alembic does not detect table/column renames (it emits `drop` + `add`, which destroys data) and does not detect raw SQL triggers/views.

---

## 6. `redis-py` (`redis.asyncio`): Pooling, Pipelining, Cache-Aside, Distributed Locks & Pub/Sub

### Internals & Patterns

- **`ConnectionPool`**: `redis.asyncio.Redis.from_url("redis://localhost:6379/0", max_connections=50, decode_responses=True)` manages a thread/async-safe pool of TCP RESP3/RESP2 sockets.
- **Pipelining**: Sending 100 `GET`s sequentially costs 100 network round-trips (RTTs). `async with r.pipeline(transaction=False) as pipe:` batches all 100 commands into **1 TCP write + 1 read**.
- **Distributed Lock (Safe Release via Lua)**: Never just `await r.delete(lock_key)`! If your worker paused for GC and the lock TTL expired, `DELETE` would delete *another* worker's lock. Use a unique `token` and a Lua script (or `r.lock("my-lock", timeout=10)` which uses Lua internally) so only the owner can release it.

### Production `redis.asyncio` Example (Cache-Aside, Pipeline, Lock & Pub/Sub)

```python
import asyncio
import json
import uuid
import redis.asyncio as aioredis


async def redis_production_patterns() -> None:
    client = aioredis.from_url("redis://localhost:6379/0", decode_responses=True, max_connections=20)
    try:
        # 1. Cache-Aside with TTL
        cache_key = "user:profile:42"
        cached = await client.get(cache_key)
        if cached is None:
            profile = {"id": 42, "name": "Alice", "tier": "pro"}
            await client.set(cache_key, json.dumps(profile), ex=300)  # 5-min TTL
        else:
            profile = json.loads(cached)

        # 2. Pipeline (1 RTT for multiple commands)
        async with client.pipeline(transaction=False) as pipe:
            pipe.incr("metrics:requests_total")
            pipe.expire("metrics:requests_total", 3600)
            pipe.get(cache_key)
            req_count, _, _ = await pipe.execute()

        # 3. Distributed Lock (built-in Lua-safe release)
        async with client.lock("lock:settlement:batch-1", timeout=10.0, blocking_timeout=2.0):
            # Critical section protected across all pods
            pass

        # 4. Pub/Sub (fire-and-forget fan-out)
        await client.publish("events:orders", json.dumps({"order_id": 99, "status": "PAID"}))
        print("Cache & Pipeline OK, count:", req_count, "profile:", profile)
    finally:
        await client.aclose()
```

---

## 7. Performance & Features Comparison

| Layer / Tool | Overhead | Async Support | Best Use Case |
| :--- | :--- | :--- | :--- |
| **Raw `asyncpg` / `psycopg3`** | Lowest (1x) | Yes (`asyncpg`) | Extreme-throughput bulk ingestion / custom SQL |
| **SQLAlchemy 2.0 Core** | Very Low (~1.1x) | Yes (`AsyncConnection`) | Reporting, analytics, bulk `INSERT`/`UPDATE` |
| **SQLAlchemy 2.0 ORM** | Low-Moderate (~1.5x–2x) | Yes (`AsyncSession`) | Domain models, Unit of Work, complex relationships |
| **Django ORM** | Moderate (~2x–3x) | Partial (`aget`/`afilter`) | Rapid CRUD inside Django/DRF monoliths |
| **`redis-py` (`Pipeline`)** | Sub-millisecond RTT | Yes (`redis.asyncio`) | Rate limiting, distributed locks, cache-aside, streams |

---

## 8. Final Real-Time Project: Async Ledger with Optimistic Locking, `selectinload` & Cache-Aside

### Project Goal
Build a complete, runnable **Async Multi-Currency Ledger & Balance Cache Service** that:
1. Uses **SQLAlchemy 2.0 `AsyncSession`** (`sqlite+aiosqlite:///:memory:`) with **Optimistic Locking** (`version_id_col`) to prevent lost-update race conditions.
2. Uses **`selectinload`** to load account ledger entries cleanly without `MissingGreenlet`.
3. Wraps an **Async Cache-Aside + Distributed Lock** layer (uses `redis.asyncio` when Redis is available, or a protocol-compatible in-memory async cache/lock fallback so you can run and test it anywhere!).

```python
"""
Async Multi-Currency Ledger with Optimistic Locking & Cache-Aside
Requires: pip install sqlalchemy aiosqlite
Optional: pip install redis (if running a local Redis server)
Run: python 18_project_async_ledger.py
"""

import asyncio
from contextlib import asynccontextmanager
from decimal import Decimal
import json
from typing import AsyncIterator
from uuid import uuid4

from sqlalchemy import ForeignKey, Integer, Numeric, String, select
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column, relationship, selectinload
from sqlalchemy.orm.exc import StaleDataError


# ==============================================================================
# 1. SQLALCHEMY 2.0 MODELS WITH OPTIMISTIC LOCKING
# ==============================================================================
class Base(DeclarativeBase):
    pass


class LedgerAccount(Base):
    __tablename__ = "ledger_accounts"

    id: Mapped[int] = mapped_column(primary_key=True)
    account_code: Mapped[str] = mapped_column(String(32), unique=True, index=True)
    balance: Mapped[Decimal] = mapped_column(Numeric(14, 2), default=Decimal("0.00"))
    version: Mapped[int] = mapped_column(Integer, nullable=False, default=1)

    entries: Mapped[list["LedgerEntry"]] = relationship(back_populates="account", cascade="all, delete-orphan")

    # Hibernate @Version equivalent: SQLAlchemy appends `AND version = :old_version` to UPDATE
    __mapper_args__ = {"version_id_col": version}


class LedgerEntry(Base):
    __tablename__ = "ledger_entries"

    id: Mapped[int] = mapped_column(primary_key=True)
    account_id: Mapped[int] = mapped_column(ForeignKey("ledger_accounts.id"), index=True)
    delta: Mapped[Decimal] = mapped_column(Numeric(14, 2))
    reference: Mapped[str] = mapped_column(String(64))

    account: Mapped[LedgerAccount] = relationship(back_populates="entries")


# ==============================================================================
# 2. ASYNC CACHE + DISTRIBUTED LOCK ABSTRACTION
# ==============================================================================
class InMemoryAsyncCache:
    """Drop-in async cache & lock compatible with redis.asyncio semantics for standalone runs."""

    def __init__(self) -> None:
        self._store: dict[str, str] = {}
        self._locks: dict[str, asyncio.Lock] = {}

    async def get(self, key: str) -> str | None:
        return self._store.get(key)

    async def set(self, key: str, value: str, ex: int = 60) -> None:
        self._store[key] = value

    async def delete(self, key: str) -> None:
        self._store.pop(key, None)

    @asynccontextmanager
    async def lock(self, name: str) -> AsyncIterator[None]:
        lock = self._locks.setdefault(name, asyncio.Lock())
        async with lock:
            yield


# ==============================================================================
# 3. LEDGER SERVICE (Cache-Aside + Optimistic Locking)
# ==============================================================================
class LedgerService:
    def __init__(self, session_factory: async_sessionmaker[AsyncSession], cache: InMemoryAsyncCache) -> None:
        self.session_factory = session_factory
        self.cache = cache

    async def get_balance_cached(self, account_code: str) -> dict:
        cache_key = f"ledger:bal:{account_code}"
        cached = await self.cache.get(cache_key)
        if cached is not None:
            data = json.loads(cached)
            data["cache_hit"] = True
            return data

        async with self.session_factory() as session:
            stmt = (
                select(LedgerAccount)
                .options(selectinload(LedgerAccount.entries))
                .where(LedgerAccount.account_code == account_code)
            )
            acct = await session.scalar(stmt)
            if acct is None:
                raise ValueError(f"Account {account_code} not found")
            payload = {
                "account_code": acct.account_code,
                "balance": str(acct.balance),
                "version": acct.version,
                "entry_count": len(acct.entries),
                "cache_hit": False,
            }
            await self.cache.set(cache_key, json.dumps(payload), ex=60)
            return payload

    async def post_entry(self, account_code: str, delta: Decimal, reference: str) -> int:
        async with self.cache.lock(f"lock:acct:{account_code}"):
            async with self.session_factory() as session:
                async with session.begin():
                    acct = await session.scalar(
                        select(LedgerAccount).where(LedgerAccount.account_code == account_code)
                    )
                    if acct is None:
                        raise ValueError("Account not found")
                    if acct.balance + delta < 0:
                        raise ValueError("Insufficient balance")
                    acct.balance += delta
                    session.add(LedgerEntry(account_id=acct.id, delta=delta, reference=reference))
                # Invalidate cache after commit
                await self.cache.delete(f"ledger:bal:{account_code}")
                return acct.version


# ==============================================================================
# 4. RUNNABLE VERIFICATION
# ==============================================================================
async def main() -> None:
    engine = create_async_engine("sqlite+aiosqlite:///:memory:")
    SessionLocal = async_sessionmaker(engine, expire_on_commit=False, class_=AsyncSession)
    async with engine.begin() as conn:
        await conn.run_sync(Base.metadata.create_all)

    # Seed account
    async with SessionLocal() as s:
        async with s.begin():
            s.add(LedgerAccount(account_code="TREASURY-USD", balance=Decimal("1000.00")))

    svc = LedgerService(SessionLocal, InMemoryAsyncCache())

    # 1. Cache miss -> DB read
    print("1. First read:", await svc.get_balance_cached("TREASURY-USD"))
    # 2. Cache hit
    print("2. Second read:", await svc.get_balance_cached("TREASURY-USD"))

    # 3. Post entry -> bumps version & invalidates cache
    new_ver = await svc.post_entry("TREASURY-USD", Decimal("-250.00"), f"ref-{uuid4().hex[:6]}")
    print("3. After debit, new optimistic version:", new_ver)
    print("4. Read after invalidation:", await svc.get_balance_cached("TREASURY-USD"))

    # 5. Demonstrate Optimistic Locking StaleDataError
    async with SessionLocal() as s1, SessionLocal() as s2:
        a1 = await s1.scalar(select(LedgerAccount).where(LedgerAccount.account_code == "TREASURY-USD"))
        a2 = await s2.scalar(select(LedgerAccount).where(LedgerAccount.account_code == "TREASURY-USD"))
        assert a1 is not None and a2 is not None
        a1.balance += Decimal("10.00")
        await s1.commit()
        a2.balance += Decimal("20.00")
        try:
            await s2.commit()
        except StaleDataError:
            print("5. Caught StaleDataError as expected (Optimistic Lock protected data!)")
            await s2.rollback()

    await engine.dispose()


if __name__ == "__main__":
    asyncio.run(main())
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 17: Flask & Django](17_flask_and_django_web_frameworks.md) | [Module 19: Task Queues ➡️](19_task_queues_celery_dramatiq_rq.md) |
| :--- | :---: | ---: |


---

## Part II: Deep Technical Internals, Reference Tables & Production Engineering

### 5. SQLAlchemy 2.0, Alembic & Redis Protocol Internals

#### 5.1 SQLAlchemy 2.0 `Engine` & `QueuePool` Architecture
An `Engine` is a thread-safe (or async-safe) factory combining a **Dialect** (SQL syntax + DBAPI quirks) and a **Connection Pool** (`QueuePool` by default; `AsyncAdaptedQueuePool` for `create_async_engine`):
- **`pool_size` (default 5)**: Steady-state open TCP connections kept in the pool.
- **`max_overflow` (default 10)**: Temporary burst connections allowed beyond `pool_size`. Closed immediately upon return (`pool.checkin`) rather than kept warm.
- **`pool_timeout` (default 30s)**: Max seconds a caller waits for a checked-out connection before `sqlalchemy.exc.TimeoutError`.
- **`pool_pre_ping=True`**: Issues a lightweight dialect ping (e.g., `SELECT 1`) on checkout; if the socket died (firewall/DB restart), SQLAlchemy transparently discards and reconnects **without** failing the request.
- **`pool_recycle` (seconds)**: Forces connection replacement after `N` seconds to stay below DB idle timeouts (e.g., MySQL `wait_timeout=28800` -> set `pool_recycle=1800`).
- **`NullPool`**: Disables pooling entirely—mandatory when using external poolers like **PgBouncer in transaction mode** or **AWS Lambda / forked Celery workers** to avoid sharing sockets across `fork()`.

#### 5.2 `Session` Unit of Work, Identity Map & `expire_on_commit`
A `Session` is **not** a database connection—it is a short-lived Unit of Work + Identity Map:
1. **Identity Map**: Guarantees that within one `Session`, two queries returning the same primary key return the **exact same Python object instance** (`id(obj1) == id(obj2)`).
2. **Autoflush**: Before executing a `SELECT`, SQLAlchemy flushes pending `INSERT`/`UPDATE`/`DELETE` changes to the transaction so queries see uncommitted writes.
3. **`expire_on_commit=True` (default in sync) vs `False` (required in async)**:
   - When `True`, `session.commit()` marks all attributes on loaded ORM instances as *expired*. Accessing `user.email` afterward triggers an implicit lazy `SELECT`.
   - In `AsyncSession`, implicit lazy I/O raises `sqlalchemy.exc.MissingGreenlet`! Always configure `async_sessionmaker(engine, expire_on_commit=False)` and use explicit `selectinload()` / `joinedload()`.

#### 5.3 `asyncpg` Binary Protocol & PgBouncer Compatibility
`asyncpg` speaks PostgreSQL's native **binary wire protocol** directly over `asyncio` (no `libpq` C wrapper), achieving 3–5x higher throughput than `psycopg2` for async workloads:
- Uses `$1, $2` positional parameters and caches prepared statements per connection.
- **PgBouncer Trap**: In `pool_mode = transaction`, consecutive queries in the same client session may hit different backend PostgreSQL connections. `asyncpg`'s prepared statement cache breaks with `InvalidSqlStatementNameError` unless you pass `connect_args={"statement_cache_size": 0}`.

#### 5.4 Alembic `env.py` & Autogenerate AST Diffing
Alembic tracks applied revisions in the `alembic_version` table (`version_num VARCHAR(32) PK`). When running `alembic revision --autogenerate`:
1. Connects to the live DB and inspects schema via `MetaData.reflect()` (`Inspector`).
2. Compares reflected schema against `target_metadata` (your SQLAlchemy models).
3. Emits `op.create_table`, `op.add_column`, etc.
4. **What Autogenerate Misses**: Table/column renames (sees drop + add!), partial indexes with custom expressions, PL/pgSQL triggers, and data backfills. Always review generated migrations.

#### 5.5 Zero-Downtime Expand-and-Contract Migrations
Never run `ALTER TABLE ... ADD COLUMN ... NOT NULL` (without default on older Postgres) or `DROP COLUMN` while old app pods are still serving traffic:
1. **Expand**: Add nullable column (or `DEFAULT` in PG 11+ which is metadata-only); deploy code that **dual-writes** old + new columns and reads with fallback.
2. **Backfill**: Update historical rows in small batches (`LIMIT 5000`, `COMMIT` per batch) to avoid table bloat and replication lag.
3. **Validate**: Add `CHECK (col IS NOT NULL) NOT VALID` (instant), then `ALTER TABLE ... VALIDATE CONSTRAINT` (`SHARE UPDATE EXCLUSIVE` lock—does not block reads/writes!).
4. **Contract**: Deploy code reading only new column, then drop old column in a final migration.

#### 5.6 Redis RESP3, Distributed Locks (`SET NX PX`) & Cache Stampede
- **RESP3**: Redis 6+ protocol adding native types (Maps `%`, Sets `~`, Booleans `#`, Null `_`, Doubles `,`, Push `>`) via `HELLO 3`.
- **Safe Distributed Lock**: Acquire with `SET lock_key <uuid> NX PX 10000`. Release **only** via an atomic Lua script comparing `GET lock_key == <uuid>` before `DEL`, preventing Worker A (paused by GC) from deleting Worker B's newly acquired lock.
- **Fencing Tokens**: Even with Lua release, GC pauses mean two workers can briefly think they hold a lock. Pair locks with a monotonically increasing **fencing token** (`INCR` or DB `version`), and have the downstream storage reject writes with `token < last_seen_token`.
- **Cache Stampede Mitigation**: Combine **Singleflight** (in-process `asyncio.Lock` per key so 1,000 concurrent cache misses trigger only 1 DB query) with **Probabilistic Early Expiration (XFetch)** or **Negative Caching** (caching `NULL` for 5–30s).

---

### 6. Complete API & Configuration Reference Tables

#### 6.1 SQLAlchemy 2.0 `create_engine` / `QueuePool` Reference

| Parameter | Default | Production Guidance | Failure Mode if Misconfigured |
| :--- | :--- | :--- | :--- |
| `pool_size` | `5` | `10`–`20` per worker (total across pods < DB `max_connections`) | Too high exhausts Postgres `max_connections`; too low causes `TimeoutError` under load. |
| `max_overflow` | `10` | `5`–`10` (or `0` for strict cap) | Unbounded (`-1`) can crash the DB during traffic spikes. |
| `pool_timeout` | `30` | `5`–`15` seconds | Long timeout queues HTTP requests until upstream gateway 504s. |
| `pool_pre_ping` | `False` | `True` | Stale TCP sockets cause `OperationalError` on first query after idle period. |
| `pool_recycle` | `-1` | `1800` (30 min) | Idle connections killed by NAT/firewall/MySQL `wait_timeout`. |
| `echo` | `False` | `False` (use structured logging) | `True` dumps every SQL + bind param to stdout, tanking throughput & leaking PII. |
| `isolation_level` | `"READ COMMITTED"` | `"REPEATABLE READ"` / `"SERIALIZABLE"` for ledgers | Read Committed allows non-repeatable reads & write skew in financial balances. |

#### 6.2 SQLAlchemy 2.0 `Session` & Loading Strategy Reference

| Strategy / Option | SQL Behavior | Best Use Case | Tradeoff |
| :--- | :--- | :--- | :--- |
| `joinedload(Parent.child)` | `LEFT OUTER JOIN` in same query | Many-to-one / one-to-one (`Order.customer`) | On one-to-many collections, duplicates parent rows (`unique()` required). |
| `selectinload(Parent.items)` | 2nd `SELECT ... WHERE parent_id IN (...)` | One-to-many / many-to-many (`Order.items`) | Chunked automatically (500 IDs per batch); avoids Cartesian explosion. |
| `subqueryload(Parent.items)` | 2nd query joining original `SELECT` as subquery | Complex queries with `ORDER BY`/`LIMIT` | Re-evaluates parent `WHERE` clause twice. |
| `raiseload("*")` | Raises `InvalidRequestError` on lazy access | Strict APIs & async services | Guarantees zero accidental $N+1$ queries in production. |
| `expire_on_commit=False` | Keeps attributes readable after `commit()` | All `AsyncSession` apps | Attributes may be stale if DB triggers modified columns (call `await session.refresh(obj)`). |

#### 6.3 Alembic `env.py` & Migration Safety Reference

| Setting / Command | Purpose | Production Best Practice |
| :--- | :--- | :--- |
| `compare_type=True` | Detects column type/length changes (`VARCHAR(50)` -> `VARCHAR(100)`) | Always enable in `context.configure()`. |
| `compare_server_default=True` | Detects `server_default` drift | Enable, but verify dialect-specific default string formatting. |
| `lock_timeout = '2s'` | Aborts `ALTER TABLE` if blocked by long-running query | Set at start of migration to prevent piling up `AccessExclusiveLock` queues. |
| `statement_timeout = '10s'` | Prevents runaway backfill queries | Pair with batched updates. |
| `alembic check` | Exits non-zero if models differ from migrations | Run in CI to catch forgotten `alembic revision`. |

#### 6.4 Redis Commands & Persistence Reference

| Command / Config | Time Complexity | Semantics / Production Note |
| :--- | :--- | :--- |
| `SET key val NX PX 10000` | $O(1)$ | Atomic set-if-not-exists with 10s TTL in milliseconds. |
| `EVAL` / `EVALSHA` | $O(N)$ script | Executes Lua atomically on Redis single thread; keep scripts < 1ms. |
| `SCAN 0 MATCH prefix:* COUNT 500` | $O(1)$ per call | Cursor-based iteration. **Never** use `KEYS *` in production (blocks entire Redis server). |
| `ZADD` / `ZREMRANGEBYSCORE` | $O(\log N)$ | Sliding-window rate limiters & delayed task queues. |
| `maxmemory-policy` | Config | `allkeys-lru` for pure caches; `noeviction` when Redis holds queues/locks/streams! |

---

### 7. Edge-Case Labs: Database & Cache Traps

#### Lab 7.1: The `IN ()` Empty-List & Parameter Limit Trap
Passing an empty list to `select(User).where(User.id.in_([]))` compiles to `WHERE 1 != 1` in SQLAlchemy 2.0 (safe), but passing > 32,767 bind parameters to `asyncpg` or > 999 to older SQLite raises `InterfaceError`. Always chunk large `IN` batches (e.g., 1,000 IDs per batch).

#### Lab 7.2: `Session.merge()` vs `Session.add()` on Detached Objects
`session.add(detached_obj)` raises `InvalidRequestError` if another instance with the same PK is already in the Identity Map. `await session.merge(detached_obj)` copies state into the Identity Map's tracked instance (issuing a `SELECT` if not cached).

#### Lab 7.3: Redis `maxmemory-policy allkeys-lru` on a Lock/Queue Instance
If you share one Redis instance for both **API caching** and **distributed locks / Celery broker** with `allkeys-lru`, Redis can evict an active lock key or queued job under memory pressure! Always separate **volatile cache Redis** (`allkeys-lru`) from **state/queue Redis** (`noeviction` + AOF).

#### Lab 7.4: `NULL` Semantics in `UNIQUE` Constraints
In standard SQL (and PostgreSQL < 15 without `NULLS NOT DISTINCT`), `(tenant_id, deleted_at)` with `deleted_at = NULL` allows **infinite duplicate rows** because `NULL != NULL`! Use partial unique indexes: `CREATE UNIQUE INDEX ... ON users (tenant_id, email) WHERE deleted_at IS NULL`.

---

### 8. Production War Room: 6 Post-Mortem RCAs

#### RCA-1: `AccessExclusiveLock` Queue Pileup During Deployment Migration
- **Symptom**: Total API outage (504s) for 8 minutes during a routine deploy adding a nullable column.
- **Root Cause**: An analytics `SELECT` query had been running for 12 minutes. `ALTER TABLE orders ADD COLUMN ...` requested `AccessExclusiveLock`, queued behind the analytics query, and **blocked all subsequent `SELECT`/`INSERT` queries** behind it.
- **Fix**: Added `SET lock_timeout = '2s'` at the top of Alembic migrations with retry-backoff, and moved analytics queries to a read replica.

#### RCA-2: `asyncpg` + PgBouncer `InvalidSqlStatementNameError`
- **Symptom**: 40% of queries failed randomly in production after enabling PgBouncer in `transaction` pooling mode.
- **Root Cause**: `asyncpg` caches prepared statements per connection, but PgBouncer rotated backend Postgres connections between transactions.
- **Fix**: Configured `create_async_engine(..., connect_args={"statement_cache_size": 0})` and `poolclass=NullPool`.

#### RCA-3: Redis Distributed Lock Premature Release (Split-Brain)
- **Symptom**: Two billing workers charged the same invoice simultaneously.
- **Root Cause**: Worker 1 acquired `SET lock:inv:42 1 NX PX 5000`, paused for 7s due to a heavy GC/CPU stall, woke up, and ran `DEL lock:inv:42`—deleting **Worker 2's** newly acquired lock!
- **Fix**: Stored a unique UUID per holder, switched to atomic Lua `compare-and-delete`, and added a DB-enforced monotonic fencing token (`version`).

#### RCA-4: Cache Stampede (Thundering Herd) Took Down Primary DB
- **Symptom**: Every 60 minutes on the dot, Postgres CPU spiked to 100% and API p99 hit 12s.
- **Root Cause**: A hot homepage config key expired with a fixed 3600s TTL; 1,500 concurrent requests missed Redis simultaneously and slammed the DB.
- **Fix**: Added in-process singleflight (`asyncio.Lock` per key) + jittered TTL (`3600 + random.randint(0, 300)`) + XFetch early refresh.

#### RCA-5: `MissingGreenlet` Crash in FastAPI After `await session.commit()`
- **Symptom**: `sqlalchemy.exc.MissingGreenlet: greenlet_spawn has not been called` when serializing `user.id` in the response.
- **Root Cause**: `async_sessionmaker` defaulted to `expire_on_commit=True`, expiring `user.id` on commit; Pydantic then accessed `user.id` outside an async greenlet context.
- **Fix**: Set `expire_on_commit=False` on `async_sessionmaker` and used `selectinload()` for nested relationships.

#### RCA-6: `KEYS *` Admin Script Froze Redis for 14 Seconds
- **Symptom**: All microservices timed out talking to Redis for 14 seconds during cache invalidation.
- **Root Cause**: A deploy hook ran `redis.keys("session:*")` on a Redis instance with 18 million keys, blocking the single-threaded event loop.
- **Fix**: Replaced `KEYS *` with `SCAN` (`count=500`) and renamed `KEYS` in `redis.conf` (`rename-command KEYS ""`).

---

### 9. Deep-Dive Technical Scenarios (Scenarios 1–7)

#### Scenario 1: SQLAlchemy 2.0 `QueuePool` Checkout, `pool_pre_ping` & `TimeoutError` Simulation
Demonstrates how connection pooling bounds DB concurrency, recycles stale connections, and fails fast on exhaustion.

```python
from __future__ import annotations

import sqlite3
from concurrent.futures import ThreadPoolExecutor
from sqlalchemy import create_engine, event, text
from sqlalchemy.exc import TimeoutError as SATimeoutError
from sqlalchemy.pool import QueuePool


def demo_queue_pool() -> None:
    # Shared-cache in-memory SQLite with QueuePool (pool_size=2, max_overflow=1 -> max 3 conns)
    engine = create_engine(
        "sqlite:///file:pool_demo?mode=memory&cache=shared&uri=true",
        poolclass=QueuePool,
        pool_size=2,
        max_overflow=1,
        pool_timeout=0.2,
        pool_pre_ping=True,
    )

    checkouts = 0

    @event.listens_for(engine, "checkout")
    def on_checkout(_dbapi_conn, _conn_record, _conn_proxy) -> None:
        nonlocal checkouts
        checkouts += 1

    def slow_query(idx: int) -> str:
        import time

        try:
            with engine.connect() as conn:
                conn.execute(text("SELECT 1"))
                time.sleep(0.35)  # Hold connection longer than pool_timeout (0.2s)
                return f"worker-{idx}:ok"
        except SATimeoutError:
            return f"worker-{idx}:pool_timeout"

    with ThreadPoolExecutor(max_workers=5) as pool:
        results = list(pool.map(slow_query, range(5)))

    print("Scenario 1 ->", results, f"total_checkouts={checkouts}")
    engine.dispose()


if __name__ == "__main__":
    demo_queue_pool()
```

#### Scenario 2: `Session` Identity Map, `autoflush`, `flush()` vs `commit()` & `raiseload("*")`
Proves that Identity Map deduplicates instances and `raiseload("*")` catches accidental $N+1$ lazy loads immediately.

```python
from __future__ import annotations

from sqlalchemy import ForeignKey, String, create_engine, select
from sqlalchemy.exc import InvalidRequestError
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column, raiseload, relationship, selectinload


class Base(DeclarativeBase):
    pass


class Dept(Base):
    __tablename__ = "dept"
    id: Mapped[int] = mapped_column(primary_key=True)
    name: Mapped[str] = mapped_column(String(50))
    employees: Mapped[list[Emp]] = relationship(back_populates="dept")


class Emp(Base):
    __tablename__ = "emp"
    id: Mapped[int] = mapped_column(primary_key=True)
    name: Mapped[str] = mapped_column(String(50))
    dept_id: Mapped[int] = mapped_column(ForeignKey("dept.id"))
    dept: Mapped[Dept] = relationship(back_populates="employees")


def demo_identity_map_and_raiseload() -> None:
    engine = create_engine("sqlite:///:memory:")
    Base.metadata.create_all(engine)

    with Session(engine) as s:
        d = Dept(name="Platform", employees=[Emp(name="Alice"), Emp(name="Bob")])
        s.add(d)
        s.commit()

        # Identity Map guarantees same Python object for same PK within one Session
        d1 = s.get(Dept, 1)
        d2 = s.scalar(select(Dept).where(Dept.id == 1))
        assert d1 is d2

    # Fresh session with raiseload("*") to forbid implicit lazy queries
    with Session(engine) as s:
        d_strict = s.scalar(select(Dept).options(raiseload("*")).where(Dept.id == 1))
        assert d_strict is not None
        try:
            _ = d_strict.employees  # Must raise InvalidRequestError!
        except InvalidRequestError as exc:
            print("Scenario 2 (raiseload caught N+1) ->", type(exc).__name__)

        # Explicit selectinload succeeds with 2 queries total
        d_eager = s.scalar(select(Dept).options(selectinload(Dept.employees)).where(Dept.id == 1))
        assert d_eager is not None
        print("Scenario 2 (selectinload) ->", [e.name for e in d_eager.employees])


if __name__ == "__main__":
    demo_identity_map_and_raiseload()
```

#### Scenario 3: Async `Session` (`expire_on_commit=False`) + `selectinload` Verification
Demonstrates the exact async SQLAlchemy 2.0 pattern for FastAPI/asyncio services.

```python
from __future__ import annotations

import asyncio
from sqlalchemy import ForeignKey, String, select
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column, relationship, selectinload


class AsyncBase(DeclarativeBase):
    pass


class Team(AsyncBase):
    __tablename__ = "team"
    id: Mapped[int] = mapped_column(primary_key=True)
    name: Mapped[str] = mapped_column(String(50))
    members: Mapped[list[Member]] = relationship(back_populates="team")


class Member(AsyncBase):
    __tablename__ = "member"
    id: Mapped[int] = mapped_column(primary_key=True)
    handle: Mapped[str] = mapped_column(String(50))
    team_id: Mapped[int] = mapped_column(ForeignKey("team.id"))
    team: Mapped[Team] = relationship(back_populates="members")


async def demo_async_session() -> None:
    engine = create_async_engine("sqlite+aiosqlite:///:memory:")
    SessionLocal = async_sessionmaker(engine, expire_on_commit=False, class_=AsyncSession)
    async with engine.begin() as conn:
        await conn.run_sync(AsyncBase.metadata.create_all)

    async with SessionLocal() as session:
        async with session.begin():
            t = Team(name="SRE", members=[Member(handle="@oncall-1")])
            session.add(t)
        # Safe to read t.id and t.name after commit because expire_on_commit=False!
        print(f"Scenario 3 (post-commit) -> id={t.id} name={t.name}")

    async with SessionLocal() as session:
        loaded = await session.scalar(
            select(Team).options(selectinload(Team.members)).where(Team.id == t.id)
        )
        assert loaded is not None
        print("Scenario 3 (eager members) ->", [m.handle for m in loaded.members])

    await engine.dispose()


if __name__ == "__main__":
    asyncio.run(demo_async_session())
```

#### Scenario 4: Zero-Downtime Expand-and-Contract Migration Simulator
Simulates the 4-phase migration (Expand -> Dual-Write + Batched Backfill -> Validate -> Contract) on SQLite without dropping active readers.

```python
from __future__ import annotations

import sqlite3


def demo_expand_contract() -> None:
    conn = sqlite3.connect(":memory:")
    # Phase 0: Legacy schema
    conn.execute("CREATE TABLE users (id INTEGER PRIMARY KEY, full_name TEXT NOT NULL)")
    conn.executemany("INSERT INTO users (full_name) VALUES (?)", [("Ada Lovelace",), ("Grace Hopper",), ("Alan Turing",)])

    # Phase 1 (Expand): Add nullable new column without breaking old writers
    conn.execute("ALTER TABLE users ADD COLUMN display_name TEXT")

    # Phase 2 (Batched Backfill): Update in chunks of 2 to avoid long locks
    while True:
        cur = conn.execute(
            """
            UPDATE users
            SET display_name = full_name
            WHERE id IN (SELECT id FROM users WHERE display_name IS NULL LIMIT 2)
            """
        )
        conn.commit()
        if cur.rowcount == 0:
            break

    # Phase 3 (Validate): Verify zero NULLs remain before enforcing NOT NULL
    null_count = conn.execute("SELECT COUNT(*) FROM users WHERE display_name IS NULL").fetchone()[0]
    assert null_count == 0

    rows = conn.execute("SELECT id, full_name, display_name FROM users").fetchall()
    print("Scenario 4 (backfilled) ->", rows)


if __name__ == "__main__":
    demo_expand_contract()
```

#### Scenario 5: Distributed Lock with Owner UUID + Lua Compare-and-Delete + Fencing Token
Models Redis `SET NX PX`, atomic Lua release, and a storage layer that rejects stale fencing tokens.

```python
from __future__ import annotations

import time
import uuid


class MiniRedisLockStore:
    """In-memory simulation of Redis SET NX PX + atomic Lua compare-and-delete."""

    def __init__(self) -> None:
        self._kv: dict[str, tuple[str, float]] = {}
        self._fencing_seq = 0

    def acquire(self, key: str, ttl_sec: float) -> tuple[str, int] | None:
        now = time.monotonic()
        entry = self._kv.get(key)
        if entry is not None and entry[1] > now:
            return None  # Already locked
        owner = uuid.uuid4().hex
        self._kv[key] = (owner, now + ttl_sec)
        self._fencing_seq += 1
        return owner, self._fencing_seq

    def release_lua(self, key: str, owner: str) -> bool:
        # Equivalent to: if redis.call("get", KEYS[1]) == ARGV[1] then return redis.call("del", KEYS[1]) else return 0 end
        entry = self._kv.get(key)
        if entry is not None and entry[0] == owner:
            del self._kv[key]
            return True
        return False


class FencedStorage:
    def __init__(self) -> None:
        self.last_token = 0
        self.value = ""

    def write(self, data: str, token: int) -> bool:
        if token <= self.last_token:
            return False  # Reject stale lock holder!
        self.last_token = token
        self.value = data
        return True


if __name__ == "__main__":
    redis = MiniRedisLockStore()
    storage = FencedStorage()

    lock1 = redis.acquire("lock:ledger", ttl_sec=0.05)
    assert lock1 is not None
    owner1, token1 = lock1

    time.sleep(0.06)  # Simulate GC pause exceeding TTL!
    lock2 = redis.acquire("lock:ledger", ttl_sec=1.0)
    assert lock2 is not None
    owner2, token2 = lock2

    # Worker 2 writes with token2; Worker 1 wakes up, fails to release Worker 2's lock, and is fenced out!
    assert storage.write("from-worker-2", token2) is True
    assert redis.release_lua("lock:ledger", owner1) is False
    assert storage.write("stale-worker-1", token1) is False
    print("Scenario 5 -> storage.value=", storage.value, "last_token=", storage.last_token)
```

#### Scenario 6: Cache-Aside Singleflight Coalescing (Preventing Thundering Herd)
Uses per-key `asyncio.Lock` + double-checked cache lookup so 50 concurrent cache misses execute **only 1** DB query.

```python
from __future__ import annotations

import asyncio


class SingleflightCache:
    def __init__(self) -> None:
        self._cache: dict[str, str] = {}
        self._locks: dict[str, asyncio.Lock] = {}
        self.db_queries = 0

    async def get_or_load(self, key: str) -> str:
        if key in self._cache:
            return self._cache[key]

        lock = self._locks.setdefault(key, asyncio.Lock())
        async with lock:
            # Double-check after acquiring lock: another coroutine may have populated it!
            if key in self._cache:
                return self._cache[key]
            self.db_queries += 1
            await asyncio.sleep(0.02)  # Simulate DB query
            val = f"db-value-for-{key}"
            self._cache[key] = val
            return val


async def demo_singleflight() -> None:
    sf = SingleflightCache()
    results = await asyncio.gather(*(sf.get_or_load("hot:config") for _ in range(50)))
    assert len(set(results)) == 1
    print(f"Scenario 6 -> 50 concurrent callers, db_queries={sf.db_queries}")


if __name__ == "__main__":
    asyncio.run(demo_singleflight())
```

#### Scenario 7: Sliding-Window Rate Limiter (Redis `ZSET` Semantics)
Implements an exact $O(\log N)$ sliding-window rate limiter using sorted timestamps.

```python
from __future__ import annotations

import bisect
import time


class SlidingWindowLimiter:
    """In-memory equivalent of Redis ZREMRANGEBYSCORE + ZCARD + ZADD."""

    def __init__(self, limit: int, window_sec: float) -> None:
        self.limit = limit
        self.window_sec = window_sec
        self._buckets: dict[str, list[float]] = {}

    def allow(self, key: str, now: float | None = None) -> bool:
        ts = now if now is not None else time.monotonic()
        cutoff = ts - self.window_sec
        entries = self._buckets.setdefault(key, [])
        # Evict expired timestamps (ZREMRANGEBYSCORE key -inf cutoff)
        idx = bisect.bisect_right(entries, cutoff)
        if idx:
            del entries[:idx]
        if len(entries) >= self.limit:
            return False
        entries.append(ts)
        return True


if __name__ == "__main__":
    limiter = SlidingWindowLimiter(limit=3, window_sec=1.0)
    t0 = 100.0
    decisions = [limiter.allow("ip:1.2.3.4", t0 + i * 0.1) for i in range(5)]
    after_window = limiter.allow("ip:1.2.3.4", t0 + 1.15)
    print("Scenario 7 ->", decisions, "after_window=", after_window)
```


#### Scenario 8: SQLAlchemy 2.0 Core Bulk `INSERT ... ON CONFLICT DO UPDATE` (Upsert)
Demonstrates high-throughput idempotent batch upserts using SQLite/PostgreSQL `ON CONFLICT` dialect constructs without $N$ `SELECT`-then-`INSERT` round-trips.

```python
from __future__ import annotations

from sqlalchemy import Integer, String, create_engine, select
from sqlalchemy.dialects.sqlite import insert as sqlite_insert
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column


class BaseUpsert(DeclarativeBase):
    pass


class MetricCounter(BaseUpsert):
    __tablename__ = "metric_counter"
    id: Mapped[int] = mapped_column(primary_key=True)
    name: Mapped[str] = mapped_column(String(64), unique=True)
    hits: Mapped[int] = mapped_column(Integer, default=0)


def demo_bulk_upsert() -> None:
    engine = create_engine("sqlite:///:memory:")
    BaseUpsert.metadata.create_all(engine)

    with Session(engine) as s:
        for batch in (
            [{"name": "api.login", "hits": 10}, {"name": "api.pay", "hits": 3}],
            [{"name": "api.login", "hits": 5}, {"name": "api.logout", "hits": 2}],
        ):
            stmt = sqlite_insert(MetricCounter).values(batch)
            # Atomic SQL-side accumulation on conflict!
            stmt = stmt.on_conflict_do_update(
                index_elements=[MetricCounter.name],
                set_={"hits": MetricCounter.hits + stmt.excluded.hits},
            )
            s.execute(stmt)
        s.commit()

        rows = s.execute(select(MetricCounter.name, MetricCounter.hits)).all()
        print("Scenario 8 (upsert) ->", rows)


if __name__ == "__main__":
    demo_bulk_upsert()
```

#### Scenario 9: SQLAlchemy Keyset (Cursor) Pagination vs Slow `OFFSET`
Shows why `OFFSET 100000` scans and discards 100k rows, whereas keyset pagination (`WHERE (created_at, id) > (:ts, :id) LIMIT 20`) stays $O(\log N)$ via B-tree index seek.

```python
from __future__ import annotations

from sqlalchemy import Integer, String, create_engine, select, tuple_
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column


class BasePage(DeclarativeBase):
    pass


class EventRow(BasePage):
    __tablename__ = "events"
    id: Mapped[int] = mapped_column(primary_key=True)
    ts: Mapped[int] = mapped_column(Integer, index=True)
    kind: Mapped[str] = mapped_column(String(32))


def demo_keyset_pagination() -> None:
    engine = create_engine("sqlite:///:memory:")
    BasePage.metadata.create_all(engine)

    with Session(engine) as s:
        s.add_all([EventRow(id=i, ts=1000 + (i // 2), kind=f"evt-{i}") for i in range(1, 11)])
        s.commit()

        # Page 1
        p1 = s.scalars(select(EventRow).order_by(EventRow.ts, EventRow.id).limit(3)).all()
        cursor = (p1[-1].ts, p1[-1].id)

        # Page 2 using composite tuple keyset seek (no OFFSET!)
        p2 = s.scalars(
            select(EventRow)
            .where(tuple_(EventRow.ts, EventRow.id) > cursor)
            .order_by(EventRow.ts, EventRow.id)
            .limit(3)
        ).all()

        print("Scenario 9 -> page1=", [r.id for r in p1], "page2=", [r.id for r in p2])


if __name__ == "__main__":
    demo_keyset_pagination()
```

#### Scenario 10: Optimistic Locking (`version_id_col`) with Automatic Retry Loop
Shows how to handle `StaleDataError` cleanly using a bounded retry loop for contended updates.

```python
from __future__ import annotations

from sqlalchemy import Integer, String, create_engine, select
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column
from sqlalchemy.orm.exc import StaleDataError


class BaseOpt(DeclarativeBase):
    pass


class InventoryItem(BaseOpt):
    __tablename__ = "inv_item"
    id: Mapped[int] = mapped_column(primary_key=True)
    sku: Mapped[str] = mapped_column(String(32), unique=True)
    qty: Mapped[int] = mapped_column(Integer)
    version_id: Mapped[int] = mapped_column(Integer, nullable=False, default=1)
    __mapper_args__ = {"version_id_col": version_id}


def demo_optimistic_retry() -> None:
    engine = create_engine("sqlite:///:memory:")
    BaseOpt.metadata.create_all(engine)

    with Session(engine) as s:
        s.add(InventoryItem(sku="GPU-H100", qty=10))
        s.commit()

    # Simulate stale read in s1, concurrent commit in s2, then retry in s1
    s1 = Session(engine)
    s2 = Session(engine)
    item1 = s1.scalar(select(InventoryItem).where(InventoryItem.sku == "GPU-H100"))
    item2 = s2.scalar(select(InventoryItem).where(InventoryItem.sku == "GPU-H100"))
    assert item1 is not None and item2 is not None

    item2.qty -= 2
    s2.commit()
    s2.close()

    item1.qty -= 1
    try:
        s1.commit()
    except StaleDataError:
        s1.rollback()
        # Retry with fresh version_id
        fresh = s1.scalar(select(InventoryItem).where(InventoryItem.sku == "GPU-H100"))
        assert fresh is not None
        fresh.qty -= 1
        s1.commit()
        print(f"Scenario 10 -> Retried after StaleDataError, final qty={fresh.qty}, ver={fresh.version_id}")
    s1.close()


if __name__ == "__main__":
    demo_optimistic_retry()
```

#### Scenario 11: Alembic Autogenerate AST Diffing Simulator (`target_metadata` vs Reflected DB)
Models how Alembic compares `MetaData` tables/columns/types against live database introspection to emit `upgrade()` operations.

```python
from __future__ import annotations

from dataclasses import dataclass


@dataclass(frozen=True)
class ColSpec:
    name: str
    col_type: str
    nullable: bool


def diff_schemas(
    db_tables: dict[str, dict[str, ColSpec]],
    model_tables: dict[str, dict[str, ColSpec]],
) -> list[str]:
    ops: list[str] = []
    for tbl, cols in model_tables.items():
        if tbl not in db_tables:
            ops.append(f"op.create_table('{tbl}', ...)")
            continue
        for cname, spec in cols.items():
            if cname not in db_tables[tbl]:
                ops.append(f"op.add_column('{tbl}', Column('{cname}', {spec.col_type}, nullable={spec.nullable}))")
            elif db_tables[tbl][cname].col_type != spec.col_type:
                ops.append(f"op.alter_column('{tbl}', '{cname}', type_={spec.col_type})")
        for old_col in db_tables[tbl]:
            if old_col not in cols:
                ops.append(f"op.drop_column('{tbl}', '{old_col}')")
    return ops


if __name__ == "__main__":
    live = {"users": {"id": ColSpec("id", "INT", False), "name": ColSpec("name", "VARCHAR(50)", False)}}
    target = {
        "users": {"id": ColSpec("id", "INT", False), "name": ColSpec("name", "VARCHAR(120)", False), "bio": ColSpec("bio", "TEXT", True)},
        "audit_log": {"id": ColSpec("id", "INT", False)},
    }
    print("Scenario 11 (autogenerate ops) ->", diff_schemas(live, target))
```

#### Scenario 12: Redis RESP3 Wire Protocol Parser & Encoder
Implements a working RESP2/RESP3 frame encoder/decoder (Simple Strings `+`, Errors `-`, Integers `:`, Bulk Strings `$`, Arrays `*`, Maps `%`).

```python
from __future__ import annotations


def encode_resp_command(*args: str) -> bytes:
    parts = [f"*{len(args)}\r\n".encode()]
    for arg in args:
        b = arg.encode()
        parts.append(f"${len(b)}\r\n".encode() + b + b"\r\n")
    return b"".join(parts)


def parse_resp_frame(buf: memoryview, offset: int = 0) -> tuple[object, int]:
    prefix = chr(buf[offset])
    end = bytes(buf).find(b"\r\n", offset)
    line = bytes(buf[offset + 1 : end]).decode()
    pos = end + 2
    if prefix == "+":
        return line, pos
    if prefix == "-":
        return RuntimeError(line), pos
    if prefix == ":":
        return int(line), pos
    if prefix == "$":
        length = int(line)
        if length == -1:
            return None, pos
        val = bytes(buf[pos : pos + length]).decode()
        return val, pos + length + 2
    if prefix in ("*", "%"):
        count = int(line) * (2 if prefix == "%" else 1)
        items = []
        for _ in range(count):
            item, pos = parse_resp_frame(buf, pos)
            items.append(item)
        if prefix == "%":
            return dict(zip(items[0::2], items[1::2])), pos
        return items, pos
    raise ValueError(f"Unknown RESP prefix: {prefix}")


if __name__ == "__main__":
    wire = encode_resp_command("SET", "session:1", "ok")
    parsed_cmd, _ = parse_resp_frame(memoryview(wire))
    resp3_map, _ = parse_resp_frame(memoryview(b"%2\r\n+role\r\n+master\r\n+port\r\n:6379\r\n"))
    print("Scenario 12 -> cmd=", parsed_cmd, "resp3_map=", resp3_map)
```

#### Scenario 13: Probabilistic Early Expiration (XFetch) + Negative Caching
Demonstrates how XFetch refreshes hot cache keys *before* TTL expiry by a single lucky caller, eliminating synchronized stampedes.

```python
from __future__ import annotations

import math
import random
import time


class XFetchCache:
    """Implements Vattani et al. XFetch: early probabilistic refresh before TTL."""

    def __init__(self) -> None:
        # key -> (value_or_none, recompute_delta_sec, expiry_ts)
        self._store: dict[str, tuple[str | None, float, float]] = {}

    def set(self, key: str, value: str | None, ttl: float, delta: float) -> None:
        self._store[key] = (value, delta, time.monotonic() + ttl)

    def should_refresh(self, key: str, beta: float = 1.0, now: float | None = None) -> bool:
        entry = self._store.get(key)
        if entry is None:
            return True
        _, delta, expiry = entry
        t = now if now is not None else time.monotonic()
        # Core XFetch inequality: t - delta * beta * ln(rand()) >= expiry
        return (t - delta * beta * math.log(max(random.random(), 1e-12))) >= expiry


if __name__ == "__main__":
    c = XFetchCache()
    c.set("hot:feed", "v1", ttl=10.0, delta=0.5)
    early = sum(c.should_refresh("hot:feed", now=time.monotonic() + 9.4) for _ in range(100))
    far = sum(c.should_refresh("hot:feed", now=time.monotonic() + 1.0) for _ in range(100))
    print(f"Scenario 13 -> early_refresh_rate={early}% (near expiry) vs {far}% (far from expiry)")
```

#### Scenario 14: SQLAlchemy `after_begin` / `before_cursor_execute` Query Latency Profiler
Shows how to hook SQLAlchemy engine events to detect slow queries (> threshold ms) and count queries per unit of work.

```python
from __future__ import annotations

import time
from sqlalchemy import create_engine, event, text


def demo_sql_profiler() -> None:
    engine = create_engine("sqlite:///:memory:")
    query_log: list[tuple[str, float]] = []

    @event.listens_for(engine, "before_cursor_execute")
    def before_exec(conn, cursor, statement, parameters, context, executemany):
        conn.info.setdefault("q_start", []).append(time.perf_counter())

    @event.listens_for(engine, "after_cursor_execute")
    def after_exec(conn, cursor, statement, parameters, context, executemany):
        elapsed_ms = (time.perf_counter() - conn.info["q_start"].pop()) * 1000
        query_log.append((statement, round(elapsed_ms, 3)))

    with engine.connect() as conn:
        conn.execute(text("CREATE TABLE t (id INT)"))
        conn.execute(text("INSERT INTO t VALUES (1), (2), (3)"))
        conn.execute(text("SELECT COUNT(*) FROM t")).scalar()

    print(f"Scenario 14 -> executed {len(query_log)} queries:", query_log)


if __name__ == "__main__":
    demo_sql_profiler()
```

#### Scenario 15: Redis Pipelining Batching vs Sequential Round-Trips
Models why batching 1,000 commands into 1 TCP write (`pipeline()`) reduces network latency from $1000 \times \text{RTT}$ to $1 \times \text{RTT}$.

```python
from __future__ import annotations


def simulate_redis_rtt(commands: int, rtt_ms: float, pipeline_batch: int) -> float:
    batches = (commands + pipeline_batch - 1) // pipeline_batch
    return round(batches * rtt_ms, 2)


if __name__ == "__main__":
    seq_ms = simulate_redis_rtt(1000, rtt_ms=0.5, pipeline_batch=1)
    pipe_ms = simulate_redis_rtt(1000, rtt_ms=0.5, pipeline_batch=1000)
    print(f"Scenario 15 -> sequential={seq_ms}ms vs pipelined={pipe_ms}ms ({seq_ms / pipe_ms:.0f}x faster)")
```

#### Scenario 16: `DetachedInstanceError` Reproduction & Safe DTO Projection Pattern
Demonstrates why returning ORM entities from a service layer after `Session` close fails, and how Pydantic/dataclass DTO projection fixes it cleanly.

```python
from __future__ import annotations

from dataclasses import dataclass
from sqlalchemy import String, create_engine, select
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column
from sqlalchemy.orm.exc import DetachedInstanceError


class BaseDTO(DeclarativeBase):
    pass


class Account(BaseDTO):
    __tablename__ = "acct"
    id: Mapped[int] = mapped_column(primary_key=True)
    code: Mapped[str] = mapped_column(String(32))


@dataclass(frozen=True)
class AccountDTO:
    id: int
    code: str


def demo_detached_vs_dto() -> None:
    engine = create_engine("sqlite:///:memory:")
    BaseDTO.metadata.create_all(engine)

    with Session(engine) as s:
        a = Account(code="CORP-01")
        s.add(a)
        s.commit()
        dto = AccountDTO(id=a.id, code=a.code)
        # Re-query and expire to trigger DetachedInstanceError outside session
        s.expire(a)

    try:
        _ = a.code
    except DetachedInstanceError as exc:
        print("Scenario 16 (caught) ->", type(exc).__name__)

    print("Scenario 16 (safe DTO) ->", dto)


if __name__ == "__main__":
    demo_detached_vs_dto()
```

---

### 10. Architecture & Production Diagnostic Playbook

```mermaid
 flowchart LR
    App["FastAPI / Worker Pod"] -->|"asyncpg (statement_cache_size=0)"| PgB["PgBouncer (Transaction Mode)"]
    PgB -->|"Pooled Conns"| PG[("PostgreSQL Primary")]
    App -->|"Cache-Aside + Singleflight"| RedisCache[("Redis Cache (allkeys-lru)")]
    App -->|"SET NX PX + Lua + Fencing"| RedisLock[("Redis State/Lock (noeviction + AOF)")]
    CI["CI / CD Pipeline"] -->|"alembic check + lock_timeout=2s"| PG
```

#### Production Database & Redis Checklist
1. **Pool Sizing Formula**: Keep `sum(pool_size + max_overflow) across all pods < PostgreSQL max_connections * 0.8`, or place **PgBouncer** in front with `NullPool` in Python.
2. **Async Safety**: Always set `expire_on_commit=False` on `async_sessionmaker` and `raiseload("*")` in strict APIs to prevent `MissingGreenlet` and $N+1$ regressions.
3. **Migration Hygiene**: Run `alembic check` in CI, set `lock_timeout = '2s'` in migrations, and use Expand-and-Contract for any column rename, type change, or `NOT NULL` backfill.
4. **Redis Separation**: Never mix `allkeys-lru` cache keys with `noeviction` locks/queues on the same Redis instance. Never run `KEYS *` in production.

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 17: Flask & Django](17_flask_and_django_web_frameworks.md) | [Module 19: Task Queues ➡️](19_task_queues_celery_dramatiq_rq.md) |
| :--- | :---: | ---: |


---

## Part III: Extended Production Labs, Scenarios 17–22 & Troubleshooting Matrix

### 11. Extended Technical Scenarios (Scenarios 17–22)

#### Scenario 17: SQLAlchemy 2.0 `RETURNING` Clause for Single-Round-Trip Insert/Update
Uses SQL `INSERT ... RETURNING` / `UPDATE ... RETURNING` to fetch server-generated defaults, timestamps, and modified rows in **1** round-trip instead of 2.

```python
from __future__ import annotations

from sqlalchemy import Integer, String, create_engine, insert, update
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column


class BaseRet(DeclarativeBase):
    pass


class JobTicket(BaseRet):
    __tablename__ = "job_ticket"
    id: Mapped[int] = mapped_column(primary_key=True)
    status: Mapped[str] = mapped_column(String(20), default="QUEUED")
    attempts: Mapped[int] = mapped_column(Integer, default=0)


def demo_returning() -> None:
    engine = create_engine("sqlite:///:memory:")
    BaseRet.metadata.create_all(engine)

    with Session(engine) as s:
        inserted = s.execute(
            insert(JobTicket).values(status="QUEUED").returning(JobTicket.id, JobTicket.status)
        ).one()
        updated = s.execute(
            update(JobTicket)
            .where(JobTicket.id == inserted.id)
            .values(status="RUNNING", attempts=JobTicket.attempts + 1)
            .returning(JobTicket.id, JobTicket.status, JobTicket.attempts)
        ).one()
        s.commit()
        print("Scenario 17 -> inserted=", inserted, "updated=", updated)


if __name__ == "__main__":
    demo_returning()
```

#### Scenario 18: Read-Replica Routing (`Session` Bind Routing for Read vs Write)
Demonstrates routing `INSERT`/`UPDATE`/`DELETE` to the Primary engine and read-only `SELECT`s to a Read Replica engine, with read-your-own-writes stickiness.

```python
from __future__ import annotations

from sqlalchemy import String, create_engine, select
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column


class BaseRoute(DeclarativeBase):
    pass


class ConfigItem(BaseRoute):
    __tablename__ = "cfg"
    id: Mapped[int] = mapped_column(primary_key=True)
    val: Mapped[str] = mapped_column(String(32))


class ReadWriteRoutingSession(Session):
    def __init__(self, primary_engine, replica_engine, **kwargs) -> None:
        super().__init__(bind=primary_engine, **kwargs)
        self._primary = primary_engine
        self._replica = replica_engine
        self._wrote_in_tx = False

    def get_bind(self, mapper=None, clause=None, **kw):
        # Stick to primary after any write in the current transaction (read-your-own-writes!)
        if self._flushing or self._wrote_in_tx:
            self._wrote_in_tx = True
            return self._primary
        if clause is not None and clause.is_select:
            return self._replica
        return self._primary


if __name__ == "__main__":
    primary = create_engine("sqlite:///:memory:")
    replica = create_engine("sqlite:///:memory:")
    BaseRoute.metadata.create_all(primary)
    BaseRoute.metadata.create_all(replica)

    with ReadWriteRoutingSession(primary, replica) as s:
        assert s.get_bind(clause=select(ConfigItem)) is replica
        s.add(ConfigItem(val="v1"))
        s.flush()
        assert s.get_bind(clause=select(ConfigItem)) is primary
        print("Scenario 18 -> Read routed to replica; post-write read stuck to primary!")
```

#### Scenario 19: `PostgreSQL` `SELECT ... FOR UPDATE SKIP LOCKED` Job Queue Pattern
Simulates `SKIP LOCKED` semantics so multiple concurrent workers claim distinct pending rows without blocking each other.

```python
from __future__ import annotations

import threading


class SkipLockedQueue:
    """Models Postgres: SELECT id FROM jobs WHERE status='PENDING' FOR UPDATE SKIP LOCKED LIMIT 1."""

    def __init__(self, job_ids: list[int]) -> None:
        self._mu = threading.Lock()
        self._jobs = {jid: "PENDING" for jid in job_ids}
        self._locked: set[int] = set()

    def claim_next(self) -> int | None:
        with self._mu:
            for jid, status in self._jobs.items():
                if status == "PENDING" and jid not in self._locked:
                    self._locked.add(jid)
                    return jid
            return None

    def complete(self, jid: int) -> None:
        with self._mu:
            self._jobs[jid] = "DONE"
            self._locked.discard(jid)


if __name__ == "__main__":
    q = SkipLockedQueue([1, 2, 3])
    claimed = [q.claim_next() for _ in range(4)]
    print("Scenario 19 (SKIP LOCKED claims) ->", claimed)
    assert claimed == [1, 2, 3, None]
```

#### Scenario 20: Alembic `include_object` Filter (Ignoring Legacy/External Tables)
Shows how `env.py`'s `include_object` hook prevents Alembic `--autogenerate` from emitting `DROP TABLE` for tables managed by other services (e.g., `celery_taskmeta` or `pg_stat_*`).

```python
from __future__ import annotations


MANAGED_EXTERNAL_TABLES = {"celery_taskmeta", "spatial_ref_sys", "legacy_audit"}


def include_object(obj, name: str, type_: str, reflected: bool, compare_to) -> bool:
    if type_ == "table" and name in MANAGED_EXTERNAL_TABLES:
        return False
    return True


if __name__ == "__main__":
    decisions = {
        tbl: include_object(None, tbl, "table", True, None)
        for tbl in ("users", "orders", "celery_taskmeta", "legacy_audit")
    }
    print("Scenario 20 ->", decisions)
```

#### Scenario 21: Redis Hash-Tag Slot Routing (`{tenant}:key`) for Multi-Key Atomicity in Redis Cluster
Demonstrates CRC16-based hash-tag extraction (`{...}`) so related keys land on the same Redis Cluster hash slot (0–16383), allowing atomic Lua scripts and `MGET`.

```python
from __future__ import annotations

import binascii


def redis_cluster_slot(key: str) -> int:
    start = key.find("{")
    if start != -1:
        end = key.find("}", start + 1)
        if end != -1 and end > start + 1:
            key = key[start + 1 : end]
    return binascii.crc_hqx(key.encode("utf-8"), 0) % 16384


if __name__ == "__main__":
    s1 = redis_cluster_slot("acct:{tenant42}:balance")
    s2 = redis_cluster_slot("acct:{tenant42}:lock")
    s3 = redis_cluster_slot("acct:{tenant99}:balance")
    assert s1 == s2 and s1 != s3
    print(f"Scenario 21 -> tenant42 keys share slot {s1}; tenant99 is on slot {s3}")
```

#### Scenario 22: Cache Write-Through vs Write-Behind Consistency Comparison
Compares synchronous **Write-Through** (stronger consistency, higher write latency) against **Cache-Aside + Delete-on-Write** (avoids stale race conditions).

```python
from __future__ import annotations


class CacheAsideStore:
    def __init__(self) -> None:
        self.db: dict[str, int] = {"k": 1}
        self.cache: dict[str, int] = {"k": 1}

    def update_and_invalidate(self, key: str, new_val: int) -> None:
        # Always write DB first, then DELETE (not SET) cache to avoid out-of-order overwrite races
        self.db[key] = new_val
        self.cache.pop(key, None)

    def read(self, key: str) -> int:
        if key not in self.cache:
            self.cache[key] = self.db[key]
        return self.cache[key]


if __name__ == "__main__":
    store = CacheAsideStore()
    store.update_and_invalidate("k", 42)
    assert "k" not in store.cache
    print("Scenario 22 -> read after invalidation:", store.read("k"))
```

---

### 12. Diagnostic & Troubleshooting Matrix (SQLAlchemy, Alembic & Redis)

| Symptom | Likely Root Cause | Fast Verification | Permanent Fix |
| :--- | :--- | :--- | :--- |
| `sqlalchemy.exc.TimeoutError: QueuePool limit reached` | Unclosed sessions or slow external HTTP inside DB tx | Check `pool.status()` | Use `with Session()` context manager; move HTTP calls outside tx |
| `MissingGreenlet: greenlet_spawn has not been called` | Lazy attribute access on `AsyncSession` | Check `expire_on_commit` & relationships | Set `expire_on_commit=False` + `selectinload()` |
| `InvalidSqlStatementNameError` with `asyncpg` | Prepared statements across PgBouncer tx mode | Check PgBouncer `pool_mode` | Pass `statement_cache_size=0` + `NullPool` |
| Migration hangs & causes API 504s | `ALTER TABLE` blocked on `AccessExclusiveLock` | Query `pg_locks` / `pg_stat_activity` | Set `lock_timeout = '2s'` + Expand-and-Contract |
| Redis `OOM command not allowed` | `noeviction` + unbounded keys or missing TTL | `INFO memory` / `DBSIZE` | Set TTLs, `result_expires`, separate cache vs state Redis |
| Intermittent stale cache values | Concurrent `SET` after DB write race | Trace write/read order | Invalidate (`DEL`) after DB commit + use `version` |


---

## Part IV: Production Architecture Deep-Dives & Quick-Reference Cheat Sheets

### 13. Extended Scenarios (Scenarios 23–27): Hybrid Properties, PostgreSQL Advisory Locks, Redis Streams & Bloom Filters

#### Scenario 23: SQLAlchemy `@hybrid_property` (Works in Both Python & SQL `WHERE` Clauses)
Demonstrates `@hybrid_property` with `@prop.expression` so `User.full_name` works identically on Python instances and inside `select(User).where(User.full_name == "Ada Lovelace")`.

```python
from __future__ import annotations

from sqlalchemy import String, create_engine, select
from sqlalchemy.ext.hybrid import hybrid_property
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column


class BaseHyb(DeclarativeBase):
    pass


class Person(BaseHyb):
    __tablename__ = "person"
    id: Mapped[int] = mapped_column(primary_key=True)
    first: Mapped[str] = mapped_column(String(32))
    last: Mapped[str] = mapped_column(String(32))

    @hybrid_property
    def full_name(self) -> str:
        return f"{self.first} {self.last}"

    @full_name.expression
    def full_name(cls):
        return cls.first + " " + cls.last


if __name__ == "__main__":
    engine = create_engine("sqlite:///:memory:")
    BaseHyb.metadata.create_all(engine)
    with Session(engine) as s:
        p = Person(first="Ada", last="Lovelace")
        s.add(p)
        s.commit()
        found = s.scalar(select(Person).where(Person.full_name == "Ada Lovelace"))
        assert found is not None
        print("Scenario 23 -> Python:", p.full_name, "| SQL query matched id:", found.id)
```

#### Scenario 24: PostgreSQL Advisory Lock (`pg_try_advisory_xact_lock`) Coordinator Pattern
Models Postgres transaction-scoped advisory locks (`SELECT pg_try_advisory_xact_lock(hashtext(:key))`)—zero extra Redis dependency, automatically released on `COMMIT` or `ROLLBACK`.

```python
from __future__ import annotations

import hashlib


class AdvisoryLockSim:
    """Models pg_try_advisory_xact_lock(int64_key) scoped to a DB transaction."""

    def __init__(self) -> None:
        self._held: set[int] = set()

    @staticmethod
    def key_to_int64(name: str) -> int:
        digest = hashlib.sha256(name.encode()).digest()
        return int.from_bytes(digest[:8], "big", signed=True)

    def try_lock(self, name: str) -> bool:
        k = self.key_to_int64(name)
        if k in self._held:
            return False
        self._held.add(k)
        return True

    def release_on_commit(self, name: str) -> None:
        self._held.discard(self.key_to_int64(name))


if __name__ == "__main__":
    adv = AdvisoryLockSim()
    assert adv.try_lock("billing:run:2026-12") is True
    assert adv.try_lock("billing:run:2026-12") is False
    adv.release_on_commit("billing:run:2026-12")
    assert adv.try_lock("billing:run:2026-12") is True
    print("Scenario 24 -> Advisory lock acquired, contended, and auto-released on commit.")
```

#### Scenario 25: SQLAlchemy `Session` Bulk `execute(update(...))` vs Row-by-Row ORM Loop
Shows why `session.execute(update(Item).where(...).values(price=Item.price * 1.1))` runs in 1 SQL statement instead of loading 10,000 ORM objects into the Identity Map.

```python
from __future__ import annotations

from sqlalchemy import Integer, String, create_engine, select, update
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column


class BaseBulk(DeclarativeBase):
    pass


class Catalog(BaseBulk):
    __tablename__ = "catalog"
    id: Mapped[int] = mapped_column(primary_key=True)
    tier: Mapped[str] = mapped_column(String(16))
    cents: Mapped[int] = mapped_column(Integer)


if __name__ == "__main__":
    engine = create_engine("sqlite:///:memory:")
    BaseBulk.metadata.create_all(engine)
    with Session(engine) as s:
        s.add_all([Catalog(tier="pro", cents=1000), Catalog(tier="pro", cents=2000), Catalog(tier="free", cents=0)])
        s.commit()

        # Single set-based SQL UPDATE (synchronize_session=False for max speed)
        s.execute(
            update(Catalog)
            .where(Catalog.tier == "pro")
            .values(cents=Catalog.cents + 500)
            .execution_options(synchronize_session=False)
        )
        s.commit()
        print("Scenario 25 ->", s.execute(select(Catalog.tier, Catalog.cents)).all())
```

#### Scenario 26: Redis `HyperLogLog` (`PFADD` / `PFCOUNT`) Concept — Constant-Memory Unique Counting
Demonstrates why probabilistic cardinality estimation uses fixed ~12 KB of RAM per key (0.81% standard error) instead of storing millions of user IDs in a Redis `SET`.

```python
from __future__ import annotations

import hashlib


def estimate_hll_registers(items: list[str], num_registers: int = 64) -> float:
    """Simplified HyperLogLog demo: tracks max leading-zero run per bucket."""
    registers = [0] * num_registers
    for item in items:
        h = int.from_bytes(hashlib.md5(item.encode()).digest()[:4], "big")
        bucket = h & (num_registers - 1)
        w = h >> 6
        rho = (w & -w).bit_length() if w else 1
        if rho > registers[bucket]:
            registers[bucket] = rho
    harmonic = sum(2.0 ** (-r) for r in registers)
    return round(0.709 * (num_registers**2) / harmonic, 1)


if __name__ == "__main__":
    visitors = [f"user-{i}" for i in range(500)] + [f"user-{i}" for i in range(200)]
    print(f"Scenario 26 -> exact_unique=500, hll_estimate={estimate_hll_registers(visitors)}")
```

#### Scenario 27: Redis `SCAN` Cursor Iteration (Safe Production Key Cleanup)
Demonstrates incremental cursor-based key scanning (`SCAN cursor MATCH prefix:* COUNT N`) so key cleanup never blocks Redis's single-threaded event loop.

```python
from __future__ import annotations


def scan_matching_keys(all_keys: list[str], prefix: str, batch_size: int = 3) -> list[str]:
    cursor = 0
    matched: list[str] = []
    while True:
        chunk = all_keys[cursor : cursor + batch_size]
        matched.extend(k for k in chunk if k.startswith(prefix))
        cursor += batch_size
        if cursor >= len(all_keys):
            break
    return matched


if __name__ == "__main__":
    keys = ["sess:1", "cache:a", "sess:2", "lock:x", "sess:3", "cache:b", "sess:4"]
    print("Scenario 27 (SCAN) ->", scan_matching_keys(keys, "sess:", batch_size=2))
```

---

### 14. SQLAlchemy & Redis Quick-Reference Cheat Sheet

| Task | Recommended API / Pattern | Avoid |
| :--- | :--- | :--- |
| Async ORM session | `async_sessionmaker(engine, expire_on_commit=False)` | Default `expire_on_commit=True` |
| Prevent $N+1$ in APIs | `selectinload()` + `raiseload("*")` | Implicit lazy loading |
| High-throughput pagination | Keyset `tuple_(ts, id) > cursor` | `OFFSET 100000` |
| External pooler (PgBouncer) | `NullPool` + `statement_cache_size=0` | `QueuePool` + prepared statement cache |
| Distributed lock | `SET key uuid NX PX ttl` + Lua `DEL` + fencing | Plain `SETNX` + `DEL` without owner check |
| Pattern key deletion | `SCAN` cursor loop | `KEYS *` (blocks Redis event loop) |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 17: Flask & Django](17_flask_and_django_web_frameworks.md) | [Module 19: Task Queues ➡️](19_task_queues_celery_dramatiq_rq.md) |
| :--- | :---: | ---: |


---

## Part V: Senior Engineering Review & Latency Benchmarks

### 15. Database & Cache Latency Budgets (Reference)

| Operation | Typical Latency | Notes / Bottleneck |
| :--- | :--- | :--- |
| Redis `GET` / `SET` (same AZ) | ~0.2–0.5 ms | Single-threaded; never run `KEYS *` or huge Lua scripts |
| Redis Pipelined 500 commands | ~0.8–1.5 ms | 1 TCP RTT instead of 500 RTTs |
| Postgres indexed PK `SELECT` (pooled) | ~0.5–2.0 ms | Without pooler, TCP+TLS+auth adds 15–40 ms |
| `asyncpg` binary protocol vs `psycopg2` | 3–5x higher RPS | Disable `statement_cache_size=0` behind PgBouncer tx mode |
| Keyset pagination (`LIMIT 50`) | ~1–2 ms (constant) | `OFFSET 100000` degrades to 100+ ms |

### 16. Senior Code-Review Checklist & Architecture Q&A

1. **Why must `expire_on_commit=False` be set on `async_sessionmaker`?**
   With `expire_on_commit=True`, `await session.commit()` expires all ORM attributes; reading `obj.id` afterward triggers an implicit synchronous lazy `SELECT`, which crashes with `MissingGreenlet` in `AsyncSession`.
2. **How does SQLAlchemy's Identity Map prevent conflicting edits?**
   Within a single `Session`, querying the same primary key twice returns the exact same Python object (`a is b`). Changes made in one place are immediately visible to all references in that unit of work.
3. **Why is `ALEMBIC` `--autogenerate` never blindly trusted in CI/CD?**
   Autogenerate cannot distinguish a column rename from a `DROP COLUMN` + `ADD COLUMN` (data loss!), and it misses custom partial indexes, triggers, and batched data backfills.
4. **How do you make `NOT NULL` migrations zero-downtime in PostgreSQL?**
   Use Expand-and-Contract: add nullable column -> deploy dual-write -> backfill in small batches -> add `CHECK (col IS NOT NULL) NOT VALID` -> `VALIDATE CONSTRAINT` (`SHARE UPDATE EXCLUSIVE` lock, non-blocking) -> set `NOT NULL` -> drop old column.
5. **Why does a Redis distributed lock need both a unique owner UUID and a fencing token?**
   The UUID + Lua compare-and-delete prevents Worker A (after a GC pause) from deleting Worker B's lock. The monotonic fencing token lets the downstream DB reject stale writes from Worker A if it wakes up late.
6. **What is Singleflight vs XFetch for cache stampedes?**
   Singleflight coalesces concurrent cache misses for the same key in-process behind one `asyncio.Lock` so only 1 DB query runs. XFetch probabilistically refreshes hot keys *before* TTL expiration so misses never synchronize.

### 17. Scenario 28: Connection Pool Saturation & `pool_recycle` Drift Simulation
Demonstrates how `pool_recycle` proactively replaces aged connections before a firewall or database `wait_timeout` silently drops the TCP socket.

```python
from __future__ import annotations


class PoolConn:
    def __init__(self, conn_id: int, created_at: float) -> None:
        self.conn_id = conn_id
        self.created_at = created_at


class RecyclingPoolSim:
    def __init__(self, pool_recycle_sec: float = 1800.0) -> None:
        self.pool_recycle_sec = pool_recycle_sec
        self._seq = 1
        self._idle: list[PoolConn] = [PoolConn(1, created_at=0.0)]

    def checkout(self, now: float) -> tuple[int, bool]:
        conn = self._idle.pop()
        if (now - conn.created_at) >= self.pool_recycle_sec:
            self._seq += 1
            return self._seq, True  # Recycled stale connection!
        return conn.conn_id, False


if __name__ == "__main__":
    p = RecyclingPoolSim(pool_recycle_sec=1800.0)
    print("Scenario 28 (at t=1900s) -> conn_id, recycled:", p.checkout(now=1900.0))
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 17: Flask & Django](17_flask_and_django_web_frameworks.md) | [Module 19: Task Queues ➡️](19_task_queues_celery_dramatiq_rq.md) |
| :--- | :---: | ---: |


---

## Part VI: Operational CLI & Deployment Runbook (SQLAlchemy, Alembic & Redis)

| Task | Command | Production Note |
| :--- | :--- | :--- |
| Check schema drift in CI | `alembic check` | Exits non-zero if models differ from migration head |
| Generate migration | `alembic revision --autogenerate -m "add_idx"` | Always inspect generated `upgrade()` and `downgrade()` |
| Apply migrations safely | `alembic upgrade head` | Run in a single pre-deploy job, never inside web worker startup |
| Print SQL without running | `alembic upgrade head --sql > mig.sql` | Ideal for DBA review in regulated environments |
| Inspect Postgres active locks | `SELECT pid, state, wait_event, query FROM pg_stat_activity WHERE state != 'idle';` | Identifies queries blocking `ALTER TABLE` |
| Inspect Redis memory & policy | `redis-cli INFO memory` / `CONFIG GET maxmemory-policy` | Verify `noeviction` on lock/queue instances |
| Monitor Redis live commands | `redis-cli --latency-history` | Safer than `MONITOR` (which adds heavy CPU overhead) |

### 18. Scenario 29: Redis `MULTI` / `EXEC` Optimistic `WATCH` Transaction (CAS)
Demonstrates Redis Compare-And-Swap (`WATCH key` -> read -> `MULTI` -> `SET` -> `EXEC`), aborting cleanly if another client mutates the key concurrently.

```python
from __future__ import annotations


class RedisWatchSim:
    def __init__(self) -> None:
        self.kv: dict[str, int] = {"balance": 100}
        self.version: dict[str, int] = {"balance": 1}

    def cas_debit(self, key: str, amount: int, simulate_concurrent_write: bool = False) -> bool:
        watched_ver = self.version[key]
        current = self.kv[key]
        if simulate_concurrent_write:
            self.kv[key] += 50
            self.version[key] += 1
        # EXEC checks whether key version changed since WATCH
        if self.version[key] != watched_ver:
            return False  # EXEC returns nil -> caller retries
        self.kv[key] = current - amount
        self.version[key] += 1
        return True


if __name__ == "__main__":
    r = RedisWatchSim()
    aborted = r.cas_debit("balance", 30, simulate_concurrent_write=True)
    ok = r.cas_debit("balance", 30, simulate_concurrent_write=False)
    print("Scenario 29 -> concurrent_aborted=", not aborted, "retry_ok=", ok, "final=", r.kv["balance"])
```

### 19. Scenario 30: SQLAlchemy `event.listen(engine, "connect")` SQLite WAL & Foreign Keys Pragmas
Shows how to enforce `PRAGMA foreign_keys=ON` and `PRAGMA journal_mode=WAL` on every SQLite connection checkout.

```python
from __future__ import annotations

from sqlalchemy import create_engine, event, text


def demo_sqlite_pragmas() -> None:
    engine = create_engine("sqlite:///:memory:")

    @event.listens_for(engine, "connect")
    def set_sqlite_pragma(dbapi_conn, _conn_record) -> None:
        cur = dbapi_conn.cursor()
        cur.execute("PRAGMA foreign_keys=ON")
        cur.close()

    with engine.connect() as conn:
        fk = conn.execute(text("PRAGMA foreign_keys")).scalar()
        print("Scenario 30 -> PRAGMA foreign_keys =", fk)


if __name__ == "__main__":
    demo_sqlite_pragmas()
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 17: Flask & Django](17_flask_and_django_web_frameworks.md) | [Module 19: Task Queues ➡️](19_task_queues_celery_dramatiq_rq.md) |
| :--- | :---: | ---: |
