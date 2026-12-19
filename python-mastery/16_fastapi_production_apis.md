| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 15: HTTP Clients](15_http_clients_requests_httpx_aiohttp.md) | [Module 17: Flask & Django ➡️](17_flask_and_django_web_frameworks.md) |
| :--- | :---: | ---: |

# ⚡ Module 16: FastAPI — Production Async APIs, DI, Streaming & WebSockets

### Detailed Plain-English Explanation

**What it is & what problem it solves:**
Building a production web API from scratch requires routing URLs to functions, parsing JSON bodies, validating inputs, handling errors consistently, managing database connections, and writing API documentation. **FastAPI** is a modern, high-performance Python web framework that automates all of this using standard Python type hints. You write ordinary Python functions with typed parameters, and FastAPI automatically handles request parsing, Pydantic validation, dependency injection, and interactive OpenAPI (Swagger) documentation.

**Key Technical Terms Defined:**
- **ASGI (Asynchronous Server Gateway Interface):** The standard Python interface between an async web server (like **Uvicorn**) and a web framework (like FastAPI). It allows the server to handle thousands of concurrent requests, WebSockets, and long-lived streams on an event loop.
- **Starlette:** The lightweight ASGI toolkit that sits underneath FastAPI and handles low-level HTTP routing, middleware, WebSockets, and streaming.
- **Dependency Injection (`Depends`):** A pattern where instead of creating shared resources (like a database session or current authenticated user) inside every endpoint, you declare what the endpoint needs, and FastAPI automatically constructs, provides, and cleans up those resources per request.
- **Lifespan:** Startup and shutdown hooks that run once when the application boots up (e.g., opening a database connection pool) and once when it shuts down (e.g., closing connections cleanly).
- **Middleware:** Code that wraps every incoming request and outgoing response globally—commonly used for logging, timing, authentication headers, or CORS (Cross-Origin Resource Sharing).
- **SSE (Server-Sent Events):** A standard HTTP streaming technique where the server keeps a connection open and pushes incremental text chunks to the client—widely used for streaming AI/LLM responses token by token.
- **OpenAPI / Swagger UI:** A machine-readable API specification automatically generated from your FastAPI routes and Pydantic models, paired with an interactive browser UI for testing endpoints.

### For Java Developers

