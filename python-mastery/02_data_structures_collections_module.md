| [⬅️ Module 01: Keywords & Syntax](01_keywords_syntax_variables_control_flow.md) | [🗺️ Roadmap](00_README_learning_roadmap.md) | [Module 03: Functions & Generators ➡️](03_functions_functional_decorators_generators.md) |
| :--- | :--- | :--- |

# 📦 Module 02: Built-In Data Structures, Comprehensions, `collections`, `heapq` & `bisect`

---

## Detailed Plain-English Explanation (Start Here!)

Every program needs ways to group and organize data—whether it's a list of users, a lookup table of prices, or a queue of background jobs. Python gives you four core containers built right into the language, plus specialized tools in the standard library:

- **`list` (Resizable Ordered List)**: Like a shopping list where items stay in order, duplicates are allowed, and you can append, remove, or reorder items anytime.
- **`tuple` (Locked Ordered List)**: Just like a `list`, except **immutable** (cannot be changed after creation). Ideal for fixed records like `(x, y)` coordinates or `(host, port)` pairs.
- **`set` & `frozenset` (Unique-Items Bag)**: Automatically throws away duplicates and lets you check *"is X in here?"* almost instantly (**$O(1)$**—meaning the lookup takes the same tiny time whether there are 10 items or 10 million). `frozenset` is the locked, read-only version.
- **`dict` (Key-Value Lookup Table)**: Like a real-world dictionary or phonebook—you look up a **value** instantly by its unique **key** (e.g., `prices["apple"] = 1.50`), and Python remembers the order you inserted keys.
- **Comprehensions**: Short, readable one-liners for creating a new `list`, `set`, or `dict` by transforming or filtering another collection (e.g., `[n * 2 for n in numbers if n > 0]`).
- **`collections`, `heapq`, and `bisect` (Power Tools)**:
  - `Counter`: Counts how many times each item appears.
  - `defaultdict`: Automatically creates a default value (like `[]` or `0`) when you access a missing key.
  - `deque`: A double-ended queue where adding/removing from **both** the front and back is instant ($O(1)$).
  - `ChainMap`: Searches multiple dictionaries in order without copying them into one big dict.
  - `heapq`: Keeps the smallest item always at index `0` for priority queues.
  - `bisect`: Finds where an item belongs in an already-sorted list using binary search.

> **Need more plain-English definitions?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for quick explanations of terms like Big-O, hashing, and memory layout.

---

## For Java Developers

If you're transitioning from Java's `java.util` Collections Framework (`ArrayList`, `HashMap`, `HashSet`, `ArrayDeque`, `PriorityQueue`), the master table below maps every Java container to its Python equivalent, CPython internal structure, and Big-O guarantees.

## 1. Java Collections Framework (JCF) $\to$ Python Master Map

| Java (`java.util.*`) | Python Built-in / `collections` | Internal Implementation (CPython) | Ordering | Mutable? |
| :--- | :--- | :--- | :--- | :--- |
| `ArrayList<T>` | `list` | Dynamic array of `PyObject*` pointers | Insertion order | Yes |
| `List.of(...)` / `T[]` | `tuple` | Fixed-size array of `PyObject*` pointers | Insertion order | **No** |
| `HashSet<T>` | `set` | Open-addressing hash table | Unordered | Yes |
| `Set.of(...)` | `frozenset` | Immutable open-addressing hash table | Unordered | **No** |
| `HashMap<K,V>` / `LinkedHashMap<K,V>` | `dict` (3.7+) | Compact hash table (dense array + sparse indices) | **Insertion order** | Yes |
| `LinkedHashMap` (LRU/move) | `collections.OrderedDict` | Hash table + doubly-linked list | Insertion + move | Yes |
| `ArrayDeque<T>` / `LinkedList<T>` | `collections.deque` | Doubly-linked list of fixed 64-item blocks | Insertion order | Yes |
| `Map<K, Integer>` (freq) | `collections.Counter` | `dict` subclass specialized for counting | Insertion order | Yes |
| `map.computeIfAbsent(...)` | `collections.defaultdict` | `dict` subclass with `__missing__` hook | Insertion order | Yes |
| Layered `Map` lookup | `collections.ChainMap` | List of `dict` references (no copy!) | Search order | Yes |
| Java `record` (lightweight) | `collections.namedtuple` | Dynamically generated `tuple` subclass | Positional + named | **No** |
| `PriorityQueue<T>` | `heapq` (operates on `list`) | Binary Min-Heap stored in a `list` | Heap property | Yes |
| `Collections.binarySearch` | `bisect` (operates on `list`) | Binary search on sorted `list` | Sorted | N/A |

### Big-O Time Complexity Cheat Sheet (Average / Amortized)

| Operation | `list` | `tuple` | `set` / `frozenset` | `dict` | `collections.deque` |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Index `c[i]` | **$O(1)$** | **$O(1)$** | N/A | **$O(1)$** (by key) | $O(n)$ middle, $O(1)$ ends |
| Append / Push right | **$O(1)$** amort. | N/A | **$O(1)$** (`add`) | **$O(1)$** (`d[k]=v`) | **$O(1)$** (`append`) |
| Prepend / Push left | $O(n)$ (`insert(0,x)`) | N/A | N/A | N/A | **$O(1)$** (`appendleft`) |
| Pop right | **$O(1)$** (`pop()`) | N/A | **$O(1)$** (`pop()`) | **$O(1)$** (`popitem()`) | **$O(1)$** (`pop()`) |
| Pop left / arbitrary | $O(n)$ (`pop(0)`) | N/A | **$O(1)$** (`remove(x)`) | **$O(1)$** (`pop(k)`) | **$O(1)$** (`popleft()`) |
| Membership `x in c` | $O(n)$ | $O(n)$ | **$O(1)$** | **$O(1)$** (keys) | $O(n)$ |
| Slice `c[a:b]` | $O(k)$ | $O(k)$ | N/A | N/A | `itertools.islice` |
| Sort | $O(n \log n)$ (Timsort) | `sorted()` $\to O(n \log n)$ | N/A | N/A | N/A |

---

## 2. Core Built-in Data Structures

### 2.1 `list` — Dynamic Array of Object Pointers

#### Description
A mutable, ordered sequence of heterogeneous object references—equivalent to Java's `ArrayList<Object>`.

