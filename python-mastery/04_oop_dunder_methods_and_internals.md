| [⬅️ Module 03: Functions & Generators](03_functions_functional_decorators_generators.md) | [🗺️ Roadmap](00_README_learning_roadmap.md) | [Module 05: Files & System ➡️](05_os_sys_pathlib_file_io_and_csv.md) |
| :--- | :--- | :--- |

# 🏗️ Module 04: OOP, Complete Dunder Methods Catalog, `@dataclass`, MRO, Protocols & CPython Internals

---

## Detailed Plain-English Explanation (Start Here!)

Object-Oriented Programming (OOP) in Python lets you model real-world entities with classes and objects—while keeping syntax clean and letting your custom objects behave just like Python's built-in types.

Here are the key concepts in this module in plain English:

- **Classes, Objects & `self`**: A `class` is a blueprint; an instance is a concrete object built from it. Methods inside a class take `self` as their first parameter so they know *which* specific object's data to read or update.
- **Dunder (Magic) Methods (`__init__`, `__len__`, `__add__`, ...)**: "Dunder" is short for **D**ouble **UNDER**score. You rarely call `__len__()` directly—instead, Python calls it behind the scenes whenever you write `len(my_obj)`, `a + b` (`__add__`), `my_obj[0]` (`__getitem__`), or `with my_obj:` (`__enter__`/`__exit__`).
- **Descriptors (`__get__`, `__set__`)**: A descriptor is a reusable helper object that intercepts attribute access (`obj.price` or `obj.price = -5`) to run validation, lazy loading, or type checks automatically. Python's `@property` is a built-in descriptor.
- **`@dataclass`**: A shortcut decorator that automatically writes `__init__`, readable printing (`__repr__`), and equality (`__eq__`) for classes whose main job is holding data.
- **C3 MRO (Method Resolution Order)**: When a class inherits from multiple parent classes, **C3 MRO** is Python's predictable, conflict-free search order for deciding which parent's method runs first (`ClassName.mro()`).
- **`ABC` vs `Protocol` (Duck Typing)**: An Abstract Base Class (`abc.ABC`) enforces a contract through explicit inheritance. A `typing.Protocol` checks **behavior** instead (*"if it has a `.save()` method, it works"*), even if the class never inherited from the protocol.
- **GIL (Global Interpreter Lock)**: In standard Python (CPython), a single lock allows only **one thread** to run Python bytecode at a time. That's why Python uses `threading` / `asyncio` for I/O waiting (network/files) and `multiprocessing` for heavy multi-core CPU work.

> **Need more plain-English definitions?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for deeper plain-English breakdowns of the GIL, refcounting, and concurrency.

---

## For Java Developers

If you're coming from Java classes, `interface`s, `record`s, `Object.equals/hashCode`, and JVM threads, the table below maps each Java OOP feature to its Pythonic equivalent.

## 1. Java OOP vs. Python OOP Paradigm Shift

| Concept | Java | Python |
| :--- | :--- | :--- |
| **Instance Reference** | Implicit `this` | Explicit `self` (first parameter of instance methods; just a convention, not a keyword). |
| **Access Modifiers** | `public`, `protected`, `private` (enforced by compiler). | **Everything is public!** `_name` = "protected/internal" convention; `__name` = **name-mangled** to `_ClassName__name` (prevents accidental subclass collisions, not true security). |
| **Getters / Setters** | `getX()` / `setX()` boilerplate. | Direct attribute access `obj.x`; add `@property` later *without* breaking callers! |
| **Static / Factory Methods** | `static` methods. | `@classmethod` (receives `cls`—supports inheritance!) vs `@staticmethod` (plain function namespaced on class). |
| **Data Classes** | `record User(String name, int age) {}` | `@dataclass(frozen=True, slots=True)` |
| **Interfaces** | `interface Flyable` (nominal: must `implements`). | `abc.ABC` (nominal) vs `typing.Protocol` (structural / duck typing). |
| **Multiple Inheritance** | Classes: single; Interfaces: multiple. | Full multiple inheritance resolved by **C3 MRO**. |
| **Operator Overloading** | Not supported. | **Dunder methods** (`__add__`, `__getitem__`, `__matmul__`, etc.). |

### 1.1 `@property`, `@classmethod`, `@staticmethod` & Name Mangling

```python
class BankAccount:
    bank_name = "PyBank"  # Class attribute (shared across all instances)

    def __init__(self, owner: str, balance: float = 0.0) -> None:
        self.owner = owner
        self._balance = balance       # Convention: internal/protected
        self.__audit_pin = 1234       # Name-mangled -> _BankAccount__audit_pin

    @property
    def balance(self) -> float:
        """Getter: accessed as `acct.balance` (no parentheses!)."""
        return self._balance

    @balance.setter
    def balance(self, value: float) -> None:
        """Setter: triggered by `acct.balance = 500`."""
        if value < 0:
            raise ValueError("Balance cannot be negative")
        self._balance = value

    @classmethod
    def from_cents(cls, owner: str, cents: int) -> "BankAccount":
        """Factory method: receives `cls`, so subclasses return subclass instances!"""
        return cls(owner, cents / 100.0)

    @staticmethod
    def is_valid_iban(iban: str) -> bool:
        """Utility function namespaced on class (receives neither self nor cls)."""
        return len(iban) >= 15 and iban[:2].isalpha()


acct = BankAccount.from_cents("Vikki", 25000)
acct.balance = 300.0
print(acct.owner, acct.balance, BankAccount.is_valid_iban("DE89370400440532013000"))
```

---

## 2. Complete Dunder (Magic) Methods Catalog

"Dunder" = **D**ouble **UNDER**score (`__method__`). You rarely call dunders directly—Python's syntax (`len(x)`, `x + y`, `with x:`, `x[0]`) dispatches to them automatically.

### 2.1 Object Lifecycle: `__new__`, `__init__`, `__del__`

| Dunder | Signature & I/O | Role | Java Equivalent |
| :--- | :--- | :--- | :--- |
| `__new__` | `(cls, *args, **kwargs) -> instance` | **Allocates & returns** the new object (static method!). Used for Singletons or subclassing immutables (`str`, `tuple`, `int`). | `new` operator + constructor allocation |
| `__init__` | `(self, *args, **kwargs) -> None` | **Initializes** the already-allocated `self`. Must return `None` (`TypeError` otherwise!). | Constructor body |
| `__del__` | `(self) -> None` | Finalizer called when **refcount hits 0** (or GC collects cycle). | `Cleaner` / deprecated `finalize()` |

#### Edge Cases
* `__del__` is **not** guaranteed to run at interpreter shutdown or in reference cycles if exceptions occur inside it—always use `with` (`__enter__`/`__exit__`) for deterministic cleanup!

```python
# Runnable Example: __new__ for Singleton pattern
class MetricsRegistry:
    _instance: "MetricsRegistry | None" = None

    def __new__(cls) -> "MetricsRegistry":
        if cls._instance is None:
            cls._instance = super().__new__(cls)
        return cls._instance

    def __init__(self) -> None:
        # Careful: __init__ runs EVERY time MetricsRegistry() is called!
        if not hasattr(self, "counters"):
            self.counters: dict[str, int] = {}


r1 = MetricsRegistry()
r2 = MetricsRegistry()
print(f"Same singleton instance? {r1 is r2}")  # True
```

---

### 2.2 String Representation: `__repr__`, `__str__`, `__format__`

| Dunder | Triggered By | Target Audience | Rule of Thumb |
| :--- | :--- | :--- | :--- |
| `__repr__(self) -> str` | `repr(x)`, `{x!r}`, REPL, debugger, containers (`[x]`) | **Developers** | Unambiguous; ideally valid Python like `Point(x=1, y=2)`. |
| `__str__(self) -> str` | `str(x)`, `print(x)`, `f"{x}"` | **End Users** | Readable; falls back to `__repr__` if `__str__` is not defined! |
| `__format__(self, spec: str) -> str` | `f"{x:spec}"`, `format(x, spec)` | Formatted output | Custom format mini-language (e.g., `f"{money:USD}"`). |

---

### 2.3 Equality, Hashing & Ordering: `__eq__`, `__hash__`, `__lt__`–`__ge__`

* **`__eq__(self, other) -> bool | NotImplemented`**: Value equality (`==`). Return `NotImplemented` (not `False`!) when `other` is an incompatible type so Python can try `other.__eq__(self)`.
* **`__hash__(self) -> int`**: Must satisfy the **Hash Invariant** (same as Java `hashCode()`): if `a == b`, then `hash(a) == hash(b)`.
  * **CRITICAL PYTHON RULE**: If you define `__eq__` on a class **without** defining `__hash__`, Python automatically sets **`__hash__ = None`**, making instances **unhashable** (cannot be put in `set` or used as `dict` keys)!
* **Ordering (`__lt__`, `__le__`, `__gt__`, `__ge__`)**: Use `@functools.total_ordering`—define `__eq__` and just one of `__lt__`/`__gt__`, and it auto-generates the rest!

```python
from functools import total_ordering


@total_ordering
class SemVer:
    def __init__(self, major: int, minor: int, patch: int) -> None:
        self.version = (major, minor, patch)

    def __repr__(self) -> str:
        return f"SemVer{self.version}"

    def __eq__(self, other: object) -> bool:
        if not isinstance(other, SemVer):
            return NotImplemented
        return self.version == other.version

    def __lt__(self, other: object) -> bool:
        if not isinstance(other, SemVer):
            return NotImplemented
        return self.version < other.version

    def __hash__(self) -> int:
        # Must define __hash__ explicitly because __eq__ was overridden!
        return hash(self.version)


v1, v2 = SemVer(1, 2, 0), SemVer(1, 10, 0)
print(v1 < v2, v2 >= v1, len({v1, SemVer(1, 2, 0)}))  # True True 1
```

---

### 2.4 Container, Sequence, Iteration & Callable Protocols

| Dunder | Syntax / Built-in Trigger | Return Type / Behavior |
| :--- | :--- | :--- |
| `__len__(self)` | `len(obj)` (and `bool(obj)` fallback!) | Non-negative `int` |
| `__bool__(self)` | `bool(obj)`, `if obj:` | `bool` (takes precedence over `__len__`) |
| `__getitem__(self, key)` | `obj[i]` or `obj[1:4:2]` | Must handle **both `int` and `slice`**! Raises `IndexError`/`KeyError`. |
| `__setitem__(self, key, val)` | `obj[i] = val` | `None` |
| `__delitem__(self, key)` | `del obj[i]` | `None` |
| `__contains__(self, item)` | `item in obj` | `bool` |
| `__iter__(self)` | `iter(obj)`, `for x in obj:` | Returns an **Iterator** |
| `__next__(self)` | `next(it)` | Returns next item or raises `StopIteration` |
| `__call__(self, *args, **kw)` | `obj(a, b)` | Makes any instance **callable** like a function (Java `@FunctionalInterface`)! |

---

### 2.5 Arithmetic & Matrix Operators: `__add__`, `__radd__`, `__iadd__`, `__mul__`, `__matmul__`

* **`__add__(self, other)`**: `a + b`
* **`__radd__(self, other)`**: Reflected addition (`other + self`)—called when `other.__add__(self)` returns `NotImplemented` (e.g., `2 + Vector(1, 3)`!).
* **`__iadd__(self, other)`**: In-place `a += b` (must return `self` for mutable objects).
* **`__matmul__(self, other)`**: Matrix multiplication `A @ B` (PEP 465—heavily used in NumPy & PyTorch!).

```python
# Runnable Example: Vector with __getitem__ (index + slice), __len__, __add__, __matmul__, __call__
class Vector:
    def __init__(self, *coords: float) -> None:
        self._coords = list(coords)

    def __repr__(self) -> str:
        return f"Vector({', '.join(map(str, self._coords))})"

    def __len__(self) -> int:
        return len(self._coords)

    def __getitem__(self, index: int | slice):
        # Support both v[0] and v[1:3]
        if isinstance(index, slice):
            return Vector(*self._coords[index])
        return self._coords[index]

    def __add__(self, other: "Vector") -> "Vector":
        if not isinstance(other, Vector) or len(self) != len(other):
            return NotImplemented
        return Vector(*(a + b for a, b in zip(self._coords, other._coords)))

    def __matmul__(self, other: "Vector") -> float:
        """Dot product via `@` operator."""
        if not isinstance(other, Vector) or len(self) != len(other):
            return NotImplemented
        return sum(a * b for a, b in zip(self._coords, other._coords))

    def __call__(self, scale: float) -> "Vector":
        """Calling vector as a function scales it."""
        return Vector(*(x * scale for x in self._coords))


v1 = Vector(1, 2, 3)
v2 = Vector(4, 5, 6)
print(f"v1 + v2 = {v1 + v2}")
print(f"v1 @ v2 (dot) = {v1 @ v2}")  # 1*4 + 2*5 + 3*6 = 32
print(f"v1[1:] = {v1[1:]}, scaled = {v1(10)}")
```

---

### 2.6 Context Managers: `__enter__` & `__exit__`

* `__enter__(self) -> resource`: Runs on `with obj as r:`.
* `__exit__(self, exc_type, exc_val, exc_tb) -> bool | None`: Always runs on exit. If an exception occurred inside the `with` block, returning **`True` suppresses the exception**; returning `False`/`None` propagates it!

---

### 2.7 Attribute Interception, Descriptors, `__slots__` & Metaclasses

#### Attribute Access Dunders
* **`__getattr__(self, name)`**: Fallback called **ONLY** when normal lookup (`__dict__` + class + MRO) fails (`AttributeError`). Safe & fast!
* **`__getattribute__(self, name)`**: Intercepts **EVERY** attribute access (`self.x`, `self.method`, even `self.__dict__`!). **Recursion trap**: inside `__getattribute__`, always access attributes via `super().__getattribute__(name)`!
* **`__setattr__(self, name, value)`**: Intercepts every attribute assignment (`self.x = 1`). Use `super().__setattr__(name, value)` to avoid infinite recursion!

