| [🏠 Back to Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 26: Build Systems, Ruff, uv & Docker](26_build_systems_ruff_uv_packaging_docker.md) | [➡️ Module 28: AI/ML Python Capstone Project](28_ai_ml_python_capstone_project.md) |
| :--- | :--- | :--- |

# 🧪 Module 27: Unit Testing with `pytest`, Fixtures, Mocking & ML/FastAPI Testing

## Detailed Plain-English Explanation (Start Here!)

Testing in Python is famously clean and low-boilerplate. Here is what `pytest` and Python mocking tools do in plain everyday language:

* **What is `pytest`?** `pytest` is Python's standard testing framework. Unlike older frameworks that force you to wrap tests in classes and memorize `assertEqual` / `assertTrue` methods, `pytest` automatically discovers any file named `test_*.py` and any function named `test_*()`, and lets you use Python's plain `assert` keyword.
* **What is `pytest` AST Assertion Rewriting?** Normally, if `assert total == 10` fails in Python, it just crashes with `AssertionError` without telling you what `total` was. Before running your tests, `pytest` quietly rewrites the **Abstract Syntax Tree (AST)** of your `assert` statements so that when a test fails, it prints a rich, side-by-side diff showing the exact values of every variable in the expression.
* **What are Fixtures (`@pytest.fixture`)?** A **fixture** is a reusable setup/cleanup helper function (for example, creating a temporary database connection or sample user). To use a fixture in a test, you just add its name as a function parameter (`def test_user(db_session):`)—`pytest` automatically runs the fixture, injects the result, and runs any cleanup code after `yield` when the test finishes.
* **What are `monkeypatch` and `unittest.mock`?** When testing code that calls an external API, reads an environment variable, or checks the clock, you don't want tests hitting real servers. `monkeypatch` safely swaps out environment variables or functions for the duration of one test and restores them afterward. `unittest.mock` (`MagicMock`, `AsyncMock`, `patch`) creates fake objects that record how they were called and return canned test responses.
* **Need deeper plain-English definitions?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for a full breakdown of AST rewriting, dependency injection, and mocking.

## For Java Developers

If you are coming from Java and have experience with **JUnit 5 (`@Test`, `@BeforeEach`, `@ParameterizedTest`, `@TempDir`)** and **Mockito (`@Mock`, `when().thenReturn()`, `verify()`)**, `pytest` replaces class-based test suites and `@BeforeEach` methods with plain functions and composable fixture dependency injection, while `unittest.mock` mirrors Mockito's stubbing and verification model.

---

## 📑 Table of Contents

