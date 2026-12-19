| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 13: Visualization](13_matplotlib_seaborn_plotly_visualization.md) | [Module 15: HTTP Clients ➡️](15_http_clients_requests_httpx_aiohttp.md) |
| :--- | :---: | ---: |

# 🛡️ Module 14: Pydantic v2 — Data Validation, Serialization & Settings Management

### Detailed Plain-English Explanation

**What it is & what problem it solves:**
In Python, when your program receives data from the outside world—such as JSON from a web API, form submissions, or environment variables—Python does not automatically check whether the data has the right shape or types. Even if you write type hints like `age: int`, Python ignores them at runtime and will happily let a string like `"abc"` slip through until your program crashes later.

**Pydantic v2** solves this by acting as a strict, high-speed gatekeeper at the boundary of your application. You define a Python class describing the exact shape and rules of your data, and Pydantic automatically checks, converts, and cleans incoming data before your business logic ever touches it. **`pydantic-settings`** extends this same idea to application configuration (database URLs, API keys, feature flags), loading them from environment variables or `.env` files and failing immediately at startup if anything is missing or invalid.

**Key Technical Terms Defined:**
- **Type Hint:** An annotation in Python code (like `price: float`) that states what kind of value a variable or field is expected to hold. Python itself treats these as documentation, whereas Pydantic enforces them at runtime.
- **Data Validation:** Checking that incoming data meets your rules (for example, an email looks like an email, a quantity is greater than zero, and required fields are not missing).
- **Type Coercion:** Automatically converting compatible values into the expected type—for example, turning the string `"42"` into the integer `42`, or an ISO date string into a Python `datetime` object.
- **Serialization / Deserialization:** *Deserialization* means turning raw text or bytes (like a JSON string) into structured Python objects. *Serialization* is the reverse: turning Python objects back into JSON strings or dictionaries to send over a network or save to disk.
- **`pydantic-core` (Rust Engine):** The underlying engine of Pydantic v2, written in the Rust programming language and compiled to native machine code, which makes validation and JSON parsing 5x–50x faster than pure Python.
- **JSON Schema:** A standardized JSON format that describes the structure, types, and constraints of your data—used to automatically generate API documentation (like Swagger/OpenAPI).
- **Environment Variables & `.env` Files:** Key-value settings stored outside your source code (in the operating system or a local `.env` file) so sensitive credentials and environment-specific settings stay separate from your code.

### For Java Developers

