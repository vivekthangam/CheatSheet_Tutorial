| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 14: Pydantic v2](14_pydantic_v2_validation_and_settings.md) | [Module 16: FastAPI ➡️](16_fastapi_production_apis.md) |
| :--- | :---: | ---: |

# 🌐 Module 15: HTTP Clients & Async Networking — `urllib`, `requests`, `httpx` & `aiohttp`

### Detailed Plain-English Explanation

**What it is & what problem it solves:**
Modern Python applications rarely work in isolation—they constantly talk to payment gateways, databases, AI APIs, and microservices over HTTP. While Python's built-in `urllib.request` can make basic web requests, it is verbose, lacks connection pooling (reusing open network connections instead of opening a new one for every request), and cannot run asynchronously.

This module covers the three main Python HTTP client libraries:
- **`requests`**: The classic, human-friendly synchronous HTTP client for scripts and traditional blocking apps.
- **`httpx`**: A modern HTTP client that supports both synchronous and asynchronous code, HTTP/2, and in-memory testing of web apps.
- **`aiohttp`**: A high-throughput, async-only networking library that provides both an HTTP/WebSocket client and a lightweight server.

**Key Technical Terms Defined:**
- **Synchronous (Blocking) vs. Asynchronous (Non-Blocking):** In *synchronous* code, your program pauses and waits idle until an HTTP response comes back. In *asynchronous* (`async`/`await`) code, your program can start hundreds of network requests and switch to other work while waiting for the network.
- **Event Loop & GIL:** The *event loop* is a single-threaded coordinator in Python's `asyncio` that juggles multiple waiting I/O tasks. The *GIL (Global Interpreter Lock)* allows only one thread to execute Python bytecode at a time—which is why calling a blocking function like `requests.get()` inside an `async` function freezes the entire event loop for all users.
- **Connection Pooling (`Session` / `ClientSession`):** Keeping a pool of already-open TCP/TLS connections ready to reuse, avoiding the slow overhead of handshaking a brand-new connection on every request.
- **HTTP/2:** A newer version of the HTTP protocol that can send multiple requests and responses simultaneously over a single TCP connection (multiplexing), reducing latency.
- **WebSocket:** A persistent, two-way communication channel over a single connection where both client and server can push messages at any time (unlike standard HTTP request/response).
- **Semaphore:** A concurrency limiter (for example, allowing at most 20 requests in flight at once) so an async script does not overwhelm a downstream server or run out of operating-system sockets.

### For Java Developers