#### Descriptors (`__get__`, `__set__`, `__delete__`, `__set_name__`)
A **Descriptor** is any class defining `__get__`, `__set__`, or `__delete__`. Descriptors are the secret engine behind `@property`, `@classmethod`, `@staticmethod`, and ORM fields (SQLAlchemy, Django)!
* **Data Descriptor** (defines `__get__` AND `__set__`/`__delete__`): Takes precedence over instance `__dict__`.
* **Non-Data Descriptor** (defines only `__get__`): Instance `__dict__` takes precedence.

```python
# Runnable Example: Reusable Validated Descriptor (how ORMs & Pydantic-like validators work)
class PositiveNumber:
    def __set_name__(self, owner: type, name: str) -> None:
        self.private_name = f"_{name}"

    def __get__(self, instance, owner: type):
        if instance is None:
            return self  # Accessed on class, e.g. Order.price
        return getattr(instance, self.private_name)

    def __set__(self, instance, value: float) -> None:
        if not isinstance(value, (int, float)) or value <= 0:
            raise ValueError(f"{self.private_name[1:]} must be > 0, got {value!r}")
        setattr(instance, self.private_name, float(value))


class Order:
    price = PositiveNumber()
    quantity = PositiveNumber()

    def __init__(self, price: float, quantity: int) -> None:
        self.price = price        # Triggers PositiveNumber.__set__
        self.quantity = quantity  # Triggers PositiveNumber.__set__


order = Order(19.99, 3)
print(order.price, order.quantity)
```

#### `__slots__` — Eliminating Per-Instance `__dict__`
By default, every Python instance stores its attributes in a per-instance `dict` (`obj.__dict__`), which costs ~100–200+ bytes per object. Defining `__slots__ = ("x", "y")` replaces `__dict__` with a compact C struct-like fixed array—cutting memory by **40–60%** for millions of objects and speeding up attribute access, while preventing accidental typo attributes (`obj.z = 1` $\to$ `AttributeError`).

#### Metaclasses & `__init_subclass__`
* **Metaclass**: A class whose instances are **classes** (`type` is the default metaclass: `type("User", (), {"role": "guest"})`). Used for auto-registration, framework DSLs, and enforcing class-level contracts at definition time.
* **`__init_subclass__(cls, **kwargs)`** (Python 3.6+): Covers 90% of metaclass use cases (like plugin registries) without metaclass complexity!

---

## 3. `@dataclass` (Java `record` on Steroids)

* **Description**: Auto-generates `__init__`, `__repr__`, `__eq__`, and optionally `__hash__`, ordering (`order=True`), immutability (`frozen=True`), `__slots__` (`slots=True`), and keyword-only args (`kw_only=True`).
* **Edge Case**: Never put mutable defaults like `tags: list[str] = []` on a dataclass (Python raises `ValueError: mutable default`!). Always use `field(default_factory=list)`.

```python
from dataclasses import dataclass, field


@dataclass(frozen=True, slots=True, order=True)
class ServiceNode:
    priority: int
    host: str
    tags: tuple[str, ...] = field(default=(), compare=False)

    def __post_init__(self) -> None:
        # Validation hook; for frozen=True, use object.__setattr__ if mutating
        if self.priority < 0:
            raise ValueError("priority must be >= 0")


n1 = ServiceNode(1, "api-1", ("prod",))
n2 = ServiceNode(2, "api-2")
print(n1 < n2, hash(n1), n1)  # True, hashable, clean repr
```

---

## 4. Inheritance, C3 MRO, `ABC` vs. `Protocol`

### 4.1 C3 Linearization (Method Resolution Order) & Cooperative `super()`
When a class inherits from multiple parents (`class D(B, C):`), Python computes a deterministic linear search order using the **C3 Linearization algorithm** (inspectable via `D.mro()` or `D.__mro__`).
* **Two Guarantees**: Children always precede parents, and left-to-right base declaration order is preserved.
* **`super()` does NOT mean "call my parent"!** It means **"call the next class in `self`'s MRO"**—which makes cooperative diamond inheritance work without calling the shared base `A.__init__` twice!

```python
class A:
    def ping(self) -> list[str]:
        return ["A"]

class B(A):
    def ping(self) -> list[str]:
        return ["B"] + super().ping()

class C(A):
    def ping(self) -> list[str]:
        return ["C"] + super().ping()

class D(B, C):
    def ping(self) -> list[str]:
        return ["D"] + super().ping()


print("MRO:", [cls.__name__ for cls in D.mro()])  # ['D', 'B', 'C', 'A', 'object']
print("Call:", D().ping())                         # ['D', 'B', 'C', 'A'] (A called ONCE!)
```

### 4.2 `abc.ABC` (Nominal) vs. `typing.Protocol` (Structural / Duck Typing)

| Feature | `abc.ABC` + `@abstractmethod` | `typing.Protocol` (PEP 544) |
| :--- | :--- | :--- |
| **Typing Style** | **Nominal**: Subclass *must* explicitly inherit `class MyRepo(RepoABC):`. | **Structural**: Any class with matching methods satisfies the protocol—**no inheritance needed**! |
| **Java Analogy** | `abstract class` / `interface` (`implements`). | Go `interface` (duck typing checked statically by `mypy`/`pyright`). |
| **Runtime Check** | `isinstance(obj, RepoABC)` works out of the box; instantiation fails if abstract methods aren't implemented. | Decorate with `@runtime_checkable` to allow `isinstance(obj, RepoProtocol)`. |

```python
from abc import ABC, abstractmethod
from typing import Protocol, runtime_checkable


class PaymentGatewayABC(ABC):
    @abstractmethod
    def charge(self, amount_cents: int) -> str: ...


@runtime_checkable
class Notifier(Protocol):
    def send(self, message: str) -> None: ...


class SlackNotifier:  # Notice: does NOT inherit from Notifier!
    def send(self, message: str) -> None:
        print(f"[Slack] {message}")


def alert_ops(notifier: Notifier, msg: str) -> None:
    assert isinstance(notifier, Notifier)  # Works because of @runtime_checkable
    notifier.send(msg)


alert_ops(SlackNotifier(), "Deployment succeeded!")
```

---

## 5. EAFP vs. LBYL Idiom

* **LBYL (Look Before You Leap)** — Java style: check preconditions first (`if key in d: val = d[key]`).
  * **Drawback**: Double lookup, and **TOCTOU race conditions** in concurrent/file code (`if os.path.exists(p): open(p)` can fail if another process deletes `p` between the two lines!).
* **EAFP (Easier to Ask for Forgiveness than Permission)** — Pythonic style: just try the operation inside `try/except` (`try: return d[key] except KeyError: ...`).
  * Faster in Python when the happy path dominates (`try` has zero cost in Python 3.11+!) and eliminates TOCTOU races.

---

## 6. CPython Internals: Memory, GIL, `threading` vs. `multiprocessing` vs. `asyncio`

### 6.1 Memory Management: Refcounting + Cyclic GC
1. **Reference Counting (Primary)**: Every `PyObject` has `ob_refcnt`. When it hits `0`, memory is freed **immediately and deterministically** (no stop-the-world pause!).
2. **Generational Cyclic Garbage Collector (`gc` module)**: Refcounting alone cannot free reference cycles (`a.next = b; b.next = a`). CPython's cyclic GC runs periodically across 3 generations (0, 1, 2) to detect and break unreachable cycles.

### 6.2 The GIL (Global Interpreter Lock)
* **What it is**: A mutex in CPython protecting access to Python objects, preventing multiple native OS threads from executing Python bytecode simultaneously in one process.
* **When it IS released**: Blocking I/O (sockets, files, `time.sleep`), and C extensions that explicitly release it (NumPy, PyTorch, `hashlib`, `zlib`).
* **Python 3.13+ Note**: Experimental free-threaded builds (`python3.13t` / PEP 703) allow disabling the GIL, though standard CPython 3.12 still uses it.

### 6.3 Choosing the Right Concurrency Model

| Workload Type | Best Tool | Why? | Java Equivalent |
| :--- | :--- | :--- | :--- |
| **High-concurrency I/O** (10k+ HTTP/DB calls) | **`asyncio`** (`async`/`await`) | Single-threaded cooperative event loop; tiny memory per task (~KB). | Netty / WebFlux / Virtual Threads |
| **Blocking I/O** (legacy sync libs, file I/O) | **`threading`** (`ThreadPoolExecutor`) | GIL is released during blocking I/O syscalls. | `Executors.newFixedThreadPool` |
| **CPU-bound** (parsing, heavy math, compression) | **`multiprocessing`** (`ProcessPoolExecutor`) | Separate OS processes, each with its own Python interpreter & GIL! | ForkJoinPool / multi-process |

---

## 7. Final Real-Time Project: In-Memory ORM, QuerySet & Async Task Runner

Let's combine **everything** from Module 04 (`__init_subclass__` auto-registry, Descriptors `__get__`/`__set__`/`__set_name__`, `@dataclass(frozen=True, slots=True)`, Dunder-powered `QuerySet` with `__getitem__` slicing/`__iter__`/`__len__`/`__and__`, `Protocol`, EAFP, and `asyncio` concurrent execution).

### How It Works
1. **Validated Descriptors (`Field`, `PositiveInt`)**: Enforce schema constraints automatically on attribute assignment.
2. **`Model` Base Class with `__init_subclass__`**: Automatically registers every subclass into a central `MODEL_REGISTRY` without needing a complex metaclass.
3. **`QuerySet` Container**: Implements `__len__`, `__iter__`, `__getitem__` (supporting both index and slice!), and `__and__` (`&`) for composable queries.
4. **`StorageBackend` `Protocol` + `asyncio` Runner**: Decouples storage via duck typing and persists/queries records asynchronously.

```python
"""
Module 04 Capstone: In-Memory ORM, Dunder QuerySet & Async Task Runner
Demonstrates: Descriptors, __init_subclass__, @dataclass(frozen=True, slots=True),
Dunder container/operator methods, Protocol, EAFP, and asyncio.
"""
import asyncio
from dataclasses import dataclass
from typing import Any, Iterator, Protocol, runtime_checkable


# 1. Validated Descriptor
class PositiveInt:
    def __set_name__(self, owner: type, name: str) -> None:
        self.attr = f"_{name}"

    def __get__(self, instance: object, owner: type) -> Any:
        if instance is None:
            return self
        return getattr(instance, self.attr)

    def __set__(self, instance: object, value: int) -> None:
        if not isinstance(value, int) or isinstance(value, bool) or value <= 0:
            raise ValueError(f"{self.attr[1:]} must be a positive int, got {value!r}")
        setattr(instance, self.attr, value)


# 2. Auto-registering Base Model via __init_subclass__
MODEL_REGISTRY: dict[str, type["Model"]] = {}


class Model:
    def __init_subclass__(cls, **kwargs: Any) -> None:
        super().__init_subclass__(**kwargs)
        MODEL_REGISTRY[cls.__name__] = cls


class Job(Model):
    __slots__ = ("name", "_retries", "_priority")
    retries = PositiveInt()
    priority = PositiveInt()

    def __init__(self, name: str, retries: int = 3, priority: int = 1) -> None:
        self.name = name
        self.retries = retries
        self.priority = priority

    def __repr__(self) -> str:
        return f"Job(name={self.name!r}, retries={self.retries}, priority={self.priority})"


# 3. Dunder-powered QuerySet (supports len, iter, index, slice, &)
class QuerySet:
    def __init__(self, items: list[Model]) -> None:
        self._items = items

    def __len__(self) -> int:
        return len(self._items)

    def __iter__(self) -> Iterator[Model]:
        return iter(self._items)

    def __getitem__(self, idx: int | slice):
        if isinstance(idx, slice):
            return QuerySet(self._items[idx])
        return self._items[idx]

    def __and__(self, other: "QuerySet") -> "QuerySet":
        other_set = set(other._items)
        return QuerySet([x for x in self._items if x in other_set])

    def filter(self, **criteria: Any) -> "QuerySet":
        # EAFP attribute matching
        matched = []
        for item in self._items:
            try:
                if all(getattr(item, k) == v for k, v in criteria.items()):
                    matched.append(item)
            except AttributeError:
                continue
        return QuerySet(matched)

    def __repr__(self) -> str:
        return f"QuerySet({self._items!r})"


# 4. Structural Storage Protocol + Frozen DTO
@dataclass(frozen=True, slots=True)
class JobResult:
    job_name: str
    status: str


@runtime_checkable
class AsyncStore(Protocol):
    async def save(self, record: Model) -> None: ...
    def all(self) -> QuerySet: ...


class InMemoryAsyncStore:  # Satisfies AsyncStore structurally!
    def __init__(self) -> None:
        self._records: list[Model] = []

    async def save(self, record: Model) -> None:
        await asyncio.sleep(0.01)  # Simulated async I/O
        self._records.append(record)

    def all(self) -> QuerySet:
        return QuerySet(list(self._records))


async def execute_job(job: Job) -> JobResult:
    await asyncio.sleep(0.02 * job.priority)
    return JobResult(job_name=job.name, status="COMPLETED")


async def main() -> None:
    store: AsyncStore = InMemoryAsyncStore()
    assert isinstance(store, AsyncStore)

    jobs = [
        Job("index-docs", retries=2, priority=1),
        Job("train-embed", retries=5, priority=2),
        Job("sync-billing", retries=2, priority=3),
    ]
    await asyncio.gather(*(store.save(j) for j in jobs))

    print(f"Registered models: {list(MODEL_REGISTRY.keys())}")
    qs = store.all()
    high_retry = qs.filter(retries=2)
    print(f"Filtered (retries=2): {high_retry}")
    print(f"First item sliced: {high_retry[:1]}")

    results = await asyncio.gather(*(execute_job(j) for j in jobs))
    print(f"Async Execution Results: {results}")


if __name__ == "__main__":
    asyncio.run(main())

```

---

## 🔬 Low-Level CPython Internals: `PyTypeObject`, C3 MRO, Descriptors, Metaclasses & GC

Python's object model is unified under `type` and `object`. Every class is a `PyTypeObject` struct (`Objects/typeobject.c`), and every attribute lookup, method binding, and class creation follows deterministic C-level rules.

