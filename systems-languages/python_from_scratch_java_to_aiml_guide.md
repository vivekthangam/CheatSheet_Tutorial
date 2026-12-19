| [🏠 Back to Home](../README.md) | [🐍 CPython & ML Internals](python_master_guide.md) | [☕ Core Java Guide](../java-core/java_master_guide.md) | [🤖 AI & GenAI Guide](../ai-algorithms/ai_genai_master_guide.md) |
| :--- | :--- | :--- | :--- |

# 🐍 Python From Scratch to AI/ML: The Complete Java Developer's Handbook

> **Who is this for?** Java developers transitioning to Python for **AI, Machine Learning, Data Engineering, and Modern Backend APIs**. Every concept includes exact **syntax**, **runnable examples**, **detailed explanations**, and **Java-to-Python mental models**.

---

## 📑 Table of Contents

- [1. Java to Python Mental Model](#1-java-to-python-mental-model)
- [2. All 35+ Python Keywords (Complete Reference)](#2-all-35-python-keywords-complete-reference)
- [3. Variables, Data Types, Operators & Control Flow](#3-variables-data-types-operators--control-flow)
- [4. Core Data Structures & Functional Programming (List, Tuple, Set, Dict, Map, Filter)](#4-core-data-structures--functional-programming-list-tuple-set-dict-map-filter)
- [5. Functions, Scope, Decorators, Generators & Context Managers](#5-functions-scope-decorators-generators--context-managers)
- [6. Object-Oriented Programming & All Dunder (Magic) Methods](#6-object-oriented-programming--all-dunder-magic-methods)
- [7. Unique Python Features (Why Python Feels Different from Java)](#7-unique-python-features-why-python-feels-different-from-java)
- [8. File I/O, pathlib, io, CSV & JSON](#8-file-io-pathlib-io-csv--json)
- [9. Essential Libraries for AI/ML & Backend (NumPy, Pandas, Polars, Pydantic, FastAPI, Flask, Django)](#9-essential-libraries-for-aiml--backend-numpy-pandas-polars-pydantic-fastapi-flask-django)
- [10. Data Structures & Algorithms (DSA) in Python](#10-data-structures--algorithms-dsa-in-python)
- [11. Build Systems (Maven/Gradle Equivalents) & Project Folder Structure](#11-build-systems-mavengradle-equivalents--project-folder-structure)
- [12. Unit Testing in Python (pytest & unittest vs JUnit 5)](#12-unit-testing-in-python-pytest--unittest-vs-junit-5)

---

## 1. Java to Python Mental Model

| Concept | Java | Python |
| :--- | :--- | :--- |
| **Execution** | `javac` $\to$ `.class` bytecode $\to$ JVM (JIT) | Source `.py` $\to$ `.pyc` bytecode $\to$ CPython VM |
| **Typing** | Static & Strong (`int x = 5;`) | **Dynamic & Strong** (`x = 5`, type hints optional `x: int = 5`) |
| **Blocks** | Curly braces `{ ... }` and semicolons `;` | **4-space indentation** and colons `:` (no semicolons) |
| **Null** | `null` | `None` (singleton object; check with `is None`) |
| **Instance Ref** | `this` (implicit in methods) | `self` (explicit first parameter in instance methods) |
| **Naming** | `camelCase` methods/vars, `PascalCase` classes | `snake_case` functions/vars, `PascalCase` classes, `UPPER_SNAKE` constants |
| **Error Philosophy** | LBYL (Look Before You Leap) + checked exceptions | **EAFP** (Easier to Ask for Forgiveness than Permission) — all exceptions unchecked |
| **Concurrency** | OS Threads / Virtual Threads (true multi-core) | GIL limits CPU threads; use `multiprocessing` for CPU, `asyncio` for I/O |

---

## 2. All 35+ Python Keywords (Complete Reference)

Python has **35 hard keywords** (cannot be used as variable names) and **4 soft keywords** (`match`, `case`, `type`, `_` — contextual). You can print the exact list in any Python version with `import keyword; print(keyword.kwlist)`.

### 2.1 Values & Boolean Logic
| Keyword | Meaning & Syntax | Example | Java Equivalent |
| :--- | :--- | :--- | :--- |
| `True` / `False` | Boolean literals (capitalized) | `is_valid = True` | `true` / `false` |
| `None` | Singleton null object | `result = None` | `null` |
| `and` | Short-circuit logical AND | `if age >= 18 and has_id:` | `&&` |
| `or` | Short-circuit logical OR | `if is_admin or is_owner:` | `\|\|` |
| `not` | Logical negation | `if not items:` | `!` |
| `in` | Membership test / iteration | `'a' in 'cat'`, `for x in items:` | `.contains()` / `:` in enhanced for |
| `is` | Object identity (same memory address) | `if x is None:` | `==` on object references |

> **Critical Rule**: Always use `==` for value equality (like Java `.equals()`) and `is` ONLY for `None` or singleton identity checks (`x is None`, `x is not None`).

### 2.2 Control Flow & Exception Handling
| Keyword | Meaning & Syntax | Example | Java Equivalent |
| :--- | :--- | :--- | :--- |
| `if` / `elif` / `else` | Conditional branching | `if x > 0: ... elif x == 0: ... else: ...` | `if` / `else if` / `else` |
| `for` | Iterates over any iterable | `for item in items:` | `for (T item : items)` |
| `while` | Loop while condition is truthy | `while count > 0:` | `while (count > 0)` |
| `break` | Exit nearest enclosing loop | `if found: break` | `break` |
| `continue` | Skip to next loop iteration | `if skip: continue` | `continue` |
| `pass` | No-op placeholder (empty block) | `def todo(): pass` | `{}` (empty block) |
| `try` / `except` | Catch exceptions | `try: ... except ValueError as e:` | `try` / `catch` |
| `finally` | Always runs after `try`/`except` | `finally: conn.close()` | `finally` |
| `raise` | Throw an exception | `raise ValueError("Invalid age")` | `throw new IllegalArgumentException(...)` |
| `assert` | Debug sanity check (`AssertionError`) | `assert len(x) > 0, "Empty"` | `assert` |
| `with` | Context manager (auto-cleanup) | `with open("a.txt") as f:` | `try (var f = ...)` |

### 2.3 Functions, Classes & Modules
| Keyword | Meaning & Syntax | Example | Java Equivalent |
| :--- | :--- | :--- | :--- |
| `def` | Define a function or method | `def add(a: int, b: int) -> int:` | Method declaration |
| `return` | Return value from function | `return a + b` | `return` |
| `lambda` | Anonymous single-expression function | `sq = lambda x: x * x` | `x -> x * x` |
| `yield` | Produce value lazily (generator) | `yield item` | Lazy `Iterator` / `Stream` |
| `class` | Define a class | `class User(BaseModel):` | `class User` |
| `import` | Import a module | `import math` | `import` |
| `from` | Import specific symbols or `yield from` | `from pathlib import Path` | `import pkg.Class;` |
| `as` | Alias an import, exception, or `with` target | `import pandas as pd` | No direct alias |

### 2.4 Scope, Deletion & Async
| Keyword | Meaning & Syntax | Example | Java Equivalent |
| :--- | :--- | :--- | :--- |
| `global` | Bind name to module-level variable | `global counter; counter += 1` | `static` field mutation |
| `nonlocal` | Bind name to enclosing closure variable | `nonlocal count; count += 1` | Mutable wrapper in lambda |
| `del` | Unbind variable, delete list index/dict key | `del cache["k"]`, `del items[0]` | `map.remove("k")` |
| `async` | Declare a coroutine function / `async for`/`with` | `async def fetch():` | `CompletableFuture` / async |
| `await` | Suspend coroutine until awaitable resolves | `data = await client.get(url)` | `.join()` inside async |

### 2.5 Soft Keywords (Python 3.10+ / 3.12+)
| Soft Keyword | Meaning & Syntax | Example |
| :--- | :--- | :--- |
| `match` / `case` | Structural pattern matching (3.10+) | `match status: case 200: ... case _:` |
| `type` | Type alias statement (3.12+) | `type Vector = list[float]` |
| `_` | Wildcard in `match`/`case` or throwaway var | `for _ in range(5):` |

---

## 3. Variables, Data Types, Operators & Control Flow

### 3.1 Variables & Unpacking
Variables in Python are **labels (references) bound to objects** in memory — there is no primitive vs reference split like Java `int` vs `Integer`.

```python
# Dynamic binding + optional type hints (enforced by mypy/pyright, not runtime)
name: str = "Alice"
age: int = 30
pi: float = 3.14159
is_active: bool = True

# Arbitrary precision integers (no int/long overflow like Java!)
huge_number = 10 ** 50  # Works natively without BigInteger

# Multiple assignment & swapping without a temp variable
x, y = 10, 20
x, y = y, x  # x=20, y=10

# Extended unpacking with *
first, *middle, last = [1, 2, 3, 4, 5]
# first=1, middle=[2, 3, 4], last=5

# Walrus operator (:=) — assign and evaluate in one expression (Python 3.8+)
lines = ["hello", "world", ""]
while (line := lines.pop(0)):
    print(f"Processing: {line}")
```

### 3.2 Strings & F-Strings
Python strings (`str`) are immutable Unicode sequences. **f-strings** (formatted string literals) are the standard way to format strings:

```python
model = "Llama-3"
accuracy = 0.94567

# f-strings with format specifiers
print(f"Model={model}, Acc={accuracy:.2%}")     # Model=Llama-3, Acc=94.57%
print(f"{model = }")                           # Debug print: model = 'Llama-3'

# Slicing: string[start:stop:step]
s = "PythonML"
print(s[0:6])    # "Python"
print(s[-2:])    # "ML" (negative indices count from the end!)
print(s[::-1])   # "LMnohtyP" (reverse string)

# Common methods
csv_line = "  alice, bob , charlie  "
parts = [p.strip().title() for p in csv_line.split(",")]  # ['Alice', 'Bob', 'Charlie']
joined = " | ".join(parts)                                # 'Alice | Bob | Charlie'
```

### 3.3 Loops & Control Flow
Notice that Python's `for` loop is always a **for-each** loop over an iterable. To get indices, use `enumerate()`, and to loop over two sequences in parallel, use `zip()`.

```python
# 1. range(start, stop, step) — stop is exclusive
for i in range(0, 10, 2):
    print(i, end=" ")  # 0 2 4 6 8

# 2. enumerate() — replaces Java's for (int i = 0; i < list.size(); i++)
fruits = ["apple", "banana", "cherry"]
for idx, fruit in enumerate(fruits, start=1):
    print(f"{idx}. {fruit}")

# 3. zip() — iterate multiple collections in lockstep
names = ["Alice", "Bob"]
scores = [95, 88]
for name, score in zip(names, scores, strict=True):
    print(f"{name}: {score}")

# 4. for...else — 'else' runs ONLY if the loop did NOT hit 'break'
for n in [2, 4, 6]:
    if n % 2 != 0:
        print("Found odd!")
        break
else:
    print("All numbers were even.")  # This executes!

# 5. Ternary expression
status = "Adult" if age >= 18 else "Minor"

# 6. Structural Pattern Matching (Python 3.10+)
def handle_event(event: dict) -> str:
    match event:
        case {"type": "click", "x": x, "y": y} if x >= 0:
            return f"Clicked at ({x}, {y})"
        case {"type": "keypress", "key": key}:
            return f"Pressed {key}"
        case _:
            return "Unknown event"
```

---

## 4. Core Data Structures & Functional Programming (List, Tuple, Set, Dict, Map, Filter)

### 4.1 Quick Comparison with Java
| Python Type | Mutable? | Ordered? | Unique? | Java Equivalent | Literal Syntax |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `list` | Yes | Yes | No | `ArrayList<Object>` | `[1, 2, 3]` |
| `tuple` | **No** | Yes | No | `List.of(...)` / Record | `(1, 2, 3)` |
| `set` | Yes | No | **Yes** | `HashSet<Object>` | `{1, 2, 3}` |
| `dict` | Yes | Yes (3.7+) | Keys unique | `LinkedHashMap<K, V>` | `{"a": 1}` |

### 4.2 Lists (`list`)
```python
nums = [10, 20, 30]
nums.append(40)          # O(1) amortized -> [10, 20, 30, 40]
nums.extend([50, 60])    # Appends all items -> [10, 20, 30, 40, 50, 60]
nums.insert(1, 15)       # O(n) -> [10, 15, 20, 30, 40, 50, 60]
last = nums.pop()        # O(1) removes & returns 60
nums.remove(15)          # Removes first occurrence of 15

# Sorting: .sort() mutates in-place; sorted() returns a new list
words = ["pear", "apple", "fig"]
by_len = sorted(words, key=lambda w: len(w), reverse=True)  # ['apple', 'pear', 'fig']
```

### 4.3 Tuples (`tuple`)
Tuples are immutable, lighter in memory than lists, and hashable (can be used as `dict` keys or `set` elements if their items are hashable).

```python
point = (3, 4)          # Parentheses optional: point = 3, 4
single = (42,)          # Trailing comma REQUIRED for 1-element tuple!
x, y = point            # Tuple unpacking

# NamedTuple — lightweight immutable record
from typing import NamedTuple

class Coordinate(NamedTuple):
    lat: float
    lon: float

nyc = Coordinate(40.7128, -74.0060)
print(nyc.lat, nyc[1])  # Supports both attribute & index access
```

### 4.4 Sets (`set` & `frozenset`)
```python
a = {1, 2, 3, 4}
b = {3, 4, 5, 6}
empty_set = set()        # Note: {} creates an empty dict, NOT a set!

print(a | b)  # Union: {1, 2, 3, 4, 5, 6}
print(a & b)  # Intersection: {3, 4}
print(a - b)  # Difference: {1, 2}
print(a ^ b)  # Symmetric diff: {1, 2, 5, 6}
```

### 4.5 Dictionaries (`dict`) & `collections`
```python
user = {"name": "Alice", "role": "ML Engineer"}
role = user.get("role", "Guest")     # Safe lookup (avoids KeyError)
user["level"] = "Senior"             # Insert or update

for k, v in user.items():
    print(f"{k} -> {v}")

# collections powerhouses
from collections import Counter, defaultdict, deque

counts = Counter("abracadabra")      # Counter({'a': 5, 'b': 2, 'r': 2, 'c': 1, 'd': 1})
print(counts.most_common(2))         # [('a', 5), ('b', 2)]

groups = defaultdict(list)           # Auto-initializes missing keys with []
groups["ai"].append("PyTorch")

queue = deque([1, 2, 3])             # O(1) append/pop on BOTH ends (use for BFS!)
queue.appendleft(0)
queue.popleft()
```

### 4.6 Comprehensions vs `map()` / `filter()` / `reduce()`
Python developers generally prefer **comprehensions** over `map()`/`filter()` for readability, though both are important to know.

```python
nums = [1, 2, 3, 4, 5, 6]

# List comprehension: [expression for item in iterable if condition]
even_squares = [n ** 2 for n in nums if n % 2 == 0]  # [4, 16, 36]

# Dict comprehension
square_map = {n: n ** 2 for n in nums if n <= 4}     # {1: 1, 2: 4, 3: 9, 4: 16}

# Set comprehension
unique_mods = {n % 3 for n in nums}                  # {0, 1, 2}

# Functional equivalents: map() and filter() return lazy iterators!
mapped = list(map(lambda n: n * 10, nums))           # [10, 20, 30, 40, 50, 60]
filtered = list(filter(lambda n: n % 2 == 0, nums))  # [2, 4, 6]

from functools import reduce
product = reduce(lambda acc, x: acc * x, [1, 2, 3, 4], 1)  # 24

# Built-in aggregations
has_even = any(n % 2 == 0 for n in nums)  # True (short-circuits!)
all_pos = all(n > 0 for n in nums)        # True
```

---

## 5. Functions, Scope, Decorators, Generators & Context Managers

### 5.1 Parameters: `*args`, `**kwargs`, Positional-Only & Keyword-Only
```python
def train_model(
    dataset: str,          # Positional or keyword
    /,                     # Everything BEFORE / is positional-only
    epochs: int = 10,      # Default value (NEVER use mutable defaults like [] or {}!)
    *args: float,          # Extra positional args collected as a tuple
    lr: float = 1e-3,      # Everything AFTER *args (or *) is keyword-only
    **kwargs: str          # Extra keyword args collected as a dict
) -> dict:
    return {"dataset": dataset, "epochs": epochs, "args": args, "lr": lr, "meta": kwargs}

res = train_model("imagenet", 20, 0.1, 0.2, lr=0.001, optimizer="adamw")
```

> **Classic Trap (Mutable Default Argument)**:
> `def add_item(item, bucket=[]):` shares the **same list** across all function calls! Always use `bucket: list | None = None` and `if bucket is None: bucket = []`.

### 5.2 Decorators (Like Java Annotations + AOP Proxies)
Functions in Python are first-class objects. A decorator is a function that wraps another function to add behavior (logging, timing, caching, auth) without modifying its body.

```python
import time
from functools import wraps, lru_cache

def timer(func):
    @wraps(func)  # Preserves func.__name__ and docstring
    def wrapper(*args, **kwargs):
        start = time.perf_counter()
        result = func(*args, **kwargs)
        elapsed = time.perf_counter() - start
        print(f"[TIMER] {func.__name__} took {elapsed:.4f}s")
        return result
    return wrapper

@timer
@lru_cache(maxsize=128)  # Built-in memoization!
def fib(n: int) -> int:
    return n if n < 2 else fib(n - 1) + fib(n - 2)
```

### 5.3 Generators (`yield`) — Lazy $O(1)$ Memory Streaming
Instead of building a huge list in memory, a generator yields one item at a time and pauses execution state between calls.

```python
def read_large_log(path: str):
    with open(path, "r", encoding="utf-8") as f:
        for line in f:
            if "ERROR" in line:
                yield line.strip()  # Lazily yields matching lines

# Generator expression (uses parentheses instead of brackets)
squares_gen = (x * x for x in range(1_000_000))  # Takes ~200 bytes of RAM!
print(next(squares_gen))  # 0
print(next(squares_gen))  # 1
```

### 5.4 Context Managers (`with`)
Replaces Java's `try-with-resources` (`AutoCloseable`). Guarantees cleanup even if an exception is raised.

```python
from contextlib import contextmanager

@contextmanager
def managed_resource(name: str):
    print(f"Acquiring {name}")
    try:
        yield name.upper()
    finally:
        print(f"Releasing {name}")

with managed_resource("gpu_lock") as res:
    print(f"Using {res}")
```

---

## 6. Object-Oriented Programming & All Dunder (Magic) Methods

In Python, operators like `+`, `len()`, `[]`, `==`, `in`, and `()` delegate to **dunder (double-underscore) methods** on the object's class.

### 6.1 Classes, `@dataclass`, `ABC` & `Protocol`
```python
from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from typing import Protocol

# 1. Dataclass (replaces Java POJOs / Records / Lombok @Data)
@dataclass(frozen=True, slots=True)  # Immutable + memory-efficient __slots__
class EmbeddingVector:
    id: str
    values: tuple[float, ...]
    tags: list[str] = field(default_factory=list)

# 2. Structural Subtyping (Duck Typing with static checking via Protocol)
class Predictor(Protocol):
    def predict(self, x: list[float]) -> float: ...

# 3. Abstract Base Class (Nominal inheritance, like Java abstract class)
class BaseModel(ABC):
    @abstractmethod
    def fit(self, data: list[float]) -> None: ...
```

### 6.2 Complete Dunder Methods Catalog

| Dunder Method | Triggered By | Purpose & Example |
| :--- | :--- | :--- |
| `__init__(self, ...)` | `Obj(...)` | Instance initializer (not allocator) |
| `__new__(cls, ...)` | `Obj(...)` | Allocates object before `__init__` (Singletons, immutables) |
| `__str__(self)` | `str(obj)`, `print(obj)` | Human-readable string (like Java `toString()`) |
| `__repr__(self)` | `repr(obj)`, debugger | Unambiguous developer string (`Vector(1, 2)`) |
| `__len__(self)` | `len(obj)` | Container length |
| `__getitem__(self, key)` | `obj[key]`, slicing | Indexing / slicing / iteration fallback |
| `__setitem__(self, key, val)` | `obj[key] = val` | Mutable item assignment |
| `__contains__(self, item)` | `item in obj` | Membership check |
| `__iter__(self)` / `__next__(self)` | `for x in obj`, `next()` | Iterator protocol |
| `__call__(self, *args)` | `obj(*args)` | Makes an instance callable like a function (used in PyTorch `nn.Module`!) |
| `__eq__(self, other)` | `a == b` | Value equality (like Java `equals()`) |
| `__hash__(self)` | `hash(a)`, `dict`/`set` key | Hash code (like Java `hashCode()`) |
| `__lt__`, `__le__`, `__gt__`, `__ge__` | `<`, `<=`, `>`, `>=` | Ordering (use `@functools.total_ordering` to derive all from `__eq__` + `__lt__`) |
| `__add__`, `__sub__`, `__mul__`, `__matmul__` | `+`, `-`, `*`, `@` | Operator overloading (used heavily in NumPy/PyTorch!) |
| `__enter__` / `__exit__` | `with obj as x:` | Context manager setup & teardown |
| `__bool__(self)` | `if obj:`, `bool(obj)` | Truthiness check |
| `__slots__` | Class attribute | Replaces per-instance `__dict__` with fixed C-array (saves ~40-60% RAM) |

#### Runnable Dunder Example: Custom `Vector` Class
```python
class Vector:
    __slots__ = ("x", "y")  # Memory optimization: no per-instance __dict__

    def __init__(self, x: float, y: float) -> None:
        self.x = x
        self.y = y

    def __repr__(self) -> str:
        return f"Vector({self.x!r}, {self.y!r})"

    def __add__(self, other: "Vector") -> "Vector":
        if not isinstance(other, Vector):
            return NotImplemented
        return Vector(self.x + other.x, self.y + other.y)

    def __eq__(self, other: object) -> bool:
        if not isinstance(other, Vector):
            return NotImplemented
        return self.x == other.x and self.y == other.y

    def __len__(self) -> int:
        return 2

    def __getitem__(self, idx: int) -> float:
        return (self.x, self.y)[idx]

    def __call__(self, scale: float) -> "Vector":
        return Vector(self.x * scale, self.y * scale)

v1 = Vector(1, 2)
v2 = Vector(3, 4)
print(v1 + v2)   # Vector(4, 6)
print(v1(10))    # Vector(10, 20) — instance called like a function!
```

---

## 7. Unique Python Features (Why Python Feels Different from Java)

1. **Duck Typing ("If it walks like a duck and quacks like a duck...")**: No interface implementation required. Any object with `.read()` works anywhere a file-like object is expected. Use `typing.Protocol` for static safety.
2. **EAFP vs LBYL**: Instead of `if key in d: val = d[key]` (LBYL), Python idioms favor `try: val = d[key] except KeyError: ...` or `d.get(key)`.
3. **Multiple Inheritance & C3 Linearization (MRO)**: Python classes can inherit from multiple parents; `ClassName.__mro__` defines the deterministic lookup order (`super()` follows MRO, not just direct parent).
4. **Everything is a First-Class Object**: Functions, classes, modules, and types (`int`, `str`) are runtime objects that can be passed as arguments, stored in dicts, or inspected.
5. **Truthiness**: Empty containers (`[]`, `{}`, `set()`, `""`), `0`, `0.0`, and `None` evaluate to `False` in `if` statements. Idiomatic check: `if not items:` instead of `if len(items) == 0:`.
6. **The GIL (Global Interpreter Lock)**: Only one thread executes Python bytecode at a time in standard CPython.
   - **I/O-bound** (API calls, DB queries): use `asyncio` or `concurrent.futures.ThreadPoolExecutor`.
   - **CPU-bound** (data parsing, training): use `concurrent.futures.ProcessPoolExecutor` or C-extensions (NumPy/PyTorch release the GIL!).

---

## 8. File I/O, `pathlib`, `io`, CSV & JSON

### 8.1 `pathlib.Path` (Modern Replacement for `os.path` & `java.nio.file.Path`)
```python
from pathlib import Path

base = Path(".") / "data" / "raw"
base.mkdir(parents=True, exist_ok=True)

file_path = base / "notes.txt"
file_path.write_text("Hello Python!\nLine 2", encoding="utf-8")
content = file_path.read_text(encoding="utf-8")

# Find all markdown files recursively
md_files = list(Path(".").rglob("*.md"))
print(f"Found {len(md_files)} markdown files, suffix={file_path.suffix}, stem={file_path.stem}")
```

### 8.2 Reading/Writing Files, `io.StringIO`, CSV & JSON
```python
import csv
import io
import json

# 1. Standard file I/O
with open("output.txt", "w", encoding="utf-8") as f:
    f.write("row1\nrow2\n")

# 2. In-memory file streams (io.StringIO / io.BytesIO)
buf = io.StringIO("id,name,score\n1,Alice,95\n2,Bob,88\n")
reader = csv.DictReader(buf)
rows = list(reader)  # [{'id': '1', 'name': 'Alice', 'score': '95'}, ...]

# Writing CSV
with open("scores.csv", "w", newline="", encoding="utf-8") as f:
    writer = csv.DictWriter(f, fieldnames=["id", "name", "score"])
    writer.writeheader()
    writer.writerows(rows)

# 3. JSON
payload = {"model": "gpt", "layers": [128, 256]}
json_str = json.dumps(payload, indent=2)
parsed = json.loads(json_str)
```

---

## 9. Essential Libraries for AI/ML & Backend (NumPy, Pandas, Polars, Pydantic, FastAPI, Flask, Django)

### 9.1 NumPy (`numpy`) — Numerical Arrays & Vectorization
NumPy stores homogeneous C-contiguous arrays (`ndarray`), executing math in compiled C/Fortran loops 50–100x faster than Python `for` loops.

```python
import numpy as np

a = np.array([[1, 2, 3], [4, 5, 6]], dtype=np.float32)  # shape: (2, 3)
b = np.array([10, 20, 30], dtype=np.float32)            # shape: (3,)

# Broadcasting: b is automatically stretched across rows of a!
c = a + b                # [[11, 22, 33], [14, 25, 36]]
dot = a @ b              # Matrix-vector multiplication -> [140., 320.]
mask = a[a > 3]          # Boolean indexing -> [4., 5., 6.]
print(a.mean(axis=0))    # Column-wise mean -> [2.5, 3.5, 4.5]
```

### 9.2 Pandas (`pandas`) — Tabular Data Analysis
```python
import pandas as pd

df = pd.read_csv("scores.csv")  # Also read_parquet(), read_json(), read_sql()

# Inspection & cleaning
print(df.info(), df.describe())
df["score"] = df["score"].fillna(0).astype(int)

# Filtering & GroupBy
top = df[df["score"] >= 90]
summary = df.groupby("name", as_index=False).agg(avg_score=("score", "mean"))

# Label-based (.loc) vs Position-based (.iloc) indexing
first_row = df.iloc[0]
alice_score = df.loc[df["name"] == "Alice", "score"]
```

### 9.3 Polars (`polars`) — High-Performance Rust DataFrames
Polars uses Apache Arrow memory + Rust multi-threading + **Lazy Query Optimization** (predicate & projection pushdown).

```python
import polars as pl

# Lazy pipeline (doesn't execute until .collect())
q = (
    pl.scan_csv("scores.csv")
    .filter(pl.col("score") >= 80)
    .with_columns((pl.col("score") * 1.1).alias("boosted_score"))
    .group_by("name")
    .agg(pl.col("boosted_score").mean())
)
result_df = q.collect()
```

### 9.4 Pydantic v2 (`pydantic`) — Data Validation & Settings
Think of Pydantic as **Java Bean Validation (`@NotNull`, `@Min`) + Jackson** rolled into one fast Rust-backed (`pydantic-core`) library.

```python
from pydantic import BaseModel, Field, field_validator

class InferenceRequest(BaseModel):
    prompt: str = Field(min_length=1, max_length=2000)
    temperature: float = Field(default=0.7, ge=0.0, le=2.0)
    tags: list[str] = Field(default_factory=list)

    @field_validator("prompt")
    @classmethod
    def strip_prompt(cls, v: str) -> str:
        return v.strip()

req = InferenceRequest(prompt="  Explain Transformers  ", temperature=0.5)
print(req.model_dump_json())  # Serialize to JSON
```

### 9.5 Web Frameworks: FastAPI vs Flask vs Django (vs Spring Boot)

| Feature | **FastAPI** | **Flask** | **Django** | **Spring Boot (Java)** |
| :--- | :--- | :--- | :--- | :--- |
| **Best For** | AI/ML APIs, microservices, async | Small APIs, prototypes | Full-stack apps, admin, ORM | Enterprise monoliths/APIs |
| **Protocol** | ASGI (Async native) | WSGI (Sync by default) | WSGI & ASGI | Servlet / Netty WebFlux |
| **Validation** | Built-in (Pydantic v2) | Manual / Extensions | Django Forms / DRF | Bean Validation + Jackson |
| **OpenAPI Docs** | Auto-generated (`/docs`) | Manual / Extensions | via `drf-spectacular` | via `springdoc-openapi` |
| **ORM** | Bring your own (SQLAlchemy) | Bring your own (SQLAlchemy) | Built-in Django ORM | Spring Data JPA |

#### Minimal Examples Side-by-Side
```python
# --- 1. FastAPI ---
from fastapi import FastAPI, Depends
app = FastAPI()

def get_model_name():
    return "llama-3-8b"

@app.post("/predict")
async def predict(req: InferenceRequest, model: str = Depends(get_model_name)):
    return {"model": model, "prompt": req.prompt}

# --- 2. Flask ---
from flask import Flask, request, jsonify
flask_app = Flask(__name__)

@flask_app.route("/predict", methods=["POST"])
def flask_predict():
    data = request.get_json()
    return jsonify({"received": data})

# --- 3. Django (views.py) ---
from django.http import JsonResponse
def django_predict(request):
    return JsonResponse({"status": "ok"})
```

---

## 10. Data Structures & Algorithms (DSA) in Python

### 10.1 Java $\to$ Python DSA Cheat Sheet
| Java Class | Python Equivalent | Key Operations |
| :--- | :--- | :--- |
| `ArrayList` | `list` | `append()`, `pop()`, `len()` |
| `ArrayDeque` | `collections.deque` | `append()`, `appendleft()`, `popleft()` |
| `HashMap` / `HashSet` | `dict` / `set` | `d[k]`, `k in d`, `d.get(k, 0)` |
| `PriorityQueue` | `heapq` (min-heap) | `heappush(h, x)`, `heappop(h)` (negate values for max-heap!) |
| `Arrays.binarySearch` | `bisect` | `bisect_left(arr, x)`, `bisect_right(arr, x)` |

### 10.2 Idiomatic Python DSA Patterns

```python
from collections import deque, defaultdict
import heapq
from functools import lru_cache

# 1. Two Sum — O(n) Time, O(n) Space
def two_sum(nums: list[int], target: int) -> list[int]:
    seen: dict[int, int] = {}
    for i, num in enumerate(nums):
        if (diff := target - num) in seen:
            return [seen[diff], i]
        seen[num] = i
    return []

# 2. Sliding Window (Longest Substring Without Repeating Characters) — O(n)
def length_of_longest_substring(s: str) -> int:
    last_idx: dict[str, int] = {}
    left = best = 0
    for right, ch in enumerate(s):
        if ch in last_idx and last_idx[ch] >= left:
            left = last_idx[ch] + 1
        last_idx[ch] = right
        best = max(best, right - left + 1)
    return best

# 3. Binary Search — O(log n)
def binary_search(nums: list[int], target: int) -> int:
    lo, hi = 0, len(nums) - 1
    while lo <= hi:
        mid = lo + (hi - lo) // 2
        if nums[mid] == target:
            return mid
        if nums[mid] < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return -1

# 4. Graph BFS (Shortest Path in Unweighted Graph) — O(V + E)
def bfs_shortest_path(graph: dict[int, list[int]], start: int, goal: int) -> int:
    queue = deque([(start, 0)])
    visited = {start}
    while queue:
        node, dist = queue.popleft()
        if node == goal:
            return dist
        for nxt in graph.get(node, []):
            if nxt not in visited:
                visited.add(nxt)
                queue.append((nxt, dist + 1))
    return -1

# 5. Top-K Elements using heapq — O(n log k)
def top_k_frequent(nums: list[int], k: int) -> list[int]:
    from collections import Counter
    counts = Counter(nums)
    return heapq.nlargest(k, counts.keys(), key=counts.__getitem__)

# 6. Dynamic Programming with @lru_cache (Top-Down)
@lru_cache(maxsize=None)
def climb_stairs(n: int) -> int:
    if n <= 2:
        return n
    return climb_stairs(n - 1) + climb_stairs(n - 2)
```

---

## 11. Build Systems (Maven/Gradle Equivalents) & Project Folder Structure

### 11.1 Java Build Tools $\to$ Python Ecosystem Mapping
| Java Concept | Python Modern Equivalent | Purpose |
| :--- | :--- | :--- |
| `pom.xml` / `build.gradle` | **`pyproject.toml`** (PEP 621) | Project metadata, dependencies, build backend, tool config |
| Maven Central | **PyPI** (`pypi.org`) | Public package registry |
| `mvn` / `gradle` CLI | **`uv`** (fastest), **Poetry**, **pip** | Dependency resolution, virtualenvs, building wheels |
| JDK / `.m2` isolation | **Virtual Environment (`.venv/`)** | Per-project isolated Python interpreter + packages |
| Checkstyle + SpotBugs | **`ruff`** | Ultra-fast linter + formatter (replaces flake8, black, isort) |
| `javac` type check | **`mypy`** or **`pyright`** | Static type verification on type hints |

### 11.2 Standard Production `src/` Layout
```text
my-ml-service/
├── pyproject.toml          # Single source of truth (deps, pytest, ruff, build)
├── README.md
├── .gitignore              # Ignore .venv/, __pycache__/, .pytest_cache/, dist/
├── .venv/                  # Local virtual environment (never commit!)
├── src/
│   └── my_ml_service/      # Package root (import my_ml_service)
│       ├── __init__.py
│       ├── main.py         # Entrypoint / FastAPI app
│       ├── models.py       # Pydantic schemas
│       └── pipeline.py     # Business / ML logic
└── tests/
    ├── conftest.py         # Shared pytest fixtures
    └── test_pipeline.py    # Unit & integration tests
```

### 11.3 Essential `uv` / `pip` Commands
```bash
# Modern & Fast (using uv)
uv init my-project && cd my-project
uv add fastapi pandas pydantic
uv add --dev pytest ruff mypy
uv run pytest

# Classic (built-in venv + pip)
python -m venv .venv
# Windows: .venv\Scripts\activate  |  Linux/Mac: source .venv/bin/activate
pip install -e ".[dev]"
pytest
```

---

## 12. Unit Testing in Python (`pytest` & `unittest` vs JUnit 5)

**`pytest`** is the industry standard (far cleaner than built-in `unittest` or JUnit boilerplate — uses plain `assert` statements with rich diff introspection).

| JUnit 5 / Mockito | `pytest` Equivalent |
| :--- | :--- |
| `@Test` | Function starting with `test_` |
| `@BeforeEach` / `@AfterEach` | `@pytest.fixture` (with `yield` for teardown) |
| `@ParameterizedTest` | `@pytest.mark.parametrize("a,b,expected", [...])` |
| `assertThrows(...)` | `with pytest.raises(ValueError):` |
| `@Mock` / `Mockito.when()` | `unittest.mock.patch` / `MagicMock` or `monkeypatch` |

### Complete `pytest` Example (`tests/test_pipeline.py`)
```python
import pytest
from unittest.mock import MagicMock

# Fixture (reusable setup + teardown)
@pytest.fixture
def sample_records():
    data = [{"id": 1, "score": 90}, {"id": 2, "score": 75}]
    yield data
    data.clear()  # Teardown runs after test finishes

# Parameterized test
@pytest.mark.parametrize(
    "raw,expected",
    [
        ("  hello ", "hello"),
        ("PYTHON", "python"),
    ],
)
def test_normalize(raw: str, expected: str):
    assert raw.strip().lower() == expected

# Exception testing
def test_invalid_division():
    with pytest.raises(ZeroDivisionError):
        _ = 1 / 0

# Mocking external dependencies
def test_model_client_mock(monkeypatch):
    mock_client = MagicMock(return_value={"label": "positive", "score": 0.99})
    result = mock_client("Great product!")
    assert result["label"] == "positive"
    mock_client.assert_called_once_with("Great product!")
```