> **For Java Developers**: Think of `requests` as **Apache HttpClient / RestTemplate**, `httpx` as **`java.net.http.HttpClient` + Spring `WebClient`** (supporting both sync & async, HTTP/2, and clean timeouts), and `aiohttp` as **Netty / Vert.x WebClient + lightweight Netty HTTP/WebSocket Server**.

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without Libraries (`urllib.request` & `http.client`) & Why We Need Libraries](#2-without-libraries-urllibrequest--httpclient--why-we-need-libraries)
3. [`requests`: Synchronous Connection Pooling, Retries & Streaming](#3-requests-synchronous-connection-pooling-retries--streaming)
4. [`httpx`: Modern Sync/Async, HTTP/2, `ASGITransport` & Semaphores](#4-httpx-modern-syncasync-http2-asgitransport--semaphores)
5. [`aiohttp`: High-Throughput `ClientSession`, `TCPConnector` & WebSockets](#5-aiohttp-high-throughput-clientsession-tcpconnector--websockets)
6. [Performance & Feature Comparison](#6-performance--feature-comparison)
7. [Final Real-Time Project: Resilient Async API Aggregator & WebSocket Relay](#7-final-real-time-project-resilient-async-api-aggregator--websocket-relay)

---

## 1. Big-Picture Java-to-Python Mental Model

In Java, choosing an HTTP client depends on whether your stack is blocking (Servlet/Thread-per-request) or non-blocking (Reactor/Netty/Virtual Threads):
- **Blocking Java**: `RestTemplate`, `Apache HttpClient 5`, `OkHttp`, `java.net.http.HttpClient.send()`.
- **Non-Blocking Java**: Spring `WebClient` (Project Reactor + Netty), `HttpClient.sendAsync()` + `CompletableFuture`.

In Python, the **Global Interpreter Lock (GIL)** and single-threaded `asyncio` event loop make this choice even more important:
- Blocking `requests.get()` inside an `async def` FastAPI/asyncio route **freezes the entire event loop** for every concurrent user!
- Using `httpx.AsyncClient` or `aiohttp.ClientSession` yields control at `await` while waiting on socket I/O, allowing thousands of concurrent outbound HTTP calls on a single thread.

### Library Overview & Input/Output (I/O) Signatures

| Library | Model | Core Client / Session | Key Inputs | Key Outputs |
| :--- | :--- | :--- | :--- | :--- |
| **`urllib.request`** (Stdlib) | Sync only | `urllib.request.urlopen()` | `str` URL or `urllib.request.Request(url, data=bytes, headers=dict)` | `http.client.HTTPResponse` (context-managed binary stream) |
| **`requests`** | Sync only | `requests.Session()` | `method`, `url`, `params`, `json`, `data`, `headers`, `timeout=(conn, read)` | `requests.Response` (`.status_code`, `.json()`, `.text`, `.content`, `.iter_content()`) |
| **`httpx`** | **Sync & Async** + HTTP/1.1 & **HTTP/2** | `httpx.Client()`, `httpx.AsyncClient()` | `method`, `url`, `params`, `json`, `content`, `headers`, `timeout=httpx.Timeout(...)`, `limits=httpx.Limits(...)` | `httpx.Response` (`.status_code`, `.json()`, `.aiter_bytes()`, `.aiter_lines()`) |
| **`aiohttp`** | **Async only** (Client + Server + WS) | `aiohttp.ClientSession()`, `aiohttp.web.Application` | `method`, `url`, `json`, `data`, `timeout=aiohttp.ClientTimeout(...)`, `connector=TCPConnector(...)` | `aiohttp.ClientResponse` (async context manager: `async with session.get(...) as resp:`) |

### Java $\leftrightarrow$ Python HTTP Translation Table

| Java Concept | Python Equivalent | Notes |
| :--- | :--- | :--- |
| `HttpClient.newBuilder().connectTimeout(...)` | `httpx.AsyncClient(timeout=httpx.Timeout(10.0, connect=3.0))` | Always configure explicit timeouts! |
| `CompletableFuture.allOf(...)` | `await asyncio.gather(*tasks)` or `async with asyncio.TaskGroup()` | `TaskGroup` (Python 3.11+) provides structured concurrency |
| `Semaphore(20)` / Reactor `flatMap(fn, 20)` | `sem = asyncio.Semaphore(20)` inside `async with sem:` | Prevents overwhelming downstream APIs or exhausting FDs |
| `WebClient` + `ReactorClientHttpConnector` | `aiohttp.ClientSession(connector=TCPConnector(limit=100))` | Reuse ONE session for the app's lifetime |
| `MockMvc` / `WebTestClient` | `httpx.AsyncClient(transport=httpx.ASGITransport(app=app))` | Tests FastAPI/Starlette in-memory with zero network sockets |
| Resilience4j `@Retry` | `tenacity` (`@retry(wait=wait_exponential_jitter(...))`) or `urllib3.Retry` | Retries only idempotent/transient failures (429, 502, 503, 504) |

---

## 2. Without Libraries (`urllib.request` & `http.client`) & Why We Need Libraries

### (a) Pure Python Stdlib Approach (`urllib.request`)

Python's standard library includes `urllib.request` and `http.client`. Let's see what a basic JSON POST with headers, timeout, and error handling looks like without external libraries:

```python
import json
import urllib.error
import urllib.parse
import urllib.request


def fetch_and_post_stdlib(user_id: int) -> dict:
    # 1. Query parameters must be manually encoded
    query = urllib.parse.urlencode({"include": "profile", "active": "true"})
    url = f"https://httpbin.org/anything/users/{user_id}?{query}"

    payload = json.dumps({"action": "sync", "user_id": user_id}).encode("utf-8")
    req = urllib.request.Request(
        url=url,
        data=payload,
        method="POST",
        headers={
            "Content-Type": "application/json",
            "Accept": "application/json",
            "User-Agent": "pure-stdlib-client/1.0",
        },
    )

    try:
        # 2. Every call opens a brand-new TCP + TLS connection (NO pooling!)
        with urllib.request.urlopen(req, timeout=5.0) as resp:
            status = resp.status
            raw_bytes = resp.read()
            # 3. Must manually detect charset from Content-Type header
            charset = resp.headers.get_content_charset("utf-8")
            data = json.loads(raw_bytes.decode(charset))
            return {"status": status, "data": data}
    except urllib.error.HTTPError as exc:
        # 4. Non-2xx responses raise HTTPError (unlike requests/httpx where you inspect resp)
        body = exc.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"HTTP {exc.code}: {body}") from exc
    except urllib.error.URLError as exc:
        raise RuntimeError(f"Network error: {exc.reason}") from exc
```

### (b) Why `urllib.request` Fails in Production

1. **Zero Connection Pooling (TCP + TLS Handshake on Every Request)**: `urlopen()` opens and closes a TCP socket (and performs a full TLS 1.2/1.3 handshake) on *every single call*. At 100 req/s, this burns CPU, adds 50–150ms latency per call, and exhausts ephemeral ports (`TIME_WAIT`).
2. **No Async I/O**: `urlopen()` is strictly blocking. You cannot multiplex 500 concurrent requests on an event loop.
3. **No HTTP/2**: Stuck on HTTP/1.1.
4. **Verbose Ergonomics**: No `.json()`, no `multipart/form-data` builder, awkward `HTTPError` vs `URLError` split, manual query encoding, and no built-in retry/backoff policy.

---

## 3. `requests`: Synchronous Connection Pooling, Retries & Streaming

### (a) Description & Internals

`requests` is Python's classic synchronous HTTP client. Under the hood, `requests` wraps **`urllib3`**:
- Calling `requests.get(url)` directly creates a temporary `Session`, executes 1 request, and **throws away the connection pool**!
- Always use **`requests.Session()`** in production. A `Session` holds a `urllib3.PoolManager` (via `HTTPAdapter`), which keeps persistent keep-alive TCP/TLS sockets open per `(scheme, host, port)` tuple.
- **Important Default Trap**: `requests.get(url)` has **`timeout=None`** by default! If a remote server hangs, your thread hangs forever. Always pass `timeout=(connect_timeout, read_timeout)`.
- **Thread Safety**: `requests.Session` is *mostly* thread-safe for simple GETs via `urllib3` pools, but mutating cookies/headers across threads is unsafe. Prefer one `Session` per thread (`threading.local()`) or use `httpx.Client`.

### (b) Production `requests.Session` with Connection Pool, `Retry`, Timeouts & Streaming

```python
from pathlib import Path
import requests
from requests.adapters import HTTPAdapter
from urllib3.util.retry import Retry


def build_resilient_session(
    pool_connections: int = 20,
    pool_maxsize: int = 50,
    total_retries: int = 3,
) -> requests.Session:
    """
    Create a production-hardened requests.Session with:
    - Keep-alive connection pooling
    - Exponential backoff retries on transient 429/5xx errors
    - Default headers
    """
    session = requests.Session()
    session.headers.update({"User-Agent": "order-service/2.1", "Accept": "application/json"})

    retry_policy = Retry(
        total=total_retries,
        connect=2,
        read=2,
        backoff_factor=0.5,  # Sleeps: 0.5s, 1.0s, 2.0s (+ Retry-After header for 429)
        status_forcelist=[429, 500, 502, 503, 504],
        allowed_methods=["HEAD", "GET", "OPTIONS", "PUT", "DELETE"],  # Do NOT blindly retry POST!
        respect_retry_after_header=True,
    )

    adapter = HTTPAdapter(
        pool_connections=pool_connections,  # Number of distinct host pools cached
        pool_maxsize=pool_maxsize,          # Max keep-alive connections per host
        max_retries=retry_policy,
    )
    session.mount("https://", adapter)
    session.mount("http://", adapter)
    return session


def download_large_file(session: requests.Session, url: str, dest: Path) -> int:
    """Stream a large file in 64KB chunks without loading it into RAM."""
    total_bytes = 0
    # stream=True defers downloading the body until iter_content() iterates
    with session.get(url, stream=True, timeout=(3.0, 30.0)) as resp:
        resp.raise_for_status()
        with dest.open("wb") as f:
            for chunk in resp.iter_content(chunk_size=65_536):
                if chunk:  # Filter out keep-alive empty chunks
                    f.write(chunk)
                    total_bytes += len(chunk)
    return total_bytes


if __name__ == "__main__":
    with build_resilient_session() as s:
        # Tuple timeout: (3.0s TCP/TLS connect, 10.0s read per socket recv)
        r = s.get("https://httpbin.org/get", params={"env": "prod"}, timeout=(3.0, 10.0))
        r.raise_for_status()
        print("Status:", r.status_code, "Origin:", r.json().get("origin"))
```

---

## 4. `httpx`: Modern Sync/Async, HTTP/2, `ASGITransport` & Semaphores

### (a) Description & Architecture

`httpx` is the modern successor to `requests` and the standard HTTP client in the FastAPI/Asyncio ecosystem.
- **Unified API**: `httpx.Client` (sync) and `httpx.AsyncClient` (async) share the exact same method signatures.
- **Internal Stack (`httpcore`)**:
  - `httpx` handles high-level ergonomics (URLs, cookies, redirects, auth, `Timeout`, `Limits`).
  - **`httpcore`** is a minimal, zero-dependency, sans-I/O-inspired transport layer managing TCP sockets, TLS, connection pools, and HTTP protocol state machines (`h11` for HTTP/1.1, `h2` for HTTP/2).
  - Supports **`anyio`** (works seamlessly on both `asyncio` and `trio`).
- **Default Timeout**: Unlike `requests` (`None`), `httpx` defaults to a **5.0s** timeout on connect, read, write, and pool!
- **HTTP/2 Multiplexing**: Pass `http2=True` (requires `pip install httpx[http2]`) to multiplex dozens of concurrent streams over a **single TCP+TLS connection**, slashing handshake overhead.

### (b) Runnable Example: Async Fan-Out with `Semaphore`, HTTP/2, Streaming & Retries

```python
import asyncio
import random
import httpx


async def fetch_with_retry(
    client: httpx.AsyncClient,
    sem: asyncio.Semaphore,
    url: str,
    max_attempts: int = 3,
) -> dict:
    """
    Bounded-concurrency GET with exponential backoff + jitter.
    Semaphore limits in-flight requests so we don't DDoS downstream or exhaust FDs.
    """
    async with sem:
        for attempt in range(1, max_attempts + 1):
            try:
                resp = await client.get(url)
                if resp.status_code in {429, 502, 503, 504} and attempt < max_attempts:
                    delay = (0.25 * (2 ** (attempt - 1))) + random.uniform(0, 0.15)
                    await asyncio.sleep(delay)
                    continue
                resp.raise_for_status()
                return {"url": url, "status": resp.status_code, "len": len(resp.content)}
            except (httpx.ConnectTimeout, httpx.ReadTimeout, httpx.ConnectError) as exc:
                if attempt == max_attempts:
                    return {"url": url, "status": "error", "error": repr(exc)}
                await asyncio.sleep(0.25 * (2 ** (attempt - 1)))
    return {"url": url, "status": "error", "error": "unreachable"}


async def stream_lines_example(client: httpx.AsyncClient, url: str) -> list[str]:
    """Stream NDJSON / SSE lines asynchronously without buffering the whole response."""
    lines: list[str] = []
    async with client.stream("GET", url) as resp:
        resp.raise_for_status()
        async for line in resp.aiter_lines():
            if line:
                lines.append(line)
    return lines


async def main() -> None:
    limits = httpx.Limits(
        max_connections=100,          # Total open sockets across all hosts
        max_keepalive_connections=20, # Idle keep-alive sockets retained in pool
        keepalive_expiry=30.0,
    )
    timeout = httpx.Timeout(connect=3.0, read=10.0, write=5.0, pool=5.0)
    sem = asyncio.Semaphore(10)  # Max 10 concurrent in-flight requests

    urls = [f"https://httpbin.org/delay/{i % 2}" for i in range(6)]

    # Always reuse a single AsyncClient (via lifespan in FastAPI)
    async with httpx.AsyncClient(
        http2=True,
        limits=limits,
        timeout=timeout,
        follow_redirects=True,
        headers={"User-Agent": "httpx-async-worker/1.0"},
    ) as client:
        # Python 3.11+ TaskGroup for structured concurrency
        async with asyncio.TaskGroup() as tg:
            tasks = [tg.create_task(fetch_with_retry(client, sem, u)) for u in urls]
        results = [t.result() for t in tasks]
        for r in results:
            print(r)


if __name__ == "__main__":
    asyncio.run(main())
```

> **Pro Tip (`ASGITransport`)**: In Module 16 (FastAPI) and Module 27 (Pytest), you will use `httpx.AsyncClient(transport=httpx.ASGITransport(app=fastapi_app), base_url="http://test")` to test async FastAPI endpoints directly in-process without starting Uvicorn!

---

## 5. `aiohttp`: High-Throughput `ClientSession`, `TCPConnector` & WebSockets

### (a) Description & Internals

**`aiohttp`** is a battle-tested, high-performance asynchronous HTTP **client AND server** framework built directly on `asyncio`:
- **Cython-Accelerated Parser**: Uses `llhttp` (Node.js's C HTTP parser via Cython) for HTTP/1.1 parsing — making `aiohttp` noticeably faster than pure-Python HTTP/1.1 parsers (`h11` in `httpx`) under extreme concurrency (thousands of requests/sec).
- **`TCPConnector` & DNS Caching**: `aiohttp.TCPConnector` manages the connection pool (`limit=100`, `limit_per_host=20`), keep-alive timeout, SSL context, and caches DNS lookups (`ttl_dns_cache=300`) so `getaddrinfo()` doesn't block or bottleneck high-QPS workloads.
- **Session Lifecycle Rule**: Never create `aiohttp.ClientSession()` inside a per-request function. Create **one** `ClientSession` inside an `async` context (or FastAPI `lifespan`) and share it across the entire application.
- **Built-in WebSocket Client & Server**: Unlike `requests` or `httpx` (which don't include WebSocket protocol handling out of the box), `aiohttp` has first-class `session.ws_connect()` and `aiohttp.web.WebSocketResponse()`.

### (b) Runnable Example: `aiohttp` Client Pooling + Lightweight Server & WebSockets

```python
import asyncio
import aiohttp
from aiohttp import web


# --- Lightweight aiohttp Server (HTTP + WebSocket) ---
async def handle_health(request: web.Request) -> web.Response:
    return web.json_response({"status": "healthy", "server": "aiohttp"})


async def handle_ws_echo(request: web.Request) -> web.WebSocketResponse:
    ws = web.WebSocketResponse(heartbeat=15.0)
    await ws.prepare(request)

    async for msg in ws:
        if msg.type == aiohttp.WSMsgType.TEXT:
            if msg.data == "close":
                await ws.close()
            else:
                await ws.send_str(f"echo:{msg.data}")
        elif msg.type == aiohttp.WSMsgType.ERROR:
            print(f"WS error: {ws.exception()}")
    return ws


async def run_client_against_local_server() -> None:
    app = web.Application()
    app.router.add_get("/health", handle_health)
    app.router.add_get("/ws", handle_ws_echo)

    runner = web.AppRunner(app)
    await runner.setup()
    site = web.TCPSite(runner, "127.0.0.1", 0)  # Port 0 = OS picks free ephemeral port
    await site.start()
    port = site._server.sockets[0].getsockname()[1]
    base_url = f"http://127.0.0.1:{port}"

    connector = aiohttp.TCPConnector(limit=100, limit_per_host=25, ttl_dns_cache=300)
    timeout = aiohttp.ClientTimeout(total=15.0, connect=3.0, sock_read=10.0)

    async with aiohttp.ClientSession(connector=connector, timeout=timeout) as session:
        # 1. Standard HTTP GET
        async with session.get(f"{base_url}/health") as resp:
            resp.raise_for_status()
            print("HTTP /health:", await resp.json())

        # 2. WebSocket client interaction
        async with session.ws_connect(f"ws://127.0.0.1:{port}/ws") as ws:
            await ws.send_str("hello-java-dev")
            reply = await ws.receive_str()
            print("WS reply:", reply)
            await ws.send_str("close")

    await runner.cleanup()


if __name__ == "__main__":
    asyncio.run(run_client_against_local_server())
```

---

## 6. Performance & Feature Comparison

| Feature / Metric | `urllib.request` | `requests` | `httpx` | `aiohttp` |
| :--- | :--- | :--- | :--- | :--- |
| **Sync Support** | Yes | **Yes** | **Yes** | No (Async only) |
| **Async Support** | No | No | **Yes (`AsyncClient`)** | **Yes (`ClientSession`)** |
| **HTTP/2 Support** | No | No | **Yes (`http2=True`)** | No (HTTP/1.1 only) |
| **Connection Pooling** | **No** | Yes (`Session`) | Yes (`Limits`) | **Yes (`TCPConnector` + DNS cache)** |
| **Default Timeout** | Platform/None | **None (Dangerous!)** | **5.0s (Safe)** | **300s total** |
| **WebSockets (Client/Server)** | No | No | No (needs `websockets`) | **Yes (Built-in)** |
| **ASGI/WSGI Test Transport** | No | No | **Yes (`ASGITransport`)** | `aiohttp.test_utils` |
| **Raw HTTP/1.1 Throughput** | Slowest (no pool) | Good (sync threads) | Very Good (pure Python `h11`) | **Fastest (Cython `llhttp`)** |

**When to choose which?**
- **`requests`**: Simple synchronous scripts, CLIs, legacy Django/Flask codebases.
- **`httpx`**: **Default choice** for FastAPI, modern libraries, HTTP/2 APIs, and anything needing both sync & async or `ASGITransport` testing.
- **`aiohttp`**: Maximum async HTTP/1.1 throughput (crawlers, scrapers, high-QPS microservices) or when you need built-in WebSockets.

---

## 7. Final Real-Time Project: Resilient Async API Aggregator & WebSocket Relay

### Project Goal
Build a self-contained, runnable **Resilient Async API Aggregator & WebSocket Relay**:
1. Spins up a local `aiohttp.web` mock upstream cluster (simulating fast, slow, and flaky/429 endpoints + a live WebSocket ticker).
2. Runs an **`httpx.AsyncClient`** aggregator with:
   - `asyncio.Semaphore` concurrency limiting
   - Exponential backoff + jitter retries on 429/5xx/timeouts
   - **Circuit Breaker** (opens after consecutive failures, fails fast during cooldown)
   - Streaming NDJSON ingestion (`aiter_lines()`)
3. Relays aggregated snapshots to a WebSocket endpoint using `aiohttp` and verifies everything end-to-end.

```python
"""
Resilient Async API Aggregator & WebSocket Relay
Requires: pip install httpx aiohttp
"""

import asyncio
from dataclasses import dataclass, field
import json
import random
import time
import aiohttp
from aiohttp import web
import httpx


# ==============================================================================
# 1. CIRCUIT BREAKER (Resilience4j-style State Machine)
# ==============================================================================
@dataclass
class CircuitBreaker:
    failure_threshold: int = 3
    recovery_timeout: float = 2.0
    _failures: int = 0
    _opened_at: float | None = field(default=None, init=False)

    def allow_request(self) -> bool:
        if self._opened_at is None:
            return True
        if (time.monotonic() - self._opened_at) >= self.recovery_timeout:
            # Half-open: allow one probe
            return True
        return False

    def record_success(self) -> None:
        self._failures = 0
        self._opened_at = None

    def record_failure(self) -> None:
        self._failures += 1
        if self._failures >= self.failure_threshold:
            self._opened_at = time.monotonic()


# ==============================================================================
# 2. LOCAL MOCK UPSTREAM + WEBSOCKET RELAY SERVER (aiohttp.web)
# ==============================================================================
attempt_counter = {"flaky": 0}


async def mock_quote(request: web.Request) -> web.Response:
    symbol = request.match_info["symbol"]
    if symbol == "FLAKY":
        attempt_counter["flaky"] += 1
        if attempt_counter["flaky"] <= 2:
            return web.Response(status=503, text="Upstream temporarily overloaded")
    if symbol == "BROKEN":
        return web.Response(status=500, text="Internal error")
    return web.json_response({"symbol": symbol, "price": round(random.uniform(100, 500), 2)})


async def mock_ndjson_stream(request: web.Request) -> web.StreamResponse:
    resp = web.StreamResponse(status=200, headers={"Content-Type": "application/x-ndjson"})
    await resp.prepare(request)
    for i in range(3):
        line = json.dumps({"tick": i + 1, "ts": time.time()}) + "\n"
        await resp.write(line.encode("utf-8"))
        await asyncio.sleep(0.05)
    await resp.write_eof()
    return resp


async def ws_relay(request: web.Request) -> web.WebSocketResponse:
    ws = web.WebSocketResponse()
    await ws.prepare(request)
    async for msg in ws:
        if msg.type == aiohttp.WSMsgType.TEXT:
            payload = json.loads(msg.data)
            await ws.send_json({"ack": True, "received_symbols": len(payload.get("quotes", []))})
            await ws.close()
    return ws


# ==============================================================================
# 3. RESILIENT HTTPX AGGREGATOR
# ==============================================================================
async def fetch_quote_resilient(
    client: httpx.AsyncClient,
    sem: asyncio.Semaphore,
    breakers: dict[str, CircuitBreaker],
    base_url: str,
    symbol: str,
    max_attempts: int = 3,
) -> dict:
    breaker = breakers.setdefault(symbol, CircuitBreaker(failure_threshold=2, recovery_timeout=5.0))
    if not breaker.allow_request():
        return {"symbol": symbol, "status": "circuit_open"}

    async with sem:
        for attempt in range(1, max_attempts + 1):
            try:
                resp = await client.get(f"{base_url}/quote/{symbol}")
                if resp.status_code in {429, 502, 503, 504} and attempt < max_attempts:
                    await asyncio.sleep(0.1 * (2 ** (attempt - 1)) + random.uniform(0, 0.05))
                    continue
                resp.raise_for_status()
                breaker.record_success()
                return {"symbol": symbol, "status": "ok", "data": resp.json()}
            except (httpx.HTTPError, httpx.TimeoutException) as exc:
                breaker.record_failure()
                if attempt == max_attempts:
                    return {"symbol": symbol, "status": "failed", "error": str(exc)}
                await asyncio.sleep(0.1 * (2 ** (attempt - 1)))
    return {"symbol": symbol, "status": "failed"}


async def run_aggregator() -> None:
    # Start local aiohttp mock server
    app = web.Application()
    app.router.add_get("/quote/{symbol}", mock_quote)
    app.router.add_get("/stream", mock_ndjson_stream)
    app.router.add_get("/relay", ws_relay)

    runner = web.AppRunner(app)
    await runner.setup()
    site = web.TCPSite(runner, "127.0.0.1", 0)
    await site.start()
    port = site._server.sockets[0].getsockname()[1]
    base_url = f"http://127.0.0.1:{port}"

    sem = asyncio.Semaphore(5)
    breakers: dict[str, CircuitBreaker] = {}
    symbols = ["AAPL", "MSFT", "FLAKY", "BROKEN", "BROKEN"]

    async with httpx.AsyncClient(
        limits=httpx.Limits(max_connections=20, max_keepalive_connections=10),
        timeout=httpx.Timeout(5.0, connect=2.0),
    ) as client:
        # 1. Concurrent fan-out with retries + circuit breaker
        quotes = await asyncio.gather(
            *(fetch_quote_resilient(client, sem, breakers, base_url, sym) for sym in symbols)
        )
        print("Aggregated Quotes:")
        for q in quotes:
            print(" ", q)

        # 2. Streaming NDJSON consumption
        ticks = []
        async with client.stream("GET", f"{base_url}/stream") as stream_resp:
            async for line in stream_resp.aiter_lines():
                if line:
                    ticks.append(json.loads(line))
        print("Streamed Ticks:", ticks)

    # 3. Relay summary over aiohttp WebSocket
    async with aiohttp.ClientSession() as session:
        async with session.ws_connect(f"ws://127.0.0.1:{port}/relay") as ws:
            await ws.send_json({"quotes": quotes, "ticks": ticks})
            ack = await ws.receive_json()
            print("WebSocket Relay Ack:", ack)

    await runner.cleanup()


if __name__ == "__main__":
    asyncio.run(run_aggregator())
```

---

## 🔬 6. Low-Level Internals: TCP, TLS, Connection Pools, HTTP/2 & Async Backpressure

Choosing between `requests`, `httpx`, and `aiohttp` is not about syntax—it is about how each library manages **OS sockets, TLS handshakes, DNS caching, and HTTP framing** under concurrency.

### 6.1 Anatomy of a Cold HTTP Request (Why Pooling Matters)

Every time you call `requests.get(url)` *without* a `requests.Session()`, or `httpx.get(url)` *without* `httpx.Client()`, or create a fresh `aiohttp.ClientSession()` per request, the OS and Python runtime pay the full cold-connection tax:
1. **DNS Resolution (`getaddrinfo`)**: Synchronous DNS lookup (blocking the event loop if not cached or offloaded!).
2. **TCP 3-Way Handshake (`SYN` → `SYN-ACK` → `ACK`)**: 1 full Round-Trip Time (RTT) (~10–80 ms cross-region).
3. **TLS 1.3 Handshake (`ClientHello` → `ServerHello` + Certificate)**: Another 1–2 RTTs *plus* CPU cost for asymmetric ECDHE/RSA verification. Worse, creating a new `ssl.SSLContext()` per call calls `load_default_certs()`, parsing hundreds of CA certificates from disk on every request!
4. **TCP Slow-Start**: A brand-new TCP connection starts with a small congestion window (`cwnd ≈ 10` MSS ≈ 14.6 KB), limiting throughput on the first few round trips.
5. **Socket Teardown (`TIME_WAIT`)**: Closing the socket leaves the local ephemeral port in `TIME_WAIT` for 60–120 seconds (`net.ipv4.ip_local_port_range` ≈ 28,232 ports). At 500 RPS without keep-alive, you exhaust all ephemeral ports in under 60 seconds (`EADDRNOTAVAIL`).

### 6.2 `requests` (`urllib3`) Connection Pool Exhaustion

`requests.Session()` delegates pooling to `urllib3.PoolManager`:
- **Default `pool_connections=10`, `pool_maxsize=10`**: `pool_connections` is the number of *distinct hosts* cached in an LRU dict; `pool_maxsize` is the max idle keep-alive sockets retained *per host*.
- **Silent Trap**: If a multi-threaded service has 64 worker threads calling the same downstream API through a single `requests.Session()` with default `pool_maxsize=10`, 54 threads will **still open and close brand-new TCP+TLS connections** on every request (`Connection pool is full, discarding connection`), causing `TIME_WAIT` storms and latency spikes!
- **Fix**: Mount a custom `HTTPAdapter(pool_connections=32, pool_maxsize=64)` on `session.mount("https://", adapter)`.

### 6.3 HTTP/1.1 Keep-Alive vs. HTTP/2 Multiplexing (`httpx` + `httpcore` + `h2`)

| Dimension | HTTP/1.1 (`requests`, default `httpx`, `aiohttp`) | HTTP/2 (`httpx.AsyncClient(http2=True)`) |
| :--- | :--- | :--- |
| **Streams per TCP socket** | 1 in-flight request at a time (Head-of-Line blocking) | 100+ concurrent streams multiplexed over **1 TCP socket** |
| **Header encoding** | Plaintext ASCII repeated on every request | **HPACK** stateful binary compression + Huffman coding |
| **TLS requirement** | Optional (`http://` or `https://`) | ALPN `"h2"` negotiation over TLS in practice |
| **When HTTP/2 is slower** | High packet loss (>2%): 1 lost TCP packet stalls *all* 100 HTTP/2 streams | Best for low-loss, high-concurrency microservice fan-out (gRPC/REST) |

### 6.4 `aiohttp.TCPConnector` DNS Cache & `ClientSession` Lifecycle

`aiohttp` is built directly on `asyncio` `Protocol`/`Transport` (no `httpcore` abstraction):
- **`TCPConnector(limit=100, limit_per_host=0, ttl_dns_cache=300)`**:
  - `limit=100`: Global max simultaneous open connections across all hosts.
  - `limit_per_host=0`: Unlimited per host by default (dangerous against fragile internal services—always cap `limit_per_host=20`–`50`!).
  - `ttl_dns_cache=300`: Built-in async DNS cache (300 seconds). Setting `ttl_dns_cache=None` caches DNS forever (breaks blue-green / AWS ALB IP rotations!).
- **`keepalive_timeout=15`**: Idle sockets are closed after 15s (lower than AWS ALB's 60s idle timeout, preventing half-closed `ServerDisconnectedError` races).

### 6.5 Streaming Backpressure (`aiter_bytes` vs `resp.read()`)

Calling `await resp.read()` or `resp.content` buffers the *entire* HTTP response body in RAM before returning. For a 2 GB ML checkpoint or NDJSON export, that OOMs the container.
- Using `async with client.stream("GET", url) as r: async for chunk in r.aiter_bytes(65536):` reads only 64 KB at a time. When your downstream disk/S3 writer is slower than the network, `asyncio` pauses reading from the OS socket, causing the OS TCP receive window (`SO_RCVBUF`) to fill and naturally throttle the remote sender via TCP flow control (**backpressure**).

---

## 🚨 7. Production War Room: 5 Real-World HTTP Client RCAs

### Incident 1: Ephemeral Port Exhaustion (`Cannot assign requested address`) Under 400 RPS
- **Symptom**: Payment webhook workers began failing with `OSError: [Errno 99] Cannot assign requested address` after 45 seconds of peak traffic.
- **Root Cause**: A helper function instantiated `async with httpx.AsyncClient() as client:` *inside* the per-webhook handler instead of reusing a singleton `AsyncClient` across the worker's lifespan. Every webhook opened a new TCP+TLS socket and closed it, leaving 28,000+ sockets stuck in `TIME_WAIT`.
- **Forensics**: `ss -tan state time-wait | wc -l` showed 28,200 sockets; `net.ipv4.ip_local_port_range` was `32768 60999`.
- **Permanent Fix**: Initialize a single `httpx.AsyncClient` in FastAPI `lifespan` (or worker startup) with `limits=httpx.Limits(max_connections=100, max_keepalive_connections=50)` and close it cleanly on shutdown.

### Incident 2: `requests` Hung Forever (`ThreadPool` Starvation) on Unresponsive Upstream
- **Symptom**: All 32 Gunicorn sync workers froze simultaneously; `/health` stopped responding even though CPU was 0%.
- **Root Cause**: `session.get(url)` was called **without** a `timeout=` argument! In `requests` (and `urllib3`), `timeout=None` is the default, meaning `socket.recv()` waits *indefinitely* when a remote server accepts the TCP connection and never sends bytes (or silently drops packets behind a firewall).
- **Forensics**: `py-spy dump` showed all 32 worker threads blocked inside `ssl.SSLSocket.read` / `urllib3.response.HTTPResponse.read`.
- **Permanent Fix**: Always pass a tuple timeout `timeout=(3.05, 10.0)` (connect, read) or enforce it via a `Session` wrapper / `httpx.Timeout(10.0, connect=3.0)`.

### Incident 3: `aiohttp` Sent Traffic to Decommissioned AWS ALB IPs After Blue/Green Deploy
- **Symptom**: 15 minutes after an AWS ALB scaled and rotated IPs, 30% of `aiohttp` requests failed with `ClientConnectorError: Connection refused`.
- **Root Cause**: A developer set `TCPConnector(ttl_dns_cache=None)` thinking "cache DNS forever for maximum speed." `aiohttp` never re-resolved the ALB hostname when AWS rotated its ENI IPs.
- **Forensics**: `dig +short api.internal` returned new `10.0.4.*` IPs while `ss -tn` showed `aiohttp` still attempting `10.0.1.99`.
- **Permanent Fix**: Set `ttl_dns_cache=60` (or `30`) on `TCPConnector`, matching or shorter than the upstream DNS TTL.

### Incident 4: `httpx` HTTP/2 `RemoteProtocolError` / `ConnectionTerminated` on Idle Pool Reuse
- **Symptom**: Intermittent `httpx.RemoteProtocolError: <ConnectionTerminated error_code:0>` on the first request after 60 seconds of low traffic.
- **Root Cause**: Upstream Envoy/ALB closed idle HTTP/2 connections at 60s by sending a `GOAWAY` frame, while `httpx` kept the connection in its pool (`keepalive_expiry=5.0` was overridden to `300.0`). A request raced with the `GOAWAY` frame.
- **Forensics**: Wireshark / `httpcore` trace logs showed `GOAWAY` arriving 2 ms after `HEADERS` was written.
- **Permanent Fix**: Keep `keepalive_expiry` shorter than upstream idle timeout (e.g., `keepalive_expiry=30.0` for 60s ALB) and wrap **idempotent** (`GET`/`HEAD`/`PUT`) requests with a 1-retry guard on `httpx.RemoteProtocolError`.

### Incident 5: Event Loop Frozen by `SSLContext.load_default_certs()` Inside `async def`
- **Symptom**: P99 latency in an `asyncio` gateway spiked by 120 ms whenever a new tenant client was constructed dynamically.
- **Root Cause**: Constructing `httpx.AsyncClient()` or `ssl.create_default_context()` inside an `async def` handler synchronously reads and parses the OS CA bundle (`/etc/ssl/certs/ca-certificates.crt`, ~200 KB) on the event loop thread, blocking all concurrent coroutines.
- **Forensics**: `asyncio` debug mode (`PYTHONASYNCIODEBUG=1`) logged `Executing <Task ...> took 0.118 seconds`.
- **Permanent Fix**: Pre-build a single `ssl.SSLContext` once at startup (`verify=ctx`) and share it across clients, or reuse a single `AsyncClient`.

---

## 🛠️ 8. 16 Technical Deep-Dive Scenarios (Heavily Commented Code)

### Scenario 1: `requests.Session` with High-Concurrency `HTTPAdapter` Pool & Automatic Retries

```python
import requests
from requests.adapters import HTTPAdapter
from urllib3.util.retry import Retry


def build_production_requests_session(
    pool_connections: int = 32,
    pool_maxsize: int = 64,
) -> requests.Session:
    """Configure a thread-safe(ish) Session with a 64-socket keep-alive pool,
    urllib3 Retry with exponential backoff + Respect Retry-After header,
    and a mandatory default timeout wrapper.
    """
    session = requests.Session()
    retry_strategy = Retry(
        total=3,
        connect=2,
        read=2,
        status=3,
        status_forcelist=[429, 500, 502, 503, 504],
        allowed_methods=frozenset(["HEAD", "GET", "PUT", "DELETE", "OPTIONS"]),
        backoff_factor=0.3,        # 0.3s, 0.6s, 1.2s
        respect_retry_after_header=True,
    )
    adapter = HTTPAdapter(
        pool_connections=pool_connections,
        pool_maxsize=pool_maxsize,
        max_retries=retry_strategy,
    )
    session.mount("https://", adapter)
    session.mount("http://", adapter)
    session.headers.update({"User-Agent": "order-svc/2.1"})
    return session
```

### Scenario 2: Enforcing Mandatory Timeouts on `requests.Session` (Preventing `timeout=None` Hangs)

```python
import requests


class TimeoutSession(requests.Session):
    """Subclass requests.Session so forgetting `timeout=` is impossible."""

    def __init__(self, default_timeout: tuple[float, float] = (3.05, 10.0)) -> None:
        super().__init__()
        self.default_timeout = default_timeout

    def request(self, method: str, url: str, **kwargs):  # type: ignore[override]
        kwargs.setdefault("timeout", self.default_timeout)
        return super().request(method, url, **kwargs)
```

### Scenario 3: `httpx.AsyncClient` with HTTP/2 Multiplexing, Granular `Timeout` & `Limits`

```python
import httpx


def create_h2_client(base_url: str, ca_bundle_path: str | None = None) -> httpx.AsyncClient:
    """Create a production HTTP/2-enabled AsyncClient with strict 4-phase timeouts
    and bounded connection pool limits.
    """
    timeout = httpx.Timeout(
        connect=2.5,   # TCP + TLS handshake budget
        read=10.0,     # Max gap between received response bytes
        write=5.0,     # Max gap between sent request bytes
        pool=3.0,      # Max wait for a free connection from pool
    )
    limits = httpx.Limits(
        max_connections=100,
        max_keepalive_connections=40,
        keepalive_expiry=30.0,  # Below typical 60s LB idle timeout
    )
    return httpx.AsyncClient(
        base_url=base_url,
        http2=True,
        timeout=timeout,
        limits=limits,
        verify=ca_bundle_path if ca_bundle_path else True,
        follow_redirects=False,  # Explicit redirect handling prevents SSRF!
    )
```

### Scenario 4: `httpx` Event Hooks for Automatic Request Timing & Trace-ID Injection

```python
import time
import uuid
import httpx


async def inject_trace_id(request: httpx.Request) -> None:
    request.headers.setdefault("X-Request-ID", str(uuid.uuid4()))
    request.extensions["start_ns"] = time.perf_counter_ns()


async def log_response_timing(response: httpx.Response) -> None:
    start_ns = response.request.extensions.get("start_ns", 0)
    elapsed_ms = (time.perf_counter_ns() - start_ns) / 1_000_000 if start_ns else 0.0
    # In prod, emit structured log or Prometheus histogram here
    response.headers["X-Client-Elapsed-Ms"] = f"{elapsed_ms:.2f}"


def build_instrumented_client() -> httpx.AsyncClient:
    return httpx.AsyncClient(
        event_hooks={
            "request": [inject_trace_id],
            "response": [log_response_timing],
        }
    )
```

### Scenario 5: Custom `httpx.AsyncBaseTransport` for Transparent OAuth2 Token Refresh

```python
import asyncio
import httpx


class BearerAuthTransport(httpx.AsyncBaseTransport):
    """Wrap an underlying transport to attach Bearer tokens and transparently
    refresh once on HTTP 401 without duplicating retry logic in callers.
    """

    def __init__(self, inner: httpx.AsyncBaseTransport) -> None:
        self._inner = inner
        self._token = "initial-token"
        self._lock = asyncio.Lock()

    async def _refresh_token(self) -> str:
        async with self._lock:
            # Double-checked locking prevents thundering herd of 50 refreshes
            self._token = "refreshed-token"
            return self._token

    async def handle_async_request(self, request: httpx.Request) -> httpx.Response:
        request.headers["Authorization"] = f"Bearer {self._token}"
        response = await self._inner.handle_async_request(request)
        if response.status_code == 401:
            await response.aclose()
            new_tok = await self._refresh_token()
            request.headers["Authorization"] = f"Bearer {new_tok}"
            response = await self._inner.handle_async_request(request)
        return response
```

### Scenario 6: `aiohttp.TCPConnector` with Bounded Per-Host Pool & DNS TTL

```python
import ssl
import aiohttp


def create_aiohttp_session(ssl_ctx: ssl.SSLContext | None = None) -> aiohttp.ClientSession:
    """Build an aiohttp ClientSession with safe DNS TTL, per-host cap,
    and 30s total timeout.
    """
    connector = aiohttp.TCPConnector(
        limit=100,              # Total concurrent sockets
        limit_per_host=25,      # Protect individual downstream services
        ttl_dns_cache=60,       # Re-resolve DNS every 60s for ALB IP rotation
        enable_cleanup_closed=True,
        ssl=ssl_ctx if ssl_ctx is not None else True,
    )
    timeout = aiohttp.ClientTimeout(total=30.0, connect=3.0, sock_read=10.0)
    return aiohttp.ClientSession(connector=connector, timeout=timeout)
```

### Scenario 7: Streaming Large File Download with Backpressure & Incremental SHA-256

```python
import hashlib
from pathlib import Path
import httpx


async def download_and_verify_sha256(
    client: httpx.AsyncClient,
    url: str,
    dest: Path,
    expected_sha256: str,
) -> int:
    """Stream a multi-GB artifact in 64 KB chunks with constant O(1) RAM usage
    and verify its SHA-256 digest before renaming into place.
    """
    hasher = hashlib.sha256()
    total_bytes = 0
    tmp_path = dest.with_suffix(".part")

    async with client.stream("GET", url) as resp:
        resp.raise_for_status()
        with tmp_path.open("wb") as f:
            async for chunk in resp.aiter_bytes(chunk_size=65_536):
                f.write(chunk)
                hasher.update(chunk)
                total_bytes += len(chunk)

    digest = hasher.hexdigest()
    if digest != expected_sha256:
        tmp_path.unlink(missing_ok=True)
        raise ValueError(f"Checksum mismatch: got {digest}, expected {expected_sha256}")

    tmp_path.replace(dest)
    return total_bytes
```

### Scenario 8: Hedged Requests (`asyncio.wait(..., FIRST_COMPLETED)`) for Tail-Latency Reduction

```python
import asyncio
import httpx


async def hedged_get(
    client: httpx.AsyncClient,
    url: str,
    hedge_delay_sec: float = 0.08,
) -> httpx.Response:
    """Send a secondary hedged GET if the primary hasn't responded within 80ms,
    return whichever completes first, and cancel the slower loser cleanly.
    ONLY use on strictly idempotent GET/HEAD endpoints!
    """
    primary = asyncio.create_task(client.get(url))
    done, _ = await asyncio.wait({primary}, timeout=hedge_delay_sec)
    if done:
        return primary.result()

    secondary = asyncio.create_task(client.get(url))
    done, pending = await asyncio.wait({primary, secondary}, return_when=asyncio.FIRST_COMPLETED)
    for task in pending:
        task.cancel()
    winner = next(iter(done))
    return winner.result()
```

### Scenario 9: `aiohttp` Multipart Streaming Upload (Zero-RAM-Copy File Upload)

```python
from pathlib import Path
import aiohttp


async def stream_multipart_upload(
    session: aiohttp.ClientSession,
    upload_url: str,
    file_path: Path,
) -> int:
    """Upload a large file via aiohttp FormData without loading the file into RAM."""
    data = aiohttp.FormData()
    with file_path.open("rb") as f:
        data.add_field("file", f, filename=file_path.name, content_type="application/octet-stream")
        async with session.post(upload_url, data=data) as resp:
            resp.raise_for_status()
            return resp.status
```

### Scenario 10: Token-Bucket Rate Limiter for Polite Third-Party API Crawling

```python
import asyncio
import time


class AsyncTokenBucket:
    """Smooth rate limiter (e.g., 10 req/s with burst=5) safe for asyncio tasks."""

    def __init__(self, rate_per_sec: float, capacity: int) -> None:
        self.rate = rate_per_sec
        self.capacity = float(capacity)
        self.tokens = float(capacity)
        self.updated_at = time.monotonic()
        self._lock = asyncio.Lock()

    async def acquire(self) -> None:
        async with self._lock:
            while True:
                now = time.monotonic()
                elapsed = now - self.updated_at
                self.tokens = min(self.capacity, self.tokens + elapsed * self.rate)
                self.updated_at = now
                if self.tokens >= 1.0:
                    self.tokens -= 1.0
                    return
                wait_sec = (1.0 - self.tokens) / self.rate
                await asyncio.sleep(wait_sec)
```

### Scenario 11: SSRF Protection Guard (Blocking Private/Loopback IPs Before Request)

```python
import ipaddress
import socket
from urllib.parse import urlparse


def assert_public_https_url(url: str) -> str:
    """Resolve hostname and block RFC1918, loopback, and link-local (169.254.x.x)
    IPs before passing a user-supplied webhook URL to requests/httpx.
    """
    parsed = urlparse(url)
    if parsed.scheme != "https" or not parsed.hostname:
        raise ValueError("Only HTTPS URLs with a valid hostname are allowed")

    infos = socket.getaddrinfo(parsed.hostname, parsed.port or 443, type=socket.SOCK_STREAM)
    for _, _, _, _, sockaddr in infos:
        ip = ipaddress.ip_address(sockaddr[0])
        if ip.is_private or ip.is_loopback or ip.is_link_local or ip.is_multicast or ip.is_reserved:
            raise ValueError(f"Blocked non-public IP resolution: {ip}")
    return url
```

### Scenario 12: `httpx.MockTransport` for Deterministic Unit Testing (Zero Network I/O)

```python
import httpx


def build_mocked_async_client() -> httpx.AsyncClient:
    """Test retry/error handling deterministically using httpx.MockTransport."""
    attempts = {"count": 0}

    def handler(request: httpx.Request) -> httpx.Response:
        attempts["count"] += 1
        if request.url.path == "/v1/flaky" and attempts["count"] == 1:
            return httpx.Response(503, json={"error": "overloaded"}, headers={"Retry-After": "0"})
        return httpx.Response(200, json={"ok": True, "attempt": attempts["count"]})

    return httpx.AsyncClient(transport=httpx.MockTransport(handler), base_url="https://api.test")
```

### Scenario 13: Parsing `Retry-After` Header (Both Integer Seconds & HTTP-Date Formats)

```python
from datetime import datetime, timezone
from email.utils import parsedate_to_datetime


def parse_retry_after_seconds(header_val: str | None, default: float = 1.0, max_wait: float = 30.0) -> float:
    """Parse RFC 9110 Retry-After: either delay-seconds ('5') or HTTP-date."""
    if not header_val:
        return default
    raw = header_val.strip()
    if raw.isdigit():
        return min(float(raw), max_wait)
    try:
        target_dt = parsedate_to_datetime(raw)
        if target_dt.tzinfo is None:
            target_dt = target_dt.replace(tzinfo=timezone.utc)
        delta = (target_dt - datetime.now(timezone.utc)).total_seconds()
        return min(max(delta, 0.0), max_wait)
    except (TypeError, ValueError):
        return default
```

### Scenario 14: `aiohttp` TraceConfig Observability (DNS, Connect, TTFB Timings)

```python
import time
from types import SimpleNamespace
import aiohttp


def build_aiohttp_trace_config() -> aiohttp.TraceConfig:
    """Attach lifecycle hooks to measure DNS, TCP+TLS connect, and TTFB per request."""
    trace = aiohttp.TraceConfig()

    async def on_start(session, ctx: SimpleNamespace, params) -> None:
        ctx.t0 = time.perf_counter()

    async def on_dns_end(session, ctx: SimpleNamespace, params) -> None:
        ctx.dns_ms = (time.perf_counter() - ctx.t0) * 1000

    async def on_headers_received(session, ctx: SimpleNamespace, params) -> None:
        ctx.ttfb_ms = (time.perf_counter() - ctx.t0) * 1000

    trace.on_request_start.append(on_start)
    trace.on_dns_resolvehost_end.append(on_dns_end)
    trace.on_response_headers_received.append(on_headers_received)
    return trace
```

### Scenario 15: Mutual TLS (mTLS) Client Certificates in `httpx` & `aiohttp`

```python
import ssl
import httpx


def create_mtls_httpx_client(cert_pem: str, key_pem: str, ca_pem: str) -> httpx.AsyncClient:
    """Configure mTLS once at startup so CA + client certs are not reloaded per call."""
    ctx = ssl.create_default_context(cafile=ca_pem)
    ctx.load_cert_chain(certfile=cert_pem, keyfile=key_pem)
    ctx.minimum_version = ssl.TLSVersion.TLSv1_2
    return httpx.AsyncClient(verify=ctx, http2=True, timeout=httpx.Timeout(10.0, connect=3.0))
```

### Scenario 16: Bounded `asyncio.TaskGroup` Fan-Out with `Semaphore` & Partial Failure Isolation

```python
import asyncio
import httpx


async def fetch_batch_isolated(
    client: httpx.AsyncClient,
    urls: list[str],
    max_concurrency: int = 16,
) -> list[dict]:
    """Use asyncio.Semaphore + TaskGroup (Python 3.11+) while isolating per-URL
    HTTP errors so one 500 does not cancel the other 99 fetches.
    """
    sem = asyncio.Semaphore(max_concurrency)
    results: list[dict] = [{} for _ in urls]

    async def fetch_one(idx: int, url: str) -> None:
        async with sem:
            try:
                r = await client.get(url)
                r.raise_for_status()
                results[idx] = {"url": url, "status": r.status_code, "bytes": len(r.content)}
            except httpx.HTTPError as exc:
                results[idx] = {"url": url, "error": type(exc).__name__, "detail": str(exc)}

    async with asyncio.TaskGroup() as tg:
        for i, u in enumerate(urls):
            tg.create_task(fetch_one(i, u))
    return results
```

---

## 📊 9. Complete HTTP Client Reference Tables

### 9.1 `requests` vs `httpx` vs `aiohttp` Architecture Matrix

| Feature | `requests` (2.x) | `httpx` (0.27+) | `aiohttp` (3.9+) |
| :--- | :--- | :--- | :--- |
| **Underlying Engine** | `urllib3` (`http.client`) | `httpcore` (`h11` / `h2`) | Custom `asyncio` Cython/Python parser |
| **Sync + Async Unified API** | Sync only | **Yes** (`Client` + `AsyncClient`) | Async only |
| **HTTP/2 Support** | No | **Yes** (`http2=True` + `h2`) | No (HTTP/1.x only) |
| **Built-in WebSockets** | No | No (use `websockets` / `httpx-ws`) | **Yes** (`ws_connect` + server) |
| **Default Timeout** | `None` (Infinite! Dangerous!) | `5.0s` | `300s` (5 min!) |
| **ASGI/WSGI In-Process Testing** | No (`responses` / `betamax`) | **Yes** (`ASGITransport` / `WSGITransport`) | `aiohttp.test_utils` |
| **Peak Async Throughput** | N/A | Very Good | **Highest** (lowest per-request Python overhead) |

### 9.2 Timeout & Retry Policy Matrix

| Endpoint Type | Connect Timeout | Read Timeout | Retries? | Backoff |
| :--- | :--- | :--- | :--- | :--- |
| Internal `GET` / `HEAD` | `1.0–2.0s` | `3.0–5.0s` | Yes (3x on `429,502,503,504`, `ConnectTimeout`) | Exponential + full jitter |
| External `POST` (Payment/Write) | `3.0s` | `15.0–30.0s` | **Only with `Idempotency-Key`** | Exponential + jitter |
| LLM Streaming (`SSE`) | `3.0s` | `30.0–60.0s` (inter-token gap) | Only before first byte | N/A |
| Bulk File Download | `3.0s` | `15.0s` (per chunk) | Range resume (`Range: bytes=...`) | Linear/Exponential |

---

## ⚙️ 10. Deep Protocol Internals: TLS Resumption, HPACK, Proxy Tunneling & Socket Tuning

### 10.1 TLS 1.3 Session Resumption (Tickets / PSK)

On a full TLS 1.3 handshake, the client and server exchange `KeyShare` and certificate chains (1-RTT + signature verification CPU). When reusing a `requests.Session`, `httpx.Client`, or `aiohttp.ClientSession`, **keep-alive** avoids new TLS handshakes altogether. When a connection *must* be reopened (e.g., after idle expiry), OpenSSL's session cache inside a shared `ssl.SSLContext` reuses TLS session tickets (PSK), cutting CPU overhead by ~70%—**only if you reuse the same `SSLContext` instance**.

### 10.2 HTTP/2 HPACK Dynamic Table & Max Concurrent Streams

In HTTP/2 (`httpx.AsyncClient(http2=True)`):
- Both client and server maintain synchronized **HPACK dynamic tables** (default 4,096 bytes) mapping repeated headers (`Authorization: Bearer ...`, `User-Agent`, `X-Tenant-ID`) to 1-byte integer indices.
- Servers advertise `SETTINGS_MAX_CONCURRENT_STREAMS` (typically 100 or 128). If your `asyncio.gather()` fires 500 concurrent requests over 1 HTTP/2 connection, `httpcore` queues streams 101–500 or opens a second connection depending on pool limits.

### 10.3 `trust_env=True` Proxy & `.netrc` Gotcha

Both `requests` and `httpx` default to `trust_env=True`, meaning they silently read `HTTP_PROXY`, `HTTPS_PROXY`, `NO_PROXY`, and `~/.netrc` from the environment!
- **Pitfall**: In corporate or Kubernetes environments with `HTTPS_PROXY` set, internal health checks or mock tests may accidentally route through the proxy and fail, or `requests` may send `~/.netrc` credentials to a third-party redirect target.
- **Fix**: Set `trust_env=False` on internal service-to-service clients unless proxy routing is explicitly required.

### 10.4 Connection Pool Sizing Formula for Sync vs Async

- **Sync (`requests.Session` in Gunicorn `gthread` or `ThreadPoolExecutor`)**: Set `pool_maxsize >= max_worker_threads` (plus 20% headroom). If `threads=32` and `pool_maxsize=10`, 22 threads thrash connections.
- **Async (`httpx.AsyncClient` / `aiohttp.ClientSession`)**: You only have 1 thread! Size `max_connections` to protect the *downstream* service (e.g., `50`–`100`), and pair with an `asyncio.Semaphore` if you need per-endpoint fairness.

---

## 🛠️ 11. Additional Deep-Dive Scenarios (17–30)

### Scenario 17: Disabling `trust_env` & `.netrc` Credential Leakage in Internal Clients

```python
import httpx


def create_isolated_internal_client(base_url: str) -> httpx.AsyncClient:
    """Ignore OS HTTP_PROXY / HTTPS_PROXY / ~/.netrc to prevent accidental
    proxy routing or credential leakage on internal VPC calls.
    """
    return httpx.AsyncClient(
        base_url=base_url,
        trust_env=False,
        follow_redirects=False,
        timeout=httpx.Timeout(5.0, connect=1.5),
    )
```

### Scenario 18: Server-Sent Events (SSE) Async Client Parser (`httpx` Streaming)

```python
import json
from typing import AsyncIterator
import httpx


async def iter_sse_events(client: httpx.AsyncClient, url: str) -> AsyncIterator[dict]:
    """Parse an HTTP text/event-stream (SSE) response incrementally without
    buffering the whole stream, handling multi-line data and [DONE] sentinels.
    """
    async with client.stream("GET", url, headers={"Accept": "text/event-stream"}) as resp:
        resp.raise_for_status()
        event_name = "message"
        data_lines: list[str] = []

        async for line in resp.aiter_lines():
            if line == "":
                if data_lines:
                    raw_data = "\n".join(data_lines)
                    if raw_data == "[DONE]":
                        return
                    yield {"event": event_name, "data": json.loads(raw_data)}
                    event_name = "message"
                    data_lines.clear()
            elif line.startswith("event:"):
                event_name = line[6:].strip()
            elif line.startswith("data:"):
                data_lines.append(line[5:].lstrip())
```

### Scenario 19: `requests` Streaming NDJSON with `iter_lines(decode_unicode=True)`

```python
import json
from typing import Iterator
import requests


def iter_ndjson_sync(session: requests.Session, url: str) -> Iterator[dict]:
    """Stream newline-delimited JSON synchronously without loading the body into RAM."""
    with session.get(url, stream=True, timeout=(3.0, 30.0)) as resp:
        resp.raise_for_status()
        for line in resp.iter_lines(chunk_size=16_384, decode_unicode=True):
            if line:
                yield json.loads(line)
```

### Scenario 20: Safe Redirect Validation (Preventing `Authorization` Header Leaks)

```python
import httpx


async def get_with_safe_redirects(client: httpx.AsyncClient, url: str, allowed_host: str) -> httpx.Response:
    """Manually follow up to 3 redirects while stripping Authorization if the
    redirect target leaves the trusted host.
    """
    current_url = url
    for _ in range(3):
        resp = await client.get(current_url, follow_redirects=False)
        if resp.status_code not in {301, 302, 303, 307, 308}:
            return resp
        location = resp.headers.get("Location")
        if not location:
            return resp
        next_url = resp.url.join(location)
        if next_url.host != allowed_host:
            raise ValueError(f"Blocked cross-origin redirect to {next_url.host}")
        current_url = str(next_url)
    raise httpx.TooManyRedirects("Exceeded 3 safe redirects")
```

### Scenario 21: `aiohttp` WebSocket Client with Heartbeat, Reconnect & Exponential Backoff

```python
import asyncio
import aiohttp


async def consume_ws_with_reconnect(
    session: aiohttp.ClientSession,
    ws_url: str,
    stop_event: asyncio.Event,
) -> list[str]:
    """Maintain a resilient WebSocket connection with ping/pong heartbeats
    and jittered reconnects until stop_event is set.
    """
    received: list[str] = []
    attempt = 0

    while not stop_event.is_set():
        try:
            async with session.ws_connect(ws_url, heartbeat=15.0) as ws:
                attempt = 0
                async for msg in ws:
                    if msg.type == aiohttp.WSMsgType.TEXT:
                        received.append(msg.data)
                    elif msg.type in {aiohttp.WSMsgType.CLOSED, aiohttp.WSMsgType.ERROR}:
                        break
        except aiohttp.ClientError:
            attempt += 1
            backoff = min(2.0**attempt, 16.0)
            await asyncio.sleep(backoff)
    return received
```

### Scenario 22: `httpx` Sync Client Inside `ThreadPoolExecutor` (Shared Pool Sizing)

```python
from concurrent.futures import ThreadPoolExecutor
import httpx


def fetch_all_sync_pooled(urls: list[str], workers: int = 16) -> list[int]:
    """When using sync httpx.Client across threads, match max_connections and
    max_keepalive_connections to the thread pool size.
    """
    limits = httpx.Limits(max_connections=workers + 4, max_keepalive_connections=workers)
    with httpx.Client(limits=limits, timeout=httpx.Timeout(5.0, connect=2.0)) as client:
        with ThreadPoolExecutor(max_workers=workers) as pool:
            return list(pool.map(lambda u: client.get(u).status_code, urls))
```

### Scenario 23: Idempotency-Key Injection for Safe `POST` Retries

```python
import uuid
import httpx


async def post_idempotent_with_retry(
    client: httpx.AsyncClient,
    url: str,
    payload: dict,
    max_attempts: int = 3,
) -> httpx.Response:
    """Generate a single Idempotency-Key ONCE before the retry loop so
    network timeouts never create duplicate charges on retry.
    """
    idempotency_key = str(uuid.uuid4())
    headers = {"Idempotency-Key": idempotency_key}

    for attempt in range(1, max_attempts + 1):
        try:
            resp = await client.post(url, json=payload, headers=headers)
            if resp.status_code in {429, 502, 503, 504} and attempt < max_attempts:
                continue
            resp.raise_for_status()
            return resp
        except (httpx.ConnectTimeout, httpx.ReadTimeout, httpx.RemoteProtocolError):
            if attempt == max_attempts:
                raise
    raise RuntimeError("Unreachable")
```

### Scenario 24: `aiohttp` Memory-Safe Chunked Response Cap (Preventing Zip-Bomb / Huge Payloads)

```python
import aiohttp


async def read_bounded_bytes(resp: aiohttp.ClientResponse, max_bytes: int = 5 * 1024 * 1024) -> bytes:
    """Read an HTTP response incrementally and abort immediately if the body
    exceeds max_bytes (protects workers from unbounded Content-Length attacks).
    """
    content_len = resp.headers.get("Content-Length")
    if content_len and int(content_len) > max_bytes:
        raise ValueError(f"Content-Length {content_len} exceeds cap {max_bytes}")

    chunks: list[bytes] = []
    total = 0
    async for chunk in resp.content.iter_chunked(65_536):
        total += len(chunk)
        if total > max_bytes:
            raise ValueError(f"Streamed body exceeded cap {max_bytes}")
        chunks.append(chunk)
    return b"".join(chunks)
```

### Scenario 25: `httpx` Proxy Routing (`proxy=` vs `mounts=` Per-Scheme Routing)

```python
import httpx


def create_routed_client(corp_proxy: str) -> httpx.AsyncClient:
    """Route external HTTPS traffic through a corporate proxy while sending
    internal .local traffic directly without a proxy.
    """
    mounts = {
        "https://": httpx.AsyncHTTPTransport(proxy=corp_proxy),
        "http://": httpx.AsyncHTTPTransport(proxy=corp_proxy),
        "all://*.internal.local": httpx.AsyncHTTPTransport(),  # Direct bypass
    }
    return httpx.AsyncClient(mounts=mounts, timeout=10.0)
```

### Scenario 26: `requests` + `orjson` Zero-Copy Fast JSON Serialization

```python
import orjson
import requests


def post_fast_json(session: requests.Session, url: str, data: dict) -> requests.Response:
    """Serialize large payloads with orjson (Rust, ~10x faster than stdlib json)
    and pass raw bytes directly to requests.post(data=...).
    """
    body = orjson.dumps(data)
    return session.post(
        url,
        data=body,
        headers={"Content-Type": "application/json"},
        timeout=(2.0, 10.0),
    )
```

### Scenario 27: `aiohttp` Custom `Resolver` / Static Host Override (Testing & Service Mesh)

```python
from aiohttp.abc import AbstractResolver
import aiohttp
import socket


class StaticMapResolver(AbstractResolver):
    """Pin specific hostnames to known IPs in-process without editing /etc/hosts."""

    def __init__(self, mapping: dict[str, str]) -> None:
        self._mapping = mapping

    async def resolve(self, host: str, port: int = 0, family: int = socket.AF_INET):
        ip = self._mapping.get(host, host)
        return [
            {
                "hostname": host,
                "host": ip,
                "port": port,
                "family": family,
                "proto": 0,
                "flags": socket.AI_NUMERICHOST,
            }
        ]

    async def close(self) -> None:
        pass
```

### Scenario 28: `httpx` Cookie Jar Isolation (Preventing Cross-Tenant Cookie Leakage)

```python
import httpx


async def stateless_fetch(client: httpx.AsyncClient, url: str) -> httpx.Response:
    """Clear cookies or avoid persistent Cookies on shared multi-tenant clients
    so Set-Cookie from Tenant A never leaks into Tenant B's requests!
    """
    client.cookies.clear()
    return await client.get(url)
```

### Scenario 29: `asyncio.as_completed` Progressive Streaming Results (Low Memory)

```python
import asyncio
import httpx


async def process_urls_as_completed(client: httpx.AsyncClient, urls: list[str]) -> list[tuple[str, int]]:
    """Process each HTTP response as soon as it arrives instead of waiting for
    the slowest tail request in asyncio.gather().
    """
    async def fetch(u: str) -> tuple[str, int]:
        r = await client.get(u)
        return u, r.status_code

    tasks = [asyncio.create_task(fetch(u)) for u in urls]
    results: list[tuple[str, int]] = []
    for coro in asyncio.as_completed(tasks):
        results.append(await coro)
    return results
```

### Scenario 30: `requests` Hooks for Automatic `raise_for_status()` & Latency Logging

```python
import requests


def build_strict_session() -> requests.Session:
    """Attach a response hook that raises HTTPError on 4xx/5xx automatically."""
    session = requests.Session()

    def raise_on_error(resp: requests.Response, *args, **kwargs) -> None:
        resp.raise_for_status()

    session.hooks["response"].append(raise_on_error)
    return session
```

---

## 🛡️ 12. Resilience Engineering: Jittered Backoff, Request Signing, Testing Transports & Exception Hierarchies

### 12.1 Why "Full Jitter" Beats Naive Exponential Backoff

If 1,000 clients all hit a downstream service at `t=0`, fail with `503`, and sleep `1s`, `2s`, `4s` without randomness, they synchronize into **thundering herds** at `t=1s`, `t=3s`, and `t=7s`.
- **Full Jitter Formula**:
  $$\text{sleep} = \text{random.uniform}\left(0, \min(\text{cap}, \text{base} \times 2^{\text{attempt}})\right)$$
  Full jitter spreads retry waves uniformly across the window, cutting downstream recovery time by 50–80%.

### 12.2 Retryable vs. Non-Retryable Failures

Never blindly retry every `HTTPError`:
- **Retryable**: `ConnectTimeout`, `ReadTimeout` (if idempotent), `RemoteProtocolError` (half-closed keep-alive), HTTP `429` (honor `Retry-After`), `502`, `503`, `504`.
- **Non-Retryable**: HTTP `400`, `401`, `403`, `404`, `422` (client/schema bugs), `SSLCertVerificationError` (cert mismatch/MITM). Retrying a `400` or `422` just wastes quota and latency.

---

## 🛠️ 13. Additional Deep-Dive Scenarios (31–44)

### Scenario 31: AWS-Style Full-Jitter Exponential Backoff Helper

```python
import asyncio
import random
from typing import Awaitable, Callable, TypeVar
import httpx

T = TypeVar("T")


async def retry_with_full_jitter(
    op: Callable[[], Awaitable[T]],
    max_attempts: int = 4,
    base_sec: float = 0.2,
    cap_sec: float = 8.0,
) -> T:
    """Retry transient network/5xx errors using AWS-recommended Full Jitter."""
    for attempt in range(max_attempts):
        try:
            return await op()
        except (httpx.ConnectTimeout, httpx.ReadTimeout, httpx.RemoteProtocolError):
            if attempt == max_attempts - 1:
                raise
        except httpx.HTTPStatusError as exc:
            if exc.response.status_code not in {429, 502, 503, 504} or attempt == max_attempts - 1:
                raise
        sleep_sec = random.uniform(0.0, min(cap_sec, base_sec * (2**attempt)))
        await asyncio.sleep(sleep_sec)
    raise RuntimeError("Unreachable")
```

### Scenario 32: `requests.PreparedRequest` HMAC-SHA256 Canonical Request Signing

```python
import hashlib
import hmac
import time
import requests


def send_hmac_signed_post(
    session: requests.Session,
    url: str,
    json_bytes: bytes,
    secret: bytes,
) -> requests.Response:
    """Sign the exact serialized bytes that will be sent on the wire using
    PreparedRequest so whitespace/encoding never invalidates the HMAC!
    """
    req = requests.Request(
        "POST",
        url,
        data=json_bytes,
        headers={"Content-Type": "application/json"},
    )
    prepared = session.prepare_request(req)
    ts = str(int(time.time()))
    body_bytes = prepared.body if isinstance(prepared.body, bytes) else (prepared.body or "").encode()
    sig = hmac.new(secret, ts.encode() + b"." + body_bytes, hashlib.sha256).hexdigest()

    prepared.headers["X-Timestamp"] = ts
    prepared.headers["X-Signature"] = sig
    return session.send(prepared, timeout=(3.0, 10.0))
```

### Scenario 33: `httpx.Auth` Custom Flow Generator (Zero-Boilerplate Refreshable Auth)

```python
from typing import Generator
import httpx


class RotatingApiKeyAuth(httpx.Auth):
    """Implement httpx.Auth.sync_auth_flow / async_auth_flow as a generator
    so httpx automatically retries once when the server returns 401.
    """

    def __init__(self, key_provider) -> None:
        self._provider = key_provider

    def auth_flow(self, request: httpx.Request) -> Generator[httpx.Request, httpx.Response, None]:
        request.headers["X-API-Key"] = self._provider.current_key()
        response = yield request
        if response.status_code == 401:
            self._provider.rotate_key()
            request.headers["X-API-Key"] = self._provider.current_key()
            yield request
```

### Scenario 34: `aiohttp` Per-Request `trace_request_ctx` Correlation Tagging

```python
import aiohttp


async def fetch_with_correlation(session: aiohttp.ClientSession, url: str, corr_id: str) -> int:
    """Pass per-request metadata to TraceConfig hooks via trace_request_ctx."""
    async with session.get(url, trace_request_ctx={"correlation_id": corr_id}) as resp:
        return resp.status
```

### Scenario 35: `httpx` In-Memory `ASGITransport` Testing Without Opening TCP Ports

```python
import httpx


async def test_asgi_app_in_memory(asgi_app) -> dict:
    """Exercise FastAPI/Starlette endpoints directly in-process via ASGITransport."""
    transport = httpx.ASGITransport(app=asgi_app)
    async with httpx.AsyncClient(transport=transport, base_url="http://testserver") as client:
        resp = await client.get("/health")
        resp.raise_for_status()
        return resp.json()
```

### Scenario 36: `aiohttp` Unix Domain Socket Client (`UnixConnector`) for Local Daemons

```python
import aiohttp


async def query_docker_daemon_unix(socket_path: str = "/var/run/docker.sock") -> dict:
    """Talk to local daemons (Docker, Nginx, Gunicorn) over Unix Domain Sockets,
    bypassing TCP/IP stack and localhost port overhead completely.
    """
    connector = aiohttp.UnixConnector(path=socket_path)
    async with aiohttp.ClientSession(connector=connector) as session:
        async with session.get("http://localhost/version") as resp:
            resp.raise_for_status()
            return await resp.json()
```

### Scenario 37: `requests` `Response.elapsed` & `Response.history` Redirect Audit

```python
import requests


def audit_redirect_chain(session: requests.Session, url: str) -> list[dict]:
    """Inspect every hop in a redirect chain and measure per-hop latency."""
    resp = session.get(url, timeout=(3.0, 10.0), allow_redirects=True)
    hops = [
        {"url": r.url, "status": r.status_code, "ms": round(r.elapsed.total_seconds() * 1000, 2)}
        for r in resp.history
    ]
    hops.append({"url": resp.url, "status": resp.status_code, "ms": round(resp.elapsed.total_seconds() * 1000, 2)})
    return hops
```

### Scenario 38: `httpx` `Limits(max_keepalive_connections=0)` for Short-Lived CLI Scripts

```python
import httpx


def one_shot_fetch(url: str) -> bytes:
    """Disable keep-alive pooling when making a single request in a CLI script
    so sockets close deterministically without lingering idle connections.
    """
    with httpx.Client(limits=httpx.Limits(max_keepalive_connections=0), timeout=5.0) as client:
        r = client.get(url)
        r.raise_for_status()
        return r.content
```

### Scenario 39: `aiohttp` Compression Handling (`Accept-Encoding: gzip, deflate, br`)

```python
import aiohttp


async def fetch_compressed_json(session: aiohttp.ClientSession, url: str) -> dict:
    """aiohttp automatically advertises gzip/deflate (and br if brotli is installed)
    and decompresses streaming chunks transparently in resp.json().
    """
    async with session.get(url, headers={"Accept-Encoding": "gzip, deflate"}) as resp:
        resp.raise_for_status()
        return await resp.json()
```

### Scenario 40: `httpx` Custom `json` Encoder (`orjson`) via Raw `content=` Bytes

```python
import httpx
import orjson


async def post_orjson_httpx(client: httpx.AsyncClient, url: str, payload: dict) -> httpx.Response:
    """Bypass stdlib json.dumps inside httpx(json=...) by encoding with orjson."""
    return await client.post(
        url,
        content=orjson.dumps(payload),
        headers={"Content-Type": "application/json"},
    )
```

### Scenario 41: `asyncio.wait_for` Hard Deadline Around Retries (SLA Budget Cap)

```python
import asyncio
import httpx


async def fetch_within_sla_budget(client: httpx.AsyncClient, url: str, sla_sec: float = 2.5) -> dict:
    """Enforce a hard end-to-end SLA deadline across all retries/redirects."""
    async with asyncio.timeout(sla_sec):
        resp = await client.get(url)
        resp.raise_for_status()
        return resp.json()
```

### Scenario 42: `requests` `urllib3` Warning Suppression ONLY for Verified Self-Signed Dev Hosts

```python
import requests


def fetch_with_pinned_internal_ca(session: requests.Session, url: str, ca_pem_path: str) -> dict:
    """NEVER use verify=False in production! Always pass the internal CA bundle path."""
    resp = session.get(url, verify=ca_pem_path, timeout=(2.0, 8.0))
    resp.raise_for_status()
    return resp.json()
```

---

### 9.3 Exception Hierarchy & Recovery Reference Table

| Library | Timeout Exceptions | Connection / Protocol Errors | HTTP 4xx/5xx Error |
| :--- | :--- | :--- | :--- |
| **`requests`** | `ConnectTimeout`, `ReadTimeout` (base: `Timeout`) | `ConnectionError`, `SSLError`, `TooManyRedirects` | `HTTPError` (via `resp.raise_for_status()`) |
| **`httpx`** | `ConnectTimeout`, `ReadTimeout`, `WriteTimeout`, `PoolTimeout` | `ConnectError`, `RemoteProtocolError`, `LocalProtocolError` | `HTTPStatusError` (via `resp.raise_for_status()`) |
| **`aiohttp`** | `asyncio.TimeoutError` / `ServerTimeoutError` | `ClientConnectorError`, `ServerDisconnectedError`, `ClientOSError` | `ClientResponseError` (via `resp.raise_for_status()`) |

### 9.4 Production HTTP Client Checklist

| Check | Why It Matters |
| :--- | :--- |
| Reuse 1 `Session` / `AsyncClient` / `ClientSession` per worker | Avoids `TIME_WAIT` port exhaustion & repeated TLS handshakes |
| Always set explicit `connect` + `read` timeouts | Prevents infinite thread/task hangs on blackholed TCP packets |
| Cap `limit_per_host` / `pool_maxsize` appropriately | Prevents both pool thrashing (too low) and downstream DoS (too high) |
| Set `keepalive_expiry` < upstream LB idle timeout | Prevents `RemoteProtocolError` / `ServerDisconnectedError` races |
| Set `ttl_dns_cache` (e.g., 30–60s) on `aiohttp.TCPConnector` | Ensures blue/green ALB IP rotations are picked up promptly |
| Stream large responses (`aiter_bytes` / `iter_chunked`) | Prevents container OOMKilled on multi-hundred-MB downloads |
| Disable `follow_redirects` + validate target IPs for user URLs | Closes SSRF & `Authorization` header leak vectors |

---

## 🧭 14. Kernel Tuning, Adaptive Concurrency (AIMD) & Advanced Patterns

### 14.1 Linux Kernel & Socket Tuning for High-Throughput HTTP Clients

When a Python service sustains 2,000+ outbound RPS, OS limits often trip before Python does:
- **`ulimit -n` (Open File Descriptors)**: Each socket consumes 1 FD. Default `1024` is far too low; set `nofile` to `65536` in container/systemd limits.
- **`net.ipv4.ip_local_port_range`**: Default `32768 60999` (~28k ports). If connecting to many distinct hosts, widen to `1024 65535`.
- **Never set `net.ipv4.tcp_tw_recycle`**: Removed in Linux 4.12 (breaks NAT). Instead, **use HTTP keep-alive** so sockets aren't closed in the first place.

### 14.2 Adaptive Concurrency (AIMD) vs Static Semaphores

A static `asyncio.Semaphore(50)` is either too slow when downstream is healthy or too aggressive when downstream degrades. **Additive Increase, Multiplicative Decrease (AIMD)** adjusts the concurrency cap dynamically:
- On success with low latency: `limit = min(max_limit, limit + 1)`
- On `429` / `503` / timeout: `limit = max(min_limit, int(limit * 0.5))`

---

### Scenario 43: AIMD Adaptive Concurrency Limiter for Async HTTP Fan-Out

```python
import asyncio


class AdaptiveConcurrencyLimiter:
    """Dynamically shrink concurrency on 429/503/timeouts and probe upward on success."""

    def __init__(self, initial: int = 10, min_limit: int = 2, max_limit: int = 64) -> None:
        self.limit = initial
        self.min_limit = min_limit
        self.max_limit = max_limit
        self._in_flight = 0
        self._cond = asyncio.Condition()

    async def acquire(self) -> None:
        async with self._cond:
            while self._in_flight >= self.limit:
                await self._cond.wait()
            self._in_flight += 1

    async def release(self, healthy: bool) -> None:
        async with self._cond:
            self._in_flight -= 1
            if healthy:
                self.limit = min(self.max_limit, self.limit + 1)
            else:
                self.limit = max(self.min_limit, max(self.min_limit, self.limit // 2))
            self._cond.notify_all()
```

### Scenario 44: `httpx.WSGITransport` for Zero-Socket Flask/Django Testing

```python
import httpx


def test_wsgi_app_sync(wsgi_app) -> int:
    """Test a synchronous WSGI app (Flask/Django) using httpx's unified API."""
    transport = httpx.WSGITransport(app=wsgi_app)
    with httpx.Client(transport=transport, base_url="http://wsgi.test") as client:
        resp = client.get("/healthz")
        return resp.status_code
```

### Scenario 45: `aiohttp` Graceful `ClientSession` Shutdown (250ms SSL Drain Wait)

```python
import asyncio
import aiohttp


async def close_aiohttp_gracefully(session: aiohttp.ClientSession) -> None:
    """Per aiohttp docs, sleep 250ms after session.close() so underlying SSL
    transports finish closing cleanly before the event loop exits.
    """
    await session.close()
    await asyncio.sleep(0.25)
```

### Scenario 46: `requests` Streaming Generator Upload (Chunked Transfer-Encoding)

```python
from typing import Iterator
import requests


def upload_chunked_generator(session: requests.Session, url: str, chunks: Iterator[bytes]) -> int:
    """Passing a generator to data= automatically triggers Transfer-Encoding: chunked
    without knowing Content-Length upfront.
    """
    resp = session.post(url, data=chunks, timeout=(3.0, 30.0))
    resp.raise_for_status()
    return resp.status_code
```

### Scenario 47: `httpx` Async Generator Streaming Request Body

```python
from typing import AsyncIterator
import httpx


async def stream_upload_httpx(
    client: httpx.AsyncClient,
    url: str,
    chunks: AsyncIterator[bytes],
) -> int:
    """Stream an async generator as the HTTP request body with O(1) memory."""
    resp = await client.post(url, content=chunks)
    resp.raise_for_status()
    return resp.status_code
```

### Scenario 48: `aiohttp` `ClientResponse.release()` When Ignoring Body

```python
import aiohttp


async def head_or_ping_release(session: aiohttp.ClientSession, url: str) -> int:
    """Exiting `async with session.get(...)` automatically releases the connection
    back to the pool. If reading manually, always call await resp.release().
    """
    resp = await session.get(url)
    try:
        return resp.status
    finally:
        await resp.release()
```

### Scenario 49: `httpx` Detecting HTTP/2 vs HTTP/1.1 Negotiated Protocol (`resp.http_version`)

```python
import httpx


async def check_negotiated_protocol(client: httpx.AsyncClient, url: str) -> str:
    """Verify ALPN actually negotiated 'HTTP/2' instead of falling back to 'HTTP/1.1'."""
    resp = await client.get(url)
    return resp.http_version  # e.g., "HTTP/2" or "HTTP/1.1"
```

### Scenario 50: `requests` `urllib3` Pool Exhaustion Diagnostics (`pool.num_connections`)

```python
import requests


def inspect_requests_pool_stats(session: requests.Session, scheme: str = "https://") -> dict[str, int]:
    """Inspect active urllib3 connection pools on a requests.Session for telemetry."""
    adapter = session.get_adapter(scheme)
    pm = getattr(adapter, "poolmanager", None)
    if pm is None:
        return {}
    return {"active_host_pools": len(pm.pools)}
```

### Scenario 51: `httpx` Safe JSON Decoding with Content-Type Guard

```python
import httpx


def parse_json_safely(resp: httpx.Response) -> dict:
    """Guard against HTML 502 error pages from Nginx/Cloudflare before calling .json()."""
    resp.raise_for_status()
    ctype = resp.headers.get("content-type", "")
    if "application/json" not in ctype.lower():
        raise ValueError(f"Expected JSON, got {ctype!r}: {resp.text[:200]}")
    return resp.json()
```

### Scenario 52: `aiohttp` `raise_for_status=True` Session-Wide Default

```python
import aiohttp


def create_strict_aiohttp_session() -> aiohttp.ClientSession:
    """Automatically raise ClientResponseError on any >= 400 status across all calls."""
    return aiohttp.ClientSession(
        raise_for_status=True,
        timeout=aiohttp.ClientTimeout(total=15.0, connect=3.0),
    )
```

---

### 9.5 OS & Client Pool Sizing Quick Reference

| Workload Profile | Recommended Client | Pool / Connector Settings | Timeout |
| :--- | :--- | :--- | :--- |
| Sync CLI / Script | `httpx.Client` | `max_keepalive_connections=0` (1-shot) or `10` | `Timeout(10.0, connect=3.0)` |
| Sync Multi-Threaded Worker (`N` threads) | `requests.Session` | `HTTPAdapter(pool_maxsize=N + 4)` | `timeout=(3.05, 10.0)` |
| Async Microservice Fan-Out (HTTP/2) | `httpx.AsyncClient(http2=True)` | `max_connections=100, keepalive_expiry=30.0` | `Timeout(10.0, connect=2.0)` |
| High-Volume Async Scraper / Gateway | `aiohttp.ClientSession` | `TCPConnector(limit=200, limit_per_host=25, ttl_dns_cache=60)` | `ClientTimeout(total=20, sock_read=10)` |

---

## 📡 15. Wire Framing, Multipart Boundaries & Scenarios 53–58

### 15.1 HTTP/1.1 vs HTTP/2 Wire Framing Summary

| Layer | HTTP/1.1 | HTTP/2 |
| :--- | :--- | :--- |
| **Framing** | Textual (`GET /path HTTP/1.1\r\nHost: ...\r\n\r\n`) | Binary 9-byte frame headers (`HEADERS`, `DATA`, `SETTINGS`, `GOAWAY`) |
| **Multiplexing** | Sequential per socket; pipelining disabled in practice | Interleaved frames tagged by 31-bit `Stream ID` on 1 TCP connection |
| **Flow Control** | TCP `SO_RCVBUF` / `SO_SNDBUF` only | Both TCP window AND per-stream/connection `WINDOW_UPDATE` frames |
| **Header Overhead** | Full header names/values resent on every request | Indexed in HPACK dynamic table (often 2–10 bytes per request) |

### Scenario 53: `httpx` Explicit `Timeout(None)` for Long-Lived Server-Sent Event Streams

```python
import httpx


async def stream_long_lived_sse(client: httpx.AsyncClient, url: str) -> None:
    """Override read timeout to None for infinite SSE streams while keeping
    a strict 3.0s connect timeout so dead hosts fail fast!
    """
    sse_timeout = httpx.Timeout(connect=3.0, read=None, write=5.0, pool=3.0)
    async with client.stream("GET", url, timeout=sse_timeout) as resp:
        resp.raise_for_status()
        async for line in resp.aiter_lines():
            if line.startswith("data:"):
                break  # Process event
```

### Scenario 54: `requests` `Response.iter_content` vs `Response.raw` (Decompression Trap)

```python
import requests


def download_respecting_gzip(session: requests.Session, url: str) -> bytes:
    """Always use resp.iter_content() rather than resp.raw.read():
    resp.raw returns raw compressed gzip bytes by default unless decode_content=True,
    whereas iter_content() handles gzip/deflate decoding transparently.
    """
    with session.get(url, stream=True, timeout=(3.0, 15.0)) as resp:
        resp.raise_for_status()
        return b"".join(resp.iter_content(chunk_size=65_536))
```

### Scenario 55: `aiohttp` Per-Host Connection Pool Inspection & `force_close=True`

```python
import aiohttp


def create_non_keepalive_connector() -> aiohttp.TCPConnector:
    """Use force_close=True ONLY when talking to broken legacy servers that
    mishandle HTTP/1.1 keep-alive (e.g., return truncated bodies on reuse).
    """
    return aiohttp.TCPConnector(force_close=True, limit=50)
```

### Scenario 56: `httpx` `Response.aread()` Inside `client.stream()` Error Handling

```python
import httpx


async def stream_or_read_error_body(client: httpx.AsyncClient, url: str) -> bytes:
    """Inside client.stream(), resp.text / resp.content raise ResponseNotRead
    until you call await resp.aread()!
    """
    async with client.stream("GET", url) as resp:
        if resp.status_code >= 400:
            await resp.aread()
            raise RuntimeError(f"HTTP {resp.status_code}: {resp.text[:200]}")
        return await resp.aread()
```

### Scenario 57: `requests` Digest / Basic Auth vs Pre-Encoded `Authorization` Header

```python
import base64
import requests


def attach_preencoded_basic_auth(session: requests.Session, user: str, token: str) -> None:
    """Pre-compute Basic auth header once on the Session instead of passing auth=(u, p)
    per request.
    """
    creds = base64.b64encode(f"{user}:{token}".encode("utf-8")).decode("ascii")
    session.headers["Authorization"] = f"Basic {creds}"
```

### Scenario 58: `asyncio` `ClientSession` Dependency Lifespan Pattern (No Global Import-Time Loop)

```python
import aiohttp


class HttpClientLifecycle:
    """Defer aiohttp.ClientSession creation until an async loop is actually running!
    Creating ClientSession() at module import time raises DeprecationWarning / RuntimeError.
    """

    def __init__(self) -> None:
        self.session: aiohttp.ClientSession | None = None

    async def start(self) -> None:
        self.session = aiohttp.ClientSession(
            connector=aiohttp.TCPConnector(limit=100, limit_per_host=25, ttl_dns_cache=60),
            timeout=aiohttp.ClientTimeout(total=15.0, connect=3.0),
        )

    async def stop(self) -> None:
        if self.session is not None:
            await self.session.close()
            self.session = None
```

### Scenario 59: `httpx` `aiter_raw()` vs `aiter_bytes()` for Reverse Proxy Passthrough

```python
import httpx


async def proxy_passthrough_stream(client: httpx.AsyncClient, url: str) -> list[bytes]:
    """Use aiter_raw() when building a transparent reverse proxy that must forward
    the exact compressed wire bytes (with original Content-Encoding) untouched.
    """
    raw_chunks: list[bytes] = []
    async with client.stream("GET", url) as resp:
        async for chunk in resp.aiter_raw(chunk_size=65_536):
            raw_chunks.append(chunk)
    return raw_chunks
```

### Scenario 60: `aiohttp` `auto_decompress=False` for Raw Archive Integrity

```python
import aiohttp


async def fetch_raw_gzip_archive(session: aiohttp.ClientSession, url: str) -> bytes:
    """Prevent aiohttp from transparently gunzipping a .tar.gz download when you
    want to save the compressed .gz file directly to disk.
    """
    async with session.get(url, auto_decompress=False) as resp:
        resp.raise_for_status()
        return await resp.read()
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 14: Pydantic v2](14_pydantic_v2_validation_and_settings.md) | [Module 16: FastAPI ➡️](16_fastapi_production_apis.md) |
| :--- | :---: | ---: |