### 1. `PyTypeObject`, `__dict__` vs `__slots__`, & PEP 412 Key-Sharing

By default, every Python instance carries a pointer to a per-instance `PyDictObject` (`__dict__`), allowing dynamic attributes at runtime (`obj.extra = 1`).
- **Memory Cost of `__dict__`**: Even with PEP 412 key-sharing dicts, an instance with 3 attributes typically consumes **104–152+ bytes** (object header + `dk_values` pointer + dict overhead).
- **How `__slots__ = ("x", "y")` Works in C (`PyMemberDef`)**:
  Defining `__slots__` tells CPython to set `tp_dictoffset = 0` (no `__dict__`!) and instead append fixed-offset `PyObject*` pointers directly onto the end of the instance's C struct (`PyMemberDef` descriptors with `T_OBJECT_EX`), cutting per-instance RAM by **40–60%** and making attribute access a direct pointer offset (`*(PyObject**)((char*)self + offset)`)!
- **Gotcha**: If a subclass omits `__slots__ = ()`, CPython **re-adds** `__dict__` to the subclass!

```python
import sys

class PointDict:
    def __init__(self, x: float, y: float) -> None:
        self.x = x
        self.y = y

class PointSlots:
    __slots__ = ("x", "y")
    def __init__(self, x: float, y: float) -> None:
        self.x = x
        self.y = y

p_dict = PointDict(1.0, 2.0)
p_slots = PointSlots(1.0, 2.0)
print("PointDict  size:", sys.getsizeof(p_dict) + sys.getsizeof(p_dict.__dict__))  # ~152+ bytes
print("PointSlots size:", sys.getsizeof(p_slots))                                 # ~48 bytes!
```

---

### 2. C3 MRO Linearization: Step-by-Step Algorithm

When a class uses multiple inheritance `class C(B1, B2, ..., Bn):`, Python computes its Method Resolution Order (`C.__mro__`) using the **C3 Linearization** algorithm (`mro_implementation` in `Objects/typeobject.c`), guaranteeing **monotonicity** and **local precedence order**:

**Formula**:
$$L[C(B_1, \dots, B_n)] = [C] + \text{merge}(L[B_1], \dots, L[B_n], [B_1, \dots, B_n])$$

**`merge(...)` Algorithm**:
1. Inspect the **head** (first element) of the first non-empty list.
2. Is that head **absent from the tail** (all elements except index 0) of *every* other list?
   - **Yes (Good Head)**: Append it to the output, remove it from all lists where it appears, and restart from list 1.
   - **No**: Reject it and try the head of the next list.
3. If no good head exists while lists remain non-empty $\implies$ raise `TypeError: Cannot create a consistent method resolution order (MRO)`.

**Concrete Trace**:
```python
class A: pass
class B(A): pass
class C(A): pass
class D(B, C): pass
```
- $L[A] = [A, \text{object}]$
- $L[B] = [B, A, \text{object}]$
- $L[C] = [C, A, \text{object}]$
- $L[D] = [D] + \text{merge}([B, A, \text{object}], [C, A, \text{object}], [B, C])$
  1. Head `B` is not in any tail $\to$ pick **`B`**: $\text{merge}([A, \text{object}], [C, A, \text{object}], [C])$
  2. Head `A` IS in the tail of `[C, A, object]`! Skip `A`, check next list head `C`: `C` is not in any tail $\to$ pick **`C`**: $\text{merge}([A, \text{object}], [A, \text{object}])$
  3. Head `A` is not in any tail $\to$ pick **`A`**, then **`object`**.
- Result: `D.__mro__ == (D, B, C, A, object)`!

---

### 3. Descriptor Lookup Precedence (`object.__getattribute__`)

Every attribute access `obj.attr` invokes `type(obj).__getattribute__(obj, "attr")` (`_PyObject_GenericGetAttrWithDict` in `Objects/object.c`). The exact precedence order is:

1. **Data Descriptors on `type(obj)` MRO**: Any class attribute in `type(obj).__mro__` defining **both `__get__` and (`__set__` or `__delete__`)** (e.g., `@property`, `__slots__` member descriptors). **Wins even over `obj.__dict__`!**
2. **Instance Dictionary (`obj.__dict__["attr"]`)**: Direct lookup in the instance's own dict.
3. **Non-Data Descriptors on `type(obj)` MRO**: Class attributes defining **only `__get__`** (e.g., regular Python `function`s, `@staticmethod`, `@classmethod`, `@functools.cached_property`). *Can be shadowed by `obj.__dict__["attr"]`!*
4. **Plain Class Attributes on `type(obj)` MRO**: Class constants/variables without `__get__`.
5. **`__getattr__(self, "attr")` Fallback**: Called **only** if steps 1–4 all fail (`AttributeError`).

```python
class DataDesc:
    def __get__(self, inst, owner): return "from DataDesc"
    def __set__(self, inst, val): pass

class NonDataDesc:
    def __get__(self, inst, owner): return "from NonDataDesc"

class Demo:
    data = DataDesc()
    nondata = NonDataDesc()

d = Demo()
d.__dict__["data"] = "from instance __dict__"
d.__dict__["nondata"] = "from instance __dict__"

print("d.data:   ", d.data)     # 'from DataDesc' (Data descriptor beats __dict__!)
print("d.nondata:", d.nondata)  # 'from instance __dict__' (__dict__ beats Non-data descriptor!)
```

> [!TIP]
> Notice why `@functools.cached_property` is a **non-data** descriptor (it defines only `__get__`, no `__set__`), whereas `@property` is a **data** descriptor! Because `cached_property` has no `__set__`, writing `self.__dict__[name] = value` lets subsequent `self.attr` lookups hit `self.__dict__` directly at step 2—bypassing `__get__` completely!

---

### 4. Metaclass Lifecycle: `__prepare__` $\to$ `__new__` $\to$ `__init__` $\to$ `__call__`

When Python executes `class Service(Base, metaclass=Meta, flag=True): ...`:
1. **`Meta.__prepare__(name, bases, **kwargs)`**: Runs **before** the class body executes. Returns the namespace mapping (usually `dict`, or a custom `OrderedDict`/tracking dict to catch duplicate definitions!).
2. **Class Body Execution**: Python executes the class body statements using that namespace mapping as `locals()`.
3. **`Meta.__new__(mcs, name, bases, namespace, **kwargs)`**: Allocates the new `PyTypeObject` (`super().__new__(mcs, name, bases, namespace)`).
4. **`Meta.__init__(cls, name, bases, namespace, **kwargs)`**: Initializes the already-created class object `cls`. (Note: `__init_subclass__` on `Base` is called inside `type.__new__` before `Meta.__init__`!).
5. **Instantiation `Service(arg)` $\to$ `Meta.__call__(cls, *args, **kwargs)`**:
   `type.__call__` runs:
   ```python
   obj = cls.__new__(cls, *args, **kwargs)
   if isinstance(obj, cls):
       cls.__init__(obj, *args, **kwargs)
   return obj
   ```
   *(If `__new__` returns an instance of a **different** class, `__init__` is NOT called!)*

---

### 5. `dis` Bytecode for Attribute Access & Method Calls (Python 3.12+)

In Python 3.12+, `obj.method(x)` no longer allocates a bound-method `PyMethodObject` on every call!
- `LOAD_ATTR` with bit 0 of `oparg` set (`LOAD_ATTR_METHOD`) pushes `(unbound_func, self)` directly onto the stack (or `NULL, callable` for non-methods).
- `CALL` executes `unbound_func(self, x)` directly without creating a temporary `types.MethodType` wrapper!
- PEP 659 specializes `LOAD_ATTR` $\to$ `LOAD_ATTR_INSTANCE_VALUE` (direct `dk_values[idx]` offset) or `LOAD_ATTR_SLOT` (direct `PyMemberDef` offset).

---

### 6. Cyclic Garbage Collector (`PyGC_Head`) & `__del__` Finalizer Resurrection

Reference counting (`ob_refcnt`) frees 99% of objects immediately when `ob_refcnt == 0`, **except reference cycles** (`a.other = b; b.other = a`).
- Container types (`list`, `dict`, `tuple`, user classes) prepend a **`PyGC_Head`** (16 bytes) before `PyObject` and are tracked in **3 generations** (`gc.get_threshold()` defaults to `(700, 10, 10)`).
- **PEP 442 Safe Finalization**: Since Python 3.4, objects in a reference cycle with `__del__` are **no longer** stuck in `gc.garbage`! Python runs `__del__` on each object in the cycle, and if `__del__` does not resurrect the object (e.g., by saving `self` into a global list), the cycle is broken and freed.

---

### 7. GIL & Python 3.13/3.14 `--disable-gil` Type Safety (`Py_TPFLAGS_IMMUTABLETYPE`)

In free-threaded Python 3.13t/3.14t:
- Built-in types (`int`, `str`, `list`, `dict`) are marked `Py_TPFLAGS_IMMUTABLETYPE` so threads cannot monkey-patch `int.foo = 1` at runtime.
- Inline `LOAD_ATTR` specialization caches use **per-type version tags** and thread-safe QSBR (Quiescent State-Based Reclamation) / stop-the-world synchronization when a user class's `__dict__` is mutated concurrently.

---

## 🚨 Production War Room: Edge-Case Labs & Real-World RCAs

### Incident #1: `super()` Skipped Method in Multiple Inheritance (Missing `super().__init__`)
- **Severity**: P1 (Database connection pool never initialized in `AuditedService`)
- **Symptoms**: `class AuditedService(AuditMixin, DBService):` raised `AttributeError: 'AuditedService' object has no attribute 'pool'` even though `DBService.__init__` sets `self.pool`.
- **Root Cause Analysis**:
  `AuditMixin.__init__` did **not** call `super().__init__(*args, **kwargs)`. Because MRO is `(AuditedService, AuditMixin, DBService, object)`, `AuditMixin.__init__` stopped the cooperative `super()` chain before reaching `DBService.__init__`!
- **Exact Fix**: Every mixin in a cooperative multiple-inheritance hierarchy must accept `*args, **kwargs` and forward `super().__init__(*args, **kwargs)`.

---

### Incident #2: `TypeError: Cannot create a consistent method resolution order (MRO)` at Import Time
- **Severity**: P1 (Service failed to boot after refactoring base classes)
- **Symptoms**: `class C(A, B): pass` crashed on startup with `TypeError: Cannot create a consistent method resolution order (MRO) for bases A, B`.
- **Root Cause Analysis**:
  `B` already inherited from `A` (`class B(A):`), so listing `(A, B)` asked C3 MRO to put `A` *before* `B` (local precedence) while `B`'s own MRO required `B` *before* `A` (monotonicity)—a mathematical contradiction!
- **Exact Fix**: Inherit from the more specific subclass first (`class C(B, A):` or simply `class C(B):`).

---

### Incident #3: Mutable Class Attribute Shared Across All Instances
- **Severity**: P0 (Cross-user shopping cart items leaked between customers!)
- **Symptoms**: `class Cart: items: list[str] = []` caused `cart_b.items.append("laptop")` to appear inside `cart_a.items`!
- **Root Cause Analysis**:
  `items = []` on the class body created **one** `list` in `Cart.__dict__`. `self.items.append(...)` read `Cart.items` via step 4 of attribute lookup and mutated it in-place without ever creating `self.__dict__["items"]`!
- **Exact Fix**: Initialize mutable per-instance attributes inside `__init__` or use `@dataclass` with `field(default_factory=list)`:
  ```python
  from dataclasses import dataclass, field

  @dataclass(slots=True)
  class Cart:
      items: list[str] = field(default_factory=list)
  ```

---

### Incident #4: `__eq__` Without Returning `NotImplemented` Breaking Subclass / Reverse Comparisons
- **Severity**: P2 (Unit tests failing when comparing `Money(10) == MockMoney(10)`)
- **Symptoms**: `Money.__eq__` returned `False` for unknown types instead of `NotImplemented`.
- **Root Cause Analysis**:
  Returning `False` immediately from `a.__eq__(b)` **prevents** Python from trying `b.__eq__(a)`!
- **Exact Fix**: Always return `NotImplemented` when `other` is not a compatible type:
  ```python
  def __eq__(self, other: object) -> bool:
      if not isinstance(other, Money):
          return NotImplemented
      return self.cents == other.cents and self.currency == other.currency
  ```

---

### Incident #5: `isinstance(x, MyProtocol)` Slowing Tight Loop by 100x
- **Severity**: P1 (P99 latency jumped from 2 ms to 180 ms after adding `@runtime_checkable`)
- **Symptoms**: Profiling showed 85% of CPU time inside `typing._ProtocolMeta.__instancecheck__`!
- **Root Cause Analysis**:
  `@runtime_checkable` `Protocol` `isinstance()` checks **every** required attribute/method via `hasattr` on every call—orders of magnitude slower than nominal `isinstance(x, ConcreteClass)`!
- **Exact Fix**: Use `Protocol` for **static** type checking (`mypy`/`pyright`), and avoid `isinstance(..., MyProtocol)` inside hot loops (check once at boundary or use ABCs/concrete types).

---

### Incident #6: `__slots__` Breaking `weakref.WeakKeyDictionary` & `pickle`
- **Severity**: P2 (`TypeError: cannot create weak reference to 'Node' object`)
- **Symptoms**: Adding `__slots__ = ("val",)` to `Node` broke caching in `WeakValueDictionary` and dynamic monkey-patching in tests.
- **Root Cause Analysis**:
  `__slots__` omits both `__dict__` and `__weakref__` unless explicitly included!
- **Exact Fix**: Include `"__weakref__"` in `__slots__` when weak references are needed: `__slots__ = ("val", "__weakref__")`.

---

### Incident #7: Infinite Recursion in `__setattr__` / `__getattribute__`
- **Severity**: P1 (`RecursionError` on every attribute access in audit proxy)
- **Symptoms**: Custom `__setattr__` wrote `self._dirty = True`, immediately triggering `__setattr__` recursively until stack overflow!
- **Exact Fix**: Always delegate internal attribute reads/writes inside `__getattribute__` / `__setattr__` to `super().__getattribute__(name)` / `super().__setattr__(name, value)` (or `object.__setattr__`).

