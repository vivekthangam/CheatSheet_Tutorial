| [⬅️ Module 02: Data Structures](02_data_structures_collections_module.md) | [🗺️ Roadmap](00_README_learning_roadmap.md) | [Module 04: OOP & Internals ➡️](04_oop_dunder_methods_and_internals.md) |
| :--- | :--- | :--- |

# ⚙️ Module 03: Functions, Functional Tools, Decorators, Generators & Context Managers

---

## Detailed Plain-English Explanation (Start Here!)

Functions are how you package reusable logic in Python—and Python treats functions as flexible building blocks you can compose, wrap, and stream lazily.

Here is every core concept in this module explained in everyday language:

- **First-Class Functions**: In Python, a function (`def greet(): ...`) is an ordinary object in memory, just like a string or a number. You can store functions in a `list` or `dict`, pass them as arguments to other functions, or return a newly created function from another function.
- **Call-by-Object-Reference (Pass-by-Assignment)**: When you pass a variable to a function, the parameter becomes another name pointing to the **same object**. Reassigning the parameter (`x = 99`) only moves the local label, whereas mutating a mutable object (`items.append(1)`) changes the object the caller sees too.
- **Closures**: If you define an inner function inside an outer function, the inner function **remembers** the outer function's variables even after the outer function has finished running. That "function + remembered environment" is called a **closure**.
- **Decorators (`@decorator`)**: A decorator is a wrapper function placed above another function using `@name` syntax. It intercepts calls to add cross-cutting behavior—such as **timing**, **caching**, **logging**, or **automatic retries**—without cluttering the original function's code.
- **Generators (`yield`)**: Normal functions compute everything, put it in a `list`, and `return` it all at once. A **generator** uses `yield` to produce **one item at a time on demand**, pausing its state between items. This lets you stream gigabytes of data using almost zero RAM.
- **Context Managers (`with ... as ...`)**: A `with` block guarantees that cleanup code (closing a file, releasing a lock, or disconnecting from a database) runs automatically when the block exits—even if an exception was raised.

> **Need more plain-English definitions?** Check [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for more examples of closures, generators, and concurrency terms.

---

## For Java Developers

If you're coming from Java methods, lambdas, Streams, `@Annotations`, and Spring AOP proxies, the table below maps those familiar patterns to Python's native `def`, `itertools`, `@decorator`, `yield`, and `with` constructs.

## 1. Java vs. Python Functional & AOP Mental Model

| Concept | Java Ecosystem | Python Ecosystem |
| :--- | :--- | :--- |
| **Functions** | Methods must live inside a `class` (even `static` helpers). | **First-class objects**: standalone `def`s, passable, returnable, storable in dicts. |
| **Parameter Passing** | Pass-by-value (primitive value or object reference value). | **Call-by-object-reference** (pass-by-assignment): parameter binds to caller's object. |
| **Varargs** | `void log(String... args)` | `*args` (tuple) and `**kwargs` (dict). |
| **Lambdas** | `x -> x * 2` (can have `{ ... }` multi-line blocks). | `lambda x: x * 2` (**single expression only**). |
| **Streams** | `list.stream().filter(...).map(...).toList()` | Generator expressions, comprehensions, `itertools`. |
| **Annotations / AOP** | `@Transactional`, `@Retryable` + Spring Proxy / Reflection. | **Decorators** (`@retry`, `@cache`) — native language syntax! |
| **Lazy Sequences** | `Stream<T>` / custom `Iterator<T>` | **Generators** (`yield`) — automatic state machine in a function! |
| **Resource Cleanup** | `try (var r = open()) { ... }` (`AutoCloseable`) | `with open() as r:` & `@contextmanager` |

---

## 2. Functions, Parameters & Argument Passing

### 2.1 Call-by-Object-Reference (Pass-by-Assignment)
* **Description**: When you call `fn(x)`, Python binds the parameter name to the **exact same object** `x` references.
  * If you **reassign** the parameter (`param = new_val`), the caller's variable is **unaffected**.
  * If you **mutate** a mutable parameter in place (`param.append(1)`), the caller **sees the mutation**.

### 2.2 All 5 Parameter Kinds (PEP 570 & PEP 3102)
Python function signatures follow a strict order:
```python
def full_signature(
    pos_only: int,          # 1. Positional-only (before `/`) — Python 3.8+
    /,
    pos_or_kw: str,         # 2. Positional-or-keyword (standard)
    *args: float,           # 3. Variadic positional -> tuple[float, ...]
    kw_only: bool = False,  # 4. Keyword-only (after `*` or `*args`)
    **kwargs: object,       # 5. Variadic keyword -> dict[str, object]
) -> None:
    ...
```
* **Why `/` (positional-only)?** Allows library authors to rename internal parameters (`pos_only`) without breaking callers, and matches C built-ins like `len(obj)`.
* **Why `*` (keyword-only)?** Forces explicitness at call sites (`connect(host, timeout=5, retry=True)` instead of cryptic `connect(host, 5, True)`).

### 2.3 The Mutable Default Argument Trap (Top Python Bug!)
* **Description**: Default values in `def` are evaluated **once when `def` executes** (stored in `fn.__defaults__`), **NOT** on every function call!
* **Edge Case**: Never write `def add_tag(tag, tags=[])`. Every call without `tags` will share and mutate the **exact same list**! Always use `None` as a sentinel.

```python
# Runnable Example: All 5 parameter kinds + Mutable Default Trap fix
def broken_append(item: str, bucket: list[str] = []) -> list[str]:
    bucket.append(item)
    return bucket


print(broken_append("a"))  # ['a']
print(broken_append("b"))  # ['a', 'b']  <-- BUG! Shared list in __defaults__!


def safe_append(item: str, bucket: list[str] | None = None) -> list[str]:
    """Idiomatic fix: None sentinel creates a fresh list per call."""
    if bucket is None:
        bucket = []
    bucket.append(item)
    return bucket


print(safe_append("a"))    # ['a']
print(safe_append("b"))    # ['b']

# Call-site unpacking with * and **
def deploy(service: str, /, env: str, *, replicas: int = 1, **labels: str) -> str:
    return f"Deploying {service} -> {env} (x{replicas}) labels={labels}"


pos_args = ("auth-api", "prod")
kw_args = {"replicas": 3, "tier": "critical", "owner": "platform"}
print(deploy(*pos_args, **kw_args))
```

---

## 3. First-Class Functions, Closures & The Late-Binding Trap

* **Description**: Functions are objects (`isinstance(fn, object)` is `True`). They have attributes (`__name__`, `__doc__`, `__annotations__`, `__closure__`), can be stored in dicts (Command/Strategy pattern without boilerplate interfaces!), and returned from other functions.
* **Closure**: An inner function that captures variables from its enclosing scope (`__closure__` holds `cell` objects).
* **The Late-Binding Trap**: Closures look up enclosing variables **when the inner function is called**, NOT when it is created! In a loop `[lambda: i for i in range(3)]`, all 3 lambdas share the same `i` cell and return `2`!
  * **Fix**: Bind the loop variable as a default argument: `lambda i=i: i`.

```python
# Runnable Example: Strategy dispatch dict + Closure late-binding fix
operations = {
    "add": lambda a, b: a + b,
    "mul": lambda a, b: a * b,
}
print(operations["mul"](6, 7))  # 42

# Late-binding trap in loops
broken_fns = [lambda: i for i in range(3)]
print([fn() for fn in broken_fns])  # [2, 2, 2] <-- All captured the final i=2!

# Fix: capture current value via default argument
fixed_fns = [lambda i=i: i for i in range(3)]
print([fn() for fn in fixed_fns])   # [0, 1, 2]
```

---

## 4. Functional Programming: Built-ins, `functools`, `operator` & `itertools`

### 4.1 Functional Built-ins

| Function | I/O Signature | Java Stream Equivalent | Notes |
| :--- | :--- | :--- | :--- |
| `map(fn, *iters)` | `(Callable, *Iterable) -> Iterator` | `.stream().map(fn)` | Lazy iterator; stops at shortest iterable. |
| `filter(fn, it)` | `(Callable \| None, Iterable) -> Iterator` | `.stream().filter(fn)` | `filter(None, it)` drops all falsy items! |
| `zip(*iters, strict=False)` | `(*Iterable) -> Iterator[tuple]` | Guava `Streams.zip` | `strict=True` (3.10+) raises `ValueError` on mismatched lengths! |
| `enumerate(it, start=0)` | `(Iterable, int) -> Iterator[tuple[int, T]]` | Indexed loop | Always prefer over `range(len(x))`. |
| `any(it)` / `all(it)` | `(Iterable) -> bool` | `.anyMatch()` / `.allMatch()` | Short-circuiting! `all([])` is `True` (vacuous truth). |
| `sorted(it, *, key=None, reverse=False)` | `(Iterable) -> list` | `.sorted(Comparator)` | Timsort; `key=` is called **once per element** (Decorate-Sort-Undecorate). |

### 4.2 `functools` & `operator`

* **`functools.partial(fn, *args, **kwargs)`**: Freezes some arguments of a function, returning a new callable (currying / partial application).
* **`functools.reduce(fn, it[, initial])`**: Folds an iterable left-to-right (like Java `Stream.reduce`).
* **`functools.lru_cache(maxsize=128)` / `functools.cache`**: Memoizes function results by arguments (all args must be hashable!).
* **`functools.singledispatch`**: Function overloading based on the **first argument's runtime type** (Python's clean answer to Java method overloading!).
* **`operator.itemgetter` / `attrgetter`**: C-speed key extractors faster than `lambda x: x["score"]` or `lambda x: x.score`.

```python
# Runnable Example: functools & operator
from functools import cache, partial, singledispatch
from operator import itemgetter


@cache  # Unbounded memoization (Python 3.9+)
def fib(n: int) -> int:
    return n if n < 2 else fib(n - 1) + fib(n - 2)


print(f"fib(35) = {fib(35)}")  # Instant O(n) via memoization

# Partial application
base_2_int = partial(int, base=2)
print(base_2_int("101010"))  # 42

# Single-dispatch polymorphism (Java method overloading equivalent)
@singledispatch
def serialize(val) -> str:
    return str(val)

@serialize.register(list)
def _(val: list) -> str:
    return f"[{', '.join(serialize(x) for x in val)}]"

@serialize.register(dict)
def _(val: dict) -> str:
    return "{" + ", ".join(f"{k}={serialize(v)}" for k, v in val.items()) + "}"


print(serialize({"ports": [80, 443]}))  # {ports=[80, 443]}

# operator.itemgetter for fast sorting
records = [{"name": "B", "ms": 40}, {"name": "A", "ms": 12}]
print(sorted(records, key=itemgetter("ms")))
```

### 4.3 `itertools` — C-Speed Lazy Combinatorics & Streaming

| Function | Description | Example Output |
| :--- | :--- | :--- |
| `chain(*iters)` / `chain.from_iterable(it)` | Flattens multiple iterables lazily ($O(1)$ mem) | `chain([1,2], [3])` $\to$ `1, 2, 3` |
| `islice(it, start, stop, step)` | Slices any iterator/generator (even infinite!) | `islice(count(10), 3)` $\to$ `10, 11, 12` |
| `groupby(it, key=None)` | Groups **consecutive** equal keys (**MUST sort by `key` first!**) | `groupby("AAABBC")` $\to$ `A:[AAA], B:[BB], C:[C]` |
| `batched(it, n)` *(3.12+)* | Chunks iterable into tuples of size `n` | `batched(range(5), 2)` $\to$ `(0,1), (2,3), (4,)` |
| `accumulate(it, fn=operator.add)` | Running prefix sums/reductions | `accumulate([1,2,3,4])` $\to$ `1, 3, 6, 10` |
| `product(*iters, repeat=1)` | Cartesian product (replaces nested loops) | `product("AB", [1,2])` $\to$ `('A',1), ('A',2)...` |
| `permutations` / `combinations` | Ordered / unordered subsets | `combinations([1,2,3], 2)` $\to$ `(1,2), (1,3), (2,3)` |
| `count(start, step)` / `cycle(it)` | Infinite numeric counter / infinite repeater | `islice(cycle("AB"), 5)` $\to$ `A, B, A, B, A` |

#### Edge Case: `itertools.groupby`
* Unlike SQL `GROUP BY`, `itertools.groupby` only groups **adjacent** items with the same key! Always `sorted(data, key=k)` before `groupby(data, key=k)`, and materialize each group (`list(grp)`) before advancing the outer loop.

---

## 5. Decorators (Python's Answer to Java Annotations + Spring AOP)

### 5.1 How `@decorator` Desugars
In Java, `@Retryable` is passive metadata scanned at runtime by Spring AOP proxies. In Python, a decorator is **executable higher-order function syntax**:
```python
@my_decorator
def process():
    ...

# Is 100% identical to:
process = my_decorator(process)
```

### 5.2 Essential Rules: `functools.wraps` & Stacking Order
* **Always decorate the inner wrapper with `@functools.wraps(fn)`**: Without it, `process.__name__` becomes `"wrapper"`, destroying docstrings, type hints, and stack traces!
* **Stacking Order**: Decorators wrap **bottom-up** (closest to `def` runs first at decoration time) and execute **top-down** at call time:
```python
@auth_required   # Outer: runs 1st at call time
@log_timing      # Inner: runs 2nd at call time
def endpoint():
    ...
# Equivalent to: endpoint = auth_required(log_timing(endpoint))
```

### 5.3 Parameterized Decorators (3-Level Nesting) & Class-Based Decorators