1. [JUnit 5 & Mockito vs. `pytest` & `unittest.mock` Comparison](#1-junit-5--mockito-vs-pytest--unittestmock-comparison)
2. [Without-Library (`assert` & `unittest`) vs. With-Library (`pytest`)](#2-without-library-assert--unittest-vs-with-library-pytest)
3. [Pytest Internals: AST Assertion Rewriting & Fixture DAG](#3-pytest-internals-ast-assertion-rewriting--fixture-dag)
4. [Fixtures, Scopes, `yield` Teardown & `conftest.py`](#4-fixtures-scopes-yield-teardown--conftestpy)
5. [Parametrization (`@pytest.mark.parametrize`) & Markers](#5-parametrization-pytestmarkparametrize--markers)
6. [Testing Exceptions (`pytest.raises`), Warnings & Floating Point (`pytest.approx`)](#6-testing-exceptions-pytestraises-warnings--floating-point-pytestapprox)
7. [`monkeypatch` & `tmp_path` (Safe Environment & Filesystem Isolation)](#7-monkeypatch--tmp_path-safe-environment--filesystem-isolation)
8. [Mocking with `unittest.mock`: `MagicMock`, `AsyncMock`, `patch` & `autospec=True`](#8-mocking-with-unittestmock-magicmock-asyncmock-patch--autospectrue)
9. [Async Testing (`pytest-asyncio`) & Coverage (`pytest-cov`)](#9-async-testing-pytest-asyncio--coverage-pytest-cov)
10. [Testing FastAPI (`TestClient`, `AsyncClient` & `dependency_overrides`)](#10-testing-fastapi-testclient-asyncclient--dependency_overrides)
11. [Testing Data & ML Pipelines (NumPy, Pandas, PyTorch)](#11-testing-data--ml-pipelines-numpy-pandas-pytorch)
12. [Performance: Fixture Scoping & Parallel Execution (`pytest-xdist`)](#12-performance-fixture-scoping--parallel-execution-pytest-xdist)
13. [Final Real-Time Production Project: Complete Test Suite for an Async Pricing & ML Service](#13-final-real-time-production-project-complete-test-suite-for-an-async-pricing--ml-service)

---

## 1. JUnit 5 & Mockito vs. `pytest` & `unittest.mock` Comparison

| Testing Concept | Java (JUnit 5 + Mockito) | Python (`pytest` + `unittest.mock`) | Key Difference |
| :--- | :--- | :--- | :--- |
| **Test Discovery** | `@Test` methods in `*Test.java` | `test_*` functions in `test_*.py` | No class wrapper required in `pytest`! |
| **Assertions** | `assertEquals(expected, actual)` | Plain `assert actual == expected` | `pytest` rewrites `assert` AST to show rich diffs automatically. |
| **Setup / Teardown** | `@BeforeEach` / `@AfterEach` | `@pytest.fixture` with `yield` | Dependency-injected by parameter name; composable DAG. |
| **Class/Suite Setup** | `@BeforeAll` / `@AfterAll` | `@pytest.fixture(scope="module")` or `scope="session"` | Shared across module or entire test run. |
| **Temp Directory** | `@TempDir Path tmp` | Built-in `tmp_path: Path` fixture | Automatically created & cleaned up per test. |
| **Parameterized Tests** | `@ParameterizedTest` + `@CsvSource` | `@pytest.mark.parametrize("a,b,exp", [...])` | Native Python tuples/lists; supports `pytest.param(..., id=...)`. |
| **Exception Assertion** | `assertThrows(MyEx.class, () -> ...)` | `with pytest.raises(MyEx, match="..."):` | Context manager captures `exc_info.value`. |
| **Mock Object** | `Mockito.mock(Client.class)` | `MagicMock(spec=Client)` or `AsyncMock(spec=Client)` | Always pass `spec=` or `autospec=True` to catch typos! |
| **Stubbing Return/Error** | `when(m.call()).thenReturn(x)` | `m.call.return_value = x` / `.side_effect = Err()` | `side_effect` can also be a list `[r1, r2]` or callable. |
| **Verify Call** | `verify(m, times(1)).call("a")` | `m.call.assert_called_once_with("a")` | Built directly onto every `Mock` object. |
| **Spring `@MockBean`** | `@MockBean` overrides DI bean | `app.dependency_overrides[dep] = mock_dep` | Built into FastAPI's `Depends()` system. |
| **Coverage** | JaCoCo (`mvn test jacoco:report`) | `pytest --cov=src --cov-report=term-missing` | Powered by `coverage.py`. |

---

## 2. Without-Library (`assert` & `unittest`) vs. With-Library (`pytest`)

### 2.1 Without-Library: Raw `assert` and Stdlib `unittest`

* **Drawbacks of raw `assert`:** If `assert compute(3) == 10` fails, Python only prints `AssertionError`—you don't see what `compute(3)` actually returned!
* **Drawbacks of `unittest.TestCase`:** Requires inheriting from `unittest.TestCase`, using Java-style `self.assertEqual(a, b)` / `self.assertRaises(...)`, and lacks composable fixtures.

```python
import unittest


def add(a: int, b: int) -> int:
    return a + b


# WITHOUT PYTEST: Stdlib unittest (verbose, Java-like boilerplate)
class TestMathUnittest(unittest.TestCase):
    def setUp(self) -> None:
        self.base = 10

    def test_add(self) -> None:
        self.assertEqual(add(self.base, 5), 15)

    def test_zero_division(self) -> None:
        with self.assertRaises(ZeroDivisionError):
            _ = 1 / 0
```

### 2.2 With-Library: Idiomatic `pytest`

* **Input:** Plain functions `test_*` using standard Python `assert`.
* **Output:** Detailed failure introspection showing exact left/right values, dict diffs, and local variables.

```python
import pytest


def test_add() -> None:
    base = 10
    assert add(base, 5) == 15


def test_zero_division() -> None:
    with pytest.raises(ZeroDivisionError):
        _ = 1 / 0
```

---

## 3. Pytest Internals: AST Assertion Rewriting & Fixture DAG

### 3.1 How `assert a == b` Produces Rich Diffs

When `pytest` imports a `test_*.py` file, its custom PEP 302 import hook (`AssertionRewritingHook`) intercepts the `.py` source **before** CPython compiles it to bytecode:
1. It parses the file into an **AST** (`ast.parse`).
2. Every `ast.Assert` node is rewritten to evaluate sub-expressions into temporary variables, store intermediate results, and format a detailed diff if the condition is falsy.
3. This is why `assert {"a": 1, "b": 2} == {"a": 1, "b": 99}` prints:
   ```text
   E   AssertionError: assert {'a': 1, 'b': 2} == {'a': 1, 'b': 99}
   E     Omitting 1 identical items, use -vv to show
   E     Differing items:
   E     {'b': 2} != {'b': 99}
   ```

### 3.2 How Fixture Dependency Injection Works

Unlike JUnit's `@BeforeEach` (which runs blindly before every test), `pytest` builds a **Directed Acyclic Graph (DAG)** from function parameter names:
* If `test_checkout(cart, payment_gateway)` requests `cart` and `payment_gateway`, and `cart(db_session)` requests `db_session`, `pytest` resolves the topological order (`db_session` $\to$ `cart` $\to$ `payment_gateway` $\to$ `test_checkout`), caches each fixture according to its `scope`, and runs `yield` teardowns in reverse LIFO order.

---

## 4. Fixtures, Scopes, `yield` Teardown & `conftest.py`

### 4.1 Fixture Scopes

* `scope="function"` (default): Created and torn down for every test function.
* `scope="class"`: Shared across all methods in a `Test*` class.
* `scope="module"`: Shared across all tests in a single `.py` file.
* `scope="session"`: Created **once** for the entire `pytest` run (ideal for loading ML models, starting Docker testcontainers, or running DB migrations).

### 4.2 `conftest.py` (Hierarchical Shared Fixtures)

Any fixture placed in `tests/conftest.py` is **automatically discovered** by all test files in `tests/` and its subdirectories—**do not import `conftest.py`**!

```python
# tests/conftest.py
from collections.abc import Iterator
from dataclasses import dataclass
import pytest


@dataclass
class FakeDB:
    connected: bool = True
    rows: list[dict[str, object]] = None  # type: ignore[assignment]

    def __post_init__(self) -> None:
        if self.rows is None:
            self.rows = []


@pytest.fixture(scope="session")
def db_engine() -> Iterator[FakeDB]:
    """Session-scoped resource with guaranteed teardown after `yield`."""
    db = FakeDB(connected=True)
    yield db
    # Teardown runs even if tests fail!
    db.connected = False


@pytest.fixture
def clean_db(db_engine: FakeDB) -> Iterator[FakeDB]:
    """Function-scoped fixture that resets state before/after each test."""
    db_engine.rows.clear()
    yield db_engine
    db_engine.rows.clear()


@pytest.fixture
def user_factory():
    """Factory fixture: returns a builder function so tests can create custom objects."""
    def _make_user(name: str = "Alice", role: str = "viewer") -> dict[str, str]:
        return {"name": name, "role": role}
    return _make_user
```

---

## 5. Parametrization (`@pytest.mark.parametrize`) & Markers

* **Input:** List of argument tuples + `pytest.param(..., id=...)` for readable test names.
* **Output:** One independent test case per row (a failure in row 1 does not stop row 2).

```python
import pytest


def calculate_discount(price: float, tier: str) -> float:
    discounts = {"gold": 0.20, "silver": 0.10, "free": 0.0}
    if tier not in discounts:
        raise ValueError(f"Unknown tier: {tier}")
    return round(price * (1.0 - discounts[tier]), 2)


@pytest.mark.parametrize(
    ("price", "tier", "expected"),
    [
        pytest.param(100.0, "gold", 80.0, id="gold-20pct"),
        pytest.param(100.0, "silver", 90.0, id="silver-10pct"),
        pytest.param(50.0, "free", 50.0, id="free-no-discount"),
    ],
)
def test_calculate_discount(price: float, tier: str, expected: float) -> None:
    assert calculate_discount(price, tier) == expected


# Custom markers (register in pyproject.toml under [tool.pytest.ini_options] markers = [...])
@pytest.mark.slow
def test_heavy_integration() -> None:
    assert True
```

Run excluding slow tests: `uv run pytest -m "not slow"`.

---

## 6. Testing Exceptions (`pytest.raises`), Warnings & Floating Point (`pytest.approx`)

```python
import pytest


def test_invalid_tier_raises() -> None:
    """Verify both exception type and error message regex."""
    with pytest.raises(ValueError, match=r"Unknown tier: platinum"):
        calculate_discount(100.0, "platinum")


def test_floating_point_math() -> None:
    """Never use exact `==` for floats! Use pytest.approx (default rel=1e-6)."""
    assert 0.1 + 0.2 == pytest.approx(0.3)
    assert {"a": 0.1 + 0.2, "b": 1.0} == pytest.approx({"a": 0.3, "b": 1.0}, abs=1e-9)
```

---

## 7. `monkeypatch` & `tmp_path` (Safe Environment & Filesystem Isolation)

`monkeypatch` automatically reverts every environment variable, attribute, or `sys.path` change when the test finishes—preventing test-order pollution.

```python
import os
from pathlib import Path
import pytest


def get_api_endpoint() -> str:
    return os.environ.get("API_URL", "https://prod.example.com")


def save_report(output_dir: Path, content: str) -> Path:
    target = output_dir / "report.txt"
    target.write_text(content, encoding="utf-8")
    return target


def test_env_override_with_monkeypatch(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("API_URL", "https://staging.example.com")
    assert get_api_endpoint() == "https://staging.example.com"
    # After this test exits, API_URL is automatically restored!


def test_file_write_with_tmp_path(tmp_path: Path) -> None:
    out = save_report(tmp_path, "OK")
    assert out.exists()
    assert out.read_text(encoding="utf-8") == "OK"
```

---

## 8. Mocking with `unittest.mock`: `MagicMock`, `AsyncMock`, `patch` & `autospec=True`

### 8.1 The #1 Mocking Trap in Python: Unspecced Mocks

A plain `MagicMock()` silently accepts **any** method name, including typos (`mock_client.fetech_user()` succeeds instead of raising `AttributeError`!). **Always** use `spec=ClassName` or `patch(..., autospec=True)`.

### 8.2 Synchronous & Asynchronous Mocking Patterns

```python
from unittest.mock import AsyncMock, MagicMock, patch
import pytest


class PaymentClient:
    def charge(self, user_id: str, amount: float) -> str:
        raise RuntimeError("Real network call")

    async def refund(self, tx_id: str) -> bool:
        raise RuntimeError("Real async network call")


def process_checkout(client: PaymentClient, user_id: str, amount: float) -> dict[str, object]:
    if amount <= 0:
        raise ValueError("Amount must be positive")
    tx_id = client.charge(user_id, amount)
    return {"status": "paid", "tx_id": tx_id}


def test_process_checkout_with_spec_mock() -> None:
    # spec=PaymentClient guarantees calling a nonexistent method raises AttributeError!
    mock_client = MagicMock(spec=PaymentClient)
    mock_client.charge.return_value = "tx_999"

    result = process_checkout(mock_client, "u_1", 49.99)

    assert result == {"status": "paid", "tx_id": "tx_999"}
    mock_client.charge.assert_called_once_with("u_1", 49.99)


def test_side_effect_for_retries() -> None:
    """side_effect as a list returns/raises sequentially across calls."""
    mock_client = MagicMock(spec=PaymentClient)
    mock_client.charge.side_effect = [TimeoutError("flaky"), "tx_retry_ok"]

    with pytest.raises(TimeoutError):
        process_checkout(mock_client, "u_1", 10.0)
    assert process_checkout(mock_client, "u_1", 10.0)["tx_id"] == "tx_retry_ok"


@pytest.mark.asyncio
async def test_async_mock() -> None:
    mock_client = AsyncMock(spec=PaymentClient)
    mock_client.refund.return_value = True

    ok = await mock_client.refund("tx_999")
    assert ok is True
    mock_client.refund.assert_awaited_once_with("tx_999")
```

### 8.3 `patch` Target Rule: Patch Where It Is *Looked Up*, Not Where It Is Defined!

If `service.py` does `from httpx import get`, you must patch `"service.get"`, **not** `"httpx.get"`, because `service.py` already bound a local reference to `get`.

```python
# Using context manager or decorator with autospec=True
def test_patch_example() -> None:
    with patch.object(PaymentClient, "charge", autospec=True, return_value="tx_patched") as m:
        client = PaymentClient()
        assert client.charge("u_2", 20.0) == "tx_patched"
        m.assert_called_once()
```

---

## 9. Async Testing (`pytest-asyncio`) & Coverage (`pytest-cov`)

### 9.1 `pyproject.toml` Configuration

```toml
[tool.pytest.ini_options]
testpaths = ["tests"]
asyncio_mode = "auto"  # No need to repeat @pytest.mark.asyncio on every async def test_*!

[tool.coverage.run]
source = ["src"]
branch = true  # Measure branch coverage (if/else), not just line coverage

[tool.coverage.report]
show_missing = true
fail_under = 85
omit = ["*/__init__.py", "*/migrations/*"]
```

```bash
# Run tests with branch coverage report showing exact uncovered line numbers
uv run pytest --cov=src --cov-branch --cov-report=term-missing
```

---

## 10. Testing FastAPI (`TestClient`, `AsyncClient` & `dependency_overrides`)

In Spring Boot, you use `@WebMvcTest` + `@MockBean`. In FastAPI, you use `TestClient(app)` (for sync tests) or `httpx.AsyncClient(transport=ASGITransport(app=app))` (for async tests), and swap dependencies cleanly via `app.dependency_overrides`.

```python
from fastapi import Depends, FastAPI, HTTPException
from fastapi.testclient import TestClient
import pytest


def get_repo() -> dict[str, str]:
    # Imagine this connects to Postgres in production
    return {"item_1": "Production Laptop"}


app = FastAPI()


@app.get("/items/{item_id}")
def read_item(item_id: str, repo: dict[str, str] = Depends(get_repo)) -> dict[str, str]:
    if item_id not in repo:
        raise HTTPException(status_code=404, detail="Item not found")
    return {"id": item_id, "name": repo[item_id]}


@pytest.fixture
def client() -> TestClient:
    # Override DB dependency with fast in-memory dict
    app.dependency_overrides[get_repo] = lambda: {"item_1": "Test Laptop"}
    with TestClient(app) as c:
        yield c
    app.dependency_overrides.clear()  # Always clean up!


def test_read_item_success(client: TestClient) -> None:
    resp = client.get("/items/item_1")
    assert resp.status_code == 200
    assert resp.json() == {"id": "item_1", "name": "Test Laptop"}


def test_read_item_not_found(client: TestClient) -> None:
    resp = client.get("/items/missing")
    assert resp.status_code == 404
```

---

## 11. Testing Data & ML Pipelines (NumPy, Pandas, PyTorch)

Standard `assert df1 == df2` or `assert tensor1 == tensor2` raises `ValueError: The truth value of a DataFrame/Tensor is ambiguous`. Always use dedicated numerical/data assertion helpers.

### 11.1 NumPy & Pandas Assertions

```python
import numpy as np
import pandas as pd


def normalize_features(df: pd.DataFrame) -> pd.DataFrame:
    out = df.copy()
    out["score_norm"] = (out["score"] - out["score"].mean()) / out["score"].std(ddof=0)
    return out


def test_normalize_features() -> None:
    raw = pd.DataFrame({"id": [1, 2, 3], "score": [10.0, 20.0, 30.0]})
    result = normalize_features(raw)

    expected_norm = np.array([-1.22474487, 0.0, 1.22474487])
    np.testing.assert_allclose(result["score_norm"].to_numpy(), expected_norm, rtol=1e-6)

    # Full DataFrame equality with floating-point tolerance
    expected_df = pd.DataFrame({
        "id": [1, 2, 3],
        "score": [10.0, 20.0, 30.0],
        "score_norm": expected_norm,
    })
    pd.testing.assert_frame_equal(result, expected_df, atol=1e-6)
```

### 11.2 PyTorch Model Testing (Shapes, Determinism, Gradients & `eval()`)

What should you unit-test in a PyTorch neural network?
1. **Output shape & dtype** for arbitrary batch sizes.
2. **No `NaN` / `Inf`** values in forward pass.
3. **Gradient flow** (every trainable parameter receives non-zero `.grad` after `loss.backward()`).
4. **Deterministic inference** in `model.eval()` mode (`torch.no_grad()`).

```python
import torch
import torch.nn as nn


class TabularClassifier(nn.Module):
    def __init__(self, in_features: int, num_classes: int) -> None:
        super().__init__()
        self.net = nn.Sequential(
            nn.Linear(in_features, 16),
            nn.ReLU(),
            nn.Dropout(0.2),
            nn.Linear(16, num_classes),
        )

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        return self.net(x)


def test_pytorch_model_contract() -> None:
    torch.manual_seed(42)
    model = TabularClassifier(in_features=8, num_classes=3)
    x = torch.randn(4, 8)  # Batch of 4

    # 1. Forward pass shape & finiteness
    logits = model(x)
    assert logits.shape == (4, 3)
    assert torch.isfinite(logits).all()

    # 2. Gradient flow check
    loss = logits.sum()
    loss.backward()
    for name, param in model.named_parameters():
        assert param.grad is not None, f"Missing gradient for {name}"
        assert torch.isfinite(param.grad).all()

    # 3. Deterministic eval mode (Dropout disabled)
    model.eval()
    with torch.no_grad():
        out1 = model(x)
        out2 = model(x)
    torch.testing.assert_close(out1, out2)
```

---

## 12. Performance: Fixture Scoping & Parallel Execution (`pytest-xdist`)

* **Scope expensive setup:** Loading a 500MB ML model or running Alembic migrations in `scope="function"` slows 200 tests from 2 seconds to 5 minutes. Move them to `scope="session"`.
* **Parallelize across CPU cores:** Install `pytest-xdist` and run `uv run pytest -n auto` to spawn one worker process per CPU core. Ensure tests do not hardcode shared filenames or TCP ports (use `tmp_path` and `TestClient`).

---

## 13. Final Real-Time Production Project: Complete Test Suite for an Async Pricing & ML Service

Below is a full, production-grade service (`src/pricing_api.py`) paired with a comprehensive `pytest` suite (`tests/test_pricing_api.py`) demonstrating **fixtures, `yield`, `monkeypatch`, `@pytest.mark.parametrize`, `pytest.raises`, `AsyncMock`, `FastAPI TestClient`, `dependency_overrides`, and `np.testing.assert_allclose`**.

```python
# src/pricing_api.py
from __future__ import annotations

import os
from typing import Protocol

import numpy as np
from fastapi import Depends, FastAPI, HTTPException
from pydantic import BaseModel, Field


class FXClient(Protocol):
    async def get_rate(self, currency: str) -> float: ...


class LiveFXClient:
    async def get_rate(self, currency: str) -> float:
        raise RuntimeError("External FX API should be mocked in unit tests")


def get_fx_client() -> FXClient:
    return LiveFXClient()


def get_tax_rate() -> float:
    return float(os.environ.get("DEFAULT_TAX_RATE", "0.08"))


class QuoteRequest(BaseModel):
    base_prices: list[float] = Field(min_length=1)
    currency: str = Field(pattern="^[A-Z]{3}$")


class QuoteResponse(BaseModel):
    currency: str
    subtotal: float
    tax: float
    total: float


app = FastAPI(title="Pricing & FX Service")


@app.post("/v1/quote", response_model=QuoteResponse)
async def compute_quote(
    req: QuoteRequest,
    fx: FXClient = Depends(get_fx_client),
    tax_rate: float = Depends(get_tax_rate),
) -> QuoteResponse:
    if any(p <= 0 for p in req.base_prices):
        raise HTTPException(status_code=422, detail="All base prices must be positive")

    rate = await fx.get_rate(req.currency)
    converted = np.asarray(req.base_prices, dtype=np.float64) * rate
    subtotal = float(np.sum(converted))
    tax = round(subtotal * tax_rate, 4)
    return QuoteResponse(
        currency=req.currency,
        subtotal=round(subtotal, 4),
        tax=tax,
        total=round(subtotal + tax, 4),
    )
```

```python
# tests/test_pricing_api.py
from __future__ import annotations

from collections.abc import Iterator
from unittest.mock import AsyncMock

import numpy as np
import pytest
from fastapi.testclient import TestClient

from pricing_api import FXClient, app, get_fx_client


@pytest.fixture
def mock_fx() -> AsyncMock:
    client = AsyncMock(spec=FXClient)
    client.get_rate.return_value = 1.25  # e.g., USD -> CAD
    return client


@pytest.fixture
def api_client(mock_fx: AsyncMock) -> Iterator[TestClient]:
    app.dependency_overrides[get_fx_client] = lambda: mock_fx
    with TestClient(app) as client:
        yield client
    app.dependency_overrides.clear()


@pytest.mark.parametrize(
    ("prices", "currency", "tax_env", "expected_total"),
    [
        pytest.param([10.0, 30.0], "CAD", "0.10", 55.0, id="cad-10pct-tax"),
        pytest.param([100.0], "EUR", "0.00", 125.0, id="eur-zero-tax"),
    ],
)
def test_compute_quote_success(
    api_client: TestClient,
    mock_fx: AsyncMock,
    monkeypatch: pytest.MonkeyPatch,
    prices: list[float],
    currency: str,
    tax_env: str,
    expected_total: float,
) -> None:
    monkeypatch.setenv("DEFAULT_TAX_RATE", tax_env)

    resp = api_client.post("/v1/quote", json={"base_prices": prices, "currency": currency})

    assert resp.status_code == 200
    body = resp.json()
    assert body["currency"] == currency
    np.testing.assert_allclose(body["total"], expected_total, rtol=1e-6)
    mock_fx.get_rate.assert_awaited_once_with(currency)


def test_compute_quote_rejects_non_positive_price(api_client: TestClient) -> None:
    resp = api_client.post("/v1/quote", json={"base_prices": [10.0, -5.0], "currency": "CAD"})
    assert resp.status_code == 422
    assert "positive" in resp.json()["detail"]
```


---

## 14. Advanced `unittest.mock` Patterns (`ArgumentCaptor`, `call`, `httpx.MockTransport`)

### 14.1 Capturing Arguments (Mockito `ArgumentCaptor` Equivalent)

In Mockito, you declare `ArgumentCaptor<Order> captor`. In Python `unittest.mock`, every `Mock` automatically records every call in `mock.call_args` (last call) and `mock.call_args_list` (all calls).

```python
from unittest.mock import MagicMock, call


class EventBus:
    def publish(self, topic: str, payload: dict[str, object]) -> None:
        raise NotImplementedError


def emit_audit_events(bus: EventBus, user_id: str) -> None:
    bus.publish("audit.login", {"user": user_id, "step": 1})
    bus.publish("audit.sync", {"user": user_id, "step": 2})


def test_argument_capture_and_order() -> None:
    bus = MagicMock(spec=EventBus)
    emit_audit_events(bus, "u_42")

    # Verify exact sequence of calls
    bus.publish.assert_has_calls([
        call("audit.login", {"user": "u_42", "step": 1}),
        call("audit.sync", {"user": "u_42", "step": 2}),
    ])

    # Inspect individual captured arguments (like ArgumentCaptor.getAllValues())
    first_call_args, first_call_kwargs = bus.publish.call_args_list[0]
    assert first_call_args[0] == "audit.login"
    assert first_call_args[1]["user"] == "u_42"
```

### 14.2 Mocking External HTTP Calls Cleanly with `httpx.MockTransport`

Instead of patching `httpx.AsyncClient.get` internals, `httpx` provides a first-class `MockTransport` for deterministic, zero-network HTTP testing (similar to OkHttp `MockWebServer`):

```python
import httpx
import pytest


async def fetch_user_profile(client: httpx.AsyncClient, user_id: str) -> dict[str, object]:
    resp = await client.get(f"https://api.example.com/users/{user_id}")
    resp.raise_for_status()
    return resp.json()  # type: ignore[no-any-return]


@pytest.mark.asyncio
async def test_fetch_user_profile_with_mock_transport() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        assert request.url.path == "/users/42"
        return httpx.Response(200, json={"id": "42", "tier": "enterprise"})

    transport = httpx.MockTransport(handler)
    async with httpx.AsyncClient(transport=transport) as client:
        profile = await fetch_user_profile(client, "42")

    assert profile["tier"] == "enterprise"
```

---

## 15. Testing Logs (`caplog`), Stdout (`capsys`) & Indirect Parametrization

### 15.1 `caplog` & `capsys`

In Java, testing log output requires attaching a custom Logback `ListAppender`. In `pytest`, `caplog` and `capsys` are built-in fixtures.

```python
import logging
import pytest

logger = logging.getLogger("billing")


def charge_card(amount: float) -> None:
    if amount > 10_000:
        logger.warning("High-value transaction flagged: %.2f", amount)
    print(f"Charged {amount:.2f}")


def test_logging_and_stdout(
    caplog: pytest.LogCaptureFixture,
    capsys: pytest.CaptureFixture[str],
) -> None:
    with caplog.at_level(logging.WARNING, logger="billing"):
        charge_card(15_000.0)

    assert "High-value transaction flagged: 15000.00" in caplog.text
    captured = capsys.readouterr()
    assert captured.out.strip() == "Charged 15000.00"
```

### 15.2 `pytest.skip`, `pytest.xfail` & Indirect Parametrization

```python
import sys
import pytest


@pytest.mark.skipif(sys.platform == "win32", reason="POSIX file permissions only")
def test_posix_chmod() -> None:
    assert True


@pytest.mark.xfail(reason="Known upstream bug #142, fix pending", strict=True)
def test_known_issue() -> None:
    assert 1 == 2


@pytest.fixture
def multiplier(request: pytest.FixtureRequest) -> int:
    return int(request.param) * 10


@pytest.mark.parametrize("multiplier", [1, 2, 3], indirect=True)
def test_indirect_fixture(multiplier: int) -> None:
    assert multiplier in {10, 20, 30}
```

---

## 16. Testing SQLAlchemy 2.0 with Transactional Rollback (`SAVEPOINT`)

In Spring Boot, `@DataJpaTest` wraps each test in a transaction and rolls it back at the end. Here is the exact SQLAlchemy 2.0 + `pytest` equivalent using an in-memory SQLite (or Postgres) engine and `SAVEPOINT` rollback:

```python
# tests/test_db_rollback.py
from collections.abc import Iterator
import pytest
from sqlalchemy import String, create_engine, select
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column


class Base(DeclarativeBase):
    pass


class Customer(Base):
    __tablename__ = "customers"
    id: Mapped[int] = mapped_column(primary_key=True)
    email: Mapped[str] = mapped_column(String(120), unique=True)


@pytest.fixture(scope="session")
def engine():
    eng = create_engine("sqlite:///:memory:")
    Base.metadata.create_all(eng)
    return eng


@pytest.fixture
def db_session(engine) -> Iterator[Session]:
    """Each test runs inside a transaction that always rolls back on teardown."""
    connection = engine.connect()
    transaction = connection.begin()
    session = Session(bind=connection)
    try:
        yield session
    finally:
        session.close()
        transaction.rollback()
        connection.close()


def test_insert_customer_isolated(db_session: Session) -> None:
    db_session.add(Customer(email="alice@example.com"))
    db_session.flush()
    found = db_session.scalar(select(Customer).where(Customer.email == "alice@example.com"))
    assert found is not None


def test_previous_customer_was_rolled_back(db_session: Session) -> None:
    found = db_session.scalar(select(Customer).where(Customer.email == "alice@example.com"))
    assert found is None  # 100% isolated!
```

---

## 17. True Async FastAPI Testing (`httpx.AsyncClient` + `ASGITransport`)

While `TestClient` runs FastAPI's ASGI app synchronously in a background thread, `httpx.AsyncClient` with `ASGITransport` tests async endpoints, streaming responses, and async DB sessions directly on your test's event loop:

```python
import httpx
import pytest
from fastapi import FastAPI

async_app = FastAPI()


@async_app.get("/ping")
async def ping() -> dict[str, str]:
    return {"pong": "ok"}


@pytest.mark.asyncio
async def test_async_endpoint() -> None:
    transport = httpx.ASGITransport(app=async_app)
    async with httpx.AsyncClient(transport=transport, base_url="http://test") as ac:
        resp = await ac.get("/ping")
    assert resp.status_code == 200
    assert resp.json() == {"pong": "ok"}
```

---

## 18. Property-Based Testing with `hypothesis` (Quick Intro)

Like `jqwik` in Java, `hypothesis` generates hundreds of edge-case inputs (empty lists, negative numbers, Unicode, `NaN`) automatically and shrinks failing cases to the minimal counterexample:

```python
from hypothesis import given
from hypothesis import strategies as st


def encode_rle(text: str) -> list[tuple[str, int]]:
    if not text:
        return []
    out: list[tuple[str, int]] = []
    curr, count = text[0], 1
    for ch in text[1:]:
        if ch == curr:
            count += 1
        else:
            out.append((curr, count))
            curr, count = ch, 1
    out.append((curr, count))
    return out


def decode_rle(pairs: list[tuple[str, int]]) -> str:
    return "".join(ch * count for ch, count in pairs)


@given(st.text())
def test_rle_roundtrip(s: str) -> None:
    """Property: decode(encode(s)) == s for ANY arbitrary Unicode string."""
    assert decode_rle(encode_rle(s)) == s
```

---

## 19. Pytest CLI Quick Reference

| Command | Purpose |
| :--- | :--- |
| `uv run pytest` | Run all discovered tests |
| `uv run pytest -x` | Stop on first failure (fail-fast) |
| `uv run pytest --lf` | Re-run only tests that failed in the last run |
| `uv run pytest -k "quote and not slow"` | Filter tests by name expression |
| `uv run pytest -s` | Disable stdout capture (show `print()` output live) |
| `uv run pytest --durations=10` | Print the 10 slowest tests/fixtures |
| `uv run pytest -n auto` | Run tests in parallel across CPU cores (`pytest-xdist`) |
| `uv run pytest --cov=src --cov-report=html` | Generate HTML coverage report in `htmlcov/` |


---

## 20. `pytest` Internals: `AssertionRewriter` Import Hook & Fixture DAG

Why does `assert a == b` in `pytest` print rich diffs of dictionaries, sets, and intermediate sub-expressions without requiring `assertEquals(a, b)` like Java JUnit?

### 20.1 How `_pytest.assertion.rewrite` Works

Before `pytest` imports any `test_*.py` (or `conftest.py`) file, it installs a PEP 451 `MetaPathFinder` / `Loader` (`AssertionRewritingHook`) at the front of `sys.meta_path`:
1. **AST Interception:** When Python imports a test module, the hook parses the source into an `ast.Module` instead of loading `.pyc` directly.
2. **AST Rewriting:** `AssertionRewriter.visit_Assert()` transforms every `assert expr` into temporary variable assignments for each sub-expression, evaluates `expr`, and—only on failure—formats a rich diff via `_pytest.assertion.util.assertrepr_compare`.
3. **Bytecode Caching:** The rewritten AST is compiled and cached as `*.pytest_cache` / `__pycache__/test_foo.cpython-312-pytest-8.x.pyc` so subsequent runs pay zero AST-rewriting cost.

> **Gotcha:** Helper assertion functions placed in *non-test* modules (e.g., `tests/helpers/assertions.py`) are **not** rewritten unless you explicitly register them in `conftest.py`:
> ```python
> import pytest
> pytest.register_assert_rewrite("tests.helpers.assertions")
> ```

### 20.2 Fixture Dependency DAG, Scopes & `request.addfinalizer`

`pytest` resolves fixtures into a **Directed Acyclic Graph (DAG)** at collection time. A fixture's `scope` (`function` $\to$ `class` $\to$ `module` $\to$ `package` $\to$ `session`) dictates its cache lifetime, and `pytest` enforces a strict rule: **a wider-scoped fixture cannot depend on a narrower-scoped fixture** (`ScopeMismatch` error).

While `yield` fixtures handle simple setup/teardown, **`request.addfinalizer()`** is essential when:
- Setup registers **multiple** resources dynamically in a loop (if resource #2 fails, resource #1's finalizer still runs!).
- Teardown behavior depends on `request.node` (e.g., capturing a screenshot or DB dump *only* when `request.node.rep_call.failed` is `True`).

```python
from __future__ import annotations

from collections.abc import Callable
from dataclasses import dataclass, field
import pytest


@dataclass
class EphemeralQueue:
    name: str
    messages: list[str] = field(default_factory=list)
    closed: bool = False

    def close(self) -> None:
        self.closed = True
        self.messages.clear()


@pytest.fixture
def queue_factory(request: pytest.FixtureRequest) -> Callable[[str], EphemeralQueue]:
    """
    Factory fixture using request.addfinalizer() so EVERY created queue
    is guaranteed to be closed in LIFO order, even if a later creation raises.
    """
    created: list[EphemeralQueue] = []

    def _make_queue(name: str) -> EphemeralQueue:
        q = EphemeralQueue(name=name)
        created.append(q)
        # Register per-resource cleanup immediately upon creation
        request.addfinalizer(q.close)
        return q

    return _make_queue


def test_multi_queue_cleanup(queue_factory: Callable[[str], EphemeralQueue]) -> None:
    inbound = queue_factory("orders.in")
    dlq = queue_factory("orders.dlq")
    inbound.messages.append("msg-1")
    assert not inbound.closed and not dlq.closed
```

---

## 21. Parallel Execution with `pytest-xdist`: Worker Isolation

Running `pytest -n auto` spawns $W$ independent worker subprocesses (`gw0`, `gw1`, ...). **Session-scoped fixtures run once per worker, NOT once globally!** If 8 workers all connect to the same Postgres database `test_db` or bind port `8000`, they will race and flake.

| Resource | Unsafe in `pytest-xdist` | Safe Worker-Isolated Pattern |
| :--- | :--- | :--- |
| **Database** | Shared `test_db` | Append `worker_id` (`test_db_gw0`, `test_db_gw1`) or schema-per-worker |
| **Temp Files** | Hardcoded `/tmp/cache.json` | Built-in `tmp_path` / `tmp_path_factory` (auto-isolated per worker) |
| **Local Ports** | Hardcoded `localhost:8000` | Bind port `0` (`socket.bind(("", 0))`) and read `getsockname()[1]` |
| **Global Singleton** | Shared Redis key `rate:user1` | Prefix keys with `f"{worker_id}:{uuid4()}"` |

```python
import os
import pytest


@pytest.fixture(scope="session")
def worker_db_url(worker_id: str) -> str:
    """
    `worker_id` is provided by pytest-xdist ("gw0", "gw1", ..., or "master" when -n is off).
    Each worker gets an isolated Postgres database or SQLite file.
    """
    base = os.getenv("TEST_PG_BASE", "postgresql+psycopg://postgres:postgres@localhost:5432")
    suffix = "local" if worker_id == "master" else worker_id
    return f"{base}/app_test_{suffix}"
```

---

## 22. `unittest.mock`: `create_autospec` vs `spec` Trap

Using bare `MagicMock()` or `Mock(spec=...)` hides breaking API changes—if someone renames a method or adds a required parameter, tests with `MagicMock` **keep passing** while production crashes.

| Mock Variant | Checks Attribute Exists? | Checks Function Signature / Arity? | Checks Nested Methods' Signatures? |
| :--- | :--- | :--- | :--- |
| `MagicMock()` | No (invents any attribute!) | No | No |
| `Mock(spec=Client)` | Yes | **No!** (`mock.charge("wrong", 1, 2, 3)` passes!) | No |
| `create_autospec(Client, instance=True)` | Yes | **Yes!** (`TypeError` on wrong args) | **Yes!** |
| `patch("mod.Client", autospec=True)` | Yes | **Yes!** | **Yes!** |

```python
from unittest.mock import Mock, create_autospec
import pytest


class PaymentGateway:
    def charge(self, customer_id: str, amount_cents: int, currency: str = "USD") -> str:
        raise NotImplementedError("Live network call")


def test_spec_trap_vs_create_autospec() -> None:
    # TRAP: `Mock(spec=...)` allows completely wrong signatures!
    weak_mock = Mock(spec=PaymentGateway)
    weak_mock.charge("only_one_arg")  # Silently succeeds! Bug hidden!

    # SAFE: `create_autospec(..., instance=True)` enforces exact signature
    strict_mock = create_autospec(PaymentGateway, instance=True)
    with pytest.raises(TypeError, match="missing a required argument: 'amount_cents'"):
        strict_mock.charge("cust_123")  # Caught immediately!

    strict_mock.charge.return_value = "ch_999"
    assert strict_mock.charge("cust_123", 4999) == "ch_999"
    strict_mock.charge.assert_called_once_with("cust_123", 4999)
```

---

## 23. HTTP Mocking: `httpx.MockTransport` & `respx`

Never monkeypatch `requests.get` or `httpx.AsyncClient.post` directly—you bypass URL routing, query-param encoding, header serialization, and timeout handling. Instead, inject a transport layer (`httpx.MockTransport`) or use `respx` so the real `httpx` client stack executes end-to-end.

```python
import httpx
import pytest


class WeatherClient:
    def __init__(self, client: httpx.AsyncClient) -> None:
        self._client = client

    async def get_temp_c(self, city: str) -> float:
        resp = await self._client.get("https://api.weather.internal/v1/current", params={"city": city})
        resp.raise_for_status()
        return float(resp.json()["temp_c"])


@pytest.mark.asyncio
async def test_weather_client_with_mock_transport() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        assert request.url.path == "/v1/current"
        if request.url.params.get("city") == "Seattle":
            return httpx.Response(200, json={"temp_c": 14.5})
        return httpx.Response(404, json={"error": "unknown city"})

    transport = httpx.MockTransport(handler)
    async with httpx.AsyncClient(transport=transport) as http_client:
        weather = WeatherClient(http_client)
        assert await weather.get_temp_c("Seattle") == 14.5

        with pytest.raises(httpx.HTTPStatusError):
            await weather.get_temp_c("Atlantis")
```

---

## 24. Time Traveling: `freezegun` vs `time-machine`

| Library | Mechanism | Speed | Supports `time.monotonic()` / `asyncio` / C extensions? |
| :--- | :--- | :--- | :--- |
| **`freezegun`** | Pure-Python monkeypatching of `datetime`, `time` | Slower on large module trees | Partial (C extensions like `pydantic` C-level `datetime.now` can bypass it) |
| **`time-machine`** | C-level CPython capsule/function patching | 10–50× faster | **Yes**—patches at CPython C-API level, works with `tick=False` |

```python
from datetime import datetime, timezone
import time_machine


def is_token_expired(issued_at: datetime, ttl_seconds: int) -> bool:
    now = datetime.now(timezone.utc)
    return (now - issued_at).total_seconds() > ttl_seconds


def test_token_expiration_with_time_machine() -> None:
    issued = datetime(2026, 1, 1, 12, 0, 0, tzinfo=timezone.utc)
    with time_machine.travel(issued, tick=False) as traveller:
        assert is_token_expired(issued, ttl_seconds=60) is False
        # Jump forward 61 seconds deterministically
        traveller.shift(61)
        assert is_token_expired(issued, ttl_seconds=60) is True
```

---

## 25. Mutation Testing (`mutmut`) & Advanced `hypothesis` Strategies

### 25.1 Mutation Testing with `mutmut`

100% line coverage only proves lines were *executed*, not that your assertions would catch a bug. **Mutation testing** injects small faults (mutants) into `src/`—flipping `>` to `>=`, `+` to `-`, `True` to `False`, `and` to `or`—and runs `pytest`.
- **Killed mutant:** `pytest` fails $\to$ your tests caught the bug.
- **Survived mutant:** `pytest` still passes $\to$ you have a blind spot in your assertions!

```bash
# Run mutmut on your package
uv run mutmut run --paths-to-mutate=src/my_service/pricing.py
# Inspect surviving mutants
uv run mutmut results
uv run mutmut show 42
```

### 25.2 Custom `hypothesis` Strategies & Stateful Testing

Beyond `@given(st.text())`, `hypothesis` provides `@st.composite` for domain-valid objects (e.g., valid order books, balanced trees, non-overlapping date ranges) and `assume()` to filter invalid combinations cleanly.

```python
from dataclasses import dataclass
from hypothesis import given, settings
from hypothesis import strategies as st


@dataclass(frozen=True)
class DiscountRule:
    subtotal_cents: int
    discount_pct: int  # 0..100


@st.composite
def valid_discount_rules(draw: st.DrawFn) -> DiscountRule:
    subtotal = draw(st.integers(min_value=0, max_value=10_000_00))
    pct = draw(st.integers(min_value=0, max_value=100))
    return DiscountRule(subtotal_cents=subtotal, discount_pct=pct)


def apply_discount(rule: DiscountRule) -> int:
    # Integer math avoids float rounding drift
    return rule.subtotal_cents - (rule.subtotal_cents * rule.discount_pct) // 100


@settings(max_examples=200)
@given(valid_discount_rules())
def test_discount_invariants(rule: DiscountRule) -> None:
    final_price = apply_discount(rule)
    assert 0 <= final_price <= rule.subtotal_cents
    if rule.discount_pct == 0:
        assert final_price == rule.subtotal_cents
    if rule.discount_pct == 100:
        assert final_price == 0
```

---

## 26. Production War Room: 5 Real-World Testing & Mocking RCAs

### RCA-1: Patching the Definition Module Instead of the Import Site
- **Symptom:** `@patch("app.clock.utc_now")` had zero effect; the test still called the real `utc_now()` and flaked at midnight UTC.
- **Root Cause:** `app/service.py` used `from app.clock import utc_now`, binding a local reference `app.service.utc_now`. Patching `app.clock.utc_now` did not rebind `app.service.utc_now`.
- **Fix:** Always patch **where the symbol is looked up** (`@patch("app.service.utc_now")`), or inject dependencies explicitly via function/constructor parameters.

### RCA-2: `Mock(spec=...)` Passing Tests After Breaking Signature Refactor
- **Symptom:** Production threw `TypeError: send_email() missing 1 required positional argument: 'idempotency_key'` despite 98% unit test coverage.
- **Root Cause:** Tests used `Mock(spec=EmailClient)`, which validates attribute names (`send_email` exists) but **never** validates parameter counts or keyword arguments.
- **Fix:** Replace `Mock(spec=...)` with `create_autospec(EmailClient, instance=True)` or `patch(..., autospec=True)`.

### RCA-3: `pytest-xdist` Flaky DB Deadlocks in CI
- **Symptom:** Tests passed locally with `pytest` and failed randomly 20% of the time in CI with `pytest -n 4` (`UniqueViolation` / `DeadlockDetected`).
- **Root Cause:** Session-scoped DB fixture created tables in the same `test_db` across all 4 `xdist` workers (`gw0`–`gw3`), causing concurrent `TRUNCATE` and `INSERT` collisions.
- **Fix:** Key the database name/schema on `worker_id` (`app_test_{worker_id}`) so each worker owns an isolated database.

### RCA-4: Mutable Default Fixture State Leaking Across Tests
- **Symptom:** `test_cart_empty` passed alone, but failed when run after `test_cart_checkout`.
- **Root Cause:** A `module`-scoped fixture returned a shared `dict` (`{"items": []}`) that tests mutated in place without resetting.
- **Fix:** Keep mutable state fixtures `function`-scoped, or return a fresh copy / `deepcopy` per test.

### RCA-5: Async Test Silently Passing Without Running Coroutine
- **Symptom:** An `async def test_webhook()` passed in 0.001s even when `assert False` was inside it.
- **Root Cause:** `pytest-asyncio` was not installed (or `asyncio_mode` was `strict` without `@pytest.mark.asyncio`), so `pytest` skipped or merely warned about unawaited coroutines.
- **Fix:** Configure `asyncio_mode = "auto"` in `pyproject.toml` (`[tool.pytest.ini_options]`) and treat `RuntimeWarning: coroutine '...' was never awaited` as an error via `filterwarnings = ["error"]`.

---

## 27. Testing Strategy & Tooling Decision Matrix

| Test Layer | Primary Tooling | Execution Speed | Isolation Strategy |
| :--- | :--- | :--- | :--- |
| **Unit & Pure Logic** | `pytest`, `hypothesis`, `mutmut` | < 1 ms / test | Zero I/O, pure functions, `create_autospec` |
| **HTTP / External APIs** | `httpx.MockTransport`, `respx` | 1–5 ms / test | Transport-level request/response assertions |
| **Time-Sensitive Logic** | `time-machine` | < 1 ms / test | Deterministic frozen/shifted clock |
| **Database & Migrations** | `pytest` + Testcontainers / SQLite-or-PG per `worker_id` | 20–100 ms / test | Rollback transaction per test + `xdist` worker DB |
| **FastAPI / ASGI Integration** | `httpx.AsyncClient(ASGITransport(app=app))` | 5–20 ms / test | `app.dependency_overrides` cleared in `finally` |


---

## 28. Consumer-Driven Contract Testing & OpenAPI Schema Validation

Unit tests with mocks can drift from the real upstream/downstream API. **Contract testing** verifies that producer responses and consumer expectations stay synchronized without spinning up every microservice at once.

### 28.1 Pydantic Contract Verification for External Webhooks & APIs

```python
from __future__ import annotations

from datetime import datetime
from typing import Literal
from pydantic import BaseModel, ConfigDict, Field, ValidationError
import pytest


class PaymentSettledEventV2(BaseModel):
    """Strict producer/consumer contract shared across billing & ledger services."""

    model_config = ConfigDict(extra="forbid", frozen=True)

    event_id: str = Field(min_length=8)
    event_type: Literal["payment.settled"]
    amount_cents: int = Field(gt=0)
    currency: Literal["USD", "EUR", "GBP"]
    settled_at: datetime


@pytest.mark.parametrize(
    "payload",
    [
        {
            "event_id": "evt_10002345",
            "event_type": "payment.settled",
            "amount_cents": 2500,
            "currency": "USD",
            "settled_at": "2026-05-01T12:00:00Z",
        },
    ],
)
def test_valid_contract_payloads(payload: dict[str, object]) -> None:
    event = PaymentSettledEventV2.model_validate(payload)
    assert event.amount_cents == 2500


def test_contract_rejects_breaking_field_rename() -> None:
    """If producer renames `amount_cents` -> `amount`, contract test fails immediately."""
    broken_payload = {
        "event_id": "evt_10002345",
        "event_type": "payment.settled",
        "amount": 2500,  # Breaking change!
        "currency": "USD",
        "settled_at": "2026-05-01T12:00:00Z",
    }
    with pytest.raises(ValidationError):
        PaymentSettledEventV2.model_validate(broken_payload)
```

---

## 29. Stateful Property-Based Testing (`RuleBasedStateMachine`)

Unit tests check single function calls; **`RuleBasedStateMachine`** in `hypothesis` generates *arbitrary sequences of method calls* (insert, delete, overwrite, expire) and compares your optimized data structure (e.g., an LRU cache or OrderBook) against a simple reference model (`dict`) after **every single step**.

```python
from __future__ import annotations

from collections import OrderedDict
from hypothesis import settings
from hypothesis.stateful import Bundle, RuleBasedStateMachine, invariant, rule
from hypothesis import strategies as st


class LRUCache:
    """Production O(1) LRU Cache under test."""

    def __init__(self, capacity: int) -> None:
        self._cap = capacity
        self._data: OrderedDict[str, int] = OrderedDict()

    def get(self, key: str) -> int | None:
        if key not in self._data:
            return None
        self._data.move_to_end(key)
        return self._data[key]

    def put(self, key: str, value: int) -> None:
        if key in self._data:
            self._data.move_to_end(key)
        self._data[key] = value
        if len(self._data) > self._cap:
            self._data.popitem(last=False)

    def delete(self, key: str) -> bool:
        return self._data.pop(key, None) is not None

    def __len__(self) -> int:
        return len(self._data)


class LRUCacheStateMachine(RuleBasedStateMachine):
    """
    Stateful model-based test: drives arbitrary sequences of put/get/delete
    and checks invariants after every step.
    """

    keys = Bundle("keys")

    def __init__(self) -> None:
        super().__init__()
        self.capacity = 4
        self.cache = LRUCache(self.capacity)
        # Simple oracle tracking expected key->value (without eviction order details)
        self.expected_values: dict[str, int] = {}

    @rule(target=keys, k=st.text(min_size=1, max_size=5))
    def create_key(self, k: str) -> str:
        return k

    @rule(k=keys, v=st.integers(min_value=-1000, max_value=1000))
    def put_item(self, k: str, v: int) -> None:
        self.cache.put(k, v)
        self.expected_values[k] = v

    @rule(k=keys)
    def get_item(self, k: str) -> None:
        got = self.cache.get(k)
        if got is not None:
            assert got == self.expected_values[k]

    @rule(k=keys)
    def delete_item(self, k: str) -> None:
        removed = self.cache.delete(k)
        was_present = self.expected_values.pop(k, None) is not None
        if removed:
            assert was_present

    @invariant()
    def capacity_never_exceeded(self) -> None:
        assert len(self.cache) <= self.capacity


# Pytest automatically discovers `Test*` classes generated from RuleBasedStateMachine
TestLRUCacheStateful = LRUCacheStateMachine.TestCase
TestLRUCacheStateful.settings = settings(max_examples=100, stateful_step_count=30)
```

---

## 30. Database Testing: Nested `SAVEPOINT` Rollback Fixtures (SQLAlchemy 2.0)

Recreating tables or running `TRUNCATE` between every test is slow (50–200 ms per test). The fastest pattern for real Postgres/SQLite integration tests is **per-test transaction rollback using `SAVEPOINT`s**:
- Even if the application code under test calls `session.commit()`, SQLAlchemy's `join_transaction_mode="create_savepoint"` commits only a nested `SAVEPOINT`, and the outer transaction rolls back cleanly in < 1 ms at test teardown.

```python
from __future__ import annotations

from collections.abc import Iterator
import pytest
from sqlalchemy import Engine, create_engine, event
from sqlalchemy.orm import Session, sessionmaker


@pytest.fixture(scope="session")
def db_engine(worker_db_url: str) -> Iterator[Engine]:
    # For local standalone demo we use in-memory SQLite; in CI use `worker_db_url` (Postgres)
    engine = create_engine("sqlite:///:memory:", echo=False)
    # Base.metadata.create_all(engine)  # Create schema once per worker session
    yield engine
    engine.dispose()


@pytest.fixture
def db_session(db_engine: Engine) -> Iterator[Session]:
    """
    Isolate every test inside an outer transaction that is ALWAYS rolled back,
    even when application code calls `session.commit()`.
    """
    connection = db_engine.connect()
    outer_tx = connection.begin()

    TestingSession = sessionmaker(
        bind=connection,
        join_transaction_mode="create_savepoint",
        expire_on_commit=False,
    )
    session = TestingSession()

    # Optional: ensure SQLite enforces foreign keys like Postgres
    @event.listens_for(connection, "engine_connect")
    def _set_sqlite_pragma(dbapi_conn, _conn_record) -> None:  # pragma: no cover
        pass

    try:
        yield session
    finally:
        session.close()
        outer_tx.rollback()
        connection.close()
```

---

## 31. Declarative HTTP Testing with `respx` (Retries, 429s & Strict Routing)

While `httpx.MockTransport` is built into `httpx`, **`respx`** provides a declarative router that automatically intercepts `httpx` calls, verifies call counts, simulates sequential failures (e.g. two `503`s followed by `200 OK` to test retry backoff), and **fails the test if any unexpected outbound HTTP request is made** (`assert_all_mocked=True`).

```python
import httpx
import pytest
import respx


async def fetch_with_retry(client: httpx.AsyncClient, url: str, attempts: int = 3) -> dict[str, str]:
    last_exc: Exception | None = None
    for _ in range(attempts):
        try:
            resp = await client.get(url, timeout=1.0)
            if resp.status_code in {429, 503}:
                continue
            resp.raise_for_status()
            return dict(resp.json())
        except httpx.HTTPError as exc:
            last_exc = exc
    raise RuntimeError("Exhausted retries") from last_exc


@pytest.mark.asyncio
@respx.mock(assert_all_called=True)
async def test_fetch_with_retry_recovers_from_503(respx_mock: respx.MockRouter) -> None:
    route = respx_mock.get("https://inventory.internal/v1/stock").mock(
        side_effect=[
            httpx.Response(503),
            httpx.Response(429, headers={"Retry-After": "0"}),
            httpx.Response(200, json={"sku": "ABC-1", "qty": "42"}),
        ]
    )

    async with httpx.AsyncClient() as client:
        data = await fetch_with_retry(client, "https://inventory.internal/v1/stock")

    assert data == {"sku": "ABC-1", "qty": "42"}
    assert route.call_count == 3
```

---

## 32. Pytest Plugin Hooks (`conftest.py`): Failure Diagnostics, Custom Markers & Snapshot Testing

### 32.1 Capturing Failure Context via `pytest_runtest_makereport`

```python
# conftest.py
from __future__ import annotations

import pytest


@pytest.hookimpl(hookwrapper=True, tryfirst=True)
def pytest_runtest_makereport(item: pytest.Item, call: pytest.CallInfo[None]):
    """Attach phase outcomes (rep_setup, rep_call, rep_teardown) onto `item`."""
    outcome = yield
    rep = outcome.get_result()
    setattr(item, f"rep_{rep.when}", rep)


@pytest.fixture
def diagnostic_dump(request: pytest.FixtureRequest) -> Iterator[list[str]]:
    """Print buffered diagnostic events ONLY when a test fails."""
    events: list[str] = []
    yield events
    rep_call = getattr(request.node, "rep_call", None)
    if rep_call is not None and rep_call.failed:
        print(f"\n--- Diagnostic Trace for {request.node.nodeid} ---")
        for e in events:
            print(f"  [EVENT] {e}")
```

### 32.2 Golden Snapshot Testing Pattern (`syrupy` / Custom JSON Snapshot)

For complex API payloads, ASTs, or SQL query plans, writing 40 field-by-field `assert` statements is brittle. Snapshot testing serializes the output to `__snapshots__/test_name.json` and diffs against it:

```python
from __future__ import annotations

import json
from pathlib import Path
import pytest


def assert_matches_snapshot(
    actual: object,
    snapshot_path: Path,
    update_snapshots: bool = False,
) -> None:
    """Minimal zero-dependency JSON golden snapshot assertion."""
    serialized = json.dumps(actual, indent=2, sort_keys=True) + "\n"
    if update_snapshots or not snapshot_path.exists():
        snapshot_path.parent.mkdir(parents=True, exist_ok=True)
        snapshot_path.write_text(serialized, encoding="utf-8")
        return
    expected = snapshot_path.read_text(encoding="utf-8")
    assert serialized == expected, f"Snapshot mismatch at {snapshot_path}"
```

---

## 33. Advanced Mocking Pitfalls & Async Context Manager Recipes

### 33.1 Mocking `async with` Context Managers (`__aenter__` / `__aexit__`)

A common `TypeError: 'MagicMock' object does not support the asynchronous context manager protocol` happens when mocking an `async with` resource (e.g., `aiohttp.ClientSession` or `asyncpg` pool). Use `AsyncMock` on `__aenter__`:

```python
from unittest.mock import AsyncMock, MagicMock
import pytest


class AsyncResource:
    async def __aenter__(self) -> "AsyncResource":
        return self

    async def __aexit__(self, *args: object) -> None:
        return None

    async def fetch(self, key: str) -> str:
        raise NotImplementedError


@pytest.mark.asyncio
async def test_mocking_async_context_manager() -> None:
    resource = MagicMock(spec=AsyncResource)
    resource.fetch = AsyncMock(return_value="cached-value")

    cm = MagicMock()
    cm.__aenter__ = AsyncMock(return_value=resource)
    cm.__aexit__ = AsyncMock(return_value=None)

    async with cm as r:
        assert await r.fetch("k1") == "cached-value"
    cm.__aexit__.assert_awaited_once()
```

### 33.2 Testing `structlog` / `logging` Output with `caplog`

```python
import logging
import pytest


def process_order(order_id: str, logger: logging.Logger) -> None:
    logger.info("order.processed", extra={"order_id": order_id})


def test_structured_log_emitted(caplog: pytest.LogCaptureFixture) -> None:
    logger = logging.getLogger("orders")
    with caplog.at_level(logging.INFO, logger="orders"):
        process_order("ORD-77", logger)

    assert len(caplog.records) == 1
    assert caplog.records[0].message == "order.processed"
    assert caplog.records[0].order_id == "ORD-77"  # type: ignore[attr-defined]
```


---

## 34. Testing FastAPI Lifespan, Auth Dependencies & Middleware (`ASGITransport`)

A common bug in FastAPI tests is creating `httpx.AsyncClient(transport=httpx.ASGITransport(app=app))` without triggering the ASGI **`lifespan`** (`@asynccontextmanager async def lifespan(app)`), which means database pools or ML models initialized in `lifespan` are `None` during tests.

Use **`asgi-lifespan`** (`LifespanManager`) or `TestClient(app)` as a context manager (`with TestClient(app) as client:`) to guarantee startup and shutdown hooks execute.

```python
from __future__ import annotations

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from dataclasses import dataclass
from fastapi import Depends, FastAPI, HTTPException, Header
import httpx
import pytest


@dataclass
class AuthUser:
    user_id: str
    role: str


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    app.state.db_ready = True
    yield
    app.state.db_ready = False


app = FastAPI(lifespan=lifespan)


def get_current_user(authorization: str = Header(default="")) -> AuthUser:
    if not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Missing bearer token")
    return AuthUser(user_id="real-user", role="viewer")


@app.get("/admin/status")
async def admin_status(user: AuthUser = Depends(get_current_user)) -> dict[str, object]:
    if user.role != "admin":
        raise HTTPException(status_code=403, detail="Forbidden")
    return {"db_ready": getattr(app.state, "db_ready", False), "admin": user.user_id}


@pytest.mark.asyncio
async def test_admin_route_with_dependency_override() -> None:
    app.dependency_overrides[get_current_user] = lambda: AuthUser(user_id="test-admin", role="admin")
    try:
        async with app.router.lifespan_context(app):
            transport = httpx.ASGITransport(app=app)
            async with httpx.AsyncClient(transport=transport, base_url="http://test") as client:
                resp = await client.get("/admin/status")
        assert resp.status_code == 200
        assert resp.json() == {"db_ready": True, "admin": "test-admin"}
    finally:
        # Always clear overrides so subsequent tests are not polluted
        app.dependency_overrides.clear()
```

---

## 35. Testing Celery Tasks & Background Workers

Testing Celery tasks by calling `my_task.delay(...)` against a live Redis/RabbitMQ broker in unit tests is slow and flaky. Use a two-tier strategy:
1. **Unit Tests:** Call `my_task.run(...)` directly (pure Python, zero Celery overhead) or configure `task_always_eager = True` + `task_eager_propagates = True` in a fixture so `.delay()` executes synchronously and raises exceptions immediately.
2. **Serialization Contract Test:** Verify task arguments are JSON-serializable (`json.dumps(args)`), because `task_always_eager` skips JSON serialization and would otherwise hide `TypeError: Object of type UUID is not JSON serializable`!

```python
import json
from uuid import UUID, uuid4
import pytest


def enqueue_invoice_task_payload(invoice_id: UUID, amount_cents: int) -> dict[str, object]:
    # Always convert UUID/Decimal to str/int before `.delay()`
    payload: dict[str, object] = {"invoice_id": str(invoice_id), "amount_cents": amount_cents}
    json.dumps(payload)  # Contract check: must be JSON-serializable
    return payload


def test_celery_payload_is_json_serializable() -> None:
    payload = enqueue_invoice_task_payload(uuid4(), 1999)
    assert isinstance(payload["invoice_id"], str)
```

---

## 36. Coverage Analysis: Branch Coverage, `# pragma: no cover` & Diff-Coverage

Line coverage can report 100% even when an `if` branch without an `else` is never tested! Always enable **branch coverage** (`branch = true` under `[tool.coverage.run]`):
- **Line coverage** checks whether line `if is_vip:` ran.
- **Branch coverage** checks whether **both** `is_vip == True` and `is_vip == False` were exercised.

Reserve `# pragma: no cover` strictly for:
- `if __name__ == "__main__":` entrypoints
- `if TYPE_CHECKING:` blocks
- Defensive `assert_never(x)` exhaustiveness branches

---

## 37. Comprehensive `pytest` Fixture, Mock & Assertion Reference Matrix

| Need | Best-Practice Tool / Pattern | Anti-Pattern to Avoid |
| :--- | :--- | :--- |
| **Verify exact function args** | `create_autospec(Cls, instance=True)` | Bare `MagicMock()` or `Mock(spec=Cls)` |
| **Patch a module-level import** | `monkeypatch.setattr("app.service.fn", ...)` | Patching `"app.orig.fn"` when imported via `from` |
| **Mock `httpx` HTTP calls** | `respx` or `httpx.MockTransport` | Monkeypatching `httpx.AsyncClient.get` |
| **Freeze / advance clock** | `time_machine.travel(..., tick=False)` | `time.sleep()` or `freezegun` on C-ext types |
| **Test edge cases automatically** | `@given(...)` + `RuleBasedStateMachine` | Copy-pasting 15 manual `parametrize` rows |
| **Verify test assertion quality** | `mutmut run` (mutation testing) | Chasing 100% line coverage with weak `assert x` |
| **Isolate parallel `xdist` DBs** | `worker_id` fixture (`app_test_{worker_id}`) | Shared `test_db` across workers |
| **Cleanup multiple dynamic resources** | `request.addfinalizer(resource.close)` | `yield` after a loop that might fail mid-way |
| **Test `async with` resources** | `MagicMock` with `AsyncMock` on `__aenter__` | Plain `MagicMock()` (raises `TypeError`) |
| **Assert structured log fields** | `caplog.at_level(logging.INFO)` | Mocking `logger.info` directly |


---

## 38. Testing Concurrency, Race Conditions & Timeouts (`asyncio.Barrier` & `pytest-timeout`)

Concurrency bugs (lost updates, deadlocks, double-initialization) rarely appear in sequential unit tests. You can deterministically force two coroutines or threads to collide at the exact same critical section using **`asyncio.Barrier`** (Python 3.11+) or **`threading.Barrier`**.

```python
from __future__ import annotations

import asyncio
import pytest


class AsyncTokenCache:
    """Demonstrates single-flight deduplication under concurrent cache misses."""

    def __init__(self) -> None:
        self._value: str | None = None
        self._lock = asyncio.Lock()
        self.fetch_count = 0

    async def get_or_fetch(self, barrier: asyncio.Barrier | None = None) -> str:
        if self._value is not None:
            return self._value
        if barrier is not None:
            # Force all callers to arrive at the lock boundary simultaneously
            await barrier.wait()
        async with self._lock:
            if self._value is None:
                await asyncio.sleep(0.01)  # Simulate network I/O
                self.fetch_count += 1
                self._value = "tok_live_123"
            return self._value


@pytest.mark.asyncio
@pytest.mark.timeout(2)  # Prevent hung tests from stalling CI for 30 minutes
async def test_single_flight_cache_prevents_thundering_herd() -> None:
    cache = AsyncTokenCache()
    workers = 5
    barrier = asyncio.Barrier(workers)

    results = await asyncio.gather(*(cache.get_or_fetch(barrier) for _ in range(workers)))
    assert results == ["tok_live_123"] * workers
    # Despite 5 simultaneous cache misses, upstream fetch ran exactly ONCE
    assert cache.fetch_count == 1
```

---

## 39. Testing CLI Applications (`CliRunner`) & Environment Isolation

Never test CLI commands via `subprocess.run(["python", "-m", ...])` in unit tests—it is slow (spawns a new interpreter per test) and skips `coverage.py` tracking. Use `typer.testing.CliRunner` (or `click.testing.CliRunner`) combined with `monkeypatch.setenv` and `tmp_path`.

```python
from __future__ import annotations

import os
from pathlib import Path
import pytest
import typer
from typer.testing import CliRunner

cli_app = typer.Typer()


@cli_app.command()
def export_report(out_dir: Path) -> None:
    env_name = os.getenv("APP_ENV", "dev")
    target = out_dir / f"report_{env_name}.txt"
    target.write_text("status=ok\n", encoding="utf-8")
    typer.echo(f"Wrote {target}")


def test_export_report_cli(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("APP_ENV", "staging")
    runner = CliRunner()
    result = runner.invoke(cli_app, [str(tmp_path)])

    assert result.exit_code == 0
    assert "report_staging.txt" in result.stdout
    assert (tmp_path / "report_staging.txt").read_text(encoding="utf-8") == "status=ok\n"
```

---

## 40. Test Suite Anti-Pattern Auditor (Runnable AST Check)

You can even enforce testing standards in CI by scanning `tests/` for common anti-patterns (e.g., bare `MagicMock()`, `time.sleep()`, or `Mock(spec=...)` instead of `create_autospec`):

```python
from __future__ import annotations

import ast
from pathlib import Path


def audit_test_file(path: Path) -> list[str]:
    """Flag common Python test anti-patterns using the stdlib ast module."""
    tree = ast.parse(path.read_text(encoding="utf-8"), filename=str(path))
    findings: list[str] = []

    for node in ast.walk(tree):
        if isinstance(node, ast.Call) and isinstance(node.func, ast.Attribute):
            # Flag time.sleep() inside tests (use time_machine or asyncio.Event instead)
            if (
                isinstance(node.func.value, ast.Name)
                and node.func.value.id == "time"
                and node.func.attr == "sleep"
            ):
                findings.append(f"{path}:{node.lineno}: Avoid time.sleep() in tests")
        if isinstance(node, ast.Call) and isinstance(node.func, ast.Name):
            # Flag Mock(spec=...) without create_autospec
            if node.func.id == "Mock" and any(kw.arg == "spec" for kw in node.keywords):
                findings.append(
                    f"{path}:{node.lineno}: Prefer create_autospec(..., instance=True) over Mock(spec=...)"
                )
    return findings
```


---

## 41. Parametrized Matrix Testing, `pytest.param(..., id=...)` & Custom Marks

When testing business rules with many combinations (tiers, currencies, edge boundaries), avoid loops inside a single `test_*` function—if iteration 3 fails, iterations 4–20 never run and failure output is ambiguous. Use `@pytest.mark.parametrize` with explicit `pytest.param(..., id="...")` labels and `marks=pytest.mark.xfail(...)` when documenting known upstream bugs.

```python
from __future__ import annotations

from dataclasses import dataclass
import pytest


@dataclass(frozen=True)
class ShippingQuote:
    weight_kg: float
    express: bool
    expected_cents: int


@pytest.mark.parametrize(
    "case",
    [
        pytest.param(ShippingQuote(0.5, False, 500), id="light-standard"),
        pytest.param(ShippingQuote(0.5, True, 1200), id="light-express"),
        pytest.param(ShippingQuote(10.0, False, 2400), id="heavy-standard"),
        pytest.param(ShippingQuote(10.0, True, 4100), id="heavy-express"),
    ],
)
def test_shipping_calculator_matrix(case: ShippingQuote) -> None:
    base = 500 if case.weight_kg <= 1.0 else 2400
    surcharge = 700 if (case.express and case.weight_kg <= 1.0) else (1700 if case.express else 0)
    assert base + surcharge == case.expected_cents
```

### 41.1 Registering Strict Custom Markers (`pyproject.toml`)

Always enable `--strict-markers` in `addopts` so a typo like `@pytest.mark.slwo` fails collection immediately instead of silently skipping:

```toml
[tool.pytest.ini_options]
addopts = "-ra --strict-markers --strict-config"
markers = [
    "integration: marks tests requiring Docker/Postgres (deselect with '-m \"not integration\"')",
    "slow: marks tests taking > 1s",
    "contract: marks consumer/producer schema contract tests",
]
```

---

## 42. `pytest` Pre-Merge Verification & Performance Profiling Checklist

1. **Profile Slow Fixtures:** Run `uv run pytest --durations=15 --durations-min=0.1` to catch accidental `function`-scoped DB migrations or unmocked sleeps.
2. **Verify Random Order Independence:** Run `uvx --with pytest-randomly pytest` (or `pytest-randomly` in dev deps) to prove no test depends on execution order or leaked global state.
3. **Verify Strict Warnings:** Keep `filterwarnings = ["error"]` in `pyproject.toml` so `DeprecationWarning`, `ResourceWarning` (unclosed sockets/files), and `RuntimeWarning` (unawaited coroutines) fail CI immediately.
4. **Verify Parallel Safety:** Run `uv run pytest -n auto` on every PR to catch shared temp-file, port, or DB collisions early.
5. **Audit Mock Fidelity:** Run `audit_test_file()` (or Ruff `PT` `flake8-pytest-style` rules) to eliminate `Mock(spec=...)` and `time.sleep()` from the test suite.


---

## 43. Testing Structured Streaming, Generators & `AsyncIterator` Pipelines

When testing functions that `yield` chunks (SSE streams, paginated API cursors, Polars/SQLite batch iterators), avoid collecting everything into a `list` before asserting if you also want to verify **lazy evaluation** (that item #2 is not fetched until item #1 is consumed).

```python
from __future__ import annotations

from collections.abc import AsyncIterator, Iterator
import pytest


def chunked_records(total: int, batch_size: int) -> Iterator[list[int]]:
    batch: list[int] = []
    for i in range(total):
        batch.append(i)
        if len(batch) == batch_size:
            yield batch
            batch = []
    if batch:
        yield batch


async def sse_event_stream(items: list[str]) -> AsyncIterator[str]:
    for item in items:
        yield f"data: {item}\n\n"


def test_chunked_records_is_lazy() -> None:
    it = chunked_records(total=5, batch_size=2)
    assert next(it) == [0, 1]
    assert next(it) == [2, 3]
    assert next(it) == [4]
    with pytest.raises(StopIteration):
        next(it)


@pytest.mark.asyncio
async def test_sse_event_stream_format() -> None:
    events = [chunk async for chunk in sse_event_stream(["started", "done"])]
    assert events == ["data: started\n\n", "data: done\n\n"]
```

---

## 44. `pytest` Error Triage Cheat Sheet

| Error / Warning | Root Cause | Fix |
| :--- | :--- | :--- |
| `ScopeMismatch: You tried to access the function scoped fixture ... with a session scoped request object` | Wider-scoped fixture (`session`) depends on narrower-scoped fixture (`function`) | Narrow the outer fixture's scope or use `tmp_path_factory` / `monkeypatch` alternatives. |
| `fixture '...' not found` | Missing `conftest.py` import, typo, or plugin not installed | Run `uv run pytest --fixtures` to list all visible fixtures for that directory. |
| `PytestUnraisableExceptionWarning` | Exception raised inside `__del__` or unclosed async generator | Close clients/sessions in `try ... finally` or `async with`. |
| `RuntimeWarning: coroutine '...' was never awaited` | Forgot `await` or missing `@pytest.mark.asyncio` / `asyncio_mode = "auto"` | Add `await` or configure `asyncio_mode = "auto"` in `pyproject.toml`. |
| `DID NOT RAISE <class '...'>` | Code under test swallowed exception or returned early | Check mock return values and verify the tested error branch is reachable. |
| `AssertionError` with truncated diff | Default pytest verbosity hides long dict/string diffs | Re-run with `uv run pytest -vv` for full un-truncated assertion diffs. |


---

## 45. Testing Exceptions, Warnings (`pytest.warns`) & Floating-Point Tolerances (`pytest.approx`)

Never compare floating-point outputs with `assert score == 0.3`—IEEE-754 binary representation makes `0.1 + 0.2 == 0.30000000000000004`. Always use **`pytest.approx`** (which also works recursively on `dict`s and `list`s!):

```python
import warnings
import pytest


def deprecated_fee_calc(amount: float) -> float:
    warnings.warn("deprecated_fee_calc is deprecated; use calc_fee_v2", DeprecationWarning, stacklevel=2)
    return amount * 0.1 + amount * 0.2


def test_approx_and_deprecation_warning() -> None:
    with pytest.warns(DeprecationWarning, match="use calc_fee_v2"):
        result = deprecated_fee_calc(1.0)

    assert result == pytest.approx(0.3, rel=1e-9, abs=1e-12)
    assert {"total": result, "tax": 0.1 + 0.2} == pytest.approx({"total": 0.3, "tax": 0.3})


def test_exception_group_matching() -> None:
    """Python 3.11+ ExceptionGroup / TaskGroup assertions with pytest 8+."""
    with pytest.raises(ValueError, match="invalid port") as exc_info:
        raise ValueError("invalid port: -1")
    assert "-1" in str(exc_info.value)
```

---

## 46. Minimal End-to-End `conftest.py` Template for Production Services

```python
# tests/conftest.py
from __future__ import annotations

import pytest

# Rewrite assertions inside shared helper modules
pytest.register_assert_rewrite("tests.helpers")


@pytest.fixture(autouse=True)
def _isolate_env(monkeypatch: pytest.MonkeyPatch) -> None:
    """Prevent local developer .env variables from leaking into unit tests."""
    monkeypatch.setenv("APP_ENV", "test")
    monkeypatch.delenv("AWS_PROFILE", raising=False)
```


```python
import tempfile
from collections.abc import Iterator
from pathlib import Path


@pytest.fixture(scope="session")
def shared_readonly_asset_dir(tmp_path_factory: pytest.TempPathFactory) -> Iterator[Path]:
    """Session-scoped temporary directory safe under pytest-xdist workers."""
    asset_dir = tmp_path_factory.mktemp("assets")
    (asset_dir / "sample_schema.json").write_text('{"version": 2}\n', encoding="utf-8")
    yield asset_dir


def test_shared_asset_exists(shared_readonly_asset_dir: Path) -> None:
    assert (shared_readonly_asset_dir / "sample_schema.json").exists()


def test_monkeypatch_chdir_and_syspath(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    """Safely test code that reads relative paths from CWD without mutating global state."""
    (tmp_path / "config.toml").write_text("port = 9000\n", encoding="utf-8")
    monkeypatch.chdir(tmp_path)
    assert Path("config.toml").read_text(encoding="utf-8").strip() == "port = 9000"
```

### 46.1 Running Subset & Coverage Gates in CI

```bash
# Fast unit-only feedback loop (skip slow & integration markers)
uv run pytest -m "not integration and not slow" -n auto

# Full CI gate with branch coverage and XML report for PR annotations
uv run pytest -n auto --cov=src --cov-branch --cov-report=xml --cov-fail-under=85
```


### 46.2 Pytest Exit Codes Reference

| Exit Code | Meaning | Action in CI |
| :--- | :--- | :--- |
| `0` | All tests passed | Proceed to build/deploy |
| `1` | Tests were collected and run, some failed | Fail PR check, inspect JUnit/XML report |
| `2` | Test execution interrupted by user (`SIGINT`) | Retry job |
| `3` | Internal pytest error | Check plugin compatibility |
| `4` | `pytest` command-line usage error | Fix `addopts` or CLI flags |
| `5` | No tests were collected | Fail CI (prevents silent empty-suite green builds!) |


### 46.3 Pytest Cache & Artifacts Cleanup
```bash
# Clear stale assertion-rewriting bytecode & --lf state when switching Python minor versions
uv run pytest --cache-clear
```

```bash
# Generate JUnit XML report for CI dashboards (GitHub Actions / GitLab / Jenkins)
uv run pytest -n auto --junitxml=reports/junit.xml
```