---

## 🎯 Deep Technical Interview & Architecture Q&As (16 Questions)

### Q1: What is the difference between `__new__` and `__init__`? When MUST you use `__new__`?
**Answer**: `__new__(cls, ...)` is a static method that **allocates and returns** the new instance (`object.__new__(cls)`). `__init__(self, ...)` initializes the already-created instance and returns `None`. You **must** use `__new__` when: (1) subclassing immutable built-ins (`int`, `str`, `tuple`), (2) implementing singletons/interned flyweights, or (3) returning an instance of a different class.

### Q2: Explain `__str__` vs `__repr__`, and what happens if only `__repr__` is defined.
**Answer**: `__repr__` is for developers/debugging (unambiguous, ideally `eval`-able, used in containers `[obj]` and tracebacks). `__str__` is for end-user display (`print(obj)`, `f"{obj}"`). If `__str__` is not defined, Python falls back to `__repr__`—so always implement `__repr__` first!

### Q3: What is the difference between `__getattr__` and `__getattribute__`?
**Answer**: `__getattribute__` is called on **every** attribute access unconditionally (even if the attribute exists in `__dict__`). `__getattr__` is a fallback called **only** when normal lookup raises `AttributeError`.

### Q4: How do `@classmethod` and `@staticmethod` differ at the descriptor level?
**Answer**: Both are non-data descriptors. `classmethod.__get__(inst, owner)` binds `owner` (the class) as the first argument (`cls`). `staticmethod.__get__(inst, owner)` returns the raw underlying function unchanged (no `self` or `cls` bound).

### Q5: Why does `super()` take no arguments in Python 3, and how does it know which class to start from?
**Answer**: The compiler injects a hidden closure cell `__class__` into any method referencing `super`! Zero-arg `super()` is equivalent to `super(__class__, first_arg)` (using `self` or `cls` from the first parameter), which searches `type(first_arg).__mro__` starting *after* `__class__`.

### Q6: When should you use `__init_subclass__` instead of a custom `metaclass`?
**Answer**: Use `__init_subclass__` (PEP 487) whenever you only need to register subclasses, validate class attributes, or wrap methods on subclass creation—it composes cleanly without metaclass conflicts! Reserve metaclasses for altering class namespace creation (`__prepare__`), controlling `isinstance`/`issubclass` (`ABCMeta`), or customizing class instantiation (`__call__`).

### Q7: What is a metaclass conflict (`TypeError: metaclass conflict`), and how do you resolve it?
**Answer**: If `class C(A, B):` inherits from `A` (metaclass `MetaA`) and `B` (metaclass `MetaB`), where neither metaclass is a subclass of the other, Python cannot pick a single metaclass. Fix: create a combined metaclass `class CombinedMeta(MetaA, MetaB): pass` and set `metaclass=CombinedMeta`.

### Q8: How do `@dataclass(frozen=True, slots=True)` objects enforce immutability?
**Answer**: `frozen=True` generates `__setattr__` and `__delattr__` that raise `FrozenInstanceError` (a `AttributeError` subclass), and auto-generates `__hash__`. Note: you can still mutate fields in `__post_init__` via `object.__setattr__(self, "field", val)`.

### Q9: What is the difference between `abc.ABC` (nominal subtyping) and `typing.Protocol` (structural subtyping)?
**Answer**: `ABC` requires explicit inheritance (`class MyRepo(RepoABC):`) and enforces `@abstractmethod` at instantiation time (`TypeError` if unimplemented). `Protocol` uses **duck-typed structural subtyping**—any class with matching method signatures satisfies `Protocol` statically without inheriting from it.

### Q10: Why does defining `__eq__` disable `__hash__` (`__hash__ = None`)?
**Answer**: Hash-based collections (`dict`, `set`) require the invariant: `a == b => hash(a) == hash(b)`. The default `object.__hash__` hashes `id(self)` (memory address). If you override `__eq__` for value equality while keeping identity hashing, two equal objects would have different hashes and break `set`/`dict` lookups.

### Q11: How do `property` getter, setter, and deleter work internally?
**Answer**: `property(fget, fset, fdel)` is a C data descriptor (`PyPropertyObject`). `@prop.setter` returns a *new* `property` copy with `fset` populated while preserving `fget` and `fdel`.

### Q12: What is `contextlib.AbstractContextManager` vs implementing `__enter__` and `__exit__` directly?
**Answer**: Implementing `__enter__(self)` and `__exit__(self, exc_type, exc_val, exc_tb)` directly is sufficient for the context manager protocol; inheriting `AbstractContextManager` provides a default `__enter__` returning `self` and marks `__exit__` as abstract. Returning a truthy value from `__exit__` **suppresses** the exception!

### Q13: How does `functools.total_ordering` work, and what is its trade-off?
**Answer**: Given `__eq__` and **one** ordering method (e.g., `__lt__`), `@total_ordering` synthesizes `__le__`, `__gt__`, and `__ge__`. **Trade-off**: synthesized methods add an extra Python function-call hop (slightly slower than writing all 4 directly in hot sorting loops).

### Q14: What is the difference between `object.__dict__` and `type.__dict__`?
**Answer**: `instance.__dict__` is a mutable `dict` holding instance attributes. `Class.__dict__` is a **read-only `mappingproxy`** (`types.MappingProxyType`) wrapping the class's internal `PyDictObject`, preventing direct `Class.__dict__["x"] = 1` bypasses so CPython can keep type-attribute caches and MRO invariants consistent.

### Q15: Why does `len(obj)` call `type(obj).__len__(obj)` instead of looking up `obj.__len__` in `obj.__dict__`?
**Answer**: Special (dunder) methods (`__len__`, `__iter__`, `__add__`, `__getitem__`) are looked up directly on the **class (`tp_as_sequence` / `tp_as_mapping` slots)**, bypassing `obj.__dict__` and `__getattribute__` for both C-level speed and correctness (e.g., `len(MyClass)` calls `type.__len__`, not `MyClass.__len__`).

### Q16: How does Python's `weakref.ref(obj)` avoid keeping `obj` alive, and which built-in types cannot be weak-referenced?
**Answer**: A weak reference stores a pointer registered in `obj`'s `tp_weaklistoffset` without incrementing `ob_refcnt`. When `ob_refcnt` hits 0, CPython clears all weakrefs to `None` before freeing `obj`. Built-ins like `int`, `str`, `tuple`, `list`, and `dict` do **not** support weakrefs directly (no `tp_weaklistoffset` to save memory), though subclasses of `list`/`dict` and user classes (without `__slots__` omitting `__weakref__`) do.


---

## 🧪 Complete Forensics Lab: MRO, Descriptors, `__slots__` RAM & Cyclic GC

Run this diagnostic script to inspect CPython's OOP memory layout, descriptor lookup precedence, MRO linearization, and cyclic garbage collection in action:

```python
"""
Module 04 Forensics Lab: __slots__ RAM, MRO, Descriptors & Cyclic GC
Run with: python forensics_04.py
"""
from __future__ import annotations

import gc
import sys
import tracemalloc
import weakref


def lab_slots_vs_dict_memory() -> None:
    print("=== 1. __slots__ vs __dict__ Memory Footprint (100,000 instances) ===")

    class RecordDict:
        def __init__(self, a: int, b: int, c: str) -> None:
            self.a = a
            self.b = b
            self.c = c

    class RecordSlots:
        __slots__ = ("a", "b", "c")
        def __init__(self, a: int, b: int, c: str) -> None:
            self.a = a
            self.b = b
            self.c = c

    tracemalloc.start()
    objs_d = [RecordDict(i, i + 1, "ok") for i in range(100_000)]
    cur_d, _ = tracemalloc.get_traced_memory()
    tracemalloc.stop()

    tracemalloc.start()
    objs_s = [RecordSlots(i, i + 1, "ok") for i in range(100_000)]
    cur_s, _ = tracemalloc.get_traced_memory()
    tracemalloc.stop()

    print(f"  RecordDict  (100k): {cur_d / (1024 * 1024):6.2f} MB")
    print(f"  RecordSlots (100k): {cur_s / (1024 * 1024):6.2f} MB (saved {(1 - cur_s / cur_d) * 100:.1f}%)")
    del objs_d, objs_s


def lab_cyclic_gc_and_weakref() -> None:
    print("\n=== 2. Cyclic Reference GC & WeakRef Cleanup ===")
    class Node:
        def __init__(self, name: str) -> None:
            self.name = name
            self.peer: Node | None = None

    a, b = Node("A"), Node("B")
    a.peer = b
    b.peer = a  # Reference cycle: refcount >= 1 even after del a, b!

    w_a = weakref.ref(a)
    del a, b
    print("  Before gc.collect(), weakref alive?:", w_a() is not None)  # True!
    collected = gc.collect()
    print("  After  gc.collect(), weakref alive?:", w_a() is not None, f"(collected={collected})")


def lab_metaclass_lifecycle_trace() -> None:
    print("\n=== 3. Metaclass Lifecycle Trace (__prepare__ -> __new__ -> __init__ -> __call__) ===")
    class TracingMeta(type):
        @classmethod
        def __prepare__(mcs, name, bases, **kwargs):
            print(f"  1. __prepare__({name}, {bases}, {kwargs})")
            return {}

        def __new__(mcs, name, bases, ns, **kwargs):
            print(f"  2. __new__({name}, keys={list(ns.keys())})")
            return super().__new__(mcs, name, bases, ns)

        def __init__(cls, name, bases, ns, **kwargs):
            print(f"  3. __init__({name})")
            super().__init__(name, bases, ns)

        def __call__(cls, *args, **kwargs):
            print(f"  4. __call__({cls.__name__}, args={args})")
            return super().__call__(*args, **kwargs)

    class Widget(metaclass=TracingMeta, version=2):
        def __init__(self, title: str) -> None:
            self.title = title

    _ = Widget("Dashboard")


if __name__ == "__main__":
    lab_slots_vs_dict_memory()
    lab_cyclic_gc_and_weakref()
    lab_metaclass_lifecycle_trace()
```

---

## 🛠️ Deep Dive: Production Descriptor Engine (`__set_name__`, Validation & Type Coercion)

When building frameworks (like Django ORM fields, SQLAlchemy columns, or Pydantic-like validators), **Data Descriptors** with `__set_name__` (PEP 487) let you write reusable, zero-boilerplate validated attributes that store values cleanly without infinite recursion:

```python
from __future__ import annotations
from typing import Any


class BoundedNumber:
    """Reusable Data Descriptor enforcing numeric type and [min_val, max_val] bounds."""

    def __init__(self, min_val: float, max_val: float) -> None:
        self.min_val = min_val
        self.max_val = max_val
        self.private_name = ""

    def __set_name__(self, owner: type, name: str) -> None:
        # Called automatically at class creation time!
        self.public_name = name
        self.private_name = f"_{name}"

    def __get__(self, instance: object | None, owner: type) -> Any:
        if instance is None:
            return self  # Accessing via Class.attr returns the descriptor itself!
        return getattr(instance, self.private_name)

    def __set__(self, instance: object, value: float) -> None:
        if not isinstance(value, (int, float)) or isinstance(value, bool):
            raise TypeError(f"{self.public_name} must be a number, got {type(value).__name__}")
        if not (self.min_val <= value <= self.max_val):
            raise ValueError(f"{self.public_name}={value} outside [{self.min_val}, {self.max_val}]")
        setattr(instance, self.private_name, float(value))


class ModelConfig:
    learning_rate = BoundedNumber(1e-6, 1.0)
    dropout = BoundedNumber(0.0, 0.9)

    def __init__(self, learning_rate: float, dropout: float) -> None:
        self.learning_rate = learning_rate  # Triggers BoundedNumber.__set__
        self.dropout = dropout


cfg = ModelConfig(learning_rate=0.001, dropout=0.2)
print("LR:", cfg.learning_rate, "| Dropout:", cfg.dropout)
```

---

## ⚖️ Architecture Decision Matrix: Class Creation & Data Modeling Tools

| Tool | Best Use Case | Runtime Overhead | Composability |
| :--- | :--- | :--- | :--- |
| **`@dataclass(slots=True)`** | Internal DTOs, domain models, value objects | Very low (no `__dict__` with `slots=True`) | High |
| **`typing.NamedTuple`** | Immutable fixed records, tuple unpacking, dict keys | Minimal (inline `tuple` C layout) | Medium (tuple inheritance) |
| **`typing.TypedDict`** | Typing raw JSON/dict payloads without runtime wrapper | **Zero** (pure `dict` at runtime) | High |
| **`__init_subclass__`** | Auto-registering plugins, validating subclass attrs | Zero after class creation | **High** (no metaclass conflict) |
| **Class Decorator** | Wrapping/enhancing a single class cleanly | Zero after class creation | High |
| **Custom `metaclass`** | Altering namespace (`__prepare__`), custom `isinstance` | Medium | **Low** (metaclass conflicts) |

---

## 🚨 Production War Room: Additional RCAs (#8–#12)

### Incident #8: `__init_subclass__` Missing `**kwargs` Breaking Cooperative Subclassing
- **Severity**: P2 (`TypeError: __init_subclass__() got an unexpected keyword argument 'table'`)
- **Symptoms**: Adding a second mixin or class keyword argument `class User(AuditMixin, table="users"):` crashed at class definition time.
- **Root Cause Analysis**:
  `AuditMixin.__init_subclass__(cls)` did not accept `**kwargs` and forward `super().__init_subclass__(**kwargs)`.
- **Exact Fix**: Always write `def __init_subclass__(cls, **kwargs: Any) -> None: super().__init_subclass__(**kwargs)`.