> **For Java Developers**: Think of **FastAPI** as **Spring Boot WebFlux + Spring MVC Annotations + Spring Validation + SpringDoc OpenAPI** rolled into a single ultra-clean, type-hint-driven **ASGI** framework built on **Starlette** and **Pydantic v2**.

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without FastAPI (Raw `http.server` & Raw ASGI) & Why We Need It](#2-without-fastapi-raw-httpserver--raw-asgi--why-we-need-it)
3. [How FastAPI Works Internally (ASGI, Starlette, Pydantic & `def` vs `async def`)](#3-how-fastapi-works-internally)
4. [Routing, `APIRouter`, `Annotated` Parameters, File Uploads & `response_model`](#4-routing-apirouter-annotated-parameters-file-uploads--response_model)
5. [Dependency Injection (`Depends`), `yield` Lifecycles & Security](#5-dependency-injection-depends-yield-lifecycles--security)
6. [Lifespan, Pure ASGI Middleware, CORS & RFC 7807 Exception Handlers](#6-lifespan-pure-asgi-middleware-cors--rfc-7807-exception-handlers)
7. [`BackgroundTasks`, Server-Sent Events (SSE) Token Streaming & WebSockets](#7-backgroundtasks-server-sent-events-sse-token-streaming--websockets)
8. [Performance & Features Comparison (FastAPI vs Spring Boot vs Flask vs Django)](#8-performance--features-comparison)
9. [Final Real-Time Project: Production AI & Webhook Gateway API + In-Memory Test Suite](#9-final-real-time-project-production-ai--webhook-gateway-api--in-memory-test-suite)

---

## 1. Big-Picture Java-to-Python Mental Model

In Java Spring Boot:
- You write `@RestController`, `@RequestMapping("/api/v1")`, `@GetMapping("/{id}")`, `@RequestBody @Valid OrderDto`, `@Autowired` constructor injection, `@ControllerAdvice` for global exception handling, and `springdoc-openapi` for Swagger UI.
- Under the hood, Spring MVC runs on **Servlet API (Tomcat)** (thread-per-request), while Spring WebFlux runs on **Reactive Streams (Netty)** (event loop).

In Python **FastAPI**:
- You write `@router.post("/orders", response_model=OrderOut, status_code=201)` with standard Python type hints.
- FastAPI uses **ASGI (Asynchronous Server Gateway Interface)** — Python's async equivalent of Servlet 3.1+ / Netty — typically served by **Uvicorn** (`uvloop` + `httptools`).
- FastAPI can run **both** `async def` handlers (directly on the event loop, like WebFlux) **and** sync `def` handlers (automatically offloaded to an `anyio` worker threadpool, so blocking I/O doesn't freeze the event loop!).

### Library Overview & Input/Output (I/O) Signatures

| Component | Purpose | Inputs | Outputs |
| :--- | :--- | :--- | :--- |
| **`FastAPI`** | Root ASGI application & OpenAPI generator | `lifespan`, `title`, `version`, `exception_handlers`, `middleware` | ASGI 3.0 callable `(scope, receive, send) -> Awaitable[None]` |
| **`APIRouter`** | Modular controller grouping (like `@RestController`) | `prefix`, `tags`, `dependencies`, `responses` | Route definitions mounted via `app.include_router(...)` |
| **`Depends(fn)`** | Hierarchical Dependency Injection (DI) | Sync/async callable or generator (`yield`) | Injected dependency value (cached per-request by default) |
| **`Request` / `Response`** | Low-level Starlette HTTP primitives | ASGI `scope` + `receive` stream | `JSONResponse`, `StreamingResponse`, `FileResponse`, `Response` |
| **`UploadFile`** | Spooled temporary file for multipart uploads | `multipart/form-data` stream | Async `.read()`, `.seek()`, `.close()` without OOM |
| **`WebSocket`** | Full-duplex WebSocket connection | ASGI `websocket` scope | `await ws.accept()`, `await ws.receive_json()`, `await ws.send_text()` |
| **`BackgroundTasks`** | Post-response lightweight async/sync tasks | Callable + `*args, **kwargs` | Runs *after* HTTP response bytes are flushed to the client |

### Java Spring Boot $\leftrightarrow$ FastAPI Translation Table

| Spring Boot (MVC / WebFlux) | FastAPI (Python) | Notes |
| :--- | :--- | :--- |
| `@SpringBootApplication` | `app = FastAPI(lifespan=lifespan)` | `lifespan` handles `@PostConstruct` & `@PreDestroy` |
| `@RestController` + `@RequestMapping("/v1/users")` | `router = APIRouter(prefix="/v1/users", tags=["users"])` | Mounted onto `app` via `app.include_router(router)` |
| `@PathVariable Long id` | `user_id: int` in path `/{user_id}` | Validated & coerced by Pydantic v2 |
| `@RequestParam(defaultValue="10") int limit` | `limit: Annotated[int, Query(ge=1, le=100)] = 10` | Non-path primitive params default to query params |
| `@RequestBody @Valid UserCreateDto dto` | `payload: UserCreate` (`BaseModel`) | Parsed & validated in Rust (`pydantic-core`) |
| `@Autowired` / `@Bean` constructor DI | `svc: Annotated[UserService, Depends(get_user_service)]` | Request-scoped by default (`use_cache=True`) |
| `@ControllerAdvice` + `@ExceptionHandler` | `@app.exception_handler(DomainError)` | Returns structured `JSONResponse` (e.g., RFC 7807) |
| `OncePerRequestFilter` / `WebFilter` | Pure ASGI middleware or `@app.middleware("http")` | Pure ASGI middleware avoids `BaseHTTPMiddleware` overhead |
| `@Async` (fire-and-forget post-response) | `background_tasks: BackgroundTasks` | For heavier/durable jobs, use Celery/Dramatiq (Module 19) |
| `Flux<ServerSentEvent<String>>` | `StreamingResponse(async_gen(), media_type="text/event-stream")` | Ideal for LLM token streaming & live logs |

---

## 2. Without FastAPI (Raw `http.server` & Raw ASGI) & Why We Need It

To appreciate what FastAPI gives you for free, let's build a minimal JSON API **without** FastAPI — first with Python's built-in `http.server`, and then with raw **ASGI**.

### (a) Raw ASGI Application (No FastAPI, No Starlette)

```python
import json
from typing import Any, Awaitable, Callable

Scope = dict[str, Any]
Receive = Callable[[], Awaitable[dict[str, Any]]]
Send = Callable[[dict[str, Any]], Awaitable[None]]


async def raw_asgi_app(scope: Scope, receive: Receive, send: Send) -> None:
    """
    A pure ASGI 3.0 application without FastAPI or Starlette.
    Run with: uvicorn filename:raw_asgi_app
    """
    if scope["type"] != "http":
        return

    method = scope["method"]
    path = scope["path"]

    # 1. Manual URL routing (no path param extraction!)
    if method == "POST" and path == "/orders":
        # 2. Manual chunked body reading from ASGI receive()
        chunks: list[bytes] = []
        while True:
            message = await receive()
            chunks.append(message.get("body", b""))
            if not message.get("more_body", False):
                break

        raw_body = b"".join(chunks)
        try:
            data = json.loads(raw_body.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            await _send_json(send, 400, {"error": "Invalid JSON"})
            return

        # 3. Manual validation (no schema, no error paths, no OpenAPI!)
        if not isinstance(data.get("amount"), (int, float)) or data["amount"] <= 0:
            await _send_json(send, 422, {"error": "amount must be > 0"})
            return

        await _send_json(send, 201, {"status": "created", "amount": data["amount"]})
    else:
        await _send_json(send, 404, {"error": "Not Found"})


async def _send_json(send: Send, status: int, payload: dict[str, Any]) -> None:
    body = json.dumps(payload).encode("utf-8")
    await send(
        {
            "type": "http.response.start",
            "status": status,
            "headers": [
                (b"content-type", b"application/json"),
                (b"content-length", str(len(body)).encode("ascii")),
            ],
        }
    )
    await send({"type": "http.response.body", "body": body})
```

### (b) Why We Need FastAPI in Production

1. **Routing & Parameter Extraction**: Raw ASGI gives you `/orders/42` as a raw string. FastAPI/Starlette compiles typed path patterns (`/orders/{order_id:int}`), extracts query params, headers, cookies, form fields, and multipart files automatically.
2. **Automatic Validation & Serialization**: FastAPI binds every parameter to Pydantic v2's Rust `SchemaValidator` and `SchemaSerializer`, returning standardized `422 Unprocessable Entity` payloads with exact field locations.
3. **Composable Dependency Injection (`Depends`)**: Managing DB sessions, auth tokens, feature flags, and tenant context in raw ASGI requires passing globals or manually threading context dicts through every function.
4. **Zero-Effort OpenAPI 3.1 + Swagger UI (`/docs`) + ReDoc (`/redoc`)**: FastAPI inspects your type hints and Pydantic models to emit a complete OpenAPI spec automatically.
5. **Sync/Async Threadpool Bridging**: Calling a blocking DB driver inside raw ASGI blocks the whole server. FastAPI automatically runs `def` routes and `def` dependencies in an `anyio` threadpool.

---

## 3. How FastAPI Works Internally

Understanding FastAPI's internal pipeline prevents subtle production bugs (especially around blocking the event loop and middleware).

```mermaid
flowchart TD
    classDef client fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef layer fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef core fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    CLI["Client HTTP / WS"]:::client
    ASGI["ASGI Server: Uvicorn (uvloop event loop + httptools C parser) -> ASGI (scope, receive, send)"]:::layer
    MW["Starlette Middleware Stack (Onion Model): TrustedHost -> CORS -> GZip -> Custom ASGI Middleware"]:::layer
    RTR["Starlette Router: Matches (method, path) -> FastAPI Dependant Graph"]:::layer

    subgraph PIPE["FastAPI Request Handler Pipeline (per-route, pre-compiled)"]
        P1["1. Solve Depends() DAG (async on loop, sync in anyio threadpool)"]:::core
        P2["2. Validate path/query/header/body via Pydantic v2 Rust Core"]:::core
        P3["3. Execute endpoint: async def (event loop) or def (run_in_threadpool)"]:::core
        P4["4. Validate & serialize return value via response_model (Rust)"]:::core
        P5["5. Send HTTP response -> Run BackgroundTasks -> Exit yield deps"]:::core
        P1 --> P2 --> P3 --> P4 --> P5
    end

    CLI --> ASGI --> MW --> RTR --> P1
```

### Critical Internal Rule: `async def` vs `def`

This is the **#1 performance trap** for Java developers moving to FastAPI:
- **`async def endpoint(...)`**: FastAPI runs this **directly on the single-threaded `asyncio` event loop**. If you call `time.sleep(2)`, `requests.get(...)`, or synchronous `psycopg2`/`sqlalchemy` inside `async def`, **every single concurrent user freezes for 2 seconds**!
- **`def endpoint(...)`** (normal synchronous function): FastAPI detects it is not a coroutine function and automatically executes it inside **`anyio.to_thread.run_sync`** (a bounded worker threadpool, default 40 threads).
- **Rule of Thumb**:
  - Using async libraries (`httpx.AsyncClient`, `asyncpg`, `SQLAlchemy AsyncSession`, `redis.asyncio`)? Use **`async def`**.
  - Using blocking libraries (`requests`, `pyodbc`, CPU-bound `pandas`/`PIL` work)? Use **`def`** (or `await anyio.to_thread.run_sync(...)`).

---

## 4. Routing, `APIRouter`, `Annotated` Parameters, File Uploads & `response_model`

### Modern FastAPI Style (`Annotated`)

In older FastAPI tutorials, you saw `limit: int = Query(10, ge=1)`. Modern FastAPI (0.95+ with Python 3.9+) strongly prefers **`Annotated`**:
```python
limit: Annotated[int, Query(ge=1, le=100, description="Page size")] = 10
```
Why? Because `Annotated` keeps the Python type valid for static type checkers (`mypy`, `pyright`), allows you to **reuse** `PaginationLimit = Annotated[int, Query(ge=1, le=100)]` across 50 routes, and works cleanly with `Depends(...)`!

### Runnable Example: Modular `APIRouter`, Validation, `UploadFile` & `response_model`

```python
from datetime import datetime, timezone
from decimal import Decimal
from typing import Annotated
from uuid import UUID, uuid4

from fastapi import APIRouter, FastAPI, File, Header, Path, Query, UploadFile, status
from pydantic import BaseModel, ConfigDict, Field


# --- Pydantic Schemas (DTOs) ---
class ProductCreate(BaseModel):
    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)

    sku: str = Field(min_length=3, max_length=32, pattern=r"^[A-Z0-9-]+$")
    name: str = Field(min_length=2, max_length=120)
    price: Decimal = Field(gt=0, decimal_places=2)
    internal_cost: Decimal = Field(gt=0, decimal_places=2)


class ProductOut(BaseModel):
    """Notice internal_cost is intentionally omitted! FastAPI filters it out."""
    model_config = ConfigDict(from_attributes=True)

    id: UUID
    sku: str
    name: str
    price: Decimal
    created_at: datetime


# --- Reusable Annotated Parameters ---
ProductIdPath = Annotated[UUID, Path(description="Unique Product UUID")]
TraceIdHeader = Annotated[str | None, Header(alias="X-Trace-Id")] = None
PageSizeQuery = Annotated[int, Query(ge=1, le=100)]

router = APIRouter(prefix="/api/v1/products", tags=["products"])

# In-memory store for demonstration
_DB: dict[UUID, dict] = {}


@router.post(
    "",
    response_model=ProductOut,
    status_code=status.HTTP_201_CREATED,
    summary="Create a new catalog product",
)
async def create_product(
    payload: ProductCreate,
    x_trace_id: TraceIdHeader = None,
) -> dict:
    prod_id = uuid4()
    record = {
        "id": prod_id,
        **payload.model_dump(),
        "created_at": datetime.now(timezone.utc),
        "trace_id": x_trace_id,
    }
    _DB[prod_id] = record
    # Returning a dict with extra fields (internal_cost, trace_id) is SAFE:
    # FastAPI's response_model=ProductOut strips undeclared fields automatically!
    return record


@router.get("", response_model=list[ProductOut])
async def list_products(limit: PageSizeQuery = 20, offset: Annotated[int, Query(ge=0)] = 0) -> list[dict]:
    items = list(_DB.values())
    return items[offset : offset + limit]


@router.post("/{product_id}/image", status_code=status.HTTP_202_ACCEPTED)
async def upload_product_image(
    product_id: ProductIdPath,
    file: Annotated[UploadFile, File(description="PNG or JPEG product photo")],
) -> dict:
    # Read in chunks or inspect metadata without loading huge files blindly
    content = await file.read(1024 * 1024)  # Cap read at 1MB for demo
    await file.close()
    return {
        "product_id": str(product_id),
        "filename": file.filename,
        "content_type": file.content_type,
        "bytes_read": len(content),
    }


app = FastAPI(title="Catalog Service", version="1.0.0")
app.include_router(router)
```

---

## 5. Dependency Injection (`Depends`), `yield` Lifecycles & Security

### How `Depends` Compares to Spring `@Autowired`

In Spring Boot, beans are mostly **singleton** (application-scoped) or `@RequestScope`. In FastAPI:
- **Application Singletons** (HTTP client pool, DB engine, ML model) live on **`app.state`** initialized in **`lifespan`**.
- **Request-Scoped Dependencies** (current DB transaction/session, authenticated `CurrentUser`, tenant context, pagination) use **`Depends(...)`**.
- **Per-Request Caching**: If `RouteA` depends on `get_current_user` AND `get_audit_context` (which also depends on `get_current_user`), FastAPI executes `get_current_user` **only once per request** by default (`use_cache=True`).
- **`yield` Dependencies (Try/Finally Resource Management)**:
  - Code *before* `yield` runs before the route handler.
  - Code *after* `yield` runs *after* the response is prepared (and receives any exception raised in the route so you can `rollback()` a DB transaction!).

### Runnable Example: `yield` DB Session, Sub-Dependencies, Role Security & `dependency_overrides`

```python
from collections.abc import AsyncIterator
from dataclasses import dataclass
from typing import Annotated

from fastapi import Depends, FastAPI, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer


@dataclass(frozen=True)
class CurrentUser:
    user_id: str
    roles: frozenset[str]


class FakeAsyncDbSession:
    """Simulates a SQLAlchemy AsyncSession with commit/rollback lifecycle."""
    def __init__(self) -> None:
        self.committed = False
        self.rolled_back = False
        self.closed = False

    async def commit(self) -> None:
        self.committed = True

    async def rollback(self) -> None:
        self.rolled_back = True

    async def close(self) -> None:
        self.closed = True


async def get_db_session() -> AsyncIterator[FakeAsyncDbSession]:
    """Request-scoped DB session with automatic commit/rollback."""
    session = FakeAsyncDbSession()
    try:
        yield session
        await session.commit()
    except Exception:
        await session.rollback()
        raise
    finally:
        await session.close()


bearer_scheme = HTTPBearer(auto_error=False)


async def get_current_user(
    creds: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer_scheme)],
) -> CurrentUser:
    if creds is None or not creds.credentials.startswith("tok_"):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing or invalid Bearer token",
            headers={"WWW-Authenticate": "Bearer"},
        )
    if creds.credentials == "tok_admin":
        return CurrentUser(user_id="usr_admin_1", roles=frozenset({"admin", "user"}))
    return CurrentUser(user_id="usr_basic_2", roles=frozenset({"user"}))


def require_role(required_role: str):
    """Parameterized dependency factory (like Spring @PreAuthorize("hasRole('ADMIN')"))."""
    async def _checker(user: Annotated[CurrentUser, Depends(get_current_user)]) -> CurrentUser:
        if required_role not in user.roles:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail=f"Role '{required_role}' is required",
            )
        return user
    return _checker


app = FastAPI()


@app.post("/admin/reconcile")
async def trigger_reconcile(
    admin: Annotated[CurrentUser, Depends(require_role("admin"))],
    db: Annotated[FakeAsyncDbSession, Depends(get_db_session)],
) -> dict:
    return {"triggered_by": admin.user_id, "status": "reconciled"}


# Testing tip: Override dependencies cleanly without monkeypatching globals!
# app.dependency_overrides[get_current_user] = lambda: CurrentUser("test", frozenset({"admin"}))
```

---

## 6. Lifespan, Pure ASGI Middleware, CORS & RFC 7807 Exception Handlers

### 1. `lifespan` (Replaces Deprecated `@app.on_event`)

Use `@asynccontextmanager async def lifespan(app: FastAPI)` to initialize shared pools (`httpx.AsyncClient`, DB `AsyncEngine`, Redis pool) on startup and cleanly close them on `SIGTERM` shutdown.

### 2. Pure ASGI Middleware vs `BaseHTTPMiddleware`

> **Production Warning**: Starlette's `BaseHTTPMiddleware` (`@app.middleware("http")`) wraps request/response bodies in memory streams, which **breaks or buffers streaming responses (SSE)** and adds noticeable latency. For high-throughput production middleware (request IDs, timing, structured logging), write a **pure ASGI middleware** class!

### 3. RFC 7807 Problem Details Exception Handlers

Just like Spring Boot 3's `ProblemDetail` (`@ControllerAdvice`), you can register custom exception handlers that convert domain exceptions into consistent `application/problem+json` responses.

### Runnable Example: `lifespan`, Pure ASGI Timing Middleware & RFC 7807 Handlers

```python
from contextlib import asynccontextmanager
import time
from typing import Any
from uuid import uuid4

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
import httpx


class DomainError(Exception):
    def __init__(self, code: str, title: str, detail: str, status_code: int = 400) -> None:
        self.code = code
        self.title = title
        self.detail = detail
        self.status_code = status_code


class RequestIdAndTimingMiddleware:
    """
    Pure ASGI Middleware: zero body buffering, safe for SSE & WebSockets!
    Equivalent to a Spring OncePerRequestFilter.
    """
    def __init__(self, app: Any) -> None:
        self.app = app

    async def __call__(self, scope: dict, receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        start = time.perf_counter()
        request_id = str(uuid4())

        async def send_wrapper(message: dict) -> None:
            if message["type"] == "http.response.start":
                elapsed_ms = (time.perf_counter() - start) * 1000
                headers = list(message.get("headers", []))
                headers.append((b"x-request-id", request_id.encode("ascii")))
                headers.append((b"x-process-time-ms", f"{elapsed_ms:.2f}".encode("ascii")))
                message["headers"] = headers
            await send(message)

        await self.app(scope, receive, send_wrapper)


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.http_client = httpx.AsyncClient(timeout=httpx.Timeout(10.0, connect=3.0))
    yield
    await app.state.http_client.aclose()


app = FastAPI(title="Hardened Gateway", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["https://app.example.com"],
    allow_methods=["GET", "POST", "PUT", "DELETE"],
    allow_headers=["Authorization", "Content-Type", "X-Request-Id"],
)
app.add_middleware(RequestIdAndTimingMiddleware)


@app.exception_handler(DomainError)
async def domain_error_handler(request: Request, exc: DomainError) -> JSONResponse:
    return JSONResponse(
        status_code=exc.status_code,
        media_type="application/problem+json",
        content={
            "type": f"https://api.example.com/errors/{exc.code}",
            "title": exc.title,
            "status": exc.status_code,
            "detail": exc.detail,
            "instance": str(request.url.path),
        },
    )
```

---

## 7. `BackgroundTasks`, Server-Sent Events (SSE) Token Streaming & WebSockets

### 1. `BackgroundTasks` vs Durable Queues (Celery/Dramatiq)

- **`BackgroundTasks`** runs in-process *after* the HTTP response is sent. Ideal for fast (<1–2s), non-critical side effects (audit log, sending a webhook/email).
- If the server crashes or restarts while `BackgroundTasks` is running, the task is **lost**. For durable/retryable jobs (PDF generation, billing), use **Celery / Dramatiq / RQ** (Module 19).

### 2. Server-Sent Events (SSE) for AI/LLM Token Streaming

SSE (`Content-Type: text/event-stream`) is unidirectional (Server $\to$ Client) over standard HTTP, making it much simpler than WebSockets for streaming LLM tokens, build logs, or progress bars.

### 3. WebSockets (`ConnectionManager`)

For bidirectional real-time chat, collaborative editing, or live orderbooks, FastAPI exposes Starlette's `WebSocket` with full `Depends()` support.

### Runnable Example: `BackgroundTasks`, SSE Streaming & WebSocket Broadcast

```python
import asyncio
from collections.abc import AsyncIterator
import json
from fastapi import BackgroundTasks, FastAPI, WebSocket, WebSocketDisconnect
from fastapi.responses import StreamingResponse

app = FastAPI()


def write_audit_log(event_name: str, user_id: str) -> None:
    """Sync background task (runs in anyio threadpool after HTTP response)."""
    print(f"[AUDIT] event={event_name} user={user_id}")


@app.post("/v1/notify/{user_id}", status_code=202)
async def enqueue_notification(user_id: str, background_tasks: BackgroundTasks) -> dict:
    background_tasks.add_task(write_audit_log, "notification_sent", user_id)
    return {"queued": True, "user_id": user_id}


async def token_generator(prompt: str) -> AsyncIterator[str]:
    """Simulates LLM token-by-token SSE streaming."""
    words = f"Streaming response for: {prompt}".split()
    for idx, word in enumerate(words):
        payload = json.dumps({"index": idx, "token": word + " "})
        yield f"event: token\ndata: {payload}\n\n"
        await asyncio.sleep(0.05)
    yield "event: done\ndata: {}\n\n"


@app.get("/v1/stream")
async def stream_tokens(prompt: str = "Hello FastAPI") -> StreamingResponse:
    return StreamingResponse(
        token_generator(prompt),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "X-Accel-Buffering": "no",  # Disable Nginx proxy buffering!
        },
    )


class ConnectionManager:
    def __init__(self) -> None:
        self.active: set[WebSocket] = set()

    async def connect(self, ws: WebSocket) -> None:
        await ws.accept()
        self.active.add(ws)

    def disconnect(self, ws: WebSocket) -> None:
        self.active.discard(ws)

    async def broadcast(self, message: str) -> None:
        for ws in list(self.active):
            try:
                await ws.send_text(message)
            except Exception:
                self.disconnect(ws)


manager = ConnectionManager()


@app.websocket("/ws/room")
async def websocket_room(ws: WebSocket) -> None:
    await manager.connect(ws)
    try:
        while True:
            text = await ws.receive_text()
            await manager.broadcast(f"broadcast:{text}")
    except WebSocketDisconnect:
        manager.disconnect(ws)
```

---

## 8. Performance & Features Comparison

| Feature / Metric | FastAPI (Uvicorn + `uvloop`) | Flask (Gunicorn WSGI) | Django + DRF (WSGI) | Spring Boot WebFlux (Netty) |
| :--- | :--- | :--- | :--- | :--- |
| **Protocol** | **ASGI 3.0** (HTTP/1.1, HTTP/2, WS, SSE) | WSGI (Sync HTTP/1.1) | WSGI (Sync) + partial ASGI | Reactive Streams (Netty) |
| **Validation & Serialization** | **Pydantic v2 (Rust)** built-in | Manual or Marshmallow | DRF Serializers (Python) | Jackson + Bean Validation |
| **OpenAPI 3.1 / Swagger UI** | **Built-in, zero config** | Extension (`flasgger`) | Extension (`drf-spectacular`) | `springdoc-openapi` |
| **Dependency Injection** | **`Depends()` DAG** | App context globals (`g`) | None built-in | Full IoC Container |
| **Native Async Streaming / SSE** | **First-class (`StreamingResponse`)** | Workaround generators | Limited | First-class (`Flux<SSE>`) |
| **I/O-Bound Throughput (JSON API)** | **Very High** (~15k–30k RPS/core) | Moderate (thread/worker bound) | Lower (ORM + DRF overhead) | Very High (JVM JIT + Netty) |

---

## 9. Final Real-Time Project: Production AI & Webhook Gateway API + In-Memory Test Suite

### Project Goal
Build a complete, runnable **Production AI & Webhook Gateway** in a single file with:
1. **`lifespan`** managing shared `httpx.AsyncClient` and an in-memory job store.
2. **Pure ASGI Middleware** injecting `X-Request-Id` and `X-Process-Time-Ms`.
3. **RFC 7807 Problem Details** global exception handler for `QuotaExceededError`.
4. **Role-based `Depends` Auth** + **`yield` Tenant Context** dependency.
5. **`APIRouter` (`/api/v1`)** with:
   - `POST /api/v1/completions` (validated Pydantic v2 request/response + `BackgroundTasks` usage metering)
   - `GET /api/v1/completions/stream` (SSE token streaming)
   - `WS /api/v1/ws/events` (live WebSocket room)
6. **Self-Contained Async Test Runner** using `httpx.ASGITransport(app=app)` — executes automatically when you run the script!

```python
"""
Production AI & Webhook Gateway API + In-Memory ASGITransport Verification
Requires: pip install fastapi httpx pydantic
Run directly: python 16_project_gateway.py
Or serve live: uvicorn 16_project_gateway:app --reload
"""

import asyncio
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from dataclasses import dataclass
import json
import time
from typing import Annotated, Any, Literal
from uuid import UUID, uuid4

from fastapi import (
    APIRouter,
    BackgroundTasks,
    Depends,
    FastAPI,
    HTTPException,
    Request,
    WebSocket,
    WebSocketDisconnect,
    status,
)
from fastapi.responses import JSONResponse, StreamingResponse
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
import httpx
from pydantic import BaseModel, ConfigDict, Field


# ==============================================================================
# 1. DOMAIN EXCEPTIONS (RFC 7807)
# ==============================================================================
class QuotaExceededError(Exception):
    def __init__(self, tenant_id: str, limit: int) -> None:
        self.tenant_id = tenant_id
        self.limit = limit


# ==============================================================================
# 2. PURE ASGI MIDDLEWARE
# ==============================================================================
class ObservabilityMiddleware:
    def __init__(self, app: Any) -> None:
        self.app = app

    async def __call__(self, scope: dict, receive: Any, send: Any) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return
        start = time.perf_counter()
        req_id = str(uuid4())

        async def send_with_headers(message: dict) -> None:
            if message["type"] == "http.response.start":
                elapsed = (time.perf_counter() - start) * 1000
                headers = list(message.get("headers", []))
                headers.append((b"x-request-id", req_id.encode("ascii")))
                headers.append((b"x-latency-ms", f"{elapsed:.2f}".encode("ascii")))
                message["headers"] = headers
            await send(message)

        await self.app(scope, receive, send_with_headers)


# ==============================================================================
# 3. LIFESPAN & SHARED STATE
# ==============================================================================
@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.http_client = httpx.AsyncClient(timeout=httpx.Timeout(10.0))
    app.state.tenant_usage: dict[str, int] = {"acme": 0}
    app.state.audit_events: list[dict[str, Any]] = []
    yield
    await app.state.http_client.aclose()


# ==============================================================================
# 4. SCHEMAS (Pydantic v2)
# ==============================================================================
class CompletionRequest(BaseModel):
    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)

    model: Literal["gpt-4o-mini", "gemini-2.5-flash"] = "gemini-2.5-flash"
    prompt: str = Field(min_length=3, max_length=2000)
    max_tokens: int = Field(default=128, ge=1, le=4096)


class CompletionResponse(BaseModel):
    completion_id: UUID
    tenant_id: str
    model: str
    output_text: str
    tokens_used: int


# ==============================================================================
# 5. DEPENDENCY INJECTION (Auth + Tenant Quota)
# ==============================================================================
@dataclass(frozen=True)
class TenantContext:
    tenant_id: str
    tier: Literal["free", "enterprise"]
    max_requests: int


bearer = HTTPBearer(auto_error=False)


async def get_tenant_context(
    request: Request,
    creds: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer)],
) -> AsyncIterator[TenantContext]:
    if creds is None or creds.credentials != "sk_live_acme":
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid API key",
            headers={"WWW-Authenticate": "Bearer"},
        )
    ctx = TenantContext(tenant_id="acme", tier="enterprise", max_requests=2)
    usage = request.app.state.tenant_usage.get(ctx.tenant_id, 0)
    if usage >= ctx.max_requests:
        raise QuotaExceededError(tenant_id=ctx.tenant_id, limit=ctx.max_requests)
    yield ctx


def record_usage_audit(app_state: Any, tenant_id: str, completion_id: UUID) -> None:
    app_state.audit_events.append({"tenant_id": tenant_id, "completion_id": str(completion_id)})


# ==============================================================================
# 6. ROUTER & ENDPOINTS
# ==============================================================================
v1_router = APIRouter(prefix="/api/v1", tags=["gateway"])


@v1_router.post("/completions", response_model=CompletionResponse, status_code=201)
async def create_completion(
    payload: CompletionRequest,
    request: Request,
    background_tasks: BackgroundTasks,
    tenant: Annotated[TenantContext, Depends(get_tenant_context)],
) -> CompletionResponse:
    request.app.state.tenant_usage[tenant.tenant_id] += 1
    cid = uuid4()
    background_tasks.add_task(record_usage_audit, request.app.state, tenant.tenant_id, cid)
    return CompletionResponse(
        completion_id=cid,
        tenant_id=tenant.tenant_id,
        model=payload.model,
        output_text=f"[{payload.model}] Processed: {payload.prompt[:40]}",
        tokens_used=min(payload.max_tokens, 42),
    )


@v1_router.get("/completions/stream")
async def stream_completion(prompt: str = "Explain ASGI") -> StreamingResponse:
    async def sse_gen() -> AsyncIterator[str]:
        for idx, tok in enumerate(["ASGI", "enables", "high-concurrency", "streaming."]):
            yield f"event: delta\ndata: {json.dumps({'i': idx, 'token': tok})}\n\n"
            await asyncio.sleep(0.01)
        yield "event: done\ndata: [DONE]\n\n"

    return StreamingResponse(sse_gen(), media_type="text/event-stream")


@v1_router.websocket("/ws/events")
async def ws_events(ws: WebSocket) -> None:
    await ws.accept()
    try:
        while True:
            msg = await ws.receive_text()
            await ws.send_json({"echo": msg})
    except WebSocketDisconnect:
        pass


# ==============================================================================
# 7. APP ASSEMBLY
# ==============================================================================
app = FastAPI(title="AI & Webhook Gateway", version="1.0.0", lifespan=lifespan)
app.add_middleware(ObservabilityMiddleware)
app.include_router(v1_router)


@app.exception_handler(QuotaExceededError)
async def quota_handler(request: Request, exc: QuotaExceededError) -> JSONResponse:
    return JSONResponse(
        status_code=429,
        media_type="application/problem+json",
        content={
            "type": "https://gateway.example.com/errors/quota-exceeded",
            "title": "Tenant Quota Exceeded",
            "status": 429,
            "detail": f"Tenant '{exc.tenant_id}' exceeded limit of {exc.limit} requests.",
        },
    )


# ==============================================================================
# 8. SELF-CONTAINED VERIFICATION VIA ASGITransport
# ==============================================================================
async def verify_gateway() -> None:
    # Manually enter lifespan so app.state is initialized
    async with lifespan(app):
        transport = httpx.ASGITransport(app=app)
        async with httpx.AsyncClient(transport=transport, base_url="http://test") as client:
            headers = {"Authorization": "Bearer sk_live_acme"}

            # 1. Successful requests (quota = 2)
            r1 = await client.post("/api/v1/completions", json={"prompt": "Hello FastAPI"}, headers=headers)
            assert r1.status_code == 201, r1.text
            assert "x-request-id" in r1.headers
            print("1. POST /completions ->", r1.status_code, r1.json()["output_text"])

            r2 = await client.post("/api/v1/completions", json={"prompt": "Second call"}, headers=headers)
            assert r2.status_code == 201

            # 2. Third request triggers RFC 7807 QuotaExceededError (429)
            r3 = await client.post("/api/v1/completions", json={"prompt": "Over quota"}, headers=headers)
            assert r3.status_code == 429
            print("2. Quota exceeded ->", r3.status_code, r3.json()["title"])

            # 3. SSE token streaming
            async with client.stream("GET", "/api/v1/completions/stream") as stream_resp:
                events = [line async for line in stream_resp.aiter_lines() if line.startswith("data:")]
            print("3. SSE events received:", len(events))


if __name__ == "__main__":
    asyncio.run(verify_gateway())
```

---

## 🔬 9. Low-Level Internals: ASGI, `Dependant` DAG, `anyio` Threadpool & Streaming

FastAPI is an ergonomic layer built on top of **Starlette** (ASGI toolkit) and **Pydantic v2**. Understanding what happens between Uvicorn receiving TCP bytes and your endpoint returning JSON prevents event-loop stalls, threadpool exhaustion, and broken streaming responses.

### 9.1 Route Registration: `inspect.signature` → `Dependant` DAG Tree

At application startup (when `@app.post(...)` executes), FastAPI does **not** wait for the first HTTP request to figure out your dependencies:
1. `get_dependant()` calls `inspect.signature()` on your endpoint and recursively on every `Depends(...)` callable, building an immutable **`Dependant` DAG tree** (path params, query params, headers, body `SchemaValidator`, sub-dependencies, and security scopes).
2. At request time, `solve_dependencies()` traverses that pre-built `Dependant` tree, storing results in a per-request `dependency_cache` dict keyed by `(callable, security_scopes)`.
3. **`use_cache=True` (default)**: If both `get_current_user` and `get_tenant_quota` depend on `get_db_session`, `get_db_session` runs **once** per HTTP request. Passing `Depends(get_nonce, use_cache=False)` disables caching for that node.
4. **Generator Dependencies (`yield`)**: Wrapped in `AsyncExitStack` for the duration of the request. Note that in FastAPI 0.106+, `yield` dependency teardown runs **after** the response is generated *unless* `stream` / `BackgroundTasks` is involved—never hold a DB transaction open across a long SSE stream!

### 9.2 `def` vs `async def`: `anyio` `CapacityLimiter` (40-Thread Pool)

FastAPI handles synchronous `def` and asynchronous `async def` routes very differently:
- **`async def route()`**: Runs directly on the single **asyncio/uvloop event loop thread**. If you call *any* blocking I/O (`requests.get`, `time.sleep`, `psycopg2`, CPU-heavy Pandas/ML inference) inside `async def`, **every single concurrent request on that worker freezes** until it returns!
- **`def route()`**: FastAPI offloads the function via `anyio.to_thread.run_sync()` to AnyIO's default worker threadpool (`CapacityLimiter(40)`).
  - **Trap 1**: If 40 slow sync DB queries stall concurrently, the 41st sync `def` request (even `/health` if defined as `def`!) queues waiting for a thread! Always define `/healthz` as `async def`.
  - **Trap 2**: Sync `def` endpoints *cannot* be cancelled mid-flight by client disconnects (`asyncio.CancelledError` only interrupts `await` points).

### 9.3 `BaseHTTPMiddleware` Streaming Pitfall vs. Pure ASGI Middleware

Starlette's `BaseHTTPMiddleware` (`dispatch(request, call_next)`) is convenient, **but it has three notorious production hazards**:
1. **Buffers / Wraps Streaming Bodies**: `call_next(request)` wraps the response body in an internal `anyio.create_memory_object_stream` task group, adding latency, breaking `ContextVar` propagation across tasks in older versions, and causing `RuntimeError: No response returned` on client disconnects during SSE/StreamingResponse.
2. **Double-Reading Request Body**: Reading `await request.body()` inside `BaseHTTPMiddleware` exhausts the ASGI `receive` channel unless re-injected.
3. **Production Fix**: Write **pure ASGI middleware** (`async def __call__(self, scope, receive, send)`). Zero extra task groups, zero memory buffering, 3x faster under high RPS, and 100% compatible with WebSockets and SSE!

### 9.4 Server-Sent Events (SSE) & Reverse Proxy Buffering

In ASGI, `StreamingResponse(gen(), media_type="text/event-stream")` sends `http.response.start` followed by `http.response.body` chunks (`more_body=True`).
- **Nginx / ALB / Cloudflare Trap**: Reverse proxies buffer upstream responses by default (waiting for 4–8 KB before flushing to the browser), making LLM token streaming appear frozen and then dump all at once.
- **Fix**: Always include `headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"}` on SSE `StreamingResponse`s.

### 9.5 Uvicorn Multi-Worker Architecture (`--workers N` + `uvloop` + `httptools`)

- A single Uvicorn process runs **1 event loop** on **1 CPU core** (GIL-bound).
- In production containers, run `uvicorn app:app --workers 4 --loop uvloop --http httptools` (or Gunicorn with `UvicornWorker`). The master process binds the listening socket once and `fork()`s workers that share the socket via `SO_REUSEPORT`/accept.
- **Crucial**: `lifespan` (`@asynccontextmanager async def lifespan(app)`) runs **once per worker process**—never assume an in-memory `dict` or `Semaphore` inside `app.state` is shared across `--workers 4`! Use Redis for cross-worker state.

---

## 🚨 10. Production War Room: 5 Real-World FastAPI RCAs

### Incident 1: Total API Freeze Because of One `requests.get()` Inside `async def`
- **Symptom**: Whenever an external fraud API took 3 seconds to respond, P99 latency across *all* unrelated endpoints (`/login`, `/metrics`, `/orders`) spiked to 3+ seconds simultaneously.
- **Root Cause**: A developer wrote `async def score_order(): resp = requests.post(...)` — synchronous blocking `requests` inside an `async def` route. That blocked Uvicorn's single event loop thread for 3,000 ms on every call.
- **Forensics**: `PYTHONASYNCIODEBUG=1` logged `Executing <Task ...> took 3.012 seconds`; CPU usage was < 5% while all requests queued.
- **Permanent Fix**: Replace `requests` with a shared `httpx.AsyncClient` stored on `app.state` via `lifespan` (or mark legacy sync routes as `def`, not `async def`).

### Incident 2: `BaseHTTPMiddleware` Broke SSE Streaming & Leaked Tasks on Client Disconnect
- **Symptom**: LLM token streaming (`StreamingResponse`) worked locally in `curl` but hung or raised `anyio.EndOfStream` / `RuntimeError: No response returned` in production when mobile clients closed tabs mid-stream.
- **Root Cause**: A logging middleware subclassed Starlette's `BaseHTTPMiddleware`, which spawned an inner `anyio` task group around `call_next` and buffered/proxied chunks through a memory stream.
- **Forensics**: Stack traces pointed to `starlette/middleware/base.py` `coro()` inside `call_next`.
- **Permanent Fix**: Rewrote `ObservabilityMiddleware` as a **pure ASGI middleware** (`__call__(self, scope, receive, send)`) that intercepts `send` only to inject `x-request-id` on `http.response.start` and passes `http.response.body` chunks straight through.

### Incident 3: `anyio` 40-Thread Pool Exhaustion Caused `/healthz` Liveness Probe Failures
- **Symptom**: Kubernetes restarted pods with `Liveness probe failed: HTTP 503 / timeout` during traffic spikes, even though CPU was only 40%.
- **Root Cause**: `/healthz` was declared as `def healthz(): return {"ok": True}` (sync `def`), so it competed for AnyIO's 40-thread pool with 40 slow sync SQLAlchemy endpoints!
- **Forensics**: `anyio.to_thread.current_default_thread_limiter().statistics()` showed `tasks_waiting > 120` and `total_tokens == 40`.
- **Permanent Fix**: Changed `/healthz` and `/readyz` to `async def` (bypassing the threadpool completely), and migrated heavy DB routes to `asyncpg`/`sqlalchemy.ext.asyncio`.

### Incident 4: `yield` DB Dependency Held Connection Open for Entire 45-Second SSE Stream
- **Symptom**: Postgres `max_connections` (100) was exhausted during concurrent LLM streaming, causing `QueuePool limit of size 5 overflow 10 reached` errors.
- **Root Cause**: The SSE endpoint injected `db: AsyncSession = Depends(get_db)` (`yield` dependency) just to check auth at the start of the request, then returned `StreamingResponse(token_generator())`. FastAPI kept `get_db()` suspended (holding the DB connection checked out) until the 45-second stream finished!
- **Forensics**: `pg_stat_activity` showed 95 `idle in transaction` connections held by FastAPI workers.
- **Permanent Fix**: Resolve auth/DB checks inside a short-lived `async with session_factory() as db:` block *before* returning `StreamingResponse`, or exit the `yield` dependency before streaming.

### Incident 5: In-Memory Rate Limiter Bypassed Under `--workers 4`
- **Symptom**: A tenant configured for `100 req/min` successfully sent `~400 req/min` in production.
- **Root Cause**: Rate-limit counters were stored in a Python `dict` inside `app.state` initialized in `lifespan`. With `uvicorn --workers 4`, each worker process had its own independent memory space and `app.state`.
- **Forensics**: Logging `os.getpid()` in responses showed round-robin distribution across 4 PIDs, each counting up to 100 independently.
- **Permanent Fix**: Move shared rate-limit/quota state to Redis (`INCR` + `EXPIRE` or Lua token bucket) using `redis.asyncio` initialized in `lifespan`.

---

## 🛠️ 11. 16 Technical Deep-Dive Scenarios (Heavily Commented Code)

### Scenario 1: Pure ASGI Middleware (Zero Buffering, WebSocket-Safe, Sub-Microsecond Overhead)

```python
import time
import uuid
from starlette.types import ASGIApp, Message, Receive, Scope, Send


class PureAsgiTimingMiddleware:
    """Pure ASGI middleware: never buffers StreamingResponse bodies and works
    for both 'http' and 'websocket' scopes without BaseHTTPMiddleware overhead.
    """

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        req_id = str(uuid.uuid4())
        t0 = time.perf_counter()

        async def send_wrapper(message: Message) -> None:
            if message["type"] == "http.response.start":
                headers = list(message.get("headers", []))
                elapsed_ms = f"{(time.perf_counter() - t0) * 1000:.2f}".encode("ascii")
                headers.append((b"x-request-id", req_id.encode("ascii")))
                headers.append((b"x-process-time-ms", elapsed_ms))
                message = {**message, "headers": headers}
            await send(message)

        await self.app(scope, receive, send_wrapper)
```

### Scenario 2: Tuning `anyio` Default Threadpool `CapacityLimiter` at Startup

```python
from contextlib import asynccontextmanager
import anyio
from fastapi import FastAPI


@asynccontextmanager
async def tuned_lifespan(app: FastAPI):
    """Increase AnyIO's sync-route threadpool from 40 to 100 threads if you
    still run legacy blocking sync libraries (e.g., boto3, lxml, pandas).
    """
    limiter = anyio.to_thread.current_default_thread_limiter()
    limiter.total_tokens = 100
    yield
```

### Scenario 3: Request Body Size Limit Guard (Pure ASGI `413 Payload Too Large`)

```python
from starlette.responses import JSONResponse
from starlette.types import ASGIApp, Message, Receive, Scope, Send


class MaxBodySizeMiddleware:
    """Reject oversized payloads early (checking both Content-Length and streamed
    bytes) before Pydantic allocates memory to parse them.
    """

    def __init__(self, app: ASGIApp, max_bytes: int = 2 * 1024 * 1024) -> None:
        self.app = app
        self.max_bytes = max_bytes

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        total_read = 0

        async def bounded_receive() -> Message:
            nonlocal total_read
            msg = await receive()
            if msg["type"] == "http.request":
                total_read += len(msg.get("body", b""))
                if total_read > self.max_bytes:
                    raise ValueError("PayloadTooLarge")
            return msg

        try:
            await self.app(scope, bounded_receive, send)
        except ValueError as exc:
            if str(exc) == "PayloadTooLarge":
                resp = JSONResponse({"detail": "Payload too large"}, status_code=413)
                await resp(scope, receive, send)
                return
            raise
```

### Scenario 4: `ORJSONResponse` Default for 5–10x Faster JSON Serialization

```python
from fastapi import FastAPI
from fastapi.responses import ORJSONResponse


# Use Rust-backed orjson globally so large list[dict] / datetime responses
# serialize without stdlib json's Python-loop bottleneck.
fast_app = FastAPI(default_response_class=ORJSONResponse)


@fast_app.get("/items")
async def list_items() -> list[dict]:
    return [{"id": i, "active": True} for i in range(100)]
```

### Scenario 5: Custom `APIRoute` Subclass for Automatic Per-Route SLA Logging & Gzip Decoding

```python
import time
from typing import Callable
from fastapi import APIRouter, Request, Response
from fastapi.routing import APIRoute


class TimedRoute(APIRoute):
    """Wrap every endpoint handler in this router with precision timing."""

    def get_route_handler(self) -> Callable:
        original_handler = super().get_route_handler()

        async def timed_handler(request: Request) -> Response:
            t0 = time.perf_counter()
            response = await original_handler(request)
            response.headers["X-Handler-Ms"] = f"{(time.perf_counter() - t0) * 1000:.2f}"
            return response

        return timed_handler


timed_router = APIRouter(route_class=TimedRoute)
```

### Scenario 6: Streaming Large CSV/NDJSON Export Without `MemoryError`

```python
import asyncio
from typing import AsyncIterator
from fastapi import APIRouter
from fastapi.responses import StreamingResponse

export_router = APIRouter()


@export_router.get("/exports/events.ndjson")
async def export_events_ndjson() -> StreamingResponse:
    """Stream 100k rows incrementally in chunks with Content-Disposition attachment."""

    async def row_generator() -> AsyncIterator[bytes]:
        for i in range(100):
            yield f'{{"id": {i}, "status": "ok"}}\n'.encode("utf-8")
            if i % 25 == 0:
                await asyncio.sleep(0)  # Yield control to event loop

    return StreamingResponse(
        row_generator(),
        media_type="application/x-ndjson",
        headers={"Content-Disposition": 'attachment; filename="events.ndjson"'},
    )
```

### Scenario 7: Detecting Client Disconnects Mid-Stream (`await request.is_disconnected()`)

```python
import asyncio
from fastapi import APIRouter, Request
from fastapi.responses import StreamingResponse

sse_router = APIRouter()


@sse_router.get("/sse/ticker")
async def ticker_stream(request: Request) -> StreamingResponse:
    """Stop expensive upstream work immediately if the browser closes the tab."""

    async def event_gen():
        tick = 0
        while True:
            if await request.is_disconnected():
                break
            tick += 1
            yield f"data: {tick}\n\n"
            await asyncio.sleep(0.5)

    return StreamingResponse(
        event_gen(),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"},
    )
```

### Scenario 8: Global `RequestValidationError` Handler Returning RFC 7807 `problem+json`

```python
from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse


def register_rfc7807_validation_handler(app: FastAPI) -> None:
    @app.exception_handler(RequestValidationError)
    async def validation_problem_handler(request: Request, exc: RequestValidationError) -> JSONResponse:
        # Strip raw 'input' so secrets/PII never echo back in 422 error responses
        safe_errors = [
            {"loc": list(err["loc"]), "msg": err["msg"], "type": err["type"]}
            for err in exc.errors()
        ]
        return JSONResponse(
            status_code=422,
            media_type="application/problem+json",
            content={
                "type": "https://api.example.com/errors/validation",
                "title": "Request Validation Failed",
                "status": 422,
                "instance": str(request.url.path),
                "errors": safe_errors,
            },
        )
```

### Scenario 9: Parameterized Class Dependency (`__call__`) for Reusable RBAC Scopes

```python
from fastapi import Depends, HTTPException, Header, status


class RequireRole:
    """Callable class dependency: Depends(RequireRole('admin'))"""

    def __init__(self, required_role: str) -> None:
        self.required_role = required_role

    async def __call__(self, x_user_role: str = Header(default="viewer")) -> str:
        if x_user_role != self.required_role:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail=f"Role '{self.required_role}' required",
            )
        return x_user_role


# Usage: @app.delete("/users/{id}", dependencies=[Depends(RequireRole("admin"))])
```

### Scenario 10: `ContextVar` Correlation-ID Propagation Across Async Tasks & Logs

```python
from contextvars import ContextVar
import uuid
from starlette.types import ASGIApp, Receive, Scope, Send

request_id_ctx: ContextVar[str] = ContextVar("request_id", default="-")


class CorrelationIdMiddleware:
    """Store X-Request-ID in a ContextVar so every logger/httpx call in the
    async call tree can read request_id_ctx.get() without passing it manually.
    """

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        req_id = str(uuid.uuid4())
        token = request_id_ctx.set(req_id)
        try:
            await self.app(scope, receive, send)
        finally:
            request_id_ctx.reset(token)
```

### Scenario 11: `BackgroundTasks` vs. Bounded Async Queue (When Not to Use `BackgroundTasks`)

```python
from fastapi import BackgroundTasks, FastAPI

bg_app = FastAPI()


def write_audit_metric(tenant_id: str, action: str) -> None:
    """Fast, fire-and-forget non-critical work is fine in BackgroundTasks.
    CRITICAL work (billing, emails, webhooks) must go to Celery/ARQ/SQS because
    BackgroundTasks are lost if the pod restarts!
    """
    _ = (tenant_id, action)


@bg_app.post("/actions")
async def record_action(tenant_id: str, bg: BackgroundTasks) -> dict:
    bg.add_task(write_audit_metric, tenant_id, "login")
    return {"accepted": True}
```

### Scenario 12: Separate `/healthz` (Liveness) vs `/readyz` (Readiness) Probes

```python
from fastapi import APIRouter, HTTPException, Request, status

probe_router = APIRouter(tags=["probes"])


@probe_router.get("/healthz")
async def liveness() -> dict[str, str]:
    """Liveness MUST be async def and do zero external I/O so Kubernetes
    doesn't kill-loop pods during transient Redis/DB blips.
    """
    return {"status": "alive"}


@probe_router.get("/readyz")
async def readiness(request: Request) -> dict[str, str]:
    """Readiness checks downstream pools so K8s removes the pod from Service endpoints."""
    pool_ok = getattr(request.app.state, "db_ready", True)
    if not pool_ok:
        raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail="DB not ready")
    return {"status": "ready"}
```

### Scenario 13: Streaming Multipart File Upload (`UploadFile`) Without Buffering to RAM

```python
import hashlib
from fastapi import APIRouter, HTTPException, UploadFile

upload_router = APIRouter()


@upload_router.post("/files/hash")
async def hash_uploaded_file(file: UploadFile, max_mb: int = 10) -> dict:
    """UploadFile uses SpooledTemporaryFile (spills to disk >1 MB).
    Read in 64 KB chunks so a 500 MB upload never OOMs the worker.
    """
    hasher = hashlib.sha256()
    total = 0
    limit = max_mb * 1024 * 1024

    while chunk := await file.read(65_536):
        total += len(chunk)
        if total > limit:
            raise HTTPException(status_code=413, detail=f"File exceeds {max_mb} MB limit")
        hasher.update(chunk)

    return {"filename": file.filename, "bytes": total, "sha256": hasher.hexdigest()}
```

### Scenario 14: `Depends(use_cache=False)` for Non-Idempotent Per-Call Generators

```python
import uuid
from fastapi import Depends, FastAPI

nonce_app = FastAPI()


def next_trace_span() -> str:
    return str(uuid.uuid4())


@nonce_app.get("/dual-span")
async def dual_span(
    span_a: str = Depends(next_trace_span, use_cache=False),
    span_b: str = Depends(next_trace_span, use_cache=False),
) -> dict:
    # With use_cache=False, span_a != span_b!
    return {"span_a": span_a, "span_b": span_b, "distinct": span_a != span_b}
```

### Scenario 15: `response_model` Field Filtering & `response_model_exclude_none=True`

```python
from fastapi import FastAPI
from pydantic import BaseModel

dto_app = FastAPI()


class InternalUser(BaseModel):
    id: int
    email: str
    password_hash: str
    nickname: str | None = None


class PublicUser(BaseModel):
    id: int
    email: str
    nickname: str | None = None


@dto_app.get("/users/me", response_model=PublicUser, response_model_exclude_none=True)
async def get_me() -> InternalUser:
    # FastAPI validates/strips password_hash using PublicUser's Rust SchemaSerializer
    return InternalUser(id=1, email="a@b.com", password_hash="$argon2id$...", nickname=None)
```

### Scenario 16: `app.dependency_overrides` in Pytest for Clean Zero-Mock Testing

```python
from fastapi import Depends, FastAPI
import httpx


def get_payment_gateway():
    raise RuntimeError("Real payment gateway should not be called in unit tests!")


pay_app = FastAPI()


@pay_app.post("/charge")
async def charge(gw=Depends(get_payment_gateway)) -> dict:
    return {"charged": gw.charge(100)}


async def run_isolated_override_test() -> dict:
    class FakeGateway:
        def charge(self, cents: int) -> int:
            return cents

    pay_app.dependency_overrides[get_payment_gateway] = lambda: FakeGateway()
    try:
        async with httpx.AsyncClient(transport=httpx.ASGITransport(app=pay_app), base_url="http://test") as c:
            r = await c.post("/charge")
            return r.json()
    finally:
        pay_app.dependency_overrides.clear()
```

---

## 📊 12. Complete FastAPI Production Reference Tables

### 12.1 `def` vs `async def` vs `BackgroundTasks` Execution Matrix

| Handler Signature | Runs On | Safe for Blocking I/O? | Safe for `await`? | Throughput Bottleneck |
| :--- | :--- | :--- | :--- | :--- |
| `async def endpoint()` | Event loop thread | **NO** (freezes all requests!) | **Yes** | Event loop CPU / `json` serialization |
| `def endpoint()` | `anyio` threadpool (40 threads) | **Yes** | No | Threadpool saturation (40 concurrent) |
| `BackgroundTasks` (sync `def`) | `anyio` threadpool *after* response | **Yes** | No | Lost on pod crash/restart |
| `BackgroundTasks` (`async def`) | Event loop *after* response | **NO** | **Yes** | Lost on pod crash/restart |

### 12.2 Production Uvicorn / Gunicorn Launch Flags

| Flag | Recommended Value | Purpose |
| :--- | :--- | :--- |
| `--workers` | `min(4, cpu_cores)` (or 1 per K8s pod) | Multi-process parallelism across CPU cores |
| `--loop` | `uvloop` (Linux/macOS) | Cython `libuv` event loop (~2x faster than `asyncio`) |
| `--http` | `httptools` | C-based HTTP/1.1 parser (faster than `h11`) |
| `--timeout-keep-alive` | `65` (if behind AWS ALB 60s) | Must be **>** LB idle timeout on *server* side to avoid 502s! |
| `--limit-concurrency` | `1000` (optional shed load) | Returns `503` instead of OOMing under extreme spike |
| `--proxy-headers` | Enabled behind trusted LB | Respects `X-Forwarded-For` / `X-Forwarded-Proto` |

---

## ⚙️ 13. Advanced ASGI: WebSocket Managers, OpenAPI Customization & Rate Limiting

### 13.1 WebSocket Broadcast & Slow-Consumer Backpressure

In a multi-client WebSocket room, if Client B has a slow mobile connection and you `await ws.send_json(...)` sequentially inside a loop over all connected clients, **Client B stalls broadcasts to every other client**!
- **Production Pattern**: Give each WebSocket client a bounded `asyncio.Queue(maxsize=64)` and a dedicated sender task. On broadcast, use `queue.put_nowait(msg)` — if `asyncio.QueueFull` occurs, either drop stale ticks or disconnect the slow consumer cleanly.

### 13.2 OpenAPI 3.1 Security Schemes & Production Docs Gating

In production public APIs, exposing `/docs` (Swagger UI) and `/openapi.json` leaks your entire internal route surface. Gate them behind environment settings: `docs_url=None if settings.is_prod else "/docs"`, or mount them behind an admin auth dependency.

---

## 🛠️ 14. Additional Deep-Dive Scenarios (17–32)

### Scenario 17: Backpressure-Safe WebSocket Broadcast Manager (Per-Client Bounded Queue)

```python
import asyncio
from fastapi import WebSocket


class SafeBroadcastManager:
    """Isolate slow WebSocket consumers using per-client bounded queues so one
    stalled TCP connection never blocks broadcasts to healthy clients.
    """

    def __init__(self, max_queue: int = 64) -> None:
        self.max_queue = max_queue
        self._clients: dict[WebSocket, asyncio.Queue[dict]] = {}

    async def connect(self, ws: WebSocket) -> asyncio.Task:
        await ws.accept()
        q: asyncio.Queue[dict] = asyncio.Queue(maxsize=self.max_queue)
        self._clients[ws] = q
        return asyncio.create_task(self._sender_loop(ws, q))

    async def _sender_loop(self, ws: WebSocket, q: asyncio.Queue[dict]) -> None:
        try:
            while True:
                msg = await q.get()
                await ws.send_json(msg)
        except Exception:
            self.disconnect(ws)

    def disconnect(self, ws: WebSocket) -> None:
        self._clients.pop(ws, None)

    def broadcast_nowait(self, payload: dict) -> int:
        dropped = 0
        for ws, q in list(self._clients.items()):
            try:
                q.put_nowait(payload)
            except asyncio.QueueFull:
                dropped += 1
        return dropped
```

### Scenario 18: `Annotated` Reusable Dependencies & Query/Header Validation

```python
from typing import Annotated
from fastapi import APIRouter, Depends, Header, Query

annot_router = APIRouter()


async def get_pagination(
    limit: Annotated[int, Query(ge=1, le=100)] = 20,
    cursor: Annotated[str | None, Query(max_length=128)] = None,
) -> tuple[int, str | None]:
    return limit, cursor


PaginationDep = Annotated[tuple[int, str | None], Depends(get_pagination)]
TenantHeader = Annotated[str, Header(alias="X-Tenant-ID", min_length=3, max_length=32)]


@annot_router.get("/records")
async def list_records(page: PaginationDep, tenant_id: TenantHeader) -> dict:
    limit, cursor = page
    return {"tenant": tenant_id, "limit": limit, "cursor": cursor}
```

### Scenario 19: Raw Body HMAC Webhook Verification (Reading `request.body()` Safely)

```python
import hashlib
import hmac
from fastapi import Depends, HTTPException, Header, Request, status


async def verify_stripe_like_hmac(
    request: Request,
    x_signature: str = Header(..., alias="X-Signature"),
) -> bytes:
    """Verify HMAC-SHA256 over the exact raw request bytes before Pydantic parses JSON."""
    raw_body = await request.body()
    secret = b"whsec_super_secret"
    expected = hmac.new(secret, raw_body, hashlib.sha256).hexdigest()
    if not hmac.compare_digest(expected, x_signature):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid webhook signature")
    return raw_body
```

### Scenario 20: Gating `/docs` & `/openapi.json` in Production Environments

```python
from fastapi import FastAPI


def create_env_aware_app(is_prod: bool) -> FastAPI:
    """Disable Swagger/ReDoc/OpenAPI schema endpoints in production."""
    return FastAPI(
        title="Core Billing API",
        docs_url=None if is_prod else "/docs",
        redoc_url=None if is_prod else "/redoc",
        openapi_url=None if is_prod else "/openapi.json",
    )
```

### Scenario 21: `ETag` Conditional `GET` (`304 Not Modified`) for Bandwidth Reduction

```python
import hashlib
from fastapi import APIRouter, Header, Response

etag_router = APIRouter()


@etag_router.get("/catalog/summary")
async def get_catalog(response: Response, if_none_match: str | None = Header(default=None)):
    payload = b'{"version": 42, "items": ["a", "b", "c"]}'
    etag = f'"{hashlib.sha256(payload).hexdigest()[:16]}"'
    if if_none_match == etag:
        return Response(status_code=304, headers={"ETag": etag})
    return Response(content=payload, media_type="application/json", headers={"ETag": etag})
```

### Scenario 22: Custom `JSONResponse` with `Cache-Control` & Security Headers Middleware

```python
from starlette.types import ASGIApp, Message, Receive, Scope, Send


class SecurityHeadersMiddleware:
    """Pure ASGI middleware injecting standard OWASP HTTP security headers."""

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        async def send_with_headers(message: Message) -> None:
            if message["type"] == "http.response.start":
                headers = list(message.get("headers", []))
                headers.extend(
                    [
                        (b"x-content-type-options", b"nosniff"),
                        (b"x-frame-options", b"DENY"),
                        (b"strict-transport-security", b"max-age=63072000; includeSubDomains"),
                    ]
                )
                message = {**message, "headers": headers}
            await send(message)

        await self.app(scope, receive, send_with_headers)
```

### Scenario 23: `CORSMiddleware` Strict Configuration (Avoiding `*` + `allow_credentials=True` Trap)

```python
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware


def configure_strict_cors(app: FastAPI, allowed_origins: list[str]) -> None:
    """Never combine allow_origins=['*'] with allow_credentials=True (browsers reject it
    and Starlette reflects arbitrary Origin headers, creating a CSRF-like hole!).
    """
    app.add_middleware(
        CORSMiddleware,
        allow_origins=allowed_origins,  # e.g. ["https://app.example.com"]
        allow_credentials=True,
        allow_methods=["GET", "POST", "PUT", "PATCH", "DELETE"],
        allow_headers=["Authorization", "Content-Type", "X-Request-ID"],
        max_age=3600,
    )
```

### Scenario 24: `GZipMiddleware` for Compressing Large JSON Payloads (>1 KB)

```python
from fastapi import FastAPI
from fastapi.middleware.gzip import GZipMiddleware


def enable_gzip(app: FastAPI) -> None:
    """Compress responses >= 1000 bytes when client sends Accept-Encoding: gzip.
    Note: Disable/skip compression on SSE streams if your proxy buffers gzip!
    """
    app.add_middleware(GZipMiddleware, minimum_size=1000, compresslevel=5)
```

### Scenario 25: `TrustedHostMiddleware` Against HTTP `Host` Header Poisoning

```python
from fastapi import FastAPI
from fastapi.middleware.trustedhost import TrustedHostMiddleware


def enable_host_validation(app: FastAPI) -> None:
    """Reject requests with spoofed Host headers (prevents password-reset link poisoning)."""
    app.add_middleware(TrustedHostMiddleware, allowed_hosts=["api.example.com", "*.internal.local", "test"])
```

### Scenario 26: Graceful Shutdown Drain (`lifespan` + Active Request Counter)

```python
import asyncio
from contextlib import asynccontextmanager
from fastapi import FastAPI


@asynccontextmanager
async def draining_lifespan(app: FastAPI):
    app.state.in_flight = 0
    yield
    # Wait up to 10s for in-flight background coroutines before closing DB/HTTP pools
    for _ in range(20):
        if app.state.in_flight == 0:
            break
        await asyncio.sleep(0.5)
```

### Scenario 27: `APIRouter` Versioning (`/api/v1` vs `/api/v2`) with Shared Prefix & Tags

```python
from fastapi import APIRouter, FastAPI


def mount_versioned_routers(app: FastAPI) -> None:
    v1 = APIRouter(prefix="/api/v1", tags=["v1"])
    v2 = APIRouter(prefix="/api/v2", tags=["v2"])

    @v1.get("/status")
    async def status_v1() -> dict:
        return {"api": "v1", "deprecated": True}

    @v2.get("/status")
    async def status_v2() -> dict:
        return {"api": "v2", "deprecated": False}

    app.include_router(v1)
    app.include_router(v2)
```

### Scenario 28: `Form(...)` + `File(...)` Mixed Multipart Endpoint

```python
from typing import Annotated
from fastapi import APIRouter, File, Form, UploadFile

form_router = APIRouter()


@form_router.post("/documents")
async def upload_with_metadata(
    title: Annotated[str, Form(min_length=1, max_length=120)],
    document: Annotated[UploadFile, File()],
) -> dict:
    """Combine form fields with an uploaded file in a single multipart/form-data POST."""
    head = await document.read(128)
    return {"title": title, "filename": document.filename, "preview_bytes": len(head)}
```

### Scenario 29: `FileResponse` & Range-Aware Static Artifact Download

```python
from pathlib import Path
from fastapi import APIRouter, HTTPException
from fastapi.responses import FileResponse

dl_router = APIRouter()


@dl_router.get("/reports/{report_id}.pdf")
async def download_report(report_id: str) -> FileResponse:
    """Stream a file from disk using Starlette's async file sender (zero RAM buffering)."""
    safe_name = Path(report_id).name  # Prevent path traversal (../../etc/passwd)
    file_path = Path("/var/app/reports") / f"{safe_name}.pdf"
    if not file_path.is_file():
        raise HTTPException(status_code=404, detail="Report not found")
    return FileResponse(path=file_path, media_type="application/pdf", filename=file_path.name)
```

### Scenario 30: `status.HTTP_202_ACCEPTED` Async Job Pattern with `Location` Polling Header

```python
import uuid
from fastapi import APIRouter, Response, status

jobs_router = APIRouter()


@jobs_router.post("/jobs/reindex", status_code=status.HTTP_202_ACCEPTED)
async def start_reindex(response: Response) -> dict:
    """Return 202 Accepted + Location header pointing to the job status endpoint."""
    job_id = str(uuid.uuid4())
    response.headers["Location"] = f"/api/v1/jobs/{job_id}"
    return {"job_id": job_id, "status": "queued"}
```

### Scenario 31: `Response` Cookie Attributes (`HttpOnly`, `Secure`, `SameSite=lax`)

```python
from fastapi import APIRouter, Response

auth_router = APIRouter()


@auth_router.post("/session/login")
async def set_secure_session_cookie(response: Response) -> dict:
    response.set_cookie(
        key="sid",
        value="opaque-session-token",
        httponly=True,     # Inaccessible to document.cookie (XSS mitigation)
        secure=True,       # HTTPS only
        samesite="lax",    # CSRF mitigation
        max_age=3600,
    )
    return {"logged_in": True}
```

### Scenario 32: `pydantic-settings` + `lru_cache` Dependency Injection for Clean Test Overrides

```python
from functools import lru_cache
from fastapi import Depends, FastAPI
from pydantic_settings import BaseSettings


class AppConfig(BaseSettings):
    service_name: str = "gateway"
    max_retries: int = 3


@lru_cache
def get_config() -> AppConfig:
    return AppConfig()


cfg_app = FastAPI()


@cfg_app.get("/config")
async def read_cfg(cfg: AppConfig = Depends(get_config)) -> dict:
    return {"service": cfg.service_name, "max_retries": cfg.max_retries}
```

---

## 🧭 15. Middleware Execution Order, Idempotency & Scenarios 33–42

### 15.1 Starlette Middleware LIFO Registration Order

In Starlette/FastAPI, `app.add_middleware(M)` wraps the *existing* app stack:
```python
app.add_middleware(A)  # Runs SECOND on request, FIRST on response
app.add_middleware(B)  # Runs FIRST on request, SECOND on response (outermost!)
```
- **Rule of Thumb**: Register `TrustedHostMiddleware` and `CORSMiddleware` **last** (outermost) so preflight `OPTIONS` requests and invalid-host rejections short-circuit before auth, logging, or rate-limiting middleware run!

---

### Scenario 33: Idempotency-Key Middleware / Dependency for Safe Payment Retries

```python
from fastapi import Depends, HTTPException, Header


class InMemoryIdempotencyStore:
    def __init__(self) -> None:
        self._seen: dict[str, dict] = {}

    def get(self, key: str) -> dict | None:
        return self._seen.get(key)

    def save(self, key: str, response_body: dict) -> None:
        self._seen[key] = response_body


IDEMPOTENCY_STORE = InMemoryIdempotencyStore()


async def require_idempotency_key(
    idempotency_key: str = Header(..., alias="Idempotency-Key", min_length=8),
) -> str:
    if len(idempotency_key) > 64:
        raise HTTPException(status_code=400, detail="Idempotency-Key too long")
    return idempotency_key
```

### Scenario 34: Sliding-Window Rate Limiter Dependency (Redis-Ready Pattern)

```python
import time
from collections import defaultdict, deque
from fastapi import HTTPException, Request, status


class SlidingWindowLimiter:
    """In-memory per-worker sliding-window limiter (swap deque for Redis ZSET in multi-worker prod)."""

    def __init__(self, max_requests: int = 10, window_sec: float = 60.0) -> None:
        self.max_requests = max_requests
        self.window_sec = window_sec
        self._hits: dict[str, deque[float]] = defaultdict(deque)

    async def __call__(self, request: Request) -> None:
        client_ip = request.client.host if request.client else "unknown"
        now = time.monotonic()
        q = self._hits[client_ip]
        while q and (now - q[0]) > self.window_sec:
            q.popleft()
        if len(q) >= self.max_requests:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Rate limit exceeded",
                headers={"Retry-After": str(int(self.window_sec))},
            )
        q.append(now)
```

### Scenario 35: `SecurityScopes` OAuth2 Fine-Grained Permission Dependency

```python
from fastapi import Depends, HTTPException, status
from fastapi.security import SecurityScopes


async def enforce_scopes(
    security_scopes: SecurityScopes,
    token_scopes: list[str] | None = None,
) -> list[str]:
    """Validate that a decoded JWT's scopes satisfy all route-level Security(scopes=[...])."""
    granted = set(token_scopes or [])
    for required in security_scopes.scopes:
        if required not in granted:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail=f"Missing required scope: {required}",
            )
    return list(granted)
```

### Scenario 36: `lifespan` Startup Warmup (Pre-Compiling ML Models & DB Pools)

```python
from contextlib import asynccontextmanager
from fastapi import FastAPI


@asynccontextmanager
async def warmup_lifespan(app: FastAPI):
    """Run one-time warmup (DB pool ping, model weights load, TypeAdapter warmup)
    BEFORE Uvicorn begins accepting TCP traffic on port 8000.
    """
    app.state.model_ready = True
    try:
        yield
    finally:
        app.state.model_ready = False
```

### Scenario 37: `CustomOpenAPI` Schema Injection (Adding Global `BearerAuth` & Server URLs)

```python
from fastapi import FastAPI
from fastapi.openapi.utils import get_openapi


def attach_custom_openapi(app: FastAPI) -> None:
    def custom_openapi():
        if app.openapi_schema:
            return app.openapi_schema
        schema = get_openapi(title=app.title, version=app.version, routes=app.routes)
        schema.setdefault("components", {}).setdefault("securitySchemes", {})["BearerAuth"] = {
            "type": "http",
            "scheme": "bearer",
            "bearerFormat": "JWT",
        }
        app.openapi_schema = schema
        return schema

    app.openapi = custom_openapi  # type: ignore[method-assign]
```

### Scenario 38: Handling `asyncio.CancelledError` Cleanly in Long-Running Endpoints

```python
import asyncio
from fastapi import APIRouter

cancel_router = APIRouter()


@cancel_router.get("/compute/cancellable")
async def cancellable_task() -> dict:
    """When a client disconnects or Uvicorn shuts down, asyncio cancels the task.
    Perform cleanup in finally, and ALWAYS re-raise CancelledError!
    """
    try:
        await asyncio.sleep(0.1)
        return {"completed": True}
    except asyncio.CancelledError:
        # Release any manual locks/temp resources here, then re-raise!
        raise
```

### Scenario 39: `Sub-Application` Mounting (`app.mount("/admin", admin_app)`)

```python
from fastapi import FastAPI


def build_mounted_apps() -> FastAPI:
    """Isolate admin APIs with separate OpenAPI docs, middleware, and auth."""
    root = FastAPI(title="Public API")
    admin = FastAPI(title="Internal Admin API")

    @admin.get("/stats")
    async def admin_stats() -> dict:
        return {"workers": 4}

    root.mount("/admin", admin)
    return root
```

### Scenario 40: `Response` Status Override Inside Endpoint (`201` Created vs `200` OK Upsert)

```python
from fastapi import APIRouter, Response, status

upsert_router = APIRouter()


@upsert_router.put("/configs/{key}")
async def upsert_config(key: str, value: str, response: Response) -> dict:
    """Dynamically set 201 Created on insert vs 200 OK on update."""
    created = key not in {"existing_key"}
    response.status_code = status.HTTP_201_CREATED if created else status.HTTP_200_OK
    return {"key": key, "value": value, "created": created}
```

### Scenario 41: `PlainTextResponse` for Prometheus `/metrics` Scrape Endpoint

```python
from fastapi import APIRouter
from fastapi.responses import PlainTextResponse

metrics_router = APIRouter()


@metrics_router.get("/metrics", response_class=PlainTextResponse)
async def prometheus_metrics() -> str:
    """Emit Prometheus text exposition format without JSON escaping."""
    return "# HELP http_requests_total Total HTTP requests\n# TYPE http_requests_total counter\nhttp_requests_total 42\n"
```

### Scenario 42: `Query(alias="filter[status]")` for Bracketed Query Parameters (JSON:API)

```python
from typing import Annotated
from fastapi import APIRouter, Query

filter_router = APIRouter()


@filter_router.get("/orders")
async def filter_orders(
    status_filter: Annotated[str | None, Query(alias="filter[status]")] = None,
) -> dict:
    """Support bracketed query parameters like /orders?filter[status]=paid."""
    return {"status_filter": status_filter}
```

---

### Scenario 43: `request.state` (Per-Request) vs `app.state` (Per-Worker) Isolation

```python
from fastapi import APIRouter, Request

state_router = APIRouter()


@state_router.get("/state-demo")
async def inspect_scopes(request: Request) -> dict:
    """request.state lives only for a single HTTP request (set by middleware/auth);
    app.state lives for the entire worker process lifespan (DB pools, httpx clients).
    """
    request.state.trace_tag = "req-scoped"
    worker_pool_ready = getattr(request.app.state, "db_ready", True)
    return {"trace_tag": request.state.trace_tag, "worker_pool_ready": worker_pool_ready}
```

### Scenario 44: WebSocket Subprotocol Negotiation & Clean Policy Close Codes (`1008`)

```python
from fastapi import APIRouter, WebSocket, status

ws_router = APIRouter()


@ws_router.websocket("/ws/secure")
async def secure_ws(ws: WebSocket) -> None:
    """Validate token from query/headers before accept(); reject with 1008 Policy Violation."""
    token = ws.query_params.get("token")
    if token != "valid-ws-token":
        await ws.close(code=status.WS_1008_POLICY_VIOLATION, reason="Unauthorized")
        return
    await ws.accept(subprotocol="json.v1")
    await ws.send_json({"connected": True})
    await ws.close(code=status.WS_1000_NORMAL_CLOSURE)
```

---

### 12.3 FastAPI Parameter Source & Status Code Quick Reference

| Annotation | Source in HTTP Request | Example |
| :--- | :--- | :--- |
| `Path(...)` | URL path segment | `/users/{user_id}` |
| `Query(...)` | URL query string | `?limit=20&offset=0` |
| `Header(...)` | HTTP request headers (auto-converts `_` to `-`) | `X-Request-ID` |
| `Cookie(...)` | `Cookie:` header key | `sid=...` |
| `Body(...)` / `BaseModel` | JSON request body (validated in Rust) | `{"prompt": "hi"}` |
| `Form(...)` / `File(...)` | `application/x-www-form-urlencoded` or `multipart/form-data` | File uploads |
| `Depends(...)` | Sub-dependency DAG node (cached per request by default) | DB session, Auth user |

| HTTP Status | Constant | When to Return |
| :--- | :--- | :--- |
| `200 OK` | `status.HTTP_200_OK` | Standard read/update success |
| `201 Created` | `status.HTTP_201_CREATED` | Resource created (`POST` / upsert insert) |
| `202 Accepted` | `status.HTTP_202_ACCEPTED` | Async background job queued (+ `Location` header) |
| `204 No Content` | `status.HTTP_204_NO_CONTENT` | `DELETE` success (must return empty body!) |
| `401 Unauthorized` | `status.HTTP_401_UNAUTHORIZED` | Missing/invalid credentials (+ `WWW-Authenticate`) |
| `403 Forbidden` | `status.HTTP_403_FORBIDDEN` | Authenticated, but lacks RBAC/scope permission |
| `422 Unprocessable Entity` | `status.HTTP_422_UNPROCESSABLE_ENTITY` | Pydantic schema/validation failure |
| `429 Too Many Requests` | `status.HTTP_429_TOO_MANY_REQUESTS` | Rate limit or quota exceeded (+ `Retry-After`) |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 15: HTTP Clients](15_http_clients_requests_httpx_aiohttp.md) | [Module 17: Flask & Django ➡️](17_flask_and_django_web_frameworks.md) |
| :--- | :---: | ---: |