```python
# Runnable Example: Parameterized @retry decorator + Class-based @RateLimit decorator
import functools
import time
from typing import Callable, ParamSpec, TypeVar

P = ParamSpec("P")
R = TypeVar("R")


def retry(max_attempts: int = 3, delay_sec: float = 0.05) -> Callable[[Callable[P, R]], Callable[P, R]]:
    """Parameterized AOP decorator: retries on transient exceptions."""
    def decorator(fn: Callable[P, R]) -> Callable[P, R]:
        @functools.wraps(fn)  # Preserves __name__, __doc__, __wrapped__
        def wrapper(*args: P.args, **kwargs: P.kwargs) -> R:
            last_exc: Exception | None = None
            for attempt in range(1, max_attempts + 1):
                try:
                    return fn(*args, **kwargs)
                except Exception as exc:
                    last_exc = exc
                    print(f"  [retry] {fn.__name__} attempt {attempt}/{max_attempts} failed: {exc}")
                    if attempt < max_attempts:
                        time.sleep(delay_sec)
            raise last_exc  # type: ignore[misc]
        return wrapper
    return decorator


class CallCounter:
    """Class-based decorator using __call__ to maintain invocation state."""

    def __init__(self, fn: Callable) -> None:
        functools.update_wrapper(self, fn)
        self.fn = fn
        self.calls = 0

    def __call__(self, *args, **kwargs):
        self.calls += 1
        return self.fn(*args, **kwargs)


attempt_state = {"count": 0}


@CallCounter
@retry(max_attempts=3, delay_sec=0.01)
def fetch_remote_config() -> dict[str, str]:
    """Fetch config from flaky upstream."""
    attempt_state["count"] += 1
    if attempt_state["count"] < 3:
        raise ConnectionError("Upstream 503")
    return {"status": "ok"}


print(fetch_remote_config())
print(f"Metadata preserved: name={fetch_remote_config.__name__}, total_outer_calls={fetch_remote_config.calls}")
```

---

## 6. Iterators, Generators & Lazy Evaluation

