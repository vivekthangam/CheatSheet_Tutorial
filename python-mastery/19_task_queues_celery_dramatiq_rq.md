| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 18: Databases & Redis](18_databases_sqlalchemy_alembic_and_redis.md) | [Module 20: Browser Automation ➡️](20_browser_automation_playwright_and_selenium.md) |
| :--- | :---: | ---: |

# ⚙️ Module 19: Distributed Task Queues — `RQ`, `Dramatiq` & `Celery` (Brokers, Retries, DLQ, Canvas & Beat)

### Detailed Plain-English Explanation

**What it is & what problem it solves:**
Web requests should respond in milliseconds, not seconds. If an API endpoint tries to generate a PDF, send emails, resize images, or call slow external APIs inline, the user's browser hangs—and if the web server restarts, any in-memory background thread is lost forever.

**Distributed Task Queues** solve this by decoupling *requesting* work from *executing* work. Your web server drops a lightweight job message into a durable queue and immediately returns `202 Accepted` to the user. Separate background **worker** processes pick up those messages, execute the slow work, retry on transient failures, and run scheduled jobs. This module covers **RQ** (simple Redis-only queue), **Dramatiq** (clean, reliable actor queue), and **Celery** (full-featured enterprise task queue with workflows and scheduling).

**Key Technical Terms Defined:**
- **Broker:** The message intermediary (such as **Redis** or **RabbitMQ**) that stores queued task messages reliably until a worker is ready to process them.
- **Worker:** A separate background process (or fleet of processes across multiple machines) that pulls tasks from the broker and runs your Python functions.
- **Result Backend:** An optional store (like Redis or a database) where workers write task return values or failure tracebacks so callers can check status later.
- **Acknowledgement (`acks_late`) & Poison Pill / DLQ:** *Acknowledgement* tells the broker a task finished safely. With `acks_late`, the worker only acknowledges *after* the task completes, so if the worker crashes mid-job, the broker re-queues it. A *Dead-Letter Queue (DLQ)* is where repeatedly failing tasks ("poison pills") are sent after exhausting retries so they don't block the main queue.
- **Celery Canvas (`chain`, `group`, `chord`):** Primitives for composing multi-step distributed workflows—running tasks sequentially (`chain`), in parallel (`group`), or in parallel followed by a final aggregation callback (`chord`).
- **Celery Beat:** A built-in periodic scheduler (like distributed `cron`) that enqueues recurring tasks on a timer.

### For Java Developers

