| [⬅️ Module 28: AI/ML Python Capstone](28_ai_ml_python_capstone_project.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 30: Auth, Security & OAuth2 ➡️](30_auth_security_argon2_pwdlib_pyjwt_authlib.md) |
| :--- | :---: | ---: |

# ⚡ Module 29: Asynchronous I/O & Concurrency (`asyncio` & `concurrent.futures`)

## Detailed Plain-English Explanation (Start Here!)

When your program needs to do **many things at once**—like fetching 500 web pages, querying a database, or crunching numbers across CPU cores—waiting for one task to finish before starting the next is way too slow. Python gives you two complementary toolkits for concurrency:

* **`asyncio` (Event Loop, Coroutines & `TaskGroup`)**: Think of an **event loop** as a single smart chef managing 100 pots on the stove. Instead of staring at one pot until it boils, the chef puts a pot on, **pauses** (`await`) while it heats, and immediately stirs another pot.
  * A **coroutine** (`async def`) is a function that can pause at `await` while waiting for network/disk I/O and resume right where it left off.
  * **`asyncio.TaskGroup`** (Python 3.11+) lets you launch a group of related tasks together; if one crashes, it automatically cancels the rest so nothing leaks in the background.
* **`concurrent.futures` (`ThreadPoolExecutor` & `ProcessPoolExecutor`)**:
  * Python's standard interpreter has a **GIL (Global Interpreter Lock)**—only one thread can run Python code at a time. That's fine for **waiting** on blocking network/file libraries (`ThreadPoolExecutor` lets OS threads wait in parallel), but not for heavy math.
  * For **CPU-heavy work** (image resizing, number crunching, parsing), **`ProcessPoolExecutor`** spawns separate OS processes so each CPU core works in true parallel, bypassing the GIL.

> Want a quick plain-English breakdown of **GIL**, **ASGI vs WSGI**, and **Event Loops**? Check [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).

---

## For Java Developers

If you are coming from Java's `ExecutorService`, `CompletableFuture`, `ReentrantLock`, `BlockingQueue`, and **Java 21+ Project Loom Virtual Threads** (`StructuredTaskScope`), Python splits concurrency by workload type (`asyncio` for high-concurrency I/O, `ThreadPoolExecutor` for blocking SDKs, `ProcessPoolExecutor` for CPU parallelism) because of the GIL.
Every library in this module includes: **(a) Description & I/O Signatures**, **(b) Java Equivalent Comparison**, **(c) Pure Python / Without-Library Approach & Why the Library Exists**, **(d) Internal Architecture**, **(e) Performance & Features Comparison**, **(f) Heavily Commented Runnable Examples**, and a **Complete Final Real-Time Project**.

---

## 📑 Table of Contents