### 6.1 The Iterator Protocol vs. Java `Iterator<T>`
* **Iterable**: Implements `__iter__(self) -> Iterator`.
* **Iterator**: Implements `__iter__(self) -> self` AND `__next__(self) -> T` (raises `StopIteration` when exhausted—unlike Java's `hasNext()` + `next()`).

### 6.2 Generator Functions (`yield`) & `yield from`
* **Internals**: When a function contains `yield`, Python compiles it as a generator. Calling it returns a `generator` object containing a suspended stack frame (`gi_frame`) on the heap. Each `next(gen)` resumes execution until the next `yield`, consuming **$O(1)$ memory** regardless of stream size!
* **`yield from sub_gen`**: Transparently delegates `next()`, `.send()`, `.throw()`, and `.close()` to a nested sub-generator.

### 6.3 Bidirectional Generators (`.send()`, `.throw()`, `.close()`)
Generators can act as lightweight coroutines: `val = yield emitted` pauses, emits `emitted`, and resumes with `val` when the caller invokes `gen.send(val)`.

```python
# Runnable Example: O(1) memory generator pipeline + yield from + .send()
def read_chunks(n: int):
    """Simulate streaming N rows in O(1) memory."""
    for i in range(n):
        yield f"row-{i}"


def flatten_batches(batches):
    for batch in batches:
        yield from batch  # Delegates directly without inner loop boilerplate


# Bidirectional running-average coroutine
def running_average():
    total = 0.0
    count = 0
    avg = 0.0
    while True:
        value = yield avg  # Emits current avg, receives next value via .send()
        if value is None:
            break
        total += value
        count += 1
        avg = total / count


averager = running_average()
next(averager)  # Prime the generator up to the first `yield`
print(averager.send(10.0))  # 10.0
print(averager.send(20.0))  # 15.0
print(averager.send(30.0))  # 20.0
```

---

## 7. Context Managers (`contextlib`)

Instead of writing a full class with `__enter__` and `__exit__` (Module 04), use `@contextlib.contextmanager` with a single `yield` inside `try ... finally`:

* **`@contextlib.contextmanager`**: Code before `yield` = `__enter__`; yielded value = `as var`; `finally:` block = `__exit__` (guaranteed cleanup!).
* **`contextlib.suppress(*exceptions)`**: Cleanly ignores expected exceptions (e.g. `with suppress(FileNotFoundError): os.remove(tmp)`).
* **`contextlib.ExitStack`**: Dynamically manages a variable number of context managers (impossible with static `with a, b:`).

```python
from contextlib import ExitStack, contextmanager, suppress
import time


@contextmanager
def timed_stage(name: str):
    start = time.perf_counter()
    print(f"[START] {name}")
    try:
        yield  # Control transfers to the `with` body
    finally:
        elapsed_ms = (time.perf_counter() - start) * 1000
        print(f"[END]   {name} ({elapsed_ms:.2f} ms)")


with timed_stage("pipeline-load"):
    with suppress(ZeroDivisionError):
        _ = 1 / 0  # Cleanly suppressed
    with ExitStack() as stack:
        # Dynamically enter N resources
        handles = [stack.enter_context(timed_stage(f"subtask-{i}")) for i in range(2)]
```

---

## 8. Final Real-Time Project: Composable Streaming ETL Pipeline with AOP Decorators

Let's combine **everything** from Module 03 (`functools.wraps`, parameterized `@retry` + `@timed` AOP decorators, `@singledispatch` serialization, `yield` lazy generators, `itertools.islice`/`batched`, and `@contextmanager`) into a zero-memory-bloat streaming ETL pipeline.

### How It Works
1. **AOP Decorators (`@timed`, `@retry_transient`)**: Wrap pipeline stages with latency tracking and automatic retries without polluting business logic.
2. **Lazy Generator Stages (`extract_events` $\to$ `transform_valid` $\to$ `batch_records`)**: Stream records one-by-one in $O(1)$ memory—capable of processing 10M+ rows without loading a list into RAM.
3. **Context Manager (`pipeline_session`)**: Guarantees resource setup/teardown and metrics reporting even on mid-stream failures.

```python
"""
Module 03 Capstone: Composable Streaming ETL Pipeline with AOP Decorators
Demonstrates: parameterized decorators, functools.wraps, singledispatch,
lazy yield generators, itertools.islice, and contextlib.contextmanager.
"""
import functools
import itertools
import time
from contextlib import contextmanager
from typing import Callable, Iterator, ParamSpec, TypeVar

P = ParamSpec("P")
R = TypeVar("R")


def timed(stage_name: str) -> Callable[[Callable[P, R]], Callable[P, R]]:
    """AOP Decorator: logs execution time of a pipeline stage."""
    def decorator(fn: Callable[P, R]) -> Callable[P, R]:
        @functools.wraps(fn)
        def wrapper(*args: P.args, **kwargs: P.kwargs) -> R:
            t0 = time.perf_counter()
            try:
                return fn(*args, **kwargs)
            finally:
                ms = (time.perf_counter() - t0) * 1000
                print(f"  [METRICS] {stage_name} took {ms:.2f} ms")
        return wrapper
    return decorator


def retry_transient(attempts: int = 3) -> Callable[[Callable[P, R]], Callable[P, R]]:
    """AOP Decorator: retries transient ConnectionError/TimeoutError."""
    def decorator(fn: Callable[P, R]) -> Callable[P, R]:
        @functools.wraps(fn)
        def wrapper(*args: P.args, **kwargs: P.kwargs) -> R:
            for i in range(1, attempts + 1):
                try:
                    return fn(*args, **kwargs)
                except (ConnectionError, TimeoutError) as exc:
                    if i == attempts:
                        raise
                    print(f"  [RETRY] {fn.__name__} ({i}/{attempts}): {exc}")
            raise RuntimeError("Unreachable")
        return wrapper
    return decorator


@contextmanager
def pipeline_session(job_id: str) -> Iterator[dict[str, int]]:
    """Manages ETL job lifecycle and guarantees summary reporting."""
    metrics = {"extracted": 0, "loaded": 0, "batches": 0}
    print(f"=== ETL Job {job_id} Started ===")
    try:
        yield metrics
    finally:
        print(f"=== ETL Job {job_id} Finished | {metrics} ===")


def extract_stream(total_rows: int, metrics: dict[str, int]) -> Iterator[dict]:
    """Lazy generator: yields raw events in O(1) memory."""
    for i in range(1, total_rows + 1):
        metrics["extracted"] += 1
        yield {
            "id": i,
            "user": f"user_{i % 4}",
            "amount": round(i * 12.5, 2) if i % 5 != 0 else -1.0,  # Every 5th is invalid
        }


def transform_valid(stream: Iterator[dict]) -> Iterator[dict]:
    """Lazy filter + normalize stage."""
    for row in stream:
        if row["amount"] > 0:
            yield {
                "id": row["id"],
                "user": row["user"].upper(),
                "amount_cents": int(row["amount"] * 100),
            }


def chunked(stream: Iterator[dict], size: int) -> Iterator[list[dict]]:
    """Lazy batcher compatible with Python 3.10+ (in 3.12+, itertools.batched exists)."""
    while batch := list(itertools.islice(stream, size)):
        yield batch


_flaky_state = {"fail_once": True}


@timed("load_batch")
@retry_transient(attempts=3)
def load_batch(batch: list[dict], metrics: dict[str, int]) -> None:
    """Simulated DB/Warehouse sink with transient failure on first batch."""
    if _flaky_state["fail_once"]:
        _flaky_state["fail_once"] = False
        raise ConnectionError("Warehouse connection reset")
    metrics["batches"] += 1
    metrics["loaded"] += len(batch)
    print(f"  [LOAD] Committed {len(batch)} records (first_id={batch[0]['id']})")


if __name__ == "__main__":
    with pipeline_session("ETL-2026-001") as stats:
        raw = extract_stream(total_rows=12, metrics=stats)
        clean = transform_valid(raw)
        for batch in chunked(clean, size=4):
            load_batch(batch, stats)

```

---

## 🔬 Low-Level CPython Internals: Code Objects, Frames, Closures, Generators & `lru_cache`

Functions, decorators, closures, and generators are not magic—they are concrete C structs (`PyFunctionObject`, `PyCodeObject`, `_PyInterpreterFrame`, `PyCellObject`, `PyGenObject`) orchestrated by CPython's bytecode VM (`Python/ceval.c`).

### 1. `PyFunctionObject` vs `PyCodeObject`: Definition-Time vs Call-Time State

When Python executes `def f(x): ...`, it does **not** run the function body; it executes `MAKE_FUNCTION` to bind an immutable `PyCodeObject` (compiled once at import time) to a mutable `PyFunctionObject`:

```c
// Simplified from Include/cpython/funcobject.h
typedef struct {
    PyObject_HEAD
    PyObject *func_code;      // PyCodeObject* (immutable bytecode + constants)
    PyObject *func_globals;   // Module globals() dict
    PyObject *func_defaults;  // Tuple of default positional arg values (evaluated ONCE at def!)
    PyObject *func_kwdefaults;// Dict of default keyword-only arg values
    PyObject *func_closure;   // Tuple of PyCellObject* for free variables
    PyObject *func_dict;      // __dict__ for arbitrary function attributes
    PyObject *func_name;      // __name__
} PyFunctionObject;
```

**Inspecting `PyCodeObject` (`fn.__code__`)**:
- `co_code`: Raw bytecode bytes (`bytes`).
- `co_consts`: Tuple of literals (`None`, numbers, strings, nested code objects).
- `co_varnames`: Local variable names (`LOAD_FAST` / `STORE_FAST` indices `0..N-1`).
- `co_names`: Global/attribute names (`LOAD_GLOBAL` / `LOAD_ATTR`).
- `co_cellvars`: Local variables referenced by **inner** nested functions (`PyCellObject`s).
- `co_freevars`: Variables captured from an **outer** enclosing scope (`LOAD_DEREF`).

```python
def make_multiplier(factor: int):
    offset = 10
    def multiply(x: int) -> int:
        return x * factor + offset
    return multiply

double = make_multiplier(2)
code = double.__code__
print("co_varnames:", code.co_varnames)  # ('x',)
print("co_freevars:", code.co_freevars)  # ('factor', 'offset')
print("co_consts:  ", code.co_consts)    # (None,)
print("closure:    ", [c.cell_contents for c in double.__closure__])  # [2, 10]
```

---

### 2. `_PyInterpreterFrame` (Python 3.11+) & Zero-Allocation Call Stack

In Python 3.10 and earlier, **every** Python function call `malloc`ed a heavy `PyFrameObject` on the heap.
Since **Python 3.11 (PEP 652 / Faster CPython)**:
- CPython allocates lightweight `_PyInterpreterFrame` structs in a **contiguous per-thread C stack** (`_PyInterpreterFrame` slab), eliminating `malloc`/`free` on normal calls!
- A full heap `PyFrameObject` is only materialized **lazily** if Python code inspects `sys._getframe()`, `inspect.currentframe()`, or raises an exception with a traceback.

---

### 3. Closures & `PyCellObject`: Why Late-Binding Loop Closures Happen

When an outer function defines a variable `i` captured by an inner function, CPython wraps `i` in a **`PyCellObject`** (a 1-pointer heap box `{ PyObject *ob_ref; }`).
- Both the outer function (`STORE_DEREF`) and the inner function (`LOAD_DEREF`) point to the **same `PyCellObject`**.
- **The Famous Late-Binding Loop Bug**:
  ```python
  funcs = [lambda x: x + i for i in range(3)]
  print([f(10) for f in funcs])  # [12, 12, 12] — ALL share the SAME cell for `i`!
  ```
  All 3 lambdas capture the **same `PyCellObject`** for `i`. By the time they are called, the loop has finished and `cell.ob_ref == 2`!
- **Fix**: Bind the current value at definition time via a default argument (`lambda x, i=i: x + i`) or `functools.partial`.

---

### 4. Generator Stack Suspension (`PyGenObject`: `gi_frame`, `gi_code`, `gi_running`)

A generator function (`def gen(): yield 1`) is compiled with the `CO_GENERATOR` flag (`0x0020` in `co_flags`). Calling `gen()` does **not** run its body—it allocates a `PyGenObject` whose `_PyInterpreterFrame` lives on the **heap** (instead of the transient C call stack) so its instruction pointer (`instr_ptr`) and evaluation stack survive across `yield` pauses!

```python
import dis, inspect

def counter(limit: int):
    n = 0
    while n < limit:
        yield n
        n += 1

g = counter(3)
print("gi_code:     ", g.gi_code.co_name)       # 'counter'
print("gi_running:  ", g.gi_running)            # False
print("State before:", inspect.getgeneratorstate(g))  # GEN_CREATED
print("next(g):     ", next(g))                 # 0
print("Local n now: ", g.gi_frame.f_locals)     # {'limit': 3, 'n': 0}
print("State paused:", inspect.getgeneratorstate(g))  # GEN_SUSPENDED
dis.dis(counter)
```

**Key Bytecode Opcodes for Generators**:
- `RETURN_GENERATOR`: First instruction of every generator! Allocates `PyGenObject` + heap frame, returns the generator object immediately to the caller.
- `YIELD_VALUE`: Suspends the generator's `instr_ptr` right after `YIELD_VALUE` and yields the top-of-stack value to `next()` / `for`.
- `SEND` (used by `yield from`): Forwards `.send(val)`, `.throw(exc)`, and `.close()` directly into a sub-generator without intermediate Python wrapper frames.

---

### 5. `functools.lru_cache` C-Implementation (`Modules/_functoolsmodule.c`)

`functools.lru_cache(maxsize=128)` is **not** pure Python in CPython—it is a C extension (`_lru_cache_wrapper`) combining:
1. A **`PyDictObject`** mapping `(args, frozenset(kwargs.items()))` $\to$ `list` doubly-linked-list node `[prev, next, key, result]`.
2. A **circular doubly-linked list** (`root`) tracking recency in **$O(1)$** pointer swaps on every cache hit (`hits += 1`) and $O(1)$ eviction of the least-recently-used tail node when `len(cache) == maxsize`.
3. **Thread Safety**: In standard CPython, C-level GIL protects the linked list; in free-threaded 3.13t/3.14t (`--disable-gil`), `_lru_cache_wrapper` uses an internal `PyMutex` lock around cache lookups/evictions.

---

### 6. `itertools` C-Level Zero-Allocation Iterators

`itertools` (`chain`, `islice`, `groupby`, `accumulate`, `product`, `starmap`) is written in C (`Modules/itertoolsmodule.c`). Each iterator holds only a small C struct and yields items **lazily one at a time** without building intermediate lists:
- `itertools.islice(gen, 1_000_000, 1_000_010)` advances `gen` in a tight C loop without allocating a 1M-element list.
- `itertools.batched(iterable, n)` (Python 3.12+) yields `tuple` batches in C.

---

### 7. GIL Release, `sys.getswitchinterval()`, & Free-Threaded 3.13t/3.14t Closures

- **Generators & Coroutines**: A generator is **not** thread-safe! If two threads call `next(g)` concurrently on the same `PyGenObject`, CPython raises `ValueError: generator already executing` (checked via `gi_running == 1`).
- **Free-Threaded `--disable-gil` (3.13t/3.14t)**:
  - Calling a pure function with only local variables (`LOAD_FAST`) is 100% thread-safe and scales linearly across CPU cores without the GIL.
  - However, a closure mutating a shared `nonlocal` cell (`nonlocal count; count += 1`) or a decorator mutating a shared dict (`cache[k] = v`) has a **data race** unless protected by `threading.Lock`.

---

## 🚨 Production War Room: Edge-Case Labs & Real-World RCAs

### Incident #1: Mutable Default Argument (`def append_item(x, buf=[]):`) Cross-Tenant Leak
- **Severity**: P0 (Customer A's PII leaked into Customer B's API response!)
- **Symptoms**: A FastAPI/Flask helper `def build_payload(item, tags=[]): tags.append(item); return tags` returned tags from *previous* requests belonging to other tenants.
- **Root Cause Analysis**:
  `func_defaults` is evaluated **once when `def` executes** (at module import time), **not** on each function call. Every call without `tags` mutated the exact same `list` stored in `build_payload.__defaults__[0]`.
- **Exact Fix**: Use `None` as the sentinel default and allocate inside the function body:
  ```python
  def build_payload(item: str, tags: list[str] | None = None) -> list[str]:
      result = [] if tags is None else list(tags)
      result.append(item)
      return result
  ```

---

### Incident #2: `@lru_cache` on Instance Method Pinning `self` Forever (Memory Leak)
- **Severity**: P1 (Service OOMKilled every 6 hours as `UserSession` objects never freed)
- **Symptoms**: Even after `UserSession` instances went out of scope, `gc.collect()` never reclaimed them; memory grew linearly with total sessions ever created.
- **Root Cause Analysis**:
  Decorating a method with `@lru_cache` caches `(self, arg1, ...)` as the dict key inside the **class-level** `_lru_cache_wrapper`! Because `self` is in the cache key tuple, the cache holds a **strong reference** to every `UserSession` instance ever passed, preventing refcount from reaching 0!
- **Exact Fix**: Use `@functools.cached_property` for zero-arg instance caching (stores on `self.__dict__`, dies with `self`), or `weakref.WeakKeyDictionary` / per-instance cache created in `__init__`.

---

### Incident #3: Decorator Without `@functools.wraps` Breaking FastAPI / Pytest / Pickling
- **Severity**: P1 (All decorated endpoints vanished from OpenAPI docs & broke dependency injection)
- **Symptoms**: Adding `@require_auth` to FastAPI route handlers caused every route to expect `*args, **kwargs` query params instead of the real typed parameters, and `fn.__name__` became `"wrapper"` in all logs/metrics.
- **Root Cause Analysis**:
  Without `@functools.wraps(func)`, `wrapper` overwrote `__name__`, `__doc__`, `__annotations__`, and lacked `__wrapped__` (which `inspect.signature()` follows to recover the original parameters!).
- **Exact Fix**: Always apply `@functools.wraps(func)` on every decorator's inner wrapper.

---

### Incident #4: Exhausted Generator Reused Silently as Empty (`0` Rows Processed)
- **Severity**: P1 (Billing pipeline silently skipped invoicing 100% of customers!)
- **Symptoms**: `validate_rows(stream)` iterated `stream` to check row count, then `load_rows(stream)` received `0` items and exited cleanly with `status=SUCCESS`.
- **Root Cause Analysis**:
  A generator (`Iterator`) is **single-pass**. Once exhausted, `next(stream)` raises `StopIteration` immediately; any subsequent `for row in stream:` loop executes 0 iterations without error.
- **Exact Fix**: Type-annotate single-pass streams as `Iterator[T]` (not `Sequence[T]`), use `itertools.tee` only for small bounded lookahead, or materialize `list(stream)` when multiple passes are required.

---

### Incident #5: `itertools.groupby` Missing Adjacent-Only Grouping Bug
- **Severity**: P2 (Duplicate summary rows in financial CSV export)
- **Symptoms**: `itertools.groupby(rows, key=lambda r: r["account_id"])` produced 4 separate groups for `"ACC-01"` instead of 1!
- **Root Cause Analysis**:
  Unlike SQL `GROUP BY`, `itertools.groupby` only groups **consecutive** elements with the same key (like Unix `uniq`). Unsorted input splits non-adjacent matching keys into separate groups.
- **Exact Fix**: Sort by the same key first (`sorted(rows, key=key_fn)`) before `itertools.groupby`, or accumulate into `collections.defaultdict(list)`.

---

### Incident #6: Unclosed Generator Holding DB Connection Lock (`@contextmanager` Missing `try/finally`)
- **Severity**: P1 (Postgres connection pool exhausted under error spikes)
- **Symptoms**: Whenever an exception occurred inside `with db_tx() as conn:`, the connection was never returned to the pool.
- **Root Cause Analysis**:
  A `@contextmanager` generator wrote `conn = pool.acquire(); yield conn; pool.release(conn)` **without** `try ... finally`. When the `with` body raised, `@contextmanager` threw the exception into `yield conn`, skipping `pool.release(conn)`!
- **Exact Fix**: Always wrap `yield` in `try ... finally` inside `@contextmanager`:
  ```python
  from contextlib import contextmanager

  @contextmanager
  def db_tx(pool):
      conn = pool.acquire()
      try:
          yield conn
      finally:
          pool.release(conn)
  ```

---

### Incident #7: RecursionError in Recursive Tree Walker / Decorator Stack
- **Severity**: P2 (`RecursionError: maximum recursion depth exceeded` on 1,200-deep JSON AST)
- **Symptoms**: Deeply nested customer JSON crashed the validator even though payload size was only 40 KB.
- **Root Cause Analysis**:
  CPython defaults `sys.getrecursionlimit()` to `1000` frames to prevent C stack overflow.
- **Exact Fix**: Convert deep recursive traversals to an **iterative explicit stack** (`stack = [root]; while stack: node = stack.pop(); ...`), which scales to millions of nodes without touching the call stack.

---

## 🎯 Deep Technical Interview & Architecture Q&As (16 Questions)

### Q1: What is the difference between a parameter and an argument, and what do `/` and `*` in `def f(a, /, b, *, c):` enforce?
**Answer**: Parameters are the names in `def`; arguments are the values passed at call time.
- `/` (PEP 570): Everything **before** `/` is **positional-only** (`f(1, 2, c=3)` works; `f(a=1, ...)` raises `TypeError`).
- `*`: Everything **after** `*` is **keyword-only** (`f(1, 2, c=3)` works; `f(1, 2, 3)` raises `TypeError`).

### Q2: How does `*args` and `**kwargs` work at the bytecode/runtime level?
**Answer**: At function definition, `*args` collects extra positional arguments into a `tuple` and `**kwargs` collects extra keyword arguments into a `dict`. At call sites, `fn(*seq, **mapping)` unpacks `seq` into positional slots and `mapping` into keyword slots (raising `TypeError` on duplicate keys).

### Q3: Explain the exact evaluation order when stacking multiple decorators `@A` then `@B` on `def f():`.
**Answer**: Decorators wrap **bottom-up** (closest to `def` first):
`@A` above `@B` above `def f():` is equivalent to `f = A(B(f))`.
At call time `f()`, `A`'s wrapper executes **first**, calling `B`'s wrapper, which calls the original `f`.

### Q4: How do you write a decorator that works BOTH with `@retry` (no parens) AND `@retry(attempts=3)` (with parens)?
**Answer**: Check if the first positional argument is `callable` (or `func is None` with keyword-only options):
```python
import functools

def trace(func=None, *, prefix="[TRACE]"):
    def decorator(fn):
        @functools.wraps(fn)
        def wrapper(*args, **kwargs):
            print(f"{prefix} {fn.__name__}")
            return fn(*args, **kwargs)
        return wrapper
    return decorator(func) if callable(func) else decorator
```

### Q5: What is the difference between `return` and `yield` in a generator, and what happens to `return value` inside a generator?
**Answer**: `yield value` pauses execution and emits `value` to the caller. `return value` inside a generator raises `StopIteration(value)`—which `for` loops ignore, but `yield from subgen()` **captures and evaluates to `value`**!

### Q6: How does `yield from` differ from `for x in subgen(): yield x`?
**Answer**: `yield from subgen()` establishes a **direct bidirectional tunnel** between the outer caller and `subgen`: `.send(v)`, `.throw(exc)`, and `.close()` are forwarded straight to `subgen`, and `yield from` returns `subgen`'s `StopIteration.value`. A manual `for` loop only forwards `next()` and swallows `send`/`throw`!

### Q7: Compare generator expressions `(x*x for x in data)` vs list comprehensions `[x*x for x in data]`.
**Answer**: A list comprehension eagerly allocates all $N$ results in memory ($O(N)$ RAM). A generator expression returns a lazy `PyGenObject` ($O(1)$ RAM, ~200 bytes) that computes one element per `next()`. Use list comprehensions when you need indexing (`len`, `res[0]`) or multiple passes; use generator expressions for single-pass reductions (`sum`, `any`, `all`, `max`).

### Q8: Why does `functools.partial(fn, x)` differ from `lambda y: fn(x, y)`?
**Answer**: `functools.partial` is implemented in C, freezes `x` immediately (no late-binding closure trap!), exposes `.func`, `.args`, `.keywords` for introspection, and is pickleable (whereas `lambda` is not).

### Q9: What happens when you call `gen.close()` on a paused generator?
**Answer**: `gen.close()` throws `GeneratorExit` (a `BaseException`, not `Exception`) at the paused `yield` point. Any `finally` or `with` cleanup blocks inside the generator **will execute**! If the generator catches `GeneratorExit` and tries to `yield` another value, Python raises `RuntimeError: generator ignored GeneratorExit`.

### Q10: Why can't `@lru_cache` cache functions with unhashable arguments like `list` or `dict`?
**Answer**: `_lru_cache_wrapper` builds a tuple key from `args` and `kwargs` and inserts it into a C `dict`. If any argument has `__hash__ = None` (`list`, `dict`, `set`), hashing the key raises `TypeError: unhashable type`. Fix: pass `tuple` / `frozenset` instead, or normalize in a wrapper.

### Q11: Explain `functools.singledispatch` vs `isinstance` chains.
**Answer**: `@functools.singledispatch` dispatches on the **type of the first argument** using an $O(1)$ MRO-aware type cache (`_dispatch_cache`), allowing external modules/plugins to register new handlers via `@fn.register(CustomType)` without modifying the original function (Open/Closed Principle).

### Q12: What is tail-call optimization (TCO), and why doesn't CPython implement it?
**Answer**: TCO reuses the current stack frame for a recursive tail call so recursion runs in $O(1)$ stack space. Guido van Rossum intentionally rejected TCO in CPython because it erases intermediate stack frames from **tracebacks**, making production debugging much harder, and Python prefers explicit loops/generators.

### Q13: How does `contextlib.ExitStack` solve dynamic numbers of `with` context managers?
**Answer**: `ExitStack()` lets you dynamically call `stack.enter_context(cm)` inside loops or conditionals and guarantees all entered context managers exit in **LIFO (reverse)** order even if an earlier or later one raises an exception.

### Q14: What is the difference between `map(f, it)` / `filter(p, it)` and generator expressions?
**Answer**: Both are lazy $O(1)$-memory iterators. `map(str.strip, lines)` can be slightly faster than `(line.strip() for line in lines)` when `f` is a **C built-in** (`str.strip`, `int`, `len`) because `map` avoids Python bytecode frame overhead per item. When `f` requires a `lambda`, a generator expression is both cleaner and faster.

### Q15: Why does `inspect.signature(decorated_fn)` sometimes return the wrong signature, and how do you fix it?
**Answer**: If a decorator doesn't use `@functools.wraps(fn)` (which sets `wrapper.__wrapped__ = fn`), `inspect.signature` inspects `wrapper(*args, **kwargs)` instead of following `__wrapped__` to `fn`.

### Q16: How do `any(pred(x) for x in items)` and `all(pred(x) for x in items)` achieve short-circuiting?
**Answer**: Because they consume a lazy generator expression, `any()` pulls items one by one and returns `True` on the **first** truthy item (leaving the remaining items unevaluated); `all()` returns `False` on the **first** falsy item.


---

## 🧪 Complete Forensics Lab: Inspecting Frames, Closures, Generators & `lru_cache`

Run this diagnostic script to inspect CPython's runtime function, closure, and generator structs directly:

```python
"""
Module 03 Forensics Lab: Code Objects, Closure Cells, Generator Frames & Memory
Run with: python forensics_03.py
"""
from __future__ import annotations

import dis
from functools import lru_cache
import inspect
import sys
import tracemalloc
from typing import Generator


def lab_code_and_cell_inspection() -> None:
    print("=== 1. PyCodeObject & PyCellObject Forensics ===")
    def outer(tax_rate: float):
        base_fee = 2.50
        def calc(amount: float) -> float:
            return amount * (1.0 + tax_rate) + base_fee
        return calc

    fn = outer(0.08)
    print("  outer co_cellvars:", outer.__code__.co_cellvars)  # ('base_fee', 'tax_rate')
    print("  calc  co_freevars:", fn.__code__.co_freevars)      # ('base_fee', 'tax_rate')
    print("  calc  co_varnames:", fn.__code__.co_varnames)      # ('amount',)
    for name, cell in zip(fn.__code__.co_freevars, fn.__closure__ or ()):
        print(f"  cell[{name}] = {cell.cell_contents!r} (id={id(cell)})")


def lab_generator_stack_suspension() -> None:
    print("\n=== 2. PyGenObject Stack Suspension (gi_frame / gi_yieldfrom) ===")
    def sub() -> Generator[str, int, str]:
        received = yield "sub_ready"
        return f"sub_done:{received}"

    def parent() -> Generator[str, int, str]:
        res = yield from sub()
        yield f"parent_got:{res}"
        return "all_done"

    g = parent()
    print("  initial state:", inspect.getgeneratorstate(g))
    first = next(g)
    print("  yielded:", first, "| gi_yieldfrom:", g.gi_yieldfrom)
    second = g.send(42)
    print("  after send(42):", second, "| gi_yieldfrom:", g.gi_yieldfrom)
    g.close()
    print("  after close():", inspect.getgeneratorstate(g))


def lab_generator_vs_list_memory() -> None:
    print("\n=== 3. Generator O(1) vs List O(n) Memory (1,000,000 items) ===")
    n = 1_000_000

    tracemalloc.start()
    gen = (i * i for i in range(n))
    gen_sum = sum(gen)
    cur_g, peak_g = tracemalloc.get_traced_memory()
    tracemalloc.stop()

    tracemalloc.start()
    lst = [i * i for i in range(n)]
    lst_sum = sum(lst)
    cur_l, peak_l = tracemalloc.get_traced_memory()
    tracemalloc.stop()

    assert gen_sum == lst_sum
    print(f"  Generator peak RAM: {peak_g / 1024:>9,.1f} KB")
    print(f"  List comp peak RAM: {peak_l / 1024:>9,.1f} KB")


def lab_lru_cache_introspection() -> None:
    print("\n=== 4. @lru_cache C-Wrapper Introspection & __wrapped__ ===")
    @lru_cache(maxsize=4)
    def fib(n: int) -> int:
        return n if n < 2 else fib(n - 1) + fib(n - 2)

    print("  fib(10) =", fib(10))
    print("  cache_info:", fib.cache_info())
    print("  bypass cache via __wrapped__(5):", fib.__wrapped__(5))
    fib.cache_clear()
    print("  after cache_clear:", fib.cache_info())


if __name__ == "__main__":
    lab_code_and_cell_inspection()
    lab_generator_stack_suspension()
    lab_generator_vs_list_memory()
    lab_lru_cache_introspection()
```

---

## 🔄 Deep Dive: Coroutine Protocol (`send`, `throw`, `close`) & `yield from` (PEP 380)

Before `async`/`await` (PEP 492), Python's asynchronous frameworks (Tornado, Twisted, early `asyncio`) were built directly on **generator coroutines** (`yield` as an expression):

1. **Priming (`next(g)` or `g.send(None)`)**: Advances the generator from `GEN_CREATED` to the **first `yield`**, returning the first yielded value. Sending a non-`None` value to an unprimed generator raises `TypeError: can't send non-None value to a just-started generator`.
2. **`g.send(value)`**: Resumes execution, making the paused `yield` expression evaluate to `value`, and runs until the next `yield` (or `return`).
3. **`g.throw(exc_type, exc_val)`**: Injects an exception **at the paused `yield` line** inside the generator! If the generator catches it and yields again, `throw()` returns that yielded value; if unhandled, it propagates out.
4. **`g.close()`**: Injects `GeneratorExit` at the paused `yield` so `try/finally` blocks run cleanup.

```python
from typing import Generator

def running_average() -> Generator[float, float, None]:
    """Stateful coroutine accumulating running average via .send()."""
    total = 0.0
    count = 0
    avg = 0.0
    try:
        while True:
            val = yield avg
            total += val
            count += 1
            avg = total / count
    except ZeroDivisionError:
        yield -1.0  # Recoverable error handling via .throw()
    finally:
        print("  [running_average] cleaned up cleanly")

acc = running_average()
next(acc)                     # Prime to first yield (returns 0.0)
print("avg:", acc.send(10.0)) # 10.0
print("avg:", acc.send(20.0)) # 15.0
print("avg:", acc.send(30.0)) # 20.0
acc.close()                   # Triggers finally block
```

---

## 🏗️ Deep Dive: Production Decorator Architecture (Sync + Async + Class Methods)

Writing a production decorator that works seamlessly on **plain functions**, **`async def` coroutines**, AND **instance methods** (`self`) requires two techniques:
1. Detect `inspect.iscoroutinefunction(fn)` (or `asyncio.iscoroutinefunction`) so `async def` functions return an `async def wrapper` rather than blocking or returning an unawaited coroutine!
2. If implementing a **class-based decorator**, implement the descriptor `__get__(self, instance, owner)` method (`types.MethodType(self, instance)`)—otherwise `self` of the target class will **not** be bound when called as `obj.method()`!

```python
import asyncio
import functools
import inspect
import time
from typing import Any, Callable, TypeVar

F = TypeVar("F", bound=Callable[..., Any])


def measure_latency(threshold_ms: float = 50.0) -> Callable[[F], F]:
    """Universal sync/async latency decorator preserving signatures & __wrapped__."""
    def decorator(func: F) -> F:
        if inspect.iscoroutinefunction(func):
            @functools.wraps(func)
            async def async_wrapper(*args: Any, **kwargs: Any) -> Any:
                t0 = time.perf_counter()
                try:
                    return await func(*args, **kwargs)
                finally:
                    elapsed = (time.perf_counter() - t0) * 1000
                    if elapsed >= threshold_ms:
                        print(f"[SLOW ASYNC] {func.__qualname__} took {elapsed:.2f}ms")
            return async_wrapper  # type: ignore[return-value]

        @functools.wraps(func)
        def sync_wrapper(*args: Any, **kwargs: Any) -> Any:
            t0 = time.perf_counter()
            try:
                return func(*args, **kwargs)
            finally:
                elapsed = (time.perf_counter() - t0) * 1000
                if elapsed >= threshold_ms:
                    print(f"[SLOW SYNC]  {func.__qualname__} took {elapsed:.2f}ms")
        return sync_wrapper  # type: ignore[return-value]

    return decorator


@measure_latency(threshold_ms=5.0)
def sync_task(x: int) -> int:
    time.sleep(0.01)
    return x * 2


@measure_latency(threshold_ms=5.0)
async def async_task(x: int) -> int:
    await asyncio.sleep(0.01)
    return x * 3
```

---

## 🚨 Production War Room: Additional RCAs (#8–#12)

### Incident #8: Class-Based Decorator Missing `__get__` Breaking Instance Methods
- **Severity**: P1 (`TypeError: missing 1 required positional argument: 'self'`)
- **Symptoms**: Applying `@RetryDecorator(attempts=3)` to a method `Service.fetch(self, url)` caused `svc.fetch("https://...")` to fail with `TypeError`!
- **Root Cause Analysis**:
  Regular Python functions implement `__get__` (non-data descriptor) so `svc.fetch` binds `self = svc`. A custom class with only `__call__` does **not** implement `__get__`, so `svc.fetch` returned the raw `RetryDecorator` instance without binding `svc`!
- **Exact Fix**: Implement `__get__` on class-based decorators (or use a function-based closure decorator with `@functools.wraps`):
  ```python
  import types

  class MethodAwareDecorator:
      def __init__(self, fn):
          self.fn = fn
      def __call__(self, *args, **kwargs):
          return self.fn(*args, **kwargs)
      def __get__(self, instance, owner=None):
          return self if instance is None else types.MethodType(self, instance)
  ```

### Incident #9: `asyncio` Decorator Missing `async def` Wrapper Causing Unawaited Coroutines
- **Severity**: P1 (`RuntimeWarning: coroutine 'handler' was never awaited` + silent data loss)
- **Symptoms**: Adding `@audit_log` to an `async def` FastAPI background task logged execution in 0.001 ms and never ran the database write!
- **Root Cause Analysis**:
  A synchronous `def wrapper(*args, **kwargs): return fn(*args, **kwargs)` returned the coroutine object without `await`ing it; the caller didn't expect a synchronous wrapper or `finally:` ran *before* the coroutine even started!
- **Exact Fix**: Branch on `inspect.iscoroutinefunction(fn)` and provide an `async def` wrapper that `await`s `fn(...)`.

### Incident #10: `itertools.tee()` Memory Explosion on Divergent Consumers
- **Severity**: P1 (OOMKill on 10 GB log stream processor)
- **Symptoms**: `s1, s2 = itertools.tee(log_stream, 2)` consumed 10 GB RAM even though generators are supposed to be $O(1)$ memory!
- **Root Cause Analysis**:
  `itertools.tee` buffers every item read by the *faster* consumer (`s1`) in an internal `deque` until the *slower* consumer (`s2`) catches up. When `s1` drained all 10M lines before `s2` read line 1, `tee` buffered all 10M lines in RAM!
- **Exact Fix**: Never use `tee` when one branch consumes the entire stream before the other starts; process each item in a single pass or re-open the source stream.

### Incident #11: `@singledispatch` Registered on `typing.Union` / Generic Failing at Runtime
- **Severity**: P2 (`TypeError: Invalid annotation for 'x'. list[int] is not a class.`)
- **Symptoms**: `@serialize.register` crashed on Python 3.10 when annotating `def _(x: list[int]):` instead of `list`.
- **Root Cause Analysis**:
  `singledispatch` dispatches on runtime **classes** (`type(arg)` / MRO), not parameterized generics like `list[int]` (Python 3.11+ supports `Union` `int | float` via `@fn.register`, but parameterized generics like `list[int]` still fail because `isinstance(x, list[int])` is illegal at runtime).
- **Exact Fix**: Register concrete runtime classes (`@serialize.register(list)`).

### Incident #12: `nonlocal` Counter Race Condition Under Free-Threaded Python 3.13t/3.14t
- **Severity**: P2 (Metrics counter under-reported by 35% in multi-threaded benchmark on `python3.13t`)
- **Symptoms**: A closure `def inc(): nonlocal n; n += 1` produced `64,812` instead of `100,000` across 4 threads.
- **Root Cause Analysis**:
  `LOAD_DEREF` + `BINARY_OP +=` + `STORE_DEREF` on a `PyCellObject` is three separate bytecode instructions—not atomic!
- **Exact Fix**: Protect shared closure state with `threading.Lock` (or return per-thread counters and sum at the end).

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q17–Q24)