### Incident #9: `__repr__` Triggering Infinite Recursion on Cyclic Object Graphs
- **Severity**: P1 (`RecursionError` inside error logger while formatting exception!)
- **Symptoms**: Logging `logger.error("Failed on %r", node)` crashed the error handler itself when `node.parent.child is node`.
- **Root Cause Analysis**:
  `Node.__repr__` printed `f"Node(peer={self.peer!r})"`, recursing infinitely `A -> B -> A -> ...`.
- **Exact Fix**: Never print full back-references in `__repr__` (print `peer_id` or `reprlib.recursive_repr()`!).
  ```python
  import reprlib

  class Node:
      def __init__(self, name: str) -> None:
          self.name = name
          self.peer = None

      @reprlib.recursive_repr()
      def __repr__(self) -> str:
          return f"Node({self.name!r}, peer={self.peer!r})"
  ```

### Incident #10: `dataclass` `field(default_factory=...)` Forgotten on `frozen=True` Mutable Field
- **Severity**: P2 (`ValueError: mutable default <class 'list'> for field tags is not allowed`)
- **Symptoms**: Dataclass definition crashed at import time (or in custom classes, silently shared mutable state).
- **Exact Fix**: Use `tags: tuple[str, ...] = ()` for truly immutable frozen dataclasses, or `field(default_factory=list)` for mutable per-instance lists.

### Incident #11: `__bool__` Returning Non-`bool` or Expensive Query in Truthiness Check
- **Severity**: P1 (Every `if queryset:` triggered a `SELECT COUNT(*)` DB query!)
- **Symptoms**: Database CPU spiked to 100% because `if results: process(results)` ran `SELECT COUNT(*)` via `__len__` followed by `SELECT *` via `__iter__`!
- **Root Cause Analysis**:
  `if queryset:` calls `__bool__` (or `__len__` if `__bool__` is absent). Implementing `__len__` with an uncached DB `COUNT(*)` query caused double DB round-trips on every `if qs:` check!
- **Exact Fix**: Check `if results is not None:` when you only want existence, or cache fetched results inside the `QuerySet` before `__len__`/`__iter__`.

### Incident #12: `del obj` Expected to Run `__del__` Immediately While Reference Cycle Existed
- **Severity**: P2 (File descriptors / GPU tensors leaked until `gc.collect()` ran)
- **Symptoms**: `del trainer` didn't close the GPU buffer immediately because `trainer.callback.owner = trainer` formed a cycle.
- **Root Cause Analysis**:
  `del trainer` only decrements `ob_refcnt` from 2 to 1; `__del__` cannot run until the cyclic GC collects generation 2!
- **Exact Fix**: Never rely on `__del__` for deterministic resource cleanup! Use `with` (`__enter__`/`__exit__`) or `contextlib.closing()`, and break back-references with `weakref.ref`.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q17–Q24)

### Q17: What is `object.__new__` vs `type.__new__`, and why does `object.__new__(cls)` reject extra arguments if `__init__` is defined?
**Answer**: `object.__new__(cls)` allocates a bare instance of `cls`. If `cls` overrides `__init__` (and does *not* override `__new__`), `type.__call__` passes `*args, **kwargs` to `object.__new__(cls)`—which raises `TypeError` if `__new__` is overridden without `__init__` or vice versa! Rule: if you override `__new__`, accept `*args, **kwargs` and pass only `cls` to `super().__new__(cls)`.

### Q18: How does `super()` work with `@classmethod` vs instance methods?
**Answer**: In `@classmethod def create(cls): super().create()`, `super()` resolves to `super(__class__, cls)` and returns a bound classmethod of the next class in `cls.__mro__`. In an instance method `def save(self): super().save()`, it resolves to `super(__class__, self)` and returns a bound instance method.

### Q19: What happens when you define `__slots__` in a base class and inherit from it in a subclass?
**Answer**:
- If the subclass defines `__slots__ = ("z",)`, it gets slots for `z` **plus** all parent slots, with **no `__dict__`**.
- If the subclass omits `__slots__`, it inherits the parent's slots **AND** gets a `__dict__`!
- If the subclass wants no new slots and no `__dict__`, it must explicitly set `__slots__ = ()`.

### Q20: Explain `functools.singledispatchmethod` vs regular method overriding.
**Answer**: Regular method overriding dispatches on `self` (receiver polymorphism). `@singledispatchmethod` dispatches on the type of the **first non-`self` argument** (e.g., `formatter.format(int_val)` vs `formatter.format(datetime_val)`), enabling clean visitor/serializer patterns without `isinstance` chains.

### Q21: Why does `Class.method` return a plain `function` in Python 3, whereas `instance.method` returns a `bound method`?
**Answer**: In Python 3, `function.__get__(None, Class)` returns the `function` itself (no "unbound method" wrapper as in Python 2). When accessed on an instance `obj.method`, `function.__get__(obj, Class)` returns a `types.MethodType` (or uses `LOAD_ATTR_METHOD` fast path in bytecode to avoid allocating it).

### Q22: What is the difference between `issubclass(bool, int)` and `isinstance(True, int)`, and how do virtual subclasses (`ABC.register`) affect them?
**Answer**: `ABC.register(ConcreteClass)` makes `isinstance(obj, MyABC)` and `issubclass(ConcreteClass, MyABC)` return `True` **without** adding `MyABC` to `ConcreteClass.__mro__` (so `ConcreteClass` does not inherit any methods from `MyABC`, and `super()` never visits `MyABC`).

### Q23: How does `@dataclass(kw_only=True)` (Python 3.10+) solve inheritance with default fields?
**Answer**: Previously, a base dataclass with a default field (`id: int = 0`) prevented subclasses from adding required non-default fields (`name: str`) because non-default positional args cannot follow default args! Marking base fields or the class `kw_only=True` makes those fields keyword-only, allowing arbitrary subclass field ordering.

### Q24: What is `gc.freeze()`, and why do Instagram/Meta and high-throughput Python services use it after fork?
**Answer**: Before `os.fork()` (e.g., Gunicorn pre-fork workers), calling `gc.freeze()` moves all currently tracked objects out of GC generations 0/1/2 into a permanent frozen list. This prevents the cyclic GC from touching page headers (`PyGC_Head` `gc_refs` refcounts) of shared read-only code/data pages, preserving Linux **Copy-on-Write (CoW)** memory sharing across worker processes!

---

## 📋 Quick-Reference Cheat Table: OOP & CPython Object Model

| Concept | CPython Mechanism | Precedence / Rule | Best Practice |
| :--- | :--- | :--- | :--- |
| `__slots__` | `tp_dictoffset = 0` + `PyMemberDef` | Saves 40–60% instance RAM | Add `"__weakref__"` if weakrefs needed |
| MRO | C3 Linearization (`C.__mro__`) | Local precedence + monotonicity | Keep mixins small; always call `super()` |
| Attribute lookup | `object.__getattribute__` | Data desc > `__dict__` > Non-data > `__getattr__` | Use `__set_name__` for reusable descriptors |
| Metaclass | `__prepare__` $\to$ `__new__` $\to$ `__init__` | `Meta.__call__` runs `__new__` + `__init__` | Prefer `__init_subclass__` unless needed |
| Equality/Hashing | `__eq__` + `__hash__` | Defining `__eq__` sets `__hash__ = None` | Return `NotImplemented` for unknown types |
| Cyclic GC | `PyGC_Head` + 3 generations | Thresholds `(700, 10, 10)` | Never rely on `__del__`; use `with` |

---

## ✅ Module 04 Mastery Checklist

- [ ] Can you trace C3 MRO `merge(...)` by hand and diagnose MRO conflict `TypeError`s?
- [ ] Can you explain why a Data Descriptor beats `instance.__dict__`, while `instance.__dict__` beats a Non-Data Descriptor?
- [ ] Can you trace `Meta.__prepare__` $\to$ `__new__` $\to$ `__init__` $\to$ `__call__`?
- [ ] Do you know when to use `__slots__`, `@dataclass(frozen=True, slots=True)`, `Protocol`, and `__init_subclass__`?
- [ ] Can you break reference cycles with `weakref` and explain why `gc.freeze()` protects Copy-on-Write memory?

---

| [⬅️ Module 03: Functions & Generators](03_functions_functional_decorators_generators.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 05: OS, sys, pathlib & CSV ➡️](05_os_sys_pathlib_file_io_and_csv.md) |
| :--- | :---: | ---: |


---

## ⚙️ Deep Dive: Operator Overloading (`__add__`, `__radd__`, `__iadd__`) & `PyTypeObject` Slots

When Python evaluates `a + b` (`BINARY_OP 0`), CPython inspects `type(a).tp_as_number->nb_add` (`__add__`) and `type(b).tp_as_number->nb_add` (`__radd__`):
1. If `type(b)` is a **proper subclass** of `type(a)` and overrides `__radd__`, Python calls `b.__radd__(a)` **first**! (So subclasses can specialize operations with base classes).
2. Otherwise, Python calls `a.__add__(b)`.
3. If that returns **`NotImplemented`**, Python calls `b.__radd__(a)`.
4. If both return `NotImplemented`, Python raises `TypeError: unsupported operand type(s) for +`.

```python
from __future__ import annotations
from dataclasses import dataclass


@dataclass(frozen=True, slots=True)
class Vector2D:
    x: float
    y: float

    def __add__(self, other: object) -> Vector2D:
        if not isinstance(other, Vector2D):
            return NotImplemented
        return Vector2D(self.x + other.x, self.y + other.y)

    def __mul__(self, scalar: object) -> Vector2D:
        if not isinstance(scalar, (int, float)) or isinstance(scalar, bool):
            return NotImplemented
        return Vector2D(self.x * scalar, self.y * scalar)

    def __rmul__(self, scalar: object) -> Vector2D:
        # Enables `3.0 * vec` in addition to `vec * 3.0`!
        return self.__mul__(scalar)

    def __abs__(self) -> float:
        return (self.x ** 2 + self.y ** 2) ** 0.5


v1 = Vector2D(3.0, 4.0)
print("v1 + v1:", v1 + v1, "| 2 * v1:", 2 * v1, "| abs(v1):", abs(v1))
```

---

## 🏭 Deep Dive: Flyweight / Interned Objects (`__new__` + `WeakValueDictionary`) & `__prepare__` Guard

### 1. Memory-Safe Flyweight Cache with `WeakValueDictionary`
Unlike a plain `dict` cache (which leaks memory forever), `weakref.WeakValueDictionary` automatically evicts cached instances the moment no external code references them!

```python
import weakref


class Currency:
    """Flyweight: guarantees at most one live instance per ISO code, auto-GC'd when unused."""
    _pool: weakref.WeakValueDictionary[str, Currency] = weakref.WeakValueDictionary()

    def __new__(cls, code: str) -> Currency:
        norm = code.strip().upper()
        existing = cls._pool.get(norm)
        if existing is not None:
            return existing
        instance = super().__new__(cls)
        instance.code = norm
        cls._pool[norm] = instance
        return instance

    def __repr__(self) -> str:
        return f"Currency({self.code!r})"


usd1 = Currency("usd")
usd2 = Currency("USD")
print("Same object?:", usd1 is usd2, "| Pool size:", len(Currency._pool))
```

### 2. Catching Accidental Duplicate Method Definitions via `Meta.__prepare__`
In standard Python classes, defining `def validate(self):` twice in the same class silently overwrites the first one! A custom `__prepare__` dict catches this at **import time**:

```python
class UniqueNamespaceDict(dict):
    def __setitem__(self, key: str, value: object) -> None:
        if key in self and not key.startswith("__"):
            raise TypeError(f"Duplicate class attribute definition: {key!r}")
        super().__setitem__(key, value)


class StrictClassMeta(type):
    @classmethod
    def __prepare__(mcs, name: str, bases: tuple[type, ...], **kwargs: object) -> dict:
        return UniqueNamespaceDict()
```

---

## 🧩 Deep Dive: `abc.ABCMeta` & `__subclasshook__` Internals

`abc.ABCMeta` stores a `frozenset` of unimplemented method names in `cls.__abstractmethods__`.
- Attempting to instantiate a class with a non-empty `__abstractmethods__` raises `TypeError: Can't instantiate abstract class ... without an implementation for abstract method ...`.
- Overriding `@classmethod def __subclasshook__(cls, subclass)` lets an ABC perform **structural** `isinstance`/`issubclass` checks (just like `collections.abc.Iterable` checks for `__iter__` in `subclass.__mro__`!).

```python
from abc import ABC, abstractmethod


class Serializable(ABC):
    @abstractmethod
    def to_bytes(self) -> bytes: ...

    @classmethod
    def __subclasshook__(cls, subclass: type) -> bool:
        if cls is Serializable:
            return any("to_bytes" in B.__dict__ for B in subclass.__mro__)
        return NotImplemented


class CustomPacket:  # Does NOT inherit from Serializable!
    def to_bytes(self) -> bytes:
        return b"\x01\x02"


print("Structural ABC match?:", isinstance(CustomPacket(), Serializable))  # True!
```

---

## 🚨 Production War Room: Additional RCAs (#13–#17)

### Incident #13: Mutating a Hashable Object's Fields After `set`/`dict` Insertion
- **Severity**: P1 (Phantom duplicate records & `KeyError` on items visibly inside `set`!)
- **Symptoms**: `item in active_set` returned `False` even though `[x for x in active_set if x == item]` found it!
- **Root Cause Analysis**:
  `Order` implemented `__hash__` using `self.status`. After inserting `order` into `active_set`, code updated `order.status = "PAID"`. Its new `hash(order)` pointed to a different bucket than where `order` was originally stored!
- **Exact Fix**: Only hash **immutable** identity fields (e.g., `order.id`), or use `@dataclass(frozen=True)`.

### Incident #14: `@dataclass(unsafe_hash=True)` Exposing Mutable Objects as Dict Keys
- **Severity**: P2 (Silent cache corruption in analytics service)
- **Symptoms**: Developer added `unsafe_hash=True` to silence `TypeError: unhashable type`, then mutated fields while objects were keys in a `dict`.
- **Exact Fix**: Never use `unsafe_hash=True` on objects whose hashed fields mutate; mark non-identity mutable fields with `field(hash=False)` or use `frozen=True`.