#### Internal Architecture (CPython `PyListObject`)
* `list` is **NOT** a linked list! It is a contiguous C array of `PyObject*` pointers (`ob_item`) plus `allocated` capacity and `ob_size` length.
* **Over-allocation**: When `append()` exceeds `allocated`, CPython reallocates using growth formula `new_allocated = newsize + (newsize >> 3) + (3 if newsize < 9 else 6)` (~12.5% growth for large lists, smaller than Java `ArrayList`'s 1.5x to save RAM).
* **Sorting**: `list.sort()` uses **Timsort** (hybrid Merge Sort + Insertion Sort, invented by Tim Peters for Python—also adopted by Java's `Arrays.sort(Object[])`!), guaranteeing $O(n \log n)$ worst-case and $O(n)$ on nearly-sorted data, and it is **stable**.

#### Input/Output (I/O) & Key Methods
* `lst.append(x)` $\to$ `None` (mutates in place; adds single element `x`).
* `lst.extend(iterable)` $\to$ `None` (unpacks `iterable` and appends each item; like Java `addAll`).
* `lst.insert(i, x)` $\to$ `None` ($O(n)$ shift).
* `lst.pop(i=-1)` $\to$ returns removed element (`IndexError` if empty).
* `lst.remove(x)` $\to$ `None` (removes **first** matching value; raises `ValueError` if absent!).
* `lst.sort(*, key=None, reverse=False)` $\to$ `None` (in-place!). Contrast with `sorted(iterable)` $\to$ returns a **new** `list`.
* `lst.copy()` $\to$ shallow copy `list`.

#### Edge Cases
* **Never do `x = lst.sort()` or `x = lst.append(1)`**: Both return `None`! (Java `list.add()` returns `boolean`; Python in-place mutators return `None` to prevent chaining bugs).
* **List multiplication trap**: `grid = [[0] * 3] * 3` creates 3 references to the **same** inner list! Always use `[[0] * 3 for _ in range(3)]`.

```python
# Runnable Example: list operations, Timsort, slicing & traps
tasks = ["deploy", "test", "build"]
tasks.append("lint")
tasks.extend(["docs", "release"])

# In-place sort by length, then alphabetically (tuple key)
tasks.sort(key=lambda s: (len(s), s))
print(f"Sorted tasks: {tasks}")

# Slice assignment (mutates in place, can even resize!)
nums = [1, 2, 3, 4, 5]
nums[1:4] = [20, 30]
print(f"After slice assign: {nums}")  # [1, 20, 30, 5]

# Safe 2D matrix initialization
matrix = [[0] * 3 for _ in range(3)]
matrix[0][1] = 99
print(f"Safe matrix: {matrix}")  # Only row 0 changed
```

---

### 2.2 `tuple` — Immutable Sequence & Structural Record

#### Description
An immutable, ordered sequence of object references. Used both for **fixed-size heterogeneous records** (like an anonymous Java `record`) and for **safe, hashable sequences**.

#### Internal Architecture
* Allocated as a single contiguous C struct (`PyTupleObject` header + `PyObject*` array) with **zero over-allocation**—smaller memory footprint than `list`.
* CPython even caches/reuses small tuples (size 0–20) on a free list for near-instant allocation.

#### Edge Cases
* **Single-element tuple trap**: `(42)` is just the `int` `42`! You **must** include a trailing comma: `(42,)`.
* **Shallow immutability**: A tuple `(1, [2, 3])` cannot have its references reassigned, **but** the mutable list inside it *can* be mutated (`t[1].append(4)`), and such a tuple is **unhashable** (`TypeError` if used as a `dict` key).

```python
# Runnable Example: tuple packing, unpacking, and single-element syntax
empty = ()
single = (42,)          # Trailing comma required!
not_a_tuple = (42)      # int!
print(type(single), type(not_a_tuple))  # <class 'tuple'> <class 'int'>

# Extended iterable unpacking (PEP 3132)
record = ("vikki", "staff-eng", "US", "active", 2026)
name, role, *middle, year = record
print(f"{name=}, {role=}, {middle=}, {year=}")  # middle=['US', 'active']
```

---

### 2.3 `set` & `frozenset` — Hash-Based Unique Collections

#### Description
* `set`: Mutable, unordered collection of **unique, hashable** objects (`HashSet<T>`).
* `frozenset`: Immutable, **hashable** version of `set` (can be used as a `dict` key or nested inside another `set`!).

#### Internal Architecture
* Open-addressing hash table (not separate chaining like Java `HashMap`!). Every element must implement `__hash__` and `__eq__`.

#### Input/Output (I/O) & Set Algebra
* `s.add(x)` $\to$ `None`
* `s.remove(x)` $\to$ `None` (raises `KeyError` if missing) vs `s.discard(x)` $\to$ `None` (silent if missing!).
* `s.pop()` $\to$ removes and returns an arbitrary element (`KeyError` if empty).
* Set math operators (work on `set`/`frozenset`, return new set):
  * Union: `a | b` (`a.union(b)`)
  * Intersection: `a & b` (`a.intersection(b)`)
  * Difference: `a - b` (`a.difference(b)`)
  * Symmetric Difference (XOR): `a ^ b` (`a.symmetric_difference(b)`)
  * Subset / Superset: `a <= b`, `a < b` (proper), `a >= b`

#### Edge Cases
* **`{}` is an empty `dict`, NOT an empty `set`!** Always write `set()` for an empty set.
* `True == 1` and `hash(True) == hash(1)`, so `{1, True}` has length `1` (`{1}`)!

```python
# Runnable Example: set algebra & frozenset as dict key
required_perms = {"read", "write", "deploy"}
user_perms = {"read", "audit"}

missing = required_perms - user_perms
common = required_perms & user_perms
print(f"Missing: {missing}, Common: {common}")

# frozenset is hashable -> valid as dict key (e.g., permission-bundle cache)
role_cache: dict[frozenset[str], str] = {
    frozenset({"read", "write"}): "EDITOR",
    frozenset({"read"}): "VIEWER",
}
print(role_cache[frozenset({"write", "read"})])  # "EDITOR"
```

---

### 2.4 `dict` — Compact Insertion-Ordered Hash Table

#### Description
Mutable mapping from **hashable keys** to arbitrary values. Since Python 3.7 (language spec guarantee), `dict` **preserves insertion order** (combining Java `HashMap` speed with `LinkedHashMap` ordering!).

#### Internal Architecture (PEP 412 / Compact Dict)
Before Python 3.6, `dict` was a single sparse array of `(hash, key, value)` entries (~33% wasted empty slots). Modern CPython splits it into **two arrays**:
1. **`dk_indices`**: A compact sparse integer index array (1, 2, 4, or 8 bytes per slot depending on size).
2. **`dk_entries`**: A dense, contiguous array of `(hash, key, value)` appended in insertion order.
* **Result**: ~20–25% less memory than pre-3.6 dicts, $O(1)$ lookup, and automatic insertion-order iteration!

#### Input/Output (I/O) & Key Methods
* `d[k]` $\to$ value (`KeyError` if missing).
* `d.get(k, default=None)` $\to$ value or `default` (safe lookup).
* `d.setdefault(k, default=None)` $\to$ if `k` missing, inserts `d[k] = default` and returns it (like Java `computeIfAbsent`, **except** `default` is eagerly evaluated!).
* `d.pop(k, default)` $\to$ removes `k` and returns value (`KeyError` if missing and no `default`).
* `d.popitem()` $\to$ removes and returns `(k, v)` in **LIFO** order (last inserted).
* `d.update(other)` $\to$ mutates `d` in place.
* `d1 | d2` / `d1 |= d2` (Python 3.9+): Merge dicts (`d2` wins on key collisions).
* `d.keys()`, `d.values()`, `d.items()` $\to$ **dynamic view objects** (O(1), reflect live mutations to `d`, and `keys()`/`items()` support set-like `&`, `|`, `-`!).

#### Edge Cases
* **Iterating and mutating**: Adding or deleting keys while iterating over `d` raises `RuntimeError: dictionary changed size during iteration`. Iterate over `list(d.keys())` instead.
* **Key equality**: `1 == 1.0 == True` and they share the same hash, so `{1: "a", 1.0: "b"}` has 1 key (`1`) with value `"b"`.

```python
# Runnable Example: dict views, merge operator, and safe lookups
defaults = {"timeout": 30, "retries": 3, "env": "prod"}
overrides = {"timeout": 5, "debug": True}

# Non-mutating merge (Python 3.9+)
config = defaults | overrides
print(f"Merged config: {config}")

# Dynamic view objects reflect updates immediately
keys_view = config.keys()
config["region"] = "us-east-1"
print(f"'region' in live view: {'region' in keys_view}")  # True
```

---

## 3. Comprehensions & Generator Expressions

Comprehensions replace Java's verbose `stream().filter(...).map(...).collect(...)` with concise, C-speed bytecode loops.

| Type | Syntax | Return Type | Memory |
| :--- | :--- | :--- | :--- |
| **List comprehension** | `[expr for x in it if cond]` | `list` | $O(n)$ |
| **Set comprehension** | `{expr for x in it if cond}` | `set` | $O(n)$ |
| **Dict comprehension** | `{k: v for x in it if cond}` | `dict` | $O(n)$ |
| **Generator expression** | `(expr for x in it if cond)` | `generator` | **$O(1)$** (lazy!) |

#### Edge Cases
* **Filter vs. Ternary placement**:
  * Filter (skips items): `[x for x in nums if x > 0]` (`if` at the **end**).
  * Transform (maps every item): `[x if x > 0 else 0 for x in nums]` (`if/else` **before** `for`).
* **Scope isolation**: Loop variables inside `[x for x in range(5)]` do **not** leak into the enclosing scope (fixed in Python 3).

```python
# Runnable Example: Comprehensions vs Java Streams
raw_users = [
    {"id": 1, "name": "Alice", "active": True},
    {"id": 2, "name": "Bob", "active": False},
    {"id": 3, "name": "Charlie", "active": True},
]

# Dict comprehension: active users indexed by id
active_by_id = {u["id"]: u["name"].upper() for u in raw_users if u["active"]}
print(active_by_id)  # {1: 'ALICE', 3: 'CHARLIE'}

# Nested comprehension: flatten 2D matrix (outer loop first, inner loop second!)
matrix = [[1, 2], [3, 4], [5, 6]]
flat = [cell for row in matrix for cell in row]
print(flat)  # [1, 2, 3, 4, 5, 6]
```

---

## 4. The `collections` Module (Complete Deep Dive)

For every class below, we compare **"Without `collections` (Pure Python)"** vs. **"With `collections`"**, explain its internal mechanics, Big-O performance, Java equivalent, and edge cases.

---

### 4.1 `collections.Counter`

* **Description**: A `dict` subclass for counting hashable objects (multiset / bag).
* **I/O**: `Counter(iterable_or_mapping)` $\to$ `Counter[T]`. Missing keys return `0` (does **not** insert the key!).
* **Java Equivalent**: `Map<T, Long>` via `Collectors.groupingBy(Function.identity(), Collectors.counting())` or `map.merge(k, 1, Integer::sum)`.
* **Key Methods**: `.most_common(n)` (uses `heapq.nlargest` internally for $O(m \log n)$!), `.elements()`, `.total()` (Python 3.10+), arithmetic `+`, `-` (drops $\le 0$ counts!), `&` (min), `|` (max).

#### Without `collections` vs. With `collections`
```python
from collections import Counter

logs = ["INFO", "ERROR", "INFO", "WARN", "ERROR", "ERROR"]

# WITHOUT collections (manual dict)
counts_manual: dict[str, int] = {}
for level in logs:
    counts_manual[level] = counts_manual.get(level, 0) + 1

# WITH collections.Counter (C-accelerated loop in CPython!)
counts = Counter(logs)
print(counts.most_common(2))       # [('ERROR', 3), ('INFO', 2)]
print(counts["CRITICAL"])          # 0 (no KeyError, and NOT added to dict!)
print(counts.total())              # 6
```

#### Edge Cases
* `Counter` allows `0` or negative counts when updated via `.subtract()` or direct assignment, **but** binary `+` and `-` drop non-positive counts. Unary `+c` strips zero/negative entries.

---

### 4.2 `collections.defaultdict`

* **Description**: A `dict` subclass that calls a `default_factory()` zero-arg callable whenever a missing key is accessed via `d[k]`, automatically inserting and returning the generated default.
* **I/O**: `defaultdict(default_factory, ...)` $\to$ `defaultdict[K, V]`.
* **Java Equivalent**: `map.computeIfAbsent(k, _ -> new ArrayList<>())`.
* **Internals**: Overrides `__missing__(self, key)`. Notice `d.get(k)` does **NOT** trigger `default_factory`—only `d[k]` does!

#### Without `collections` vs. With `collections`
```python
from collections import defaultdict

events = [("auth", 200), ("billing", 500), ("auth", 401), ("billing", 200)]

# WITHOUT collections (setdefault evaluates [] on EVERY iteration, even when key exists!)
grouped_manual: dict[str, list[int]] = {}
for svc, code in events:
    grouped_manual.setdefault(svc, []).append(code)

# WITH defaultdict (factory only runs when key is missing)
grouped: defaultdict[str, list[int]] = defaultdict(list)
for svc, code in events:
    grouped[svc].append(code)

print(dict(grouped))  # {'auth': [200, 401], 'billing': [500, 200]}
```

#### Edge Cases
* **Accidental mutation on read**: Simply checking `if dd["unknown"]:` inserts `"unknown": []` into `dd`! Use `"unknown" in dd` or `dd.get("unknown")` for read-only checks.
* `default_factory` takes **zero arguments**: for a constant like `100`, pass `lambda: 100` (not `100`).

---

### 4.3 `collections.deque`

* **Description**: Double-ended queue supporting **$O(1)$** `append`, `appendleft`, `pop`, and `popleft` from either end. Supports optional `maxlen` for a fixed-size **bounded circular buffer**.
* **I/O**: `deque(iterable=(), maxlen=None)`.
* **Java Equivalent**: `ArrayDeque<T>` (unbounded) or Guava `EvictingQueue` (when `maxlen` is set).
* **Internals**: Implemented in C as a **doubly-linked list of fixed-size 64-element pointer blocks**. Why blocks instead of per-node linked list? Better CPU cache locality and far less pointer overhead, while keeping $O(1)$ ends!
* **Big-O**: $O(1)$ at both ends; $O(n)$ indexing in the middle (`d[n//2]`); $O(k)$ `rotate(k)`.

#### Without `collections` vs. With `collections`
```python
from collections import deque

# WITHOUT collections: list.pop(0) shifts ALL N elements -> O(N) per pop!
q_bad = [1, 2, 3, 4]
first_bad = q_bad.pop(0)  # O(N)

# WITH collections.deque: O(1) at both ends + bounded ring buffer
recent_logs: deque[str] = deque(maxlen=3)
for i in range(1, 6):
    recent_logs.append(f"log-{i}")  # Automatically evicts oldest when > 3!

print(list(recent_logs))  # ['log-3', 'log-4', 'log-5']
recent_logs.rotate(1)     # Right-rotate in C
print(list(recent_logs))  # ['log-5', 'log-3', 'log-4']
```

#### Edge Cases
* `deque` does **not** support slicing (`dq[1:3]` raises `TypeError`). Use `itertools.islice(dq, 1, 3)`.

---

### 4.4 `collections.ChainMap`

* **Description**: Groups multiple `dict`s into a single, updateable **view** without copying data. Lookups search maps sequentially from left to right; writes/deletes affect **only the first map** (`maps[0]`).
* **I/O**: `ChainMap(*maps)` $\to$ `ChainMap[K, V]`.
* **Java Equivalent**: Cascading `Properties` or Spring `Environment` `PropertySource` hierarchy.
* **Big-O**: Lookup is $O(m)$ where $m$ is the number of dicts (typically 2–5). Construction is $O(1)$ (zero-copy!).

#### Without `collections` vs. With `collections`
```python
from collections import ChainMap

defaults = {"timeout": 30, "retries": 3, "host": "localhost"}
env_vars = {"timeout": 10}
cli_args = {"host": "prod.api.internal"}

# WITHOUT collections: merges & copies every dict into new memory
merged = {**defaults, **env_vars, **cli_args}

# WITH ChainMap: zero-copy layered lookup (cli > env > defaults)
cfg = ChainMap(cli_args, env_vars, defaults)
print(cfg["host"], cfg["timeout"], cfg["retries"])  # prod.api.internal 10 3

# Live updates to underlying dicts are reflected immediately!
env_vars["timeout"] = 5
print(cfg["timeout"])  # 5
```

---

### 4.5 `collections.OrderedDict`

* **Description**: A `dict` subclass with explicit order-manipulation methods.
* **Why does `OrderedDict` still exist when Python 3.7+ `dict` is already ordered?**
  1. **`move_to_end(key, last=True)`**: $O(1)$ reordering (essential for LRU caches!).
  2. **`popitem(last=True)`**: Can pop from **either** end (`last=False` pops FIFO/oldest in $O(1)$; `dict.popitem()` only pops LIFO).
  3. **Order-sensitive equality**: `OrderedDict([('a',1), ('b',2)]) == OrderedDict([('b',2), ('a',1)])` is **`False`** (for regular `dict`, it's `True`!).
* **Internals**: Hash table + doubly-linked list of nodes (higher memory than `dict`, but $O(1)$ `move_to_end`).

```python
from collections import OrderedDict

# Classic O(1) LRU Cache pattern in 15 lines
class SimpleLRU:
    def __init__(self, capacity: int) -> None:
        self.capacity = capacity
        self.cache: OrderedDict[str, int] = OrderedDict()

    def get(self, key: str) -> int | None:
        if key not in self.cache:
            return None
        self.cache.move_to_end(key)  # Mark as recently used: O(1)
        return self.cache[key]

    def put(self, key: str, value: int) -> None:
        if key in self.cache:
            self.cache.move_to_end(key)
        self.cache[key] = value
        if len(self.cache) > self.capacity:
            self.cache.popitem(last=False)  # Evict oldest (FIFO): O(1)


lru = SimpleLRU(2)
lru.put("a", 1); lru.put("b", 2)
_ = lru.get("a")     # "a" becomes MRU, "b" becomes LRU
lru.put("c", 3)      # Evicts "b"
print(list(lru.cache.keys()))  # ['a', 'c']
```

---

### 4.6 `collections.namedtuple` (and `typing.NamedTuple`)

* **Description**: Factory function that generates a lightweight, immutable `tuple` subclass with named fields (readable via `obj.field` *and* `obj[0]`).
* **Java Equivalent**: `public record Point(double x, double y) {}`.
* **Modern Alternative**: `typing.NamedTuple` (supports type annotations, defaults, and methods cleanly) or `@dataclass(frozen=True, slots=True)`.

```python
from collections import namedtuple
from typing import NamedTuple

# Classic collections.namedtuple
Point = namedtuple("Point", ["x", "y"], defaults=[0, 0])
p1 = Point(3, 4)
print(p1.x, p1[1], p1._asdict())  # 3 4 {'x': 3, 'y': 4}

# Typed modern equivalent (typing.NamedTuple)
class MetricEvent(NamedTuple):
    service: str
    latency_ms: float
    status: int = 200


ev = MetricEvent("checkout", 12.4)
print(ev._replace(status=500))  # Returns new immutable instance
```

---

### 4.7 `collections.UserDict`, `UserList`, `UserString`

* **Description**: Pure-Python wrapper classes around `dict`, `list`, and `str` designed specifically for **subclassing**.
* **Why NOT subclass `dict` or `list` directly?**
  * In CPython, built-in `dict` and `list` methods implemented in C (like `dict.update()` or `list.extend()`) **bypass overridden Python methods** (`__setitem__`, `__getitem__`)!
  * `UserDict` stores the real dictionary in `self.data` and routes all operations cleanly through Python's `__setitem__`/`__getitem__`.

```python
from collections import UserDict


class UpperKeyDict(UserDict):
    """Automatically uppercases all string keys on insert AND update()."""

    def __setitem__(self, key: str, value) -> None:
        super().__setitem__(key.upper() if isinstance(key, str) else key, value)


d = UpperKeyDict({"host": "localhost"})
d.update({"port": 8080})  # Works properly! Direct `dict` subclass would skip __setitem__!
print(d)  # {'HOST': 'localhost', 'PORT': 8080}
```

---

## 5. `heapq` (Priority Queue) & `bisect` (Binary Search)

### 5.1 `heapq` — Binary Min-Heap on a `list`

* **Description**: Provides min-heap operations directly on a standard Python `list` (`heap[0]` is always the **smallest** element).
* **Java Equivalent**: `java.util.PriorityQueue<T>`.
* **Big-O**: `heapify(lst)` is **$O(n)$**; `heappush` / `heappop` are **$O(\log n)$**; `nlargest(k, it)` / `nsmallest(k, it)` are $O(n \log k)$.
* **Max-Heap Trick**: `heapq` only has a min-heap! For numbers, negate values (`-x`). For objects, store tuples `(-priority, tie_breaker_id, obj)` (tie-breaker prevents `TypeError` when comparing unorderable objects!).

```python
import heapq

# Build heap in O(N)
nums = [40, 10, 30, 20, 5]
heapq.heapify(nums)
heapq.heappush(nums, 2)
print(heapq.heappop(nums))         # 2 (smallest)
print(heapq.nlargest(2, nums))     # [40, 30]
```

### 5.2 `bisect` — Binary Search on Sorted `list`

* **Description**: $O(\log n)$ binary search and sorted insertion on a sorted `list`.
* **Java Equivalent**: `Collections.binarySearch` / `TreeSet.ceiling`.
* **Key Functions**:
  * `bisect_left(a, x, key=None)`: Leftmost index where `x` can be inserted to keep `a` sorted.
  * `bisect_right(a, x, key=None)` (alias `bisect`): Rightmost index after existing `x` entries.
  * `insort_left` / `insort_right`: Finds index in $O(\log n)$ and inserts in $O(n)$.

```python
import bisect

# Classic grade / latency bucket lookup in O(log N)
breakpoints = [50, 100, 250, 500]  # ms
labels = ["FAST", "OK", "SLOW", "CRITICAL", "TIMEOUT"]

for latency in [25, 100, 300, 999]:
    idx = bisect.bisect_right(breakpoints, latency)
    print(f"{latency}ms -> {labels[idx]}")
```

---

## 6. Final Real-Time Project: High-Throughput Rate Limiter, LRU Cache & API Telemetry Aggregator

Let's combine **every major tool** from Module 02 (`deque(maxlen=...)`, `OrderedDict`, `Counter`, `defaultdict`, `ChainMap`, `heapq`, `bisect`, `NamedTuple`, comprehensions) into a real-time API gateway telemetry & protection engine.

### How It Works
1. **`ChainMap`**: Resolves per-endpoint rate-limit config (`endpoint_overrides > global_defaults`) with zero dict copying.
2. **`deque`**: Sliding-window rate limiter per client IP (`O(1)` eviction of expired timestamps).
3. **`OrderedDict`**: Custom `O(1)` LRU response cache with hit/miss tracking.
4. **`Counter` & `defaultdict`**: Aggregates HTTP status codes and per-endpoint latencies.
5. **`heapq` & `bisect`**: Extracts Top-K slowest endpoints and classifies latencies into SLA buckets.

```python
"""
Module 02 Capstone: Real-Time API Gateway Rate Limiter, LRU Cache & Telemetry Engine
Demonstrates: deque, OrderedDict, Counter, defaultdict, ChainMap, NamedTuple, heapq, bisect.
"""
import bisect
import heapq
from collections import ChainMap, Counter, OrderedDict, defaultdict, deque
from typing import NamedTuple


class RequestEvent(NamedTuple):
    timestamp: float
    client_ip: str
    endpoint: str
    latency_ms: float
    status: int
    cache_key: str | None = None


class SlidingWindowRateLimiter:
    """O(1) amortized sliding-window rate limiter using collections.deque."""

    def __init__(self) -> None:
        self._windows: defaultdict[str, deque[float]] = defaultdict(deque)

    def allow(self, key: str, now: float, limit: int, window_sec: float) -> bool:
        q = self._windows[key]
        cutoff = now - window_sec
        # Evict expired timestamps from left in O(1) each
        while q and q[0] <= cutoff:
            q.popleft()
        if len(q) >= limit:
            return False
        q.append(now)
        return True


class LRUResponseCache:
    """O(1) bounded LRU cache backed by collections.OrderedDict."""

    def __init__(self, capacity: int = 3) -> None:
        self.capacity = capacity
        self._store: OrderedDict[str, str] = OrderedDict()
        self.hits = 0
        self.misses = 0

    def get(self, key: str) -> str | None:
        if key not in self._store:
            self.misses += 1
            return None
        self.hits += 1
        self._store.move_to_end(key)
        return self._store[key]

    def put(self, key: str, payload: str) -> None:
        if key in self._store:
            self._store.move_to_end(key)
        self._store[key] = payload
        if len(self._store) > self.capacity:
            self._store.popitem(last=False)


class GatewayTelemetryEngine:
    SLA_BUCKETS = [50.0, 150.0, 500.0]
    SLA_LABELS = ["P50_FAST", "ACCEPTABLE", "SLOW", "CRITICAL"]

    def __init__(self) -> None:
        self.global_cfg = {"rate_limit": 3, "window_sec": 10.0}
        self.endpoint_overrides: dict[str, dict[str, float | int]] = {
            "/api/search": {"rate_limit": 2},
        }
        self.limiter = SlidingWindowRateLimiter()
        self.cache = LRUResponseCache(capacity=2)
        self.status_counts: Counter[int] = Counter()
        self.latencies_by_ep: defaultdict[str, list[float]] = defaultdict(list)
        self.sla_counts: Counter[str] = Counter()
        self.recent_alerts: deque[str] = deque(maxlen=5)

    def _get_config(self, endpoint: str) -> ChainMap:
        override = self.endpoint_overrides.get(endpoint, {})
        return ChainMap(override, self.global_cfg)

    def ingest(self, ev: RequestEvent) -> str:
        cfg = self._get_config(ev.endpoint)
        allowed = self.limiter.allow(
            key=f"{ev.client_ip}:{ev.endpoint}",
            now=ev.timestamp,
            limit=int(cfg["rate_limit"]),
            window_sec=float(cfg["window_sec"]),
        )
        if not allowed:
            self.status_counts[429] += 1
            self.recent_alerts.append(f"429 {ev.client_ip} -> {ev.endpoint} @ {ev.timestamp}")
            return "429_RATE_LIMITED"

        # Cache lookup simulation
        if ev.cache_key and self.cache.get(ev.cache_key) is not None:
            self.status_counts[200] += 1
            return "200_CACHE_HIT"

        if ev.cache_key:
            self.cache.put(ev.cache_key, f"cached:{ev.endpoint}")

        self.status_counts[ev.status] += 1
        self.latencies_by_ep[ev.endpoint].append(ev.latency_ms)

        bucket_idx = bisect.bisect_right(self.SLA_BUCKETS, ev.latency_ms)
        self.sla_counts[self.SLA_LABELS[bucket_idx]] += 1
        return f"{ev.status}_PROCESSED"

    def top_slowest_endpoints(self, k: int = 2) -> list[tuple[float, str]]:
        # Build (avg_latency, endpoint) and extract Top-K via heapq.nlargest
        averages = [
            (round(sum(vals) / len(vals), 2), ep)
            for ep, vals in self.latencies_by_ep.items()
        ]
        return heapq.nlargest(k, averages)


if __name__ == "__main__":
    engine = GatewayTelemetryEngine()
    stream = [
        RequestEvent(1.0, "10.0.0.1", "/api/search", 120.0, 200, "q=python"),
        RequestEvent(2.0, "10.0.0.1", "/api/search", 180.0, 200, "q=java"),
        RequestEvent(3.0, "10.0.0.1", "/api/search", 45.0, 200, "q=python"),  # Exceeds limit=2!
        RequestEvent(4.0, "10.0.0.2", "/api/checkout", 620.0, 500),
        RequestEvent(5.0, "10.0.0.1", "/api/search", 20.0, 200, "q=java"),    # Still within 10s window -> 429
        RequestEvent(12.5, "10.0.0.1", "/api/search", 15.0, 200, "q=java"),   # Window slid -> allowed & cache hit!
    ]

    for event in stream:
        outcome = engine.ingest(event)
        print(f"t={event.timestamp:>4} | {event.endpoint:<14} | {outcome}")

    print("\n--- Telemetry Report ---")
    print(f"Status Counts : {dict(engine.status_counts)}")
    print(f"SLA Buckets   : {dict(engine.sla_counts)}")
    print(f"Top Slowest   : {engine.top_slowest_endpoints(2)}")
    print(f"Cache Stats   : hits={engine.cache.hits}, misses={engine.cache.misses}")
    print(f"Recent Alerts : {list(engine.recent_alerts)}")

```

---

## 🔬 Low-Level CPython Internals: Lists, Tuples, Compact Dicts, Sets & Heaps

Choosing the right container in Python requires knowing not just Big-O time complexity, but **memory layout, allocation formulas, probing strategies, and cache locality** inside CPython (`Objects/listobject.c`, `Objects/dictobject.c`, `Objects/setobject.c`, `Modules/_collectionsmodule.c`).

### 1. `PyListObject`: Dynamic Pointer Array & Over-Allocation Formula

A Python `list` is **not** a linked list and **not** a contiguous array of values—it is a contiguous C array of `PyObject*` **pointers** (`ob_item`).

```c
// Simplified from CPython Include/cpython/listobject.h
typedef struct {
    PyObject_VAR_HEAD       // ob_refcnt, ob_type, ob_size (current length)
    PyObject **ob_item;     // Pointer to heap-allocated array of PyObject*
    Py_ssize_t allocated;   // Allocated capacity in slots (>= ob_size)
} PyListObject;
```

**Exact CPython Over-Allocation Growth Formula (`list_resize` in `Objects/listobject.c`)**:
When `ob_size` exceeds `allocated`, CPython does **not** double capacity (2x). Instead, it grows by roughly **12.5%** (`newsize >> 3`) plus a small constant:
```c
new_allocated = ((size_t)newsize + (newsize >> 3) + 6) & ~(size_t)3;
// (For newsize < 9, adds 3 instead of 6, rounded to multiple of 4)
// Sequence of allocated capacities: 0, 4, 8, 16, 24, 32, 40, 52, 64, 76, ...
```

- **Why ~12.5% instead of 2x?** Still achieves **amortized $O(1)$** `append()`, while wasting at most ~12.5% memory on large lists instead of up to 50%!
- **Shrinking**: `pop()` only shrinks `ob_item` if `ob_size < allocated / 2`. `list.clear()` frees `ob_item` and resets `allocated = 0`.
- **Memory Cost**: Each element adds **8 bytes** (a `PyObject*` pointer) to `ob_item`, *plus* the heap size of the referenced `PyObject` itself (e.g., 28 bytes per `int`). For 1,000,000 ints, a `list` uses ~8 MB for pointers + ~28 MB for `PyLongObject`s = ~36 MB (vs 8 MB for an `array('q')` or `numpy.int64` array).

```python
import sys

lst = []
prev_bytes = sys.getsizeof(lst)
print(f"len=0     -> {prev_bytes} bytes")
for i in range(1, 70):
    lst.append(i)
    cur_bytes = sys.getsizeof(lst)
    if cur_bytes != prev_bytes:
        slots = (cur_bytes - 56) // 8  # 56-byte PyListObject header on 64-bit CPython
        print(f"len={i:<5} -> {cur_bytes} bytes (allocated ~{slots} slots)")
        prev_bytes = cur_bytes
```

---

### 2. `PyTupleObject`: Fixed-Size `PyVarObject` & Freelists

Unlike `list`, a `tuple` stores its `PyObject*` array **inline** at the end of the `PyTupleObject` struct—only **one** heap allocation instead of two (`PyListObject` + `ob_item`)!

```c
typedef struct {
    PyObject_VAR_HEAD
    PyObject *ob_item[1];   // Inline array of pointers, zero over-allocation!
} PyTupleObject;
```

- **Tuple Freelist**: CPython caches destroyed tuples of length `1..20` in a per-interpreter freelist (`PyTuple_MAXSAVESIZE = 20`, up to 2,000 tuples per size). Creating and discarding small tuples `(a, b)` in tight loops often hits the freelist with **zero `malloc` calls**.
- **Empty Tuple Singleton**: `()` is a permanent immortal singleton (`tuple() is ()` is `True`).
- **Compiler Constant Folding**: Tuple literals of constants `(1, 2, "a")` are stored pre-built in `co_consts` (`LOAD_CONST`), whereas `[1, 2, "a"]` must allocate a fresh list on every execution (`BUILD_LIST`).

---

### 3. `PyDictObject`: Compact Hash Table (`dk_indices` + `dk_entries`) & Open Addressing

Before Python 3.6, `dict` was a sparse hash table wasting ~66% of its memory on empty slots. Modern CPython (3.6+) uses **Raymond Hettinger's Compact Dict** (`Objects/dictobject.c`), splitting storage into two arrays:

1. **`dk_indices`**: A compact array of **signed integers** (`int8_t`, `int16_t`, `int32_t`, or `int64_t` depending on table size) mapping hash slots to indices in `dk_entries`. Empty slots hold `DKIX_EMPTY (-1)`; deleted slots hold `DKIX_DUMMY (-2)`.
2. **`dk_entries`**: A dense array of `PyDictKeyEntry` structs appended **in insertion order**!

```c
typedef struct {
    Py_hash_t me_hash;      // Cached 64-bit hash (avoids re-hashing keys on resize!)
    PyObject *me_key;
    PyObject *me_value;     // NULL in split/key-sharing dicts (stored in dk_values)
} PyDictKeyEntry;
```

**Why this is a masterpiece of systems engineering**:
- **30–40% less memory**: For a dict with < 128 entries, `dk_indices` uses `int8_t` (1 byte per slot instead of 24 bytes per empty entry!).
- **Insertion order for free**: Iterating a `dict` simply scans `dk_entries` sequentially in L1-cache-friendly contiguous memory.
- **Open-Addressing Probing Algorithm**:
  When slot `i = hash & mask` collides, CPython does **not** use simple linear probing (`i + 1`), which clusters on sequential keys. It uses **pseudo-random probing** driven by upper hash bits (`perturb`):
  ```c
  size_t i = (size_t)hash & mask;
  for (size_t perturb = (size_t)hash; ; perturb >>= 5) {
      // Check dk_indices[i] ...
      i = (i * 5 + perturb + 1) & mask;
  }
  ```
- **Load Factor & Resizing**: A dict resizes when `dk_entries` reaches **2/3 (`66.7%`)** of `dk_size` (typically doubling, or quadrupling for small dicts).
- **PEP 412 Key-Sharing Dictionaries**: Instances of the same class (`class User: def __init__(self, id, name): ...`) share a single `PyDictKeysObject` for `self.__dict__`, storing only their own `dk_values` array! Adding an instance attribute *outside* `__init__` (or deleting one) breaks key-sharing and materializes a private dict.
- **Hash-DoS Protection (`PYTHONHASHSEED`)**: Since Python 3.3, `str` and `bytes` hashes use **SipHash-1-3** seeded with a random per-process secret at startup (`PYTHONHASHSEED=random`), preventing attackers from crafting HTTP/JSON keys that collide into $O(n^2)$ lookup storms.

---

### 4. `PySetObject`: 60% Load Factor & Hybrid Linear/Random Probing

A `set` is **not** a `dict` with `None` values—it has its own optimized `PySetObject` (`Objects/setobject.c`):
- Uses a flat `setentry` table (`key` + `hash`) with a **60% max load factor** (`3/5`).
- On collision, CPython probes **9 consecutive linear slots** (`LINEAR_PROBES = 9`) first to exploit CPU cache lines before falling back to the `perturb >>= 5` pseudo-random probe!
- `set` does **not** preserve insertion order because it has no separate dense `dk_entries` array.

---

### 5. `collections.deque`: Blocked Doubly-Linked List (`BLOCKLEN = 64`)

A `deque` is implemented in C (`Modules/_collectionsmodule.c`) as a **doubly-linked list of fixed-size 64-pointer blocks**:
- Each block holds up to **64 `PyObject*` pointers** plus `leftlink` and `rightlink` pointers.
- `append()`, `appendleft()`, `pop()`, `popleft()` are **$O(1)$** with minimal pointer chasing (64 items per cache-friendly block).
- **Trap**: Indexing the middle (`dq[len(dq) // 2]`) is **$O(n)$** (walking blocks from the nearest end), whereas `list[i]` is $O(1)$.

---

### 6. `heapq`: Binary Min-Heap Array Invariants

`heapq` operates directly on a standard Python `list` in-place using 0-indexed binary heap invariants:
- Parent of `i`: `(i - 1) // 2`
- Left child of `i`: `2 * i + 1`
- Right child of `i`: `2 * i + 2`
- Invariant: `heap[k] <= heap[2*k + 1]` and `heap[k] <= heap[2*k + 2]` for all `k`.
- **`heapq.heapify(items)` is $O(n)$** (Floyd's bottom-up sift-down from `n // 2 - 1` down to `0`), **not** $O(n \log n)$! Calling `heappush` $n$ times is $O(n \log n)$ and slower.

---

### 7. `dis` Bytecode Disassembly: Comprehensions (PEP 709) & Container Ops

```python
import dis

def build_structures(n: int):
    squares = [i * i for i in range(n)]
    lookup = {i: i * i for i in range(n)}
    return squares, lookup

dis.dis(build_structures)
```
In **Python 3.12+ (PEP 709)**, comprehensions are **inlined** into `build_structures` using `LIST_APPEND` and `MAP_ADD` without `MAKE_FUNCTION` or `CALL` frame allocation. In Python 3.11 and earlier, each comprehension created a separate `<listcomp>` / `<dictcomp>` code object and called it as a function.

---

### 8. GIL, `Py_BEGIN_CRITICAL_SECTION`, & Free-Threaded 3.13t/3.14t Concurrency

In standard CPython (with GIL), single-bytecode container mutations like `lst.append(x)` or `d[k] = v` cannot interleave mid-C-function (unless `__hash__` or `__eq__` is a custom Python method that drops the GIL!).
In **free-threaded Python 3.13t/3.14t (`--disable-gil`)**:
- `list`, `dict`, and `set` methods acquire per-object critical sections (`Py_BEGIN_CRITICAL_SECTION`) so CPython's internal `ob_item` / `dk_entries` pointers never segfault under concurrent threads.
- **HOWEVER**, read-modify-write compound operations like:
  ```python
  if key not in counts:   # Thread A and B both see True!
      counts[key] = 0
  counts[key] += 1        # Lost update!
  ```
  are **NOT** thread-safe in either GIL or `--disable-gil` builds! Always use `threading.Lock` when multiple threads read-and-mutate shared containers.

---

## 🚨 Production War Room: Edge-Case Labs & Real-World RCAs

### Incident #1: `RuntimeError: dictionary changed size during iteration` in Cache Eviction
- **Severity**: P1 (Background cleaner thread crashing every 10 minutes)
- **Symptoms**: An in-memory TTL cache sweeper crashed intermittently with `RuntimeError: dictionary changed size during iteration`.
- **Root Cause Analysis**:
  The sweeper iterated `for key, entry in cache.items():` and called `del cache[key]` inside the loop. `dict_items` iterator checks `dk_entries` version (`ma_version_tag` / `used` count) on every `iternext`. Deleting or inserting a key mutates the dict size and immediately raises `RuntimeError`.
- **Exact Fix**: Snapshot keys first (`for key in list(cache):`) or build a list of expired keys then delete:
  ```python
  expired = [k for k, v in cache.items() if v.expires_at < now]
  for k in expired:
      cache.pop(k, None)
  ```

---

### Incident #2: `defaultdict(list)` Memory Leak from Read-Only Lookups
- **Severity**: P1 (Worker RSS growing to 16 GB OOMKill)
- **Symptoms**: A feature-flag / metrics aggregator using `user_tags = defaultdict(list)` leaked gigabytes of empty `[]` lists even for read-only lookups!
- **Root Cause Analysis**:
  Accessing `user_tags[unknown_id]` via `[]` (`__getitem__`) triggers `__missing__(unknown_id)`, which **inserts `unknown_id: []` into the dict**! Millions of one-off bot user IDs were checked via `if user_tags[uid]:` instead of `user_tags.get(uid)`.
- **Exact Fix**: Use `.get(uid)` (or `uid in user_tags`) for read-only checks; `[]` on `defaultdict` is a *mutating* operation.

---

### Incident #3: `heapq` Crash (`TypeError: '<' not supported between instances of 'dict' and 'dict'`)
- **Severity**: P1 (Job scheduler crashed whenever two jobs had the exact same timestamp)
- **Symptoms**: `heapq.heappush(pq, (run_at, job_dict))` worked for weeks, then crashed with `TypeError` during a traffic spike.
- **Root Cause Analysis**:
  Python compares tuples element-by-element. As long as all `run_at` timestamps were unique, Python never compared `job_dict`. The moment two jobs shared the exact same `run_at`, Python compared `job_dict_1 < job_dict_2`, raising `TypeError`!
- **Exact Fix**: Always insert a monotonic tie-breaker (`itertools.count()`) as the second tuple element:
  ```python
  import heapq, itertools

  seq = itertools.count()
  pq = []
  heapq.heappush(pq, (100.0, next(seq), {"job": "a"}))
  heapq.heappush(pq, (100.0, next(seq), {"job": "b"}))  # Safe! Never compares dicts
  ```

---

### Incident #4: `[[0] * cols] * rows` Aliased Matrix Corruption
- **Severity**: P2 (Game/ML grid state corrupted across all rows)
- **Symptoms**: Updating `grid[0][2] = 9` caused `grid[1][2]`, `grid[2][2]`, ..., `grid[N-1][2]` to all become `9`!
- **Root Cause Analysis**:
  `[inner_list] * rows` duplicates the **pointer** to the *same* `inner_list` `PyListObject`, not deep copies of it.
- **Exact Fix**: Always use a list comprehension for nested mutable containers:
  ```python
  grid = [[0] * cols for _ in range(rows)]
  ```

---

### Incident #5: `dict` Tombstone Bloat After Millions of Insert-and-Delete Cycles
- **Severity**: P2 (High memory footprint & degraded lookup latency in long-lived session store)
- **Symptoms**: A long-lived `sessions` dict held only 5,000 active keys, yet `sys.getsizeof(sessions)` was 48 MB!
- **Root Cause Analysis**:
  Deleting keys from a `dict` replaces their `dk_indices` slots with `DKIX_DUMMY` (`-2`) tombstones without shrinking `dk_entries` or `dk_indices` until the next growth resize! If keys are churned in steady state without triggering a resize, tombstones and sparse `dk_entries` holes accumulate. (Note: CPython 3.6+ compacts `dk_entries` only when `dk_usable == 0` triggers `dictresize`).
- **Exact Fix**: Periodically rebuild long-lived high-churn dicts (`sessions = dict(sessions)`) or use `cachetools.TTLCache` / Redis.

---

### Incident #6: `deque(maxlen=N)` Silently Dropping Critical Audit Events
- **Severity**: P2 (Missing audit trail entries during burst traffic)
- **Symptoms**: Bounded `deque(maxlen=1000)` silently evicted the oldest unread audit events when burst volume exceeded 1,000 items before the flusher ran.
- **Root Cause Analysis**:
  `deque(maxlen=N)` is a ring buffer by design: `append()` never raises `Full`—it silently pops from the opposite end.
- **Exact Fix**: Use `deque(maxlen=N)` only for sliding windows / recent-N telemetry; use `queue.Queue(maxsize=N)` (which blocks or raises `queue.Full`) for lossless producer-consumer pipelines.

---

### Incident #7: `set` / `dict` Lookup Failing for Custom Objects (`__eq__` Without `__hash__`)
- **Severity**: P2 (`TypeError: unhashable type: 'OrderKey'`)
- **Symptoms**: Adding a custom `@dataclass` with `__eq__` to a `set` or using it as a `dict` key raised `TypeError: unhashable type`.
- **Root Cause Analysis**:
  Python's data model sets `__hash__ = None` automatically whenever a class defines `__eq__` without `__hash__`, because equal objects **must** have equal hashes (`a == b => hash(a) == hash(b)`).
- **Exact Fix**: Use `@dataclass(frozen=True, slots=True)` (which auto-generates both `__eq__` and `__hash__` safely from immutable fields), or implement `__hash__` consistent with `__eq__`.

---

### Incident #8: `list.remove(x)` / `x in list` $O(n^2)$ Latency Cliff in Deduplication
- **Severity**: P1 (API endpoint timing out at 30s on 50k-item payload)
- **Symptoms**: Payload deduplication `if item not in seen: seen.append(item)` ran in 2 ms for 500 items, but took 28 seconds for 50,000 items!
- **Root Cause Analysis**:
  `item in seen` on a `list` is $O(n)$ linear scan (`list_contains`), making the loop $O(n^2)$.
- **Exact Fix**: Use `dict.fromkeys(items)` (preserves insertion order in $O(n)$!) or a companion `set` for $O(1)$ membership checks:
  ```python
  # Order-preserving O(n) deduplication for hashable items:
  unique_items = list(dict.fromkeys(items))
  ```

---

## 🎯 Deep Technical Interview & Architecture Q&As (18 Questions)

### Q1: Why is `dict` $O(1)$ average lookup, and when can it degrade to $O(n)$?
**Answer**: `dict` hashes the key (`hash(k) & mask`) and probes `dk_indices`. It degrades to $O(n)$ if many keys produce the exact same hash (e.g., a broken custom `__hash__` returning a constant `return 42`), causing open-addressing probe chains of length $O(n)$.

### Q2: How do `dict.keys()`, `dict.values()`, and `dict.items()` work without copying the dict?
**Answer**: They return lightweight **dynamic view objects** (`dict_keys`, `dict_values`, `dict_items`) that hold a pointer to the underlying `PyDictObject`. They reflect mutations immediately in $O(1)$ memory, and `dict_keys` / `dict_items` (when values are hashable) support set operations (`&`, `|`, `-`, `^`).

### Q3: What is the difference between `list.sort()` and `sorted(iterable)`?
**Answer**:
- `list.sort()` mutates the list **in-place** and returns `None` (saving the $O(n)$ list copy). Only works on `list`.
- `sorted(iterable)` accepts **any** iterable (generator, `set`, `dict`, `tuple`) and returns a **new** `list`.
Both use **Powersort** (Python 3.11+, replacing Timsort's merge policy—still stable, adaptive $O(n \log n)$ worst-case, $O(n)$ on nearly-sorted runs).

### Q4: Why is `sorted(items, key=len)` faster than a custom comparator, and how does `functools.cmp_to_key` work?
**Answer**: `key=fn` calls `fn(x)` **once per element** ($O(n)$ calls) and sorts by the cached key array (Decorate-Sort-Undecorate), keeping comparisons in C. A comparator `cmp(a, b)` would be called $O(n \log n)$ times in Python. `cmp_to_key` wraps `cmp` in a lightweight C/Python proxy object whose `__lt__` calls `cmp(self.obj, other.obj) < 0`.

### Q5: How does `collections.ChainMap` differ from merging dicts with `d1 | d2`?
**Answer**: `d1 | d2` (PEP 584) allocates a **new** dict copying all keys/values ($O(n + m)$). `ChainMap(d1, d2)` creates a **zero-copy view** over the underlying dicts ($O(1)$ creation): reads search `d1` then `d2`; writes/deletes mutate **only** `d1` (the first mapping).

### Q6: When should you use `array.array` or `memoryview` instead of `list[int]` or `bytes`?
**Answer**: `list[int]` stores 8-byte pointers to 28-byte `PyLongObject`s (~36 bytes/int). `array('i', ...)` stores raw packed C `int32_t`s (4 bytes/int—**9x smaller**). `memoryview(buf)` lets you slice `bytes`/`bytearray`/`array` in **$O(1)$ zero-copy** without allocating new buffer copies.

### Q7: Why does `bisect.insort()` still take $O(n)$ even though `bisect_left()` is $O(\log n)$?
**Answer**: `bisect_left()` finds the insertion index in $O(\log n)$ binary search, but `list.insert(idx, x)` must shift all subsequent `PyObject*` pointers right by 1 in $O(n)$! For frequent sorted insertions + lookups, use `sortedcontainers.SortedList` ($O(\log n)$).

### Q8: How does `collections.Counter` handle zero and negative counts?
**Answer**: `Counter` is a `dict` subclass. `c[k]` returns `0` for missing keys *without* inserting them (unlike `defaultdict(int)`). `c1 + c2` and `c1 - c2` drop zero/negative counts, whereas `c.subtract(other)` preserves zero and negative counts!

### Q9: What is the difference between `copy.copy()` (shallow) and `copy.deepcopy()`?
**Answer**: `copy.copy(obj)` creates a new outer container but copies **references** to the same inner objects ($O(n)$). `copy.deepcopy(obj)` recursively clones all nested mutable objects, maintaining a `memo` dict (`id(orig) -> clone`) to handle cyclic references (`a.append(a)`).

### Q10: Why can't you use a `list` or `dict` as a `dict` key or `set` element, and how do you freeze nested structures?
**Answer**: Mutable built-ins (`list`, `dict`, `set`) set `__hash__ = None` because mutating them after insertion would change their hash and orphan them in the hash table. Freeze them with `tuple` (for lists), `frozenset` (for sets), or `types.MappingProxyType` / `tuple(sorted(d.items()))` (for dicts).

### Q11: Explain `OrderedDict` vs `dict` in Python 3.7+. Is `OrderedDict` obsolete?
**Answer**: Standard `dict` guarantees insertion order since Python 3.7, and uses ~50% less memory than `OrderedDict`. However, `OrderedDict` is **not** obsolete: (1) `OrderedDict.__eq__` is **order-sensitive** (`od1 == od2` is `False` if key order differs, whereas `dict` ignores order), and (2) `OrderedDict.move_to_end(key, last=False)` and `popitem(last=False)` enable $O(1)$ LRU caches.

### Q12: How does `"".join(parts)` outperform `s += part` in a loop?
**Answer**: `str` is immutable. `s += part` inside a loop may allocate a new string and copy all previous characters on each step ($O(n^2)$ total copies if CPython's refcount=1 `realloc` optimization doesn't fire, e.g., when another variable holds a reference to `s`). `"".join(parts)` performs two fast passes: (1) compute exact total byte length + max PEP 393 char width, (2) allocate once and `memcpy` each part in $O(n)$.

### Q13: What is `frozenset` and why is it faster/safer for constant membership tests?
**Answer**: `frozenset({"GET", "POST", "PUT"})` is an immutable, hashable set. Since Python 3.2+, the peephole optimizer converts `if method in {"GET", "POST", "PUT"}:` into a **compile-time `frozenset` constant** stored in `co_consts`, giving $O(1)$ membership lookup with zero runtime set allocation!

### Q14: How does `set` intersection `s1 & s2` optimize performance in CPython?
**Answer**: CPython's `set_intersection` checks `len(s1) <= len(s2)` and always iterates over the **smaller** set, probing into the larger set in $O(\min(|s_1|, |s_2|))$ average time!

### Q15: What happens when `dict` keys have different types but equal values, like `1`, `1.0`, and `True`?
**Answer**: In Python, `1 == 1.0 == True` AND `hash(1) == hash(1.0) == hash(True) == 1`. Therefore `{1: "int", 1.0: "float", True: "bool"}` produces a **1-key dict**: `{1: "bool"}` (the first key object `1` is kept, and its value is overwritten!).

### Q16: Why does `sys.getsizeof(d)` not include the memory of the keys and values inside `d`?
**Answer**: `sys.getsizeof(container)` returns only the **shallow** byte size of the container struct + its internal pointer/index tables (`ob_item` or `dk_indices`/`dk_entries`). It never recursively traverses referenced `PyObject`s because objects can be shared across multiple containers. Use `tracemalloc` for true total heap attribution.

### Q17: How do `heapq.nlargest(k, iterable)` and `heapq.nsmallest(k, iterable)` work under the hood?
**Answer**: For small `k` relative to `n`, `nlargest(k, it)` maintains a **min-heap of size `k`** in $O(n \log k)$ time and $O(k)$ memory (never sorting all $n$ elements!). If `k == 1`, it delegates to `max(iterable)` in $O(n)$; if `k >= n`, it falls back to `sorted(..., reverse=True)[:k]`.

### Q18: Why is `collections.namedtuple` or `@dataclass(slots=True)` better than a `dict` for fixed-schema records?
**Answer**: A `dict` allocates a hash table (`dk_indices` + `dk_entries`) per record (~232+ bytes empty/small). A `namedtuple` is a compact `tuple` subclass (fixed inline pointers, ~72 bytes for 3 fields), and `@dataclass(slots=True)` uses a fixed-offset `PyObject` slot array (~56 bytes for 3 fields) with $O(1)$ direct memory-offset attribute access instead of hash lookups.


---

## 🧪 Complete Forensics & Benchmark Lab: Containers, Key-Sharing Dicts & `heapq`

Run this self-contained benchmark lab to observe CPython's container internals (`PyListObject` growth, `PyDictObject` resize thresholds, PEP 412 key-sharing, `deque` vs `list`, and `operator.itemgetter` vs `lambda`) on your own hardware:

```python
"""
Module 02 Forensics Lab: Container Memory, Probing & Complexity Benchmarks
Run with: python forensics_02.py
"""
from __future__ import annotations

from collections import deque
import heapq
from operator import itemgetter
import sys
import timeit


def lab_dict_resize_and_key_sharing() -> None:
    print("=== 1. PyDictObject Resize Thresholds (2/3 Load Factor) ===")
    d: dict[int, int] = {}
    prev_sz = sys.getsizeof(d)
    print(f"  len=0     -> {prev_sz} bytes")
    for i in range(1, 200):
        d[i] = i
        cur_sz = sys.getsizeof(d)
        if cur_sz != prev_sz:
            print(f"  len={i:<5} -> {cur_sz} bytes (resized!)")
            prev_sz = cur_sz

    print("\n=== 2. PEP 412 Key-Sharing Instance __dict__ ===")
    class SharedUser:
        def __init__(self, uid: int, role: str) -> None:
            self.uid = uid
            self.role = role

    u1 = SharedUser(1, "admin")
    u2 = SharedUser(2, "viewer")
    print("  u1.__dict__ size (shared):  ", sys.getsizeof(u1.__dict__))
    u2.extra_flag = True  # Breaks PEP 412 key-sharing!
    print("  u2.__dict__ size (unshared):", sys.getsizeof(u2.__dict__))


def lab_deque_vs_list_queue() -> None:
    print("\n=== 3. Queue Benchmark: list.pop(0) O(n) vs deque.popleft() O(1) ===")
    n = 40_000

    def list_queue() -> None:
        q = list(range(n))
        while q:
            q.pop(0)

    def deque_queue() -> None:
        q = deque(range(n))
        while q:
            q.popleft()

    t_list = timeit.timeit(list_queue, number=3)
    t_deque = timeit.timeit(deque_queue, number=3)
    print(f"  list.pop(0)      (N={n}): {t_list:.4f}s")
    print(f"  deque.popleft()  (N={n}): {t_deque:.4f}s (speedup: {t_list / t_deque:.1f}x)")


def lab_itemgetter_vs_lambda() -> None:
    print("\n=== 4. Sorting Key: operator.itemgetter (C) vs lambda (Python) ===")
    rows = [(i, f"user_{i % 100}", (i * 37) % 1000) for i in range(50_000)]

    t_lambda = timeit.timeit(lambda: sorted(rows, key=lambda r: r[2]), number=10)
    t_c = timeit.timeit(lambda: sorted(rows, key=itemgetter(2)), number=10)
    print(f"  lambda r: r[2]   : {t_lambda:.4f}s")
    print(f"  itemgetter(2) (C): {t_c:.4f}s (speedup: {t_lambda / t_c:.2f}x)")


def lab_heapify_vs_heappush() -> None:
    print("\n=== 5. heapify O(n) vs N x heappush O(n log n) ===")
    data = list(range(100_000, 0, -1))

    def via_heapify() -> list[int]:
        h = data.copy()
        heapq.heapify(h)
        return h

    def via_pushes() -> list[int]:
        h: list[int] = []
        for x in data:
            heapq.heappush(h, x)
        return h

    t_heapify = timeit.timeit(via_heapify, number=5)
    t_pushes = timeit.timeit(via_pushes, number=5)
    print(f"  heapq.heapify  : {t_heapify:.4f}s")
    print(f"  N x heappush   : {t_pushes:.4f}s (speedup: {t_pushes / t_heapify:.2f}x)")


if __name__ == "__main__":
    lab_dict_resize_and_key_sharing()
    lab_deque_vs_list_queue()
    lab_itemgetter_vs_lambda()
    lab_heapify_vs_pushes()
```

---

## 🧩 Deep Dive: `collections.abc` Protocols & Custom Production Containers

When building domain-specific containers (like a case-insensitive header dict, a bounded TTL cache, or a read-only configuration view), inherit from **`collections.abc`** (`Mapping`, `MutableMapping`, `Sequence`, `MutableSet`) rather than subclassing `dict` or `list` directly!

**Why avoid subclassing `dict` or `list` directly?**
Built-in C methods (`dict.update()`, `dict.setdefault()`, `dict.__init__()`, `list.extend()`) call C-level functions directly and **bypass** your overridden Python `__setitem__` or `__getitem__`! By contrast, `collections.abc.MutableMapping` implements `.get()`, `.pop()`, `.setdefault()`, `.update()`, `.keys()`, `.items()`, `.values()`, and `.clear()` in terms of your 5 abstract methods (`__getitem__`, `__setitem__`, `__delitem__`, `__iter__`, `__len__`).

```python
from collections import OrderedDict
from collections.abc import Iterator, MutableMapping
import time
from typing import Generic, TypeVar

K = TypeVar("K")
V = TypeVar("V")


class TTLRUCache(MutableMapping[K, V], Generic[K, V]):
    """Production-grade O(1) Bounded LRU + TTL Cache built on OrderedDict + MutableMapping."""

    def __init__(self, maxsize: int = 1024, ttl_sec: float = 60.0) -> None:
        if maxsize <= 0:
            raise ValueError("maxsize must be positive")
        self.maxsize = maxsize
        self.ttl_sec = ttl_sec
        self._store: OrderedDict[K, tuple[V, float]] = OrderedDict()

    def _is_expired(self, expires_at: float) -> bool:
        return time.monotonic() >= expires_at

    def __getitem__(self, key: K) -> V:
        val, expires_at = self._store[key]  # Raises KeyError if missing
        if self._is_expired(expires_at):
            del self._store[key]
            raise KeyError(key)
        self._store.move_to_end(key, last=True)
        return val

    def __setitem__(self, key: K, value: V) -> None:
        expires_at = time.monotonic() + self.ttl_sec
        if key in self._store:
            self._store.move_to_end(key, last=True)
        self._store[key] = (value, expires_at)
        if len(self._store) > self.maxsize:
            self._store.popitem(last=False)  # Evict oldest LRU entry

    def __delitem__(self, key: K) -> None:
        del self._store[key]

    def __iter__(self) -> Iterator[K]:
        now = time.monotonic()
        # Snapshot keys to prevent RuntimeError on lazy expiration cleanup
        for k, (_, exp) in list(self._store.items()):
            if now < exp:
                yield k
            else:
                self._store.pop(k, None)

    def __len__(self) -> int:
        now = time.monotonic()
        expired = [k for k, (_, exp) in self._store.items() if now >= exp]
        for k in expired:
            del self._store[k]
        return len(self._store)
```

---

## 📊 Deep Dive: Powersort / Timsort Stability & Multi-Key Sorting Patterns

Since Python 3.11, CPython's `list.sort()` and `sorted()` use **Powersort** (an optimal merge-tree policy replacing Timsort's heuristic stack invariant, while keeping Timsort's natural-run detection and galloping merge).

**Key Properties**:
1. **Guaranteed Stable**: If two elements compare equal (`key(a) == key(b)`), their original relative order is preserved.
2. **Multi-Key Sorting with Mixed Directions**:
   Because sorting is stable, you can sort by multiple keys with different directions (`ASC` vs `DESC`) in two passes—**secondary key first, primary key second**!
   ```python
   jobs = [
       {"tenant": "acme", "priority": 2, "age_sec": 45},
       {"tenant": "beta", "priority": 1, "age_sec": 10},
       {"tenant": "acme", "priority": 1, "age_sec": 90},
       {"tenant": "beta", "priority": 2, "age_sec": 120},
   ]
   # Goal: Sort by priority ASC, then age_sec DESC (oldest first on ties)
   jobs.sort(key=itemgetter("age_sec"), reverse=True)   # Secondary key DESC
   jobs.sort(key=itemgetter("priority"))                # Primary key ASC (stable!)
   ```
3. **Never Neglect `key=` vs `reverse=True` Cost**: `operator.itemgetter("priority")` and `operator.attrgetter("user.id")` execute entirely in C without creating a Python stack frame per element, typically **1.5x–2.5x faster** than `lambda x: x["priority"]` on large lists.

---

## 🚨 Production War Room: Additional RCAs (#9–#13)

### Incident #9: Subclassing `dict` Ignored Custom `__setitem__` During `.update()` & `json.loads()`
- **Severity**: P2 (Case-insensitive HTTP header dict failed on `headers.update({"Content-Type": "application/json"})`)
- **Symptoms**: `headers["content-type"]` worked, but `headers.update({"Content-Type": ...})` stored `"Content-Type"` mixed-case and missed lookups!
- **Root Cause Analysis**:
  `dict.update()` in CPython (`dict_update_common`) writes directly into `PyDictObject` C slots without calling Python's `__setitem__`!
- **Exact Fix**: Inherit from `collections.abc.MutableMapping` (which routes `.update()`, `.setdefault()`, and `__init__` through your `__setitem__`) instead of `dict`.

### Incident #10: `Counter.most_common()` Returning Wrong Ties & Memory Spike on `elements()`
- **Severity**: P2 (Worker OOMKilled when expanding `Counter({"item": 10_000_000}).elements()`)
- **Symptoms**: A downstream routine called `list(counts.elements())` on a `Counter` tracking byte counts (hundreds of millions), allocating billions of elements.
- **Root Cause Analysis**:
  `Counter.elements()` yields each key `count` times! Materializing it into a `list` explodes $O(\sum \text{counts})$ in RAM.
- **Exact Fix**: Never materialize `.elements()` on large numeric counters; iterate `.items()` as `(key, count)` pairs.

### Incident #11: `list.copy()` / `dict.copy()` Shallow-Copy Mutation Bug in Config Templates
- **Severity**: P1 (Tenant A's rate-limit override mutated Tenant B's nested `"routes"` dict)
- **Symptoms**: `cfg = BASE_CONFIG.copy(); cfg["routes"]["/pay"] = 10` mutated `BASE_CONFIG["routes"]["/pay"]`!
- **Root Cause Analysis**:
  `.copy()` and `dict(BASE_CONFIG)` only perform a **shallow copy**—nested dicts/lists inside values remain shared pointers.
- **Exact Fix**: Use `copy.deepcopy(BASE_CONFIG)` for nested mutable templates, or wrap read-only defaults in `types.MappingProxyType` + `tuple`.

### Incident #12: `set` Ordering Non-Determinism Breaking Snapshot Tests & Cache Keys
- **Severity**: P2 (Flaky CI tests & inconsistent Redis cache keys across pods)
- **Symptoms**: `",".join(tags_set)` produced `"a,b"` on pod-1 and `"b,a"` on pod-2, causing 50% cache miss rate!
- **Root Cause Analysis**:
  Each Python process starts with a random `PYTHONHASHSEED` (SipHash), so `set` iteration order differs across processes!
- **Exact Fix**: Always `sorted(tags_set)` before serializing sets into cache keys, logs, or snapshots.

### Incident #13: `bisect` on Unsorted List Producing Silent Corrupt Routing
- **Severity**: P1 (Requests routed to wrong shard after config reload)
- **Symptoms**: `bisect.bisect_right(shard_bounds, key_hash)` returned wrong indices after a new shard was appended with `shard_bounds.append(new_bound)`.
- **Root Cause Analysis**:
  `bisect` assumes the sequence is **already sorted** and never validates sortedness (doing so would cost $O(n)$, defeating $O(\log n)$ binary search!). Appending a new bound out of order silently broke binary search.
- **Exact Fix**: Always call `shard_bounds.sort()` or `bisect.insort(shard_bounds, new_bound)` when updating sorted index lists.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q19–Q26)

### Q19: Why does `dict` preserve insertion order in Python 3.7+, and does deleting and re-inserting a key change its order?
**Answer**: `dict` appends entries to a dense `dk_entries` array in insertion order. Overwriting an existing key (`d["a"] = 2`) updates `me_value` in-place (preserving position). Deleting (`del d["a"]`) marks the slot dummy and re-inserting (`d["a"] = 3`) appends to the end of `dk_entries`—so delete+reinsert moves the key to the end! (To move a key without deleting, use `OrderedDict.move_to_end()`).

### Q20: What is `types.MappingProxyType`, and where is it used in Python?
**Answer**: `MappingProxyType(d)` creates a **read-only dynamic view** over `d` ($O(1)$ memory, no copy). Attempts to mutate the proxy raise `TypeError: 'mappingproxy' object does not support item assignment`, while mutations to the underlying `d` remain visible. CPython uses it for `Class.__dict__`.

### Q21: How do `d1 | d2` and `d1 |= d2` (PEP 584) work?
**Answer**: `d1 | d2` creates a **new** dict merging `d1` and `d2` (right-hand side wins on key collisions). `d1 |= d2` mutates `d1` in-place (equivalent to `d1.update(d2)`, and also accepts any iterable of `(key, value)` pairs!).

### Q22: When is a `tuple` faster than a `list`, and when is a `list` better?
**Answer**: `tuple` is faster for fixed-size heterogeneous records: single heap allocation, `co_consts` compile-time folding for literals, freelist reuse (lengths 1–20), and smaller memory footprint (no `allocated` over-allocation). `list` is better when you need dynamic `append`/`pop`/`sort` or homogeneous mutable sequences.

### Q23: How does `set` difference `a - b` vs `a.difference_update(b)` differ in memory and speed?
**Answer**: `a - b` allocates a **new** `set` containing elements in `a` not in `b`. `a -= b` (`difference_update`) mutates `a` **in-place** without allocating a new `PySetObject`—much faster and lower peak RAM when filtering large sets.

### Q24: Why does `sys.getsizeof([])` return 56 bytes, and why does `[]` not shrink on every `.pop()`?
**Answer**: 56 bytes is `sizeof(PyListObject)` on 64-bit CPython (`24B` `PyVarObject` + `8B` `ob_item` + `8B` `allocated` + `16B` `PyGC_Head`). `pop()` only shrinks `ob_item` when `ob_size < allocated / 2` to provide **hysteresis** and prevent $O(n)$ thrashing when alternating `append()` and `pop()` around a boundary.

### Q25: What is `heapq.merge(*iterables, key=None, reverse=False)` and how much memory does it use?
**Answer**: `heapq.merge` performs a **lazy $k$-way merge** of $k$ already-sorted iterables using a min-heap of size $k$. It uses **$O(k)$ memory** (never loads all inputs into RAM!), making it ideal for external merge-sorts of multi-gigabyte sorted log files.

### Q26: How does `collections.defaultdict` implement `__missing__`?
**Answer**: `defaultdict` subclasses `dict` and overrides `__missing__(self, key)`: when `dict.__getitem__` fails to find `key`, CPython calls `self.__missing__(key)`. If `default_factory` is not `None`, it calls `self.default_factory()`, inserts `self[key] = value`, and returns `value`.

---

## 📋 Quick-Reference Complexity & Memory Cheat Table

| Container | Access / Lookup | Insert (End) | Insert (Front/Mid) | Delete | Overhead (64-bit empty) | Ordered? |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `list` | $O(1)$ by index | $O(1)$ amortized | $O(n)$ | $O(n)$ (end: $O(1)$) | 56 B | Yes (index) |
| `tuple` | $O(1)$ by index | Immutable | Immutable | Immutable | 40 B | Yes (index) |
| `dict` | $O(1)$ avg by key | $O(1)$ amortized | N/A | $O(1)$ avg | 64 B (232 B on 1st key) | Yes (insertion) |
| `set` | $O(1)$ avg | $O(1)$ amortized | N/A | $O(1)$ avg | 216 B | **No** |
| `deque` | $O(n)$ middle, $O(1)$ ends | $O(1)$ | $O(1)$ left / $O(n)$ mid | $O(1)$ ends | 760 B (1st block) | Yes (ends) |
| `heapq` (on `list`) | $O(1)$ min (`h[0]`) | $O(\log n)$ `heappush` | $O(n)$ `heapify` | $O(\log n)$ `heappop` | 56 B (`list`) | Partial (heap) |

---

## ✅ Module 02 Mastery Checklist

- [ ] Can you explain `PyListObject`'s ~12.5% over-allocation formula and why `list.pop(0)` is $O(n)$?
- [ ] Can you draw `PyDictObject`'s `dk_indices` + `dk_entries` compact layout and explain PEP 412 key-sharing?
- [ ] Do you know why `deque(maxlen=N)` is $O(1)$ at both ends but $O(n)$ for `dq[len(dq)//2]`?
- [ ] Can you prevent `defaultdict` read-only memory leaks, `heapq` tuple tie-breaker crashes, and `dict` iteration `RuntimeError`s?
- [ ] Do you use `collections.abc.MutableMapping` instead of subclassing `dict` directly?

---

| [⬅️ Module 01: Keywords & Control Flow](01_keywords_syntax_variables_control_flow.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 03: Functions & Generators ➡️](03_functions_functional_decorators_generators.md) |
| :--- | :---: | ---: |


---

## ⚡ Deep Dive: Zero-Copy Binary Data (`memoryview`, `array.array`, `struct`)

When processing millions of numeric telemetry samples, network frames, or binary log records, storing `list[int]` or slicing `bytes` creates massive GC pressure:
- `list[int]` allocates a 28-byte `PyLongObject` + 8-byte pointer (**36+ bytes per integer**).
- `buf[100:200]` on `bytes` or `bytearray` **copies** 100 bytes into a new heap object.

**Zero-Copy Alternative (`memoryview` + `struct` + `array.array`)**:
1. **`array.array('d', ...)`**: Contiguous packed C `double`s (8 bytes/element, **4.5x smaller** than `list[float]`).
2. **`memoryview(buf)[start:end]`**: Creates a **zero-copy view** in $O(1)$ time and ~184 bytes fixed overhead—even for a 500 MB slice!
3. **`struct.Struct` + `unpack_from(mv, offset)`**: Parses binary headers directly from `memoryview` with zero intermediate `bytes` allocations.

```python
from array import array
import struct
import sys
import tracemalloc

def lab_zero_copy_binary_parsing() -> None:
    # Pack 10,000 telemetry frames: <Q d H (uint64 timestamp, float64 latency, uint16 status) = 18 bytes each
    frame_fmt = struct.Struct("<QdH")
    raw_buffer = bytearray(frame_fmt.size * 10_000)

    for i in range(10_000):
        frame_fmt.pack_into(raw_buffer, i * frame_fmt.size, 1_700_000_000 + i, i * 0.25, 200)

    tracemalloc.start()
    mv = memoryview(raw_buffer)
    # Zero-copy slice of frames 5000..9999
    tail_view = mv[5000 * frame_fmt.size :]
    total_latency = 0.0
    for offset in range(0, len(tail_view), frame_fmt.size):
        _ts, latency, _status = frame_fmt.unpack_from(tail_view, offset)
        total_latency += latency
    cur, peak = tracemalloc.get_traced_memory()
    tracemalloc.stop()

    print(f"Zero-copy parsed 5,000 frames | avg_latency={total_latency / 5000:.2f} | peak_extra_RAM={peak / 1024:.1f} KB")

    # Compare array('q') vs list[int] for 100,000 integers
    py_list = list(range(100_000))
    c_array = array("q", range(100_000))
    print("list[int] shallow+items est:", f"~{(sys.getsizeof(py_list) + 100_000 * 28) / 1024:,.0f} KB")
    print("array('q') total bytes:    ", f"{sys.getsizeof(c_array) / 1024:,.0f} KB")

if __name__ == "__main__":
    lab_zero_copy_binary_parsing()
```

---

## 🔍 Deep Dive: Hash Collisions, SipHash-1-3 & `dis` of Container Construction

### 1. Why Broken `__hash__` Destroys `dict`/`set` Performance ($O(1) \to O(n^2)$)
When inserting $N$ distinct keys that return the **exact same** `__hash__`, CPython's open-addressing probe loop must walk every previously inserted colliding entry (`__eq__` called $1 + 2 + \dots + (N-1) = O(n^2)$ times!).

```python
import timeit

class BadHashKey:
    def __init__(self, v: int) -> None: self.v = v
    def __hash__(self) -> int: return 42  # Pathological constant hash!
    def __eq__(self, other: object) -> bool:
        return isinstance(other, BadHashKey) and self.v == other.v

class GoodHashKey:
    def __init__(self, v: int) -> None: self.v = v
    def __hash__(self) -> int: return hash(self.v)
    def __eq__(self, other: object) -> bool:
        return isinstance(other, GoodHashKey) and self.v == other.v

t_bad = timeit.timeit(lambda: {BadHashKey(i): i for i in range(1500)}, number=5)
t_good = timeit.timeit(lambda: {GoodHashKey(i): i for i in range(1500)}, number=5)
print(f"GoodHashKey (1500 items): {t_good:.5f}s")
print(f"BadHashKey  (1500 items): {t_bad:.5f}s (slowdown: {t_bad / t_good:.1f}x!)")
```

### 2. `dis` Comparison: `list()` vs `[]` and `dict()` vs `{}`
- `[]` compiles to a single `BUILD_LIST 0` instruction (~2x faster than `list()`, which emits `LOAD_GLOBAL list` + `CALL`!).
- `{}` compiles to `BUILD_MAP 0` (~2x faster than `dict()`).
- `{1, 2, 3}` compiles to `BUILD_SET 3` (whereas `if x in {1, 2, 3}:` folds to `LOAD_CONST frozenset({1, 2, 3})`!).

---

## 🚨 Production War Room: Additional RCAs (#14–#17)

### Incident #14: `dict.setdefault(key, create_heavy_obj())` Causing CPU/DB Storm
- **Severity**: P1 (Connection pool exhausted despite 99% cache hit rate)
- **Symptoms**: `cache.setdefault(tenant_id, load_tenant_from_db(tenant_id))` ran `load_tenant_from_db` on **every single request**, even when `tenant_id` was already in `cache`!
- **Root Cause Analysis**:
  Python evaluates **all** function arguments *before* calling `dict.setdefault()`. Thus `load_tenant_from_db(tenant_id)` executed unconditionally on every call, and its return value was simply thrown away on cache hits!
- **Exact Fix**: Use `if key not in cache: cache[key] = load_tenant_from_db(key)` (or `defaultdict` when factory takes 0 args).

### Incident #15: `tags += "vip"` Splitting String Into Characters `['v', 'i', 'p']`
- **Severity**: P2 (User roles list corrupted with single-letter strings `['a', 'd', 'm', 'i', 'n']`)
- **Symptoms**: `user_roles += "admin"` produced `['user', 'a', 'd', 'm', 'i', 'n']` without raising any error!
- **Root Cause Analysis**:
  `list.__iadd__` (`+=`) accepts **any iterable** (equivalent to `list.extend(iterable)`), and `str` is an iterable of 1-character strings!
- **Exact Fix**: Always use `user_roles.append("admin")` for single items, or `user_roles += ["admin"]`.

### Incident #16: `heapq` Max-Heap Bug with Negated Strings or Non-Numeric Objects
- **Severity**: P2 (`TypeError: bad operand type for unary -: 'str'`)
- **Symptoms**: Developer tried to implement a max-heap by pushing `-key` (`heapq.heappush(h, (-score, -name))`).
- **Exact Fix**: For numeric priorities, negate the number `(-score, seq, item)`. For arbitrary comparable objects (strings, datetimes), wrap in a `@dataclass(order=True)` or custom `__lt__` wrapper reversing `<`:
  ```python
  from dataclasses import dataclass, field
  from typing import Generic, TypeVar

  T = TypeVar("T")

  @dataclass(order=True)
  class MaxHeapItem(Generic[T]):
      priority: str
      payload: T = field(compare=False)

      def __lt__(self, other: MaxHeapItem[T]) -> bool:
          return self.priority > other.priority  # Invert for max-heap!
  ```

### Incident #17: `dict` Views (`d.keys()`) Failing `json.dumps` & `pickle`
- **Severity**: P2 (`TypeError: Object of type dict_keys is not JSON serializable`)
- **Symptoms**: Returning `return {"users": users_by_id.keys()}` from an API endpoint crashed `json.dumps`.
- **Exact Fix**: Convert view objects to concrete `list(users_by_id.keys())` before serialization or returning across boundaries.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q27–Q36)

### Q27: What is the difference between `d.pop(k, None)` and `del d[k]`?
**Answer**: `del d[k]` raises `KeyError` if `k` is missing and returns `None` (statement). `d.pop(k, default)` returns the removed value (or `default` if missing, avoiding `KeyError`).

### Q28: How does `list.extend(it)` differ from `list.append(x)`?
**Answer**: `append(x)` adds `x` as a **single element** at the end ($O(1)$ amortized). `extend(it)` iterates `it` and appends **each element** ($O(|it|)$).

### Q29: Why does `sys.getsizeof((1, 2, 3))` stay constant while `sys.getsizeof([1, 2, 3])` jumps in steps?
**Answer**: `tuple` is immutable and allocated to exact size `ob_size`. `list` over-allocates `allocated >= ob_size` (~12.5% growth) to keep `append()` amortized $O(1)$.

### Q30: How do you merge two sorted lists in Python in $O(n + m)$ time without re-sorting?
**Answer**: Use `list(heapq.merge(sorted_a, sorted_b))`, which performs a linear 2-way merge in $O(n + m)$ instead of $O((n+m)\log(n+m))$.

### Q31: Why does `s = set()` have a larger initial size (216 bytes) than `d = {}` (64 bytes)?
**Answer**: An empty `dict` (`{}`) shares a single static empty keys table (`Py_EMPTY_KEYS`) until the first key is inserted (jumping to 232 bytes). A `set` allocates its initial 8-slot `smalltable` (`setentry[8]`) inline inside `PySetObject` immediately!

### Q32: How do you find the $K$ most frequent elements in a stream in $O(N \log K)$?
**Answer**: Count frequencies with `collections.Counter(stream)` ($O(N)$), then call `counter.most_common(k)` (which uses `heapq.nlargest(k, ...)` internally in $O(U \log K)$ where $U$ is unique keys).

### Q33: What is `collections.UserDict` / `collections.UserList` vs `collections.abc.MutableMapping`?
**Answer**: `UserDict` wraps an internal `self.data` dict (useful if you want `.data` directly). `collections.abc.MutableMapping` is the modern abstract base class that doesn't force a `self.data` dict (letting you back your mapping with SQLite, Redis, `OrderedDict`, or a list).

### Q34: How does `slice` object work (`s = slice(1, 10, 2); arr[s]`), and what is `slice.indices(length)`?
**Answer**: `arr[1:10:2]` creates `slice(1, 10, 2)` and passes it to `__getitem__`. Inside custom `Sequence` classes, `s.indices(len(self))` clamps negative/out-of-bounds indices and returns a safe `(start, stop, step)` tuple for `range(*s.indices(len(self)))`!

### Q35: Why does `any(x in my_set for x in candidates)` outperform `bool(my_set.intersection(candidates))`?
**Answer**: `my_set.intersection(candidates)` builds a **complete** new `set` of all overlapping elements. `any(x in my_set for x in candidates)` short-circuits on the **very first match** in $O(1)$! (Or use `not my_set.isdisjoint(candidates)` which also short-circuits in C!).

### Q36: What is `dict.fromkeys(keys, default)`'s mutable-default trap?
**Answer**: `dict.fromkeys(["a", "b"], [])` assigns the **exact same list reference** to both `"a"` and `"b"`! Mutating `d["a"].append(1)` mutates `d["b"]` too. Use a dict comprehension `{k: [] for k in keys}` for mutable values.


---

## 🏗️ Deep Dive: Production Algorithmic Patterns with Stdlib Data Structures

### 1. Consistent Hashing Shard Ring (`bisect` + `hashlib`)
Distributed caches and sharded databases use **Consistent Hashing** so adding/removing a shard only remaps $1/N$ of keys instead of rehashing everything. Using `bisect.bisect_right` over sorted virtual-node hashes gives **$O(\log V)$** routing in ~30 lines of pure stdlib Python:

```python
import bisect
import hashlib


class ConsistentHashRing:
    """Consistent hash ring with virtual nodes using bisect_right (O(log V) lookup)."""

    def __init__(self, nodes: list[str], replicas: int = 100) -> None:
        self.replicas = replicas
        self._ring: list[int] = []
        self._nodes: dict[int, str] = {}
        for node in nodes:
            self.add_node(node)

    @staticmethod
    def _hash(key: str) -> int:
        digest = hashlib.blake2b(key.encode("utf-8"), digest_size=8).digest()
        return int.from_bytes(digest, "big")

    def add_node(self, node: str) -> None:
        for i in range(self.replicas):
            h = self._hash(f"{node}#vnode{i}")
            if h not in self._nodes:
                bisect.insort(self._ring, h)
                self._nodes[h] = node

    def remove_node(self, node: str) -> None:
        for i in range(self.replicas):
            h = self._hash(f"{node}#vnode{i}")
            if h in self._nodes:
                idx = bisect.bisect_left(self._ring, h)
                self._ring.pop(idx)
                del self._nodes[h]

    def get_node(self, key: str) -> str:
        if not self._ring:
            raise RuntimeError("Hash ring is empty")
        h = self._hash(key)
        idx = bisect.bisect_right(self._ring, h)
        if idx == len(self._ring):
            idx = 0  # Wrap around the ring
        return self._nodes[self._ring[idx]]


ring = ConsistentHashRing(["shard-us-1", "shard-us-2", "shard-eu-1"])
print("tenant:42 ->", ring.get_node("tenant:42"))
print("tenant:99 ->", ring.get_node("tenant:99"))
```

### 2. Dependency Resolution / DAG Topological Sort (Kahn's Algorithm with `deque`)
Build systems, Airflow DAGs, and task schedulers resolve dependency order in **$O(V + E)$** using `defaultdict(list)` + `Counter` (in-degrees) + `deque`:

```python
from collections import Counter, defaultdict, deque


def topo_sort(tasks: list[str], edges: list[tuple[str, str]]) -> list[str]:
    """Return valid execution order for (prereq, dependent) edges; raises on cycle."""
    graph: dict[str, list[str]] = defaultdict(list)
    indegree: Counter[str] = Counter({t: 0 for t in tasks})

    for prereq, dep in edges:
        graph[prereq].append(dep)
        indegree[dep] += 1

    queue = deque([t for t in tasks if indegree[t] == 0])
    order: list[str] = []

    while queue:
        curr = queue.popleft()
        order.append(curr)
        for nxt in graph[curr]:
            indegree[nxt] -= 1
            if indegree[nxt] == 0:
                queue.append(nxt)

    if len(order) != len(tasks):
        raise ValueError("Cycle detected in task dependency graph!")
    return order


print("Build order:", topo_sort(
    ["compile", "test", "lint", "package", "deploy"],
    [("lint", "compile"), ("compile", "test"), ("test", "package"), ("package", "deploy")],
))
```

---

## 🔬 Deep Dive: Unpacking Bytecode (`LIST_EXTEND`, `DICT_MERGE`, `SET_UPDATE`)

When you write `[*a, *b]` or `{**d1, **d2}` or `fn(*args, **kwargs)`, CPython uses specialized bulk-merge opcodes rather than Python-level loops:
- `[*a, *b]` $\to$ `BUILD_LIST 0`, `LIST_EXTEND`, `LIST_EXTEND`. (`LIST_EXTEND` calls C `list_extend`, which pre-sizes `ob_item` if `len(b)` is known via `__length_hint__`!).
- `{**d1, **d2}` $\to$ `BUILD_MAP 0`, `DICT_UPDATE`, `DICT_UPDATE`.
- `fn(**d1, **d2)` $\to$ `DICT_MERGE` (identical to `DICT_UPDATE`, except it raises `TypeError: got multiple values for keyword argument` if `d1` and `d2` share a key!).

```python
import dis

def merge_lists(a: list[int], b: list[int]) -> list[int]:
    return [*a, 0, *b]

def merge_dicts(a: dict[str, int], b: dict[str, int]) -> dict[str, int]:
    return {**a, **b}

dis.dis(merge_lists)
dis.dis(merge_dicts)
```

---

## 🚨 Production War Room: Additional RCAs (#18–#20)

### Incident #18: `collections.namedtuple` `_replace()` Misunderstood as In-Place Mutation
- **Severity**: P2 (Config update silently ignored in CLI)
- **Symptoms**: `cfg._replace(timeout=30)` left `cfg.timeout` at `5`!
- **Root Cause Analysis**:
  `namedtuple` is an immutable `tuple` subclass. `_replace()` returns a **new** `namedtuple` instance—it does not mutate `self`.
- **Exact Fix**: Always capture the return value: `cfg = cfg._replace(timeout=30)`.

### Incident #19: `list.index(x)` / `dict` Key Lookup Raising Unhandled `ValueError` / `KeyError` on Edge Input
- **Severity**: P2 (Batch parser crashed on single malformed row)
- **Symptoms**: `cols.index("email")` crashed when an optional column was omitted.
- **Exact Fix**: Build a lookup map once (`col_idx = {name: i for i, name in enumerate(cols)}`) and use `col_idx.get("email")`—both $O(1)$ instead of $O(n)$ and safe on missing columns!

### Incident #20: `deque.rotate()` Direction Confusion in Round-Robin Load Balancer
- **Severity**: P2 (Load balancer skipped servers in reverse order)
- **Symptoms**: `servers.rotate(1)` moved the **last** element to the front, whereas the developer expected the first element to move to the back.
- **Exact Fix**: `dq.rotate(1)` shifts **right** (like `dq.appendleft(dq.pop())`); `dq.rotate(-1)` shifts **left** (like `dq.append(dq.popleft())`).

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q37–Q44)

### Q37: How does `list.__length_hint__` speed up `list(generator)` and `list.extend(iterable)`?
**Answer**: If an iterable implements `__length_hint__()` (PEP 424, e.g. `range_iterator`, `list_iterator`), CPython pre-allocates `ob_item` to that estimated size up front instead of resizing repeatedly via `12.5%` steps.

### Q38: What is the difference between `set.discard(x)` and `set.remove(x)`?
**Answer**: Both remove `x` in $O(1)$ average time. `remove(x)` raises `KeyError` if `x` is absent; `discard(x)` is a silent no-op if `x` is absent.

### Q39: Why does `tuple(x for x in items)` allocate a generator + tuple, whereas `[x for x in items]` doesn't?
**Answer**: `(x for x in items)` is a **generator expression** (not a "tuple comprehension"!). Passing it to `tuple(...)` consumes the generator into a list-like buffer and copies it into a `PyTupleObject`.

### Q40: How does `collections.Counter` handle `most_common(None)` vs `most_common(k)`?
**Answer**: `most_common(None)` sorts all items via `sorted(..., reverse=True)` in $O(U \log U)$. `most_common(k)` with `k < U` uses `heapq.nlargest(k, ...)` in $O(U \log k)$.

### Q41: Can a `dict` key be a `tuple` containing a `list`, like `([1, 2], "a")`?
**Answer**: **No!** `tuple.__hash__` hashes all its elements recursively; if *any* element inside the tuple is unhashable (`list`, `dict`, `set`), `hash(([1, 2], "a"))` raises `TypeError: unhashable type: 'list'`.

### Q42: What is the time complexity of `len(container)` in Python?
**Answer**: **$O(1)$** for all built-in containers (`list`, `tuple`, `dict`, `set`, `str`, `bytes`, `deque`), because CPython reads `ob_size` / `ma_used` directly from the C struct header.

### Q43: How do you flatten a 2D list `matrix` cleanly and fast in Python?
**Answer**: Use `list(itertools.chain.from_iterable(matrix))` (runs in C, faster and cleaner than nested comprehensions `[x for row in matrix for x in row]`).

### Q44: Why does `dict.popitem()` remove the LAST item in Python 3.7+, and how do you pop the FIRST item?
**Answer**: Since Python 3.7, `dict.popitem()` pops in **LIFO** order (the most recently inserted item from `dk_entries`) in $O(1)$. To pop the **oldest** (FIFO) item in $O(1)$, use `OrderedDict.popitem(last=False)`, or for a regular `dict` do `k = next(iter(d)); d.pop(k)` (note: repeated FIFO pops on a regular `dict` leave `DKIX_DUMMY` tombstones until resize).


---

## 🚀 Deep Dive: Advanced Production Data Structures in Pure Python

### 1. Memory-Efficient Prefix Trie (`__slots__` + `dict`)
For autocomplete, IP/route prefix matching, or feature-flag namespace trees, a Trie built with `__slots__` nodes avoids per-node `__dict__` overhead while keeping $O(L)$ lookup (where $L$ is prefix length, independent of dictionary size $N$!):

```python
from __future__ import annotations


class TrieNode:
    __slots__ = ("children", "is_terminal", "weight")

    def __init__(self) -> None:
        self.children: dict[str, TrieNode] = {}
        self.is_terminal: bool = False
        self.weight: int = 0


class PrefixTrie:
    """Fast O(L) prefix search & top-k weighted autocomplete."""

    def __init__(self) -> None:
        self.root = TrieNode()

    def insert(self, word: str, weight: int = 1) -> None:
        node = self.root
        for ch in word:
            nxt = node.children.get(ch)
            if nxt is None:
                nxt = TrieNode()
                node.children[ch] = nxt
            node = nxt
        node.is_terminal = True
        node.weight += weight

    def autocomplete(self, prefix: str, limit: int = 5) -> list[tuple[int, str]]:
        node = self.root
        for ch in prefix:
            node = node.children.get(ch)
            if node is None:
                return []

        results: list[tuple[int, str]] = []
        stack: list[tuple[TrieNode, list[str]]] = [(node, list(prefix))]
        while stack:
            curr, chars = stack.pop()
            if curr.is_terminal:
                results.append((curr.weight, "".join(chars)))
            for ch, child in curr.children.items():
                stack.append((child, [*chars, ch]))

        results.sort(key=lambda item: (-item[0], item[1]))
        return results[:limit]


trie = PrefixTrie()
for term, w in [("python", 95), ("pytest", 80), ("pytorch", 90), ("pydantic", 85)]:
    trie.insert(term, w)
print("Autocomplete 'pyt':", trie.autocomplete("pyt", limit=3))
```

### 2. Compact Bitset / Bloom Filter (`bytearray` + `hashlib`)
When checking whether a user/URL *might* be in a 10M-item blocklist, a `set[str]` takes ~900 MB RAM, whereas a `bytearray`-backed Bloom filter takes **~12 MB** with $O(k)$ lookup:

```python
import hashlib


class CompactBloomFilter:
    """Fixed-memory probabilistic set backed by bytearray (zero per-item PyObject)."""

    def __init__(self, num_bits: int = 1 << 20, num_hashes: int = 4) -> None:
        self.num_bits = num_bits
        self.num_hashes = num_hashes
        self._bits = bytearray((num_bits + 7) // 8)

    def _positions(self, item: str) -> list[int]:
        raw = item.encode("utf-8")
        h1 = int.from_bytes(hashlib.blake2b(raw, digest_size=8).digest(), "big")
        h2 = int.from_bytes(hashlib.blake2s(raw, digest_size=8).digest(), "big")
        return [(h1 + i * h2) % self.num_bits for i in range(self.num_hashes)]

    def add(self, item: str) -> None:
        for pos in self._positions(item):
            self._bits[pos >> 3] |= 1 << (pos & 7)

    def __contains__(self, item: str) -> bool:
        return all((self._bits[pos >> 3] & (1 << (pos & 7))) != 0 for pos in self._positions(item))


bf = CompactBloomFilter(num_bits=65_536, num_hashes=4)
bf.add("malicious.example.com")
print("In bloom filter?:", "malicious.example.com" in bf, "| clean.example.com:", "clean.example.com" in bf)
```

### 3. Custom `collections.abc.Sequence` with `slice.indices()`

```python
from collections.abc import Sequence
from typing import overload


class LazyRangeWindow(Sequence[int]):
    """O(1)-memory arithmetic sequence supporting len(), indexing, and slicing."""

    def __init__(self, start: int, count: int, step: int = 1) -> None:
        self._start = start
        self._count = max(0, count)
        self._step = step

    def __len__(self) -> int:
        return self._count

    @overload
    def __getitem__(self, index: int) -> int: ...
    @overload
    def __getitem__(self, index: slice) -> list[int]: ...

    def __getitem__(self, index: int | slice) -> int | list[int]:
        if isinstance(index, slice):
            start, stop, step = index.indices(self._count)
            return [self[i] for i in range(start, stop, step)]
        if index < 0:
            index += self._count
        if not (0 <= index < self._count):
            raise IndexError("LazyRangeWindow index out of range")
        return self._start + index * self._step


win = LazyRangeWindow(100, count=10, step=5)
print("win[-1]:", win[-1], "| slice win[1:6:2]:", win[1:6:2])
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q45–Q52)

### Q45: Why does `dict` require keys to be hashable, and what is the contract between `__hash__` and `__eq__`?
**Answer**: `dict` uses `hash(k)` to jump directly to a bucket in `dk_indices`, and then uses `==` (`__eq__`) to resolve collisions. Contract: **if `a == b`, then `hash(a) == hash(b)` MUST be `True`** (the converse need not hold—hash collisions are allowed). Also, an object's hash **must never mutate** while it is stored in a `dict` or `set`.

### Q46: How does `collections.deque` implement `maxlen` eviction without reallocating?
**Answer**: When `len(dq) == maxlen` and you call `dq.append(x)`, CPython's `deque_append` pops the leftmost item from the head block and appends `x` to the tail block in **$O(1)$** (reusing the freed block when empty, zero shifting!).

### Q47: What is the difference between `set1 <= set2` and `set1.issubset(iterable)`?
**Answer**: Operator `<=` requires both operands to be `set` (or `frozenset`) instances (raising `TypeError` for a `list`). Method `.issubset(iterable)` accepts **any** iterable (like a `list` or generator) and converts/iterates it on the fly.

### Q48: Why is `a = b = []` dangerous, and how does `a, b = [], []` avoid it?
**Answer**: `a = b = []` evaluates `[]` **once** and binds both `a` and `b` to the exact same `list` object. `a, b = [], []` evaluates two separate `BUILD_LIST 0` instructions, creating two independent lists.

### Q49: How does `bisect.bisect_left` vs `bisect.bisect_right` behave on duplicate values?
**Answer**: On `[10, 20, 20, 30]`, `bisect_left(arr, 20)` returns `1` (before existing `20`s), whereas `bisect_right(arr, 20)` returns `3` (after existing `20`s). Use `bisect_left` for exact-match index lookups (`idx < len(arr) and arr[idx] == x`) and `bisect_right` for bucket/range thresholds (e.g., SLA latency buckets, tax brackets).

### Q50: What is `sys.getsizeof(10**100)` vs `sys.getsizeof(10**1000)`?
**Answer**: Because `PyLongObject` stores 30-bit digits (`ob_digit`), $10^{100} \approx 2^{333}$ needs $\lceil 333 / 30 \rceil = 12$ digits (~72 bytes), while $10^{1000} \approx 2^{3322}$ needs 111 digits (~468 bytes).

### Q51: Why does `in` on a `dict` (`k in d`) check keys and not values?
**Answer**: Checking keys is **$O(1)$** via hash lookup. Checking values (`v in d.values()`) requires an **$O(n)$** linear scan of `dk_entries` because values are not hashed.

### Q52: When should you use `heapq.heapreplace(heap, item)` instead of `heappop()` + `heappush()`?
**Answer**: `heapq.heapreplace(heap, item)` pops the smallest element and pushes `item` in a **single** sift-down pass (`_siftup`), saving one full $O(\log n)$ heapification compared to separate `heappop()` + `heappush()`. (Note: `heapreplace` pops *before* pushing, whereas `heappushpop` pushes *before* popping).


---

## 🗄️ Deep Dive: Multi-Index In-Memory Store (`dict` + `set` + `bisect`)

When an in-memory service needs $O(1)$ primary-key lookup, $O(1)$ secondary-tag filtering, AND $O(\log n)$ range queries (e.g., active orders by `price` or `timestamp`), combine `dict`, `defaultdict(set)`, and `bisect` into a single synchronized repository:

```python
import bisect
from collections import defaultdict
from dataclasses import dataclass


@dataclass(frozen=True, slots=True)
class OrderRecord:
    order_id: str
    tenant: str
    amount_cents: int


class MultiIndexOrderStore:
    """Synchronized O(1) ID/Tenant lookup + O(log N) amount range queries."""

    def __init__(self) -> None:
        self._by_id: dict[str, OrderRecord] = {}
        self._by_tenant: dict[str, set[str]] = defaultdict(set)
        self._sorted_amounts: list[tuple[int, str]] = []  # (amount_cents, order_id)

    def upsert(self, rec: OrderRecord) -> None:
        if rec.order_id in self._by_id:
            self.delete(rec.order_id)
        self._by_id[rec.order_id] = rec
        self._by_tenant[rec.tenant].add(rec.order_id)
        bisect.insort(self._sorted_amounts, (rec.amount_cents, rec.order_id))

    def delete(self, order_id: str) -> None:
        old = self._by_id.pop(order_id, None)
        if old is None:
            return
        self._by_tenant[old.tenant].discard(order_id)
        if not self._by_tenant[old.tenant]:
            del self._by_tenant[old.tenant]
        idx = bisect.bisect_left(self._sorted_amounts, (old.amount_cents, old.order_id))
        if idx < len(self._sorted_amounts) and self._sorted_amounts[idx] == (old.amount_cents, old.order_id):
            self._sorted_amounts.pop(idx)

    def get_by_tenant(self, tenant: str) -> list[OrderRecord]:
        return [self._by_id[oid] for oid in self._by_tenant.get(tenant, ())]

    def range_query(self, min_cents: int, max_cents: int) -> list[OrderRecord]:
        lo = bisect.bisect_left(self._sorted_amounts, (min_cents, ""))
        hi = bisect.bisect_right(self._sorted_amounts, (max_cents, "\uffff"))
        return [self._by_id[oid] for _, oid in self._sorted_amounts[lo:hi]]


store = MultiIndexOrderStore()
store.upsert(OrderRecord("O-1", "acme", 1500))
store.upsert(OrderRecord("O-2", "acme", 4200))
store.upsert(OrderRecord("O-3", "beta", 2500))
print("Range [1500, 3000]:", store.range_query(1500, 3000))
```

---

## 🚨 Production War Room: Additional RCAs (#21–#23)

### Incident #21: `collections.OrderedDict` vs `dict` Memory Overhead in 2M-Item Cache
- **Severity**: P2 (180 MB unexpected RAM overhead)
- **Root Cause Analysis**:
  Each `OrderedDict` entry allocates a doubly-linked-list node (`_Link`) + weakref/mapping overhead (~2x RAM vs `dict`). When only insertion order (not `move_to_end`) is needed, `dict` is far leaner.
- **Exact Fix**: Use plain `dict` unless `move_to_end()` or order-sensitive `==` is explicitly required.

### Incident #22: `list` Slicing `items[start:end]` Inside Tight Loop Allocating Gigabytes of Copies
- **Severity**: P1 (GC pauses > 800 ms during binary/text chunking)
- **Root Cause Analysis**:
  `buf[i:i+chunk]` on `list`/`bytes`/`bytearray` allocates a new copy on every slice.
- **Exact Fix**: Use `memoryview(buf)[i:i+chunk]` for byte buffers, or pass `(items, start, end)` index bounds instead of slicing `list` recursively (e.g., in binary search or merge sort).

### Incident #23: `defaultdict(set)` Empty Key Cleanup Forgotten
- **Severity**: P2 (Memory growth over weeks from empty `set()` values)
- **Root Cause Analysis**:
  `index[tag].discard(item_id)` left empty `set()` entries in `index` after all items for `tag` were deleted.
- **Exact Fix**: Always delete the key when the nested collection becomes empty: `if not index[tag]: del index[tag]`.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q53–Q60)

### Q53: How does `dict.get(k, default)` differ from `d[k] if k in d else default`?
**Answer**: `d.get(k, default)` hashes `k` **once** in C; `d[k] if k in d else default` hashes `k` **twice**. (However, if `default` is an expensive function call, `d.get(k, expensive())` still evaluates `expensive()` eagerly!).

### Q54: What is the worst-case time complexity of `list.insert(0, x)` and `list.pop(0)`?
**Answer**: **$O(n)$** because CPython must `memmove` all $n$ `PyObject*` pointers in `ob_item`. Use `collections.deque` (`appendleft` / `popleft`) for $O(1)$ head operations.

### Q55: Why does `set([1, 2, 3])` run slower than `{1, 2, 3}`?
**Answer**: `{1, 2, 3}` compiles directly to `BUILD_SET 3` without allocating an intermediate `list` or looking up global `set`.

### Q56: How does `bisect.insort` handle custom objects in Python 3.10+?
**Answer**: Python 3.10 added the `key=` parameter to `bisect_left`, `bisect_right`, `insort_left`, and `insort_right`! (Note: `key` is called on each probe, so for heavy keys precompute `(key(x), x)` tuples).

### Q57: What is `collections.deque.maxlen` when initialized with `deque([1, 2, 3, 4], maxlen=2)`?
**Answer**: It consumes the iterable and keeps only the **last `maxlen` items**: `deque([3, 4], maxlen=2)`.

### Q58: Can a `frozenset` contain another `frozenset`?
**Answer**: **Yes!** Because `frozenset` is immutable and hashable, `frozenset({frozenset({1, 2}), frozenset({3, 4})})` is valid and great for representing undirected graph edges or unordered sets of sets.

### Q59: What happens if you mutate a `list` during `reversed(lst)` iteration?
**Answer**: `reversed(lst)` returns a `list_reverseiterator` tracking `it_index` backwards from `len(lst) - 1` down to `0`. Mutating `lst` during reverse iteration can still skip elements if indices shift, though popping from the *end* (`lst.pop()`) is safe if done carefully.

### Q60: How does `sys.intern()` relate to `dict` key lookups?
**Answer**: When both the dict key and the lookup key are `sys.intern()`ed strings, CPython's `lookdict_unicode` checks `if (key == ep->me_key)` (pointer equality) **before** comparing characters, turning string key comparisons into a single CPU pointer comparison!


---

## 🧩 Deep Dive: `graphlib.TopologicalSorter` (Python 3.9+ Stdlib DAG Scheduler)

Instead of hand-rolling Kahn's algorithm for parallel task execution, Python 3.9+ includes `graphlib.TopologicalSorter` in the standard library—supporting incremental parallel execution (`get_ready()` + `done()`) and cycle detection (`graphlib.CycleError`):

```python
from graphlib import CycleError, TopologicalSorter

dag = {
    "deploy": {"package", "migrate_db"},
    "package": {"unit_tests", "lint"},
    "migrate_db": {"unit_tests"},
    "unit_tests": {"build"},
    "lint": {"build"},
    "build": set(),
}

sorter = TopologicalSorter(dag)
sorter.prepare()

print("=== Parallel DAG Execution Waves ===")
wave = 1
while sorter.is_active():
    ready = sorter.get_ready()
    print(f"  Wave {wave}: running in parallel -> {ready}")
    for task in ready:
        sorter.done(task)
    wave += 1

# Cycle detection example
try:
    TopologicalSorter({"A": {"B"}, "B": {"A"}}).prepare()
except CycleError as err:
    print("Caught cycle:", err)
```

---

## ⚡ Deep Dive: Sliding-Window Log Rate Limiter (`deque`) Benchmark & Memory Analysis

In distributed API gateways, a per-key sliding-window log backed by `collections.deque` gives exact burst control in $O(1)$ amortized time per request:

```python
from collections import defaultdict, deque
import time


class SlidingWindowRateLimiter:
    """Exact sliding-window rate limiter using per-key deque timestamps."""

    def __init__(self, max_requests: int, window_sec: float) -> None:
        self.max_requests = max_requests
        self.window_sec = window_sec
        self._hits: dict[str, deque[float]] = defaultdict(deque)

    def allow(self, key: str, now: float | None = None) -> bool:
        ts = time.monotonic() if now is None else now
        q = self._hits[key]
        cutoff = ts - self.window_sec
        while q and q[0] <= cutoff:
            q.popleft()
        if len(q) >= self.max_requests:
            return False
        q.append(ts)
        return True

    def evict_idle_keys(self, now: float | None = None) -> int:
        """Prevent unbounded dict growth from one-off client keys."""
        ts = time.monotonic() if now is None else now
        cutoff = ts - self.window_sec
        stale = [k for k, q in self._hits.items() if not q or q[-1] <= cutoff]
        for k in stale:
            del self._hits[k]
        return len(stale)


limiter = SlidingWindowRateLimiter(max_requests=2, window_sec=10.0)
print("t=1.0:", limiter.allow("ip:1", 1.0))   # True
print("t=2.0:", limiter.allow("ip:1", 2.0))   # True
print("t=3.0:", limiter.allow("ip:1", 3.0))   # False (429)
print("t=12.0:", limiter.allow("ip:1", 12.0)) # True (1.0 evicted!)
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q61–Q65)

### Q61: Why does `evict_idle_keys` matter in a `defaultdict(deque)` rate limiter?
**Answer**: Even though each `deque` bounds its timestamps to `window_sec`, inactive client IPs leave empty or stale entries in `self._hits` forever—causing a slow $O(\text{unique\_ips})$ memory leak unless periodically swept.

### Q62: How does `collections.ChainMap.new_child(m)` work for scoped symbol tables?
**Answer**: `cm.new_child(scope_dict)` returns a new `ChainMap` with `scope_dict` prepended at `maps[0]` in $O(1)$ without mutating or copying the parent `ChainMap`—ideal for compilers, template engines, and nested config overrides.

### Q63: What is `list.clear()` vs `lst = []` when another variable references the same list?
**Answer**: `lst.clear()` (or `del lst[:]`) empties the existing `PyListObject` in-place so all aliases see `[]`. `lst = []` only rebinds the local name `lst` to a new empty list, leaving other aliases pointing to the old data.

### Q64: Why is `set` faster than `dict` when you only need membership testing (`x in seen`)?
**Answer**: Both are $O(1)$ hash lookups, but `set` stores only `(hash, key)` in `setentry` (16 bytes/slot) without allocating/storing `me_value` pointers (`None`) or maintaining insertion-order `dk_entries`.

### Q65: How does `array.array.tobytes()` / `frombytes()` work for IPC or file I/O?
**Answer**: `arr.tobytes()` copies the raw C buffer directly in a single `memcpy` (orders of magnitude faster than `json.dumps(py_list)` for large numeric vectors), and `arr.frombytes(raw)` reconstructs it directly without Python loop overhead.


---

## 🧩 Deep Dive: Custom `collections.abc.MutableSet` (Case-Insensitive Tag Set)

When you need a `set` that normalizes keys (e.g., lowercase HTTP scopes, email addresses, or feature tags) without duplicating normalization logic across callers, inherit from `collections.abc.MutableSet`:

```python
from collections.abc import Iterator, MutableSet


class CaseInsensitiveSet(MutableSet[str]):
    """MutableSet preserving first-seen casing while comparing/hashing case-insensitively."""

    def __init__(self, items: tuple[str, ...] | list[str] = ()) -> None:
        self._map: dict[str, str] = {}
        for item in items:
            self.add(item)

    def __contains__(self, value: object) -> bool:
        return isinstance(value, str) and value.casefold() in self._map

    def __iter__(self) -> Iterator[str]:
        return iter(self._map.values())

    def __len__(self) -> int:
        return len(self._map)

    def add(self, value: str) -> None:
        key = value.casefold()
        if key not in self._map:
            self._map[key] = value

    def discard(self, value: str) -> None:
        self._map.pop(value.casefold(), None)

    def __repr__(self) -> str:
        return f"CaseInsensitiveSet({list(self._map.values())!r})"


tags = CaseInsensitiveSet(["Python", "FastAPI"])
tags.add("python")  # Ignored: casefold match already exists!
print("Tags:", tags, "| 'FASTAPI' in tags:", "FASTAPI" in tags)
```

---

## 📊 Deep Dive: `bisect` Time-Series As-Of Join (Financial / Telemetry Lookup)

In quantitative finance and telemetry, you often need an **as-of join**: given sorted `(timestamp, value)` events, find the most recent value at or before `query_ts` in **$O(\log n)$**:

```python
import bisect


def asof_lookup(timestamps: list[float], values: list[str], query_ts: float) -> str | None:
    """Return the latest value with timestamp <= query_ts in O(log n)."""
    idx = bisect.bisect_right(timestamps, query_ts) - 1
    return values[idx] if idx >= 0 else None


ts_log = [10.0, 25.0, 40.0]
states = ["INIT", "WARM", "READY"]
print("At t=9.9:", asof_lookup(ts_log, states, 9.9))    # None
print("At t=25.0:", asof_lookup(ts_log, states, 25.0))  # 'WARM'
print("At t=39.9:", asof_lookup(ts_log, states, 39.9))  # 'WARM'
```