### Q17: Why is `functools.reduce` excluded from builtins in Python 3 (moved to `functools`), and when should you use `itertools.accumulate` instead?
**Answer**: Guido van Rossum moved `reduce` to `functools` because explicit `for` loops, `sum()`, `any()`, `all()`, and `math.prod()` are far more readable for 95% of aggregations. Use `itertools.accumulate(iterable, func)` when you need the **running intermediate values** (e.g., prefix sums, running max) rather than only the final scalar.

### Q18: How does `functools.cached_property` differ from `@property` + `@lru_cache`?
**Answer**: `@property` + `@lru_cache` stores `(self,)` in a **class-level** cache (leaking `self` forever!). `@functools.cached_property` is a **non-data descriptor** that computes the value once and writes it directly into `self.__dict__[attr_name]`, so subsequent reads are fast $O(1)$ dict lookups and the cached value is freed automatically when `self` is garbage-collected. (Note: incompatible with `__slots__` unless `__dict__` is included!).

### Q19: What is the difference between `Callable[[int, str], bool]` and `Protocol` with `__call__`?
**Answer**: `Callable[[int, str], bool]` types positional-only parameters without keyword names or default values. A `Protocol` defining `def __call__(self, user_id: int, role: str = "viewer") -> bool: ...` lets you type **keyword arguments, defaults, and `*args`/`**kwargs`** statically!