### Incident #15: `@property` Performing Blocking Network/DB I/O Triggered by Debugger / `repr`
- **Severity**: P1 (IDE debugger / Sentry crash reporter hung for 30s inspecting frame locals!)
- **Symptoms**: Every exception traceback or `vars()`/IDE inspection triggered a live HTTP call!
- **Root Cause Analysis**:
  Debuggers and serializers automatically read `@property` attributes to display object state.
- **Exact Fix**: Keep `@property` fast, pure, and side-effect-free; name I/O operations as explicit methods (`fetch_profile()`, `await load_balance()`).

### Incident #16: `copy.copy()` on `__slots__` Class Without `__dict__`
- **Severity**: P2 (`TypeError` or missing custom state in older Python / custom `__getstate__`)
- **Symptoms**: Custom `__getstate__` assumed `self.__dict__.copy()` existed, crashing after adding `__slots__ = ("x", "y")`!
- **Exact Fix**: Use `copyreg` or inspect `getattr(self, "__slots__", ())` when writing custom serialization hooks.

### Incident #17: `Protocol` with Property vs Attribute Covariance Bug
- **Severity**: P2 (`mypy` / `pyright` rejecting valid concrete classes)
- **Symptoms**: `class HasId(Protocol): id: int` rejected a class where `id` was a read-only `@property` (because `id: int` in a `Protocol` implies **read-write** attribute, whereas `@property def id(self) -> int:` is read-only!).
- **Exact Fix**: Declare read-only attributes in `Protocol` using `@property` so both plain attributes and `@property` implementations satisfy it.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q25–Q36)

### Q25: What is the difference between `object.__getattribute__` and `type.__getattribute__`?
**Answer**: `object.__getattribute__` handles **instance** attribute lookup (checking `type(obj)`'s MRO for data descriptors, then `obj.__dict__`, then non-data descriptors). `type.__getattribute__` handles **class** attribute lookup (checking `metaclass` MRO for data descriptors, then `cls.__mro__` dicts, then metaclass non-data descriptors).

### Q26: Why does `cls.__dict__` not show inherited methods, whereas `dir(cls)` does?
**Answer**: `cls.__dict__` only contains attributes defined **directly** on `cls`. `dir(cls)` walks the entire `cls.__mro__` (plus `__dir__` hooks) and returns a sorted list of all reachable attribute names.

### Q27: How do `__enter__` / `__exit__` differ from `__aenter__` / `__aexit__`?
**Answer**: `__enter__`/`__exit__` are synchronous methods used by `with`. `__aenter__`/`__aexit__` are **coroutine** (`async def`) methods used by `async with`, allowing `await` during resource acquisition and cleanup (e.g., closing an async DB connection pool).

### Q28: What is `__mro_entries__` (PEP 560), and how does `class Box(Generic[T]):` work at runtime?
**Answer**: `Generic[T]` is not a `type`—it's a `_GenericAlias`. When Python sees a non-`type` in a class's base list, it calls `base.__mro_entries__(bases)`, which returns `(Generic,)` so `Generic[T]` resolves cleanly to `Generic` in `Box.__mro__` without runtime overhead.

### Q29: Explain `__format__(self, format_spec)` and how f-strings (`f"{obj:.2f}"`) invoke it.
**Answer**: `f"{obj:spec}"` calls `format(obj, "spec")`, which invokes `type(obj).__format__(obj, "spec")`. Implementing `__format__` lets custom types (like `Money` or `Duration`) support clean formatting specs while delegating empty `""` to `str(self)`.

### Q30: Why does `isinstance(x, type)` return `True` for `int`, `str`, and `object`, AND `isinstance(type, object)` return `True`?
**Answer**: In Python's object model, `type` is its own metaclass (`isinstance(type, type) == True`) and `type` subclasses `object` (`issubclass(type, object) == True`), while `object` is an instance of `type` (`isinstance(object, type) == True`).

### Q31: What is `__match_args__` (PEP 634), and how does `@dataclass` use it?
**Answer**: `__match_args__ = ("x", "y")` is a class tuple telling `match`/`case` which attribute names correspond to positional class-pattern arguments (`case Point(0, y):`). `@dataclass` auto-generates `__match_args__` from its init fields!

### Q32: How does `super(SpecificClass, self)` allow skipping a class in the MRO?
**Answer**: Passing `SpecificClass` as the first argument to `super` starts the MRO search **immediately after `SpecificClass`** in `type(self).__mro__`—occasionally useful in debugging or breaking out of a buggy third-party mixin, though zero-arg `super()` is the standard.

### Q33: What is the difference between `hasattr(obj, "x")` and `getattr(obj, "x", None)`?
**Answer**: `hasattr(obj, "x")` internally calls `getattr(obj, "x")` and catches `AttributeError`! If you need the value anyway, `val = getattr(obj, "x", _MISSING)` avoids looking up `"x"` twice and doesn't mask unrelated exceptions inside `@property` (in Python 3, `hasattr` only catches `AttributeError`, unlike Python 2 which swallowed all exceptions).

### Q34: Why does `@dataclass` forbid `x: list = []` at class definition time?
**Answer**: `@dataclass` explicitly inspects field defaults and raises `ValueError: mutable default <class 'list'> for field x is not allowed: use default_factory` to prevent the infamous shared-mutable-default bug across instances.

### Q35: What is `weakref.finalize(obj, callback, *args)` and why is it safer than `__del__`?
**Answer**: `weakref.finalize` registers a cleanup callback invoked when `obj` is garbage-collected (or at interpreter exit), **without** creating a `__del__` method on `obj` and without risking reference resurrection.

### Q36: How does `sys.getsizeof(obj)` behave on user-defined class instances with `__dict__` vs `__slots__`?
**Answer**: On a standard instance, `sys.getsizeof(obj)` returns **only** the base object struct size (e.g., 48 bytes)—it does **not** include `sys.getsizeof(obj.__dict__)`! With `__slots__`, all slot pointers live inline inside the instance struct, so `sys.getsizeof(obj)` reflects the full instance size directly.


---

## 🧬 Deep Dive: `dataclasses` Internals (`InitVar`, `ClassVar`, `KW_ONLY` & `asdict` Trap)

`@dataclass` is a **compile-time code generator** (`dataclasses._process_class`) that inspects `cls.__annotations__` and synthesizes `__init__`, `__repr__`, `__eq__`, and optionally `__lt__..__ge__`, `__hash__`, and `__slots__` directly onto the class.

```python
from dataclasses import InitVar, KW_ONLY, asdict, dataclass, field, replace
from typing import ClassVar


@dataclass(frozen=True, slots=True)
class DatabaseDSN:
    # ClassVar: NOT a dataclass field (excluded from __init__, __repr__, __eq__)
    DEFAULT_PORT: ClassVar[int] = 5432

    host: str
    database: str
    _: KW_ONLY  # Everything below is keyword-only!
    port: int = DEFAULT_PORT
    ssl_mode: str = "require"
    # InitVar: passed to __init__ and __post_init__, NOT stored on the instance!
    raw_password: InitVar[str] = ""
    _masked_auth: str = field(init=False, repr=False)

    def __post_init__(self, raw_password: str) -> None:
        # Must use object.__setattr__ because frozen=True!
        masked = "***" if raw_password else "none"
        object.__setattr__(self, "_masked_auth", masked)


dsn = DatabaseDSN("db.internal", "analytics", port=5433, raw_password="secret")
print("DSN:", dsn)
prod_dsn = replace(dsn, host="db.prod.internal", raw_password="new")
print("Replaced:", prod_dsn)
```

> [!WARNING]
> **The `dataclasses.asdict()` Performance Trap**: `asdict(obj)` recursively walks **every** field, `list`, `tuple`, and `dict` and calls `copy.deepcopy()` on values! In high-throughput APIs serializing thousands of dataclasses per second, `asdict()` can be **10x–20x slower** than `{f: getattr(obj, f) for f in ...}` or `pydantic.TypeAdapter`.

---

## 🏗️ Deep Dive: Cooperative Multiple Inheritance (`super()` + C3 MRO Mixin Pipeline)

When designing extensible SDK clients or middleware pipelines, cooperative mixins let you compose cross-cutting concerns (`Auth`, `Telemetry`, `Retry`) without subclass explosion—**provided every mixin follows the two golden rules**:
1. Accept `*args, **kwargs` in `__init__` and call `super().__init__(*args, **kwargs)`.
2. Call `super().send(...)` in overridden hook methods so control flows cleanly down `cls.__mro__`.

```python
from typing import Any


class BaseTransport:
    def __init__(self, base_url: str, **kwargs: Any) -> None:
        self.base_url = base_url

    def send(self, path: str, headers: dict[str, str]) -> str:
        return f"HTTP 200 {self.base_url}{path} headers={headers}"


class AuthMixin(BaseTransport):
    def __init__(self, token: str, **kwargs: Any) -> None:
        self.token = token
        super().__init__(**kwargs)

    def send(self, path: str, headers: dict[str, str]) -> str:
        headers["Authorization"] = f"Bearer {self.token}"
        return super().send(path, headers)


class TelemetryMixin(BaseTransport):
    def __init__(self, service_name: str, **kwargs: Any) -> None:
        self.service_name = service_name
        super().__init__(**kwargs)

    def send(self, path: str, headers: dict[str, str]) -> str:
        headers["X-Service"] = self.service_name
        return super().send(path, headers)


class ProductionClient(AuthMixin, TelemetryMixin):
    pass


print("MRO:", [c.__name__ for c in ProductionClient.__mro__])
client = ProductionClient(base_url="https://api.example.com", token="tok_99", service_name="billing")
print(client.send("/v1/charge", {}))
```

---

## 🔍 Deep Dive: `dis` Bytecode of Attribute Access, `super()`, & Dunder Dispatch

```python
import dis

class Box:
    __slots__ = ("value",)
    def __init__(self, value: int) -> None:
        self.value = value
    def doubled(self) -> int:
        return self.value * 2

def read_box(b: Box) -> int:
    return b.doubled() + len([b])

dis.dis(read_box)
```
**Key Observations**:
- `b.doubled()` emits `LOAD_ATTR` (with method-call bit set) + `CALL`—avoiding `PyMethodObject` heap allocation!
- `self.value` inside `Box.doubled` specializes via PEP 659 to `LOAD_ATTR_SLOT`, reading `*(PyObject**)((char*)self + slot_offset)` directly without any dict hash lookup.

---

## 🚨 Production War Room: Additional RCAs (#18–#22)

### Incident #18: `TypeError: multiple bases have instance lay-out conflict` with `__slots__`
- **Severity**: P1 (Crash on import when combining two `__slots__` base classes)
- **Symptoms**: `class Combined(SlotBaseA, SlotBaseB): pass` crashed at class definition time!
- **Root Cause Analysis**:
  Both `SlotBaseA` and `SlotBaseB` defined **non-empty** `__slots__` (`("a",)` and `("b",)`), giving them incompatible C struct layouts (`PyMemberDef` offsets collide).
- **Exact Fix**: Only **one** base in a multiple-inheritance hierarchy can have non-empty `__slots__`; mixins should either define `__slots__ = ()` (empty!) or use composition.

### Incident #19: `dataclasses.asdict()` Causing 15x Latency Spike on Nested List Payloads
- **Severity**: P1 (API P99 latency jumped from 12 ms to 190 ms)
- **Root Cause Analysis**:
  `asdict()` recursively `deepcopy`s every nested dict/list/value. Serializing a response dataclass containing 5,000 sub-items triggered hundreds of thousands of `deepcopy` calls per request!
- **Exact Fix**: Write a shallow `.to_dict()` method or use `orjson` / `msgspec` / `pydantic` C-level serializers.

### Incident #20: `functools.cached_property` Race Condition / Removal in Python 3.12+
- **Severity**: P2 (Duplicate initialization under concurrent threads)
- **Root Cause Analysis**:
  In Python < 3.12, `cached_property` held a per-descriptor `RLock` (which caused cross-instance lock contention!). Python 3.12 **removed** the lock from `cached_property` for performance—so two threads accessing `obj.heavy_prop` simultaneously for the first time can both compute it!
- **Exact Fix**: If initialization must execute strictly once across threads, guard it with an explicit per-instance `threading.Lock`.

### Incident #21: `enum.Enum` Value Comparison Bug (`status == "ACTIVE"` Evaluating `False`)
- **Severity**: P1 (All webhook status checks failed silently!)
- **Symptoms**: `if order.status == "ACTIVE":` evaluated `False` even though `order.status.value == "ACTIVE"`.
- **Root Cause Analysis**:
  Plain `enum.Enum` does **not** inherit from `str` or `int`, so `Status.ACTIVE == "ACTIVE"` is `False`!
- **Exact Fix**: Use `enum.StrEnum` (Python 3.11+) or `class Status(str, Enum):` for string enums, and `enum.IntEnum` for integer enums.

### Incident #22: `isinstance(x, GenericClass[int])` Raising `TypeError` at Runtime
- **Severity**: P2 (`TypeError: Subscripted generics cannot be used with class and instance checks`)
- **Symptoms**: `isinstance(payload, Box[int])` crashed at runtime.
- **Exact Fix**: Check `isinstance(payload, Box)` (unparameterized class) at runtime; reserve `Box[int]` for static type annotations.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q37–Q48)

### Q37: How does `enum.Enum` prevent instantiation of new members at runtime, and how do `Enum` members compare?
**Answer**: `EnumMeta.__call__` looks up existing singleton members by value (`Status("ACTIVE") -> Status.ACTIVE`) instead of allocating new instances. Enum members are singletons, so compare them with **`is`** (`status is Status.ACTIVE`) for $O(1)$ pointer identity!

### Q38: What is the difference between `cls.__dict__` and `vars(cls)`?
**Answer**: `vars(obj)` simply returns `obj.__dict__` (for an instance, a mutable `dict`; for a class, a read-only `mappingproxy`).