1. [Big-Picture Java-to-Python Concurrency Map](#1-big-picture-java-to-python-concurrency-map)
2. [`asyncio`: Event Loop, Coroutines, `TaskGroup`, `gather`, Synchronization & Timeouts](#2-asyncio-event-loop-coroutines-taskgroup-gather-synchronization--timeouts)
3. [`concurrent.futures`: `ThreadPoolExecutor`, `ProcessPoolExecutor`, and `run_in_executor`](#3-concurrentfutures-threadpoolexecutor-processpoolexecutor-and-run_in_executor)
4. [Final Real-Time Project: Hybrid Async I/O + CPU Multiprocessing Pipeline](#4-final-real-time-project-hybrid-async-io--cpu-multiprocessing-pipeline)

---

## 1. Big-Picture Java-to-Python Concurrency Map

Because CPython has the **Global Interpreter Lock (GIL)** (only one thread executes Python bytecode at a time per process, unless running an experimental Python 3.13t/3.14t free-threaded build), Python splits concurrency into three distinct tools rather than Java's unified `Thread` model:

| Workload Type | Java Ecosystem | Python Ecosystem | Why? |
| :--- | :--- | :--- | :--- |
| **High-Concurrency I/O** (10k+ sockets, APIs, DBs) | Netty, WebFlux (`Mono`/`Flux`), **Project Loom Virtual Threads** (`Executors.newVirtualThreadPerTaskExecutor()`) | **`asyncio`** (single-threaded cooperative event loop) | Zero OS thread stack overhead; suspends at `await` |
| **Structured Concurrency** | Java 21 `StructuredTaskScope.ShutdownOnFailure` | **`asyncio.TaskGroup`** (Python 3.11+) | Cancels sibling tasks automatically if one raises |
| **Async Composition** | `CompletableFuture.allOf()` / `.thenApply()` | `asyncio.gather()`, `await`, `asyncio.as_completed()` | Native `async`/`await` syntax instead of callback chains |
| **Blocking I/O / Legacy SDKs** | `Executors.newCachedThreadPool()` / `newFixedThreadPool()` | **`concurrent.futures.ThreadPoolExecutor`**, `asyncio.to_thread()` | C extensions & OS syscalls (`read`/`recv`) release the GIL |
| **CPU-Bound Parallelism** | `ForkJoinPool.commonPool()`, `parallelStream()` | **`concurrent.futures.ProcessPoolExecutor`** | Bypasses the GIL using separate OS processes + IPC |
| **Async-to-Thread/Process Bridge** | `CompletableFuture.supplyAsync(..., executor)` | **`loop.run_in_executor(pool, fn, *args)`** | Keeps the `asyncio` event loop unblocked |
| **Coordination & Backpressure** | `Semaphore`, `ReentrantLock`, `ArrayBlockingQueue` | `asyncio.Semaphore`, `asyncio.Lock`, `asyncio.Queue` | Non-blocking `await` instead of OS thread parking |
| **Timeouts** | `future.get(5, TimeUnit.SECONDS)`, `orTimeout()` | `asyncio.wait_for()`, **`asyncio.timeout()`** (3.11+) | Raises `TimeoutError` and cancels the timed-out task |

---

## 2. `asyncio`: Event Loop, Coroutines, `TaskGroup`, `gather`, Synchronization & Timeouts

### (a) Description & Input/Output (I/O)

`asyncio` is Python's standard-library asynchronous I/O framework. It runs a **single-threaded, cooperative multitasking event loop** that multiplexes thousands of concurrent I/O operations without spawning OS threads.

| Primitive / API | Input Signature | Output / Return Type | Purpose |
| :--- | :--- | :--- | :--- |
| `async def fn(...) -> T` | Standard args | `Coroutine[Any, Any, T]` | Defines a coroutine function; calling it returns a cold coroutine object (does **not** start executing!) |
| `asyncio.run(coro)` | `Coroutine[Any, Any, T]` | `T` | Creates event loop, runs `coro` to completion, cancels remaining tasks, closes loop |
| `asyncio.create_task(coro)` | `Coroutine`, optional `name` | `asyncio.Task[T]` | Schedules coroutine onto the running event loop immediately |
| `async with asyncio.TaskGroup() as tg:` | Context manager | `TaskGroup` (`tg.create_task(...)`) | Structured concurrency (3.11+): awaits all tasks on exit, cancels all on first error, raises `ExceptionGroup` |
| `asyncio.gather(*aws, return_exceptions=False)` | Awaitables | `list[Any]` | Runs awaitables concurrently and collects results in input order |
| `asyncio.Semaphore(value=1)` | `int` capacity | `Semaphore` (async ctx mgr) | Bounds concurrent access (e.g., max 20 in-flight HTTP calls) |
| `asyncio.Lock()` | None | `Lock` (async ctx mgr) | Mutual exclusion across coroutines (e.g., cache refresh) |
| `asyncio.Queue(maxsize=0)` | `int` capacity | `Queue[T]` (`put`, `get`, `task_done`, `join`) | Bounded async producer-consumer channel with backpressure |
| `asyncio.wait_for(aw, timeout)` | Awaitable, `float \| None` | `T` (or raises `TimeoutError`) | Cancels `aw` if it exceeds `timeout` seconds |
| `async with asyncio.timeout(delay):` | `float \| None` | `Timeout` context manager | Wraps an entire block of `await`s in a single deadline (3.11+) |

### (b) Java Equivalent Comparison

- **`async def` / `await` vs. Project Loom Virtual Threads**:
  - In **Java 21+ Virtual Threads**, blocking calls (`Socket.read()`, `Thread.sleep()`) look synchronous; the JVM parks the virtual thread on a carrier `ForkJoinPool` thread transparently (*stackful, implicit suspension*).
  - In **Python `asyncio`**, suspension points are **explicit** (`await`). Every `async def` function is *colored*: calling a blocking function like `time.sleep(1)` or `requests.get()` inside `async def` freezes the **entire event loop** for all other tasks.
- **`asyncio.TaskGroup` vs. `StructuredTaskScope`**:
  - `async with asyncio.TaskGroup() as tg:` mirrors Java 21's `try (var scope = new StructuredTaskScope.ShutdownOnFailure())`. Both guarantee that no child task outlives the lexical block and both cancel siblings on failure.
- **`asyncio.gather` vs. `CompletableFuture.allOf`**:
  - `gather` returns a `list` of typed results directly, whereas `CompletableFuture.allOf(...)` returns `CompletableFuture<Void>` requiring manual `.join()` on each future.

### (c) How to Do It WITHOUT `asyncio` (Pure Python `selectors`) & Why We Need `asyncio`

Without `asyncio`, you would have to use Python's low-level `selectors` module (wrapping OS `epoll`/`kqueue`/`select`) and manually maintain a **state machine** or callback registry for every non-blocking socket.

```python
# WITHOUT asyncio: Manual non-blocking I/O loop using selectors (tedious & error-prone)
import selectors
import socket

sel = selectors.DefaultSelector()
buffers: dict[socket.socket, bytearray] = {}

def on_writable(sock: socket.socket) -> None:
    sock.sendall(b"GET / HTTP/1.0\r\nHost: example.com\r\n\r\n")
    sel.modify(sock, selectors.EVENT_READ, on_readable)

def on_readable(sock: socket.socket) -> None:
    chunk = sock.recv(4096)
    if chunk:
        buffers[sock].extend(chunk)
    else:
        sel.unregister(sock)
        sock.close()
        print(f"Received {len(buffers.pop(sock))} bytes")

# Every single step requires splitting logic into callbacks and managing state dicts!
```

**Why we need `asyncio`:**
1. **Linear Control Flow**: Instead of splitting one function into dozens of messy callback functions and state dictionaries, `async`/`await` lets you write normal-looking `try`/`except`/`finally` and `async with` blocks that read top-to-bottom.
2. **Unified Cancellation & Timeouts**: If a request times out or a sibling task fails, cancelling a `Task` injects `asyncio.CancelledError` cleanly at the exact `await` point where it is paused, running your `finally` cleanup blocks automatically.
3. **Ecosystem Compatibility**: Modern async Python libraries (`httpx`, `aiohttp`, `asyncpg`, `FastAPI`, and `SQLAlchemy` async) are all built on the `asyncio` event loop so they can share one loop seamlessly. *(See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for **ASGI vs WSGI**.)*

### (d) How `asyncio` Works Internally

1. **The Event Loop (`_UnixSelectorEventLoop` / `_WindowsProactorEventLoop`)**:
   - Maintains two core queues: `_ready` (a `collections.deque` of callbacks ready to run immediately) and `_scheduled` (a `heapq` min-heap of `(when, callback)` timers for `sleep` and timeouts), plus an OS I/O poller (`epoll` on Linux, `kqueue` on macOS, `IOCP` Proactor on Windows).
   - Each **tick** of the loop:
     1. Computes `timeout` until the next timer in `_scheduled` (or `0` if `_ready` is non-empty).
     2. Calls `selector.select(timeout)` (or `GetQueuedCompletionStatus` on Windows) — the OS kernel sleeps until a socket is ready or the timer expires, consuming **0% CPU** while waiting.
     3. Moves expired timers and ready socket callbacks into `_ready`.
     4. Executes every callback currently in `_ready` one by one.
2. **Coroutines & Generators under the hood**:
   - A coroutine is built on the same frame-suspension mechanism as Python generators (`yield`).
   - When a coroutine hits `await future`, it yields `future` up to its driving `Task`.
   - `Task._step()` attaches `task._wakeup` as a done-callback on `future` (`future.add_done_callback(task._wakeup)`), then returns control to the event loop.
   - When the socket becomes readable, the event loop resolves `future.set_result(data)`, which schedules `task._wakeup` onto `_ready`, resuming the coroutine frame right where it left off.

### (e) Performance & Features Comparison

| Feature / Metric | `asyncio` | `threading` | `multiprocessing` | Java Virtual Threads |
| :--- | :--- | :--- | :--- | :--- |
| **Memory per task/thread** | ~2–4 KB (Task + Coro frame) | ~1–8 MB (OS thread stack) | ~20–50 MB+ (full Python process) | ~1–2 KB (heap stack chunk) |
| **10,000 concurrent I/O tasks** | Trivial (~40 MB RAM) | OOM / OS thrashing | Impossible | Trivial |
| **Context switch cost** | ~100–300 ns (user-space) | ~1–5 µs (kernel syscall) | ~10–50 µs + IPC serialization | ~100–300 ns (JVM) |
| **GIL impact** | Single thread; no GIL contention | GIL serializes Python bytecode | **Bypasses GIL** (1 GIL per process) | No GIL |
| **Cancellation** | Cooperative at `await` (`CancelledError`) | Not built-in (polling flags) | `process.terminate()` (unsafe) | `Thread.interrupt()` |

### (f) Heavily Commented Runnable Examples

```python
import asyncio
import time


async def fetch_service(name: str, delay: float, sem: asyncio.Semaphore, fail: bool = False) -> dict:
    """Simulate an async I/O call bounded by a Semaphore."""
    # Semaphore ensures at most N coroutines enter this block concurrently
    async with sem:
        print(f"[{name}] acquired semaphore, starting I/O ({delay:.2f}s)...")
        await asyncio.sleep(delay)
        if fail:
            raise RuntimeError(f"Service {name} returned 503")
        return {"service": name, "latency": delay}


async def demo_taskgroup_and_timeout() -> None:
    sem = asyncio.Semaphore(2)  # Max 2 concurrent requests

    # 1. asyncio.timeout (Python 3.11+): single deadline for the whole block
    try:
        async with asyncio.timeout(1.0):
            # 2. asyncio.TaskGroup (Python 3.11+): structured concurrency
            async with asyncio.TaskGroup() as tg:
                t1 = tg.create_task(fetch_service("auth", 0.2, sem))
                t2 = tg.create_task(fetch_service("billing", 0.3, sem))
                t3 = tg.create_task(fetch_service("inventory", 0.25, sem))
            # Exiting `async with tg:` guarantees t1, t2, t3 are all complete
            results = [t1.result(), t2.result(), t3.result()]
            print("TaskGroup results:", results)
    except TimeoutError:
        print("Entire TaskGroup timed out!")

    # 3. asyncio.gather with return_exceptions=True (partial failure tolerance)
    outcomes = await asyncio.gather(
        fetch_service("ok-1", 0.1, sem),
        fetch_service("bad-1", 0.1, sem, fail=True),
        fetch_service("ok-2", 0.1, sem),
        return_exceptions=True,
    )
    for item in outcomes:
        if isinstance(item, Exception):
            print(f"Handled partial failure: {item}")
        else:
            print(f"Success: {item}")


async def demo_lock_and_queue() -> None:
    lock = asyncio.Lock()
    shared_state = {"processed": 0}
    queue: asyncio.Queue[int | None] = asyncio.Queue(maxsize=3)

    async def producer() -> None:
        for i in range(5):
            await queue.put(i)  # Blocks if queue has 3 items (backpressure!)
            print(f"Produced {i}")
        await queue.put(None)  # Sentinel to stop consumer

    async def consumer() -> None:
        while True:
            item = await queue.get()
            if item is None:
                queue.task_done()
                break
            await asyncio.sleep(0.05)
            async with lock:
                shared_state["processed"] += 1
            queue.task_done()

    await asyncio.gather(producer(), consumer())
    await queue.join()
    print("Queue drained; total processed:", shared_state["processed"])


async def main() -> None:
    t0 = time.perf_counter()
    await demo_taskgroup_and_timeout()
    await demo_lock_and_queue()
    print(f"Total elapsed: {time.perf_counter() - t0:.2f}s")


if __name__ == "__main__":
    asyncio.run(main())
```

---

## 3. `concurrent.futures`: `ThreadPoolExecutor`, `ProcessPoolExecutor`, and `run_in_executor`

### (a) Description & Input/Output (I/O)

`concurrent.futures` provides a high-level `Executor` interface for asynchronously executing callables across **threads** or **processes**, returning `concurrent.futures.Future` objects.

| Class / Function | Input Signature | Output / Return Type | Use Case |
| :--- | :--- | :--- | :--- |
| `ThreadPoolExecutor(max_workers=None)` | `int \| None` | `Executor` context manager | Blocking I/O (`requests`, `sqlite3`, file ops, legacy C libs) |
| `ProcessPoolExecutor(max_workers=None)` | `int \| None` | `Executor` context manager | CPU-bound math, parsing, compression, ML inference |
| `executor.submit(fn, *args, **kwargs)` | Callable + args | `concurrent.futures.Future[T]` | Submit one task and get a `Future` |
| `executor.map(fn, *iterables, timeout=None)` | Callable + iterables | `Iterator[T]` | Parallel map yielding results in input order |
| `concurrent.futures.as_completed(fs)` | `Iterable[Future]` | `Iterator[Future]` | Yields futures as soon as each finishes |
| `loop.run_in_executor(executor, func, *args)` | `Executor \| None`, callable | `asyncio.Future[T]` | Bridges blocking/CPU work into `asyncio` without stalling the loop |
| `asyncio.to_thread(func, *args, **kwargs)` | Callable + args | `Coroutine[Any, Any, T]` | Shorthand (3.9+) to run blocking function in default `ThreadPoolExecutor` |

### (b) Java Equivalent Comparison

| Python `concurrent.futures` | Java `java.util.concurrent` | Key Difference |
| :--- | :--- | :--- |
| `ThreadPoolExecutor(max_workers=8)` | `Executors.newFixedThreadPool(8)` | Python threads share memory but contend on the GIL for Python bytecode |
| `ProcessPoolExecutor(max_workers=4)` | Separate JVMs / Spark workers | Python spawns OS processes; args/results must be **pickleable** |
| `future = pool.submit(fn, x)` | `Future<T> f = pool.submit(() -> fn(x))` | Nearly identical API (`future.result()`, `future.done()`, `future.cancel()`) |
| `as_completed(futures)` | `ExecutorCompletionService` | Python's `as_completed` is a single built-in generator |
| `await loop.run_in_executor(pool, fn, x)` | `CompletableFuture.supplyAsync(() -> fn(x), pool)` | `run_in_executor` adapts a `concurrent.futures.Future` into an `asyncio.Future` |

### (c) How to Do It WITHOUT `concurrent.futures` & Why We Need It

Without `concurrent.futures`, you would manually spawn `threading.Thread` or `multiprocessing.Process` instances, wire up `queue.Queue` / `multiprocessing.Queue` for results, manually wrap exceptions to propagate them back to the caller, and manage worker lifecycle and `join()` calls yourself.

**Why we need `concurrent.futures`:**
1. **Automatic Exception Propagation**: With raw threads/processes, an exception in a worker dies silently unless you build your own error queue. With `concurrent.futures`, calling `future.result()` automatically re-raises the exact worker exception in your caller.
2. **Resource Pooling & Context Management**: Starting a brand-new OS process or thread for every task is expensive. Using `with ProcessPoolExecutor() as pool:` reuses warm workers across many tasks and cleanly shuts them down when the block exits.
3. **Seamless `asyncio` Interop**: Calling blocking code inside an `async def` function freezes the whole event loop. `loop.run_in_executor()` wraps a thread or process pool task in an `asyncio`-compatible future so you can `await` heavy or blocking work safely. *(See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for **GIL** internals.)*

### (d) How `concurrent.futures` Works Internally

1. **`ThreadPoolExecutor`**:
   - Lazily spawns daemon worker threads up to `max_workers` and pushes `_WorkItem(future, fn, args, kwargs)` onto an unbounded `queue.SimpleQueue`.
   - Workers pull items, execute `fn(*args, **kwargs)`, and call `future.set_result(res)` or `future.set_exception(exc)`.
2. **`ProcessPoolExecutor`**:
   - Spawns `max_workers` child Python processes (using `spawn` on Windows/macOS, `fork` or `forkserver` on Linux).
   - Serializes `(fn, args, kwargs)` with `pickle`, writes them to a pipe (`multiprocessing.SimpleQueue`), and a dedicated **QueueManagementThread** in the parent process reads completed results back and resolves the parent's `Future` objects.
   - **Important Rule**: Because of `pickle`, functions passed to `ProcessPoolExecutor` must be **top-level module functions** (not lambdas or local nested functions), and you must guard entry points with `if __name__ == "__main__":` on Windows/macOS to prevent recursive process spawning!

### (e) Performance & Features Comparison

| Dimension | `ThreadPoolExecutor` | `ProcessPoolExecutor` | `asyncio` (pure) |
| :--- | :--- | :--- | :--- |
| **Best For** | Blocking I/O (`requests`, disk I/O, C libs) | CPU-bound Python loops, hashing, parsing | High-concurrency network I/O |
| **Serialization Overhead** | None (shared heap) | `pickle` IPC per call/return | None (single process) |
| **Startup Cost** | Microseconds | Tens of milliseconds per worker | Negligible |
| **Shared Mutable State** | Yes (needs `threading.Lock`) | No (isolated memory spaces) | Yes (single-threaded; needs `asyncio.Lock` across `await`) |

### (f) Heavily Commented Runnable Examples

```python
import asyncio
import hashlib
import os
import time
from concurrent.futures import ProcessPoolExecutor, ThreadPoolExecutor, as_completed


def cpu_heavy_hash(payload: bytes, rounds: int = 120_000) -> str:
    """Top-level CPU-bound function (must be top-level to be pickleable)."""
    digest = payload
    for _ in range(rounds):
        digest = hashlib.sha256(digest).digest()
    return digest.hex()[:16]


def blocking_io_simulation(item_id: int) -> str:
    """Simulates a legacy blocking SDK call (e.g., synchronous DB driver)."""
    time.sleep(0.15)  # Releases the GIL during sleep/I/O
    return f"io-result-{item_id}-pid-{os.getpid()}"


def demo_sync_executors() -> None:
    # 1. ThreadPoolExecutor for blocking I/O
    with ThreadPoolExecutor(max_workers=4) as tpool:
        futures = [tpool.submit(blocking_io_simulation, i) for i in range(4)]
        for fut in as_completed(futures):
            print("Thread result:", fut.result())

    # 2. ProcessPoolExecutor for true multi-core CPU parallelism (bypasses GIL)
    payloads = [f"job-{i}".encode() for i in range(4)]
    t0 = time.perf_counter()
    with ProcessPoolExecutor(max_workers=4) as ppool:
        hashes = list(ppool.map(cpu_heavy_hash, payloads))
    print(f"ProcessPool computed {len(hashes)} hashes in {time.perf_counter() - t0:.2f}s")


async def demo_async_bridge() -> None:
    """Bridge both blocking I/O and CPU-bound work into an asyncio event loop."""
    loop = asyncio.get_running_loop()

    # asyncio.to_thread runs blocking I/O in the default ThreadPoolExecutor
    io_task = asyncio.to_thread(blocking_io_simulation, 99)

    # loop.run_in_executor with ProcessPoolExecutor keeps the event loop responsive
    with ProcessPoolExecutor(max_workers=2) as ppool:
        cpu_task = loop.run_in_executor(ppool, cpu_heavy_hash, b"async-payload")
        io_res, cpu_res = await asyncio.gather(io_task, cpu_task)

    print(f"Async bridge -> I/O: {io_res}, CPU: {cpu_res}")


if __name__ == "__main__":
    demo_sync_executors()
    asyncio.run(demo_async_bridge())
```

---

## 4. Final Real-Time Project: Hybrid Async I/O + CPU Multiprocessing Pipeline

### Architecture Overview

In real production services (log/telemetry ingestion, document OCR/hashing, fraud scoring), you often need to:
1. **Fetch** hundreds of payloads concurrently over the network (`asyncio` + `Semaphore` + `timeout`).
2. **Buffer** them with backpressure (`asyncio.Queue`).
3. **Compute** CPU-heavy signatures/scores across all CPU cores (`ProcessPoolExecutor` via `loop.run_in_executor`) **without** freezing the event loop.
4. **Coordinate** structured startup/shutdown (`asyncio.TaskGroup`) and report metrics.

```mermaid
 flowchart LR
    classDef async fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef cpu fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    PROD["Async Producers"]:::async -->|"Semaphore + timeout"| Q["asyncio.Queue(maxsize=8)"]:::async
    Q --> CONS["Async Consumer Workers"]:::async
    CONS -->|"loop.run_in_executor(ProcessPool)"| CPU["Multi-Core CPU Workers"]:::cpu
```

### Complete Runnable Implementation

```python
from __future__ import annotations

import asyncio
import hashlib
import os
import random
import time
from concurrent.futures import ProcessPoolExecutor
from dataclasses import dataclass


@dataclass(frozen=True, slots=True)
class IngestJob:
    job_id: int
    source_url: str
    payload: bytes


@dataclass(frozen=True, slots=True)
class ProcessedResult:
    job_id: int
    worker_pid: int
    digest_hex: str
    score: float


def cpu_compute_signature(job_id: int, payload: bytes, iterations: int = 80_000) -> ProcessedResult:
    """
    Pure CPU-bound function executed inside ProcessPoolExecutor workers.
    Must be top-level so multiprocessing can pickle it across processes.
    """
    data = payload
    for _ in range(iterations):
        data = hashlib.blake2b(data, digest_size=32).digest()

    score = sum(data[:8]) / (8 * 255.0)
    return ProcessedResult(
        job_id=job_id,
        worker_pid=os.getpid(),
        digest_hex=data.hex()[:16],
        score=round(score, 4),
    )


async def fetch_remote_payload(
    job_id: int,
    sem: asyncio.Semaphore,
    timeout_sec: float = 0.5,
) -> IngestJob | None:
    """Simulate an async HTTP/S3 fetch with concurrency limit and per-request timeout."""
    async with sem:
        try:
            async with asyncio.timeout(timeout_sec):
                # Simulated network latency (some jobs may occasionally exceed timeout)
                latency = random.uniform(0.03, 0.22)
                await asyncio.sleep(latency)
                payload = f"event-{job_id}-ts-{time.time_ns()}".encode()
                return IngestJob(
                    job_id=job_id,
                    source_url=f"https://ingest.internal/items/{job_id}",
                    payload=payload,
                )
        except TimeoutError:
            print(f"[FETCH-TIMEOUT] job_id={job_id} exceeded {timeout_sec}s")
            return None


async def producer(
    total_jobs: int,
    queue: asyncio.Queue[IngestJob | None],
    sem: asyncio.Semaphore,
    num_consumers: int,
) -> None:
    """Fetches jobs concurrently and pushes them into a bounded queue."""
    async with asyncio.TaskGroup() as tg:
        tasks = [tg.create_task(fetch_remote_payload(i, sem)) for i in range(1, total_jobs + 1)]

    for task in tasks:
        job = task.result()
        if job is not None:
            await queue.put(job)  # Applies backpressure if consumers fall behind

    # Send one sentinel None per consumer for clean shutdown
    for _ in range(num_consumers):
        await queue.put(None)


async def consumer(
    worker_name: str,
    queue: asyncio.Queue[IngestJob | None],
    ppool: ProcessPoolExecutor,
    results: list[ProcessedResult],
    results_lock: asyncio.Lock,
) -> None:
    """Pulls jobs from asyncio.Queue and offloads CPU work to ProcessPoolExecutor."""
    loop = asyncio.get_running_loop()
    while True:
        job = await queue.get()
        try:
            if job is None:
                return
            # Offload CPU-heavy hashing to a separate OS process; event loop stays free!
            res = await loop.run_in_executor(ppool, cpu_compute_signature, job.job_id, job.payload)
            async with results_lock:
                results.append(res)
            print(f"[{worker_name}] job={res.job_id} pid={res.worker_pid} score={res.score}")
        finally:
            queue.task_done()


async def run_pipeline(total_jobs: int = 12, max_http: int = 4, cpu_workers: int = 3) -> None:
    t0 = time.perf_counter()
    queue: asyncio.Queue[IngestJob | None] = asyncio.Queue(maxsize=6)
    sem = asyncio.Semaphore(max_http)
    results: list[ProcessedResult] = []
    results_lock = asyncio.Lock()
    num_consumers = cpu_workers

    # Keep ProcessPoolExecutor alive for the entire pipeline run
    with ProcessPoolExecutor(max_workers=cpu_workers) as ppool:
        async with asyncio.TaskGroup() as tg:
            tg.create_task(producer(total_jobs, queue, sem, num_consumers))
            for idx in range(num_consumers):
                tg.create_task(
                    consumer(f"consumer-{idx + 1}", queue, ppool, results, results_lock)
                )

    elapsed = time.perf_counter() - t0
    pids = sorted({r.worker_pid for r in results})
    print(f"\nPipeline complete: {len(results)}/{total_jobs} jobs in {elapsed:.2f}s")
    print(f"Main PID={os.getpid()}, CPU Worker PIDs={pids}")


if __name__ == "__main__":
    asyncio.run(run_pipeline())
```

### Key Takeaways for Java Developers
1. **Never block the event loop**: Use `await asyncio.sleep()`, `httpx.AsyncClient`, or `asyncio.to_thread()` for I/O; use `loop.run_in_executor(ProcessPoolExecutor, ...)` for CPU work.
2. **Prefer `asyncio.TaskGroup` over `asyncio.gather`** in Python 3.11+ for automatic cancellation and structured error handling (`except*` for `ExceptionGroup`).
3. **Always bound concurrency** with `asyncio.Semaphore` and `asyncio.Queue(maxsize=...)` to prevent memory exhaustion and downstream rate-limit errors.

---

| [⬅️ Module 28: AI/ML Python Capstone](28_ai_ml_python_capstone_project.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 30: Auth, Security & OAuth2 ➡️](30_auth_security_argon2_pwdlib_pyjwt_authlib.md) |
| :--- | :---: | ---: |


---

## Deep-Dive Technical Internals, Reference Tables & Production War Room

> [!NOTE]
> The sections below extend Module 29 with CPython runtime internals, OS I/O multiplexing mechanics, complete reference tables, **6 Production War Room RCAs**, and **16 heavily commented runnable scenarios** designed for senior/staff-level Python systems engineering.

---

### 1. Under the Hood: `asyncio` Event Loop, Selectors, `Future`, and `Task._step()`

#### 1.1 OS I/O Multiplexing: `epoll` vs `kqueue` vs `IOCP` (Proactor)
At its core, `asyncio` is a single-threaded cooperative scheduler wrapped around an OS-level I/O readiness or completion notification mechanism:

| OS / Platform | Default `asyncio` Loop Class | Underlying Kernel Mechanism | Model | Key Operational Characteristics |
| :--- | :--- | :--- | :--- | :--- |
| **Linux** | `_UnixSelectorEventLoop` | `selectors.EpollSelector` (`epoll_wait`) | **Reactor** (readiness-based) | O(1) per ready fd; edge/level-triggered readiness; scales to 100k+ sockets; pipes/sockets only (not regular disk files). |
| **macOS / BSD** | `_UnixSelectorEventLoop` | `selectors.KqueueSelector` (`kevent`) | **Reactor** (readiness-based) | Supports sockets, pipes, vnodes, and signals natively in kernel; `kqueue` fd is not inherited across `fork()`. |
| **Windows** | `ProactorEventLoop` (default since Python 3.8) | `IocpProactor` (`GetQueuedCompletionStatus`) | **Proactor** (completion-based) | Kernel performs async read/write into user buffer and notifies on completion; supports named pipes & subprocesses natively; `SelectorEventLoop` lacks subprocess support on Windows. |
| **Fallback (POSIX)** | `_UnixSelectorEventLoop` | `selectors.PollSelector` / `SelectSelector` | **Reactor** | `select()` has `FD_SETSIZE` (typically 1024) hard limit; `poll()` is O(N) scan per tick. |

#### 1.2 The Single-Iteration Event Loop Tick (`_run_once()`)
Every iteration of `BaseEventLoop._run_once()` executes four deterministic phases:
1. **Compute timeout**: If `self._ready` (the `collections.deque` of callbacks scheduled via `call_soon`) is non-empty, `timeout = 0` (non-blocking poll). Otherwise, `timeout = self._scheduled[0]._when - self.time()` (a min-heap of `TimerHandle`s from `call_later` / `call_at`).
2. **Kernel wait**: `event_list = self._selector.select(timeout)` blocks the OS thread until at least one fd is ready or `timeout` expires.
3. **Process due timers**: Pop all `TimerHandle`s from `self._scheduled` whose `_when <= self.time()` and append them to `self._ready`.
4. **Drain `self._ready`**: Execute `ntodo = len(self._ready)` callbacks sequentially (snapshot length so callbacks calling `call_soon()` run on the *next* tick, preventing starvation of I/O).

```mermaid
flowchart TD
    classDef loop fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef io fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef run fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    subgraph RUNONCE["BaseEventLoop._run_once()"]
        S1{"1. self._ready non-empty?"}:::loop
        S1 -->|"YES"| T0["timeout = 0"]:::loop
        S1 -->|"NO"| TN["timeout = next_timer._when - loop.time()"]:::loop
        T0 --> S2["2. _selector.select(timeout) (OS sleeps in epoll)"]:::io
        TN --> S2
        S2 --> S3["3. Move expired _scheduled timers -> _ready"]:::loop
        S3 --> S4["4. Pop ntodo callbacks from _ready & run cb._run() (Task._step() advances to next await)"]:::run
    end
```

#### 1.3 `Future` and `Task._step()` State Machine
- **`asyncio.Future`**: A low-level placeholder for a result not yet computed. It has three states: `_PENDING`, `_CANCELLED`, `_FINISHED`. It holds a `_callbacks` list. Calling `fut.set_result(val)` transitions state to `_FINISHED` and schedules every callback via `loop.call_soon()`.
- **`asyncio.Task(coro)`**: Subclass of `Future` that drives a Python coroutine (`types.CoroutineType`) using `Task._step(exc=None)`:
  1. When `Task` is created, it calls `loop.call_soon(self.__step, context=self._context)`.
  2. `__step` calls `result = coro.send(None)` (or `coro.throw(exc)` if an exception/cancellation was injected).
  3. **If `coro` yields a `Future` (`result._asyncio_future_blocking` is `True`)**: `Task` attaches `self.__wakeup` as a done-callback on that `Future` (`result.add_done_callback(self.__wakeup, context=self._context)`) and returns control to the event loop.
  4. **If `coro` raises `StopIteration(value)`**: `Task` calls `super().set_result(value)`, waking up any parent `Task` awaiting this `Task`.
  5. **If `coro` raises `CancelledError`**: `Task` calls `super().cancel()` (unless the coroutine caught `CancelledError` and did not re-raise it—see `uncancel()` in Python 3.11+).
  6. **If `coro` raises any other `Exception`**: `Task` calls `super().set_exception(exc)`.

#### 1.4 `CancelledError` (`BaseException` since 3.8) & `asyncio.shield()`
- Prior to Python 3.8, `asyncio.CancelledError` inherited from `Exception`, causing naive `except Exception:` blocks to accidentally swallow task cancellation and hang shutdowns. Since Python 3.8, `CancelledError` inherits from `BaseException` (just like `KeyboardInterrupt` and `SystemExit`).
- **Python 3.11+ `Task.cancelling()` / `Task.uncancel()`**: Structured concurrency (`TaskGroup`, `asyncio.timeout`) relies on edge-counted cancellation. If you catch `CancelledError` in a `TaskGroup` child and swallow it without calling `task.uncancel()`, `TaskGroup` may misinterpret the task's cancellation state. Always re-raise `CancelledError` after cleanup!
- **`asyncio.shield(aw)`**: Wraps `aw` in an outer `Future`. Cancelling the outer `Future` does **not** cancel the inner `Task`—the inner `Task` continues running in the background. **Critical gotcha**: You must still hold a reference to the inner `Task` (or attach a done-callback) to retrieve/log exceptions, otherwise an unhandled exception in the shielded task triggers `"Task exception was never retrieved"`.

#### 1.5 `TaskGroup` (`ExceptionGroup` & `except*`) vs `asyncio.gather()`
| Feature | `asyncio.gather(*aws, return_exceptions=False)` | `asyncio.TaskGroup()` (Python 3.11+) |
| :--- | :--- | :--- |
| **Failure propagation** | Raises *first* exception immediately; **other sibling tasks keep running** as orphans! | Cancels all remaining sibling tasks, awaits their cleanup, then raises `ExceptionGroup`. |
| **Orphan task risk** | High if you don't manually cancel pending tasks on error. | Zero—structured lifetime guaranteed by `async with`. |
| **Multiple exceptions** | Only surfaces the first exception (unless `return_exceptions=True`). | Bundles *all* concurrent exceptions into `ExceptionGroup` / `BaseExceptionGroup`. |
| **Handling syntax** | Standard `try / except`. | `try / except* ValueError as eg:` (splits matching sub-exceptions cleanly). |

#### 1.6 `ThreadPoolExecutor` vs `ProcessPoolExecutor` & `contextvars`
- **GIL-bound vs I/O-bound in `ThreadPoolExecutor`**:
  - CPython's Global Interpreter Lock (GIL) allows only one thread to execute Python bytecode at a time.
  - Blocking I/O (`socket.recv`, `time.sleep`, `psycopg2`, `requests`, `sqlite3`) and C extensions that release the GIL (`numpy`, `zlib`, `hashlib` on large buffers) run truly concurrently in `ThreadPoolExecutor`.
  - Pure-Python CPU loops (tight `for` loops, JSON/AST parsing, pure-Python crypto) contend on the GIL and can actually run **slower** in threads due to GIL thrashing (`sys.getswitchinterval()` = 5ms).
- **`ProcessPoolExecutor`: `spawn` vs `fork` Deadlock Trap & `pickle` IPC**:
  - **`fork` (Linux default in Python <=3.13, deprecated in multi-threaded processes; Python 3.14 changes default to `forkserver`/`spawn`)**: Copies the entire parent virtual memory space (CoW). **Deadlock trap**: If the parent process has *any* background threads (e.g., `asyncio` threadpool, logging queue thread, gRPC/OpenTelemetry thread) holding a mutex at the exact microsecond `fork()` is called, the child inherits the locked mutex *without* the thread that owns it -> permanent deadlock!
  - **`spawn` (Windows & macOS default)**: Starts a fresh Python interpreter, imports `__main__`, and sends the callable + arguments over a pipe via `pickle`. Requires `if __name__ == "__main__":` guard and top-level picklable functions.
  - **`pickle` IPC overhead**: Every argument and return value is serialized (`pickle.dumps`) in the parent, written to an OS pipe, and deserialized (`pickle.loads`) in the worker. Passing a 50 MB list of dicts per task will spend more CPU pickling than computing! Use `multiprocessing.shared_memory.SharedMemory` or chunked indices for large payloads.
- **`contextvars` Propagation**:
  - `asyncio.create_task()` automatically copies the current `contextvars.Context` (`self._context = contextvars.copy_context()`).
  - `asyncio.to_thread()` automatically wraps the target in `contextvars.copy_context().run(...)` (so trace IDs, tenant IDs, and `decimal.localcontext()` propagate into worker threads!).
  - **`loop.run_in_executor(pool, fn, *args)` does NOT automatically copy `contextvars`!** You must wrap it explicitly: `ctx = contextvars.copy_context(); await loop.run_in_executor(pool, ctx.run, fn, *args)`. (And `ProcessPoolExecutor` cannot pickle `Context` objects at all—pass explicit correlation IDs instead.)

---

### 2. Complete Reference Tables

#### 2.1 `asyncio` Primitives & Concurrency Controls
| Primitive | Purpose | Thread-Safe? | Key Pitfalls |
| :--- | :--- | :--- | :--- |
| `asyncio.create_task(coro)` | Schedule coroutine concurrently on current loop | No (must call on loop thread) | Weak-ref trap: if no strong ref is kept, GC can destroy task mid-flight! |
| `asyncio.TaskGroup()` | Structured concurrency scope (3.11+) | No | Must not swallow `CancelledError`; raises `ExceptionGroup` on failure. |
| `asyncio.timeout(delay)` | Async context manager deadline (3.11+) | No | Uses `Task.cancelling()`/`uncancel()` internally; converts `CancelledError` to `TimeoutError` at exit. |
| `asyncio.wait_for(aw, timeout)` | Wait for single awaitable with timeout | No | Cancels `aw` on timeout and waits for cancellation to finish before raising `TimeoutError`. |
| `asyncio.shield(aw)` | Protect `aw` from outer cancellation | No | Inner task still runs if outer is cancelled; attach done-callback to avoid silent exceptions. |
| `asyncio.to_thread(fn, *a)` | Run sync I/O in default `ThreadPoolExecutor` | Bridges to thread | Copies `contextvars`; cannot be cancelled mid-execution once started in OS thread. |
| `loop.call_soon_threadsafe(cb)` | Schedule callback from *another* OS thread | **Yes** (writes to self-pipe) | Only safe way to wake up an event loop from a non-loop thread. |
| `asyncio.run_coroutine_threadsafe(coro, loop)` | Submit coroutine from sync thread, returns `concurrent.futures.Future` | **Yes** | Calling `.result()` on the loop thread itself causes immediate deadlock! |
| `asyncio.Queue(maxsize=N)` | Bounded async producer-consumer buffer | No | `maxsize=0` is unbounded (OOM risk); always set `maxsize > 0` for backpressure. |
| `asyncio.Semaphore(n)` | Limit concurrent access to `n` | No | `BoundedSemaphore` raises `ValueError` if `release()` exceeds initial `n`. |
| `asyncio.Lock()` | Mutual exclusion across `await` points | No | Non-reentrant! Acquiring twice in same task deadlocks immediately. |

#### 2.2 `concurrent.futures` Executor Tuning Matrix
| Workload Type | Recommended Executor | Optimal `max_workers` | Why |
| :--- | :--- | :--- | :--- |
| Sync blocking network/DB I/O (`requests`, `psycopg2`) | `ThreadPoolExecutor` (or `asyncio.to_thread`) | `min(32, (os.cpu_count() or 1) + 4)` up to 50–100 (bounded by downstream pool!) | Threads sleep in kernel waiting on sockets; GIL is released during I/O. |
| C-extension CPU work that releases GIL (`numpy`, `zstd`, `cryptography`) | `ThreadPoolExecutor` | `os.cpu_count()` | Avoids `pickle` IPC overhead while utilizing all CPU cores. |
| Pure-Python CPU work (AST, regex, pure-Python math, `Pillow` resize) | `ProcessPoolExecutor` | `os.cpu_count()` (or `cpu_count - 1` to leave 1 core for event loop) | Bypasses GIL via separate OS processes; watch `pickle` payload size. |
| Hybrid Async I/O + CPU | `asyncio` loop + `ProcessPoolExecutor` (`mp_context=get_context("spawn")`) | Loop: 1 thread; Pool: `os.cpu_count()` | Event loop handles 10k+ connections; pool handles CPU bursts without blocking heartbeats. |

---

### 3. Production War Room: 6 Real-World RCAs

#### War Room RCA #1: The Ghost Task (Silent GC Destruction of Fire-and-Forget Tasks)
- **Symptom**: In production, ~15% of webhook audit events silently vanished without any error logs or exceptions.
- **Root Cause**: Code called `asyncio.create_task(send_audit_event(payload))` without storing the returned `Task` object. In CPython, the event loop only holds a **weak reference** to scheduled tasks (`_all_tasks` is a `WeakSet`). Under memory pressure, Python's garbage collector collected the `Task` mid-`await`, silently dropping the coroutine before it finished!
- **Fix**: Maintain a module-level or service-level `background_tasks: set[asyncio.Task[Any]] = set()`, add each task to the set, and attach `task.add_done_callback(background_tasks.discard)` (plus exception logging).

#### War Room RCA #2: `fork()` Deadlock in Multi-Threaded `asyncio` + `ProcessPoolExecutor`
- **Symptom**: A FastAPI/uvicorn worker on Linux randomly hung at 0% CPU during `ProcessPoolExecutor` submission; `strace` showed child workers stuck forever on `futex(...)` inside `logging` or `malloc`.
- **Root Cause**: Python's default `multiprocessing` start method on Linux (`fork`) forked the process *after* `asyncio.to_thread()` and `uvicorn` had already spawned background threads. A background thread held the `logging._lock` (or glibc `malloc` arena lock) during `fork()`, leaving the lock permanently acquired in the child process.
- **Fix**: Explicitly pass `mp_context=multiprocessing.get_context("spawn")` (or `"forkserver"` created at process startup before any threads exist) to `ProcessPoolExecutor(max_workers=..., mp_context=ctx)`.

#### War Room RCA #3: Unbounded `asyncio.Queue` + Slow Downstream = OOM Kill
- **Symptom**: A Kafka-to-Postgres async ingestion service spiked from 200 MB RAM to 8 GB and was OOM-killed by Kubernetes within 4 minutes whenever Postgres slowed down.
- **Root Cause**: `queue = asyncio.Queue()` defaults to `maxsize=0` (unbounded). The fast Kafka consumer kept calling `queue.put_nowait(msg)` at 20,000 msg/s while Postgres could only drain 1,500 msg/s.
- **Fix**: Set `asyncio.Queue(maxsize=500)` and use `await queue.put(msg)`. When the queue is full, `put()` suspends the producer, naturally applying TCP backpressure to Kafka.

#### War Room RCA #4: `CancelledError` Swallowed by `except BaseException:` or Missing Re-raise
- **Symptom**: Kubernetes `SIGTERM` graceful shutdown timed out after 30s and sent `SIGKILL`, leaving database transactions uncommitted and Kafka offsets uncheckpointed.
- **Root Cause**: A retry loop had `except Exception:` (fine in 3.8+) *and* a generic `except:` (bare except, which catches `BaseException` including `CancelledError`!) that logged `"Retrying..."` and slept again, ignoring the cancellation signal.
- **Fix**: Never use bare `except:`. Always catch `except Exception:` for business retries, or explicitly `except asyncio.CancelledError: await cleanup(); raise`.

#### War Room RCA #5: `ThreadPoolExecutor` Starvation Cascading into Event Loop Health Check Failure
- **Symptom**: Kubernetes liveness probe (`/healthz`) timed out even though the event loop had plenty of CPU headroom.
- **Root Cause**: An endpoint called `await asyncio.to_thread(sync_legacy_db_query)` during a DB outage where queries hung for 60s. All `min(32, cpu_count + 4)` threads in the default executor were exhausted. Then, `loop.getaddrinfo()` (DNS resolution, which **also** uses the default `ThreadPoolExecutor` in `asyncio`!) queued behind the hung DB calls, stalling all outbound HTTP health checks.
- **Fix**: Isolate risky blocking I/O in a **dedicated** `ThreadPoolExecutor(max_workers=16, thread_name_prefix="legacy-db")` passed to `loop.run_in_executor(db_pool, ...)` with explicit timeouts, keeping the default executor clean for DNS and fast system calls.

#### War Room RCA #6: `asyncio.Lock` Held Across Slow Network I/O + Timeout = Deadlock/Corruption
- **Symptom**: After a transient Redis timeout, all subsequent requests to the token-refresh endpoint hung indefinitely.
- **Root Cause**: Code acquired `async with token_lock:` and inside it called `await fetch_token()` without `async with asyncio.timeout(5):`—or worse, manually called `await lock.acquire()` without `try...finally: lock.release()`, leaking the lock on `CancelledError`.
- **Fix**: Always use `async with lock:` (never manual `acquire`/`release`), keep critical sections strictly in-memory or bounded by `asyncio.timeout()`, and never hold a lock across unbounded network I/O.


---

### 4. 16 Technical Deep-Dive Scenarios (Heavily Commented Runnable Code)

#### Scenario 1: Building a Minimal Educational `Future` + `Task._step()` Loop from Scratch
Understanding how `yield` / `await` suspends a coroutine and resumes via `call_soon` demystifies `asyncio` internals completely.

```python
from __future__ import annotations

import collections
from typing import Any, Callable, Generator


class MiniFuture:
    """Minimal awaitable Future implementing __await__ protocol."""

    def __init__(self) -> None:
        self._done = False
        self._result: Any = None
        self._callbacks: list[Callable[[MiniFuture], None]] = []

    def add_done_callback(self, fn: Callable[[MiniFuture], None]) -> None:
        if self._done:
            fn(self)
        else:
            self._callbacks.append(fn)

    def set_result(self, value: Any) -> None:
        if self._done:
            raise RuntimeError("Future already resolved")
        self._done = True
        self._result = value
        for cb in self._callbacks:
            cb(self)
        self._callbacks.clear()

    def __await__(self) -> Generator[MiniFuture, None, Any]:
        # Suspend the awaiting coroutine by yielding `self` to Task._step()
        if not self._done:
            yield self
        return self._result


class MiniTask:
    """Drives a coroutine one step at a time whenever its awaited MiniFuture resolves."""

    def __init__(self, coro: Any, loop: MiniLoop) -> None:
        self._coro = coro
        self._loop = loop
        self._loop.call_soon(self._step)

    def _step(self) -> None:
        try:
            # Advance coroutine to the next `await` (or StopIteration on return)
            yielded = self._coro.send(None)
        except StopIteration as stop:
            print(f"[MiniTask] Coroutine finished with result={stop.value!r}")
        else:
            # Attach wakeup callback so _step runs again once MiniFuture resolves
            if isinstance(yielded, MiniFuture):
                yielded.add_done_callback(lambda _fut: self._loop.call_soon(self._step))


class MiniLoop:
    """Single-threaded FIFO callback scheduler mimicking BaseEventLoop._ready."""

    def __init__(self) -> None:
        self._ready: collections.deque[Callable[[], None]] = collections.deque()

    def call_soon(self, fn: Callable[[], None]) -> None:
        self._ready.append(fn)

    def run_until_empty(self) -> None:
        while self._ready:
            cb = self._ready.popleft()
            cb()


def run_mini_loop_demo() -> None:
    loop = MiniLoop()
    fut = MiniFuture()

    async def worker() -> str:
        print("[worker] suspending on MiniFuture...")
        val = await fut
        print(f"[worker] resumed with {val!r}")
        return f"processed:{val}"

    MiniTask(worker(), loop)
    # Schedule resolution on a subsequent tick
    loop.call_soon(lambda: fut.set_result(42))
    loop.run_until_empty()


if __name__ == "__main__":
    run_mini_loop_demo()
```

#### Scenario 2: Event Loop Lag & Starvation Detector (Production Heartbeat Monitor)
Measures the delta between expected `asyncio.sleep(interval)` wakeup time and actual wall-clock wakeup time to detect CPU-bound event loop blocking.

```python
import asyncio
import time


async def monitor_event_loop_lag(
    interval_s: float = 0.05,
    warn_threshold_ms: float = 20.0,
    stop_event: asyncio.Event | None = None,
) -> list[float]:
    """
    Samples event loop scheduling jitter.
    If a synchronous CPU call blocks the loop for 150ms, lag spikes to ~150ms.
    """
    lags_ms: list[float] = []
    loop = asyncio.get_running_loop()
    next_tick = loop.time() + interval_s

    while stop_event is None or not stop_event.is_set():
        await asyncio.sleep(max(0.0, next_tick - loop.time()))
        now = loop.time()
        lag_ms = max(0.0, (now - next_tick) * 1000.0)
        lags_ms.append(lag_ms)
        if lag_ms > warn_threshold_ms:
            print(f"[LOOP LAG ALERT] Event loop blocked for {lag_ms:.1f} ms!")
        next_tick = now + interval_s

    return lags_ms


async def demo_lag_detector() -> None:
    stop = asyncio.Event()
    monitor = asyncio.create_task(monitor_event_loop_lag(0.02, 15.0, stop))

    await asyncio.sleep(0.05)
    # Simulate an accidental synchronous blocking call on the event loop!
    time.sleep(0.08)
    await asyncio.sleep(0.05)

    stop.set()
    lags = await monitor
    print(f"Max observed loop lag: {max(lags):.1f} ms across {len(lags)} ticks")


if __name__ == "__main__":
    asyncio.run(demo_lag_detector())
```

#### Scenario 3: `TaskGroup` Structured Concurrency & `except*` Multi-Exception Splitting
Demonstrates how `TaskGroup` cancels sibling tasks on failure and how `except*` handles heterogeneous exceptions cleanly.

```python
import asyncio


class TransientNetworkError(Exception):
    pass


class SchemaValidationError(Exception):
    pass


async def fetch_source(name: str, delay: float, mode: str) -> str:
    try:
        await asyncio.sleep(delay)
        if mode == "net_err":
            raise TransientNetworkError(f"{name}: connection reset")
        if mode == "schema_err":
            raise SchemaValidationError(f"{name}: missing required field")
        return f"{name}:ok"
    except asyncio.CancelledError:
        # Sibling tasks receive CancelledError automatically when another task fails
        print(f"[{name}] cancelled cleanly due to sibling failure")
        raise


async def demo_taskgroup_except_star() -> None:
    try:
        async with asyncio.TaskGroup() as tg:
            tg.create_task(fetch_source("svc-a", 0.02, "net_err"))
            tg.create_task(fetch_source("svc-b", 0.02, "schema_err"))
            tg.create_task(fetch_source("svc-c", 0.50, "ok"))  # Will be cancelled!
    except* TransientNetworkError as net_eg:
        for exc in net_eg.exceptions:
            print(f"Retryable error caught: {exc}")
    except* SchemaValidationError as schema_eg:
        for exc in schema_eg.exceptions:
            print(f"Dead-letter error caught: {exc}")


if __name__ == "__main__":
    asyncio.run(demo_taskgroup_except_star())
```

#### Scenario 4: `asyncio.shield()` with Safe Exception Retrieval & Timeout
Shows how to shield a critical database commit/audit write from client disconnect cancellation without leaking unretrieved exceptions.

```python
import asyncio


async def critical_audit_write(record_id: str) -> str:
    await asyncio.sleep(0.08)  # Simulates slow durable write
    print(f"[audit] Committed record {record_id} to durable storage")
    return f"committed:{record_id}"


async def handle_request_with_shield(record_id: str, client_timeout: float) -> str:
    # Keep a strong reference to the inner task so we can inspect/log its outcome
    inner_task = asyncio.create_task(critical_audit_write(record_id))
    inner_task.add_done_callback(
        lambda t: print(f"[audit-cb] error={t.exception()!r}") if not t.cancelled() and t.exception() else None
    )

    try:
        # If client_timeout fires, wait_for cancels the shield wrapper, NOT inner_task
        return await asyncio.wait_for(asyncio.shield(inner_task), timeout=client_timeout)
    except TimeoutError:
        print(f"[handler] Client timed out after {client_timeout}s; audit write continues safely")
        # In tests/shutdown, await inner_task before loop closes
        return await inner_task


if __name__ == "__main__":
    result = asyncio.run(handle_request_with_shield("ord-991", client_timeout=0.02))
    print("Final result:", result)
```

#### Scenario 5: Strong-Reference `BackgroundTaskRegistry` (Preventing Ghost Tasks)
Eliminates the `WeakSet` garbage-collection bug for fire-and-forget tasks and ensures clean shutdown draining.

```python
import asyncio
from typing import Any, Coroutine


class BackgroundTaskRegistry:
    """Tracks fire-and-forget tasks with strong references and graceful drain."""

    def __init__(self) -> None:
        self._tasks: set[asyncio.Task[Any]] = set()

    def spawn(self, coro: Coroutine[Any, Any, Any], *, name: str | None = None) -> asyncio.Task[Any]:
        task = asyncio.create_task(coro, name=name)
        self._tasks.add(task)
        task.add_done_callback(self._on_done)
        return task

    def _on_done(self, task: asyncio.Task[Any]) -> None:
        self._tasks.discard(task)
        if not task.cancelled():
            exc = task.exception()
            if exc is not None:
                print(f"[BackgroundTaskRegistry] Task {task.get_name()!r} failed: {exc!r}")

    async def drain(self, timeout_s: float = 2.0) -> None:
        if not self._tasks:
            return
        print(f"[BackgroundTaskRegistry] Draining {len(self._tasks)} pending tasks...")
        done, pending = await asyncio.wait(self._tasks, timeout=timeout_s)
        for p in pending:
            p.cancel()
        if pending:
            await asyncio.gather(*pending, return_exceptions=True)


async def demo_registry() -> None:
    reg = BackgroundTaskRegistry()

    async def webhook(idx: int) -> None:
        await asyncio.sleep(0.03 * idx)
        if idx == 2:
            raise RuntimeError("webhook 503")
        print(f"Webhook {idx} delivered")

    for i in range(1, 4):
        reg.spawn(webhook(i), name=f"webhook-{i}")

    await reg.drain(timeout_s=1.0)


if __name__ == "__main__":
    asyncio.run(demo_registry())
```

#### Scenario 6: Bounded `asyncio.Queue` Backpressure + Dynamic Rate Limiter
Demonstrates how `Queue(maxsize=N)` throttles a fast producer to match a slower consumer pool without memory growth.

```python
import asyncio
import time


async def fast_producer(queue: asyncio.Queue[int | None], total: int, num_consumers: int) -> None:
    for i in range(total):
        t0 = time.perf_counter()
        # Suspends automatically when queue.qsize() == queue.maxsize
        await queue.put(i)
        waited_ms = (time.perf_counter() - t0) * 1000
        if waited_ms > 5:
            print(f"[producer] Backpressure applied at item={i} (waited {waited_ms:.1f}ms)")
    for _ in range(num_consumers):
        await queue.put(None)  # Poison pill per consumer


async def slow_consumer(cid: int, queue: asyncio.Queue[int | None], processed: list[int]) -> None:
    while True:
        item = await queue.get()
        try:
            if item is None:
                return
            await asyncio.sleep(0.02)  # Simulate downstream DB write latency
            processed.append(item)
        finally:
            queue.task_done()


async def demo_backpressure() -> None:
    q: asyncio.Queue[int | None] = asyncio.Queue(maxsize=3)
    processed: list[int] = []
    async with asyncio.TaskGroup() as tg:
        tg.create_task(fast_producer(q, total=10, num_consumers=2))
        tg.create_task(slow_consumer(1, q, processed))
        tg.create_task(slow_consumer(2, q, processed))
    print(f"Processed {len(processed)} items with max queue depth=3")


if __name__ == "__main__":
    asyncio.run(demo_backpressure())
```

#### Scenario 7: `contextvars` Propagation Across `create_task`, `to_thread`, and `run_in_executor`
Proves why `loop.run_in_executor` drops `ContextVar` values unless wrapped with `contextvars.copy_context().run`.

```python
import asyncio
import contextvars
from concurrent.futures import ThreadPoolExecutor

TRACE_ID: contextvars.ContextVar[str] = contextvars.ContextVar("trace_id", default="unset")


def sync_worker(label: str) -> str:
    return f"{label} -> trace_id={TRACE_ID.get()}"


async def demo_contextvars() -> None:
    token = TRACE_ID.set("req-abc-123")
    loop = asyncio.get_running_loop()

    try:
        # 1. asyncio.to_thread copies context automatically
        res_to_thread = await asyncio.to_thread(sync_worker, "to_thread")

        # 2. loop.run_in_executor does NOT copy context automatically!
        with ThreadPoolExecutor(max_workers=2) as pool:
            res_raw_exec = await loop.run_in_executor(pool, sync_worker, "raw_executor")

            # 3. Explicit copy_context().run fixes run_in_executor
            ctx = contextvars.copy_context()
            res_ctx_exec = await loop.run_in_executor(pool, ctx.run, sync_worker, "ctx_executor")

        print(res_to_thread)
        print(res_raw_exec)
        print(res_ctx_exec)
    finally:
        TRACE_ID.reset(token)


if __name__ == "__main__":
    asyncio.run(demo_contextvars())
```

#### Scenario 8: Dedicated `ThreadPoolExecutor` Isolation (Protecting DNS `getaddrinfo`)
Separates slow legacy blocking calls into a dedicated pool so the default `asyncio` executor remains responsive.

```python
import asyncio
from concurrent.futures import ThreadPoolExecutor
import time


def slow_legacy_sdk_call(job_id: int) -> str:
    time.sleep(0.05)  # Simulates blocking C-extension or legacy SDK
    return f"legacy-{job_id}-done"


async def demo_isolated_executor() -> None:
    loop = asyncio.get_running_loop()
    # Dedicated pool prevents slow legacy calls from starving asyncio's default pool (used by DNS)
    with ThreadPoolExecutor(max_workers=4, thread_name_prefix="legacy-sdk") as legacy_pool:
        tasks = [
            loop.run_in_executor(legacy_pool, slow_legacy_sdk_call, i)
            for i in range(6)
        ]
        # Default pool remains free for fast tasks
        fast_check = asyncio.to_thread(lambda: "default-pool-healthy")
        results = await asyncio.gather(*tasks, fast_check)
        print("Results:", results)


if __name__ == "__main__":
    asyncio.run(demo_isolated_executor())
```

#### Scenario 9: Safe `ProcessPoolExecutor` with Explicit `spawn` Context & CPU Benchmarking
Avoids the Linux `fork()` multi-threaded deadlock trap by explicitly using `multiprocessing.get_context("spawn")`.

```python
import asyncio
from concurrent.futures import ProcessPoolExecutor
import hashlib
import multiprocessing
import os
import time


def cpu_pbkdf2_work(item_id: int, rounds: int) -> tuple[int, int, str]:
    """Pure CPU work: PBKDF2-HMAC-SHA256 in a separate OS process."""
    digest = hashlib.pbkdf2_hmac("sha256", f"payload-{item_id}".encode(), b"salt", rounds)
    return item_id, os.getpid(), digest.hex()[:12]


async def demo_safe_spawn_pool() -> None:
    loop = asyncio.get_running_loop()
    # Always use 'spawn' (or 'forkserver') when an asyncio event loop / threadpool is active
    ctx = multiprocessing.get_context("spawn")
    t0 = time.perf_counter()

    with ProcessPoolExecutor(max_workers=2, mp_context=ctx) as ppool:
        tasks = [
            loop.run_in_executor(ppool, cpu_pbkdf2_work, i, 40_000)
            for i in range(4)
        ]
        results = await asyncio.gather(*tasks)

    elapsed = time.perf_counter() - t0
    print(f"Main PID={os.getpid()}, elapsed={elapsed:.3f}s")
    for item_id, pid, digest in results:
        print(f"  item={item_id} worker_pid={pid} digest={digest}")


if __name__ == "__main__":
    asyncio.run(demo_safe_spawn_pool())
```

#### Scenario 10: `asyncio.as_completed()` Streaming Hedged Requests (First-Success Pattern)
Fires redundant requests to replicas and returns as soon as the fastest healthy replica responds, cancelling the slower ones.

```python
import asyncio
import random


async def query_replica(replica: str, latency: float, fail: bool = False) -> tuple[str, float]:
    await asyncio.sleep(latency)
    if fail:
        raise RuntimeError(f"{replica} returned 500")
    return replica, latency


async def hedged_fetch() -> tuple[str, float]:
    tasks = [
        asyncio.create_task(query_replica("replica-eu", 0.08)),
        asyncio.create_task(query_replica("replica-us-east", 0.01, fail=True)),
        asyncio.create_task(query_replica("replica-us-west", 0.03)),
    ]
    errors: list[Exception] = []
    try:
        for fut in asyncio.as_completed(tasks):
            try:
                winner = await fut
                return winner
            except Exception as exc:
                errors.append(exc)
        raise RuntimeError(f"All replicas failed: {errors}")
    finally:
        # Cancel any still-pending slower replicas so no orphan tasks remain
        for t in tasks:
            if not t.done():
                t.cancel()
        await asyncio.gather(*tasks, return_exceptions=True)


if __name__ == "__main__":
    print("Hedged winner:", asyncio.run(hedged_fetch()))
```

#### Scenario 11: Token-Bucket Rate Limiter in `asyncio` (Burst + Sustained RPS)
Implements a smooth async token bucket so concurrent tasks respect upstream API quotas without busy-waiting.

```python
import asyncio
import time


class AsyncTokenBucket:
    """Thread-unsafe (single-loop) async token bucket rate limiter."""

    def __init__(self, rate_per_sec: float, capacity: float) -> None:
        self._rate = rate_per_sec
        self._capacity = capacity
        self._tokens = capacity
        self._last = time.monotonic()
        self._lock = asyncio.Lock()

    async def acquire(self, tokens: float = 1.0) -> None:
        while True:
            async with self._lock:
                now = time.monotonic()
                elapsed = now - self._last
                self._tokens = min(self._capacity, self._tokens + elapsed * self._rate)
                self._last = now
                if self._tokens >= tokens:
                    self._tokens -= tokens
                    return
                wait_s = (tokens - self._tokens) / self._rate
            await asyncio.sleep(wait_s)


async def demo_token_bucket() -> None:
    bucket = AsyncTokenBucket(rate_per_sec=20.0, capacity=2.0)
    t0 = time.perf_counter()

    async def call_api(i: int) -> None:
        await bucket.acquire()
        print(f"Call {i:02d} dispatched at +{(time.perf_counter() - t0)*1000:5.1f}ms")

    await asyncio.gather(*(call_api(i) for i in range(6)))


if __name__ == "__main__":
    asyncio.run(demo_token_bucket())
```

#### Scenario 12: Bridging Sync Thread Callbacks to `asyncio` via `call_soon_threadsafe` & `run_coroutine_threadsafe`
Shows the exact safe bridge when a background OS thread (e.g., Kafka/MQTT/watchdog) needs to push events into an `asyncio` queue.

```python
import asyncio
import threading
import time


def external_sync_thread(loop: asyncio.AbstractEventLoop, queue: asyncio.Queue[str]) -> None:
    for i in range(3):
        time.sleep(0.02)
        # 1. Fast non-blocking push via call_soon_threadsafe
        loop.call_soon_threadsafe(queue.put_nowait, f"event-{i}")

    # 2. Submit an async coroutine and wait for its result from the sync thread
    async def summarize() -> int:
        return queue.qsize()

    cf_future = asyncio.run_coroutine_threadsafe(summarize(), loop)
    q_size = cf_future.result(timeout=2.0)
    print(f"[sync-thread] Observed queue size via run_coroutine_threadsafe={q_size}")
    loop.call_soon_threadsafe(queue.put_nowait, "STOP")


async def demo_thread_bridge() -> None:
    loop = asyncio.get_running_loop()
    queue: asyncio.Queue[str] = asyncio.Queue()

    t = threading.Thread(target=external_sync_thread, args=(loop, queue), daemon=True)
    t.start()

    while True:
        msg = await queue.get()
        if msg == "STOP":
            break
        print(f"[async-loop] Received {msg}")

    t.join(timeout=2.0)


if __name__ == "__main__":
    asyncio.run(demo_thread_bridge())
```

#### Scenario 13: Async Generator Resource Cleanup (`contextlib.aclosing`)
Demonstrates why breaking early out of an `async for` loop requires `contextlib.aclosing()` to guarantee immediate `finally:` execution.

```python
import asyncio
from contextlib import aclosing
from typing import AsyncIterator


async def stream_db_rows() -> AsyncIterator[int]:
    print("[stream] Opening DB cursor")
    try:
        for i in range(100):
            await asyncio.sleep(0.01)
            yield i
    finally:
        # Without aclosing(), early `break` delays this cleanup until GC!
        print("[stream] Closing DB cursor deterministically")


async def demo_aclosing() -> None:
    async with aclosing(stream_db_rows()) as rows:
        async for row in rows:
            print("Got row:", row)
            if row == 2:
                break


if __name__ == "__main__":
    asyncio.run(demo_aclosing())
```

#### Scenario 14: `asyncio.Barrier` & `asyncio.Condition` for Multi-Phase Pipeline Synchronization
Coordinates multiple worker coroutines so Phase 2 begins only after all workers finish Phase 1.

```python
import asyncio


async def phased_worker(wid: int, barrier: asyncio.Barrier) -> None:
    await asyncio.sleep(0.01 * wid)
    print(f"[worker-{wid}] Phase 1 (cache warm) complete")
    await barrier.wait()  # All workers synchronize here before Phase 2
    print(f"[worker-{wid}] Phase 2 (serving traffic) started")


async def demo_barrier() -> None:
    barrier = asyncio.Barrier(3)
    async with asyncio.TaskGroup() as tg:
        for i in range(1, 4):
            tg.create_task(phased_worker(i, barrier))


if __name__ == "__main__":
    asyncio.run(demo_barrier())
```

#### Scenario 15: Single-Flight Cache Stampede Prevention (`asyncio.Future` Coalescing)
Prevents 1,000 concurrent cache misses for the same key from triggering 1,000 identical database queries.

```python
import asyncio
from typing import Any


class SingleFlightCache:
    """Coalesces concurrent cache misses for the same key into a single backend fetch."""

    def __init__(self) -> None:
        self._store: dict[str, Any] = {}
        self._inflight: dict[str, asyncio.Future[Any]] = {}
        self.db_calls = 0

    async def get_or_load(self, key: str) -> Any:
        if key in self._store:
            return self._store[key]

        if key in self._inflight:
            # Piggyback on the already-running Future!
            return await self._inflight[key]

        loop = asyncio.get_running_loop()
        fut: asyncio.Future[Any] = loop.create_future()
        self._inflight[key] = fut
        try:
            self.db_calls += 1
            await asyncio.sleep(0.03)  # Simulated DB roundtrip
            val = f"value_for_{key}"
            self._store[key] = val
            fut.set_result(val)
            return val
        except BaseException as exc:
            fut.set_exception(exc)
            raise
        finally:
            self._inflight.pop(key, None)


async def demo_single_flight() -> None:
    cache = SingleFlightCache()
    results = await asyncio.gather(*(cache.get_or_load("hot-key") for _ in range(20)))
    print(f"20 concurrent callers -> db_calls={cache.db_calls}, unique_results={set(results)}")


if __name__ == "__main__":
    asyncio.run(demo_single_flight())
```

#### Scenario 16: `asyncio.timeout()` Nested Deadlines & `CancelledError` Hygiene
Demonstrates Python 3.11+ `asyncio.timeout()` for enforcing both per-attempt and total end-to-end SLA deadlines.

```python
import asyncio


async def unreliable_call(attempt: int) -> str:
    await asyncio.sleep(0.04 if attempt == 1 else 0.01)
    return f"ok-on-attempt-{attempt}"


async def call_with_nested_timeouts() -> str:
    # Outer deadline: total 100ms budget across all retries
    async with asyncio.timeout(0.10):
        for attempt in range(1, 4):
            try:
                # Inner deadline: 20ms per attempt
                async with asyncio.timeout(0.02):
                    return await unreliable_call(attempt)
            except TimeoutError:
                print(f"[attempt {attempt}] timed out, retrying...")
    raise RuntimeError("Exhausted retries")


if __name__ == "__main__":
    print("Result:", asyncio.run(call_with_nested_timeouts()))
```


---

### 5. Additional Production War Room RCAs (#7–#10)

#### War Room RCA #7: `asyncio.wait_for()` Hung Forever Because Cancelled Coroutine Ignored `CancelledError`
- **Symptom**: An API endpoint wrapped with `await asyncio.wait_for(call_upstream(), timeout=2.0)` hung for 90 seconds instead of timing out at 2 seconds.
- **Root Cause**: `asyncio.wait_for()` cancels the inner task when the timeout expires **and then awaits the inner task's cancellation to complete** before raising `TimeoutError`. Inside `call_upstream()`, a `finally:` block made a synchronous blocking socket call (`requests.post(cleanup_url)` without a timeout), preventing `CancelledError` from unwinding!
- **Fix**: Never perform unbounded blocking or un-timeouted async calls inside `finally:` cleanup blocks. Wrap cleanup I/O in `asyncio.shield()` + a short `asyncio.timeout(0.5)`.

#### War Room RCA #8: `ProcessPoolExecutor` Pickle Bottleneck Made Parallel Execution 4x Slower Than Sequential
- **Symptom**: Offloading a 20 ms pure-Python scoring function to `ProcessPoolExecutor(max_workers=8)` increased total batch latency from 1.2s to 4.8s.
- **Root Cause**: Each task passed a 15 MB nested `dict` feature matrix as an argument. `pickle.dumps()` + OS pipe write + `pickle.loads()` in the worker took 95 ms per task—nearly 5x longer than the 20 ms computation itself!
- **Fix**: Put read-only large matrices in `multiprocessing.shared_memory.SharedMemory` (or `numpy.memmap`), and pass only lightweight `(shm_name, start_idx, end_idx)` tuples over the IPC pipe.

#### War Room RCA #9: `uvloop` + `nest_asyncio` Crash in Jupyter/Test Runner
- **Symptom**: Test suite crashed with `ValueError: Can't patch loop of type <class 'uvloop.Loop'>` during `pytest` collection.
- **Root Cause**: Production `uvicorn` installed `uvloop`, and a legacy helper called `nest_asyncio.apply()` (which only monkey-patches pure-Python `asyncio.BaseEventLoop`, not Cython `uvloop.Loop`).
- **Fix**: Never use `nest_asyncio` in production or `uvloop` services; refactor sync callers to use `asyncio.run()` at the process boundary or `pytest-asyncio` for async tests.

#### War Room RCA #10: `asyncio.StreamReader` `LimitOverrunError` on Large NDJSON Lines
- **Symptom**: Log-streaming agent crashed with `asyncio.LimitOverrunError: Separator is not found, and chunk exceed the limit`.
- **Root Cause**: `asyncio.StreamReader` defaults to `limit = 64 KiB` (`65536` bytes). A single 256 KiB NDJSON log line exceeded `limit` before `\n` was encountered.
- **Fix**: Pass `limit=4 * 1024 * 1024` (4 MiB) to `asyncio.open_connection(..., limit=...)` / `asyncio.create_subprocess_exec(..., limit=...)` or read chunks manually with `reader.read(65536)`.

---

### 6. Advanced Deep-Dive Scenarios (Scenarios 17–26)

#### Scenario 17: Async Circuit Breaker (Closed -> Open -> Half-Open State Machine)
Protects downstream services from cascading failure when error rates spike, failing fast in <0.1ms while the upstream recovers.

```python
import asyncio
import time
from enum import Enum, auto
from typing import Awaitable, Callable, TypeVar

T = TypeVar("T")


class CircuitState(Enum):
    CLOSED = auto()
    OPEN = auto()
    HALF_OPEN = auto()


class AsyncCircuitBreaker:
    """Thread-safe (single event loop) async circuit breaker."""

    def __init__(self, failure_threshold: int = 3, recovery_timeout_s: float = 0.1) -> None:
        self._threshold = failure_threshold
        self._recovery_s = recovery_timeout_s
        self._state = CircuitState.CLOSED
        self._failures = 0
        self._opened_at = 0.0
        self._lock = asyncio.Lock()

    async def call(self, fn: Callable[[], Awaitable[T]]) -> T:
        async with self._lock:
            if self._state == CircuitState.OPEN:
                if (time.monotonic() - self._opened_at) >= self._recovery_s:
                    self._state = CircuitState.HALF_OPEN
                else:
                    raise RuntimeError("CircuitBreaker OPEN: failing fast")

        try:
            result = await fn()
        except Exception:
            async with self._lock:
                self._failures += 1
                if self._failures >= self._threshold or self._state == CircuitState.HALF_OPEN:
                    self._state = CircuitState.OPEN
                    self._opened_at = time.monotonic()
            raise

        async with self._lock:
            self._failures = 0
            self._state = CircuitState.CLOSED
        return result


async def demo_circuit_breaker() -> None:
    cb = AsyncCircuitBreaker(failure_threshold=2, recovery_timeout_s=0.05)
    should_fail = True

    async def flaky_rpc() -> str:
        if should_fail:
            raise ConnectionError("upstream 503")
        return "ok"

    for i in range(4):
        try:
            print(f"Call {i}:", await cb.call(flaky_rpc))
        except Exception as exc:
            print(f"Call {i} failed: {exc}")

    await asyncio.sleep(0.06)
    should_fail = False
    print("After recovery:", await cb.call(flaky_rpc))


if __name__ == "__main__":
    asyncio.run(demo_circuit_breaker())
```

#### Scenario 18: Async Subprocess Streaming with `asyncio.create_subprocess_exec` & Timeout
Streams stdout line-by-line from an external CLI process without shell injection (`exec`, not `shell`) and enforces a hard kill timeout.

```python
import asyncio
import sys


async def run_streaming_subprocess() -> None:
    # Always use create_subprocess_exec (argv list), NEVER shell=True with user input
    proc = await asyncio.create_subprocess_exec(
        sys.executable,
        "-c",
        "import time; [print(f'line-{i}', flush=True) or time.sleep(0.02) for i in range(3)]",
        stdout=asyncio.subprocess.PIPE,
        stderr=asyncio.subprocess.PIPE,
        limit=1024 * 1024,  # 1 MiB line buffer
    )
    assert proc.stdout is not None
    try:
        async with asyncio.timeout(2.0):
            while line := await proc.stdout.readline():
                print("[subproc]", line.decode("utf-8").rstrip())
            rc = await proc.wait()
            print("Exit code:", rc)
    except TimeoutError:
        proc.kill()
        await proc.wait()
        raise


if __name__ == "__main__":
    asyncio.run(run_streaming_subprocess())
```

#### Scenario 19: `multiprocessing.shared_memory` Zero-Copy IPC with `ProcessPoolExecutor`
Eliminates `pickle` serialization overhead for large numeric buffers by sharing OS memory pages directly between parent and worker processes.

```python
import asyncio
from concurrent.futures import ProcessPoolExecutor
import multiprocessing
from multiprocessing import shared_memory


def sum_shared_slice(shm_name: str, length: int, start: int, end: int) -> int:
    existing = shared_memory.SharedMemory(name=shm_name)
    try:
        # Read directly from OS shared memory without pickling the array!
        buf = existing.buf[:length]
        return sum(buf[start:end])
    finally:
        existing.close()


async def demo_shared_memory_pool() -> None:
    data = bytes(range(1, 201))  # 200-byte payload (scales to 500 MB identically)
    shm = shared_memory.SharedMemory(create=True, size=len(data))
    try:
        shm.buf[: len(data)] = data
        loop = asyncio.get_running_loop()
        ctx = multiprocessing.get_context("spawn")
        with ProcessPoolExecutor(max_workers=2, mp_context=ctx) as pool:
            p1 = loop.run_in_executor(pool, sum_shared_slice, shm.name, len(data), 0, 100)
            p2 = loop.run_in_executor(pool, sum_shared_slice, shm.name, len(data), 100, 200)
            total = sum(await asyncio.gather(p1, p2))
        print("Zero-copy shared_memory sum(1..200):", total)
    finally:
        shm.close()
        shm.unlink()  # Always unlink to free OS /dev/shm segment!


if __name__ == "__main__":
    asyncio.run(demo_shared_memory_pool())
```

#### Scenario 20: Adaptive Concurrency Limiter (AIMD: Additive Increase, Multiplicative Decrease)
Dynamically tunes `max_inflight` based on observed p95 latency—scaling up when healthy and halving concurrency when downstream latency spikes.

```python
import asyncio
import time


class AdaptiveConcurrencyGate:
    """AIMD concurrency controller (inspired by Netflix concurrency-limits)."""

    def __init__(self, initial: int = 4, min_limit: int = 1, max_limit: int = 32, target_ms: float = 25.0) -> None:
        self._limit = initial
        self._min = min_limit
        self._max = max_limit
        self._target_ms = target_ms
        self._inflight = 0
        self._cond = asyncio.Condition()

    async def run(self, coro) -> str:
        async with self._cond:
            await self._cond.wait_for(lambda: self._inflight < self._limit)
            self._inflight += 1
        t0 = time.perf_counter()
        try:
            return await coro
        finally:
            elapsed_ms = (time.perf_counter() - t0) * 1000
            async with self._cond:
                self._inflight -= 1
                if elapsed_ms > self._target_ms:
                    self._limit = max(self._min, self._limit // 2)
                else:
                    self._limit = min(self._max, self._limit + 1)
                self._cond.notify_all()


async def demo_aimd() -> None:
    gate = AdaptiveConcurrencyGate(initial=4, target_ms=15.0)

    async def job(delay_s: float) -> str:
        await asyncio.sleep(delay_s)
        return f"limit={gate._limit}"

    res = await asyncio.gather(*(gate.run(job(0.005 if i < 4 else 0.03)) for i in range(8)))
    print("AIMD progression:", res)


if __name__ == "__main__":
    asyncio.run(demo_aimd())
```

#### Scenario 21: Batching / Micro-Batching Collector (`asyncio.wait` with Timeout Window)
Collects up to `max_batch=10` items or `max_wait=30ms` (whichever comes first) to turn 1,000 individual DB inserts into 100 bulk inserts.

```python
import asyncio


async def micro_batch_worker(queue: asyncio.Queue[int | None], max_batch: int = 5, max_wait_s: float = 0.03) -> None:
    loop = asyncio.get_running_loop()
    while True:
        first = await queue.get()
        if first is None:
            queue.task_done()
            return
        batch = [first]
        deadline = loop.time() + max_wait_s
        while len(batch) < max_batch:
            remaining = deadline - loop.time()
            if remaining <= 0:
                break
            try:
                nxt = await asyncio.wait_for(queue.get(), timeout=remaining)
                if nxt is None:
                    queue.task_done()
                    print(f"[batch] Flushing {batch} before shutdown")
                    return
                batch.append(nxt)
            except TimeoutError:
                break
        print(f"[batch] Bulk-inserted {len(batch)} items: {batch}")
        for _ in batch:
            queue.task_done()


async def demo_micro_batching() -> None:
    q: asyncio.Queue[int | None] = asyncio.Queue()
    worker = asyncio.create_task(micro_batch_worker(q))
    for i in range(7):
        await q.put(i)
    await asyncio.sleep(0.05)
    await q.put(None)
    await worker


if __name__ == "__main__":
    asyncio.run(demo_micro_batching())
```

#### Scenario 22: Async Retry with Full Jitter Exponential Backoff
Implements AWS-style Full Jitter (`random.uniform(0, min(cap, base * 2**attempt))`) to prevent synchronized retry storms.

```python
import asyncio
import random


async def retry_with_full_jitter(fn, max_attempts: int = 4, base_s: float = 0.01, cap_s: float = 0.2):
    for attempt in range(max_attempts):
        try:
            return await fn(attempt)
        except Exception as exc:
            if attempt == max_attempts - 1:
                raise
            sleep_s = random.uniform(0.0, min(cap_s, base_s * (2 ** attempt)))
            print(f"[attempt {attempt + 1}] failed ({exc}); jitter sleep {sleep_s*1000:.1f}ms")
            await asyncio.sleep(sleep_s)


async def demo_jitter_retry() -> None:
    async def flaky(attempt: int) -> str:
        if attempt < 2:
            raise TimeoutError("transient 504")
        return "200 OK"

    print("Final:", await retry_with_full_jitter(flaky))


if __name__ == "__main__":
    asyncio.run(demo_jitter_retry())
```

#### Scenario 23: `Task.set_name()` & `asyncio.all_tasks()` Live Task Introspection (Debugging Hung Shutdowns)
Dumps every live task's name and current coroutine stack frame—invaluable when diagnosing why `TaskGroup` or `shutdown()` is hanging.

```python
import asyncio


async def inspect_live_tasks() -> None:
    async def bg_worker() -> None:
        await asyncio.sleep(0.1)

    t1 = asyncio.create_task(bg_worker(), name="kafka-consumer-partition-0")
    t2 = asyncio.create_task(bg_worker(), name="metrics-flusher")

    await asyncio.sleep(0.01)
    print("Live tasks snapshot:")
    for t in sorted(asyncio.all_tasks(), key=lambda x: x.get_name()):
        frames = t.get_stack(limit=1)
        loc = f"{frames[0].f_code.co_name}:{frames[0].f_lineno}" if frames else "done"
        print(f"  - {t.get_name():28} done={t.done()} at={loc}")

    await asyncio.gather(t1, t2)


if __name__ == "__main__":
    asyncio.run(inspect_live_tasks())
```

#### Scenario 24: `concurrent.futures.wait(FIRST_EXCEPTION)` for Fail-Fast Sync Thread Pools
Cancels remaining unstarted futures in a `ThreadPoolExecutor` the instant any worker raises an exception.

```python
from concurrent.futures import FIRST_EXCEPTION, ThreadPoolExecutor, wait
import time


def sync_shard(shard_id: int) -> str:
    if shard_id == 1:
        time.sleep(0.02)
        raise RuntimeError("Shard 1 corrupt")
    time.sleep(0.15)
    return f"shard-{shard_id}-ok"


def demo_fail_fast_threads() -> None:
    with ThreadPoolExecutor(max_workers=2) as pool:
        futs = [pool.submit(sync_shard, i) for i in range(6)]
        done, not_done = wait(futs, return_when=FIRST_EXCEPTION)
        cancelled = sum(1 for f in not_done if f.cancel())
        print(f"Done={len(done)}, NotDone={len(not_done)}, CancelledQueued={cancelled}")


if __name__ == "__main__":
    demo_fail_fast_threads()
```

#### Scenario 25: `asyncio.PriorityQueue` for Multi-Tenant QoS Scheduling
Ensures `P0` interactive requests jump ahead of `P2` bulk backfill jobs in the same async worker pool.

```python
import asyncio
from dataclasses import dataclass, field


@dataclass(order=True)
class PrioritizedJob:
    priority: int
    seq: int
    payload: str = field(compare=False)


async def demo_priority_queue() -> None:
    pq: asyncio.PriorityQueue[PrioritizedJob] = asyncio.PriorityQueue()
    await pq.put(PrioritizedJob(2, 1, "bulk-backfill-A"))
    await pq.put(PrioritizedJob(0, 2, "realtime-checkout-B"))
    await pq.put(PrioritizedJob(1, 3, "webhook-retry-C"))

    while not pq.empty():
        job = await pq.get()
        print(f"Executed priority={job.priority}: {job.payload}")
        pq.task_done()


if __name__ == "__main__":
    asyncio.run(demo_priority_queue())
```

#### Scenario 26: Cooperative CPU Yielding (`await asyncio.sleep(0)`) in Long In-Memory Loops
Demonstrates how `await asyncio.sleep(0)` yields control back to `_ready` so heartbeats and incoming sockets aren't starved during medium in-memory scans.

```python
import asyncio


async def cooperative_scan(items: int = 5000) -> int:
    total = 0
    for i in range(items):
        total += i
        if i % 1000 == 0:
            # Yields one event-loop tick so pending I/O & timers can run
            await asyncio.sleep(0)
    return total


async def demo_cooperative_yield() -> None:
    async def heartbeat() -> None:
        await asyncio.sleep(0)
        print("[heartbeat] Ran cleanly between scan chunks!")

    res, _ = await asyncio.gather(cooperative_scan(), heartbeat())
    print("Scan total:", res)


if __name__ == "__main__":
    asyncio.run(demo_cooperative_yield())
```

---

### 7. Senior Engineering Code-Review Checklist (`asyncio` & `concurrent.futures`)
- [ ] **No blocking calls in `async def`**: Zero `time.sleep()`, `requests`, `psycopg2`, or heavy pure-Python loops on the event loop thread.
- [ ] **Strong task references**: Every `asyncio.create_task()` is either awaited in a `TaskGroup` or tracked in a `set` with `add_done_callback(set.discard)`.
- [ ] **Bounded queues & semaphores**: Every `asyncio.Queue` has `maxsize > 0`; every fan-out uses `asyncio.Semaphore`.
- [ ] **`CancelledError` hygiene**: Never swallow `CancelledError` or use bare `except:`; always `raise` after cleanup.
- [ ] **Explicit `spawn` / `forkserver`**: Every `ProcessPoolExecutor` in an async/multi-threaded app sets `mp_context=multiprocessing.get_context("spawn")`.
- [ ] **Executor isolation**: Slow legacy sync I/O uses a dedicated `ThreadPoolExecutor` so DNS (`getaddrinfo`) on the default pool never starves.


---

### 8. Performance Tuning, Troubleshooting Playbook & Additional Scenarios (27–32)

#### 8.1 Asyncio Debugging Flags & Runtime Diagnostics
| Flag / API | How to Enable | What It Catches |
| :--- | :--- | :--- |
| **`PYTHONASYNCIODEBUG=1`** | Env var or `asyncio.run(..., debug=True)` | Unawaited coroutines, callbacks taking >100ms (`slow_callback_duration`), cross-thread loop access. |
| **`loop.slow_callback_duration`** | `loop.slow_callback_duration = 0.05` | Logs a warning whenever any single synchronous step on the event loop exceeds 50ms. |
| **`tracemalloc` + `asyncio`** | `PYTHONTRACEMALLOC=10` | Captures exact allocation traceback for unawaited coroutines & leaked `Task`s. |
| **`sys.setswitchinterval(0.005)`** | Stdlib `sys` | Controls GIL thread-switch interval (default 5ms) for hybrid `ThreadPoolExecutor` workloads. |

#### Scenario 27: `loop.slow_callback_duration` & `debug=True` Detecting Blocking Calls Automatically
Enables `asyncio` debug mode with a 25ms threshold so any blocking call on the event loop logs its exact culprit.

```python
import asyncio
import time


async def accidental_blocker() -> None:
    await asyncio.sleep(0.01)
    time.sleep(0.04)  # Triggers slow callback warning when threshold=0.025s!


async def demo_slow_callback_detection() -> None:
    loop = asyncio.get_running_loop()
    loop.set_debug(True)
    loop.slow_callback_duration = 0.025
    await accidental_blocker()


if __name__ == "__main__":
    asyncio.run(demo_slow_callback_detection())
```

#### Scenario 28: `asyncio.Event` Fan-Out Gate for Coordinated Service Warmup
Holds incoming worker tasks at `await ready_event.wait()` until configuration and connection pools finish initializing.

```python
import asyncio


async def worker(wid: int, ready: asyncio.Event) -> None:
    await ready.wait()
    print(f"[worker-{wid}] Started serving after warmup!")


async def demo_warmup_gate() -> None:
    ready = asyncio.Event()
    tasks = [asyncio.create_task(worker(i, ready)) for i in range(3)]
    await asyncio.sleep(0.02)
    print("[startup] Pools warmed; opening gate")
    ready.set()
    await asyncio.gather(*tasks)


if __name__ == "__main__":
    asyncio.run(demo_warmup_gate())
```

#### Scenario 29: `asyncio.Semaphore` + `Queue` Graceful Drain with `queue.join()`
Demonstrates full producer-consumer drain using `queue.join()` so `main()` exits only after every queued item is acknowledged via `task_done()`.

```python
import asyncio


async def drain_worker(q: asyncio.Queue[int]) -> None:
    while True:
        item = await q.get()
        try:
            await asyncio.sleep(0.01)
            print(f"Processed {item}")
        finally:
            q.task_done()


async def demo_queue_join() -> None:
    q: asyncio.Queue[int] = asyncio.Queue(maxsize=4)
    w = asyncio.create_task(drain_worker(q))
    for i in range(5):
        await q.put(i)
    await q.join()  # Blocks until all 5 items call task_done()
    w.cancel()
    await asyncio.gather(w, return_exceptions=True)


if __name__ == "__main__":
    asyncio.run(demo_queue_join())
```

#### Scenario 30: `ThreadPoolExecutor` `initializer` for Thread-Local Connection Reuse
Uses `ThreadPoolExecutor(initializer=...)` so each OS worker thread opens **one** reusable `sqlite3`/SDK client instead of opening/closing per task.

```python
from concurrent.futures import ThreadPoolExecutor
import sqlite3
import threading

_TLS = threading.local()


def init_worker_db() -> None:
    _TLS.conn = sqlite3.connect(":memory:")
    _TLS.conn.execute("CREATE TABLE IF NOT EXISTS t (v INT)")


def insert_row(val: int) -> int:
    _TLS.conn.execute("INSERT INTO t VALUES (?)", (val,))
    return val


if __name__ == "__main__":
    with ThreadPoolExecutor(max_workers=2, initializer=init_worker_db) as pool:
        print("Inserted via thread-local DB:", list(pool.map(insert_row, [1, 2, 3, 4])))
```

#### Scenario 31: `asyncio.Runner` Context Manager (Python 3.11+) for Multiple Sequential `asyncio.run()` Calls
Reuses a single event loop across multiple sync-to-async entrypoints (great for CLI tools and test fixtures).

```python
import asyncio


async def step(name: str) -> str:
    await asyncio.sleep(0.01)
    return f"done:{name}"


def demo_asyncio_runner() -> None:
    with asyncio.Runner() as runner:
        print(runner.run(step("migrate")))
        print(runner.run(step("seed")))


if __name__ == "__main__":
    demo_asyncio_runner()
```

#### Scenario 32: `ProcessPoolExecutor` `max_tasks_per_child` (Python 3.11+) Memory Leak Mitigation
Automatically recycles worker processes after `N` tasks so C-extension memory leaks in PDF/image/ML libraries cannot accumulate forever.

```python
from concurrent.futures import ProcessPoolExecutor
import multiprocessing
import os


def leaky_c_extension_sim(x: int) -> tuple[int, int]:
    return x * x, os.getpid()


if __name__ == "__main__":
    ctx = multiprocessing.get_context("spawn")
    with ProcessPoolExecutor(max_workers=2, mp_context=ctx, max_tasks_per_child=2) as pool:
        results = list(pool.map(leaky_c_extension_sim, range(6)))
    print("Results (value, worker_pid):", results)
```


---

### 9. Staff-Level Interview & Architecture Q&A (`asyncio` & `concurrent.futures`)

1. **Why does `asyncio.run()` fail inside an already-running event loop (e.g., Jupyter or FastAPI route)?**
   Because `asyncio.run()` creates a *new* event loop, sets it as the thread's current loop, and runs until complete. Python's `BaseEventLoop` cannot be re-entered synchronously from within itself (`RuntimeError: asyncio.run() cannot be called from a running event loop`). Inside an async context, simply `await` the coroutine directly; from a separate OS thread, use `asyncio.run_coroutine_threadsafe(coro, loop)`.
2. **What is the difference between `asyncio.wait(..., return_when=FIRST_COMPLETED)` and `asyncio.as_completed()`?**
   `asyncio.as_completed()` yields *new* wrapper futures in completion order, which cannot be directly mapped back to the original `Task` object without wrapping, and cancelling on exit requires tracking the original `tasks` list. `asyncio.wait()` returns `(done, pending)` sets of the exact `Task` objects you passed in, making it cleaner for worker pools and structured cancellation.
3. **Why does `selectors.EpollSelector` on Linux NOT make regular disk file I/O non-blocking?**
   Linux `epoll` only notifies readiness for sockets, pipes, FIFOs, and eventfds. Regular disk files (`open("big.csv", "rb")`) always report "ready" immediately, so `read()` still blocks the calling OS thread on page faults! Use `aiofiles` (which delegates to `ThreadPoolExecutor`) or `asyncio.to_thread()` for disk file I/O.
4. **How does `TaskGroup` handle `KeyboardInterrupt` vs `Exception`?**
   `TaskGroup` wraps non-`CancelledError` `BaseException`s (like `KeyboardInterrupt` or `SystemExit`) in a `BaseExceptionGroup`, whereas regular `Exception`s are wrapped in an `ExceptionGroup` (which inherits from `Exception`).

#### Scenario 33: `asyncio.wait(..., return_when=FIRST_COMPLETED)` Dynamic Worker Pool
Maintains a fixed-size pool of `N` concurrent tasks, refilling a new task from an iterator each time one completes.

```python
import asyncio


async def fetch_item(item_id: int) -> str:
    await asyncio.sleep(0.01 * (item_id % 3 + 1))
    return f"item-{item_id}"


async def demo_dynamic_wait_pool() -> None:
    pending_ids = iter(range(1, 9))
    in_flight: set[asyncio.Task[str]] = {
        asyncio.create_task(fetch_item(next(pending_ids))) for _ in range(3)
    }
    results: list[str] = []

    while in_flight:
        done, in_flight = await asyncio.wait(in_flight, return_when=asyncio.FIRST_COMPLETED)
        for task in done:
            results.append(await task)
            if (nxt := next(pending_ids, None)) is not None:
                in_flight.add(asyncio.create_task(fetch_item(nxt)))

    print("Dynamic pool completed:", results)


if __name__ == "__main__":
    asyncio.run(demo_dynamic_wait_pool())
```


#### Scenario 34: `asyncio.Condition` Bounded Producer-Consumer with Multi-Item Batch Notify
Demonstrates `asyncio.Condition` for waking consumers only when a batch threshold is reached or a shutdown flag is set.

```python
import asyncio


class BatchSignalBuffer:
    def __init__(self, batch_size: int = 3) -> None:
        self._buf: list[int] = []
        self._batch_size = batch_size
        self._closed = False
        self._cond = asyncio.Condition()

    async def push(self, item: int) -> None:
        async with self._cond:
            self._buf.append(item)
            if len(self._buf) >= self._batch_size:
                self._cond.notify_all()

    async def close(self) -> None:
        async with self._cond:
            self._closed = True
            self._cond.notify_all()

    async def pop_batch(self) -> list[int]:
        async with self._cond:
            await self._cond.wait_for(lambda: len(self._buf) >= self._batch_size or self._closed)
            out = self._buf[: self._batch_size]
            del self._buf[: self._batch_size]
            return out


async def demo_condition_batch() -> None:
    buf = BatchSignalBuffer(batch_size=3)

    async def consumer() -> None:
        while True:
            batch = await buf.pop_batch()
            if not batch:
                return
            print("Consumed batch:", batch)

    c = asyncio.create_task(consumer())
    for i in range(1, 6):
        await buf.push(i)
    await buf.close()
    await c


if __name__ == "__main__":
    asyncio.run(demo_condition_batch())
```

#### Scenario 35: `asyncio.Semaphore` + `asyncio.wait_for` Acquire Timeout (Load Shedding)
Rejects excess requests immediately with HTTP 503 if a concurrency slot cannot be acquired within 20ms, preventing unbounded request queueing.

```python
import asyncio


async def try_acquire_with_timeout(sem: asyncio.Semaphore, timeout_s: float) -> bool:
    try:
        await asyncio.wait_for(sem.acquire(), timeout=timeout_s)
        return True
    except TimeoutError:
        return False


async def demo_load_shedding() -> None:
    sem = asyncio.Semaphore(1)

    async def handler(req_id: int) -> str:
        if not await try_acquire_with_timeout(sem, timeout_s=0.02):
            return f"req-{req_id}: 503 Service Busy (load shed)"
        try:
            await asyncio.sleep(0.05)
            return f"req-{req_id}: 200 OK"
        finally:
            sem.release()

    print(await asyncio.gather(*(handler(i) for i in range(1, 4))))


if __name__ == "__main__":
    asyncio.run(demo_load_shedding())
```