> **For Java Developers**: Think of Python task queues as **Spring `@Async` + RabbitMQ / Redis Streams + Quartz Scheduler** combined. Where Java often uses `RabbitTemplate` / `KafkaTemplate` with `@RabbitListener` or Temporal/Quartz, Python teams use **RQ** (simple Redis queue), **Dramatiq** (clean, reliable actor queue), or **Celery** (full enterprise DAGs, Canvas, and Beat scheduler).

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without Task Queues (`ThreadPoolExecutor` + `cron`) & Why We Need Them](#2-without-task-queues-threadpoolexecutor--cron)
3. [`RQ` (Redis Queue): Simple, Fork-Based Redis Workers](#3-rq-redis-queue-simple-fork-based-redis-workers)
4. [`Dramatiq`: Middleware-Driven, Thread-Safe Actor Queue](#4-dramatiq-middleware-driven-thread-safe-actor-queue)
5. [`Celery`: Architecture, `acks_late`, Retries, DLQ, Canvas (`chain`/`chord`) & `Beat`](#5-celery-architecture-retries-dlq-canvas--beat)
6. [Performance & Features Comparison](#6-performance--features-comparison)
7. [Final Real-Time Project: Document Ingestion & Billing Pipeline (Celery Canvas + DLQ + Retries)](#7-final-real-time-project)

---

## 1. Big-Picture Java-to-Python Mental Model

### Library Overview & Input/Output (I/O) Signatures

| Library | Brokers | Serialization | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- | :--- |
| **`RQ` (Redis Queue)** | Redis only | `pickle` (default) / custom | `queue.enqueue(fn, *args, retry=Retry(...))` | `rq.job.Job` (`.id`, `.get_status()`, `.result`) |
| **`Dramatiq`** | RabbitMQ, Redis | JSON (default, safe!) | `@dramatiq.actor` + `actor.send(*args)` | Message enqueued; optional `Results` backend |
| **`Celery`** | RabbitMQ (AMQP), Redis, SQS | JSON (default in v5+) | `@app.task` + `.delay()` / `.apply_async()` / Canvas | `celery.result.AsyncResult` (`.id`, `.state`, `.get()`) |

### Java $\leftrightarrow$ Python Task Queue Translation Table

| Java Ecosystem | Python Ecosystem | Notes |
| :--- | :--- | :--- |
| `@Async` + `ThreadPoolTaskExecutor` | FastAPI `BackgroundTasks` / `ThreadPoolExecutor` | In-process only; lost on pod restart! |
| `@RabbitListener` / `@KafkaListener` | `@celery.task` / `@dramatiq.actor` | Out-of-process worker pool consuming from broker |
| `AcknowledgeMode.MANUAL` (`basicAck`) | `acks_late=True` + `reject_on_worker_lost=True` | Prevents losing tasks if a worker pod is OOM-killed |
| RabbitMQ `x-dead-letter-exchange` (DLQ) | Celery `on_failure` / RabbitMQ DLX / Dramatiq DLQ | Captures poison pills after `max_retries` |
| `CompletableFuture.thenCompose` / `allOf` | Celery Canvas: `chain(...)`, `group(...)`, `chord(...)` | Distributed map-reduce across worker nodes |
| Spring `@Scheduled` / **Quartz** | **Celery Beat** (`crontab(minute=0, hour=2)`) | Run only **1** Beat scheduler instance (or use RedBeat) |

---

## 2. Without Task Queues (`ThreadPoolExecutor` + `cron`)

### (a) Pure Python Approach

```python
from concurrent.futures import ThreadPoolExecutor
import time

_EXECUTOR = ThreadPoolExecutor(max_workers=4)


def send_invoice_pdf(order_id: int) -> str:
    time.sleep(0.2)  # Simulate PDF rendering + SMTP
    return f"Invoice sent for order {order_id}"


def handle_checkout_request(order_id: int) -> dict:
    # Fire-and-forget in local threadpool
    future = _EXECUTOR.submit(send_invoice_pdf, order_id)
    return {"order_id": order_id, "status": "accepted", "queued_in_memory": True}
```

### (b) Why In-Process Threads & OS `cron` Fail in Production

1. **Zero Durability on Restart/Deploy**: When Kubernetes sends `SIGTERM` for a rolling deploy (or a pod OOMs), every pending task in `ThreadPoolExecutor` vanishes silently.
2. **No Cross-Pod Load Balancing**: Web pods run CPU-heavy PDF/ML tasks inside the same container, starving HTTP request threads.
3. **No Built-in Backoff Retries or Dead-Letter Queues (DLQ)**: If the SMTP server is down for 3 minutes, you have to hand-roll retry queues, exponential backoff timers, and poison-pill storage.
4. **OS `cron` Pitfalls**: Running `cron` on 5 replicas runs the nightly billing job **5 times simultaneously** unless you build distributed locking.

---

## 3. `RQ` (Redis Queue): Simple, Fork-Based Redis Workers

### Internals & Usage
- **Architecture**: `RQ` stores jobs in **Redis Lists** (`rq:queue:default`) and worker metadata in Redis Hashes.
- **Process Model**: On Linux/macOS, an RQ worker pops a job via `BLPOP` and calls **`os.fork()`** ("work-horse" child process) to execute the job in complete memory isolation, preventing memory leaks from accumulating across jobs.
- **Caveat**: Because `RQ` defaults to Python `pickle` for arguments, both producer and worker must share the exact same Python code/types, and it only supports **Redis** (no RabbitMQ).

```python
# Producer (web app)
from redis import Redis
from rq import Queue, Retry

redis_conn = Redis.from_url("redis://localhost:6379/0")
q = Queue("emails", connection=redis_conn)


def send_welcome_email(user_email: str) -> str:
    return f"Sent welcome email to {user_email}"


# Enqueue with exponential backoff retries (10s, 30s, 60s)
# job = q.enqueue(send_welcome_email, "dev@acme.com", retry=Retry(max=3, interval=[10, 30, 60]))
```

---

## 4. `Dramatiq`: Middleware-Driven, Thread-Safe Actor Queue

### Internals & Why Teams Choose It
**Dramatiq** was built to fix Celery's historical complexity and footguns:
- **Safe Defaults**: Uses **JSON** serialization (not `pickle`), acknowledges messages **after** execution by default (`acks_late` equivalent!), and runs a clean **thread pool** inside each worker process.
- **Middleware Pipeline**: Retries, `TimeLimit`, `AgeLimit`, `ShutdownNotifications`, and Prometheus metrics are composable middlewares.
- **Brokers**: Supports both **RabbitMQ** and **Redis**.

```python
import dramatiq
from dramatiq.brokers.redis import RedisBroker

# In production, configure broker once at startup
# dramatiq.set_broker(RedisBroker(url="redis://localhost:6379/0"))


@dramatiq.actor(max_retries=5, min_backoff=1000, max_backoff=60_000, time_limit=30_000)
def charge_customer(customer_id: str, amount_cents: int) -> None:
    """
    If this raises an exception, Dramatiq automatically retries with exponential
    backoff + jitter between 1s and 60s, up to 5 times.
    """
    if amount_cents <= 0:
        raise ValueError("Invalid charge amount")
    print(f"Charged {customer_id}: {amount_cents} cents")


# Enqueue asynchronously:
# charge_customer.send("cust_123", 4999)
```

---

## 5. `Celery`: Architecture, Retries, DLQ, Canvas & `Beat`

### (a) How Celery Works Internally

```text
Producer (FastAPI / Django)
   |  task.apply_async(args=(...), queue="billing")
   v
Kombu Messaging Layer (JSON Serializer)
   |
   v
Broker (RabbitMQ AMQP or Redis)
   |
   +--> Celery Beat (1 singleton scheduler emits periodic tasks)
   |
   v
Celery Worker (Billiard prefork / threads / gevent pool)
   |-- Prefetch buffer (worker_prefetch_multiplier=1 for fair dispatch!)
   |-- Executes task -> On transient error: re-queues with ETA backoff
   |-- On permanent failure: routes to Dead-Letter Queue (DLQ)
   v
Result Backend (Redis / PostgreSQL) -> AsyncResult(task_id).get()
```

### (b) 5 Production Celery Rules (Learned the Hard Way)

1. **`acks_late=True` + `reject_on_worker_lost=True`**: By default, Celery ACKs a message *before* running it. If a worker is `SIGKILL`ed mid-task, the job is lost. Setting `acks_late=True` keeps it in the broker until completion—**provided your task is idempotent!**
2. **`worker_prefetch_multiplier=1`**: Default is `4`. If you have 10-minute ML tasks, prefetching 4 tasks per worker starves idle workers. Set to `1` for long-running jobs.
3. **`task_time_limit` & `task_soft_time_limit`**: Prevents hung network calls from wedging workers forever. `SoftTimeLimitExceeded` lets you clean up before `SIGKILL`.
4. **Ignore Results Unless Needed (`ignore_result=True`)**: Storing every task's return value in Redis wastes RAM. Only enable results for Canvas `chord`s or endpoints that poll `AsyncResult`.
5. **Canvas Workflows**:
   - `chain(t1.s(x) | t2.s() | t3.s())`: Sequential pipeline where `t1`'s return value is passed as the first arg to `t2`.
   - `group(t.s(i) for i in items)`: Parallel fan-out.
   - `chord(group(t.s(i) for i in items), summarize.s())`: Parallel fan-out followed by a barrier callback (`summarize` receives `list` of all results).

### (c) Celery Beat Configuration

```python
from celery.schedules import crontab

beat_schedule = {
    "nightly-reconciliation": {
        "task": "billing.reconcile_ledger",
        "schedule": crontab(hour=2, minute=30),  # 02:30 UTC daily
        "options": {"queue": "billing"},
    },
    "heartbeat-every-30s": {
        "task": "ops.emit_heartbeat",
        "schedule": 30.0,
    },
}
```

---

## 6. Performance & Features Comparison

| Feature / Metric | `ThreadPoolExecutor` | `RQ` (Redis Queue) | `Dramatiq` | `Celery` |
| :--- | :--- | :--- | :--- | :--- |
| **Durability Across Restarts** | No (in-memory) | **Yes (Redis)** | **Yes (Redis/RabbitMQ)** | **Yes (RabbitMQ/Redis/SQS)** |
| **Default Serialization** | Python objects | `pickle` | **JSON (Safe)** | **JSON (Safe)** |
| **Worker Concurrency Model** | OS Threads | `fork()` per job | **Threads / `gevent`** | **Prefork / Threads / `gevent`** |
| **Workflows (Chains / Chords)** | `Future` chaining | Basic `depends_on` | Basic `pipeline` | **Full Canvas (`chain`, `group`, `chord`)** |
| **Cron / Periodic Scheduler** | No | `rq-scheduler` | `APScheduler` | **Built-in (`Celery Beat`)** |
| **Operational Complexity** | Zero | **Very Low** | **Low** | Medium-High |

---

## 7. Final Real-Time Project: Document Ingestion & Billing Pipeline (Celery Canvas + DLQ + Retries)

### Project Goal
Build a complete, runnable **Distributed Document Ingestion & Billing Pipeline** using **Celery**:
1. Configures a production-hardened Celery app (`acks_late=True`, `reject_on_worker_lost=True`, `worker_prefetch_multiplier=1`, JSON serialization, Beat schedule).
2. Demonstrates **Idempotency** (preventing duplicate charges on retry) and **Exponential Backoff Retries** (`autoretry_for`, `retry_backoff=True`, `retry_jitter=True`).
3. Routes exhausted/poison-pill tasks to an explicit **Dead-Letter Queue (DLQ)** via `on_failure`.
4. Orchestrates a **Celery Canvas `chain` + `chord`** (`extract_page` fan-out $\to$ `aggregate_document` $\to$ `bill_tenant`).
5. Runs **standalone** with `task_always_eager=True` (in-process synchronous Celery execution for local dev/CI without needing RabbitMQ/Redis running!).

```python
"""
Distributed Document Ingestion & Billing Pipeline (Celery Canvas + DLQ + Retries)
Requires: pip install celery
Run standalone: python 19_project_celery_pipeline.py
"""

from dataclasses import dataclass, field
from datetime import datetime, timezone
from typing import Any
from celery import Celery, Task, chain, chord, group
from celery.schedules import crontab


# ==============================================================================
# 1. PRODUCTION CELERY CONFIGURATION
# ==============================================================================
app = Celery("doc_pipeline")
app.conf.update(
    # In production, set broker_url="amqp://guest:guest@rabbitmq:5672//" or "redis://redis:6379/0"
    # and result_backend="redis://redis:6379/1"
    task_always_eager=True,           # Executes locally in-process for standalone demo/tests
    task_eager_propagates=True,
    task_serializer="json",
    accept_content=["json"],
    result_serializer="json",
    timezone="UTC",
    enable_utc=True,
    # Reliability settings:
    task_acks_late=True,              # ACK only after task succeeds
    task_reject_on_worker_lost=True,  # Requeue if worker is SIGKILLed
    worker_prefetch_multiplier=1,     # Fair dispatch for variable-duration tasks
    task_soft_time_limit=30,
    task_time_limit=60,
    beat_schedule={
        "nightly-dlq-audit": {
            "task": "doc_pipeline.audit_dlq",
            "schedule": crontab(hour=3, minute=0),
        }
    },
)


# ==============================================================================
# 2. IN-MEMORY IDEMPOTENCY STORE & DEAD-LETTER QUEUE (DLQ)
# ==============================================================================
PROCESSED_KEYS: set[str] = set()
DEAD_LETTER_QUEUE: list[dict[str, Any]] = []
TRANSIENT_ATTEMPTS: dict[str, int] = {}


class DlqBaseTask(Task):
    """Custom Task base class that routes permanent failures to a DLQ."""

    def on_failure(self, exc: Exception, task_id: str, args: tuple, kwargs: dict, einfo: Any) -> None:
        DEAD_LETTER_QUEUE.append(
            {
                "task_name": self.name,
                "task_id": task_id,
                "args": args,
                "kwargs": kwargs,
                "error": repr(exc),
                "failed_at": datetime.now(timezone.utc).isoformat(),
            }
        )


# ==============================================================================
# 3. PIPELINE TASKS (Extract -> Aggregate -> Bill)
# ==============================================================================
@app.task(
    base=DlqBaseTask,
    bind=True,
    autoretry_for=(ConnectionError,),
    retry_backoff=True,        # 1s, 2s, 4s...
    retry_jitter=True,
    max_retries=2,
)
def extract_page(self: Task, doc_id: str, page_num: int) -> dict[str, Any]:
    """Simulates OCR/text extraction with transient network failure on page 2."""
    key = f"{doc_id}:{page_num}"
    if page_num == 2 and TRANSIENT_ATTEMPTS.get(key, 0) == 0:
        TRANSIENT_ATTEMPTS[key] = 1
        raise ConnectionError("OCR microservice 503 — triggering automatic retry")

    return {"doc_id": doc_id, "page": page_num, "tokens": 150 * page_num}


@app.task(base=DlqBaseTask)
def aggregate_document(page_results: list[dict[str, Any]]) -> dict[str, Any]:
    """Chord callback: merges all extracted pages into a single summary."""
    doc_id = page_results[0]["doc_id"]
    total_tokens = sum(p["tokens"] for p in page_results)
    return {"doc_id": doc_id, "pages": len(page_results), "total_tokens": total_tokens}


@app.task(base=DlqBaseTask)
def bill_tenant(doc_summary: dict[str, Any], tenant_id: str, idempotency_key: str) -> dict[str, Any]:
    """Idempotent billing task: safe under at-least-once delivery (acks_late=True)."""
    if idempotency_key in PROCESSED_KEYS:
        return {"status": "duplicate_skipped", "idempotency_key": idempotency_key}

    cost_cents = doc_summary["total_tokens"] * 2
    PROCESSED_KEYS.add(idempotency_key)
    return {
        "status": "billed",
        "tenant_id": tenant_id,
        "doc_id": doc_summary["doc_id"],
        "cost_cents": cost_cents,
    }


@app.task(base=DlqBaseTask)
def poison_pill_task(doc_id: str) -> None:
    """Always fails with non-retryable ValueError -> routed to DEAD_LETTER_QUEUE."""
    raise ValueError(f"Corrupted PDF header in {doc_id}")


# ==============================================================================
# 4. RUNNABLE VERIFICATION
# ==============================================================================
if __name__ == "__main__":
    # 1. Execute Canvas Workflow:
    #    group(extract_page for pages 1..3) -> aggregate_document -> bill_tenant
    workflow = chain(
        chord(
            group(extract_page.s("doc-900", p) for p in (1, 2, 3)),
            aggregate_document.s(),
        ),
        bill_tenant.s(tenant_id="acme-corp", idempotency_key="idem-doc-900"),
    )

    result = workflow.apply_async().get()
    print("1. Canvas Workflow Result:", result)

    # 2. Verify idempotency on duplicate delivery
    dup_result = bill_tenant.apply_async(
        args=({"doc_id": "doc-900", "total_tokens": 900},),
        kwargs={"tenant_id": "acme-corp", "idempotency_key": "idem-doc-900"},
    ).get()
    print("2. Idempotency Check:", dup_result)

    # 3. Verify DLQ routing on permanent failure
    try:
        poison_pill_task.apply_async(args=("doc-bad",)).get()
    except ValueError:
        pass
    print("3. Dead-Letter Queue entries:", DEAD_LETTER_QUEUE)
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 18: Databases & Redis](18_databases_sqlalchemy_alembic_and_redis.md) | [Module 20: Browser Automation ➡️](20_browser_automation_playwright_and_selenium.md) |
| :--- | :---: | ---: |


---

## Part II: Deep Technical Internals, Reference Tables & Production Engineering

### 5. Broker Internals, Worker Pools & Delivery Guarantees

#### 5.1 AMQP (RabbitMQ) vs Redis List vs Redis Streams
Task queues rely on a broker to decouple producers from workers:
1. **AMQP 0-9-1 (RabbitMQ)**:
   - Producers publish to an **Exchange** (`direct`, `topic`, `fanout`), which routes messages via **Bindings** into durable **Queues**.
   - Workers open a long-lived TCP channel with `basic_qos(prefetch_count=N)` and send `basic_ack` after execution (or `basic_nack(requeue=False)` to route to an `x-dead-letter-exchange`).
   - True broker-level heartbeats detect dead TCP sockets in seconds.
2. **Redis Broker (Celery `RPUSH`/`BRPOP` + Unacked Hash)**:
   - Redis has no native AMQP `ack`. Celery simulates it using an internal `unacked` hash + `visibility_timeout` (default **3600s**).
   - **Critical Trap**: If a task runs longer than `visibility_timeout` (e.g., a 90-minute ETL job with default 1h timeout), Redis **re-delivers the task to a second worker** while the first is still running!
3. **Redis Streams (`XADD` / `XREADGROUP` / `XACK`)**:
   - Consumer groups track a Pending Entries List (PEL) per consumer, enabling explicit `XACK` and `XAUTOCLAIM` recovery of crashed workers without `visibility_timeout` guesswork.

#### 5.2 `acks_late=True` + `reject_on_worker_lost=True`
- **Default (`acks_late=False`)**: Worker acknowledges the message **immediately upon receipt** (before running your Python function). If the worker is `SIGKILL`ed (OOM/spot preemption), the task is **permanently lost**.
- **`acks_late=True`**: Worker acks **only after** the task returns. This upgrades delivery from *at-most-once* to **at-least-once**—requiring every task to be **idempotent**.
- **`task_reject_on_worker_lost=True`**: If a `prefork` child process dies from `SIGKILL`/`SIGSEGV`, Celery rejects (rather than acks) the message so it can be retried or dead-lettered. Note: for *poison pills* that deterministicly OOM the worker, `reject_on_worker_lost=True` can cause an infinite crash loop unless paired with `max_retries` or delivery-count tracking!

#### 5.3 Execution Pools: `prefork` vs `gevent`/`eventlet` vs `threads` vs RQ `fork()`
- **Celery `prefork` (Billiard)**: Master process forks `N` child OS processes (`--concurrency=4`). Bypasses the GIL for CPU-bound work. Use `--max-tasks-per-child=500` or `--max-memory-per-child=300000` (KB) to recycle workers and bound C-extension memory leaks.
- **Celery `gevent` / `eventlet`**: Single OS process with thousands of greenlets (`--concurrency=500`). Ideal for I/O-bound HTTP/LLM fan-out; **breaks** if any library makes blocking C-level calls without monkey-patching.
- **Celery `threads`**: Single process with `ThreadPoolExecutor`. Shares memory (great for ML inference models loaded once), subject to the GIL for pure Python.
- **RQ (`fork()` per job)**: RQ's `Worker` forks a fresh **work-horse** child process for **every single job** (`os.fork()`). When the job finishes, the child exits and the OS reclaims 100% of its memory (zero memory leaks, copy-on-write for pre-imported libraries), at the cost of ~5–15ms fork overhead per job.

#### 5.4 Celery `Canvas` (`chain`, `group`, `chord`) Internals
- **`chain(A.s() | B.s())`**: Embeds `B` inside `A`'s `callbacks` header. When `A` finishes, the worker itself calls `B.apply_async(args=(result_A,))`.
- **`group([A.s(), B.s(), C.s()])`**: Dispatches all subtasks concurrently and returns a `GroupResult`.
- **`chord(group(...), callback.s())`**: The hardest distributed primitive! In Redis, each subtask increments a completion counter (`INCR chord-unlock-<id>`) and pushes its result into a Redis list (`RPUSH`). Only the subtask whose `INCR` equals `group_size` triggers `callback.apply_async(args=(results,))`. If **one** subtask fails and isn't handled, the chord **never unlocks** (stalled barrier) unless `chord_error_callback` or `task_ignore_result=False` is properly configured.

#### 5.5 Dramatiq Actor Middleware Pipeline
Dramatiq separates broker I/O from cross-cutting concerns via ordered `Middleware` hooks (`before_enqueue`, `after_enqueue`, `before_process_message`, `after_process_message`, `before_ack`, `before_nack`):
- `AgeLimit`, `TimeLimit` (sends `Interrupt` exception to worker thread), `Retries` (exponential backoff with jitter), `Prometheus` (exposes `dramatiq_messages_total`, `dramatiq_message_duration_milliseconds`).

---

### 6. Complete API & Configuration Reference Tables

#### 6.1 Celery Production Configuration Reference

| Setting | Default | Production Recommendation | Technical Rationale |
| :--- | :--- | :--- | :--- |
| `task_acks_late` | `False` | `True` (for idempotent tasks) | Prevents silent task loss on `SIGKILL` / spot instance termination. |
| `task_reject_on_worker_lost` | `False` | `True` (with poison-pill guard) | Requeues task if child process crashes unexpectedly. |
| `worker_prefetch_multiplier` | `4` | `1` (for heterogeneous/long tasks) | `4` causes fast workers to hoard slow tasks in memory while idle workers starve. |
| `broker_transport_options` | `{}` | `{"visibility_timeout": 7200}` | Must exceed `max(task_time_limit)` to prevent duplicate execution in Redis. |
| `task_soft_time_limit` | `None` | e.g. `300` (5 min) | Raises `SoftTimeLimitExceeded` so task can clean up/checkpoint before hard kill. |
| `task_time_limit` | `None` | e.g. `360` (6 min) | Sends `SIGKILL` to child process if soft limit cleanup hangs. |
| `worker_max_tasks_per_child` | `None` | `500`–`2000` | Recycles `prefork` children to prevent unbounded heap fragmentation. |
| `result_expires` | `86400` | `3600` (or `task_ignore_result=True`) | Prevents Redis result backend from filling RAM with millions of tombstones. |
| `task_serializer` | `"json"` | `"json"` | **Never** use `"pickle"` on untrusted/shared brokers (arbitrary RCE on deserialization). |

#### 6.2 Celery vs Dramatiq vs RQ Architecture Matrix

| Dimension | Celery 5.x | Dramatiq 1.x | RQ (Redis Queue) |
| :--- | :--- | :--- | :--- |
| **Brokers** | RabbitMQ, Redis, SQS | RabbitMQ, Redis | Redis only |
| **Concurrency** | `prefork`, `gevent`, `eventlet`, `threads` | Multi-process + multi-thread | `fork()` per job (Linux/macOS) |
| **Workflows** | Built-in `Canvas` (`chain`/`group`/`chord`) | `pipeline`, `group` | `depends_on` DAG |
| **Periodic Tasks** | Celery Beat (`crontab`, `interval`) | External (`APScheduler` / cron) | `rq-scheduler` |
| **Memory Leak Safety** | `max_tasks_per_child` | `max_age` / worker restart | **100% isolated** (child exits after 1 job) |
| **Codebase Complexity** | High (huge config surface) | Low–Medium (clean middleware) | Very Low (Pythonic, minimal) |

#### 6.3 Dramatiq & RQ Key API Reference

| Library | Symbol / Hook | Behavior |
| :--- | :--- | :--- |
| **Dramatiq** | `@dramatiq.actor(max_retries=5, min_backoff=1000, max_backoff=60000, time_limit=300000)` | Declarative retry + exponential backoff + thread interrupt timeout (ms). |
| **Dramatiq** | `Middleware.before_process_message(broker, message)` | Raise `SkipMessage` to drop/short-circuit without retrying. |
| **RQ** | `queue.enqueue(fn, *args, retry=Retry(max=3, interval=[10, 30, 60]), job_timeout=180)` | Enqueues with explicit retry schedule & `SIGALRM` job timeout. |
| **RQ** | `FailedJobRegistry` / `StartedJobRegistry` | Built-in Redis ZSETs tracking started, failed, deferred, and scheduled jobs. |

---

### 7. Edge-Case Labs: Distributed Queue Failure Modes

#### Lab 7.1: `worker_prefetch_multiplier=4` Convoy Effect
With default `prefetch_multiplier=4` and `--concurrency=2`, Worker A reserves **8** tasks up front. If task #1 is a 10-minute video transcode and tasks #2–#8 are 10ms emails, Worker B sits **completely idle** while 7 emails wait behind the transcode! Set `worker_prefetch_multiplier=1` (and `-Ofair` in Celery) for fair dispatch.

#### Lab 7.2: `datetime` / `Decimal` / `UUID` Serialization Traps
Celery's default `"json"` serializer **cannot** serialize `Decimal`, `UUID`, or `datetime` without custom encoders (or converting to `str`/`isoformat()` at the boundary). Passing ORM model instances directly as task arguments raises `EncodeError`—always pass primitive IDs (`order_id: int`) and re-fetch inside the task.

#### Lab 7.3: Mutable Global State Across `gevent` / `threads`
In `gevent` or `threads` pools, module-level globals (e.g. a shared `requests.Session()` or non-thread-safe DB cursor) are shared across all concurrent tasks in that process. Use `threading.local()` or connection pools.

#### Lab 7.4: RabbitMQ `consumer_timeout` (30 min default in RabbitMQ 3.8+)
RabbitMQ 3.8+ closes the AMQP channel with `PRECONDITION_FAILED - delivery acknowledgement on channel X timed out` if a task holds an unacked message > 30 minutes. Either chunk long jobs into < 5-minute subtasks or increase `consumer_timeout` in `rabbitmq.conf`.

---

### 8. Production War Room: 6 Post-Mortem RCAs

#### RCA-1: Duplicate Charges from Redis `visibility_timeout` Expiry
- **Symptom**: Customers were double-charged during a slow third-party payment gateway outage.
- **Root Cause**: `visibility_timeout` was 3600s; a batch reconciliation task took 70 minutes. Redis re-delivered the unacked message to a second worker at minute 60, and the task lacked an idempotency key.
- **Fix**: Added an `idempotency_key` unique constraint in Postgres + `SET NX` lock, and split the batch into per-invoice subtasks (< 30s each).

#### RCA-2: Chord Barrier Deadlock (`chord_unlock` Spin Loop)
- **Symptom**: 10,000+ `celery.chord_unlock` tasks flooded the queue and starved all other work.
- **Root Cause**: One subtask inside `group(...)` raised an unhandled exception with `task_acks_late=True` and got dropped without notifying the chord barrier, while `chord_unlock` kept retrying every 1s.
- **Fix**: Attached `.on_error(handle_chord_failure.s())` (`link_error`), set `chord_retry_interval` backoff, and bounded `max_retries` on `chord_unlock`.

#### RCA-3: Fork-Safety Crash (`SIGSEGV`) with `libpq` / `grpc` in `prefork`
- **Symptom**: Celery `prefork` workers randomly segfaulted on the first DB/gRPC call after startup.
- **Root Cause**: `app.py` opened a SQLAlchemy connection pool / gRPC channel at **module import time** (before `os.fork()`). All child processes inherited the same socket FD and corrupted each other's TLS/wire state.
- **Fix**: Initialized connections inside `@worker_process_init.connect` (post-fork) instead of at module import time.

#### RCA-4: Poison Pill `SIGKILL` Crash Loop (`task_reject_on_worker_lost=True`)
- **Symptom**: All 8 Celery workers died every 10 seconds in an endless loop, taking down the entire queue.
- **Root Cause**: A malformed 800 MB CSV triggered an OOM `SIGKILL` in the child process. Because `task_reject_on_worker_lost=True`, Celery requeued the exact same message, which another worker immediately picked up and OOM'd on.
- **Fix**: Added RabbitMQ `x-delivery-limit` (quorum queues) + size pre-check, routing messages exceeding 3 OOM crashes to the DLQ.

#### RCA-5: Result Backend Redis OOM (`result_expires` Disabled)
- **Symptom**: Redis hit `maxmemory` and rejected all `LPUSH` enqueues (`OOM command not allowed`).
- **Root Cause**: 40 million fire-and-forget tasks had `ignore_result=False` (default) and `result_expires=None`, leaving 40M `celery-task-meta-*` keys in Redis forever.
- **Fix**: Set `task_ignore_result = True` globally (enabling `ignore_result=False` only on workflows/chords that read results) and `result_expires = 3600`.

#### RCA-6: `gevent` Event Loop Starvation from CPU-Bound PDF Parsing
- **Symptom**: Heartbeats failed and RabbitMQ disconnected `gevent` workers every few minutes.
- **Root Cause**: A developer added a pure-Python regex/PDF parser (2s of CPU work with zero `await`/I/O yields) into a `gevent` pool, blocking all 500 greenlets and the AMQP heartbeat greenlet.
- **Fix**: Moved CPU-bound tasks to a dedicated `prefork` queue (`-Q cpu_heavy`) and kept only I/O-bound tasks on `gevent`.

---

### 9. Deep-Dive Technical Scenarios (Scenarios 1–7)

#### Scenario 1: Redis `LMOVE` / `BRPOPLPUSH` Reliable Queue + `visibility_timeout` Reclaimer
Demonstrates how a Redis-backed broker prevents message loss using a `processing` list and a visibility-timeout reaper.

```python
from __future__ import annotations

import time
from collections import deque
from dataclasses import dataclass


@dataclass
class QueueMessage:
    msg_id: str
    payload: str
    started_at: float = 0.0
    attempts: int = 0


class ReliableRedisQueueSim:
    """Models Redis LMOVE (ready -> processing) + visibility_timeout reaper."""

    def __init__(self, visibility_timeout: float = 0.05) -> None:
        self.ready: deque[QueueMessage] = deque()
        self.processing: dict[str, QueueMessage] = {}
        self.dlq: list[QueueMessage] = []
        self.visibility_timeout = visibility_timeout

    def enqueue(self, msg_id: str, payload: str) -> None:
        self.ready.append(QueueMessage(msg_id=msg_id, payload=payload))

    def dequeue(self) -> QueueMessage | None:
        if not self.ready:
            return None
        msg = self.ready.popleft()
        msg.started_at = time.monotonic()
        msg.attempts += 1
        self.processing[msg.msg_id] = msg
        return msg

    def ack(self, msg_id: str) -> bool:
        return self.processing.pop(msg_id, None) is not None

    def reclaim_expired(self, max_attempts: int = 2) -> list[str]:
        now = time.monotonic()
        reclaimed: list[str] = []
        for mid in list(self.processing):
            msg = self.processing[mid]
            if now - msg.started_at >= self.visibility_timeout:
                del self.processing[mid]
                if msg.attempts >= max_attempts:
                    self.dlq.append(msg)
                else:
                    self.ready.append(msg)
                reclaimed.append(mid)
        return reclaimed


if __name__ == "__main__":
    q = ReliableRedisQueueSim(visibility_timeout=0.05)
    q.enqueue("job-1", "charge:$50")
    m = q.dequeue()
    assert m is not None
    time.sleep(0.06)  # Worker 1 hung past visibility_timeout!
    print("Scenario 1 reclaimed ->", q.reclaim_expired())
    m2 = q.dequeue()
    assert m2 is not None and m2.attempts == 2
    q.ack(m2.msg_id)
    print("Scenario 1 acked on attempt 2, remaining processing ->", q.processing)
```

#### Scenario 2: Idempotent Task Execution Under At-Least-Once Delivery (`acks_late=True`)
Proves that even when a worker crashes after committing a side effect (before `ack`), re-delivery is safe via an atomic idempotency ledger.

```python
from __future__ import annotations

import sqlite3


class IdempotentBillingWorker:
    def __init__(self) -> None:
        self.db = sqlite3.connect(":memory:")
        self.db.execute("CREATE TABLE idempotency (key TEXT PRIMARY KEY, result TEXT)")
        self.db.execute("CREATE TABLE charges (id INTEGER PRIMARY KEY, amount INT)")

    def run_task(self, idempotency_key: str, amount: int, crash_before_ack: bool = False) -> str:
        # Step 1: Atomic INSERT OR IGNORE / check inside same DB transaction as side effect
        try:
            with self.db:
                cur = self.db.execute(
                    "INSERT OR IGNORE INTO idempotency (key, result) VALUES (?, ?)",
                    (idempotency_key, "PENDING"),
                )
                if cur.rowcount == 0:
                    existing = self.db.execute(
                        "SELECT result FROM idempotency WHERE key = ?", (idempotency_key,)
                    ).fetchone()[0]
                    return f"SKIPPED_DUPLICATE:{existing}"

                self.db.execute("INSERT INTO charges (amount) VALUES (?)", (amount,))
                self.db.execute(
                    "UPDATE idempotency SET result = ? WHERE key = ?",
                    (f"CHARGED_{amount}", idempotency_key),
                )
        except Exception:
            raise

        if crash_before_ack:
            raise ConnectionResetError("Worker died before sending basic_ack!")
        return f"CHARGED_{amount}"


if __name__ == "__main__":
    w = IdempotentBillingWorker()
    try:
        w.run_task("inv-777", 4900, crash_before_ack=True)
    except ConnectionResetError as e:
        print("Scenario 2 (simulated crash) ->", e)

    # Broker redelivers the same message due to acks_late=True
    res = w.run_task("inv-777", 4900, crash_before_ack=False)
    charge_count = w.db.execute("SELECT COUNT(*) FROM charges").fetchone()[0]
    print("Scenario 2 (redelivery) ->", res, f"total_charges_in_db={charge_count}")
```

#### Scenario 3: Implementing Celery's `chord` Redis Barrier (`INCR` + `RPUSH` + `chord_unlock`)
Shows the exact atomic counter mechanism that coordinates `N` parallel `group` tasks before firing the `chord` callback.

```python
from __future__ import annotations

from concurrent.futures import ThreadPoolExecutor
import threading


class RedisChordBarrierSim:
    """Simulates Celery's Redis chord counter: only the Nth finisher triggers callback."""

    def __init__(self, expected_count: int) -> None:
        self.expected_count = expected_count
        self._lock = threading.Lock()
        self._counter = 0
        self._results: list[tuple[int, int]] = []
        self.callback_payload: list[int] | None = None

    def complete_subtask(self, idx: int, value: int) -> bool:
        with self._lock:
            self._results.append((idx, value))
            self._counter += 1  # Atomic Redis INCR
            if self._counter == self.expected_count:
                # Preserve group order by index
                self._results.sort(key=lambda pair: pair[0])
                self.callback_payload = [v for _, v in self._results]
                return True
            return False


if __name__ == "__main__":
    barrier = RedisChordBarrierSim(expected_count=5)
    with ThreadPoolExecutor(max_workers=5) as pool:
        triggers = list(pool.map(lambda i: barrier.complete_subtask(i, i * 10), range(5)))

    assert triggers.count(True) == 1  # Exactly ONE worker unlocks the chord!
    print("Scenario 3 -> triggers=", triggers, "callback_payload=", barrier.callback_payload)
```

#### Scenario 4: Exponential Backoff with Full Jitter + Poison Pill DLQ Router
Prevents thundering-herd retries when an upstream API recovers, and routes non-retryable errors to a Dead-Letter Queue.

```python
from __future__ import annotations

import random
from dataclasses import dataclass, field


@dataclass
class DLQRecord:
    task_name: str
    payload: dict
    error: str
    attempts: int


def compute_full_jitter_backoff(attempt: int, base_sec: float = 1.0, cap_sec: float = 60.0) -> float:
    """AWS-recommended Full Jitter: random(0, min(cap, base * 2^attempt))."""
    ceiling = min(cap_sec, base_sec * (2**attempt))
    return round(random.uniform(0.0, ceiling), 3)


def execute_with_dlq(
    task_name: str,
    payload: dict,
    fn,
    max_retries: int = 3,
    retryable: tuple[type[Exception], ...] = (TimeoutError, ConnectionError),
    dlq: list[DLQRecord] | None = None,
) -> object:
    dlq = dlq if dlq is not None else []
    for attempt in range(max_retries + 1):
        try:
            return fn(payload)
        except retryable as exc:
            if attempt == max_retries:
                dlq.append(DLQRecord(task_name, payload, f"MaxRetries:{exc}", attempt + 1))
                return None
            delay = compute_full_jitter_backoff(attempt)
            print(f"  retry {attempt + 1}/{max_retries} in {delay}s ({exc})")
        except Exception as fatal:
            # Non-retryable poison pill -> immediate DLQ without wasting retries!
            dlq.append(DLQRecord(task_name, payload, f"PoisonPill:{fatal}", attempt + 1))
            return None
    return None


if __name__ == "__main__":
    dlq: list[DLQRecord] = []
    calls = 0

    def flaky_http(p: dict) -> str:
        nonlocal calls
        calls += 1
        if calls < 3:
            raise TimeoutError("504 Gateway Timeout")
        return f"OK:{p['id']}"

    def bad_schema(p: dict) -> str:
        raise ValueError("Missing required field 'sku'")

    print("Scenario 4 (flaky) ->", execute_with_dlq("sync_order", {"id": 1}, flaky_http, dlq=dlq))
    print("Scenario 4 (poison) ->", execute_with_dlq("parse_csv", {"id": 2}, bad_schema, dlq=dlq))
    print("Scenario 4 DLQ ->", dlq)
```

#### Scenario 5: Dramatiq-Style Middleware Pipeline (`TimeLimit`, `Retries`, `PrometheusMetrics`)
Demonstrates how Dramatiq composes cross-cutting concerns around actor execution using ordered middleware hooks.

```python
from __future__ import annotations

import time
from typing import Callable


class Middleware:
    def before_process(self, ctx: dict) -> None: ...
    def after_process(self, ctx: dict, exc: Exception | None) -> None: ...


class MetricsMiddleware(Middleware):
    def __init__(self) -> None:
        self.counters: dict[str, int] = {"ok": 0, "err": 0}

    def before_process(self, ctx: dict) -> None:
        ctx["t0"] = time.perf_counter()

    def after_process(self, ctx: dict, exc: Exception | None) -> None:
        elapsed_ms = (time.perf_counter() - ctx["t0"]) * 1000
        self.counters["err" if exc else "ok"] += 1
        ctx["duration_ms"] = round(elapsed_ms, 2)


class RetryMiddleware(Middleware):
    def __init__(self, max_retries: int = 2) -> None:
        self.max_retries = max_retries
        self.requeued: list[str] = []

    def before_process(self, ctx: dict) -> None:
        ctx.setdefault("retries", 0)

    def after_process(self, ctx: dict, exc: Exception | None) -> None:
        if exc is not None and ctx["retries"] < self.max_retries:
            ctx["retries"] += 1
            self.requeued.append(f"{ctx['actor']}#retry-{ctx['retries']}")


def run_actor_pipeline(actor_fn: Callable[[], str], middlewares: list[Middleware], ctx: dict) -> None:
    for mw in middlewares:
        mw.before_process(ctx)
    exc: Exception | None = None
    try:
        ctx["result"] = actor_fn()
    except Exception as err:
        exc = err
    finally:
        for mw in reversed(middlewares):
            mw.after_process(ctx, exc)


if __name__ == "__main__":
    metrics = MetricsMiddleware()
    retries = RetryMiddleware(max_retries=2)
    ctx = {"actor": "send_webhook"}
    run_actor_pipeline(lambda: (_ for _ in ()).throw(ConnectionError("reset")), [metrics, retries], ctx)
    print("Scenario 5 ->", ctx, metrics.counters, retries.requeued)
```

#### Scenario 6: `worker_prefetch_multiplier=1` vs Greedy Prefetch Simulation
Proves why greedy prefetching (`prefetch=4`) starves idle workers when task durations are skewed.

```python
from __future__ import annotations


def simulate_dispatch(tasks: list[int], prefetch: int) -> dict[str, int]:
    """Tasks are durations in ms: one 1000ms job followed by 7 x 10ms jobs."""
    w1_queue: list[int] = []
    w2_queue: list[int] = []
    remaining = list(tasks)

    # Initial reservation
    for _ in range(prefetch):
        if remaining:
            w1_queue.append(remaining.pop(0))
    for _ in range(prefetch):
        if remaining:
            w2_queue.append(remaining.pop(0))

    # Simplified completion time: Worker 1 is stuck on 1000ms task while Worker 2 drains rest
    w1_time = sum(w1_queue)
    w2_time = sum(w2_queue) + sum(remaining)  # Worker 2 pulls remaining 10ms tasks
    return {"worker_1_total_ms": w1_time, "worker_2_total_ms": w2_time, "makespan_ms": max(w1_time, w2_time)}


if __name__ == "__main__":
    skewed_tasks = [1000, 10, 10, 10, 10, 10, 10, 10]
    print("Scenario 6 (prefetch=4 greedy) ->", simulate_dispatch(skewed_tasks, prefetch=4))
    print("Scenario 6 (prefetch=1 fair)   ->", simulate_dispatch(skewed_tasks, prefetch=1))
```

#### Scenario 7: RQ-Style Copy-on-Write (`fork()`) Isolation Simulation (Memory Leak Containment)
Illustrates why spawning a short-lived child process per job (using `multiprocessing.get_context("spawn"|"fork")`) prevents C-extension or global-cache leaks from accumulating in the parent worker.

```python
from __future__ import annotations

import multiprocessing as mp


_LEAKED_GLOBAL: list[bytes] = []


def _isolated_job(size_kb: int, q: mp.Queue) -> None:
    # Even if this job leaks memory into a global list, the child process exits right after!
    _LEAKED_GLOBAL.append(b"x" * (size_kb * 1024))
    q.put(len(_LEAKED_GLOBAL))


if __name__ == "__main__":
    ctx = mp.get_context("spawn")
    q: mp.Queue = ctx.Queue()
    for _ in range(3):
        p = ctx.Process(target=_isolated_job, args=(64, q))
        p.start()
        p.join()
    results = [q.get() for _ in range(3)]
    print("Scenario 7 -> child global lengths (each isolated = 1):", results, "parent:", len(_LEAKED_GLOBAL))
```


#### Scenario 8: Redis Streams (`XADD` / `XREADGROUP` / `XACK` / `XAUTOCLAIM`) Consumer Group Model
Demonstrates why Redis Streams surpass `BRPOP` lists: per-consumer Pending Entries List (PEL) and deterministic crash recovery without `visibility_timeout` guessing.

```python
from __future__ import annotations

import time
from dataclasses import dataclass


@dataclass
class StreamEntry:
    entry_id: str
    payload: dict
    delivered_to: str | None = None
    delivered_at: float = 0.0


class RedisStreamGroupSim:
    def __init__(self) -> None:
        self._seq = 0
        self.stream: list[StreamEntry] = []
        self.pel: dict[str, StreamEntry] = {}  # Pending Entries List (unacked)

    def xadd(self, payload: dict) -> str:
        self._seq += 1
        eid = f"{int(time.time() * 1000)}-{self._seq}"
        self.stream.append(StreamEntry(entry_id=eid, payload=payload))
        return eid

    def xreadgroup(self, consumer: str, count: int = 1) -> list[StreamEntry]:
        out: list[StreamEntry] = []
        for entry in self.stream:
            if entry.delivered_to is None and len(out) < count:
                entry.delivered_to = consumer
                entry.delivered_at = time.monotonic()
                self.pel[entry.entry_id] = entry
                out.append(entry)
        return out

    def xack(self, entry_id: str) -> bool:
        return self.pel.pop(entry_id, None) is not None

    def xautoclaim(self, new_consumer: str, min_idle_sec: float) -> list[StreamEntry]:
        now = time.monotonic()
        claimed: list[StreamEntry] = []
        for entry in self.pel.values():
            if now - entry.delivered_at >= min_idle_sec:
                entry.delivered_to = new_consumer
                entry.delivered_at = now
                claimed.append(entry)
        return claimed


if __name__ == "__main__":
    sg = RedisStreamGroupSim()
    eid = sg.xadd({"event": "invoice.paid", "id": 99})
    got = sg.xreadgroup("worker-1")
    time.sleep(0.03)
    # worker-1 crashed before XACK -> worker-2 reclaims via XAUTOCLAIM
    reclaimed = sg.xautoclaim("worker-2", min_idle_sec=0.02)
    sg.xack(eid)
    print("Scenario 8 -> got=", len(got), "reclaimed=", [e.entry_id for e in reclaimed], "pel_left=", len(sg.pel))
```

#### Scenario 9: AMQP Topic Exchange & Dead-Letter Exchange (`x-dead-letter-exchange`) Router
Models RabbitMQ's `topic` exchange wildcard routing (`orders.*`, `billing.#`) and automatic dead-letter routing on `basic_nack(requeue=False)`.

```python
from __future__ import annotations

import fnmatch
from dataclasses import dataclass


@dataclass
class AMQPMessage:
    routing_key: str
    body: dict
    headers: dict


class AMQPBrokerSim:
    def __init__(self) -> None:
        self.bindings: dict[str, list[str]] = {}  # pattern -> [queue_names]
        self.queues: dict[str, list[AMQPMessage]] = {"orders_q": [], "dlq": []}

    def bind(self, pattern: str, queue: str) -> None:
        self.bindings.setdefault(pattern, []).append(queue)

    def publish(self, routing_key: str, body: dict) -> None:
        msg = AMQPMessage(routing_key=routing_key, body=body, headers={})
        for pattern, queues in self.bindings.items():
            # AMQP '#' matches multi-level; '*' matches single segment
            glob_pat = pattern.replace("#", "*").replace(".", "/")
            if fnmatch.fnmatch(routing_key.replace(".", "/"), glob_pat):
                for q in queues:
                    self.queues[q].append(msg)

    def basic_nack_to_dlq(self, queue: str, msg: AMQPMessage, reason: str) -> None:
        msg.headers["x-death-reason"] = reason
        msg.headers["x-original-queue"] = queue
        self.queues["dlq"].append(msg)


if __name__ == "__main__":
    broker = AMQPBrokerSim()
    broker.bind("orders.#", "orders_q")
    broker.publish("orders.eu.created", {"order_id": 501})
    msg = broker.queues["orders_q"].pop(0)
    broker.basic_nack_to_dlq("orders_q", msg, "SchemaValidationError")
    print("Scenario 9 -> DLQ:", broker.queues["dlq"])
```

#### Scenario 10: Celery `SoftTimeLimitExceeded` Graceful Checkpoint & Cleanup
Demonstrates how catching `SoftTimeLimitExceeded` lets a long-running task persist progress before `SIGKILL` arrives.

```python
from __future__ import annotations


class SoftTimeLimitExceeded(Exception):
    pass


def process_large_export(rows: list[int], soft_limit_at_idx: int) -> dict[str, object]:
    checkpoint_idx = 0
    processed: list[int] = []
    try:
        for idx, row in enumerate(rows):
            if idx == soft_limit_at_idx:
                raise SoftTimeLimitExceeded("Task exceeded 300s soft time limit")
            processed.append(row * 2)
            checkpoint_idx = idx + 1
        return {"status": "complete", "count": len(processed)}
    except SoftTimeLimitExceeded:
        # Persist checkpoint so the retried task resumes at checkpoint_idx instead of 0!
        return {"status": "checkpointed", "resume_from": checkpoint_idx, "partial": len(processed)}


if __name__ == "__main__":
    res = process_large_export(list(range(100)), soft_limit_at_idx=42)
    print("Scenario 10 ->", res)
```

#### Scenario 11: Transactional Outbox Pattern (Eliminating Dual-Write Race Conditions)
Shows how to write both the business row and an `outbox` event inside **one** SQLite/Postgres transaction, then relay outbox rows reliably to the task queue.

```python
from __future__ import annotations

import json
import sqlite3


def demo_transactional_outbox() -> None:
    conn = sqlite3.connect(":memory:")
    conn.executescript(
        """
        CREATE TABLE orders (id INTEGER PRIMARY KEY, total INT);
        CREATE TABLE outbox (id INTEGER PRIMARY KEY, topic TEXT, payload TEXT, published INT DEFAULT 0);
        """
    )

    # 1. Atomic business write + outbox insert (zero chance of DB commit without task enqueue!)
    with conn:
        cur = conn.execute("INSERT INTO orders (total) VALUES (?)", (12500,))
        order_id = cur.lastrowid
        conn.execute(
            "INSERT INTO outbox (topic, payload) VALUES (?, ?)",
            ("order.created", json.dumps({"order_id": order_id, "total": 12500})),
        )

    # 2. Relay worker polls unpublished outbox rows and marks published=1 after broker ack
    pending = conn.execute("SELECT id, topic, payload FROM outbox WHERE published = 0").fetchall()
    dispatched = []
    with conn:
        for oid, topic, payload in pending:
            dispatched.append((topic, json.loads(payload)))
            conn.execute("UPDATE outbox SET published = 1 WHERE id = ?", (oid,))

    print("Scenario 11 (outbox relayed) ->", dispatched)


if __name__ == "__main__":
    demo_transactional_outbox()
```

#### Scenario 12: Token-Bucket Rate-Limited Worker Queue (Protecting Downstream APIs)
Prevents 100 Celery workers from blowing through a third-party API's 10 req/sec quota (`rate_limit="10/s"`).

```python
from __future__ import annotations

import time


class TokenBucket:
    def __init__(self, rate_per_sec: float, capacity: float) -> None:
        self.rate = rate_per_sec
        self.capacity = capacity
        self.tokens = capacity
        self.last = time.monotonic()

    def try_consume(self, amount: float = 1.0, now: float | None = None) -> bool:
        t = now if now is not None else time.monotonic()
        self.tokens = min(self.capacity, self.tokens + (t - self.last) * self.rate)
        self.last = t
        if self.tokens >= amount:
            self.tokens -= amount
            return True
        return False


if __name__ == "__main__":
    bucket = TokenBucket(rate_per_sec=5.0, capacity=3.0)
    t0 = 100.0
    burst = [bucket.try_consume(1.0, t0) for _ in range(5)]
    after_200ms = bucket.try_consume(1.0, t0 + 0.21)
    print("Scenario 12 -> burst(cap=3)=", burst, "after_200ms=", after_200ms)
```

#### Scenario 13: Celery `chain` + `group` DAG Execution & `link_error` Handler
Simulates a multi-stage `chain(fetch_user | group(send_email, send_push) | audit)` with error propagation (`link_error`).

```python
from __future__ import annotations

from typing import Callable


def run_dag(stages: list[Callable], initial: object, on_error: Callable[[Exception], str]) -> object:
    val = initial
    try:
        for stage in stages:
            val = stage(val)
        return val
    except Exception as exc:
        return on_error(exc)


if __name__ == "__main__":
    res_ok = run_dag(
        [
            lambda uid: {"uid": uid, "email": "ada@example.com"},
            lambda u: [f"emailed:{u['email']}", f"pushed:{u['uid']}"],
            lambda logs: {"status": "done", "steps": logs},
        ],
        initial=42,
        on_error=lambda e: f"DLQ:{e}",
    )
    res_err = run_dag(
        [lambda uid: (_ for _ in ()).throw(RuntimeError("UserNotFound"))],
        initial=99,
        on_error=lambda e: f"link_error_caught:{e}",
    )
    print("Scenario 13 -> ok=", res_ok, "| err=", res_err)
```

#### Scenario 14: Priority Queue Starvation & Weighted Fair Queueing (`Q_high`, `Q_default`, `Q_bulk`)
Demonstrates why strict priority polling (`Q_high` always before `Q_bulk`) starves bulk jobs, and how weighted round-robin prevents starvation.

```python
from __future__ import annotations

from collections import deque


def weighted_fair_drain(queues: dict[str, deque[str]], weights: dict[str, int]) -> list[str]:
    order: list[str] = []
    while any(queues.values()):
        for qname, w in weights.items():
            for _ in range(w):
                if queues[qname]:
                    order.append(queues[qname].popleft())
    return order


if __name__ == "__main__":
    qs = {
        "high": deque(["h1", "h2", "h3", "h4"]),
        "default": deque(["d1", "d2"]),
        "bulk": deque(["b1", "b2"]),
    }
    drained = weighted_fair_drain(qs, {"high": 3, "default": 2, "bulk": 1})
    print("Scenario 14 (weighted fair) ->", drained)
```

#### Scenario 15: Post-Fork Connection Pool Re-Initialization (`worker_process_init`)
Models why opening a DB connection before `os.fork()` corrupts child state and how a post-fork hook resets the pool cleanly.

```python
from __future__ import annotations

import os


class ForkSafePool:
    def __init__(self) -> None:
        self.owner_pid: int | None = None
        self.conn_id: int = 0

    def ensure_post_fork(self) -> int:
        pid = os.getpid()
        if self.owner_pid != pid:
            # Child process detected! Discard inherited parent socket and open fresh pool.
            self.owner_pid = pid
            self.conn_id += 100
        return self.conn_id


if __name__ == "__main__":
    pool = ForkSafePool()
    parent_conn = pool.ensure_post_fork()
    # Simulate child PID change after fork
    pool.owner_pid = -1
    child_conn = pool.ensure_post_fork()
    print(f"Scenario 15 -> parent_conn={parent_conn}, child_reinit_conn={child_conn}")
```

#### Scenario 16: Cron / Celery Beat Singleton Lock (Preventing Duplicate Scheduled Runs)
Shows how to guard periodic Beat tasks with a Redis `SET NX PX` lease so horizontal Beat replicas or slow runs never overlap.

```python
from __future__ import annotations

import time


class BeatSingletonGuard:
    def __init__(self) -> None:
        self._leases: dict[str, float] = {}

    def try_acquire(self, task_name: str, ttl_sec: float, now: float | None = None) -> bool:
        t = now if now is not None else time.monotonic()
        if self._leases.get(task_name, 0.0) > t:
            return False
        self._leases[task_name] = t + ttl_sec
        return True


if __name__ == "__main__":
    guard = BeatSingletonGuard()
    first = guard.try_acquire("nightly_reconcile", ttl_sec=60.0, now=1000.0)
    dup = guard.try_acquire("nightly_reconcile", ttl_sec=60.0, now=1005.0)
    next_run = guard.try_acquire("nightly_reconcile", ttl_sec=60.0, now=1061.0)
    print("Scenario 16 ->", {"first": first, "overlap_blocked": not dup, "next_run": next_run})
```

---

### 10. Architecture & Production Diagnostic Playbook

```mermaid
flowchart LR
    API["Web API (FastAPI / Django)"] -->|"Transactional Outbox / on_commit"| Broker["RabbitMQ / Redis Streams"]
    Broker -->|"prefetch=1, acks_late=True"| W1["Prefork Workers (CPU / ML)"]
    Broker -->|"gevent / threads"| W2["IO Workers (Webhooks / LLM)"]
    W1 -->|"Permanent Failure / Max Retries"| DLQ["Dead-Letter Queue + Alerting"]
    W1 -->|"Idempotency Key Check"| DB[("PostgreSQL")]
```

#### Production Task Queue Checklist
1. **Delivery & Idempotency**: Enable `task_acks_late=True` and `worker_prefetch_multiplier=1` for critical tasks, and enforce an **idempotency key** in DB/Redis before any external side effect.
2. **Serialization & Fork Safety**: Always use `json` (never `pickle`), pass primitive IDs instead of ORM objects, and initialize DB/gRPC pools in `@worker_process_init.connect`.
3. **Timeouts & Memory Bounds**: Set both `task_soft_time_limit` and `task_time_limit`, keep `visibility_timeout > task_time_limit`, and set `worker_max_tasks_per_child` to contain leaks.
4. **Dead-Letter Observability**: Route permanent failures (`ValueError`, `ValidationError`) straight to a DLQ without retries, and alert on DLQ depth > 0.

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 18: Databases & Redis](18_databases_sqlalchemy_alembic_and_redis.md) | [Module 20: Browser Automation ➡️](20_browser_automation_playwright_and_selenium.md) |
| :--- | :---: | ---: |


---

## Part III: Extended Production Labs, Scenarios 17–24 & Troubleshooting Matrix

### 11. Extended Technical Scenarios (Scenarios 17–24)

#### Scenario 17: Celery `task_routes` & Dedicated Queue Isolation (CPU vs I/O vs High-Priority)
Demonstrates routing rules so slow PDF/ML tasks never starve fast password-reset emails.

```python
from __future__ import annotations


TASK_ROUTES = {
    "auth.send_reset_email": {"queue": "high_priority", "routing_key": "high.auth"},
    "billing.generate_pdf": {"queue": "cpu_heavy", "routing_key": "cpu.billing"},
    "webhooks.deliver": {"queue": "io_bound", "routing_key": "io.webhooks"},
}


def resolve_route(task_name: str) -> dict[str, str]:
    return TASK_ROUTES.get(task_name, {"queue": "default", "routing_key": "default"})


if __name__ == "__main__":
    for name in ("auth.send_reset_email", "billing.generate_pdf", "analytics.rollup"):
        print(f"Scenario 17 -> {name} => {resolve_route(name)}")
```

#### Scenario 18: Graceful Worker Warm Shutdown (`SIGTERM` vs `SIGKILL` Cold Shutdown)
Models Celery's two-stage shutdown: `SIGTERM` stops accepting new tasks and finishes active ones; a second `SIGTERM` (or timeout) triggers `SIGKILL` + `reject_on_worker_lost`.

```python
from __future__ import annotations

import asyncio


class CeleryWorkerShutdownSim:
    def __init__(self) -> None:
        self.accepting = True
        self.active_task: str | None = None
        self.requeued: list[str] = []

    async def run_job(self, job_id: str, duration: float) -> str:
        self.active_task = job_id
        try:
            await asyncio.sleep(duration)
            return f"acked:{job_id}"
        except asyncio.CancelledError:
            # Cold shutdown (SIGKILL) with task_reject_on_worker_lost=True
            self.requeued.append(job_id)
            raise
        finally:
            self.active_task = None


async def demo_warm_vs_cold() -> None:
    w = CeleryWorkerShutdownSim()
    t = asyncio.create_task(w.run_job("job-101", 0.03))
    await asyncio.sleep(0.005)
    w.accepting = False  # Warm shutdown: stop prefetching, wait for job-101
    print("Scenario 18 (warm) ->", await t, "requeued=", w.requeued)


if __name__ == "__main__":
    asyncio.run(demo_warm_vs_cold())
```

#### Scenario 19: Circuit Breaker Inside Tasks (Stopping Cascading Retries on Dead Downstream)
Prevents 500 queued tasks from hammering an already-down Stripe/OpenAI endpoint when failure rate exceeds threshold.

```python
from __future__ import annotations

import time


class TaskCircuitBreaker:
    def __init__(self, failure_threshold: int = 3, open_sec: float = 10.0) -> None:
        self.failure_threshold = failure_threshold
        self.open_sec = open_sec
        self.failures = 0
        self.opened_until = 0.0

    def allow(self, now: float | None = None) -> bool:
        t = now if now is not None else time.monotonic()
        return t >= self.opened_until

    def record_failure(self, now: float | None = None) -> None:
        t = now if now is not None else time.monotonic()
        self.failures += 1
        if self.failures >= self.failure_threshold:
            self.opened_until = t + self.open_sec

    def record_success(self) -> None:
        self.failures = 0
        self.opened_until = 0.0


if __name__ == "__main__":
    cb = TaskCircuitBreaker(failure_threshold=2, open_sec=30.0)
    t0 = 100.0
    cb.record_failure(t0)
    cb.record_failure(t0 + 1)
    print("Scenario 19 -> open_at_102=", not cb.allow(t0 + 2), "reclosed_at_132=", cb.allow(t0 + 32))
```

#### Scenario 20: Chunked Fan-Out (`chunks(items, n)`) to Avoid Broker Message Bloat
Shows why splitting 10,000 IDs into batches of 100 (`chunks`) beats both 1 giant 50 MB message and 10,000 tiny broker round-trips.

```python
from __future__ import annotations


def chunk_ids(items: list[int], batch_size: int) -> list[list[int]]:
    return [items[i : i + batch_size] for i in range(0, len(items), batch_size)]


if __name__ == "__main__":
    ids = list(range(1, 251))
    batches = chunk_ids(ids, 100)
    print(f"Scenario 20 -> {len(ids)} items split into {len(batches)} batches: {[len(b) for b in batches]}")
```

#### Scenario 21: Deduplicating Enqueues (`unique_task` Redis Lock Before `apply_async`)
Prevents a burst of 200 webhook events for the same `user_id` from enqueueing 200 identical `recompute_feed(user_id)` tasks.

```python
from __future__ import annotations


class EnqueueDeduplicator:
    def __init__(self) -> None:
        self._active_keys: set[str] = set()
        self.enqueued: list[str] = []

    def enqueue_once(self, task_key: str) -> bool:
        # Equivalent to Redis SET enqueue_lock:<task_key> 1 NX EX 60
        if task_key in self._active_keys:
            return False
        self._active_keys.add(task_key)
        self.enqueued.append(task_key)
        return True

    def mark_started_or_done(self, task_key: str) -> None:
        self._active_keys.discard(task_key)


if __name__ == "__main__":
    dedup = EnqueueDeduplicator()
    outcomes = [dedup.enqueue_once("recompute:user:42") for _ in range(5)]
    print("Scenario 21 ->", outcomes, "queue=", dedup.enqueued)
```

#### Scenario 22: RQ `Retry(max=3, interval=[10, 30, 60])` Explicit Schedule Simulator
Models RQ's deterministic retry-interval list and `FailedJobRegistry` transition on exhaustion.

```python
from __future__ import annotations


def rq_retry_schedule(intervals: list[int], fn) -> tuple[str, list[int]]:
    waits: list[int] = []
    for attempt in range(len(intervals) + 1):
        try:
            return fn(), waits
        except Exception:
            if attempt >= len(intervals):
                return "MOVED_TO_FAILED_REGISTRY", waits
            waits.append(intervals[attempt])
    return "UNREACHABLE", waits


if __name__ == "__main__":
    calls = 0

    def fail_twice() -> str:
        nonlocal calls
        calls += 1
        if calls < 3:
            raise ConnectionError("Down")
        return "SUCCESS"

    print("Scenario 22 (succeeds 3rd try) ->", rq_retry_schedule([10, 30, 60], fail_twice))
    print("Scenario 22 (exhausted)        ->", rq_retry_schedule([10, 30, 60], lambda: (_ for _ in ()).throw(ValueError("bad"))))
```

#### Scenario 23: Correlation ID Propagation Across Web -> Broker -> Worker Logs
Demonstrates passing `trace_id` in task headers (rather than function args) so structured logs stay linked end-to-end.

```python
from __future__ import annotations

from contextvars import ContextVar

_trace_id: ContextVar[str] = ContextVar("trace_id", default="none")


def produce_message(payload: dict) -> dict:
    return {"headers": {"X-Trace-Id": _trace_id.get()}, "body": payload}


def consume_message(envelope: dict) -> str:
    token = _trace_id.set(envelope["headers"].get("X-Trace-Id", "none"))
    try:
        return f"worker_log trace_id={_trace_id.get()} body={envelope['body']}"
    finally:
        _trace_id.reset(token)


if __name__ == "__main__":
    tok = _trace_id.set("req-abc-987")
    msg = produce_message({"order_id": 12})
    _trace_id.reset(tok)
    print("Scenario 23 ->", consume_message(msg))
```

#### Scenario 24: Autoscaling Worker Pool Based on Queue Depth & Oldest Message Age
Computes desired worker replicas from queue backlog and SLA target latency rather than naive CPU% (which misses I/O-bound queue backlogs).

```python
from __future__ import annotations

import math


def compute_desired_workers(
    queue_depth: int,
    avg_task_sec: float,
    target_drain_sec: float,
    min_workers: int = 2,
    max_workers: int = 50,
) -> int:
    if queue_depth == 0:
        return min_workers
    needed = math.ceil((queue_depth * avg_task_sec) / target_drain_sec)
    return max(min_workers, min(max_workers, needed))


if __name__ == "__main__":
    print("Scenario 24 (1000 jobs, 0.5s each, 60s SLA) ->", compute_desired_workers(1000, 0.5, 60.0), "workers")
```

---

### 12. Diagnostic & Troubleshooting Matrix (Celery, Dramatiq & RQ)

| Symptom | Likely Root Cause | Fast Verification | Permanent Fix |
| :--- | :--- | :--- | :--- |
| Tasks execute twice after 60 min | Redis `visibility_timeout` (3600s) expired | Check task duration vs `visibility_timeout` | Increase `visibility_timeout`, chunk jobs, add idempotency |
| Idle workers while 1 worker has huge backlog | `worker_prefetch_multiplier=4` hoarding | `celery -A app inspect reserved` | Set `worker_prefetch_multiplier=1` + `-Ofair` |
| `chord_unlock` flooding queue | Subtask failed without `link_error` | Inspect `celery-task-meta-*` & active tasks | Add `.on_error(...)`, set `max_retries` |
| Worker `SIGSEGV` on first DB query | DB/gRPC client opened before `os.fork()` | Check module-level imports | Initialize pools in `@worker_process_init.connect` |
| Redis OOM on result backend | `ignore_result=False` + `result_expires=None` | `SCAN 0 MATCH celery-task-meta-*` | Set `task_ignore_result=True` & `result_expires=3600` |
| RabbitMQ `PRECONDITION_FAILED` channel close | Task exceeded 30-min `consumer_timeout` | Check RabbitMQ logs for `delivery acknowledgement timed out` | Split tasks < 5 min or tune `consumer_timeout` |


---

## Part IV: Production Architecture Deep-Dives & Quick-Reference Cheat Sheets

### 13. Extended Scenarios (Scenarios 25–30): Delayed Queues, Schema Versioning, Progress Streaming & DLQ Replay

#### Scenario 25: Redis `ZSET` Delayed / Scheduled Task Queue (`ETA` / `countdown`)
Demonstrates how Celery/Dramatiq implement `apply_async(countdown=60)` using a Redis Sorted Set (`ZADD delay_q <unix_ts> <payload>`) and a periodic mover (`ZRANGEBYSCORE`).

```python
from __future__ import annotations

import bisect


class ZSetDelayQueue:
    def __init__(self) -> None:
        self._zset: list[tuple[float, str]] = []
        self.ready: list[str] = []

    def schedule(self, task_id: str, execute_at: float) -> None:
        bisect.insort(self._zset, (execute_at, task_id))

    def promote_due(self, now: float) -> list[str]:
        promoted: list[str] = []
        while self._zset and self._zset[0][0] <= now:
            _, tid = self._zset.pop(0)
            self.ready.append(tid)
            promoted.append(tid)
        return promoted


if __name__ == "__main__":
    dq = ZSetDelayQueue()
    dq.schedule("email:welcome:1", 105.0)
    dq.schedule("trial:expire:2", 160.0)
    print("Scenario 25 (t=110) ->", dq.promote_due(110.0), "remaining=", dq._zset)
```

#### Scenario 26: Rolling-Deploy Task Payload Schema Versioning (`v1` -> `v2`)
Prevents `TypeError: got an unexpected keyword argument` when old web pods enqueue `v1` payloads while new worker pods expect `v2`.

```python
from __future__ import annotations


def normalize_invoice_payload(payload: dict) -> dict:
    """Backward-compatible consumer adapter during rolling deployments."""
    version = payload.get("schema_version", 1)
    if version == 1:
        return {
            "schema_version": 2,
            "invoice_id": payload["id"],
            "amount_cents": int(payload["amount"] * 100),
            "currency": "USD",
        }
    return payload


if __name__ == "__main__":
    v1_msg = {"id": "inv-1", "amount": 19.5}
    print("Scenario 26 -> normalized:", normalize_invoice_payload(v1_msg))
```

#### Scenario 27: Task Progress Streaming (`update_state(state="PROGRESS", meta=...)`)
Shows how long-running tasks report percentage progress to a UI polling endpoint without mutating business tables on every iteration.

```python
from __future__ import annotations


class ProgressReporter:
    def __init__(self) -> None:
        self.states: list[dict] = []

    def update_state(self, state: str, meta: dict) -> None:
        self.states.append({"state": state, "meta": meta})


def run_batch_with_progress(total: int, reporter: ProgressReporter) -> dict:
    for i in range(1, total + 1):
        if i % 2 == 0 or i == total:
            reporter.update_state("PROGRESS", {"current": i, "total": total, "pct": int(i / total * 100)})
    return {"state": "SUCCESS", "processed": total}


if __name__ == "__main__":
    rep = ProgressReporter()
    final = run_batch_with_progress(6, rep)
    print("Scenario 27 ->", rep.states, "final=", final)
```

#### Scenario 28: Dead-Letter Queue (DLQ) Inspection & Safe Selective Replay
Demonstrates filtering DLQ records by exception type, patching bad metadata, and re-enqueueing safely without replaying permanent schema poison pills.

```python
from __future__ import annotations

from dataclasses import dataclass


@dataclass
class DeadLetterItem:
    msg_id: str
    error_type: str
    payload: dict
    replayable: bool


def replay_transient_dlq(dlq: list[DeadLetterItem]) -> tuple[list[str], list[str]]:
    replayed: list[str] = []
    quarantined: list[str] = []
    for item in dlq:
        if item.replayable:
            replayed.append(item.msg_id)
        else:
            quarantined.append(item.msg_id)
    return replayed, quarantined


if __name__ == "__main__":
    items = [
        DeadLetterItem("m1", "ConnectionTimeout", {"id": 1}, replayable=True),
        DeadLetterItem("m2", "ValueError:BadPDF", {"id": 2}, replayable=False),
        DeadLetterItem("m3", "HTTP503", {"id": 3}, replayable=True),
    ]
    print("Scenario 28 ->", replay_transient_dlq(items))
```

#### Scenario 29: Tenant Fair-Share Concurrency Cap (Noisy Neighbor Prevention)
Prevents a single enterprise tenant uploading 50,000 jobs from monopolizing all worker slots and starving other tenants.

```python
from __future__ import annotations


class TenantFairSemaphore:
    def __init__(self, max_per_tenant: int = 2) -> None:
        self.max_per_tenant = max_per_tenant
        self._active: dict[str, int] = {}

    def try_acquire(self, tenant_id: str) -> bool:
        cur = self._active.get(tenant_id, 0)
        if cur >= self.max_per_tenant:
            return False
        self._active[tenant_id] = cur + 1
        return True

    def release(self, tenant_id: str) -> None:
        if self._active.get(tenant_id, 0) > 0:
            self._active[tenant_id] -= 1


if __name__ == "__main__":
    sem = TenantFairSemaphore(max_per_tenant=2)
    acme = [sem.try_acquire("acme") for _ in range(4)]
    beta = [sem.try_acquire("beta") for _ in range(2)]
    print("Scenario 29 -> acme_allowed=", acme, "beta_allowed=", beta)
```

#### Scenario 30: Worker Healthcheck (`celery inspect ping` / Heartbeat File Touch)
Models Kubernetes `livenessProbe` for headless worker pods (which have no HTTP port) using a heartbeat timestamp file updated on every event-loop tick.

```python
from __future__ import annotations

import time


def is_worker_healthy(last_heartbeat_ts: float, max_stale_sec: float = 30.0, now: float | None = None) -> bool:
    t = now if now is not None else time.monotonic()
    return (t - last_heartbeat_ts) <= max_stale_sec


if __name__ == "__main__":
    t0 = 1000.0
    print("Scenario 30 -> fresh:", is_worker_healthy(t0, now=1010.0), "stalled:", is_worker_healthy(t0, now=1045.0))
```

---

### 14. Task Queue Selection & Configuration Cheat Sheet

| Use Case | Best Tool + Pool | Critical Settings |
| :--- | :--- | :--- |
| Complex DAGs (`chain`/`group`/`chord`) + RabbitMQ | **Celery** (`prefork` / `gevent`) | `acks_late=True`, `prefetch=1`, `reject_on_worker_lost=True` |
| Clean Pythonic actors + Prometheus + fast retries | **Dramatiq** + Redis/RabbitMQ | `Retries`, `TimeLimit`, `Prometheus` middleware |
| Zero memory-leak isolated Python jobs | **RQ** + Redis | `Retry(max=3, interval=[...])`, `job_timeout` |
| CPU-bound ML/PDF/Video | `prefork` + dedicated `cpu_heavy` queue | `worker_max_tasks_per_child=500`, post-fork pool init |
| High-fanout HTTP/LLM webhooks | `gevent` / `threads` + rate limit | Token bucket, circuit breaker, `task_ignore_result=True` |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 18: Databases & Redis](18_databases_sqlalchemy_alembic_and_redis.md) | [Module 20: Browser Automation ➡️](20_browser_automation_playwright_and_selenium.md) |
| :--- | :---: | ---: |


---

## Part V: Senior Engineering Review, Worker Tuning & Latency Budgets

### 15. Worker Pool Tuning & Throughput Reference

| Workload Profile | Recommended Pool | Concurrency Formula | Key Tuning Flags |
| :--- | :--- | :--- | :--- |
| CPU-bound (PDF, ML, image resize) | Celery `prefork` | `CPU cores` (1 worker/core) | `--prefetch-multiplier=1 --max-tasks-per-child=500` |
| I/O-bound (HTTP webhooks, LLM APIs) | Celery `gevent` / `threads` | `50`–`500` greenlets/process | `--pool=gevent -c 200` + rate limits |
| Leaky C-extensions / strict isolation | **RQ** (`fork()` per job) | `CPU cores` | `job_timeout=180`, `Retry(max=3)` |
| High-throughput Pythonic microservices | **Dramatiq** | `processes * threads` | `Retries`, `TimeLimit`, `Prometheus` |

### 16. Senior Code-Review Checklist & Architecture Q&A

1. **Why is `acks_late=True` dangerous without idempotency?**
   `acks_late=True` provides *at-least-once* delivery: if a worker crashes after committing a side effect (e.g. charging a card) but before sending `basic_ack`, the broker redelivers the message. Every `acks_late` task must check an idempotency key.
2. **What happens if a Redis-backed Celery task runs longer than `visibility_timeout`?**
   Redis re-queues the unacked message after `visibility_timeout` (default 3600s), causing two workers to execute the same task concurrently. Always set `visibility_timeout > max(task_time_limit)`.
3. **Why should you never pass SQLAlchemy/Django ORM objects as Celery task arguments?**
   ORM instances are not JSON-serializable, may carry stale/uncommitted state, and bind to a closed DB session. Pass primitive primary keys (`order_id: int`) and re-fetch inside the task after `transaction.on_commit()`.
4. **How does `chord` synchronization work in Redis, and how can it stall?**
   Each `group` subtask atomically increments a Redis counter (`INCR`) and appends its result (`RPUSH`). Only the Nth finisher triggers the `chord` callback. If one subtask fails without `link_error` or `task_ignore_result=False`, the counter never reaches `N` and `chord_unlock` spins.
5. **Why does `worker_prefetch_multiplier=4` cause worker starvation?**
   A single worker reserves 4 tasks in memory at once. If task #1 is slow (10 min), tasks #2–#4 sit blocked in that worker's local buffer even while sibling workers are completely idle.
6. **How do you prevent poison-pill OOM crash loops when `task_reject_on_worker_lost=True`?**
   Use RabbitMQ quorum queues with `x-delivery-limit` (or track delivery counts in Redis) so messages that `SIGKILL` workers `N` times are routed to a Dead-Letter Queue instead of crashing every worker forever.
7. **Why must DB/gRPC pools be initialized in `@worker_process_init` for `prefork`?**
   Objects created at module import time are shared across `os.fork()`, causing multiple child processes to share the same underlying TCP socket FD and corrupt TLS/protocol state (`SIGSEGV`).

### 17. Scenario 31: Idempotent Webhook Delivery with Exponential Backoff & HMAC Signing
Combines outgoing webhook HMAC-SHA256 signing, `X-Idempotency-Key` header generation, and bounded exponential backoff for reliable async delivery.

```python
from __future__ import annotations

import hashlib
import hmac
import json
import time


def build_webhook_request(secret: bytes, event_id: str, payload: dict) -> tuple[dict[str, str], bytes]:
    body = json.dumps(payload, separators=(",", ":"), sort_keys=True).encode("utf-8")
    ts = str(int(time.time()))
    sig = hmac.new(secret, f"{ts}.".encode() + body, hashlib.sha256).hexdigest()
    headers = {
        "Content-Type": "application/json",
        "X-Idempotency-Key": event_id,
        "X-Webhook-Timestamp": ts,
        "X-Webhook-Signature": f"v1={sig}",
    }
    return headers, body


if __name__ == "__main__":
    hdrs, raw = build_webhook_request(b"whsec_test", "evt-999", {"status": "paid", "amount": 4900})
    print("Scenario 31 -> headers:", hdrs, "body_len:", len(raw))
```

### 18. Scenario 32: `Dramatiq` `TimeLimit` Interrupt & Cleanup Simulation
Models Dramatiq's `TimeLimit` middleware raising an interrupt exception inside a worker thread when execution exceeds `time_limit` ms, ensuring cleanup runs cleanly.

```python
from __future__ import annotations


class TimeLimitExceeded(BaseException):
    pass


def run_with_time_limit(steps: int, limit_step: int) -> dict[str, object]:
    cleaned_up = False
    try:
        for i in range(steps):
            if i >= limit_step:
                raise TimeLimitExceeded(f"Exceeded time_limit at step {i}")
        return {"status": "ok", "cleaned_up": cleaned_up}
    except TimeLimitExceeded as exc:
        cleaned_up = True
        return {"status": "timed_out", "error": str(exc), "cleaned_up": cleaned_up}


if __name__ == "__main__":
    print("Scenario 32 ->", run_with_time_limit(100, limit_step=15))
```

### 19. Scenario 33: Task Deduplication & Result Coalescing (`Singleflight` for Background Jobs)
Shows how to coalesce duplicate `generate_report(org_id)` requests arriving within a 10s window onto a single active `task_id`.

```python
from __future__ import annotations

import uuid


class CoalescingTaskDispatcher:
    def __init__(self) -> None:
        self._in_flight: dict[str, str] = {}

    def submit(self, dedup_key: str) -> tuple[str, bool]:
        if dedup_key in self._in_flight:
            return self._in_flight[dedup_key], False  # Reused existing task_id
        tid = f"task-{uuid.uuid4().hex[:8]}"
        self._in_flight[dedup_key] = tid
        return tid, True  # Newly enqueued


if __name__ == "__main__":
    disp = CoalescingTaskDispatcher()
    t1, new1 = disp.submit("report:org-7:2026-12")
    t2, new2 = disp.submit("report:org-7:2026-12")
    assert t1 == t2 and new1 is True and new2 is False
    print("Scenario 33 -> coalesced task_id:", t1)
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 18: Databases & Redis](18_databases_sqlalchemy_alembic_and_redis.md) | [Module 20: Browser Automation ➡️](20_browser_automation_playwright_and_selenium.md) |
| :--- | :---: | ---: |


---

## Part VI: Operational CLI & Deployment Runbook (Celery, Dramatiq & RQ)

| Task | Command | Production Note |
| :--- | :--- | :--- |
| Start Celery `prefork` worker | `celery -A proj worker -Q default,cpu_heavy -c 4 --prefetch-multiplier=1 --max-tasks-per-child=500 -l INFO` | Use `-Ofair` for fair task distribution across workers |
| Start Celery `gevent` worker | `celery -A proj worker -P gevent -c 200 -Q io_bound -l INFO` | Only for I/O-bound tasks; never mix CPU-heavy tasks |
| Start Celery Beat (single) | `celery -A proj beat -l INFO --pidfile=/tmp/beat.pid` | Run **exactly 1** Beat instance (or use RedBeat/django-celery-beat lock) |
| Inspect active/reserved tasks | `celery -A proj inspect active` / `reserved` | Shows in-flight tasks and prefetched buffers |
| Purge a flooded dev queue | `celery -A proj purge` | **Dangerous in prod**—deletes all pending messages |
| Start Dramatiq worker | `dramatiq proj.actors --processes 4 --threads 8` | Exposes Prometheus metrics via `Prometheus` middleware |
| Start RQ worker | `rq worker high default --with-scheduler` | Forks child per job; zero memory leaks across jobs |

### 20. Scenario 34: Celery `before_task_publish` & `task_prerun` / `task_postrun` Latency Telemetry
Demonstrates hooking Celery's signal lifecycle to measure **queue wait time** (time spent sitting in broker) separately from **execution time**.

```python
from __future__ import annotations

import time


class TaskTelemetrySim:
    def __init__(self) -> None:
        self.metrics: list[dict[str, float]] = []

    def simulate(self, queue_delay_sec: float, exec_sec: float) -> dict[str, float]:
        enqueued_at = time.monotonic()
        started_at = enqueued_at + queue_delay_sec
        finished_at = started_at + exec_sec
        record = {
            "queue_wait_ms": round((started_at - enqueued_at) * 1000, 2),
            "exec_ms": round((finished_at - started_at) * 1000, 2),
            "total_e2e_ms": round((finished_at - enqueued_at) * 1000, 2),
        }
        self.metrics.append(record)
        return record


if __name__ == "__main__":
    tel = TaskTelemetrySim()
    print("Scenario 34 ->", tel.simulate(queue_delay_sec=0.45, exec_sec=0.12))
```

### 21. Scenario 35: Poison-Pill Delivery-Count Guard (Quorum Queue `x-delivery-count`)
Shows how to inspect a broker's delivery-count header so a message that crashed a worker 3 times is immediately quarantined instead of looping forever.

```python
from __future__ import annotations


def handle_with_delivery_limit(headers: dict, max_deliveries: int = 3) -> str:
    delivery_count = headers.get("x-delivery-count", 1)
    if delivery_count > max_deliveries:
        return f"ROUTED_TO_DLQ (delivery_count={delivery_count})"
    return f"PROCESS_ATTEMPT_{delivery_count}"


if __name__ == "__main__":
    print("Scenario 35 (try 2) ->", handle_with_delivery_limit({"x-delivery-count": 2}))
    print("Scenario 35 (try 4) ->", handle_with_delivery_limit({"x-delivery-count": 4}))
```

### 22. Scenario 36: Dynamic Batching (`linger_ms` + `max_batch_size`) for High-Volume Metrics
Models buffering individual events into micro-batches before enqueueing a single bulk worker task, cutting broker OPS by 50x.

```python
from __future__ import annotations


class MicroBatcher:
    def __init__(self, max_size: int = 4) -> None:
        self.max_size = max_size
        self._buf: list[dict] = []
        self.flushed_batches: list[list[dict]] = []

    def add(self, item: dict) -> None:
        self._buf.append(item)
        if len(self._buf) >= self.max_size:
            self.flush()

    def flush(self) -> None:
        if self._buf:
            self.flushed_batches.append(list(self._buf))
            self._buf.clear()


if __name__ == "__main__":
    b = MicroBatcher(max_size=3)
    for i in range(7):
        b.add({"event": i})
    b.flush()
    print("Scenario 36 -> batches:", [len(x) for x in b.flushed_batches])
```

### 23. Scenario 37: Idempotent State Machine Transition Guard (`PENDING -> PAID -> SHIPPED`)
Prevents out-of-order task execution (e.g., `ship_order` arriving before `pay_order` or duplicate `pay_order`) from corrupting order state.

```python
from __future__ import annotations


ALLOWED_TRANSITIONS = {
    "PENDING": {"PAID", "CANCELLED"},
    "PAID": {"SHIPPED", "REFUNDED"},
    "SHIPPED": set(),
}


def apply_transition(current: str, target: str) -> tuple[str, bool]:
    if current == target:
        return current, False  # Idempotent no-op
    if target not in ALLOWED_TRANSITIONS.get(current, set()):
        raise ValueError(f"Invalid transition: {current} -> {target}")
    return target, True


if __name__ == "__main__":
    s, changed = apply_transition("PENDING", "PAID")
    s2, changed2 = apply_transition("PAID", "PAID")
    print("Scenario 37 ->", (s, changed), (s2, changed2))
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 18: Databases & Redis](18_databases_sqlalchemy_alembic_and_redis.md) | [Module 20: Browser Automation ➡️](20_browser_automation_playwright_and_selenium.md) |
| :--- | :---: | ---: |


---

## Part VII: Edge-Case Self-Test Drills & Final Verification (Module 19)

### 24. Rapid-Fire Edge-Case Drills

1. **You set `task_acks_late=True` on a payment task, and the worker OOMs right after Stripe charges the card. What happens next?**
   Because `basic_ack` was never sent, the broker redelivers the task to another worker. Without an `idempotency_key` (passed to Stripe AND checked in your DB), the customer is charged twice.
2. **A Celery `group` of 100 tasks is wrapped in a `chord(callback.s())`. Task #47 raises `ValueError` and is dropped. What happens to the `chord`?**
   With `task_ignore_result=False` and no `link_error`, the Redis `chord` counter stays at 99/100 and `chord_unlock` spins indefinitely unless `chord_error_callback` or `max_retries` is configured.
3. **Your Redis broker has `visibility_timeout=3600` (1 hour) and an ETL task takes 75 minutes. What happens at minute 60?**
   Redis assumes the worker died and re-delivers the unacked task to a second worker while the first worker is still running it.
4. **Why does RQ's `fork()` per job eliminate memory leaks but hurt 2ms micro-tasks?**
   Each job runs in a fresh child process whose memory is reclaimed by the OS on exit (0% leak accumulation), but `os.fork()` + child teardown adds ~5–15ms overhead per job.
5. **What happens if `worker_prefetch_multiplier=4` is used on a queue mixing 10-minute and 10-ms tasks?**
   One worker reserves 4 tasks (including the 10-minute one); the 3 fast tasks queued behind it on that worker are starved even if other workers are idle.

### 25. Scenario 38: End-to-End Task Queue Health & SLA Audit Script
Computes queue saturation ($\rho = \lambda / \mu$), estimated drain time, and whether `visibility_timeout` safely exceeds `p99_task_sec`.

```python
from __future__ import annotations


def audit_queue_sla(
    arrival_rate_per_sec: float,
    worker_slots: int,
    avg_task_sec: float,
    p99_task_sec: float,
    visibility_timeout_sec: int,
) -> dict[str, object]:
    capacity_per_sec = worker_slots / avg_task_sec
    utilization = round(arrival_rate_per_sec / capacity_per_sec, 3)
    vis_ok = visibility_timeout_sec > (p99_task_sec * 2)
    return {
        "utilization_rho": utilization,
        "stable": utilization < 0.85,
        "visibility_timeout_safe": vis_ok,
    }


if __name__ == "__main__":
    print("Scenario 38 ->", audit_queue_sla(12.0, worker_slots=16, avg_task_sec=0.8, p99_task_sec=120.0, visibility_timeout_sec=3600))
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 18: Databases & Redis](18_databases_sqlalchemy_alembic_and_redis.md) | [Module 20: Browser Automation ➡️](20_browser_automation_playwright_and_selenium.md) |
| :--- | :---: | ---: |


### 26. Scenario 39: Broker Failover & Exponential Connection Retry (`broker_connection_retry_on_startup`)
Models resilient broker reconnection when RabbitMQ/Redis restarts during a rolling cluster upgrade.

```python
from __future__ import annotations


def connect_with_backoff(fail_attempts: int, max_attempts: int = 5) -> dict[str, object]:
    delays: list[float] = []
    for attempt in range(1, max_attempts + 1):
        if attempt <= fail_attempts:
            delays.append(min(30.0, 0.5 * (2 ** (attempt - 1))))
            continue
        return {"connected": True, "attempt": attempt, "backoff_delays_sec": delays}
    return {"connected": False, "attempt": max_attempts, "backoff_delays_sec": delays}


if __name__ == "__main__":
    print("Scenario 39 ->", connect_with_backoff(fail_attempts=3))
```

### 27. Quick Pre-Deploy Checklist (Task Queues)
- `task_acks_late = True` + `task_reject_on_worker_lost = True` paired with idempotency keys.
- `worker_prefetch_multiplier = 1` for heterogeneous/long-running queues.
- `broker_transport_options = {"visibility_timeout": ...}` strictly greater than `task_time_limit`.
- `task_serializer = "json"` (never `"pickle"`).
- `task_ignore_result = True` globally unless a `chord` or result-polling endpoint explicitly needs it.
- `@worker_process_init.connect` used for DB/gRPC pool initialization in `prefork` workers.


### 28. Scenario 40: Celery `chain` Result Unpacking & Error-Safe Pipeline
Demonstrates passing structured dicts cleanly between chained tasks so downstream steps never break on positional tuple unpacking.

```python
from __future__ import annotations


def step_extract(doc_id: str) -> dict[str, object]:
    return {"doc_id": doc_id, "pages": 4, "bytes": 120_000}


def step_index(meta: dict[str, object]) -> dict[str, object]:
    return {**meta, "indexed": True}


if __name__ == "__main__":
    print("Scenario 40 ->", step_index(step_extract("doc-42")))
```