### Q39: Why does `object()` not have a `__dict__` (`object().x = 1` raises `AttributeError`)?
**Answer**: `PyBaseObject_Type` (`object`) sets `tp_dictoffset = 0` so bare sentinel objects (`_MISSING = object()`) take only **16 bytes**! User classes (`class Foo: pass`) allocate a `__dict__` unless they define `__slots__`.

### Q40: How does `__index__(self) -> int` differ from `__int__(self) -> int`?
**Answer**: `__int__` is for lossy conversion (`int(3.7) == 3`). `__index__` is for **lossless integer indexing** (`seq[idx]`, `bin(idx)`, `hex(idx)`). `float` defines `__int__` but **not** `__index__`, preventing `arr[1.5]`!

### Q41: What is `types.SimpleNamespace` and when is it better than a `dict` or `@dataclass`?
**Answer**: `SimpleNamespace(a=1, b=2)` is a tiny built-in class with attribute access (`ns.a`) and clean `repr`—great for ad-hoc test doubles, mock configs, and quick prototypes without writing a class definition.

### Q42: Explain `dataclass(order=True)` field comparison order and `field(compare=False)`.
**Answer**: `order=True` generates `__lt__`, `__le__`, `__gt__`, `__ge__` comparing fields as a tuple in **declaration order**. Mark non-comparable payload fields (e.g., dicts or tie-breakers) with `field(compare=False)`.

### Q43: What happens if a class defines `__slots__ = ("x",)` and you try `obj.y = 2`?
**Answer**: CPython raises `AttributeError: 'MyClass' object has no attribute 'y'`, because `tp_dictoffset == 0` and `"y"` has no `PyMemberDef` slot descriptor.

### Q44: How do `__copy__` and `__deepcopy__(self, memo)` customize `copy` behavior?
**Answer**: Implementing `__deepcopy__(self, memo)` lets you skip copying heavy immutable/shared dependencies (like a DB pool or ML model reference) while cloning only mutable instance state, registering `memo[id(self)] = clone` to preserve cycle safety.

### Q45: What is `__class_getitem__(cls, item)` (PEP 560)?
**Answer**: Defining `@classmethod def __class_getitem__(cls, item)` lets a class support subscripting syntax `MyContainer[int]` at runtime without needing a custom metaclass.

### Q46: Why does `len(MyClass)` fail with `TypeError: object of type 'type' has no len()` even if `MyClass` defines `__len__`?
**Answer**: `len(obj)` looks up `__len__` on **`type(obj)`**, not on `obj` itself! For `MyClass`, `type(MyClass)` is `type` (its metaclass), not `MyClass`.

### Q47: How do `isinstance` and `issubclass` interact with `__instancecheck__` and `__subclasscheck__`?
**Answer**: `isinstance(obj, C)` invokes `type(C).__instancecheck__(C, obj)` on `C`'s **metaclass** (which is how `ABCMeta` and `@runtime_checkable Protocol` customize `isinstance`).

### Q48: What is `sys.getrefcount(obj)`'s "off-by-one" behavior?
**Answer**: Passing `obj` as an argument to `sys.getrefcount(obj)` temporarily increments `ob_refcnt` by 1 for the function call frame—so a newly created object with 1 variable reference reports `sys.getrefcount(obj) == 2`!


---

## 🧪 Deep Dive: Complete Multi-Protocol `TimeSeries` Class (Container + Numeric + Context + Format)

This complete class demonstrates how CPython's data model unifies indexing, slicing, iteration, arithmetic, formatting, and resource lifecycle into one cohesive Pythonic API:

```python
from __future__ import annotations
from collections.abc import Iterator
from typing import overload


class TimeSeries:
    """Production-style data-model showcase: Sequence + Numeric + Formatting + Context."""

    __slots__ = ("_label", "_values", "_closed")

    def __init__(self, label: str, values: list[float] | tuple[float, ...] = ()) -> None:
        self._label = label
        self._values = list(values)
        self._closed = False

    # 1. Container & Iteration Protocol
    def __len__(self) -> int:
        return len(self._values)

    @overload
    def __getitem__(self, idx: int) -> float: ...
    @overload
    def __getitem__(self, idx: slice) -> TimeSeries: ...

    def __getitem__(self, idx: int | slice) -> float | TimeSeries:
        if isinstance(idx, slice):
            return TimeSeries(f"{self._label}[slice]", self._values[idx])
        return self._values[idx]

    def __iter__(self) -> Iterator[float]:
        return iter(self._values)

    def __reversed__(self) -> Iterator[float]:
        return reversed(self._values)

    def __contains__(self, val: object) -> bool:
        return val in self._values

    # 2. Numeric & Equality Protocol
    def __add__(self, other: object) -> TimeSeries:
        if isinstance(other, TimeSeries):
            if len(self) != len(other):
                raise ValueError("TimeSeries length mismatch")
            return TimeSeries(
                f"{self._label}+{other._label}",
                [a + b for a, b in zip(self._values, other._values)],
            )
        if isinstance(other, (int, float)) and not isinstance(other, bool):
            return TimeSeries(self._label, [a + other for a in self._values])
        return NotImplemented

    def __radd__(self, other: object) -> TimeSeries:
        return self.__add__(other)

    def __eq__(self, other: object) -> bool:
        if not isinstance(other, TimeSeries):
            return NotImplemented
        return self._label == other._label and self._values == other._values

    # 3. Representation & Formatting Protocol
    def __repr__(self) -> str:
        return f"TimeSeries(label={self._label!r}, values={self._values!r})"

    def __format__(self, spec: str) -> str:
        if not spec:
            return repr(self)
        formatted = ", ".join(format(v, spec) for v in self._values)
        return f"{self._label}: [{formatted}]"

    # 4. Context Manager Protocol
    def __enter__(self) -> TimeSeries:
        return self

    def __exit__(self, exc_type: object, exc_val: object, exc_tb: object) -> bool:
        self._closed = True
        return False


with TimeSeries("cpu_pct", [12.345, 45.678, 89.1]) as ts:
    shifted = 10.0 + ts
    print(f"Formatted: {shifted:.1f}")
    print("Sliced len:", len(shifted[:2]), "| Reversed:", list(reversed(shifted)))
```

---

## 🔍 Deep Dive: Cyclic GC Forensics (`gc.get_referrers`, `gc.freeze`, & Leak Hunting)

When `tracemalloc` shows growing object counts in a long-running FastAPI/Celery worker, use Python's `gc` module to pinpoint **who** is holding a reference alive:

```python
import gc


def inspect_object_retention() -> None:
    class LeakyHolder:
        pass

    leaked = LeakyHolder()
    registry = [leaked]  # Suppose a global registry holds `leaked`

    # Find what objects point TO `leaked`
    referrers = [r for r in gc.get_referrers(leaked) if r is not locals()]
    print("Referrer types holding `leaked`:", [type(r).__name__ for r in referrers])
    print("GC thresholds (gen0, gen1, gen2):", gc.get_threshold())
    print("GC counts (gen0, gen1, gen2):    ", gc.get_count())
    del registry, leaked


if __name__ == "__main__":
    inspect_object_retention()
```

---

## 🚨 Production War Room: Additional RCAs (#23–#25)

### Incident #23: `isinstance` / `issubclass` Broken by `from module import Class` Reloading (`importlib.reload`)
- **Severity**: P2 (`isinstance(obj, MyError)` returning `False` for `MyError`!)
- **Root Cause Analysis**:
  Reloading a module creates a **new** `PyTypeObject` for `MyError` while existing objects still point to the **old** `MyError` `ob_type` pointer!
- **Exact Fix**: Never use `importlib.reload` in production workers; restart worker processes cleanly.

### Incident #24: `@dataclass` Ordering Crash When Comparing `None` Fields (`int | None`)
- **Severity**: P2 (`TypeError: '<' not supported between instances of 'NoneType' and 'int'`)
- **Root Cause Analysis**:
  `@dataclass(order=True)` compares field tuples directly; comparing `(1, None) < (1, 5)` raises `TypeError`!
- **Exact Fix**: Set `field(compare=False)` on nullable fields or use a custom `sort_key` method.

### Incident #25: `cls.__subclasses__()` Holding Stale Test Subclasses
- **Severity**: P2 (Plugin loader discovering mock subclasses defined in earlier tests)
- **Root Cause Analysis**:
  `BasePlugin.__subclasses__()` uses weakrefs, so subclasses stay listed until garbage-collected (which can be delayed by reference cycles or module globals).
- **Exact Fix**: Register production plugins explicitly via `__init_subclass__` with an opt-out flag (`abstract=True` or `register=False`) for test doubles.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q49–Q56)

### Q49: What is the difference between `object.__setattr__(self, name, val)` and `self.__dict__[name] = val`?
**Answer**: `object.__setattr__` respects **descriptors** (like `__slots__` member descriptors or `@property` setters) and works even when `self` has `__slots__` and no `__dict__`. Writing `self.__dict__[name] = val` bypasses data descriptors and fails if `__slots__` is used.

### Q50: How does `type.__prepare__` differ from `type.__new__`?
**Answer**: `__prepare__` runs **before** the class body executes and returns the namespace dict. `__new__` runs **after** the class body finishes executing and receives the populated namespace dict to construct the `PyTypeObject`.

### Q51: Why does `super()` fail in a `@staticmethod`?
**Answer**: A `@staticmethod` receives neither `self` nor `cls`, so zero-arg `super()` has no second argument (`type_or_obj`) to resolve `type_or_obj.__mro__`. Use `@classmethod` instead if you need `super()`.

### Q52: What is `abc.ABC` vs `abc.ABCMeta`?
**Answer**: `ABC` is simply a convenience helper class defined as `class ABC(metaclass=ABCMeta): pass`—inheriting from `ABC` sets `metaclass=ABCMeta` without writing `metaclass=ABCMeta` explicitly.

### Q53: How does `@dataclass(slots=True)` (Python 3.10+) handle `__slots__`?
**Answer**: In Python 3.10+, `slots=True` generates `__slots__ = (...)` on a **new** class returned by `@dataclass` (since `__slots__` must be defined at class creation time, `@dataclass` creates a new `type` with those slots).

### Q54: What is `__dir__(self)` used for?
**Answer**: Implementing `__dir__(self) -> Iterable[str]` customizes what `dir(obj)` and IDE/REPL tab-completion show—useful for dynamic proxy/wrapper classes that delegate via `__getattr__`.

### Q55: Why is `issubclass(cls, Protocol)` without `@runtime_checkable` a `TypeError`?
**Answer**: `typing.Protocol` is primarily a static type-checking construct; `@runtime_checkable` opts in to runtime `isinstance`/`issubclass` attribute-existence checks.

### Q56: What happens when a class overrides `__new__` to return an existing singleton, and also defines `__init__`?
**Answer**: **Watch out!** Because `type.__call__` runs `cls.__init__(obj, *args, **kwargs)` whenever `isinstance(obj, cls)` is `True`, returning an existing singleton from `__new__` will **re-run `__init__` on every call**! Guard `__init__` with an `_initialized` flag or initialize inside `__new__` once.


---

## 🏛️ Deep Dive: Metaclass + Descriptor ORM-Lite Model (Dirty Tracking & Schema Validation)

Combining **Data Descriptors** (`Field`), **`__set_name__`**, and a **Metaclass** (`ModelMeta`) shows how frameworks like Django ORM and SQLAlchemy build declarative schemas with automatic dirty-field tracking:

```python
from __future__ import annotations
from typing import Any


class Field:
    """Data Descriptor tracking field type & dirty mutations per instance."""

    def __init__(self, expected_type: type, *, nullable: bool = False) -> None:
        self.expected_type = expected_type
        self.nullable = nullable
        self.name = ""
        self.private_name = ""

    def __set_name__(self, owner: type, name: str) -> None:
        self.name = name
        self.private_name = f"_field_{name}"

    def __get__(self, instance: object | None, owner: type) -> Any:
        if instance is None:
            return self
        return getattr(instance, self.private_name)

    def __set__(self, instance: object, value: Any) -> None:
        if value is None and not self.nullable:
            raise ValueError(f"{self.name} cannot be None")
        if value is not None and not isinstance(value, self.expected_type):
            raise TypeError(f"{self.name} expected {self.expected_type.__name__}, got {type(value).__name__}")
        setattr(instance, self.private_name, value)
        dirty: set[str] | None = getattr(instance, "_dirty_fields", None)
        if dirty is not None:
            dirty.add(self.name)


class ModelMeta(type):
    """Collects all Field descriptors on a class into cls._fields."""

    def __new__(mcs, name: str, bases: tuple[type, ...], namespace: dict[str, Any]) -> type:
        fields: dict[str, Field] = {}
        for base in bases:
            fields.update(getattr(base, "_fields", {}))
        for k, v in namespace.items():
            if isinstance(v, Field):
                fields[k] = v
        namespace["_fields"] = fields
        return super().__new__(mcs, name, bases, namespace)


class BaseModel(metaclass=ModelMeta):
    _fields: dict[str, Field]

    def __init__(self, **kwargs: Any) -> None:
        self._dirty_fields: set[str] = set()
        for fname in self._fields:
            if fname not in kwargs:
                raise TypeError(f"Missing required field: {fname!r}")
            setattr(self, fname, kwargs[fname])
        self._dirty_fields.clear()  # Clean after initial load

    def dirty_updates(self) -> dict[str, Any]:
        return {k: getattr(self, k) for k in sorted(self._dirty_fields)}


class Account(BaseModel):
    account_id = Field(int)
    email = Field(str)
    plan = Field(str, nullable=True)


acc = Account(account_id=101, email="alice@example.com", plan="free")
print("Initial dirty:", acc.dirty_updates())  # {}
acc.plan = "enterprise"
print("After mutation:", acc.dirty_updates())  # {'plan': 'enterprise'}
```

---

## ⚡ Deep Dive: Async Resource Lifecycle (`AbstractAsyncContextManager` & `__aiter__`)

For async database pools, HTTP clients, and distributed locks, implement `__aenter__` and `__aexit__` (or inherit from `contextlib.AbstractAsyncContextManager`):