### Q20: Why does `next(gen, default)` exist, and how does it avoid `try/except StopIteration`?
**Answer**: `next(gen, default)` returns `default` instead of raising `StopIteration` when `gen` is exhausted—cleaner and faster than catching `StopIteration` when peeking at the first item of an iterator.

### Q21: How do you type-annotate a generator that yields `int`, receives `str` via `.send()`, and returns `bool`?
**Answer**: `Generator[YieldType, SendType, ReturnType]` $\to$ `Generator[int, str, bool]`. If a generator only yields values (never uses `.send()` or `return`), prefer the simpler `Iterator[YieldType]`!

### Q22: What happens if you call `inspect.getsource(fn)` on a `lambda` or `exec`-generated function?
**Answer**: `inspect.getsource` reads the `.py` file on disk using `co_filename` and `co_firstlineno`. It works for normal `def` and `lambda` in `.py` files, but raises `OSError: could not get source code` in interactive REPLs, `exec()` strings, or frozen Cython binaries.

### Q23: How does `itertools.starmap(fn, pairs)` differ from `map(fn, pairs)`?
**Answer**: `map(fn, pairs)` passes each element as a single argument `fn(pair)`. `starmap(fn, pairs)` **unpacks** each element as positional arguments `fn(*pair)`—ideal for `itertools.starmap(pow, [(2, 3), (3, 2)])` $\to$ `8, 9`.

### Q24: Why does `def f(a=None, b=1):` store `func_defaults` as `(None, 1)` instead of a dict?
**Answer**: Positional/keyword-capable defaults are aligned to the **rightmost** parameters of `co_varnames[:co_argcount]` in a compact tuple (`__defaults__`), while keyword-only defaults (after `*`) are stored in a dict (`__kwdefaults__`).

---

## 📋 Quick-Reference Cheat Table: Functions, Decorators & Generators

| Mechanism | CPython Struct / Opcode | Memory / Speed Profile | Key Production Rule |
| :--- | :--- | :--- | :--- |
| Normal `def` call | `_PyInterpreterFrame` (3.11+ stack) | Zero `malloc` in 3.11+ | Never use mutable defaults (`=[]`, `={}`) |
| Closure variable | `PyCellObject` (`LOAD_DEREF`) | 1 pointer indirection | Bind loop vars via `i=i` default |
| Generator (`yield`) | `PyGenObject` (`RETURN_GENERATOR`) | Heap frame (~200 B), $O(1)$ | Single-pass; annotate as `Iterator[T]` |
| `yield from` | `SEND` opcode | Zero intermediate frames | Forwards `.send()`, `.throw()`, `.close()` |
| `@lru_cache` | C `_lru_cache_wrapper` (dict+DLL) | $O(1)$ lookup & eviction | Never use on instance methods (pins `self`) |
| `@functools.wraps` | Copies metadata + `__wrapped__` | Zero runtime overhead | Mandatory on every decorator wrapper |
| `@contextmanager` | Generator + `try/finally` | 1 generator alloc | Always wrap `yield` in `try ... finally` |

---

## ✅ Module 03 Mastery Checklist

- [ ] Can you inspect `co_varnames`, `co_freevars`, `co_cellvars`, and `__closure__` on any function?
- [ ] Can you explain why `for i in range(3): funcs.append(lambda: i)` returns `[2, 2, 2]` and fix it cleanly?
- [ ] Can you write a parameterized decorator that preserves signatures (`@wraps`) and supports both `def` and `async def`?
- [ ] Do you know why `@lru_cache` on a method leaks memory and why `@cached_property` solves it?
- [ ] Can you use `itertools` (`islice`, `chain`, `groupby`, `batched`, `starmap`) for $O(1)$-memory streaming pipelines?

---

| [⬅️ Module 02: Data Structures & Collections](02_data_structures_collections_module.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 04: OOP & Internals ➡️](04_oop_dunder_methods_and_internals.md) |
| :--- | :---: | ---: |


---

## 🔍 Deep Dive: `inspect.signature` Dynamic Binding & Framework Dependency Injection

Frameworks like FastAPI, Pytest, Typer, and Pydantic inspect function parameters at runtime using `inspect.signature(fn)` and `BoundArguments` (`sig.bind(...)`). Understanding this lets you build type-safe plugin systems, RPC dispatchers, and validation decorators.

```python
import functools
import inspect
from typing import Any, Callable, get_type_hints


def enforce_types(func: Callable[..., Any]) -> Callable[..., Any]:
    """Runtime type-checking decorator using inspect.signature + sig.bind()."""
    sig = inspect.signature(func)
    hints = get_type_hints(func)

    @functools.wraps(func)
    def wrapper(*args: Any, **kwargs: Any) -> Any:
        bound = sig.bind(*args, **kwargs)
        bound.apply_defaults()
        for param_name, value in bound.arguments.items():
            expected = hints.get(param_name)
            if expected is not None and isinstance(expected, type):
                if not isinstance(value, expected):
                    raise TypeError(
                        f"Argument '{param_name}' to {func.__name__}() expected "
                        f"{expected.__name__}, got {type(value).__name__}"
                    )
        return func(*args, **kwargs)

    return wrapper


@enforce_types
def create_invoice(account_id: str, amount_cents: int, currency: str = "USD") -> dict[str, Any]:
    return {"account_id": account_id, "amount_cents": amount_cents, "currency": currency}


print("Valid invoice:", create_invoice("ACC-9", 4999))
try:
    create_invoice("ACC-9", "4999")  # type: ignore[arg-type]
except TypeError as exc:
    print("Blocked bad arg:", exc)
```

---

## 🏭 Deep Dive: Production Streaming Pipelines, `ExitStack`, & Resilient Decorators

### 1. Multi-Resource Streaming with `contextlib.ExitStack` + `itertools.batched`
When merging or routing across $N$ dynamic input files/streams, hardcoding nested `with open(...)` is impossible. `ExitStack` manages an arbitrary number of context managers and guarantees LIFO cleanup even if an error occurs mid-stream:

```python
from collections.abc import Iterator
from contextlib import ExitStack
import io
import itertools


def merge_csv_streams(raw_streams: list[io.StringIO]) -> Iterator[list[str]]:
    """Stream lines from N dynamic sources in O(batch_size) memory with guaranteed cleanup."""
    with ExitStack() as stack:
        opened = [stack.enter_context(s) for s in raw_streams]
        # Skip header of each stream after the first
        iterators = [iter(opened[0])]
        for s in opened[1:]:
            it = iter(s)
            next(it, None)  # Drop duplicate header
            iterators.append(it)

        combined = (line.strip() for line in itertools.chain.from_iterable(iterators) if line.strip())
        # Python 3.12+ itertools.batched (fallback with islice shown earlier for <3.12)
        while batch := list(itertools.islice(combined, 2)):
            yield batch


streams = [
    io.StringIO("id,val\n1,a\n2,b\n"),
    io.StringIO("id,val\n3,c\n4,d\n"),
]
for chunk in merge_csv_streams(streams):
    print("Batch:", chunk)
```

### 2. Production Jittered Exponential-Backoff `@retry` + Thread-Safe `@rate_limit`

```python
import functools
import random
import threading
import time
from typing import Any, Callable, TypeVar

F = TypeVar("F", bound=Callable[..., Any])


def retry_with_backoff(
    *,
    max_attempts: int = 4,
    base_delay_sec: float = 0.05,
    max_delay_sec: float = 2.0,
    retry_on: tuple[type[BaseException], ...] = (ConnectionError, TimeoutError),
) -> Callable[[F], F]:
    """Full-jitter exponential backoff decorator for transient I/O failures."""
    def decorator(func: F) -> F:
        @functools.wraps(func)
        def wrapper(*args: Any, **kwargs: Any) -> Any:
            for attempt in range(1, max_attempts + 1):
                try:
                    return func(*args, **kwargs)
                except retry_on as exc:
                    if attempt == max_attempts:
                        raise
                    cap = min(max_delay_sec, base_delay_sec * (2 ** (attempt - 1)))
                    sleep_sec = random.uniform(0.0, cap)
                    time.sleep(sleep_sec)
        return wrapper  # type: ignore[return-value]
    return decorator


def token_bucket_limit(calls_per_sec: float) -> Callable[[F], F]:
    """Thread-safe minimum-interval rate-limiting decorator."""
    min_interval = 1.0 / calls_per_sec
    lock = threading.Lock()
    last_call = [0.0]

    def decorator(func: F) -> F:
        @functools.wraps(func)
        def wrapper(*args: Any, **kwargs: Any) -> Any:
            with lock:
                now = time.monotonic()
                wait = min_interval - (now - last_call[0])
                if wait > 0:
                    time.sleep(wait)
                last_call[0] = time.monotonic()
            return func(*args, **kwargs)
        return wrapper  # type: ignore[return-value]
    return decorator
```

---

## 🧬 Deep Dive: `dis` Bytecode of Closures, Decorators & Generators

Let's inspect how CPython compiles a closure + generator pair:
- `COPY_FREE_VARS N` (Python 3.11+): Copies `N` cell pointers from `func_closure` into `frame->localsplus` at function entry.
- `MAKE_CELL idx`: Allocates a `PyCellObject` for a local variable referenced by an inner function.
- `LOAD_DEREF idx` / `STORE_DEREF idx`: Reads/writes `cell->ob_ref`.
- `RETURN_GENERATOR`: Allocates `PyGenObject` and suspends immediately before running the body.

```python
import dis

def make_step_counter(start: int = 0, step: int = 1):
    current = start
    def gen():
        nonlocal current
        while True:
            yield current
            current += step
    return gen

g_fn = make_step_counter(10, 5)
print("=== Outer make_step_counter bytecode ===")
dis.dis(make_step_counter)
print("\n=== Inner generator gen() bytecode ===")
dis.dis(g_fn)
```

---

## 🚨 Production War Room: Additional RCAs (#13–#17)

### Incident #13: `functools.partial` Breaking `functools.wraps` / Logging `__name__`
- **Severity**: P2 (`AttributeError: 'functools.partial' object has no attribute '__name__'`)
- **Symptoms**: Passing `functools.partial(handler, db=pool)` into a router/metrics decorator that read `fn.__name__` crashed with `AttributeError`!
- **Root Cause Analysis**:
  `functools.partial` objects expose `.func`, `.args`, and `.keywords`, **not** `__name__` or `__qualname__`!
- **Exact Fix**: Use `getattr(fn, "__name__", repr(fn))` in decorators, or wrap with `functools.update_wrapper(p, handler)`.

### Incident #14: `generator` Inside `list` Comprehension Silently Returning Generator Objects (`[<generator object>...]`)
- **Severity**: P2 (JSON serializer crashed with `TypeError: Object of type generator is not JSON serializable`)
- **Symptoms**: Developer wrote `[(x * 2 for x in row) for row in matrix]` instead of `[[x * 2 for x in row] for row in matrix]`.
- **Exact Fix**: Use square brackets `[...]` for eager lists; parentheses `(...)` create lazy generator objects.

### Incident #15: `yield` Inside `try ... finally` Never Running `finally` Until GC (Leaked File Handle)
- **Severity**: P1 (`OSError: [Errno 24] Too many open files`)
- **Symptoms**: A generator `def read_lines(path): with open(path) as f: for line in f: yield line` leaked file descriptors whenever callers used `next(read_lines(p))` (reading only 1 line and discarding the generator without exhausting it!).
- **Root Cause Analysis**:
  If a generator is abandoned before exhaustion, its `with open(path)` block stays paused **open** until `g.close()` is called or CPython's GC finalizes `g` (which in reference cycles or PyPy can be delayed arbitrarily!).
- **Exact Fix**: Wrap partial generator consumption in `contextlib.closing(gen)`:
  ```python
  from contextlib import closing

  with closing(stream_lines(path)) as lines:
      first = next(lines)
  # closing() calls lines.close() immediately on exit!
  ```