> **For Java Developers**: Think of **Pydantic v2** as **Jackson (`ObjectMapper`) + Jakarta Bean Validation (`@Valid`, `@NotNull`, `@Size`) + Lombok (`@Data`, `@Builder`) + MapStruct** fused into a single, Rust-accelerated library, and **`pydantic-settings`** as Spring Boot's **`@ConfigurationProperties` + `@Validated`**.

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [How to Do It WITHOUT Pydantic (Pure Python) & Why We Need It](#2-how-to-do-it-without-pydantic-pure-python--why-we-need-it)
3. [Pydantic v2 Architecture & Internals (`pydantic-core` in Rust)](#3-pydantic-v2-architecture--internals-pydantic-core-in-rust)
4. [`BaseModel`, `Field`, `ConfigDict` & `Annotated` Reusable Types](#4-basemodel-field-configdict--annotated-reusable-types)
5. [Custom Validators, Serializers & `@computed_field`](#5-custom-validators-serializers--computed_field)
6. [Discriminated Unions, Generics & `TypeAdapter`](#6-discriminated-unions-generics--typeadapter)
7. [`pydantic-settings` (`BaseSettings`) for Production Configuration](#7-pydantic-settings-basesettings-for-production-configuration)
8. [Performance & Feature Comparison (`dataclasses` vs `TypedDict` vs `attrs` vs `Pydantic v2` vs `msgspec`)](#8-performance--feature-comparison)
9. [Final Real-Time Project: Multi-Tenant FinTech Payment Webhook & Config Engine](#9-final-real-time-project-multi-tenant-fintech-payment-webhook--config-engine)

---

## 1. Big-Picture Java-to-Python Mental Model

In Java, data binding and validation are usually split across two or three libraries:
1. **Jackson** (`ObjectMapper.readValue(json, OrderDto.class)`) handles JSON $\leftrightarrow$ POJO/Record deserialization and serialization.
2. **Jakarta Bean Validation / Hibernate Validator** (`@NotBlank`, `@Min(1)`, `@Email`, `@Valid`) validates the object graph *after* Jackson constructs it.
3. **Spring Boot `@ConfigurationProperties`** binds environment variables and `application.yml` into typed config beans.

In Python, **type hints (`x: int`) are ignored at runtime by the interpreter**. `def f(x: int)` will happily accept `"hello"` unless something enforces it. **Pydantic v2** turns Python type hints into a compiled Rust validation & serialization schema.

### Library Overview & Input/Output (I/O) Signatures

| Library | Primary Purpose | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- |
| **`pydantic` (v2)** | Runtime type validation, coercion, JSON/dict serialization, JSON Schema generation | `dict`, JSON `str` / `bytes`, Python objects (`from_attributes=True`), string-valued dicts (`model_validate_strings`) | Validated `BaseModel` instance, `dict` (`model_dump`), JSON `str` (`model_dump_json`), JSON Schema `dict` (`model_json_schema`), or `ValidationError` |
| **`pydantic-settings`** | Twelve-Factor App configuration loading & validation | `os.environ`, `.env` files, Docker/K8s secret files, CLI args, init kwargs, custom TOML/YAML sources | Immutable/validated `BaseSettings` instance (or `ValidationError` on startup — fail-fast!) |

### Java $\leftrightarrow$ Pydantic v2 Translation Table

| Java (Jackson + Bean Validation + Spring) | Python (`pydantic` v2 + `pydantic-settings`) | Notes |
| :--- | :--- | :--- |
| `record UserDto(...)` / `@Data class UserDto` | `class User(BaseModel): ...` | `frozen=True` makes it immutable like a Java `record` |
| `objectMapper.readValue(jsonStr, User.class)` | `User.model_validate_json(json_str)` | Parses JSON & validates in **one Rust pass** (no intermediate `dict`) |
| `objectMapper.convertValue(map, User.class)` | `User.model_validate(data_dict)` | Validates Python `dict` or ORM object (`from_attributes=True`) |
| `objectMapper.writeValueAsString(user)` | `user.model_dump_json()` | Serializes directly to JSON `str` in Rust |
| `@JsonProperty("user_id")` | `Field(alias="user_id")` or `AliasChoices` | Supports separate `validation_alias` and `serialization_alias` |
| `@JsonIgnore` | `Field(exclude=True)` | Excluded from `model_dump()` / `model_dump_json()` |
| `@JsonTypeInfo` + `@JsonSubTypes` | `Annotated[Union[A, B], Field(discriminator="type")]` | O(1) tagged union dispatch |
| `@NotNull`, `@Min(1)`, `@Size(min=3, max=50)` | `Field(ge=1)`, `Field(min_length=3, max_length=50)` | Built into `pydantic-core` Rust constraints |
| `@Pattern(regexp = "...")` | `Field(pattern=r"...")` | Compiled regex in Rust (`regex` crate) |
| Custom `ConstraintValidator<A, T>` | `@field_validator` / `Annotated[T, AfterValidator(fn)]` | Reusable across models via `Annotated` |
| Cross-field `@AssertTrue` / Class-level validator | `@model_validator(mode="after")` | Accesses `self` after all fields are validated |
| `@ConfigurationProperties(prefix = "app")` | `class AppSettings(BaseSettings): model_config = SettingsConfigDict(env_prefix="APP_")` | Reads env vars, `.env`, secrets dir automatically |

---

## 2. How to Do It WITHOUT Pydantic (Pure Python) & Why We Need It

Before adopting Pydantic, let's see what happens if you try to validate incoming API payloads or configuration using only Python's standard library (`dataclasses`, `json`, `os.environ`, `typing`).

### Pure Python Approach (No External Libraries)

```python
from dataclasses import dataclass, field
from datetime import datetime
from decimal import Decimal
import json
import os
from typing import Any


@dataclass
class LineItem:
    sku: str
    quantity: int
    unit_price: Decimal

    def __post_init__(self) -> None:
        if not isinstance(self.sku, str) or len(self.sku.strip()) < 3:
            raise ValueError("sku must be a string with at least 3 characters")
        if not isinstance(self.quantity, int) or isinstance(self.quantity, bool) or self.quantity <= 0:
            raise ValueError("quantity must be a positive integer")
        if not isinstance(self.unit_price, Decimal):
            # Manual coercion from string/float
            self.unit_price = Decimal(str(self.unit_price))
        if self.unit_price <= 0:
            raise ValueError("unit_price must be > 0")


@dataclass
class OrderPure:
    order_id: str
    customer_email: str
    created_at: datetime
    items: list[LineItem] = field(default_factory=list)

    @classmethod
    def from_json(cls, raw_json: str) -> "OrderPure":
        data: dict[str, Any] = json.loads(raw_json)
        # 1. Manual key checking (fails on the FIRST error, hides remaining 5 errors!)
        if "order_id" not in data:
            raise ValueError("Missing order_id")
        if "@" not in str(data.get("customer_email", "")):
            raise ValueError("Invalid customer_email")

        # 2. Manual datetime parsing
        created_at = datetime.fromisoformat(data["created_at"])

        # 3. Manual nested object construction
        raw_items = data.get("items", [])
        if not isinstance(raw_items, list) or not raw_items:
            raise ValueError("items must be a non-empty list")
        items = [
            LineItem(
                sku=item["sku"],
                quantity=item["quantity"],
                unit_price=Decimal(str(item["unit_price"])),
            )
            for item in raw_items
        ]
        return cls(
            order_id=str(data["order_id"]),
            customer_email=data["customer_email"],
            created_at=created_at,
            items=items,
        )
```

### Why Pure Python Breaks Down in Production

1. **Fail-Fast Instead of Error Aggregation**: Pure Python raises on the *first* `ValueError`. A client sending 4 bad fields gets 1 error per round trip. Pydantic collects **all** validation errors across nested lists and dicts with exact JSON paths (e.g. `('items', 2, 'quantity')`).
2. **Boilerplate Explosion**: Every nested `dataclass` requires hand-written `from_dict` / `to_dict` / `__post_init__` logic. `dataclasses.asdict()` does not serialize `datetime`, `Decimal`, `UUID`, or `Enum` to JSON-compatible strings.
3. **`bool` is a subclass of `int` in Python**: `isinstance(True, int)` evaluates to `True`! Pure Python code routinely has subtle bugs where `quantity=True` passes `isinstance(x, int)` checks.
4. **No OpenAPI / JSON Schema Generation**: Frameworks like FastAPI rely on Pydantic to auto-generate Swagger/OpenAPI 3.1 schemas. Pure `dataclasses` cannot emit rich JSON Schema constraints (`minLength`, `pattern`, `discriminator`) out of the box.
5. **Slow Pure-Python Loops**: Validating 50,000 nested records in pure Python loops is 10x–40x slower than Pydantic v2's compiled Rust core.

---

## 3. Pydantic v2 Architecture & Internals (`pydantic-core` in Rust)

Pydantic v1 (2018–2023) ran validation entirely in Python. **Pydantic v2** (2023+) was rewritten from the ground up with a Rust engine called **`pydantic-core`** (bound to CPython via `PyO3`).

```mermaid
flowchart TD
    classDef py fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef ir fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef rust fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    PY["Your Python Code: class Order(BaseModel) with id: UUID, amount: Annotated[Decimal, Field(gt=0)]"]:::py
    BUILDER["Python Schema Builder (_generate_schema.py): Inspects type hints, Annotated metadata, Field(), validators -> CoreSchema dict (IR)"]:::ir

    subgraph RUST["pydantic-core (Rust / PyO3)"]
        VAL["SchemaValidator (Rust tree of validators + jiter JSON parser)"]:::rust
        SER["SchemaSerializer (Rust tree of serializers, direct JSON writer via serde_json / ryu / itoa)"]:::rust
    end

    PY -->|"Class Creation (__init_subclass__ / metaclass)"| BUILDER
    BUILDER -->|"Compiled ONCE at class definition time"| RUST
```

### Key Internal Mechanics

1. **Two-Phase Lifecycle**:
   - **Schema Compilation (Class Definition Time)**: When Python executes `class Order(BaseModel): ...`, Pydantic's metaclass (`ModelMetaclass`) inspects annotations, resolves forward references, and builds a `CoreSchema` tree. It passes that `CoreSchema` to Rust, which constructs a compiled `SchemaValidator` and `SchemaSerializer` attached to `Order.__pydantic_validator__` and `Order.__pydantic_serializer__`.
   - **Validation/Serialization (Runtime)**: Calling `Order(...)` or `Order.model_validate_json(raw)` hands control to Rust immediately.
2. **Direct JSON Parsing (`jiter`)**: `model_validate_json()` does **not** call Python's `json.loads()` to allocate intermediate Python `dict`/`list` objects. Rust parses the JSON bytes directly into the target `BaseModel` fields using `jiter` (a fast Rust JSON iterator), cutting memory allocations and latency dramatically.
3. **Lax vs. Strict Mode**:
   - **Lax (default)**: Coerces compatible types safely (e.g., `"42"` $\to$ `42`, `"2026-01-01T00:00:00Z"` $\to$ `datetime`, `1` $\to$ `True`? Yes in lax mode for `bool`, `"true"` $\to$ `True`).
   - **Strict (`strict=True` or `model_validate(..., strict=True)`)**: Rejects `"42"` for an `int` field. Note: `model_validate_json()` still parses JSON strings into `datetime`/`UUID`/`Decimal` even in strict mode because JSON has no native `datetime` or `UUID` type!
4. **Structured `ValidationError`**: Every failure produces a list of `ErrorDetails` dicts via `exc.errors()`:
   - `type`: machine-readable error code (e.g. `'greater_than'`, `'string_too_short'`)
   - `loc`: tuple path to the failing field (e.g. `('items', 0, 'quantity')`)
   - `msg`: human-readable message
   - `input`: the offending input value

### Inspecting Internals & `ValidationError`

```python
from datetime import datetime
from decimal import Decimal
from uuid import UUID
from pydantic import BaseModel, Field, ValidationError


class Payment(BaseModel):
    payment_id: UUID
    amount: Decimal = Field(gt=Decimal("0"), max_digits=12, decimal_places=2)
    paid_at: datetime


# 1. Direct JSON validation (parsed in Rust without json.loads)
raw_json = '{"payment_id": "550e8400-e29b-41d4-a716-446655440000", "amount": "199.95", "paid_at": "2026-05-01T10:30:00Z"}'
payment = Payment.model_validate_json(raw_json)
print("Validated:", repr(payment))
print("JSON out :", payment.model_dump_json())

# 2. Structured error inspection
bad_json = '{"payment_id": "not-a-uuid", "amount": "-5.00", "paid_at": "yesterday"}'
try:
    Payment.model_validate_json(bad_json)
except ValidationError as exc:
    print(f"Caught {exc.error_count()} errors:")
    for err in exc.errors(include_url=False):
        print(f"  loc={err['loc']} | type={err['type']} | msg={err['msg']}")
```

---

## 4. `BaseModel`, `Field`, `ConfigDict` & `Annotated` Reusable Types

In Java, you might create a custom annotation `@ValidCurrency` or `@PositiveMoney` so you don't repeat `@DecimalMin("0.01") @Digits(integer=10, fraction=2)` on 40 DTOs. In Python/Pydantic v2, **`typing.Annotated`** is the idiomatic way to build reusable, composable domain types.

### Key `Field` & `ConfigDict` Options

- **`ConfigDict`**:
  - `extra="forbid"` (like Jackson `DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES = true`): rejects unexpected JSON keys. Default is `"ignore"`.
  - `frozen=True`: makes instances immutable and hashable (like Java `record`).
  - `str_strip_whitespace=True`: automatically `.strip()`s all `str` fields.
  - `populate_by_name=True`: allows passing either the Python field name *or* the `alias` when constructing in Python.
  - `from_attributes=True`: enables `Model.model_validate(orm_obj)` to read attributes (`orm_obj.id`) instead of dict keys (`orm_obj["id"]`).
- **`AliasChoices` & `AliasPath`**:
  - `validation_alias=AliasChoices("user_id", "userId", AliasPath("meta", "uid"))` handles messy legacy APIs that send snake_case, camelCase, or nested fields!

### Runnable Example: `Annotated` Domain Types, `ConfigDict` & Aliases

```python
from datetime import datetime, timezone
from decimal import Decimal
from typing import Annotated
from pydantic import (
    AfterValidator,
    AliasChoices,
    AliasPath,
    BaseModel,
    ConfigDict,
    Field,
    PlainSerializer,
)


def ensure_utc(dt: datetime) -> datetime:
    """Normalize naive datetimes to UTC, or convert aware datetimes to UTC."""
    if dt.tzinfo is None:
        return dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc)


def normalize_currency(code: str) -> str:
    code = code.strip().upper()
    if code not in {"USD", "EUR", "GBP", "INR"}:
        raise ValueError(f"Unsupported currency code: {code}")
    return code


# Reusable domain types using Annotated (like custom Jakarta Bean Validation annotations)
CurrencyCode = Annotated[
    str,
    Field(min_length=3, max_length=3, description="ISO-4217 3-letter currency code"),
    AfterValidator(normalize_currency),
]

PositiveMoney = Annotated[
    Decimal,
    Field(gt=Decimal("0"), max_digits=14, decimal_places=2),
    # Serialize Decimal as a string in JSON to preserve exact precision (never float!)
    PlainSerializer(lambda v: f"{v:.2f}", return_type=str, when_used="json"),
]

UtcTimestamp = Annotated[datetime, AfterValidator(ensure_utc)]


class InvoiceRequest(BaseModel):
    model_config = ConfigDict(
        extra="forbid",              # Reject unknown fields (strict API contract)
        str_strip_whitespace=True,   # Trim whitespace on all strings
        populate_by_name=True,       # Accept both field name and alias
        frozen=True,                 # Immutable like a Java record
    )

    invoice_id: str = Field(
        validation_alias=AliasChoices("invoice_id", "invoiceId", AliasPath("header", "id")),
        serialization_alias="invoiceId",
        min_length=5,
    )
    currency: CurrencyCode
    subtotal: PositiveMoney
    issued_at: UtcTimestamp
    internal_trace_id: str | None = Field(default=None, exclude=True)  # Never serialized


# Accepts nested header.id from legacy client
legacy_payload = {
    "header": {"id": "  INV-2026-001  "},
    "currency": " usd ",
    "subtotal": "1499.50",
    "issued_at": "2026-05-01T12:00:00+05:30",
    "internal_trace_id": "trace-secret-99",
}

inv = InvoiceRequest.model_validate(legacy_payload)
print("Parsed:", inv)
print("JSON (by_alias=True):", inv.model_dump_json(by_alias=True))
```

---

## 5. Custom Validators, Serializers & `@computed_field`

### Validator Modes & Execution Order

Pydantic v2 provides 4 validator modes:

| Mode | When It Runs | Input Type | Use Case |
| :--- | :--- | :--- | :--- |
| **`before`** | *Before* Pydantic's internal type parsing | Raw `Any` (e.g., `str`, `dict`, `None`) | Pre-processing messy input (e.g., splitting `"a,b,c"` into `["a", "b", "c"]`) |
| **`after`** (default) | *After* Pydantic parses & validates the type | Strongly typed (`int`, `datetime`, `self`) | Business rules (e.g., `start_date < end_date`, checksum validation) |
| **`wrap`** | Wraps Pydantic's inner validator (`handler(value)`) | Raw `Any` + `ValidatorFunctionWrapHandler` | Fallback on error, logging, or pre+post logic in one function |
| **`plain`** | *Replaces* Pydantic's built-in validation entirely | Raw `Any` | Custom parsing for exotic types |

### Runnable Example: `@field_validator`, `@model_validator`, `@computed_field` & `@field_serializer`

```python
from datetime import date
from decimal import Decimal
from typing import Self
from pydantic import (
    BaseModel,
    Field,
    computed_field,
    field_serializer,
    field_validator,
    model_validator,
)


class BookingRange(BaseModel):
    guest_name: str = Field(min_length=2)
    check_in: date
    check_out: date
    nightly_rate: Decimal = Field(gt=0)
    tags: list[str] = Field(default_factory=list)
    loyalty_card: str | None = None

    # 1. Before-validator: accept comma-separated string OR list[str]
    @field_validator("tags", mode="before")
    @classmethod
    def split_tags(cls, v: object) -> object:
        if isinstance(v, str):
            return [item.strip() for item in v.split(",") if item.strip()]
        return v

    # 2. Cross-field validation (runs after all individual fields are valid)
    @model_validator(mode="after")
    def validate_dates(self) -> Self:
        if self.check_out <= self.check_in:
            raise ValueError("check_out must be strictly after check_in")
        return self

    # 3. Computed field: included in model_dump() / model_dump_json() and JSON Schema
    @computed_field
    @property
    def nights(self) -> int:
        return (self.check_out - self.check_in).days

    @computed_field
    @property
    def total_price(self) -> Decimal:
        return self.nightly_rate * self.nights

    # 4. Field serializer: mask sensitive loyalty card on output
    @field_serializer("loyalty_card", when_used="json")
    def mask_loyalty_card(self, v: str | None) -> str | None:
        if v is None or len(v) < 4:
            return v
        return f"****-{v[-4:]}"


booking = BookingRange.model_validate(
    {
        "guest_name": "Alice",
        "check_in": "2026-06-10",
        "check_out": "2026-06-14",
        "nightly_rate": "225.00",
        "tags": "vip, late-checkout, ocean-view",
        "loyalty_card": "987654321098",
    }
)
print("Nights:", booking.nights, "Total:", booking.total_price)
print("Serialized JSON:", booking.model_dump_json(indent=2))
```

---

## 6. Discriminated Unions, Generics & `TypeAdapter`

### 1. Discriminated Unions (O(1) Polymorphic Deserialization)

In Java Jackson, polymorphic JSON uses `@JsonTypeInfo(use = Id.NAME, property = "type")` + `@JsonSubTypes`.
In Pydantic, a plain `Union[A, B, C]` tries `A`, then `B`, then `C` sequentially (O(N) and produces confusing error messages if all fail). Adding `Field(discriminator="event_type")` makes Pydantic inspect `event_type` first and jump directly to the matching model in **O(1)**.

### 2. `TypeAdapter` (Validating Non-`BaseModel` Types)

What if an API returns a top-level JSON array `[{"id": 1}, {"id": 2}]`, or you want to validate a `dict[str, User]` without wrapping it in a dummy `BaseModel`? Use **`TypeAdapter`**.
> **Performance Tip**: Instantiate `TypeAdapter(...)` **once at module level** (not inside a loop or request handler), because creating a `TypeAdapter` compiles a new Rust `SchemaValidator`.

### Runnable Example: Discriminated Unions, Generic Models & `TypeAdapter`

```python
from typing import Annotated, Generic, Literal, TypeVar, Union
from pydantic import BaseModel, Field, TypeAdapter

T = TypeVar("T")


class EmailNotification(BaseModel):
    channel: Literal["email"]
    recipient_email: str
    subject: str


class SmsNotification(BaseModel):
    channel: Literal["sms"]
    phone_e164: str = Field(pattern=r"^\+[1-9]\d{6,14}$")


class WebhookNotification(BaseModel):
    channel: Literal["webhook"]
    url: str
    secret_header: str


# O(1) Discriminated Union
Notification = Annotated[
    Union[EmailNotification, SmsNotification, WebhookNotification],
    Field(discriminator="channel"),
]


# Generic API Envelope (like Java's ApiResponse<T>)
class ApiResponse(BaseModel, Generic[T]):
    status: Literal["ok", "error"]
    request_id: str
    data: T


# Compile TypeAdapter ONCE at module level
NotificationBatchAdapter = TypeAdapter(list[Notification])

raw_batch = """
[
  {"channel": "email", "recipient_email": "dev@acme.com", "subject": "Deploy OK"},
  {"channel": "sms", "phone_e164": "+14155552671"}
]
"""

notifications = NotificationBatchAdapter.validate_json(raw_batch)
envelope = ApiResponse[list[Notification]](
    status="ok",
    request_id="req-789",
    data=notifications,
)
print(envelope.model_dump_json(indent=2))
```

---

## 7. `pydantic-settings` (`BaseSettings`) for Production Configuration

### Java Equivalent & Without-Library Comparison

In Spring Boot, you write `@ConfigurationProperties(prefix = "db")` with `@Validated` and `@NotBlank`, and Spring binds `DB_HOST`, `application.yml`, and command-line flags automatically.

**Without `pydantic-settings`**, Python developers write fragile code like:
```python
DB_PORT = int(os.environ.get("DB_PORT", "5432"))  # Crashes with ValueError if "abc"
DEBUG = os.environ.get("DEBUG", "false").lower() == "true"  # Silent bug on "1" or "yes"
# Missing required API_KEY isn't caught until 3 hours later when a user hits /checkout!
```

**With `pydantic-settings`**:
- **Fail-Fast at Startup**: Missing or malformed env vars raise `ValidationError` before the server binds a port.
- **Priority Order** (highest to lowest):
  1. Arguments passed to `Settings(...)` constructor (great for unit tests!)
  2. CLI arguments (if `cli_parse_args=True`)
  3. Environment variables (`os.environ`)
  4. `.env` file (`env_file=".env"`)
  5. Secrets directory (`secrets_dir="/run/secrets"` for Docker/Kubernetes mounted secrets)
  6. Default values in class definition
- **`SecretStr`**: Masks secrets in `repr()`, `str()`, and logs (`SecretStr('**********')`), requiring explicit `.get_secret_value()` when passing to a DB driver or HTTP client.

### Runnable Example: Nested `BaseSettings` with `env_nested_delimiter` & `@lru_cache`

```python
from functools import lru_cache
import os
from pydantic import BaseModel, Field, SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class DatabaseConfig(BaseModel):
    host: str = "localhost"
    port: int = Field(default=5432, ge=1, le=65535)
    name: str = "app_db"
    password: SecretStr

    @property
    def dsn(self) -> str:
        return f"postgresql+asyncpg://app:{self.password.get_secret_value()}@{self.host}:{self.port}/{self.name}"


class RedisConfig(BaseModel):
    url: str = "redis://localhost:6379/0"
    pool_size: int = Field(default=20, ge=1)


class AppSettings(BaseSettings):
    model_config = SettingsConfigDict(
        env_prefix="APP_",
        env_nested_delimiter="__",   # APP_DB__HOST maps to settings.db.host
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
        frozen=True,
    )

    environment: str = Field(default="dev", pattern=r"^(dev|staging|prod)$")
    debug: bool = False
    db: DatabaseConfig
    redis: RedisConfig = Field(default_factory=RedisConfig)


@lru_cache(maxsize=1)
def get_settings() -> AppSettings:
    """Singleton accessor (easy to override in pytest with get_settings.cache_clear())."""
    return AppSettings()


# Simulate environment variables in-process for runnable demo
os.environ["APP_ENVIRONMENT"] = "prod"
os.environ["APP_DEBUG"] = "false"
os.environ["APP_DB__HOST"] = "pg-prod.internal"
os.environ["APP_DB__PASSWORD"] = "super-secret-pg-pass"

settings = get_settings()
print("Env:", settings.environment)
print("DB Host:", settings.db.host)
# Notice password is masked automatically when printing settings!
print("Repr (safe to log):", repr(settings))
```

---

## 8. Performance & Feature Comparison

| Feature / Metric | `dataclasses` (Stdlib) | `TypedDict` (Stdlib) | `attrs` | `Pydantic v2` | `msgspec` |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Runtime Type Validation** | No (static only) | No (static only) | Optional (`validators`) | **Yes (Rust `pydantic-core`)** | **Yes (C extension)** |
| **Type Coercion** | No | No | Manual converters | **Yes (Lax & Strict)** | Strict-focused |
| **Direct JSON $\to$ Object** | No (`json.loads` + manual) | No | No (needs `cattrs`) | **Yes (`model_validate_json`)** | **Yes (`msgspec.json.decode`)** |
| **JSON Schema / OpenAPI** | No | No | No | **Built-in (OpenAPI 3.1)** | Built-in |
| **Ecosystem Integration** | Universal | Typing | Moderate | **Standard (FastAPI, LangChain, Prefect)** | High-throughput microservices |
| **Relative Speed (JSON $\to$ Validated Obj)** | ~1x (manual) / N/A | N/A | ~1.5x (with `cattrs`) | **~5x–20x vs Pydantic v1** | **~2x–5x faster than Pydantic v2** |

> **Rule of Thumb**: Use **Pydantic v2** as your default for APIs, configs, LLM structured outputs, and domain boundaries. Use `dataclasses(slots=True)` for internal trusted hot-path objects where validation already happened at the system boundary.

---

## 9. Final Real-Time Project: Multi-Tenant FinTech Payment Webhook & Config Engine

### Project Goal
Build a production-grade, self-contained **Payment Webhook Ingestion & Configuration Engine** that:
1. Loads application configuration via **`BaseSettings`** (with `SecretStr`, nested `WebhookSecurityConfig`, and `env_nested_delimiter`).
2. Validates incoming webhook batches using **`TypeAdapter`** and a **Discriminated Union** (`CardPaymentEvent`, `AchTransferEvent`, `RefundEvent`).
3. Enforces domain invariants via **`Annotated`** types (`CurrencyCode`, `PositiveAmount`, `UtcTimestamp`) and **`@model_validator`**.
4. Handles partial batch failures cleanly: valid events are processed and serialized with **PII masking** (`@field_serializer`), while invalid events are routed to a structured **Dead-Letter Queue (DLQ)** payload containing exact `ValidationError` locations.

### Complete Runnable Implementation

```python
"""
Multi-Tenant FinTech Payment Webhook & Configuration Engine
Requires: pip install pydantic pydantic-settings
"""

from datetime import datetime, timezone
from decimal import Decimal
import json
import os
from typing import Annotated, Any, Literal, Self, Union
from uuid import UUID

from pydantic import (
    AfterValidator,
    BaseModel,
    ConfigDict,
    Field,
    PlainSerializer,
    SecretStr,
    TypeAdapter,
    ValidationError,
    computed_field,
    field_serializer,
    model_validator,
)
from pydantic_settings import BaseSettings, SettingsConfigDict


# ==============================================================================
# 1. CONFIGURATION LAYER (pydantic-settings)
# ==============================================================================
class WebhookSecurityConfig(BaseModel):
    hmac_secret: SecretStr
    max_skew_seconds: int = Field(default=300, ge=30, le=3600)
    allowed_tenants: set[str] = Field(default_factory=lambda: {"tenant_us", "tenant_eu"})


class EngineSettings(BaseSettings):
    model_config = SettingsConfigDict(
        env_prefix="FINTECH_",
        env_nested_delimiter="__",
        frozen=True,
        extra="ignore",
    )

    service_name: str = "payment-webhook-engine"
    environment: Literal["dev", "staging", "prod"] = "dev"
    security: WebhookSecurityConfig


# ==============================================================================
# 2. REUSABLE DOMAIN TYPES (Annotated)
# ==============================================================================
def _normalize_currency(value: str) -> str:
    code = value.strip().upper()
    if code not in {"USD", "EUR", "GBP"}:
        raise ValueError(f"Unsupported settlement currency: {code}")
    return code


def _normalize_utc(dt: datetime) -> datetime:
    if dt.tzinfo is None:
        return dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc)


CurrencyCode = Annotated[str, Field(min_length=3, max_length=3), AfterValidator(_normalize_currency)]
PositiveAmount = Annotated[
    Decimal,
    Field(gt=Decimal("0"), max_digits=14, decimal_places=2),
    PlainSerializer(lambda d: f"{d:.2f}", return_type=str, when_used="json"),
]
UtcTimestamp = Annotated[datetime, AfterValidator(_normalize_utc)]


# ==============================================================================
# 3. DISCRIMINATED UNION WEBHOOK EVENTS
# ==============================================================================
class BaseWebhookEvent(BaseModel):
    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True, frozen=True)

    event_id: UUID
    tenant_id: str = Field(min_length=3, max_length=64)
    occurred_at: UtcTimestamp
    amount: PositiveAmount
    currency: CurrencyCode


class CardPaymentEvent(BaseWebhookEvent):
    event_type: Literal["card.payment"]
    card_last4: str = Field(pattern=r"^\d{4}$")
    card_network: Literal["visa", "mastercard", "amex"]
    cardholder_email: str = Field(pattern=r"^[^@\s]+@[^@\s]+\.[^@\s]+$")

    @field_serializer("cardholder_email", when_used="json")
    def mask_email(self, email: str) -> str:
        local, domain = email.split("@", 1)
        masked_local = local[0] + "***" if len(local) > 1 else "***"
        return f"{masked_local}@{domain}"


class AchTransferEvent(BaseWebhookEvent):
    event_type: Literal["ach.transfer"]
    routing_number: str = Field(pattern=r"^\d{9}$")
    account_number: str = Field(min_length=6, max_length=17)

    @field_serializer("account_number", when_used="json")
    def mask_account(self, acct: str) -> str:
        return f"{'*' * (len(acct) - 4)}{acct[-4:]}"


class RefundEvent(BaseWebhookEvent):
    event_type: Literal["payment.refund"]
    original_event_id: UUID
    reason: str = Field(min_length=5, max_length=200)
    partial_refund: bool = False
    original_amount: PositiveAmount

    @model_validator(mode="after")
    def check_refund_cap(self) -> Self:
        if self.amount > self.original_amount:
            raise ValueError("Refund amount cannot exceed original_amount")
        if self.partial_refund and self.amount == self.original_amount:
            raise ValueError("partial_refund=True requires amount < original_amount")
        return self

    @computed_field
    @property
    def remaining_amount(self) -> Decimal:
        return self.original_amount - self.amount


WebhookEvent = Annotated[
    Union[CardPaymentEvent, AchTransferEvent, RefundEvent],
    Field(discriminator="event_type"),
]

# Compile TypeAdapter once for single-event validation
WebhookEventAdapter = TypeAdapter(WebhookEvent)


# ==============================================================================
# 4. BATCH INGESTION PROCESSOR WITH DEAD-LETTER QUEUE (DLQ)
# ==============================================================================
class DlqRecord(BaseModel):
    index: int
    raw_payload: dict[str, Any]
    errors: list[dict[str, Any]]


class BatchIngestionReport(BaseModel):
    processed_count: int
    dlq_count: int
    processed_events: list[WebhookEvent]
    dlq_records: list[DlqRecord]


def ingest_webhook_batch(raw_json_array: str, settings: EngineSettings) -> BatchIngestionReport:
    raw_items: list[dict[str, Any]] = json.loads(raw_json_array)
    processed: list[WebhookEvent] = []
    dlq: list[DlqRecord] = []

    for idx, item in enumerate(raw_items):
        try:
            event = WebhookEventAdapter.validate_python(item)
            if event.tenant_id not in settings.security.allowed_tenants:
                raise ValueError(f"Unauthorized tenant_id: {event.tenant_id}")
            processed.append(event)
        except ValidationError as exc:
            dlq.append(
                DlqRecord(
                    index=idx,
                    raw_payload=item,
                    errors=[
                        {"loc": list(e["loc"]), "type": e["type"], "msg": e["msg"]}
                        for e in exc.errors(include_url=False)
                    ],
                )
            )
        except ValueError as exc:
            dlq.append(
                DlqRecord(
                    index=idx,
                    raw_payload=item,
                    errors=[{"loc": ["tenant_id"], "type": "authorization_error", "msg": str(exc)}],
                )
            )

    return BatchIngestionReport(
        processed_count=len(processed),
        dlq_count=len(dlq),
        processed_events=processed,
        dlq_records=dlq,
    )


# ==============================================================================
# 5. RUNNABLE VERIFICATION
# ==============================================================================
if __name__ == "__main__":
    os.environ["FINTECH_ENVIRONMENT"] = "prod"
    os.environ["FINTECH_SECURITY__HMAC_SECRET"] = "whsec_live_9988776655"
    settings = EngineSettings()

    sample_batch = json.dumps(
        [
            {
                "event_type": "card.payment",
                "event_id": "11111111-1111-4111-8111-111111111111",
                "tenant_id": "tenant_us",
                "occurred_at": "2026-05-01T14:00:00Z",
                "amount": "125.50",
                "currency": "usd",
                "card_last4": "4242",
                "card_network": "visa",
                "cardholder_email": "alice.smith@example.com",
            },
            {
                "event_type": "ach.transfer",
                "event_id": "22222222-2222-4222-8222-222222222222",
                "tenant_id": "tenant_eu",
                "occurred_at": "2026-05-01T14:05:00+02:00",
                "amount": "5000.00",
                "currency": "EUR",
                "routing_number": "121000358",
                "account_number": "000123456789",
            },
            {
                "event_type": "payment.refund",
                "event_id": "33333333-3333-4333-8333-333333333333",
                "tenant_id": "tenant_us",
                "occurred_at": "2026-05-01T14:10:00Z",
                "amount": "40.00",
                "currency": "USD",
                "original_event_id": "11111111-1111-4111-8111-111111111111",
                "reason": "Customer returned one item",
                "partial_refund": True,
                "original_amount": "125.50",
            },
            {
                # Invalid: refund exceeds original_amount AND unsupported currency
                "event_type": "payment.refund",
                "event_id": "44444444-4444-4444-8444-444444444444",
                "tenant_id": "tenant_us",
                "occurred_at": "2026-05-01T14:12:00Z",
                "amount": "200.00",
                "currency": "XYZ",
                "original_event_id": "11111111-1111-4111-8111-111111111111",
                "reason": "Invalid over-refund",
                "partial_refund": False,
                "original_amount": "125.50",
            },
        ]
    )

    report = ingest_webhook_batch(sample_batch, settings)
    print(f"Processed: {report.processed_count} | DLQ: {report.dlq_count}")
    print(report.model_dump_json(indent=2))
```

---

## 🔬 6. Low-Level Internals: `pydantic-core` Rust Engine, Schema Compilation & Memory Layout

Pydantic v2 is a thin Python metaclass/descriptor layer sitting atop **`pydantic-core`**, a compiled Rust extension (`_pydantic_core.pyd`/`.so`). Understanding how the Python class definition compiles into a Rust state machine explains every performance win and edge-case pitfall in production.

### 6.1 Class Creation Time: `__pydantic_core_schema__` → `SchemaValidator` & `SchemaSerializer`

When Python executes `class Order(BaseModel): ...`:
1. `ModelMetaclass.__new__` collects type annotations (`__annotations__`), `Field(...)` metadata, and `@field_validator` / `@model_validator` decorators.
2. It builds a pure-Python **Core Schema** dictionary (`cls.__pydantic_core_schema__`) — an AST describing every field, constraint (`gt`, `max_length`), union, and validator hook.
3. It passes that AST **once** into Rust: `SchemaValidator(core_schema)` and `SchemaSerializer(core_schema)`, storing them on `cls.__pydantic_validator__` and `cls.__pydantic_serializer__`.
4. At runtime, `Order.model_validate_json(raw_bytes)` **never** parses JSON into Python `dict`s first! `pydantic-core` uses Rust's `jiter` / `serde_json` streaming parser to validate and coerce UTF-8 JSON bytes directly into Python objects in a single pass.

### 6.2 Discriminated Unions (O(1) Tag Dispatch) vs. Smart Union Backtracking

- **Plain `Union[A, B, C]` (`smart` mode)**: `pydantic-core` must attempt to validate the input against `A`, `B`, and `C` in sequence (and score exact vs coerced matches in `smart` mode). For a 20-variant event schema, a bad payload at the end of the union triggers up to 20 partial validations and generates huge nested `ValidationError` trees.
- **Discriminated Union (`Annotated[Union[A, B, C], Field(discriminator="event_type")]`)**: At schema compile time, Rust builds a **hash map** from literal tag values (`"card.payment"`, `"ach.transfer"`) directly to the target sub-schema. At runtime, Rust peeks at `event_type` in **O(1)** time, jumps straight to the matching validator, and emits a single crisp error if fields are missing.

### 6.3 `model_construct()` Zero-Validation Fast Path

When loading rows from a trusted internal database or Parquet file that you *already* validated on write:
- `Order(**row)` runs the full Rust validator on every field.
- `Order.model_construct(**row)` bypasses `__pydantic_validator__` completely, directly populating `__dict__` and `__pydantic_fields_set__` in ~10x less CPU time.
- **Warning**: `model_construct()` does **not** coerce types (`"123"` stays `str`, not `int`), does **not** run `@model_validator`, and does **not** instantiate nested `BaseModel`s from dicts unless you construct them explicitly.

### 6.4 `TypeAdapter` Caching Pitfall

`TypeAdapter(list[Order])` compiles a brand-new Rust `SchemaValidator` every time `TypeAdapter(...)` is called!
- **Anti-pattern**: `TypeAdapter(list[Order]).validate_json(payload)` inside a FastAPI endpoint or loop — this recompiles the Rust state machine on *every single request*, wiping out v2's speed advantage.
- **Fix**: Always instantiate `ORDER_LIST_ADAPTER = TypeAdapter(list[Order])` at **module level** (once at import time).

### 6.5 Validator Execution Order (`Before` → `Inner` → `After` / `Wrap`)

| Validator Mode | Runs When | Input Type | Typical Use Case |
| :--- | :--- | :--- | :--- |
| `mode="before"` | *Before* Rust type coercion | Raw input (`Any`, e.g., `str` or `dict`) | Normalizing comma-separated strings `"a,b"` → `["a", "b"]` |
| `mode="after"` | *After* Rust type validation | Already-typed Python value (e.g., `datetime`) | Cross-checking business invariants (`end > start`) |
| `mode="wrap"` | Surrounds inner validator (`handler(value)`) | Raw input + `ValidatorFunctionWrapHandler` | Fallback/defaulting on corrupt legacy data, timing/logging |
| `mode="plain"` | *Replaces* inner Rust validator | Raw input (`Any`) | Completely custom C-extension or binary parser |

### 6.6 `pydantic-settings` Source Precedence Order

By default, `BaseSettings` resolves configuration in strict priority (highest wins):
1. Explicit keyword arguments passed to `Settings(...)`
2. OS Environment variables (`os.environ`)
3. `.env` file (`env_file=".env"`)
4. Secrets directory files (`secrets_dir="/run/secrets"`)
5. Field default values on the class

Overriding `settings_customise_sources(...)` lets you insert AWS Secrets Manager, HashiCorp Vault, or YAML config files anywhere in that chain.

---

## 🚨 7. Production War Room: 5 Real-World Pydantic v2 RCAs

### Incident 1: FastAPI Latency Spiked 8x After Adding `TypeAdapter` Inside Endpoint
- **Symptom**: P99 latency on `/v1/events/batch` jumped from 4 ms to 34 ms under 200 RPS, with CPU pinned at 100%.
- **Root Cause**: A developer wrote `TypeAdapter(list[WebhookEvent]).validate_json(body)` inside the `async def ingest_batch()` route handler. Every HTTP request rebuilt the entire Python core-schema AST and compiled a new Rust `SchemaValidator`.
- **Forensics**: `py-spy` flamegraph showed 82% of CPU time inside `pydantic.type_adapter.TypeAdapter.__init__` and `_generate_schema.GenerateSchema`.
- **Permanent Fix**: Hoisted `EVENT_BATCH_ADAPTER = TypeAdapter(list[WebhookEvent])` to module scope. P99 dropped from 34 ms to 2.1 ms.

### Incident 2: `model_dump()` Silently Dropped Dynamically Mutated Fields (`__pydantic_fields_set__`)
- **Symptom**: A downstream audit service received `{}` instead of updated fields when `exclude_unset=True` was used after mutating a model attribute.
- **Root Cause**: When a model was created with `model_construct()` or mutated via `object.__setattr__` / `validate_assignment=False`, `__pydantic_fields_set__` was not updated or was empty, so `model_dump(exclude_unset=True)` omitted those fields.
- **Forensics**: Inspecting `model.__pydantic_fields_set__` showed `set()` even though `model.status == "approved"`.
- **Permanent Fix**: Enable `model_config = ConfigDict(validate_assignment=True)` on mutable state models (or pass `_fields_set` explicitly to `model_construct`), and prefer immutable `frozen=True` models with `model.model_copy(update={...})`.

### Incident 3: `ValidationError` Leaked Raw Secrets / PII into Datadog Logs
- **Symptom**: A `ValidationError` on `PaymentRequest` printed `input_value='4111222233334444'` and API keys directly into structured JSON logs.
- **Root Cause**: By default, `str(exc)` and `exc.errors()` include `input` values in error dictionaries!
- **Forensics**: Log audit caught raw `SecretStr` or string inputs in `exc.errors()[0]["input"]` when validation failed *before* `SecretStr` wrapped the value (e.g., wrong type or length error).
- **Permanent Fix**: Configure `ConfigDict(hide_input_in_errors=True)` on sensitive models and use `exc.errors(include_input=False)` in global exception handlers.

### Incident 4: `Union[int, str, float]` Coerced `"123"` Differently After Upgrading v1 → v2
- **Symptom**: An ID field typed `str | int` received `"00123"` in JSON and preserved `"00123"` in some payloads, but `int | str` with `float` or `bool` behaved unexpectedly when `True` was passed to `int | bool`.
- **Root Cause**: Pydantic v2 `smart` union mode prefers exact type matches over coerced matches, whereas `left_to_right` tries each branch sequentially. Additionally, in Python `isinstance(True, int)` is `True`!
- **Forensics**: `TypeAdapter(int | bool).validate_python(True)` vs `TypeAdapter(bool | int).validate_python(1)`.
- **Permanent Fix**: Use `StrictInt`, `StrictStr`, `StrictBool` (`ConfigDict(strict=True)` or `Annotated[int, Strict()]`) for ambiguous unions, or use a tagged `discriminator`.

### Incident 5: Nested `pydantic-settings` Env Vars Ignored in Kubernetes
- **Symptom**: Setting `APP_DB_HOST=postgres.prod` in Kubernetes `env:` had no effect; the app still connected to `localhost`.
- **Root Cause**: The settings class defined `env_prefix="APP_"` and `env_nested_delimiter="__"` (double underscore), and `db: DatabaseConfig` was a nested `BaseModel`. Kubernetes set `APP_DB_HOST` (single underscore) instead of `APP_DB__HOST` (double underscore).
- **Forensics**: `settings.model_dump()` showed `db.host == "localhost"`.
- **Permanent Fix**: Standardize on `env_nested_delimiter="__"` in Helm charts (`APP_DB__HOST`) and add a startup assertion / CI schema check verifying env var names against `BaseSettings.model_fields`.

---

## 🛠️ 8. 15+ Technical Deep-Dive Scenarios (Heavily Commented Code)

### Scenario 1: Inspecting `__pydantic_core_schema__` & Benchmarking Module-Level `TypeAdapter`

```python
import json
import time
from pydantic import BaseModel, TypeAdapter


class MetricPoint(BaseModel):
    host: str
    cpu_pct: float
    ts_ms: int


# Compile Rust SchemaValidator ONCE at module import time
METRIC_LIST_ADAPTER = TypeAdapter(list[MetricPoint])


def benchmark_type_adapter(n_items: int = 5_000) -> dict[str, float]:
    """Compare cached module-level TypeAdapter vs recreating TypeAdapter per call."""
    payload = json.dumps([{"host": f"node-{i % 10}", "cpu_pct": 42.5, "ts_ms": 1700000000 + i} for i in range(n_items)])

    t0 = time.perf_counter()
    for _ in range(10):
        METRIC_LIST_ADAPTER.validate_json(payload)
    cached_sec = time.perf_counter() - t0

    t1 = time.perf_counter()
    for _ in range(10):
        TypeAdapter(list[MetricPoint]).validate_json(payload)
    uncached_sec = time.perf_counter() - t1

    return {"cached_10x_sec": round(cached_sec, 4), "uncached_10x_sec": round(uncached_sec, 4)}
```

### Scenario 2: O(1) Discriminated Union with `Callable` Tag Extractor (`Discriminator`)

```python
from typing import Annotated, Literal, Union
from pydantic import BaseModel, Discriminator, Tag


class V1Event(BaseModel):
    version: Literal[1]
    payload: str


class V2Event(BaseModel):
    version: Literal[2]
    payload: dict[str, str]


def extract_version_tag(v: object) -> str:
    """Custom callable discriminator works on both dicts and objects."""
    if isinstance(v, dict):
        return f"v{v.get('version')}"
    return f"v{getattr(v, 'version', 'unknown')}"


VersionedEvent = Annotated[
    Union[
        Annotated[V1Event, Tag("v1")],
        Annotated[V2Event, Tag("v2")],
    ],
    Discriminator(extract_version_tag),
]
```

### Scenario 3: `WrapValidator` for Resilient Legacy Payload Normalization & Audit Logging

```python
from typing import Annotated, Any
from pydantic import BaseModel, ValidationError, ValidatorFunctionWrapHandler, WrapValidator


def coerce_legacy_bool_or_fallback(value: Any, handler: ValidatorFunctionWrapHandler) -> bool:
    """Wrap the built-in bool validator: accept legacy 'Y'/'N' strings and
    fall back to False if an unparseable sentinel like 'N/A' arrives.
    """
    if isinstance(value, str):
        cleaned = value.strip().upper()
        if cleaned in {"Y", "YES", "1"}:
            return True
        if cleaned in {"N", "NO", "0", "N/A", ""}:
            return False
    try:
        return handler(value)
    except ValidationError:
        return False


ResilientBool = Annotated[bool, WrapValidator(coerce_legacy_bool_or_fallback)]


class LegacyFeatureFlags(BaseModel):
    dark_mode: ResilientBool
    beta_checkout: ResilientBool
```

### Scenario 4: `BeforeValidator` + `AfterValidator` Chaining on `Annotated` Reusable Types

```python
from typing import Annotated
from pydantic import AfterValidator, BaseModel, BeforeValidator


def strip_and_lower(v: object) -> object:
    return v.strip().lower() if isinstance(v, str) else v


def ensure_corporate_domain(v: str) -> str:
    if not v.endswith("@acme.com"):
        raise ValueError("Only @acme.com corporate emails are permitted")
    return v


# Reusable domain type: runs BeforeValidator -> str validation -> AfterValidator
CorporateEmail = Annotated[
    str,
    BeforeValidator(strip_and_lower),
    AfterValidator(ensure_corporate_domain),
]


class Employee(BaseModel):
    email: CorporateEmail
```

### Scenario 5: `ValidationInfo.context` for Request-Scoped Dynamic Validation (e.g., Tenant Quotas)

```python
from pydantic import BaseModel, ValidationInfo, field_validator


class BatchJobRequest(BaseModel):
    job_name: str
    worker_count: int

    @field_validator("worker_count")
    @classmethod
    def check_tenant_limit(cls, v: int, info: ValidationInfo) -> int:
        # Read dynamic runtime limits passed via model_validate(..., context={...})
        ctx = info.context or {}
        max_workers = ctx.get("max_workers", 10)
        if v > max_workers:
            raise ValueError(f"worker_count={v} exceeds tenant limit of {max_workers}")
        return v


def validate_for_tenant(raw: dict, max_workers: int) -> BatchJobRequest:
    return BatchJobRequest.model_validate(raw, context={"max_workers": max_workers})
```

### Scenario 6: `model_construct()` Fast Path for Trusted Internal DB/Parquet Rows

```python
from pydantic import BaseModel


class CandleBar(BaseModel):
    symbol: str
    ts: int
    open: float
    close: float


def hydrate_trusted_rows(rows: list[dict]) -> list[CandleBar]:
    """Skip Rust validation when hydrating 100k already-validated DB rows."""
    return [
        CandleBar.model_construct(
            _fields_set={"symbol", "ts", "open", "close"},
            **row,
        )
        for row in rows
    ]
```

### Scenario 7: Preventing Secret/PII Leaks in `ValidationError` (`hide_input_in_errors`)

```python
from pydantic import BaseModel, ConfigDict, Field, SecretStr, ValidationError


class PaymentAuth(BaseModel):
    model_config = ConfigDict(hide_input_in_errors=True)

    api_key: SecretStr = Field(min_length=16)
    card_pan: str = Field(pattern=r"^\d{16}$")


def safe_validate_payment(raw: dict) -> tuple[PaymentAuth | None, list[dict]]:
    try:
        return PaymentAuth.model_validate(raw), []
    except ValidationError as exc:
        # Double-layered safety: hide_input_in_errors=True + include_input=False
        sanitized = exc.errors(include_url=False, include_input=False)
        return None, sanitized
```

### Scenario 8: `@computed_field` with `cached_property` & Serialization Control

```python
from functools import cached_property
from pydantic import BaseModel, computed_field


class Invoice(BaseModel):
    subtotal_cents: int
    tax_rate: float

    @computed_field(description="Total including tax, computed once and serialized")
    @cached_property
    def total_cents(self) -> int:
        return round(self.subtotal_cents * (1.0 + self.tax_rate))


# inv.model_dump() -> {'subtotal_cents': 1000, 'tax_rate': 0.08, 'total_cents': 1080}
# inv.model_dump(exclude={'total_cents'}) -> omits computed field on demand
```

### Scenario 9: `PlainSerializer` & `field_serializer` for Custom Wire Formats (e.g., Unix Epoch ms)

```python
from datetime import datetime, timezone
from typing import Annotated
from pydantic import BaseModel, PlainSerializer


EpochMsDatetime = Annotated[
    datetime,
    PlainSerializer(lambda dt: int(dt.timestamp() * 1000), return_type=int, when_used="json"),
]


class AuditLog(BaseModel):
    actor: str
    # Python model_dump() keeps datetime object; model_dump_json() emits int epoch ms!
    created_at: EpochMsDatetime


def demo_dual_serialization() -> tuple[dict, str]:
    log = AuditLog(actor="svc-auth", created_at=datetime(2026, 5, 1, 12, 0, tzinfo=timezone.utc))
    return log.model_dump(), log.model_dump_json()
```

### Scenario 10: `AliasChoices` + `AliasPath` for Flattening Deeply Nested Third-Party JSON

```python
from pydantic import AliasChoices, AliasPath, BaseModel, ConfigDict, Field


class NormalizedWebhook(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    # Accepts either {"user_id": "u1"} OR {"actor": {"profile": {"id": "u1"}}}
    user_id: str = Field(
        validation_alias=AliasChoices(
            "user_id",
            AliasPath("actor", "profile", "id"),
        )
    )
    # Extract first element of nested array: {"items": [{"sku": "SKU-9"}]}
    primary_sku: str = Field(validation_alias=AliasPath("items", 0, "sku"))
```

### Scenario 11: Strict Mode (`strict=True`) & `allow_inf_nan=False` for Financial APIs

```python
from pydantic import BaseModel, ConfigDict


class QuoteTick(BaseModel):
    # Rejects "100.5" (str->float), rejects 1 (int->bool), and rejects NaN/Inf!
    model_config = ConfigDict(strict=True, allow_inf_nan=False)

    symbol: str
    bid: float
    ask: float
    is_halted: bool
```

### Scenario 12: Immutable Value Objects (`frozen=True`) + Hashability for `set` / `dict` Keys

```python
from pydantic import BaseModel, ConfigDict


class CacheKey(BaseModel):
    # frozen=True makes instances immutable and auto-generates __hash__
    model_config = ConfigDict(frozen=True)

    tenant_id: str
    region: str
    version: int


def demo_hashable_models() -> int:
    k1 = CacheKey(tenant_id="t1", region="us-east", version=2)
    k2 = k1.model_copy(update={"version": 3})
    cache = {k1: "cached_v2", k2: "cached_v3"}
    return len(cache)
```

### Scenario 13: Generic Models (`BaseModel, Generic[T]`) for Typed Pagination Envelopes

```python
from typing import Generic, TypeVar
from pydantic import BaseModel, Field

T = TypeVar("T")


class PageEnvelope(BaseModel, Generic[T]):
    items: list[T]
    total: int = Field(ge=0)
    next_cursor: str | None = None


class UserSummary(BaseModel):
    id: int
    handle: str


# Concrete parameterized model compiles a dedicated Rust validator for list[UserSummary]
UserPage = PageEnvelope[UserSummary]
```

### Scenario 14: Self-Referential Recursive Trees with `model_rebuild()`

```python
from pydantic import BaseModel, Field


class CategoryNode(BaseModel):
    name: str
    children: list["CategoryNode"] = Field(default_factory=list)


# Resolve forward references if defined inside a function or with circular imports
CategoryNode.model_rebuild()
```

### Scenario 15: Custom `PydanticBaseSettingsSource` (In-Memory Vault / AWS Secrets Mock)

```python
from typing import Any, Tuple, Type
from pydantic.fields import FieldInfo
from pydantic_settings import BaseSettings, PydanticBaseSettingsSource, SettingsConfigDict


class VaultSecretSource(PydanticBaseSettingsSource):
    """Custom settings source that fetches secrets from a central secret store."""

    def get_field_value(self, field: FieldInfo, field_name: str) -> Tuple[Any, str, bool]:
        fake_vault = {"db_password": "vault-super-secret-password"}
        val = fake_vault.get(field_name)
        return val, field_name, False

    def __call__(self) -> dict[str, Any]:
        d: dict[str, Any] = {}
        for field_name, field in self.settings_cls.model_fields.items():
            val, key, _ = self.get_field_value(field, field_name)
            if val is not None:
                d[key] = val
        return d


class ServiceSettings(BaseSettings):
    model_config = SettingsConfigDict(env_prefix="SVC_")
    db_password: str = "local-dev-default"

    @classmethod
    def settings_customise_sources(
        cls,
        settings_cls: Type[BaseSettings],
        init_settings: PydanticBaseSettingsSource,
        env_settings: PydanticBaseSettingsSource,
        dotenv_settings: PydanticBaseSettingsSource,
        file_secret_settings: PydanticBaseSettingsSource,
    ) -> Tuple[PydanticBaseSettingsSource, ...]:
        # Priority: init kwargs > env vars > Vault > .env > file secrets
        return (init_settings, env_settings, VaultSecretSource(settings_cls), dotenv_settings, file_secret_settings)
```

### Scenario 16: `validate_call` Decorator for Runtime-Checked Internal Python Functions

```python
from pydantic import Field, validate_call
from typing import Annotated


@validate_call(validate_return=True)
def allocate_shards(
    tenant: Annotated[str, Field(min_length=2)],
    shard_count: Annotated[int, Field(ge=1, le=64)],
) -> list[str]:
    """Validate both arguments and return value at runtime using pydantic-core."""
    return [f"{tenant}-shard-{i}" for i in range(shard_count)]
```

---

## 📊 9. Complete Pydantic v2 Reference Tables

### 9.1 `ConfigDict` Production Flags Cheat Sheet

| Flag | Default | Recommended (APIs) | Effect |
| :--- | :--- | :--- | :--- |
| `extra` | `'ignore'` | `'forbid'` (requests) / `'ignore'` (webhooks) | Rejects unknown fields or silently drops them |
| `strict` | `False` | `False` (forms/CLI) / `True` (financial JSON) | Disables implicit `"123"` → `123` coercion |
| `frozen` | `False` | `True` (configs/value objects) | Makes model immutable & hashable |
| `validate_assignment` | `False` | `True` (mutable domain entities) | Re-validates on `obj.field = new_val` |
| `str_strip_whitespace` | `False` | `True` (user input DTOs) | Automatically `.strip()`s all string fields |
| `populate_by_name` | `False` | `True` (camelCase ↔ snake_case APIs) | Allows constructing via Python field name *or* alias |
| `hide_input_in_errors` | `False` | `True` (auth/payment models) | Prevents raw input values from appearing in `ValidationError` |
| `allow_inf_nan` | `True` | `False` (JSON APIs) | Rejects `NaN`, `Infinity`, `-Infinity` (invalid in RFC 8259 JSON) |

### 9.2 Pydantic v1 → v2 Migration Mapping

| Pydantic v1 | Pydantic v2 | Notes |
| :--- | :--- | :--- |
| `class Config:` | `model_config = ConfigDict(...)` | Dict-based config, faster & type-checked |
| `.dict()` / `.json()` | `.model_dump()` / `.model_dump_json()` | `model_dump_json()` runs in Rust without intermediate dict |
| `.parse_obj()` / `.parse_raw()` | `.model_validate()` / `.model_validate_json()` | Unified validation entrypoints |
| `.construct()` | `.model_construct()` | Zero-validation fast path |
| `.copy(update=...)` | `.model_copy(update=...)` | Shallow copy with overrides |
| `.schema()` | `.model_json_schema()` | Emits JSON Schema Draft 2020-12 |
| `@validator("x")` | `@field_validator("x") @classmethod` | Explicit `mode="before" \| "after" \| "wrap"` |
| `@root_validator` | `@model_validator(mode="after" \| "before")` | Instance method for `after`, classmethod for `before` |
| `parse_obj_as(list[T], x)` | `TypeAdapter(list[T]).validate_python(x)` | Hoist `TypeAdapter` to module scope! |
| `BaseSettings` (in `pydantic`) | `from pydantic_settings import BaseSettings` | Separate package `pydantic-settings` |

---

## ⚙️ 10. Advanced Architecture: `RootModel`, `defer_build`, JSON Schema & Memory Internals

### 10.1 Object Memory Layout (`__dict__`, `__pydantic_fields_set__`, `PrivateAttr`)

Every Pydantic v2 `BaseModel` instance stores:
- `__dict__`: Standard Python attribute dictionary for validated fields.
- `__pydantic_fields_set__`: A `set[str]` tracking which fields were explicitly provided by the caller (enabling `exclude_unset=True` for `PATCH` endpoints).
- `__pydantic_extra__`: Only allocated if `extra="allow"` is configured.
- `__pydantic_private__`: Only allocated if the class declares `PrivateAttr(...)` fields (e.g., internal `_db_session` or `_cached_hash` not included in `model_dump()` or JSON Schema).

### 10.2 `defer_build=True` for Fast Cold Starts (CLI & Serverless Lambda)

In large microservices with 300+ `BaseModel` classes, compiling every Rust `SchemaValidator` eagerly at module import time can add 150–400 ms to cold-start latency, even for endpoints that aren't called during that invocation.
- Setting `model_config = ConfigDict(defer_build=True)` defers `SchemaValidator` / `SchemaSerializer` compilation until the **first** `model_validate` / `model_dump` call on that class.

### 10.3 `RootModel[T]` (Replacing `__root__` from Pydantic v1)

When an API payload is a top-level JSON array (`[{"id": 1}, ...]`), a top-level mapping (`{"us-east": 0.99}`), or a constrained scalar (`RootModel[Annotated[str, Field(pattern=...)]]`), `RootModel` wraps `.root` cleanly with full `model_validate_json()` and `model_json_schema()` support.

---

## 🛠️ 11. Additional Deep-Dive Scenarios (17–30)

### Scenario 17: `RootModel` for Top-Level Dictionary & Array Payloads

```python
from pydantic import Field, RootModel


class RegionLatencies(RootModel[dict[str, float]]):
    """Validate a top-level JSON object mapping region codes to latency ms."""

    def slowest_region(self) -> tuple[str, float]:
        return max(self.root.items(), key=lambda kv: kv[1])


def parse_latencies(raw_json: str) -> tuple[str, float]:
    parsed = RegionLatencies.model_validate_json(raw_json)
    return parsed.slowest_region()
```

### Scenario 18: `PrivateAttr` for Non-Serialized Internal Runtime State

```python
import time
from pydantic import BaseModel, PrivateAttr


class AuthToken(BaseModel):
    token_id: str
    ttl_seconds: int
    # PrivateAttr is excluded from validation input, model_dump(), and JSON Schema
    _issued_monotonic: float = PrivateAttr(default_factory=time.monotonic)

    def is_expired(self) -> bool:
        return (time.monotonic() - self._issued_monotonic) > self.ttl_seconds
```

### Scenario 19: `PATCH` Partial Updates with `exclude_unset=True` vs `exclude_none=True`

```python
from pydantic import BaseModel


class UserPatch(BaseModel):
    display_name: str | None = None
    bio: str | None = None
    timezone: str | None = None


def apply_patch(existing: dict, patch_json: str) -> dict:
    """Distinguish between 'field omitted' (don't touch DB column) and
    'field explicitly set to null' (clear DB column to NULL).
    """
    patch = UserPatch.model_validate_json(patch_json)
    # exclude_unset=True keeps {"bio": None} if sent, but omits untouched fields!
    updates = patch.model_dump(exclude_unset=True)
    return {**existing, **updates}
```

### Scenario 20: `defer_build=True` for Fast Serverless Cold Starts

```python
from pydantic import BaseModel, ConfigDict


class HeavyAnalyticsEvent(BaseModel):
    # Rust SchemaValidator is NOT compiled at import time; compiled on first use
    model_config = ConfigDict(defer_build=True)

    event_id: str
    metrics: dict[str, list[float]]
```

### Scenario 21: `SkipJsonSchema` & `WithJsonSchema` for OpenAPI Customization

```python
from typing import Annotated
from pydantic import BaseModel, SkipJsonSchema, WithJsonSchema


class InternalOrder(BaseModel):
    order_id: str
    # Hide internal trace field from OpenAPI / Swagger docs while still validating it
    internal_shard_id: SkipJsonSchema[int] = 0
    # Override emitted JSON schema type for custom UI widgets
    color_hex: Annotated[str, WithJsonSchema({"type": "string", "format": "color"})]
```

### Scenario 22: Custom `GenerateJsonSchema` Subclass (Stripping `title` Noise for Compact Schemas)

```python
from pydantic import BaseModel
from pydantic.json_schema import GenerateJsonSchema


class CompactJsonSchema(GenerateJsonSchema):
    """Strip redundant 'title' keys from generated JSON Schema for LLM tool calling."""

    def generate(self, schema, mode="validation"):
        json_schema = super().generate(schema, mode=mode)
        json_schema.pop("title", None)
        return json_schema


class ToolCallArgs(BaseModel):
    query: str
    top_k: int = 5


# ToolCallArgs.model_json_schema(schema_generator=CompactJsonSchema)
```

### Scenario 23: `model_dump(mode="json")` vs `model_dump(mode="python")` for Redis/Kafka

```python
from datetime import datetime, timezone
from decimal import Decimal
from uuid import UUID, uuid4
from pydantic import BaseModel


class LedgerEntry(BaseModel):
    tx_id: UUID
    amount: Decimal
    posted_at: datetime


def to_kafka_dict(entry: LedgerEntry) -> dict:
    """mode='json' converts UUID->str, Decimal->str, datetime->ISO8601 str
    so json.dumps() / msgpack / Kafka producers never raise TypeError!
    """
    return entry.model_dump(mode="json")
```

### Scenario 24: `FailFast` Sequence Validation (`Annotated[list[T], FailFast()]`)

```python
from typing import Annotated
from pydantic import BaseModel, FailFast, TypeAdapter


class LogLine(BaseModel):
    level: str
    msg: str


# Stop immediately on the FIRST invalid item instead of validating 100k remaining items
FAST_LOGS_ADAPTER = TypeAdapter(Annotated[list[LogLine], FailFast()])
```

### Scenario 25: `model_validate_strings()` for Untyped CLI / CSV / Query-Param Dicts

```python
from datetime import date
from pydantic import BaseModel


class ReportFilter(BaseModel):
    start_date: date
    limit: int
    include_archived: bool


def parse_cli_kv(raw_strings: dict[str, str]) -> ReportFilter:
    """Validate a dict of raw strings (e.g., CSV row or query params) using
    string-coercion rules even for ints/bools/dates.
    """
    return ReportFilter.model_validate_strings(raw_strings)
```

### Scenario 26: `SerializationInfo` Context-Aware Redaction (`field_serializer`)

```python
from pydantic import BaseModel, SerializationInfo, field_serializer


class CustomerProfile(BaseModel):
    customer_id: str
    ssn_last4: str

    @field_serializer("ssn_last4")
    def redact_ssn(self, v: str, info: SerializationInfo) -> str:
        ctx = info.context or {}
        if ctx.get("role") != "compliance_admin":
            return "****"
        return v


def serialize_for_role(profile: CustomerProfile, role: str) -> dict:
    return profile.model_dump(context={"role": role})
```

### Scenario 27: `ValidationError.from_exception_data` (Constructing Native Rust Errors)

```python
from pydantic import ValidationError
from pydantic_core import InitErrorDetails, PydanticCustomError


def raise_domain_validation_error(field_name: str, bad_value: object) -> None:
    """Emit a genuine Pydantic ValidationError with structured loc/msg/type."""
    err = InitErrorDetails(
        type=PydanticCustomError("invalid_currency_pair", "Unsupported FX pair: {pair}", {"pair": str(bad_value)}),
        loc=(field_name,),
        input=bad_value,
    )
    raise ValidationError.from_exception_data("FXOrder", [err])
```

### Scenario 28: `create_model()` Dynamic Schema Generation from Database/YAML Metadata

```python
from pydantic import BaseModel, Field, create_model


def build_dynamic_dto(model_name: str, schema_spec: dict[str, tuple[type, object]]) -> type[BaseModel]:
    """Dynamically compile a Rust-backed BaseModel at runtime from a config dict.
    Cache the returned class! Do not call create_model() inside a hot loop.
    """
    fields = {name: (py_type, Field(default=default)) for name, (py_type, default) in schema_spec.items()}
    return create_model(model_name, **fields)
```

### Scenario 29: `model_validator(mode="before")` for Legacy Envelope Unwrapping

```python
from typing import Any
from pydantic import BaseModel, model_validator


class UnwrappedPayload(BaseModel):
    id: int
    status: str

    @model_validator(mode="before")
    @classmethod
    def unwrap_legacy_data_key(cls, data: Any) -> Any:
        """Accept both {"id": 1, "status": "ok"} and {"data": {"id": 1, "status": "ok"}}."""
        if isinstance(data, dict) and "data" in data and isinstance(data["data"], dict):
            return data["data"]
        return data
```

### Scenario 30: Zero-Overhead `warnings="none"` / `warnings="error"` on Serialization

```python
from pydantic import BaseModel, Field


class StrictOut(BaseModel):
    count: int = Field(ge=0)


def dump_strict(obj: StrictOut) -> str:
    """Raise PydanticSerializationUnexpectedValue if a field's runtime type
    drifted from its annotation (e.g., after model_construct).
    """
    return obj.model_dump_json(warnings="error")
```

---

### 9.3 `pydantic-settings` Precedence & Source Reference Table

| Priority | Source | Typical Configuration | Notes |
| :--- | :--- | :--- | :--- |
| 1 (Highest) | `init_settings` | `Settings(port=9000)` | Explicit constructor kwargs (great for tests) |
| 2 | `env_settings` | `APP_DB__HOST=pg.internal` | Controlled by `env_prefix` & `env_nested_delimiter` |
| 3 | `dotenv_settings` | `SettingsConfigDict(env_file=".env")` | Local dev; never commit `.env` with prod secrets |
| 4 | `file_secret_settings` | `secrets_dir="/run/secrets"` | Docker Swarm / Kubernetes mounted secret files |
| 5 (Lowest) | Model field defaults | `port: int = 8080` | Fallback when no external source provides a value |

---

## ⚡ 12. Direct `pydantic_core` & Performance Tuning Matrix

### 12.1 Bypassing Python `BaseModel` Overhead with `pydantic_core.SchemaValidator`

When ingesting 100k+ simple records per second in a tight ETL loop where you only need validated `dict`s (not Python `BaseModel` instances), you can use `pydantic_core.core_schema` and `SchemaValidator` directly:
- Zero Python class instantiation overhead (`__init__`, `__dict__`, `__pydantic_fields_set__` are skipped).
- Runs 2–3x faster than `BaseModel.model_validate_json()` while enforcing identical Rust type coercion and constraints.

### 12.2 Memory & Throughput Optimization Checklist

| Technique | Speedup / Memory Impact | When to Apply |
| :--- | :--- | :--- |
| `model_validate_json(bytes)` instead of `json.loads()` + `model_validate()` | ~2–3x faster, 50% less peak RAM | All JSON API & Kafka/SQS consumers |
| Module-level `TypeAdapter(...)` | ~10–50x faster per call | Validating `list[T]`, `dict[str, T]`, or `Union[...]` |
| `Discriminated Union` (`Field(discriminator=...)`) | O(1) vs O(N) branches | Polymorphic webhooks, event sourcing, ASTs |
| `model_construct()` | ~10x faster hydration | Trusted internal DB/Parquet rows already validated |
| `FailFast()` on sequences | Early exit on first bad row | Fail-fast batch ingestion gates |
| `defer_build=True` | Faster import cold-start | Serverless Lambdas / CLI tools with 200+ models |

---

### Scenario 31: Ultra-Fast Dict Validation via Direct `pydantic_core.SchemaValidator`

```python
from pydantic_core import SchemaValidator, core_schema


# Pure Rust schema returning plain Python dicts (no BaseModel allocation)
EVENT_CORE_SCHEMA = core_schema.typed_dict_schema(
    {
        "event_id": core_schema.typed_dict_field(core_schema.str_schema(min_length=8)),
        "latency_ms": core_schema.typed_dict_field(core_schema.float_schema(ge=0.0)),
        "ok": core_schema.typed_dict_field(core_schema.bool_schema()),
    }
)
FAST_DICT_VALIDATOR = SchemaValidator(EVENT_CORE_SCHEMA)


def validate_raw_event_bytes(raw_json: bytes) -> dict:
    """Validate UTF-8 JSON bytes directly into a typed Python dict in Rust."""
    return FAST_DICT_VALIDATOR.validate_json(raw_json)
```

### Scenario 32: `StringConstraints` & `Decimal` Precision Guards for Financial Ledger DTOs

```python
from decimal import Decimal
from typing import Annotated
from pydantic import BaseModel, Field, StringConstraints


CurrencyCode = Annotated[
    str,
    StringConstraints(strip_whitespace=True, to_upper=True, min_length=3, max_length=3, pattern=r"^[A-Z]{3}$"),
]
MoneyAmount = Annotated[Decimal, Field(gt=Decimal("0"), max_digits=14, decimal_places=4)]


class WireTransfer(BaseModel):
    currency: CurrencyCode
    amount: MoneyAmount
```

### Scenario 33: `AwareDatetime` & `PastDatetime` Temporal Guards (Rejecting Naive Timestamps)

```python
from pydantic import AwareDatetime, BaseModel, PastDatetime


class ComplianceAuditEvent(BaseModel):
    # Rejects naive datetimes like "2026-05-01T12:00:00" without Z or +00:00!
    occurred_at: AwareDatetime
    # Rejects timestamps in the future (clock-skew / spoofing guard)
    settled_at: PastDatetime
```

### Scenario 34: `OnErrorOmit` for Partial-Success Stream Ingestion

```python
from typing import Annotated
from pydantic import BaseModel, OnErrorOmit, TypeAdapter


class SensorReading(BaseModel):
    sensor_id: str
    celsius: float


# Invalid items in the list are silently omitted instead of failing the whole batch!
PARTIAL_SENSOR_ADAPTER = TypeAdapter(list[OnErrorOmit[SensorReading]])


def parse_best_effort(raw_json: str) -> list[SensorReading]:
    return PARTIAL_SENSOR_ADAPTER.validate_json(raw_json)
```

### Scenario 35: `AllowInfNan` & `Strict` Per-Field Overrides (`Annotated[float, Strict()]`)

```python
from typing import Annotated
from pydantic import BaseModel, Field, Strict


class ModelHyperparams(BaseModel):
    # Allow coerced string->int for epochs, but enforce strict float (no "0.01" string) for lr
    epochs: int = Field(ge=1, le=1000)
    learning_rate: Annotated[float, Strict(), Field(gt=0.0, allow_inf_nan=False)]
```

### Scenario 36: `IPvAnyAddress`, `AnyHttpUrl`, and `SecretStr` Masking in Logs

```python
from pydantic import AnyHttpUrl, BaseModel, IPvAnyAddress, SecretStr


class WebhookTarget(BaseModel):
    callback_url: AnyHttpUrl
    allowlist_ip: IPvAnyAddress
    signing_secret: SecretStr


def log_target_safely(target: WebhookTarget) -> dict:
    # repr(target.signing_secret) -> SecretStr('**********')
    return {"url": str(target.callback_url), "ip": str(target.allowlist_ip), "secret": repr(target.signing_secret)}
```

### Scenario 37: `model_validate(..., from_attributes=True)` for SQLAlchemy / Dataclass ORM Hydration

```python
from dataclasses import dataclass
from pydantic import BaseModel, ConfigDict


@dataclass
class OrmUserRow:
    id: int
    email: str
    is_active: bool


class UserResponseDTO(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    email: str


def orm_to_dto(row: OrmUserRow) -> UserResponseDTO:
    """Read attributes directly from ORM/dataclass objects without .__dict__ conversion."""
    return UserResponseDTO.model_validate(row)
```

### Scenario 38: `pydantic-settings` CLI Flag Parsing (`cli_parse_args=True`)

```python
from pydantic_settings import BaseSettings, SettingsConfigDict


class WorkerCliSettings(BaseSettings):
    # Automatically binds --concurrency 8 and --dry-run from sys.argv alongside env vars!
    model_config = SettingsConfigDict(env_prefix="WORKER_", cli_parse_args=True)

    concurrency: int = 4
    dry_run: bool = False
```

### 12.3 Core Schema & Validator Hook Quick Reference

| Tool / Decorator | Scope | Purpose |
| :--- | :--- | :--- |
| `@field_validator("a", "b", mode="before")` | One or more fields | Pre-process raw input before Rust type coercion |
| `@field_validator("a", mode="after")` | One or more fields | Post-process/check typed value after Rust validation |
| `@model_validator(mode="before")` | Entire model input | Normalize envelope dicts before field extraction |
| `@model_validator(mode="after")` | Entire `self` instance | Cross-field invariants (`start_at < end_at`) |
| `@field_serializer("x")` | Single field output | Custom Python/JSON formatting (`when_used="json"`) |
| `@model_serializer` | Entire model output | Custom top-level dict/wire serialization |
| `TypeAdapter(T)` | Any Python type `T` | Validate/dump `list[T]`, `dict[K, V]`, `TypedDict`, `dataclass` |
| `RootModel[T]` | Top-level non-object | Validate top-level JSON arrays or scalars with `BaseModel` API |

---

## 🤖 13. JSON Schema, OpenAPI & Structured LLM Outputs

### 13.1 How `model_json_schema()` Emits Draft 2020-12 Schemas

Pydantic v2 generates standard **JSON Schema Draft 2020-12** (`$defs`, `anyOf`, `discriminator` mappings), which powers both **FastAPI OpenAPI 3.1** docs and **LLM Structured Outputs** (`response_format` / tool schemas).
- `mode="validation"` (default): Emits input schema (uses validation aliases, includes required input fields).
- `mode="serialization"`: Emits output schema (uses serialization aliases, includes `@computed_field`s).

### Scenario 39: `ByteSize` & `FiniteFloat` for Infrastructure Configs

```python
from pydantic import BaseModel, ByteSize, FiniteFloat


class CachePolicy(BaseModel):
    # Parses "512MB", "2GiB", "1024" automatically into integer bytes!
    max_memory: ByteSize
    # Rejects NaN, +inf, -inf even when allow_inf_nan=True on the model
    eviction_ratio: FiniteFloat
```

### Scenario 40: `SkipValidation` & `InstanceOf` for Non-Pydantic Runtime Objects

```python
from typing import Annotated
from pydantic import BaseModel, InstanceOf, SkipValidation


class DatabasePool:
    pass


class AppContext(BaseModel):
    # Validates isinstance(v, DatabasePool) without trying to serialize/coerce it
    pool: InstanceOf[DatabasePool]
    # Trusts pre-validated massive numpy/arrow buffer without scanning 1M elements
    raw_buffer: Annotated[list[float], SkipValidation()]
```

### Scenario 41: Dual Validation vs Serialization JSON Schemas (`mode="serialization"`)

```python
from pydantic import BaseModel, Field, computed_field


class OrderDTO(BaseModel):
    internal_id: int = Field(alias="id")
    unit_price: float
    qty: int

    @computed_field
    @property
    def total(self) -> float:
        return round(self.unit_price * self.qty, 2)


def compare_schemas() -> tuple[dict, dict]:
    # validation schema requires 'id', excludes 'total'
    in_schema = OrderDTO.model_json_schema(mode="validation")
    # serialization schema includes 'total'
    out_schema = OrderDTO.model_json_schema(mode="serialization")
    return in_schema, out_schema
```

### Scenario 42: `model_copy(deep=True)` vs Shallow `model_copy()` Mutation Trap

```python
from pydantic import BaseModel


class PipelineConfig(BaseModel):
    tags: list[str]


def safe_fork_config(base: PipelineConfig, extra_tag: str) -> tuple[PipelineConfig, PipelineConfig]:
    # WARNING: base.model_copy() shares the same `tags` list reference!
    # Always pass deep=True when mutating nested lists or dicts.
    forked = base.model_copy(deep=True)
    forked.tags.append(extra_tag)
    return base, forked
```

### Scenario 43: `TypeAdapter.dump_json()` for Zero-Wrapper List Serialization

```python
from pydantic import BaseModel, TypeAdapter


class MetricSample(BaseModel):
    name: str
    value: float


SAMPLE_LIST_ADAPTER = TypeAdapter(list[MetricSample])


def serialize_samples_fast(samples: list[MetricSample]) -> bytes:
    """Serialize a list of models directly to UTF-8 JSON bytes in Rust."""
    return SAMPLE_LIST_ADAPTER.dump_json(samples)
```

### Scenario 44: `ConfigDict(use_enum_values=True)` for Clean DB/JSON Enum Serialization

```python
from enum import StrEnum
from pydantic import BaseModel, ConfigDict


class JobStatus(StrEnum):
    QUEUED = "queued"
    RUNNING = "running"
    FAILED = "failed"


class JobRecord(BaseModel):
    model_config = ConfigDict(use_enum_values=True)
    job_id: str
    status: JobStatus
```

### Scenario 45: `Field(frozen=True)` Per-Field Immutability on an Otherwise Mutable Model

```python
from pydantic import BaseModel, ConfigDict, Field


class MutableOrder(BaseModel):
    model_config = ConfigDict(validate_assignment=True)

    # order_id cannot be reassigned after creation, while status can change
    order_id: str = Field(frozen=True)
    status: str = "pending"
```

### Scenario 46: `coerce_numbers_to_str=True` for Legacy XML/ERP Payloads

```python
from pydantic import BaseModel, ConfigDict


class ErpCustomer(BaseModel):
    # Accepts {"account_number": 900123} (int) and coerces to "900123" (str)
    model_config = ConfigDict(coerce_numbers_to_str=True)

    account_number: str
    zip_code: str
```

### Scenario 47: `model_validate(..., by_alias=True, by_name=True)` Dual-Key Ingestion

```python
from pydantic import BaseModel, Field


class ApiKeyRequest(BaseModel):
    key_name: str = Field(alias="keyName")


def parse_flexible(payload: dict) -> ApiKeyRequest:
    # Pydantic v2.11+ supports explicit by_alias / by_name flags per call
    return ApiKeyRequest.model_validate(payload, by_alias=True, by_name=True)
```

### Scenario 48: `Base64Bytes` & `Base64Str` for Binary Webhook Payloads

```python
from pydantic import Base64Bytes, BaseModel


class SignedArtifact(BaseModel):
    # Automatically decodes base64 JSON string -> Python bytes on validate,
    # and encodes Python bytes -> base64 JSON string on model_dump_json()!
    artifact_id: str
    signature_der: Base64Bytes


def roundtrip_signature(raw_json: str) -> tuple[bytes, str]:
    obj = SignedArtifact.model_validate_json(raw_json)
    return obj.signature_der, obj.model_dump_json()
```

### 13.2 Common `ValidationError` `type` Codes & HTTP 422 Mapping

| `err["type"]` | Meaning | Typical Cause |
| :--- | :--- | :--- |
| `missing` | Required field absent | Key omitted from JSON body |
| `extra_forbidden` | Unknown key when `extra="forbid"` | Typo in client field name or unversioned field |
| `int_parsing` / `float_parsing` | Unparseable numeric value | `"abc"` sent for `int` field |
| `string_too_short` / `string_too_long` | `min_length` / `max_length` violated | Empty string `""` or oversized bio |
| `greater_than` / `less_than_equal` | `gt` / `le` numeric bound violated | Negative quantity or >100% percentage |
| `union_tag_invalid` / `union_tag_not_found` | Discriminator value unknown or missing | Unrecognized `event_type` in webhook |
| `value_error` | Custom `@field_validator` / `@model_validator` raised `ValueError` | Business rule failure (e.g., `end < start`) |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 13: Visualization](13_matplotlib_seaborn_plotly_visualization.md) | [Module 15: HTTP Clients ➡️](15_http_clients_requests_httpx_aiohttp.md) |
| :--- | :--- | ---: |