```python
import asyncio
from contextlib import AbstractAsyncContextManager


class AsyncLockGuard(AbstractAsyncContextManager["AsyncLockGuard"]):
    def __init__(self, resource_name: str) -> None:
        self.resource_name = resource_name
        self._lock = asyncio.Lock()

    async def __aenter__(self) -> AsyncLockGuard:
        await self._lock.acquire()
        return self

    async def __aexit__(self, exc_type: object, exc_val: object, exc_tb: object) -> bool:
        self._lock.release()
        return False


async def demo_async_cm() -> None:
    async with AsyncLockGuard("ledger-write") as guard:
        await asyncio.sleep(0.005)
        print("Guarded async critical section:", guard.resource_name)


asyncio.run(demo_async_cm())
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q57–Q62)

### Q57: What is `type.__subclasses__()` vs `abc.ABCMeta` subclass tracking?
**Answer**: `cls.__subclasses__()` returns a list of **direct** live subclasses (excluding grandchildren). `ABCMeta` maintains its own weakref caches (`_abc_impl`) for virtual subclasses registered via `.register()`.

### Q58: How does `__bool__` interact with `not obj` and `bool(obj)`?
**Answer**: `not obj` and `bool(obj)` both call `PyObject_IsTrue(obj)`, which checks `__bool__` first, then `__len__`, then defaults to `True`.

### Q59: What is `object.__reduce__` / `__getstate__` / `__setstate__` in `pickle`?
**Answer**: `pickle` calls `__getstate__()` (or `__reduce_ex__(4)`) to extract serializable state, and `__setstate__(state)` on unpickling (skipping `__init__`!). With `__slots__`, Python 3.11+ handles `__getstate__` automatically; in custom classes you can exclude unpickleable locks/sockets via `__getstate__`.

### Q60: Why does `isinstance(True, bool)` and `isinstance(True, int)` both return `True`, and how do you check for a strict `int`?
**Answer**: Because `bool` subclasses `int`. Check `type(x) is int` (exact type) or `isinstance(x, int) and not isinstance(x, bool)`.

### Q61: What is `gc.set_debug(gc.DEBUG_LEAK)` used for?
**Answer**: It instructs CPython's cyclic GC to print unreachable objects and uncollectable cycles to `sys.stderr` during debugging—helpful for diagnosing C-extension reference leaks.

### Q62: When should you prefer composition over inheritance?
**Answer**: Prefer **composition** ("has-a") whenever you want to swap implementations at runtime, avoid fragile base-class coupling, or combine multiple behaviors without MRO complexity; reserve **inheritance** ("is-a") for true polymorphic hierarchies and lightweight cooperative mixins.


---

## 🛡️ Deep Dive: Thread-Safe Singleton Metaclass & Transparent Proxy (`__getattr__` / `__setattr__`)

### 1. Double-Checked Locking Singleton Metaclass (Thread-Safe)
If you must enforce a single instance per process (e.g., hardware driver or connection registry), a **Metaclass** with `threading.Lock` ensures `__new__`/`__init__` runs **strictly once** even under concurrent threads:

```python
import threading
from typing import Any


class ThreadSafeSingletonMeta(type):
    _instances: dict[type, Any] = {}
    _lock: threading.Lock = threading.Lock()

    def __call__(cls, *args: Any, **kwargs: Any) -> Any:
        if cls not in cls._instances:
            with cls._lock:
                if cls not in cls._instances:
                    cls._instances[cls] = super().__call__(*args, **kwargs)
        return cls._instances[cls]


class MetricsRegistry(metaclass=ThreadSafeSingletonMeta):
    def __init__(self) -> None:
        self.counters: dict[str, int] = {}


r1 = MetricsRegistry()
r2 = MetricsRegistry()
print("Singleton identity:", r1 is r2)  # True
```

### 2. Transparent Audit Proxy (`__getattr__` + `__setattr__` + `object.__setattr__`)
When wrapping an existing object to log mutations without altering its class, use `object.__setattr__` for internal proxy fields and delegate everything else safely:

```python
from typing import Any


class AuditProxy:
    """Transparent wrapper logging attribute writes on the wrapped target."""

    def __init__(self, target: object) -> None:
        object.__setattr__(self, "_target", target)
        object.__setattr__(self, "_writes", [])

    def __getattr__(self, name: str) -> Any:
        target = object.__getattribute__(self, "_target")
        return getattr(target, name)

    def __setattr__(self, name: str, value: Any) -> None:
        target = object.__getattribute__(self, "_target")
        writes = object.__getattribute__(self, "_writes")
        writes.append((name, value))
        setattr(target, name, value)

    def audit_log(self) -> list[tuple[str, Any]]:
        return list(object.__getattribute__(self, "_writes"))


class Settings:
    timeout = 5

p = AuditProxy(Settings())
p.timeout = 30
print("Target timeout:", p.timeout, "| Audit log:", p.audit_log())
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q63–Q68)

### Q63: Why does `types.MethodType(fn, instance)` bind `self` dynamically at runtime?
**Answer**: `types.MethodType(fn, obj)` creates a bound method wrapper whose `__call__(*args, **kwargs)` invokes `fn(obj, *args, **kwargs)`. It is identical to what `function.__get__(obj, type(obj))` returns.

### Q64: What is the difference between `cls.__bases__` and `cls.__mro__`?
**Answer**: `cls.__bases__` is the tuple of **direct** parent classes listed in `class C(A, B):`. `cls.__mro__` is the full C3-linearized tuple of all ancestors up to `object`.

### Q65: Why does `object.__eq__(a, b)` fall back to `a is b`?
**Answer**: By default, user classes without a custom `__eq__` compare by **object identity** (`id(a) == id(b)`), matching `object.__hash__` (which hashes `id(a)`).

### Q66: What happens if a class defines `__slots__ = ("a",)` and `@functools.cached_property`?
**Answer**: `cached_property` raises `TypeError: No '__dict__' attribute on '...' instance to cache '...' property`, because `cached_property` writes the computed result into `self.__dict__[name]`! Fix: include `"__dict__"` in `__slots__` or use a private slot + `@property`.

### Q67: How does `super()` behave inside a `@dataclass` with `slots=True`?
**Answer**: Python 3.10+ `@dataclass(slots=True)` injects the `__class__` closure cell properly, and `super()` works normally—just remember not to duplicate slot names already defined in a slotted parent class!

### Q68: What is `Py_TPFLAGS_BASETYPE` in CPython C extensions?
**Answer**: Types without `Py_TPFLAGS_BASETYPE` cannot be subclassed in Python (e.g., `bool`, `NoneType`, `function`, `slice`, `range`), raising `TypeError: type 'bool' is not an acceptable base type`.


---

## 🔬 Deep Dive: Inspecting Live `PyObject` C-Headers via `ctypes` & Modern Typing (`Self`, `@override`)

You can verify `PyObject.ob_refcnt` and `ob_type` directly in memory on 64-bit CPython using `ctypes` (read-only inspection—never mutate raw refcounts in production!):

```python
import ctypes
from typing import Self, final, override


class PyObjectHeader(ctypes.Structure):
    _fields_ = [
        ("ob_refcnt", ctypes.c_ssize_t),
        ("ob_type", ctypes.c_void_p),
    ]


sample = ["a", "b", "c"]
hdr = PyObjectHeader.from_address(id(sample))
print(f"Live ob_refcnt={hdr.ob_refcnt} | ob_type=0x{hdr.ob_type:x} (id(list)=0x{id(list):x})")


class BaseBuilder:
    def __init__(self) -> None:
        self._steps: list[str] = []

    def add_step(self, step: str) -> Self:
        # typing.Self (PEP 673, 3.11+) preserves subclass return type in fluent APIs!
        self._steps.append(step)
        return self

    def build(self) -> list[str]:
        return list(self._steps)


@final
class SqlQueryBuilder(BaseBuilder):
    @override  # PEP 698 (3.12+): type checkers error if parent method is renamed/removed!
    def build(self) -> list[str]:
        return [*super().build(), "LIMIT 100"]


qb = SqlQueryBuilder().add_step("SELECT * FROM events").add_step("WHERE ok = 1")
print("Fluent SQL steps:", qb.build())
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q69–Q72)

### Q69: What does `@typing.final` do at runtime vs static analysis?
**Answer**: At static analysis time (`mypy`/`pyright`), `@final` forbids subclassing a class or overriding a method. At runtime, it simply sets `__final__ = True` without raising `TypeError` (zero runtime enforcement overhead).

### Q70: What is `typing.Self` (PEP 673, Python 3.11+), and what problem does it solve?
**Answer**: Before `Self`, fluent builder methods (`def set_timeout(self, t: int) -> BaseBuilder:`) returned the *base* type, causing type checkers to reject subclass-specific chained calls! Returning `Self` automatically binds to the concrete subclass type.

### Q71: Why does `@typing.override` (PEP 698, Python 3.12+) prevent silent refactoring bugs?
**Answer**: If a parent class renames or deletes a method, `@override` on the subclass method makes `mypy`/`pyright` flag an error immediately instead of silently leaving a dead, uncalled method in the subclass.

### Q72: What is the difference between `object.__repr__` and `object.__str__` when neither is overridden?
**Answer**: `object.__repr__` returns `<module.ClassName object at 0x...>`, and `object.__str__` delegates directly to `self.__repr__()`.


---

## 🔌 Deep Dive: `__init_subclass__` Plugin Registry & `WeakKeyDictionary` Metadata

Using `__init_subclass__` (PEP 487) + `weakref.WeakKeyDictionary` lets you build extensible plugin architectures and per-instance metadata stores with **zero** metaclass conflicts and **zero** memory leaks:

```python
from __future__ import annotations
from typing import Any, ClassVar
import weakref


class ExporterPlugin:
    """Base plugin class auto-registering concrete subclasses by format_name."""
    _registry: ClassVar[dict[str, type[ExporterPlugin]]] = {}

    def __init_subclass__(cls, *, format_name: str | None = None, **kwargs: Any) -> None:
        super().__init_subclass__(**kwargs)
        if format_name is not None:
            if format_name in ExporterPlugin._registry:
                raise ValueError(f"Duplicate exporter format: {format_name!r}")
            ExporterPlugin._registry[format_name] = cls

    @classmethod
    def create(cls, format_name: str) -> ExporterPlugin:
        target = cls._registry.get(format_name)
        if target is None:
            raise KeyError(f"Unknown exporter: {format_name!r}")
        return target()


class ParquetExporter(ExporterPlugin, format_name="parquet"):
    pass


class CsvExporter(ExporterPlugin, format_name="csv"):
    pass


# Per-instance metadata that auto-evicts when instance is GC'd
_instance_tags: weakref.WeakKeyDictionary[object, str] = weakref.WeakKeyDictionary()
exp = ExporterPlugin.create("parquet")
_instance_tags[exp] = "high-priority"
print("Registered:", list(ExporterPlugin._registry), "| Tag:", _instance_tags[exp])
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q73–Q75)

### Q73: Why is `WeakKeyDictionary` ideal for attaching metadata to third-party objects or `@lru_cache` per-instance?
**Answer**: Entries in `WeakKeyDictionary` are removed automatically as soon as the key object's reference count drops to 0—preventing memory leaks without modifying the third-party class.

### Q74: What happens if a subclass overrides `__eq__` without `@dataclass(eq=False)`?
**Answer**: In Python, overriding `__eq__` sets `__hash__ = None` on that subclass unless `__hash__` is also explicitly defined, making instances unhashable.

### Q75: How does `super()` work if a class has no explicit base class (`class Foo:`)?
**Answer**: Every class in Python 3 implicitly inherits from `object`, so `Foo.__mro__ == (Foo, object)` and `super().__init__()` calls `object.__init__(self)`.


---

## 📋 Quick-Reference: Python Data Model Dunder Triggers

| Syntax / Built-in | Triggered Dunder Method | CPython Slot / Fast Path | Important Edge Case |
| :--- | :--- | :--- | :--- |
| `obj.attr` | `__getattribute__` $\to$ `__getattr__` | `tp_getattro` / `LOAD_ATTR_SLOT` | Data descriptors beat `obj.__dict__` |
| `obj.attr = val` | `__setattr__` | `tp_setattro` | Use `object.__setattr__` inside `__setattr__` |
| `len(obj)` | `__len__` | `sq_length` / `mp_length` | Must return `>= 0` `int`; used by `bool(obj)` |
| `bool(obj)` / `if obj:` | `__bool__` $\to$ `__len__` | `nb_bool` | Must return `bool` (`True`/`False`) |
| `a == b` | `__eq__` | `tp_richcompare` | Return `NotImplemented` for unknown types |
| `hash(obj)` | `__hash__` | `tp_hash` | Defining `__eq__` sets `__hash__ = None` |
| `with obj as x:` | `__enter__` / `__exit__` | `BEFORE_WITH` / `WITH_EXCEPT_START` | Truthy `__exit__` suppresses exceptions |
| `cls(*args)` | `Meta.__call__` $\to$ `__new__` $\to$ `__init__` | `tp_call` | `__init__` skipped if `__new__` returns other type |
| `repr(obj)` | `__repr__` | `tp_repr` | Guard cyclic graphs with `@recursive_repr()` |


---

## 📋 Quick-Reference: Key `PyTypeObject.tp_flags` Bitmasks

| Flag | Meaning in CPython | Impact on Python Code |
| :--- | :--- | :--- |
| `Py_TPFLAGS_BASETYPE` | Type can be subclassed | Absent on `bool`, `NoneType`, `range`, `slice` |
| `Py_TPFLAGS_HAVE_GC` | Participates in cyclic GC | Prepends `PyGC_Head` (16 bytes) |
| `Py_TPFLAGS_IMMUTABLETYPE` | Type attributes cannot be mutated (3.10+) | Protects `int`/`str`/`list` in free-threaded `3.13t` |
| `Py_TPFLAGS_MAPPING` | Treated as mapping by `match`/`case` | Enables `case {"k": v}:` structural matching |
| `Py_TPFLAGS_SEQUENCE` | Treated as sequence by `match`/`case` | Enables `case [a, *b]:` (unset on `str`/`bytes`) |