### Incident #16: Decorator Order Bug (`@lru_cache` Above vs Below `@retry`)
- **Severity**: P1 (Cached transient `None` / stale error state or retried cached hits)
- **Symptoms**: Putting `@retry` *below* `@lru_cache` meant if all retries failed, it raised; putting `@lru_cache` *below* `@retry` meant `@lru_cache` only cached successes, **except** if the function returned `None` on soft-error, `@lru_cache` cached `None` forever!
- **Exact Fix**: Always place `@lru_cache` **above** `@retry` (so cache hits never enter retry logic), and raise exceptions on failure rather than returning `None`.

### Incident #17: `itertools.cycle` / `itertools.repeat` Causing Infinite Loop in `zip` or `list`
- **Severity**: P1 (Worker hung at 100% CPU until OOMKill)
- **Symptoms**: `list(itertools.zip_longest(a, itertools.cycle([1, 2])))` ran forever!
- **Root Cause Analysis**:
  `zip` stops at the *shortest* iterable (safe with `cycle`), whereas `itertools.zip_longest` runs until the *longest* iterable finishes—which is **infinite** when paired with `itertools.cycle` or `itertools.count`!
- **Exact Fix**: Never pass an infinite iterator (`cycle`, `count`, `repeat`) to `zip_longest` or `list()`.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q25–Q36)

### Q25: What is `functools.partialmethod`, and how does it differ from `functools.partial`?
**Answer**: `functools.partial` does **not** implement `__get__` (it is not a descriptor), so assigning `my_method = partial(fn, arg=1)` on a class body will **not** pass `self` when called on an instance! `functools.partialmethod` *is* a descriptor that properly binds `self` (or `cls`) as the first argument.

### Q26: How does `inspect.isgeneratorfunction(fn)` differ from `inspect.isgenerator(obj)`?
**Answer**: `isgeneratorfunction(fn)` checks `CO_GENERATOR` in `fn.__code__.co_flags` (returns `True` for `def g(): yield 1`). `isgenerator(obj)` checks if `obj` is an **instantiated** `PyGenObject` (`g = fn()`).

### Q27: Why can't a generator function have both `yield` and `return value`? Wait—it CAN! What happens?
**Answer**: In Python 3.3+ (PEP 380), `return value` inside a generator is valid: it raises `StopIteration(value)`. `for` loops ignore `value`, but `yield from subgen()` captures `value` as its expression result!

### Q28: Explain `co_flags` bitmasks on `fn.__code__.co_flags`.
**Answer**: `co_flags` is a bitmask describing how CPython compiles/calls the code object: `0x04` (`CO_VARARGS` `*args`), `0x08` (`CO_VARKEYWORDS` `**kwargs`), `0x20` (`CO_GENERATOR`), `0x80` (`CO_COROUTINE` `async def`), `0x100` (`CO_ITERABLE_COROUTINE`), `0x200` (`CO_ASYNC_GENERATOR` `async def` + `yield`).

### Q29: What is the difference between an `async` generator (`async def g(): yield x`) and a regular generator?
**Answer**: An async generator returns an `AsyncGenerator` (`__aiter__`, `__anext__`), consumed via `async for x in g():`. Always close async generators cleanly with `await g.aclose()` or `contextlib.aclosing(g)`!

### Q30: How does `functools.cache` differ from `functools.lru_cache(maxsize=None)`?
**Answer**: Introduced in Python 3.9, `@functools.cache` is literally a thin alias for `@lru_cache(maxsize=None)`—slightly faster because it skips LRU doubly-linked list eviction bookkeeping, but **unbounded** in memory (never use on unbounded user inputs!).

### Q31: Why does `lambda x: x` have `__name__ == '<lambda>'`, and how do you make tracebacks clearer?
**Answer**: All lambdas share `co_name = "<lambda>"`, making profiling and Sentry stack traces ambiguous when many lambdas exist in one module. Prefer a small named `def` for anything non-trivial.

### Q32: How does `itertools.pairwise(iterable)` (Python 3.10+) work?
**Answer**: `pairwise("ABCD")` yields `('A', 'B'), ('B', 'C'), ('C', 'D')` lazily in $O(1)$ memory—ideal for computing deltas, moving windows, and validating monotonic timestamps.

### Q33: What happens if you call `fn.__closure__[0].cell_contents` on a closure? Can you mutate it?
**Answer**: Reading `.cell_contents` returns the captured variable's current value. In Python 3.7+, `cell.cell_contents = new_val` is writable (though you should use `nonlocal` in normal code, not direct cell mutation).

### Q34: How does `contextlib.suppress(*exceptions)` work, and when is it better than `try/except: pass`?
**Answer**: `with contextlib.suppress(FileNotFoundError): os.unlink(path)` is implemented via a lightweight context manager whose `__exit__` returns `issubclass(exc_type, self._exceptions)`. It is cleaner, more readable, and self-documenting than a 4-line `try/except FileNotFoundError: pass`.

### Q35: What is `operator.methodcaller("strip")` vs `lambda s: s.strip()`?
**Answer**: `operator.methodcaller("strip")` is a C-level callable that calls `s.strip()` without Python lambda frame overhead—clean for `map(methodcaller("strip"), lines)`.

### Q36: Why does `sys.getsizeof(generator)` return ~200 bytes regardless of whether it yields 10 or 10 billion items?
**Answer**: `PyGenObject` only stores its single suspended `_PyInterpreterFrame` (local variables + current instruction pointer `instr_ptr` + small value stack)—it computes one item per `next()` and never buffers previous or future items.


---

## ⚡ Deep Dive: How `asyncio` Drives Coroutines (`PyCoroObject`, `__await__` & `Task._step`)

Under the hood in CPython (`Objects/genobject.c`), an `async def` coroutine (`PyCoroObject`) shares the **exact same frame-suspension C struct** as a generator (`PyGenObject`)!
- `async def` sets `CO_COROUTINE` (`0x0080`) in `co_flags` instead of `CO_GENERATOR` (`0x0020`).
- `await future` compiles to `GET_AWAITABLE` + `SEND`, yielding `future` up the `yield from`-like `await` chain all the way to `asyncio.Task._step()`.
- When `future` completes, the event loop schedules `Task._step()` to call `coro.send(future.result())`, resuming the suspended `_PyInterpreterFrame` right after `await`!

```python
import asyncio
import inspect


async def fetch_value(x: int) -> int:
    await asyncio.sleep(0.01)
    return x * 10


coro = fetch_value(7)
print("Is coroutine?:", inspect.iscoroutine(coro))
print("cr_code.co_name:", coro.cr_code.co_name, "| state:", inspect.getcoroutinestate(coro))
print("Event loop result:", asyncio.run(coro))
```

---

## 🛡️ Deep Dive: Production `singleflight` & Circuit-Breaker Decorators

### 1. Preventing Cache-Stampede (Thundering Herd) with `singleflight`
When a hot cache key expires under 500 req/s load, all 500 threads/requests miss the cache simultaneously and slam the database. A **`singleflight`** decorator coalesces concurrent in-flight calls for the same key into **1** execution:

```python
import functools
import threading
from typing import Any, Callable, TypeVar

F = TypeVar("F", bound=Callable[..., Any])


def singleflight(key_fn: Callable[..., str] | None = None) -> Callable[[F], F]:
    """Coalesce concurrent in-flight calls for the same key into one execution."""
    lock = threading.Lock()
    inflight: dict[str, tuple[threading.Event, list[Any], list[BaseException]]] = {}

    def decorator(func: F) -> F:
        @functools.wraps(func)
        def wrapper(*args: Any, **kwargs: Any) -> Any:
            key = key_fn(*args, **kwargs) if key_fn else repr((args, sorted(kwargs.items())))
            is_leader = False
            with lock:
                entry = inflight.get(key)
                if entry is None:
                    entry = (threading.Event(), [], [])
                    inflight[key] = entry
                    is_leader = True

            event, result_box, error_box = entry
            if is_leader:
                try:
                    result_box.append(func(*args, **kwargs))
                except BaseException as exc:
                    error_box.append(exc)
                finally:
                    with lock:
                        inflight.pop(key, None)
                    event.set()
            else:
                event.wait()

            if error_box:
                raise error_box[0]
            return result_box[0]

        return wrapper  # type: ignore[return-value]
    return decorator
```

### 2. Thread-Safe Circuit Breaker Decorator

```python
class CircuitOpenError(RuntimeError):
    """Raised when circuit breaker is open to fail fast."""


def circuit_breaker(failure_threshold: int = 3, recovery_sec: float = 5.0) -> Callable[[F], F]:
    import time
    lock = threading.Lock()
    state = {"failures": 0, "opened_at": 0.0}

    def decorator(func: F) -> F:
        @functools.wraps(func)
        def wrapper(*args: Any, **kwargs: Any) -> Any:
            with lock:
                if state["failures"] >= failure_threshold:
                    if time.monotonic() - state["opened_at"] < recovery_sec:
                        raise CircuitOpenError(f"Circuit open for {func.__name__}")
                    state["failures"] = 0  # Half-open probe

            try:
                res = func(*args, **kwargs)
            except Exception:
                with lock:
                    state["failures"] += 1
                    if state["failures"] >= failure_threshold:
                        state["opened_at"] = time.monotonic()
                raise
            else:
                with lock:
                    state["failures"] = 0
                return res

        return wrapper  # type: ignore[return-value]
    return decorator
```

---

## 🧰 Deep Dive: Production `itertools` Streaming Recipe Book

```python
from collections.abc import Callable, Iterable, Iterator
from collections import deque
import itertools
from typing import TypeVar

T = TypeVar("T")
K = TypeVar("K")


def sliding_window(iterable: Iterable[T], size: int) -> Iterator[tuple[T, ...]]:
    """O(size) memory sliding window: sliding_window('ABCD', 3) -> ABC, BCD."""
    it = iter(iterable)
    win = deque(itertools.islice(it, size), maxlen=size)
    if len(win) == size:
        yield tuple(win)
    for item in it:
        win.append(item)
        yield tuple(win)


def unique_everseen(iterable: Iterable[T], key: Callable[[T], K] | None = None) -> Iterator[T]:
    """Order-preserving lazy deduplication in O(unique) memory."""
    seen: set[Any] = set()
    for elem in iterable:
        k = elem if key is None else key(elem)
        if k not in seen:
            seen.add(k)
            yield elem


def partition(pred: Callable[[T], bool], iterable: Iterable[T]) -> tuple[Iterator[T], Iterator[T]]:
    """Split an iterable into (false_items, true_items) lazily via tee + filterfalse."""
    t1, t2 = itertools.tee(iterable)
    return itertools.filterfalse(pred, t1), filter(pred, t2)


print("Windows:", list(sliding_window([10, 20, 30, 40], 2)))
print("Unique: ", list(unique_everseen(["A", "a", "B", "b", "A"], key=str.lower)))
```

---

## 🚨 Production War Room: Additional RCAs (#18–#22)

### Incident #18: `@lru_cache` Returning a Shared Mutable `list` / `dict` Across Callers
- **Severity**: P1 (Tenant B's permissions mutated Tenant A's cached permission list!)
- **Symptoms**: `@lru_cache(maxsize=256) def get_roles(uid): return ["viewer"]` returned `["viewer", "admin"]` for normal users after one caller did `roles = get_roles(uid); roles.append("admin")`!
- **Root Cause Analysis**:
  `@lru_cache` returns the **exact cached object reference** (`PyObject*`), not a copy! Mutating a returned `list` or `dict` mutates the cached entry for all future callers.
- **Exact Fix**: Always return immutable types (`tuple`, `frozenset`, frozen `@dataclass`) from `@lru_cache` functions.

### Incident #19: `itertools.groupby` Sub-Iterator Exhausted Out of Order
- **Severity**: P2 (Empty groups in report generator)
- **Symptoms**: Storing `groups = {k: g for k, g in itertools.groupby(rows, key=fn)}` produced empty iterators when accessed later!
- **Root Cause Analysis**:
  `itertools.groupby` shares a single underlying iterator. Advancing the outer `groupby` loop to the next key **immediately exhausts** the previous group's sub-iterator `g`!
- **Exact Fix**: Materialize each group immediately (`{k: list(g) for k, g in itertools.groupby(...)}`) if you need random access later.

### Incident #20: `multiprocessing` Failing with `PicklingError` on Decorated Functions
- **Severity**: P1 (`_pickle.PicklingError: Can't pickle <function wrapper>: it's not the same object as ...`)
- **Symptoms**: Submitting a decorated function to `ProcessPoolExecutor` crashed with `PicklingError`!
- **Root Cause Analysis**:
  `pickle` serializes functions by module + `__qualname__` lookup. If a decorator forgets `@functools.wraps(func)` (or is defined locally inside another function), `pickle` cannot import `wrapper` by name in the worker process.
- **Exact Fix**: Use `@functools.wraps(func)` and define top-level functions/classes for `ProcessPoolExecutor` targets.

### Incident #21: Generator Expression Capturing Loop Variable Late in `map`/`filter` Chain
- **Severity**: P2 (All lazy filter stages used the *last* filter value from a `for` loop!)
- **Symptoms**:
  ```python
  stream = range(10)
  for divisor in (2, 3):
      stream = (x for x in stream if x % divisor == 0)
  # Expected multiples of 6; got multiples of 3 ONLY!
  ```
- **Root Cause Analysis**:
  Generator expressions bind **enclosing variables** (`divisor`) lazily by reference (`LOAD_DEREF`), NOT by value! By the time `list(stream)` ran, `divisor == 3` for *both* generator stages!
- **Exact Fix**: Wrap stage construction in a factory function `def make_filter(s, d): return (x for x in s if x % d == 0)` so each stage gets its own `d` cell.

### Incident #22: `sys.getrecursionlimit()` Hit by Deeply Chained Generators (`yield from` / `itertools.chain`)
- **Severity**: P2 (`RecursionError` when chaining 1,500 lazy `map`/`filter` stages)
- **Symptoms**: Building a pipeline of 1,500 chained `(fn(x) for x in stream)` stages crashed with `RecursionError` on `next(stream)`.
- **Exact Fix**: Combine transformations into a single generator stage or use `itertools.chain.from_iterable(streams)` (which iterates in C with $O(1)$ call-stack depth!).

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q37–Q48)

### Q37: What is the difference between `def f(a, b, /):` and `def f(*, a, b):`?
**Answer**: `a, b, /` makes `a` and `b` **positional-only** (useful when parameter names are arbitrary or might collide with `**kwargs` keys like `dict.get(key, /)`). `*, a, b` makes `a` and `b` **keyword-only** (enforcing explicit, self-documenting call sites).

### Q38: How does `functools.singledispatch` handle `None` or subclasses?
**Answer**: `singledispatch` walks `type(arg).__mro__` to find the most specific registered handler, caching the result in `dispatch_cache`. To handle `None`, register `@fn.register(type(None))` (or `None` in Python 3.11+).

### Q39: Why does `inspect.getclosurevars(fn)` exist, and what does it return?
**Answer**: `inspect.getclosurevars(fn)` returns a named tuple `(nonlocals, globals, builtins, unbound)` showing every external name referenced by `fn` and its current bound value—invaluable for debugging serialization/pickling and hidden global dependencies.

### Q40: What happens if you call `next()` inside a generator's `finally:` block?
**Answer**: Cleanups in `finally:` run normally during `g.close()` (`GeneratorExit`). However, you **cannot `yield`** inside `finally:` when handling `GeneratorExit` (raises `RuntimeError: generator ignored GeneratorExit`).

### Q41: How does `itertools.accumulate(iterable, func, *, initial=None)` differ from `functools.reduce`?
**Answer**: `reduce` returns only the **final** scalar value. `accumulate` yields **every intermediate step** lazily as an iterator (and supports `initial=` since Python 3.8).

### Q42: Why is `map(int, strings)` faster than `[int(s) for s in strings]` when consumed by `sum()` or `list()`?
**Answer**: `map(int, strings)` executes the entire loop in C (`map_next` calling `PyLong_Type` directly) without executing Python bytecode `FOR_ITER` / `CALL` on each element.

### Q43: What is `contextlib.nullcontext(enter_result=None)` used for?
**Answer**: `nullcontext` is a no-op context manager used when a resource is conditionally optional:
`cm = open(path) if path else nullcontext(sys.stdout)` followed by `with cm as f:`.

### Q44: How do you clear all caches or inspect hit rates across decorated functions in production?
**Answer**: Keep a registry of `@lru_cache`-decorated functions and periodically export `fn.cache_info()` (`hits`, `misses`, `maxsize`, `currsize`) to Prometheus/OpenTelemetry metrics.

### Q45: What is the difference between `Callable` and `ParamSpec` (PEP 612, Python 3.10+)?
**Answer**: `ParamSpec("P")` preserves the **exact parameter types and keyword arguments** of a decorated function in static type checkers (`mypy`/`pyright`), unlike `Callable[..., R]` which erases parameter types!
```python
from typing import Callable, ParamSpec, TypeVar
P = ParamSpec("P")
R = TypeVar("R")

def logged(fn: Callable[P, R]) -> Callable[P, R]:
    ...
```

### Q46: Why does `yield` inside a `with` block keep the context manager open across pauses?
**Answer**: Because the generator frame is suspended on the heap at `yield`, `__exit__` does not run until the generator resumes past the `with` block, raises an unhandled exception, or is closed via `.close()`.

### Q47: How does `itertools.compress(data, selectors)` work?
**Answer**: `compress(['A', 'B', 'C'], [1, 0, 1])` lazily yields `'A', 'C'`—filtering `data` by a parallel boolean/truthy mask in C without allocating intermediate tuples like `zip`.

### Q48: What happens when a decorator mutates `wrapper.__annotations__`?
**Answer**: `@functools.wraps(func)` copies `__annotations__` from `func` to `wrapper`. If a decorator adds or removes parameters (e.g., injects `db_session`), update `wrapper.__signature__` explicitly so `inspect.signature(wrapper)` reflects the new public API!


---

## 🔄 Deep Dive: Building a Cooperative Event Loop in 45 Lines of Pure Python

To truly understand how `asyncio` and `PyGenObject` coroutines work, build a working cooperative scheduler using only `collections.deque`, `heapq`, `time.monotonic`, and generators (`yield`):

```python
from collections import deque
from collections.abc import Generator
import heapq
import time
from typing import Any


class MiniEventLoop:
    """Educational cooperative scheduler showing how generators power async I/O."""

    def __init__(self) -> None:
        self._ready: deque[Generator[Any, Any, Any]] = deque()
        self._sleeping: list[tuple[float, int, Generator[Any, Any, Any]]] = []
        self._seq = 0

    def create_task(self, coro: Generator[Any, Any, Any]) -> None:
        self._ready.append(coro)

    def run_until_complete(self) -> None:
        while self._ready or self._sleeping:
            now = time.monotonic()
            while self._sleeping and self._sleeping[0][0] <= now:
                _wake, _seq, task = heapq.heappop(self._sleeping)
                self._ready.append(task)

            if not self._ready:
                next_wake = self._sleeping[0][0]
                time.sleep(max(0.0, next_wake - time.monotonic()))
                continue

            task = self._ready.popleft()
            try:
                delay = next(task)
                if isinstance(delay, (int, float)) and delay > 0:
                    self._seq += 1
                    heapq.heappush(self._sleeping, (time.monotonic() + delay, self._seq, task))
                else:
                    self._ready.append(task)
            except StopIteration:
                pass


def worker(name: str, steps: int, delay: float) -> Generator[float, None, None]:
    for i in range(1, steps + 1):
        print(f"  [{name}] step {i}/{steps}")
        yield delay


if __name__ == "__main__":
    loop = MiniEventLoop()
    loop.create_task(worker("A", 3, 0.02))
    loop.create_task(worker("B", 2, 0.03))
    loop.run_until_complete()
```

---

## 🧰 Deep Dive: Complete `contextlib` & `functools` Production Toolkit

### 1. Essential `contextlib` Helpers Beyond `@contextmanager`
- **`contextlib.AsyncExitStack`**: Async counterpart to `ExitStack` for managing dynamic pools of `async with` resources (`aiohttp.ClientSession`, `asyncpg` connections).
- **`contextlib.aclosing(async_gen)`** (Python 3.10+): Guarantees `await async_gen.aclose()` runs on early exit from `async for`.
- **`contextlib.chdir(path)`** (Python 3.11+): Safely changes CWD inside a `with` block and restores the original CWD on exit (warning: `os.chdir` is process-global, so never use in multi-threaded code!).
- **`contextlib.redirect_stdout(io.StringIO())`**: Captures `print()` output from third-party libraries cleanly in tests/CLI tools.

```python
from contextlib import redirect_stdout
import io

buf = io.StringIO()
with redirect_stdout(buf):
    print("Captured line 1")
    print("Captured line 2")

captured = buf.getvalue()
print("Captured length:", len(captured))
```

### 2. `functools.cmp_to_key` & `functools.total_ordering` Reference

```python
import functools


@functools.total_ordering
class SemVer:
    """Semantic version supporting all 6 comparison operators via __eq__ + __lt__."""

    def __init__(self, major: int, minor: int, patch: int) -> None:
        self.parts = (major, minor, patch)

    def __eq__(self, other: object) -> bool:
        if not isinstance(other, SemVer):
            return NotImplemented
        return self.parts == other.parts

    def __lt__(self, other: object) -> bool:
        if not isinstance(other, SemVer):
            return NotImplemented
        return self.parts < other.parts

    def __repr__(self) -> str:
        return ".".join(map(str, self.parts))


versions = [SemVer(2, 1, 0), SemVer(1, 9, 4), SemVer(2, 0, 1)]
print("Sorted SemVer:", sorted(versions))
print("2.1.0 >= 2.0.1:", SemVer(2, 1, 0) >= SemVer(2, 0, 1))
```

---

## 🚨 Production War Room: Additional RCAs (#23–#25)

### Incident #23: `contextlib.redirect_stdout` Corrupting Logs Across Concurrent Threads
- **Severity**: P2 (Thread A's HTTP logs disappeared into Thread B's capture buffer)
- **Root Cause Analysis**:
  `redirect_stdout` mutates `sys.stdout`, which is a **process-global** attribute—not thread-local!
- **Exact Fix**: Never use `redirect_stdout` in multi-threaded production servers; configure `logging.Logger` handlers explicitly per component.

### Incident #24: `@functools.lru_cache` Breaking Method Garbage Collection in Unit Tests
- **Severity**: P2 (Test suite RSS growing to 4 GB across 3,000 tests)
- **Root Cause Analysis**:
  Tests instantiated fresh `Service` objects in each test case and called a `@lru_cache`-decorated method on them, pinning all 3,000 `Service` instances (and their mock DB fixtures) in the class-level cache until process exit!
- **Exact Fix**: Use `@functools.cached_property`, or call `Service.method.cache_clear()` in a `pytest` fixture teardown.

### Incident #25: `yield from` Hiding Origin of Exception in Deep Pipeline
- **Severity**: P2 (Confusing multi-hop traceback in streaming ETL)
- **Root Cause Analysis**:
  Chaining 6 `yield from` stages without contextual error notes made it unclear which batch/record ID triggered `ValueError`.
- **Exact Fix**: Catch at the record boundary, call `exc.add_note(f"record_id={rec['id']}")` (Python 3.11+ PEP 678), and re-raise.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q49–Q56)

### Q49: Why does `def f(x):` create a new function object every time the enclosing function runs, and is that expensive?
**Answer**: `MAKE_FUNCTION` binds `co_consts` (the pre-compiled `PyCodeObject`) to a fresh `PyFunctionObject` + `func_closure`. It's very fast (~100 ns), **unless** done inside a tight inner loop of 10M iterations—in which case hoist the helper `def` outside the loop!

### Q50: What is `functools.WRAPPER_ASSIGNMENTS`?
**Answer**: It is the tuple of attributes copied by `@functools.wraps`: `('__module__', '__name__', '__qualname__', '__doc__', '__annotations__', '__type_params__')` (3.12+ includes `__type_params__`).

### Q51: How does `itertools.islice(it, start, stop, step)` handle negative indices?
**Answer**: It **forbids** them (`ValueError: Indices for islice() must be None or an integer: 0 <= x <= sys.maxsize`), because an arbitrary iterator has unknown length!

### Q52: What is the difference between `yield x` and `return x` in an `async def` function?
**Answer**: `async def` with `return x` is a **coroutine** (awaited via `await fn()`). `async def` with `yield x` is an **async generator** (iterated via `async for item in fn():`), and `return x` with a value is a `SyntaxError` inside an async generator!

### Q53: How do you compose a list of functions `[f1, f2, f3]` cleanly using `functools.reduce`?
**Answer**: `functools.reduce(lambda val, fn: fn(val), [f1, f2, f3], initial_val)`.

### Q54: Why does `inspect.getcallargs` exist, and why was it superseded by `inspect.signature(fn).bind()`?
**Answer**: `getcallargs` is deprecated in favor of `sig.bind(*args, **kwargs)`, which returns a clean `BoundArguments` object supporting `.apply_defaults()`, `.args`, and `.kwargs` without mutating defaults.

### Q55: What happens when a generator raises `StopIteration` inside a `next()` call vs inside a `for` loop?
**Answer**: `for` loops (via `FOR_ITER` in C) catch `StopIteration` internally and exit cleanly. Calling `next(g)` directly without a default propagates `StopIteration` to the caller (PEP 479: an unhandled `StopIteration` raised *inside* a generator body is converted into `RuntimeError: generator raised StopIteration`!).

### Q56: What is PEP 479 and why was it a critical bugfix for Python generators?
**Answer**: Before Python 3.7, if a helper like `next(inner_gen)` inside a generator accidentally raised `StopIteration`, the outer generator silently treated it as "I'm done!" and terminated early without error! PEP 479 converts any `StopIteration` escaping a generator's body into `RuntimeError` so silent truncation bugs are caught immediately.


---

## 🆕 Deep Dive: Python 3.12+ Generic Function Syntax (PEP 695) & `singledispatchmethod`

Python 3.12 introduced clean, zero-boilerplate generic syntax (`def first[T](...)`) that eliminates manual `TypeVar` declarations and creates a dedicated type-parameter scope (`__type_params__`):

```python
from collections.abc import Sequence
from datetime import datetime
from functools import singledispatchmethod
from typing import Any


def first_or_default[T](items: Sequence[T], default: T) -> T:
    """PEP 695 generic function (Python 3.12+)."""
    return items[0] if items else default


class AuditSerializer:
    """Extensible type-dispatched serializer using @singledispatchmethod."""

    @singledispatchmethod
    def serialize(self, value: Any) -> str:
        return repr(value)

    @serialize.register
    def _(self, value: int) -> str:
        return f"int:{value}"

    @serialize.register
    def _(self, value: datetime) -> str:
        return f"iso:{value.isoformat()}"

    @serialize.register
    def _(self, value: bytes) -> str:
        return f"hex:{value.hex()}"


ser = AuditSerializer()
print(ser.serialize(42), "|", ser.serialize(b"\xde\xad"), "|", first_or_default([], "fallback"))
```

---

## 📈 Deep Dive: Streaming Moving Average & Anomaly Detection (`itertools` + `deque`)

Combining `collections.deque(maxlen=W)` with a running sum computes an $O(1)$-per-sample **streaming moving average** and z-score-free spike detector in $O(W)$ memory across infinite telemetry streams:

```python
from collections import deque
from collections.abc import Iterable, Iterator


def streaming_moving_average(stream: Iterable[float], window: int) -> Iterator[tuple[float, float, bool]]:
    """Yield (value, moving_avg, is_spike) in O(window) memory and O(1) per sample."""
    if window <= 0:
        raise ValueError("window must be positive")
    buf: deque[float] = deque(maxlen=window)
    running_sum = 0.0

    for val in stream:
        if len(buf) == window:
            running_sum -= buf[0]
        buf.append(val)
        running_sum += val
        avg = running_sum / len(buf)
        is_spike = len(buf) == window and val > avg * 1.8
        yield val, round(avg, 3), is_spike


telemetry = [10.0, 11.0, 9.5, 10.5, 10.0, 35.0, 11.0]
for sample, mavg, spike in streaming_moving_average(telemetry, window=4):
    flag = " <-- SPIKE!" if spike else ""
    print(f"val={sample:5.1f} | avg={mavg:6.3f}{flag}")
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q57–Q62)

### Q57: What is `functools.update_wrapper` vs `@functools.wraps`?
**Answer**: `@functools.wraps(fn)` is literally `functools.partial(functools.update_wrapper, wrapped=fn)`—a decorator factory that calls `update_wrapper(wrapper, fn)` to copy metadata and set `wrapper.__wrapped__ = fn`.

### Q58: Why does `def f(x: int = 1):` evaluate `1` at `def` time, whereas `x: int` annotation (with `from __future__ import annotations`) is lazy?
**Answer**: Default values are runtime objects stored in `func_defaults` (`__defaults__`) when `MAKE_FUNCTION` executes. With `from __future__ import annotations`, annotations are stored as string literals in `__annotations__` without evaluating them at `def` time.

### Q59: How do you safely wrap a generator with `try/except` to log errors without swallowing `GeneratorExit`?
**Answer**: Catch `Exception` (never `BaseException`!), because `GeneratorExit` inherits from `BaseException`. Logging and re-raising `Exception` keeps `g.close()` clean.

### Q60: What is `itertools.batched(iterable, n, *, strict=False)` (Python 3.12 / 3.13)?
**Answer**: `itertools.batched` yields fixed-size `tuple` chunks in C. Python 3.13 added `strict=True`, which raises `ValueError` if the final batch has fewer than `n` elements.

### Q61: How does `contextlib.suppress` behave if an exception occurs inside a nested `with` block?
**Answer**: Its `__exit__` returns `True` if `isinstance(exc_val, self._exceptions)` (via `issubclass`), suppressing that exception and resuming execution immediately *after* the `with suppress(...)` block.

### Q62: Why should decorators avoid mutating `args` or `kwargs` in-place before forwarding?
**Answer**: Mutating `kwargs` dict passed by a caller or mutating a `list` element inside `args` can cause subtle side-effects in the caller's scope; always construct a new dict/tuple if transforming arguments.


---

## 🦘 Deep Dive: Trampoline Pattern (Eliminating `RecursionError` in Pure Python)

Because CPython intentionally omits Tail-Call Optimization (TCO), deep recursive algorithms (e.g., 50,000-node linked-list/AST reductions) hit `RecursionError` at depth `1,000`. The **Trampoline Pattern** returns a zero-arg thunk (`lambda`) or generator instead of recursing on the C stack, running in **$O(1)$ call-stack space**:

```python
from collections.abc import Callable
from typing import Any


def trampoline(fn: Callable[..., Any], *args: Any, **kwargs: Any) -> Any:
    """Execute a thunk-returning recursive function in O(1) stack space."""
    result = fn(*args, **kwargs)
    while callable(result):
        result = result()
    return result


def sum_down_trampoline(n: int, acc: int = 0) -> int | Callable[[], Any]:
    if n <= 0:
        return acc
    return lambda: sum_down_trampoline(n - 1, acc + n)


# Runs 50,000 logical steps without touching sys.getrecursionlimit()!
print("Trampoline sum(50_000):", trampoline(sum_down_trampoline, 50_000))
```

---

## 🔍 Deep Dive: `inspect.stack()` Overhead vs `sys._getframe()` in Logging Decorators

`inspect.stack()` inspects **every frame** on the call stack and reads source lines from disk for each frame—costing **milliseconds** per call! In high-throughput logging/tracing decorators, use `sys._getframe(1)` (with a `try/except AttributeError` fallback for non-CPython runtimes) or `co_filename`/`co_firstlineno` directly on `func.__code__`:

```python
import functools
import sys
import timeit
from typing import Any, Callable


def fast_caller_info() -> tuple[str, int]:
    frame = sys._getframe(1)
    return frame.f_code.co_name, frame.f_lineno


def slow_caller_info() -> tuple[str, int]:
    import inspect
    frame_info = inspect.stack()[1]
    return frame_info.function, frame_info.lineno


t_fast = timeit.timeit(fast_caller_info, number=5000)
t_slow = timeit.timeit(slow_caller_info, number=50) * 100  # Scaled to 5000
print(f"sys._getframe(1) (5000x): {t_fast:.4f}s | inspect.stack() est (5000x): {t_slow:.4f}s")
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q63–Q68)

### Q63: How does `@functools.lru_cache` handle keyword arguments order (`f(a=1, b=2)` vs `f(b=2, a=1)`)?
**Answer**: `_lru_cache_wrapper` treats `f(a=1, b=2)` and `f(b=2, a=1)` as **different cache keys** (it builds the key from `args + kwd_mark + sorted_or_raw_kwargs` without normalizing positional vs keyword arguments!). Standardize call style on cached functions to maximize hit rate.

### Q64: What is `itertools.dropwhile(pred, it)` vs `itertools.takewhile(pred, it)`?
**Answer**: `dropwhile` skips elements *only while* `pred(x)` is true, then yields **everything** remaining unconditionally (even if `pred` becomes true again!). `takewhile` yields *while* `pred(x)` is true and stops immediately on the first false item.

### Q65: Why does `def f(*, a):` have `co_argcount == 0` and `co_kwonlyargcount == 1`?
**Answer**: `co_argcount` counts only positional-capable parameters; keyword-only parameters (after `*`) are tracked separately in `co_kwonlyargcount`.

### Q66: What happens if a generator's `yield` expression is used inside a `return` statement (`return (yield x)`)?
**Answer**: `yield x` pauses and yields `x`; when resumed via `.send(val)`, `val` becomes the value returned in `StopIteration(val)`.

### Q67: How do you safely cancel/close an `async` generator on early break?
**Answer**: Wrap iteration in `async with contextlib.aclosing(agen): async for item in agen:` so `await agen.aclose()` runs deterministically even if an exception or `break` exits early.

### Q68: Why can't `functools.partial` be used directly as a class method without `partialmethod`?
**Answer**: `partial` lacks `__get__`, so accessing `obj.my_partial` returns the `partial` object directly without binding `self`. `partialmethod` implements `__get__` to bind `self` as the first argument.


---

## 🌐 Deep Dive: Structured Concurrency (`asyncio.TaskGroup`) & `aiter`/`anext` (Python 3.10–3.12+)

Modern async Python replaces fire-and-forget `asyncio.gather()` with **`asyncio.TaskGroup`** (Python 3.11+), which guarantees **no orphan background tasks**: if any task raises, all sibling tasks are cancelled and awaited before raising an `ExceptionGroup`:

```python
import asyncio
from collections.abc import AsyncIterator


async def stream_events(count: int) -> AsyncIterator[dict[str, int]]:
    for i in range(1, count + 1):
        await asyncio.sleep(0.002)
        yield {"event_id": i}


async def process_task(name: str, delay: float) -> str:
    await asyncio.sleep(delay)
    return f"{name}:done"


async def run_structured_demo() -> None:
    # 1. aiter() / anext() built-ins (Python 3.10+)
    ait = aiter(stream_events(3))
    first = await anext(ait, None)
    print("First async event:", first)
    await ait.aclose()  # Deterministic cleanup of partial async generator

    # 2. Structured concurrency with TaskGroup (Python 3.11+)
    async with asyncio.TaskGroup() as tg:
        t1 = tg.create_task(process_task("fetch_user", 0.01))
        t2 = tg.create_task(process_task("fetch_orders", 0.015))
    print("TaskGroup results:", t1.result(), t2.result())


if __name__ == "__main__":
    asyncio.run(run_structured_demo())
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q69–Q72)

### Q69: Why is `asyncio.TaskGroup` safer than `asyncio.gather(*tasks, return_exceptions=False)`?
**Answer**: If task 1 fails in `asyncio.gather()`, the remaining tasks keep running in the background as **unawaited orphans** (leaking connections/locks!). `TaskGroup` automatically cancels and awaits all sibling tasks before exiting the `async with` block.

### Q70: What is `functools.cached_property` vs `property` + private attribute `_cache`?
**Answer**: `cached_property` automatically writes to `self.__dict__[attr_name]` on first access so subsequent reads hit `__dict__` directly in $O(1)$ without invoking `__get__` again.

### Q71: How do you type-annotate a decorator that adds keyword arguments or wraps a sync function into an async one?
**Answer**: Use `ParamSpec("P")` for the preserved parameter list and `Callable[P, Awaitable[R]]` for the returned coroutine function.

### Q72: What is the difference between `yield` in a generator and `yield` in a `@contextmanager`?
**Answer**: A `@contextmanager` generator **must yield exactly once**: code before `yield` is `__enter__`, the yielded value is bound to `as var`, and code after `yield` (inside `try ... finally`) is `__exit__`.


---

## 🧠 Deep Dive: Custom Memoization Cache with TTL & Per-Key Locking

Standard `@functools.lru_cache` has no TTL expiration and does not prevent cache stampedes across threads. Here is a clean, production-ready `@ttl_cache(ttl_sec=..., maxsize=...)` decorator combining `OrderedDict`, `time.monotonic()`, and per-key locking:

```python
from collections import OrderedDict
import functools
import threading
import time
from typing import Any, Callable, TypeVar

F = TypeVar("F", bound=Callable[..., Any])


def ttl_cache(ttl_sec: float = 30.0, maxsize: int = 256) -> Callable[[F], F]:
    """Thread-safe bounded LRU + TTL cache decorator."""
    lock = threading.RLock()
    store: OrderedDict[tuple[Any, ...], tuple[Any, float]] = OrderedDict()

    def decorator(func: F) -> F:
        @functools.wraps(func)
        def wrapper(*args: Any, **kwargs: Any) -> Any:
            key = (args, tuple(sorted(kwargs.items())))
            now = time.monotonic()
            with lock:
                hit = store.get(key)
                if hit is not None:
                    val, exp = hit
                    if now < exp:
                        store.move_to_end(key)
                        return val
                    del store[key]

            result = func(*args, **kwargs)
            with lock:
                store[key] = (result, time.monotonic() + ttl_sec)
                store.move_to_end(key)
                if len(store) > maxsize:
                    store.popitem(last=False)
            return result

        return wrapper  # type: ignore[return-value]
    return decorator
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q73–Q75)

### Q73: Why does `ttl_cache` above release `lock` before calling `func(*args, **kwargs)`?
**Answer**: Holding a global cache lock during a slow network/DB call would serialize **all** unrelated cache keys behind a single thread! Releasing `lock` around `func(...)` keeps unrelated keys concurrent (and combining with `singleflight` prevents duplicate work for the *same* key).

### Q74: What is `inspect.unwrap(fn)`?
**Answer**: `inspect.unwrap(fn)` follows `__wrapped__` pointers iteratively to return the innermost original function beneath stacked decorators.

### Q75: How do `itertools.product(*iterables, repeat=1)` and `itertools.permutations` scale?
**Answer**: Both yield tuples lazily in $O(1)$ per item in C, avoiding $O(N!)$ or $O(K^M)$ memory spikes—still, always cap inputs or break early because iteration count grows combinatorially.


---

## 📋 Quick-Reference: `functools` & `itertools` Complexity Matrix

| Utility | Time Complexity | Memory Overhead | Primary Production Use Case |
| :--- | :--- | :--- | :--- |
| `functools.lru_cache(maxsize)` | $O(1)$ lookup & evict | $O(\text{maxsize})$ | Bounded pure-function memoization |
| `functools.cached_property` | $O(1)$ after 1st read | Stored in `self.__dict__` | Lazy instance attributes without leaking `self` |
| `functools.singledispatch` | $O(1)$ cached MRO hit | Type-cache dict | Extensible serialization / visitor dispatch |
| `itertools.islice(it, a, b)` | $O(b)$ | $O(1)$ | Streaming pagination / chunking |
| `itertools.groupby(it, key)` | $O(n)$ | $O(1)$ | Grouping **pre-sorted** streams |
| `itertools.chain.from_iterable` | $O(1)$ per yield | $O(1)$ | Flattening nested iterables lazily |
| `itertools.batched(it, n)` | $O(n)$ per batch | $O(\text{batch\_size})$ | Bulk DB inserts / API batch requests |
