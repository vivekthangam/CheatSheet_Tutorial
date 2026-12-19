| [⬅️ Roadmap](00_README_learning_roadmap.md) | [🏠 Home](../README.md) | [Module 02: Data Structures ➡️](02_data_structures_collections_module.md) |
| :--- | :--- | :--- |

# 🐍 Module 01: Python Keywords, Syntax, Variables, Memory Model & Control Flow

---

## Detailed Plain-English Explanation (Start Here!)

Welcome to Python! This module covers the **building blocks of every Python program**: the reserved words Python understands (**keywords**), how code is structured (**syntax**), how data is stored and named (**variables & memory**), and how decisions and loops work (**control flow**).

Before diving into code, here are the core ideas in plain English:

- **Dynamic & Strong Typing**: In Python, a variable name (like `x = 5`) is like a **sticky note** attached to a value in memory, rather than a locked box that can only hold integers. You can move the sticky note `x` to `"hello"` later (**dynamic typing**). However, Python is still **strongly typed**: it will never silently mash incompatible types together (`"5" + 3` raises a `TypeError` instead of guessing `"53"` or `8`).
- **CPython & Bytecode**: When you run `python app.py`, standard Python (**CPython**) first translates your readable text into compact instructions called **bytecode** (cached in `__pycache__/*.pyc` so the next run starts faster) and then executes those instructions step-by-step inside the **Python Virtual Machine (PVM)**.
- **Indentation Instead of Braces**: Python groups code blocks (inside `if`, `for`, `def`, `class`) using **4 spaces of indentation** after a colon `:`, rather than `{ ... }` curly braces or `;` semicolons.
- **`None` (The "Nothing Here" Value)**: When a function has nothing to return or a variable has no value yet, Python uses the single built-in object `None`. Always check for it with `is None` / `is not None`.
- **LEGB Scope Rule**: Whenever you read a variable name, Python searches four places in strict order: **L**ocal (inside the current function) $\to$ **E**nclosing (an outer function wrapping this one) $\to$ **G**lobal (top level of the file) $\to$ **B**uilt-in (names like `len` or `print`).
- **Automatic Memory Cleanup (Refcounting + GC)**: Every object tracks how many sticky notes point to it (**reference counting**). When that count drops to `0`, Python frees the memory immediately; a cyclic **garbage collector (GC)** cleans up circular references.

> **Need more plain-English definitions?** Check [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) anytime a technical term feels unfamiliar.

---

## For Java Developers

If you are coming from Java, you already know how types, loops, and the JVM work. The table below maps your Java mental model directly to Python 3.12+ so you can see what stays the same and what flips.

## 1. Big-Picture Mental Model: Java (JVM) vs. Python (CPython)

Before writing a single line of Python, rewire how you think about compilation, types, and blocks.

| Concept | Java (HotSpot JVM) | Python (CPython 3.12+) |
| :--- | :--- | :--- |
| **Execution Model** | `javac` compiles `.java` $\to$ `.class` bytecode $\to$ JVM executes + JIT compiles hot paths to native machine code. | CPython compiles `.py` $\to$ `.pyc` bytecode (cached in `__pycache__/`) $\to$ Python Virtual Machine (PVM) interprets bytecode. |
| **Type System** | **Static & Strong**: Variables have types (`int x = 5;`). Checked at compile time. | **Dynamic & Strong**: **Objects** have types; **variables are untyped labels/references** (`x = 5`). Python will *never* silently coerce `"5" + 3` like JavaScript (`TypeError`). |
| **Code Blocks** | Curly braces `{ ... }` and semicolons `;`. | **Indentation** (4 spaces per PEP 8) and colons `:`. No semicolons needed. |
| **Nullability** | `null` (can be assigned to any reference type, causes `NullPointerException`). | `None` (singleton object of `NoneType`, causes `AttributeError` or `TypeError` if misused). |
| **Entry Point** | `public static void main(String[] args)` inside a `class`. | Top-level script execution guarded by `if __name__ == "__main__":`. |
| **Constants** | `public static final int MAX = 100;` (compiler-enforced). | `MAX = 100` (naming convention only; `typing.Final` is checked by static tools like `mypy`, not at runtime). |
| **Primitives vs Objects** | 8 primitives (`int`, `double`, `boolean`, etc.) live on stack/inline; `Integer` is boxed on heap. | **Everything is an object** on the heap (`int`, `float`, `bool`, functions, classes, modules). |

### How `.py` Becomes Execution
1. **Lexing & Parsing**: Source `.py` is tokenized and parsed into an Abstract Syntax Tree (AST).
2. **Bytecode Compilation**: AST is compiled to platform-independent CPython bytecode (`.pyc` in `__pycache__/`). You can inspect it with `dis.dis(fn)`.
3. **PVM Evaluation Loop**: CPython's stack-based virtual machine (`_PyEval_EvalFrameDefault`) executes bytecode instructions one by one.

---

## 2. Complete Python Keywords Catalog (All 35 Hard + 4 Soft Keywords)

Python 3.12 has **35 hard keywords** (reserved identifiers you cannot use as variable names) and **4 soft keywords** (`match`, `case`, `_`, `type`, which are only keywords in specific syntactic contexts). You can verify this at runtime via `import keyword; print(keyword.kwlist, keyword.softkwlist)`.

### 2.1 Value & Singleton Keywords: `True`, `False`, `None`

#### Description
* `True` and `False` are the only two instances of `bool`. **Crucial Java difference**: in Python, `bool` is a **subclass of `int`** (`True == 1`, `False == 0`, `isinstance(True, int)` is `True`).
* `None` is the sole instance of `NoneType`. It represents the absence of a value (like Java `null` or `void` return). Functions without an explicit `return` statement implicitly return `None`.

#### Input/Output (I/O) & Syntax
* Literals: `True`, `False`, `None` (capitalized—unlike Java's `true`, `false`, `null`).
* Identity check: `x is None` / `x is not None` (returns `bool`).

#### Java-to-Python Comparison
| Java | Python | Notes |
| :--- | :--- | :--- |
| `boolean flag = true;` | `flag: bool = True` | Capitalized in Python. |
| `if (obj == null)` | `if obj is None:` | Always use `is None`, **never** `== None` (custom `__eq__` can lie!). |
| `void log(String msg)` | `def log(msg: str) -> None:` | Returning nothing returns `None`. |

#### Edge Cases
* Because `bool` subclasses `int`, `True + True == 2` and `sum([True, False, True]) == 2`.
* Never test `if x == True:` or `if x is True:` for truthiness; use `if x:`. Use `is None` specifically for `None`.

```python
# Runnable Example: True, False, None
def find_user_email(user_id: int) -> str | None:
    """Look up a user email; returns None if not found."""
    db = {1: "alice@example.com", 2: "bob@example.com"}
    return db.get(user_id)  # Returns None when key is missing (no KeyError)


email = find_user_email(99)
# Always use `is None` / `is not None` (PEP 8 E711)
if email is None:
    print("User not found (returned None)")

# bool is a subclass of int
flags = [True, False, True, True]
print(f"Active count: {sum(flags)}")          # 3
print(f"isinstance(True, int): {isinstance(True, int)}")  # True
```

---

### 2.2 Logical, Identity & Membership Keywords: `and`, `or`, `not`, `is`, `in`

#### Description
* `and`, `or`, `not`: Boolean logic operators with **short-circuiting**.
  * **Huge Java Difference**: `and` and `or` do **not** necessarily return `bool`! They return **one of the actual operands** (the last evaluated value).
    * `a and b`: Evaluates `a`. If falsy, returns `a`; otherwise evaluates and returns `b`.
    * `a or b`: Evaluates `a`. If truthy, returns `a`; otherwise evaluates and returns `b`.
    * `not a`: Always returns a `bool` (`True` or `False`).
* `is` / `is not`: **Pointer / object identity** comparison (`id(a) == id(b)`). Equivalent to Java's `==` on object references.
* `in` / `not in`: **Membership test** (calls `__contains__`, or falls back to `__iter__`). Equivalent to Java's `collection.contains(x)` or `str.contains(sub)`.

#### Input/Output (I/O)
* `x and y` $\to$ returns `x` or `y` (type `X | Y`).
* `x or y` $\to$ returns `x` or `y` (type `X | Y`).
* `not x` $\to$ returns `bool`.
* `x is y` $\to$ returns `bool`.
* `x in container` $\to$ returns `bool`.

#### Java-to-Python Comparison
| Java | Python | Behavior Difference |
| :--- | :--- | :--- |
| `a && b` | `a and b` | Python returns operand value, not forced `boolean`. |
| `a \|\| b` | `a or b` | Used idiomatically for fallbacks: `name = input_name or "Guest"`. |
| `!flag` | `not flag` | Lower precedence than comparisons (`not a == b` means `not (a == b)`). |
| `a == b` (refs) | `a is b` | Java `==` compares references; Python `==` calls `.equals()` (`__eq__`). |
| `a.equals(b)` | `a == b` | Value equality in Python is `==`! |
| `list.contains(x)` | `x in my_list` | Works on `list`, `tuple`, `set`, `dict` (checks keys!), `str`. |

#### Edge Cases
* **Small Integer & String Interning Trap**: CPython caches integers `-5` to `256` and certain identifier-like strings. Thus `a = 256; b = 256; a is b` is `True`, whereas `a = 257; b = 257; a is b` can be `False` (when evaluated separately). **Never use `is` for value comparison**—only for `None` or sentinel singletons (`object()`).
* **Falsy Fallback Gotcha**: `port = user_port or 8080` turns `user_port = 0` into `8080` because `0` is falsy! Use `port = user_port if user_port is not None else 8080` when `0` or `""` are valid values.

```python
# Runnable Example: and, or, not, is, in
raw_name = ""
# `or` returns the first truthy operand
display_name = raw_name or "Anonymous"
print(display_name)  # "Anonymous"

# `and` returns the first falsy operand, or the last operand if all are truthy
user = {"active": True, "role": "admin"}
role = user and user.get("role")
print(role)  # "admin"

# `is` vs `==`
list_a = [1, 2, 3]
list_b = [1, 2, 3]
print(f"Value equal (==): {list_a == list_b}")  # True (like Java .equals)
print(f"Same object (is): {list_a is list_b}")  # False (like Java ==)

# `in` on dict checks KEYS, not values!
print(f"'role' in user: {'role' in user}")      # True
print(f"'admin' in user: {'admin' in user}")    # False
print(f"'admin' in user.values(): {'admin' in user.values()}")  # True
```

---

### 2.3 Scope, Binding & Deletion Keywords: `global`, `nonlocal`, `del` (+ Walrus `:=`)

#### Description
Python resolves variable names using the **LEGB Rule** (searched in order):
1. **L**ocal: Inside the current function/lambda.
2. **E**nclosing: Inside any enclosing (outer) functions (closures).
3. **G**lobal: Module-level namespace (`__main__` or imported module).
4. **B**uilt-in: Python's `builtins` module (`len`, `print`, `int`, `Exception`).

* `global x`: Declares that assignments to `x` inside the current function mutate the **module-level** `x`, instead of creating a new local variable.
* `nonlocal x`: Declares that assignments to `x` inside a nested function mutate the **enclosing function's** `x` (Java lambdas can't even do this—Java requires variables to be `final` or effectively final!).
* `del target`: Unbinds a variable name from the current namespace, or deletes an item/slice from a mutable container (`del my_list[0]`, `del my_dict["k"]`). **Does NOT directly free memory** like C++ `delete`; it only decrements the reference count.
* `:=` (Assignment Expression / Walrus Operator, PEP 572): Assigns a value to a variable **as part of an expression** (e.g., inside `if` or `while` conditions).

#### Edge Cases
* **UnboundLocalError**: If a function reads `x` and *anywhere* later in that function assigns `x = ...` without `global`/`nonlocal`, Python marks `x` as local for the *entire* function at compile time, raising `UnboundLocalError` on the read!
* **Shadowing Built-ins**: Doing `list = [1, 2]` or `id = 5` silently shadows the built-in `list()` or `id()` in that scope. Avoid naming variables `list`, `dict`, `str`, `id`, `type`, `input`, `sum`.

```python
# Runnable Example: LEGB, global, nonlocal, del, and := (Walrus)
rate = 0.05  # Global


def make_counter(start: int = 0):
    count = start  # Enclosing

    def increment(step: int = 1) -> int:
        nonlocal count  # Mutates enclosing `count` (impossible in Java lambdas!)
        count += step
        return count

    return increment


counter = make_counter(10)
print(counter(2))  # 12
print(counter(5))  # 17


def update_global_rate(new_rate: float) -> None:
    global rate
    rate = new_rate


# Walrus operator `:=` avoids calling len() or regex twice
lines = ["INFO ok", "ERROR disk full", "WARN high cpu"]
if (err_count := sum(1 for line in lines if "ERROR" in line)) > 0:
    print(f"Alert: {err_count} errors found")

# `del` unbinds names or removes dict/list entries
cache = {"a": 1, "b": 2}
del cache["a"]
print(cache)  # {'b': 2}
```

---

### 2.4 Branching & Pattern Matching: `if`, `elif`, `else`, `match`, `case`

#### Description
* `if` / `elif` / `else`: Standard conditional branching. Note `elif` (not `else if`). Parentheses around conditions are optional and omitted by convention.
* **Ternary Expression**: `true_val if condition else false_val` (note the order: value first, condition in the middle—opposite of Java's `cond ? a : b`).
* `match` / `case` (Python 3.10+ **Structural Pattern Matching**, soft keywords): Far more powerful than Java's `switch` (even Java 21 pattern matching). It destructures sequences, mappings, class attributes, supports `|` (OR patterns), `as` (binding), `_` (wildcard), and `if` guards.

#### Edge Cases
* In `match/case`, a bare name like `case status:` is a **capture pattern** (matches anything and binds it to `status`!), NOT a constant lookup! To match against a constant/enum, use a dotted name like `case HttpStatus.OK:`.
* `case _:` is the wildcard fallback (like Java `default:`), and `_` does not bind a variable.

```python
# Runnable Example: if/elif/else, ternary, and Structural Pattern Matching
from enum import Enum


class Role(Enum):
    ADMIN = "admin"
    USER = "user"


def route_command(command: dict) -> str:
    match command:
        # Match exact dict keys & bind values
        case {"action": "login", "user": str(username), "role": Role.ADMIN}:
            return f"Admin login granted for {username}"
        # Guard clause (`if`) + OR pattern (`|`)
        case {"action": "delete" | "purge", "id": int(item_id)} if item_id > 0:
            return f"Deleting record #{item_id}"
        # Sequence unpacking inside match
        case {"action": "batch", "items": [first, *rest]}:
            return f"Batch starting with {first}, plus {len(rest)} more"
        # Wildcard fallback
        case _:
            return "Unknown or invalid command"


print(route_command({"action": "login", "user": "vikki", "role": Role.ADMIN}))
print(route_command({"action": "purge", "id": 42}))
print(route_command({"action": "batch", "items": ["A", "B", "C"]}))

# Ternary expression: a if cond else b
age = 20
tier = "adult" if age >= 18 else "minor"
print(tier)
```

---

### 2.5 Loops & Iteration Control: `for`, `while`, `break`, `continue`, `pass`, `else`

#### Description
* `for item in iterable:`: Python has **only** the enhanced `for-each` loop (no C-style `for (int i = 0; i < n; i++)`). Use `range(start, stop, step)` for numeric loops, `enumerate(seq)` for index+value, and `zip(a, b)` for parallel iteration.
* `while condition:`: Loops while `condition` is truthy. Python has **no `do-while` loop**; emulate it with `while True: ... if cond: break`.
* `break`: Exits the innermost loop immediately.
* `continue`: Skips to the next iteration of the innermost loop.
* `pass`: A **no-op statement** (placeholder where syntax requires an indented body, like an empty `class` or `except` block). Java uses `{}` for this.
* **`for ... else:` / `while ... else:`**: The `else` block runs **only if the loop completed normally without hitting `break`**. Think of it as `nobreak:`.

#### Edge Cases
* **Mutating a list while iterating**: `for x in items: items.remove(x)` skips elements! Iterate over a copy `items[:]` or build a new list with a comprehension.
* `range(10)` is a lazy `range` object (O(1) memory), not a materialized list.

```python
# Runnable Example: for/else, while, enumerate, zip, pass
def find_first_negative(nums: list[int]) -> int | None:
    for idx, val in enumerate(nums):
        if val < 0:
            print(f"Found negative {val} at index {idx}")
            break
    else:
        # Runs ONLY if `break` was never executed
        print("All numbers are non-negative!")
        return None
    return val


find_first_negative([10, 20, 30])       # Triggers else
find_first_negative([10, -5, 30])       # Hits break, skips else


class NotImplementedYet:
    pass  # Syntax requires a body; `pass` is a zero-cost no-op
```

---

### 2.6 Exception Handling & Assertions: `try`, `except`, `else`, `finally`, `raise`, `assert`

#### Description
* Python has **no checked exceptions** (unlike Java's `throws IOException`). Every exception is unchecked.
* `try:`: Code that may raise an exception.
* `except ExcType as e:`: Catches `ExcType` (or tuple of types `except (ValueError, KeyError) as e:`).
* `else:` (on `try`): Runs **only if `try` succeeded with NO exception**. (Best practice: put post-try logic here so you don't accidentally catch exceptions from code that wasn't supposed to be guarded).
* `finally:`: **Always runs** (cleanup), even if an exception occurred or `return` was executed.
* `raise Exc("msg")` / `raise NewExc("msg") from orig_exc`: Throws an exception, optionally preserving `__cause__` (exception chaining, like Java `new CustomException("msg", e)`). Bare `raise` re-throws the current exception preserving its original traceback.
* `assert condition, "message"`: Raises `AssertionError` if `condition` is falsy. **CRITICAL EDGE CASE**: Running Python with `-O` (optimize) **strips all `assert` statements completely**! Never use `assert` for production input validation or security checks—use `if ...: raise ValueError(...)`.

```python
# Runnable Example: try/except/else/finally and exception chaining
class ConfigError(RuntimeError):
    """Domain-specific configuration error."""


def parse_port(raw: str) -> int:
    try:
        port = int(raw)
    except ValueError as exc:
        # Exception chaining (`from exc`) preserves root cause
        raise ConfigError(f"Invalid port string: {raw!r}") from exc
    else:
        # Runs only if int(raw) succeeded
        if not (1 <= port <= 65535):
            raise ConfigError(f"Port out of range: {port}")
        return port
    finally:
        # Always executes (e.g., metrics/cleanup)
        pass


try:
    parse_port("abc")
except ConfigError as err:
    print(f"Caught: {err} | Root cause: {err.__cause__!r}")
```

---

### 2.7 Functions, Generators, Classes, Modules, Contexts & Async Keywords

Let's examine the remaining 12 hard keywords in detail (each is explored further in Modules 03 and 04):

#### `def`, `return`, `lambda`
* **Description**: `def` binds a function object to a name. `return` exits the function and hands an object back to the caller (or `None` if omitted / bare `return`). `lambda` creates an anonymous, single-expression function object.
* **I/O**: `def name(params) -> ReturnType:` $\to$ creates `types.FunctionType`. `lambda args: expr` $\to$ returns the value of `expr` (no `return` keyword allowed!).
* **Java Equivalent**: Methods (`def`), `return`, and Java lambdas (`x -> x * 2`). Unlike Java, Python lambdas **cannot** contain statements (`if/else` blocks, `for` loops, or assignments)—only a single expression.
* **Edge Case**: Default parameter values in `def` are evaluated **once at function definition time**, not on each call! Never use `def f(x=[])` (covered in Module 03).

```python
# Runnable Example: def, return, lambda
def compute_tax(amount: float, rate: float = 0.08) -> float:
    """Return tax amount; bare `return` would return None."""
    if amount <= 0:
        return 0.0
    return round(amount * rate, 2)


# Single-expression lambda (no `return` keyword, no multi-line statements)
apply_discount = lambda price, pct=0.10: round(price * (1 - pct), 2)
print(compute_tax(100.0), apply_discount(100.0))  # 8.0 90.0
```

#### `yield`, `yield from`
* **Description**: Turns any `def` function into a **generator function**. Instead of returning a single value and destroying the stack frame, `yield` suspends execution, emits a value, and saves local state on the heap until `next()` is called again. `yield from sub_iter` delegates iteration directly to another iterable/generator.
* **I/O**: Calling a generator function does **not** run its body—it returns a `Generator[YieldType, SendType, ReturnType]` iterator.
* **Java Equivalent**: Implementing `Iterator<T>` with a manual state machine, or `Stream.generate(...)`.

```python
# Runnable Example: yield and yield from
def countdown(n: int):
    while n > 0:
        yield n  # Suspends here and emits `n`
        n -= 1


def combined_streams():
    yield from countdown(3)   # Delegates to countdown(3)
    yield from ["LIFTOFF!"]   # Delegates to list


print(list(combined_streams()))  # [3, 2, 1, 'LIFTOFF!']
```

#### `class`
* **Description**: Defines a new user-defined type (class object). Unlike Java, a `class` block is **executable code**—statements inside `class` run at definition time to populate the class namespace!
* **I/O**: `class Name(Base1, Base2):` $\to$ creates a `type` instance bound to `Name`.
* **Java Equivalent**: `class Name extends Base1 implements I1, I2`. Python supports true multiple inheritance (resolved via C3 MRO).

```python
# Runnable Example: class body executes at definition time
class ServiceConfig:
    DEFAULT_TIMEOUT = 30  # Class attribute

    def __init__(self, host: str) -> None:
        self.host = host  # Instance attribute (bound to `self`, like Java `this`)


cfg = ServiceConfig("api.internal")
print(cfg.host, ServiceConfig.DEFAULT_TIMEOUT)
```

#### `import`, `from`, `as`
* **Description**: Loads modules or packages into `sys.modules` (cached singleton per interpreter) and binds names in the current namespace. `as` creates a local alias (or binds an exception/context manager variable).
* **I/O**:
  * `import pkg.mod` $\to$ binds `pkg` (must access `pkg.mod.fn`).
  * `import pkg.mod as m` $\to$ binds `m` directly.
  * `from pkg.mod import fn as f` $\to$ binds `f` directly.
* **Java Equivalent**: `import com.example.MyClass;` (Java has no `as` alias for colliding class names; Python solves name collisions trivially with `import a.User as AUser`).
* **Edge Cases**:
  * Avoid `from module import *` in production—it pollutes your namespace and breaks static analysis.
  * Circular imports (`a.py` imports `b.py` which imports `a.py`) fail with `ImportError` / `AttributeError` if top-level symbols aren't defined yet.

```python
# Runnable Example: import, from, as
import math as m                  # Alias module
from datetime import datetime, timezone as tz  # Alias specific symbol

print(m.sqrt(144))                # 12.0
print(datetime.now(tz.utc).isoformat())
```

#### `with`
* **Description**: Deterministic resource management via the **Context Manager Protocol** (`__enter__` and `__exit__`). Guarantees cleanup even if an exception is raised inside the block.
* **I/O**: `with expr as var:` binds the return value of `expr.__enter__()` to `var` (note: `var` may be `expr` itself, or a different handle).
* **Java Equivalent**: `try (BufferedReader br = new BufferedReader(...)) { ... }` (`AutoCloseable`).
* **Edge Case**: Variables bound in `with ... as f:` **remain in scope** after the `with` block exits (unlike Java's `try-with-resources`), though the resource itself is closed!

```python
# Runnable Example: `with` statement (multiple resources in one header)
import io

buf_in = io.StringIO("line1\nline2\n")
buf_out = io.StringIO()

# Parenthesized multi-line `with` (Python 3.10+)
with (
    buf_in as src,
    buf_out as dst,
):
    for line in src:
        dst.write(line.upper())

# Notice `dst` is closed after `with`, so check before exiting or use `getvalue()` inside
```

#### `async`, `await`
* **Description**: Native cooperative multitasking (coroutines) on an event loop (`asyncio`). `async def` defines a coroutine function; `await` suspends the coroutine until an awaitable (`Coroutine`, `Task`, `Future`) completes, yielding control back to the event loop. `async for` and `async with` support asynchronous iteration and context managers.
* **I/O**: Calling `async def f()` returns a **coroutine object** (it does NOT execute until `await`ed or scheduled with `asyncio.run()` / `asyncio.create_task()`).
* **Java Equivalent**: `CompletableFuture` chains or Project Loom virtual threads (`Thread.startVirtualThread`).
* **Edge Case**: Calling a blocking function like `time.sleep(5)` inside an `async def` freezes the **entire event loop**! Always use `await asyncio.sleep(5)`.

```python
# Runnable Example: async / await
import asyncio


async def fetch_service_health(name: str, delay: float) -> str:
    await asyncio.sleep(delay)  # Non-blocking suspension
    return f"{name}: OK"


async def main() -> None:
    # Run concurrently on a single thread
    results = await asyncio.gather(
        fetch_service_health("auth", 0.05),
        fetch_service_health("billing", 0.05),
    )
    print(results)


asyncio.run(main())
```

### 2.8 Complete 35 Hard + 4 Soft Keywords Master Reference Matrix

| Keyword | Category | Java Counterpart | Key Python Gotcha |
| :--- | :--- | :--- | :--- |
| `False`, `True` | Boolean | `false`, `true` | Subclass of `int` (`True == 1`) |
| `None` | Nullability | `null` | Singleton; always check `is None` |
| `and`, `or`, `not` | Logic | `&&`, `\|\|`, `!` | `and`/`or` return operand, not `bool` |
| `is` | Identity | `==` (objects) | Never use for value equality |
| `in` | Membership | `.contains()` | On `dict`, checks keys only |
| `if`, `elif`, `else` | Branching | `if`, `else if`, `else` | `elif`, no parentheses needed |
| `for`, `while` | Loops | `for (T x : c)`, `while` | No `do-while`; `else:` runs if no `break` |
| `break`, `continue` | Loop control | `break`, `continue` | No labeled `break outer;` in Python |
| `pass` | No-op | `{}` | Placeholder for empty blocks |
| `try`, `except`, `finally` | Exceptions | `try`, `catch`, `finally` | No checked exceptions; `else:` if no error |
| `raise` | Throw | `throw` | `raise X from Y` for chaining |
| `assert` | Debug check | `assert` | Stripped completely with `python -O`! |
| `def`, `return` | Functions | Methods, `return` | Default args evaluated once at `def` time |
| `lambda` | Anonymous fn | `x -> expr` | Single expression only |
| `yield` | Generator | Custom `Iterator` | Suspends frame; lazy evaluation |
| `class` | OOP | `class` | Class body executes at definition time |
| `global`, `nonlocal` | Scope | Static field / none | Needed only to *rebind* outer names |
| `del` | Unbind/Delete | `map.remove()` / none | Unbinds name; does not force GC |
| `import`, `from`, `as` | Modules | `import` | Cached in `sys.modules` |
| `with` | Resources | `try-with-resources` | Variable stays in scope after `with` |
| `async`, `await` | Coroutines | `CompletableFuture` | Must `await` or schedule; don't block loop |
| `match`, `case`, `_` *(soft)* | Pattern match | `switch` (Java 21) | Bare `case x:` captures, doesn't compare! |
| `type` *(soft, 3.12+)* | Type alias | `typedef`-like alias | `type Vector = list[float]` |

---

## 3. Variables, Memory Model, Mutability & Type Hints

### 3.1 Everything Is an Object & References

In Java, `int a = 10;` stores `10` directly on the stack. In Python, `a = 10` creates an `int` object on the heap (with `ob_refcnt`, `ob_type`, and value `10`) and binds the name `a` in the current scope's symbol table (a dict or fast-local array) to point to that object.

* `id(obj)`: Returns the unique integer memory address (in CPython) of the object.
* `type(obj)`: Returns the exact runtime class of `obj`.
* `isinstance(obj, cls)` / `issubclass(sub, cls)`: Preferred over `type(obj) == cls` because it respects inheritance (just like Java `obj instanceof MyClass`).
* `sys.getrefcount(obj)`: Returns current reference count (always at least 1 higher during the call because the argument itself holds a temporary reference).

### 3.2 Mutable vs. Immutable Types

| Category | Python Types | Java Analogy | Behavior on Reassignment / Mutation |
| :--- | :--- | :--- | :--- |
| **Immutable** | `int`, `float`, `bool`, `str`, `bytes`, `tuple`, `frozenset` | `String`, `Integer`, `List.of()` | Operations like `s += "!"` allocate a **new object** and rebind the variable. Safe as `dict` keys / `set` elements. |
| **Mutable** | `list`, `dict`, `set`, `bytearray`, custom classes | `ArrayList`, `HashMap`, `HashSet` | Operations like `lst.append(4)` mutate **in place**; all variables referencing that object see the change! |

### 3.3 Assignment vs. Shallow Copy vs. Deep Copy

```python
import copy

original = [[1, 2], [3, 4]]

# 1. Assignment: just another label pointing to the SAME list object
alias = original
alias[0][0] = 99
print(original)  # [[99, 2], [3, 4]] -> mutated!

# 2. Shallow Copy: new outer list, but inner lists are STILL shared references
shallow = original.copy()  # or list(original) or original[:] or copy.copy(original)
shallow.append([5, 6])     # Outer list differs
shallow[0][1] = 88         # Inner list STILL mutates original!
print(original)            # [[99, 88], [3, 4]]

# 3. Deep Copy: recursively clones all nested objects
deep = copy.deepcopy(original)
deep[0][0] = 0
print(original)            # [[99, 88], [3, 4]] -> untouched!
```

### 3.4 Type Hints (PEP 484, 585, 604, 695)

Python type hints are **metadata stored in `__annotations__`**. CPython does **not** enforce them at runtime; static type checkers (`mypy`, `pyright`) and runtime libraries (`pydantic`, `fastapi`) read them.

```python
from typing import Final, Literal, Any

MAX_RETRIES: Final[int] = 3
LogLevel = Literal["INFO", "WARN", "ERROR"]  # Type alias (Python 3.12 also has `type LogLevel = ...`)


def process_items(
    items: list[str],             # PEP 585: lowercase `list[str]` (Python 3.9+)
    limit: int | None = None,     # PEP 604: `X | Y` union (Python 3.10+)
    metadata: dict[str, Any] | None = None,
) -> tuple[int, list[str]]:
    selected = items[:limit] if limit is not None else items
    return len(selected), selected
```

---

## 4. Built-in Scalar Types, Strings, Formatting & Operators

### 4.1 Numbers: `int`, `float`, `Decimal`, `complex`
* **`int`**: Arbitrary precision! Never overflows (`10 ** 100` works natively, unlike Java `long` which overflows at $2^{63}-1$; Python `int` acts like Java `BigInteger` automatically).
* **`float`**: 64-bit IEEE 754 double precision (same as Java `double`). Never compare floats with `==`; use `math.isclose(a, b, rel_tol=1e-9)`.
* **`decimal.Decimal`**: Exact base-10 arithmetic for finance (equivalent to Java `BigDecimal`). Always construct from strings: `Decimal("0.1") + Decimal("0.2") == Decimal("0.3")`.

### 4.2 Truthiness & Falsiness
Any object can be evaluated in a boolean context (`if x:`, `bool(x)`).
* **Falsy values**: `False`, `None`, `0`, `0.0`, `0j`, `""`, `[]`, `()`, `{}`, `set()`, `range(0)`, or any custom object where `__bool__()` returns `False` or `__len__()` returns `0`.
* **Everything else is Truthy**.

### 4.3 Strings (`str`), Slicing, Methods & Formatting

* Strings are immutable sequences of Unicode code points (no separate `char` type—a character is a `str` of length 1).
* **Slicing**: `s[start:stop:step]` (end-exclusive `stop`; negative indices count from the end; `s[::-1]` reverses a string; out-of-bounds slices never raise `IndexError`, unlike single indexing `s[999]`).
* **f-strings** (Python 3.6+, enhanced in 3.12 to allow nested quotes and comments): Fastest and cleanest formatting.
  * `f"{price:,.2f}"` $\to$ `"1,234.50"`
  * `f"{val:>10}"` $\to$ right-aligned in 10 chars; `f"{val:05d}"` $\to$ zero-padded `"00042"`
  * `f"{user=}"` $\to$ `"user='vikki'"` (instant debug printing!)
* **`str` vs `bytes`**: `str` is text (Unicode); `bytes` is raw binary (`b"hello"`). Convert via `s.encode("utf-8")` and `b.decode("utf-8")`.

#### Essential String Methods (Java `String` $\to$ Python `str`)

| Operation | Java `String` | Python `str` | I/O & Notes |
| :--- | :--- | :--- | :--- |
| Trim whitespace | `s.strip()` / `s.trim()` | `s.strip()` / `s.lstrip()` / `s.rstrip()` | Can pass chars: `s.strip("/")` |
| Split | `s.split(",")` (regex!) | `s.split(",")` (literal!) | Python `str.split()` splits on any whitespace & drops empties; `s.split(",", maxsplit=1)` |
| Join | `String.join(",", list)` | `",".join(iterable)` | Called on the separator, not the list! |
| Replace | `s.replace("a", "b")` | `s.replace("a", "b", count)` | Literal replace (use `re.sub` for regex) |
| Prefix / Suffix | `s.startsWith("x")` | `s.startswith(("x", "y"))` | Accepts a **tuple** of prefixes/suffixes! |
| Find / Contains | `s.indexOf("x")` (`-1`) | `s.find("x")` (`-1`) vs `s.index("x")` (`ValueError`) | Use `"x" in s` for boolean check |
| Case | `s.toLowerCase()` | `s.lower()`, `s.upper()`, `s.casefold()` | Use `casefold()` for Unicode-safe caseless matching |
| Remove prefix/suffix | Manual substring | `s.removeprefix("v")` / `s.removesuffix(".py")` | Python 3.9+; safer than `strip()`! |

```python
# Runnable Example: String slicing, methods, and f-string formatting
raw_header = "  Bearer eyJhbGciOiJIUzI1NiJ9.payload.sig  "
token = raw_header.strip().removeprefix("Bearer ")
header_b64, payload_b64, sig_b64 = token.split(".")
print(f"Header={header_b64!r}, Sig tail={sig_b64[-4:]}")

# `str.strip("abc")` strips ANY character in the set {'a','b','c'}, NOT the substring!
# Common Java-developer bug:
print("tests.py".rstrip(".py"))         # "tests" (worked by luck)
print("happy.py".rstrip(".py"))         # "ha" <-- BUG! Stripped 'p' and 'y' too!
print("happy.py".removesuffix(".py"))   # "happy" <-- SAFE!
```

### 4.4 Operators, Bitwise & Precedence

| Operator | Python Behavior | Java Difference / Pitfall |
| :--- | :--- | :--- |
| `/` | **True division** (`5 / 2 == 2.5`, always returns `float`) | Java `5 / 2 == 2` (integer truncation). |
| `//` | **Floor division** (`5 // 2 == 2`, `-7 // 2 == -4`) | Rounds toward $-\infty$, NOT toward zero! |
| `%` | **Modulo** (`-7 % 3 == 2`, result matches divisor sign) | Java `-7 % 3 == -1` (matches dividend sign). |
| `**` | **Exponentiation** (`2 ** 10 == 1024`) | Java uses `Math.pow(2, 10)` returning `double`. |
| `a < x < b` | **Chained comparisons** (`0 <= score <= 100`) | Valid in Python; compile error in Java! |
| `& \| ^ ~ << >>` | Bitwise AND, OR, XOR, NOT, shifts | Python has **no `>>>`** (unsigned right shift) because `int` has infinite sign-bit precision! |

#### Operator Precedence (Highest $\to$ Lowest)
1. `(...)`, `[...]`, `{...}` (Grouping, literals, comprehensions)
2. `x[i]`, `x[i:j]`, `x(args)`, `x.attr` (Subscript, slice, call, attribute)
3. `await x`
4. `**` (Right-associative: `2 ** 3 ** 2 == 512`, and `-2 ** 2 == -4` because `**` binds tighter than unary `-`!)
5. `+x`, `-x`, `~x` (Unary)
6. `*`, `@`, `/`, `//`, `%`
7. `+`, `-`
8. `<<`, `>>`
9. `&` $\to$ `^` $\to$ `|`
10. `in`, `not in`, `is`, `is not`, `<`, `<=`, `>`, `>=`, `!=`, `==` (All chained comparisons!)
11. `not x`
12. `and`
13. `or`
14. `if ... else` (Ternary)
15. `lambda`
16. `:=` (Walrus)

---

## 5. Top 10 Java-to-Python Migration Traps

| # | Java Habit | Broken Python | Idiomatic Python |
| :--- | :--- | :--- | :--- |
| 1 | `x == null` | `if x == None:` | `if x is None:` |
| 2 | `a.equals(b)` vs `==` | `if name is "vikki":` | `if name == "vikki":` |
| 3 | `x++` / `++x` | `x++` (`SyntaxError`!) | `x += 1` |
| 4 | `for (int i=0; i<n; i++)` | `i = 0; while i < len(arr): ...` | `for i, val in enumerate(arr):` |
| 5 | `if (!list.isEmpty())` | `if len(items) > 0:` | `if items:` |
| 6 | `cond ? a : b` | `cond ? a : b` (`SyntaxError`) | `a if cond else b` |
| 7 | `try { ... } catch (Exception e)` | `except:` (catches `KeyboardInterrupt`/`SystemExit`!) | `except Exception as e:` |
| 8 | `list.add(x)` / `list.size()` | `items.size()` | `items.append(x)` / `len(items)` |
| 9 | `new FileReader(...)` without close | `f = open(...)` | `with open(...) as f:` |
| 10 | `String.format("%s", x)` | `"%s" % x` (legacy) | `f"{x}"` |

---

## 6. Final Real-Time Project: Config-Driven Transaction & Audit Rule Engine

Let's combine **everything** from Module 01 (keywords, `match/case`, walrus `:=`, `for/else`, `try/except/else/finally`, exception chaining, `Decimal`, type hints, f-strings, LEGB, slicing) into a production-grade CLI-ready transaction rule engine.

### How It Works
1. **Input**: Raw transaction event dictionaries (simulating a Kafka/JSON stream).
2. **Validation**: Uses `match/case` structural pattern matching + `Decimal` for exact currency math + chained comparisons.
3. **Rule Evaluation**: Uses walrus `:=` for inline risk-score extraction, `for/else` to detect if any compliance rule triggered `break`, and custom exception chaining (`raise ... from ...`).
4. **Output**: Formatted audit summary using f-strings.

```python
"""
Production-Grade Transaction & Audit Rule Engine (Module 01 Capstone)
Demonstrates: all core keywords, match/case, walrus :=, for/else,
exception chaining, Decimal precision, type hints, and f-string reporting.
"""
from decimal import Decimal, InvalidOperation
from typing import Final

# Module-level constants (conventionally UPPER_SNAKE_CASE + Final hint)
HIGH_VALUE_THRESHOLD: Final[Decimal] = Decimal("10000.00")
BLOCKED_COUNTRIES: Final[frozenset[str]] = frozenset({"KP", "IR", "SY"})


class TransactionValidationError(ValueError):
    """Raised when a raw transaction payload fails schema or domain checks."""


def parse_amount(raw_amount: str | int | float) -> Decimal:
    """Parse monetary amount into exact Decimal without float precision loss."""
    try:
        # Convert via str() so floats like 19.99 don't carry binary artifacts
        amount = Decimal(str(raw_amount))
    except InvalidOperation as exc:
        raise TransactionValidationError(f"Unparseable amount: {raw_amount!r}") from exc
    else:
        if amount <= Decimal("0"):
            raise TransactionValidationError(f"Amount must be positive, got {amount}")
        return amount


def evaluate_transaction(event: dict) -> tuple[str, str]:
    """
    Evaluate a single transaction event using Structural Pattern Matching.
    Returns (decision, reason).
    """
    match event:
        # Pattern 1: Wire transfer with country check & guard
        case {
            "type": "WIRE",
            "tx_id": str(tx_id),
            "amount": raw_amt,
            "country": str(country),
        } if country.upper() in BLOCKED_COUNTRIES:
            return "REJECT", f"[{tx_id}] Sanctions block for country={country.upper()}"

        # Pattern 2: Wire or Card transaction with valid structure
        case {
            "type": "WIRE" | "CARD" as tx_type,
            "tx_id": str(tx_id),
            "amount": raw_amt,
            "risk_signals": list(signals),
        }:
            amount = parse_amount(raw_amt)

            # Walrus operator `:=` computes and tests risk score in one expression
            if (risk_score := len(signals) * 25 + (40 if amount >= HIGH_VALUE_THRESHOLD else 0)) >= 75:
                return "REVIEW", f"[{tx_id}] {tx_type} flagged (risk={risk_score}, amt=${amount:,.2f})"

            # `for ... else` checks if any signal is critical
            for sig in signals:
                if sig == "DEVICE_MISMATCH":
                    return "REVIEW", f"[{tx_id}] Critical signal: {sig}"
            else:
                # Executed only if no `return`/`break` occurred in the loop
                return "APPROVE", f"[{tx_id}] {tx_type} cleared (${amount:,.2f}, risk={risk_score})"

        # Pattern 3: Catch-all for malformed payloads
        case _:
            raise TransactionValidationError(f"Malformed event schema: {event!r}")


def run_batch(events: list[dict]) -> dict[str, int]:
    """Process a batch of events, tracking counts and handling errors gracefully."""
    stats = {"APPROVE": 0, "REVIEW": 0, "REJECT": 0, "ERROR": 0}

    for idx, event in enumerate(events, start=1):
        try:
            decision, reason = evaluate_transaction(event)
        except TransactionValidationError as err:
            stats["ERROR"] += 1
            cause = f" (cause: {err.__cause__})" if err.__cause__ is not None else ""
            print(f"  [{idx:02d}] ERROR   -> {err}{cause}")
        else:
            stats[decision] += 1
            print(f"  [{idx:02d}] {decision:<7} -> {reason}")
        finally:
            # Hook for per-event metrics/tracing flush
            pass

    return stats


if __name__ == "__main__":
    sample_stream: list[dict] = [
        {"type": "CARD", "tx_id": "TX-101", "amount": "249.99", "risk_signals": []},
        {"type": "WIRE", "tx_id": "TX-102", "amount": "15000.00", "country": "US", "risk_signals": ["NEW_IP", "VELOCITY"]},
        {"type": "WIRE", "tx_id": "TX-103", "amount": "500.00", "country": "kp"},
        {"type": "CARD", "tx_id": "TX-104", "amount": "85.00", "risk_signals": ["DEVICE_MISMATCH"]},
        {"type": "CARD", "tx_id": "TX-105", "amount": "not_a_number", "risk_signals": []},
        {"unexpected": "payload"},
    ]

    print("=== Transaction Audit Engine ===")
    summary = run_batch(sample_stream)
    print(f"\nBatch Summary: {summary}")

```

---

## 🔬 Low-Level CPython Internals: Objects, Bytecode, Interning & the GIL

Understanding Python syntax at the surface level lets you write code; understanding how CPython compiles, allocates, interns, and executes that syntax lets you debug memory leaks, CPU bottlenecks, and subtle concurrency bugs in production.

### 1. `PyObject` C-Struct Layout & Reference Counting

Every value in CPython—an `int`, a `str`, a `function`, a `module`, or `None`—is represented on the heap as a C struct whose header is `PyObject` (or `PyVarObject` for variable-length objects like `int`, `str`, `bytes`, `tuple`, `list`).

```c
// Simplified from CPython Include/object.h (64-bit build)
typedef struct _object {
    Py_ssize_t ob_refcnt;   // 8 bytes: reference count (or immortal tag in 3.12+)
    PyTypeObject *ob_type;  // 8 bytes: pointer to the type object (e.g., &PyLong_Type)
} PyObject;

typedef struct {
    PyObject ob_base;       // 16 bytes
    Py_ssize_t ob_size;     // 8 bytes: number of elements / digits
} PyVarObject;
```

- **Minimum Object Overhead**: Even an empty object header is **16 bytes** (`ob_refcnt` + `ob_type`). For `PyVarObject`, the header is **24 bytes** before any payload!
- **Arbitrary-Precision `PyLongObject`**: Unlike C's fixed 64-bit `int64_t`, Python's `int` is a `PyVarObject` storing magnitude in an array of 30-bit digits (`uint32_t ob_digit[]`, base $2^{30}$). A small integer like `42` takes **28 bytes** on 64-bit CPython (`24` bytes `PyVarObject` + `4` bytes `ob_digit[0]`, padded to 8-byte alignment if needed).
- **PEP 683 Immortal Objects (Python 3.12+)**: Singletons like `None`, `True`, `False`, small ints `[-5, 256]`, and interned strings used to suffer from cache-line ping-ponging in multi-core/subinterpreter workloads because every `Py_INCREF`/`Py_DECREF` mutated `ob_refcnt`. Python 3.12 introduced immortal objects with `ob_refcnt = _Py_IMMORTAL_REFCNT` (`0xFFFFFFFF` on 32-bit / `0x00000000FFFFFFFF` or high-bit sentinel on 64-bit), making `Py_INCREF`/`Py_DECREF` a no-op for them.

```python
import sys

x = 10_000_000
print("Size of 10_000_000 (bytes):", sys.getsizeof(x))       # 28 bytes
print("Size of 2**100 (bytes):    ", sys.getsizeof(2**100))  # 40 bytes (4 x 30-bit digits)
print("Refcount of None (immortal):", sys.getrefcount(None)) # Huge sentinel in 3.12+
```

---

### 2. Small-Integer Caching (`[-5, 256]`) & `PyLongObject` Internals

CPython pre-allocates an array of `PyLongObject` instances for integers in the range **`[-5, 256]`** at interpreter startup (stored in `_PyRuntime.small_ints` / `interp->small_ints`).

- **Why `[-5, 256]`?** Loop indices (`0..255`), byte values, negative sentinel indices (`-1`), and common small constants appear everywhere. Pre-allocating them avoids millions of `malloc`/`free` calls.
- **Compiler Constant Folding & Peephole Optimizer**: Inside the **same code object** (function or module), CPython's compiler deduplicates identical immutable literals (`co_consts`), so `a = 1000; b = 1000` in the same function *may* share the same `PyLongObject` via `co_consts`—even though `1000` is outside `[-5, 256]`! Across separate functions or runtime-computed values (`int("1000")`), they are distinct objects.

```python
# Runtime-computed integers bypass compile-time co_consts deduplication
a = int("256")
b = int("256")
print("256 cached?  ", a is b)  # True (within [-5, 256])

c = int("257")
d = int("257")
print("257 cached?  ", c is d)  # False (outside [-5, 256], distinct heap objects)

e = int("-5")
f = int("-5")
print("-5 cached?   ", e is f)  # True

g = int("-6")
h = int("-6")
print("-6 cached?   ", g is h)  # False
```

> [!WARNING]
> Never use `is` to compare integers, floats, or strings for value equality. `is` checks `ob_ptr_a == ob_ptr_b` (pointer identity), not value equality (`==`). Use `is` **only** for singletons (`None`, `True`, `False`, `Ellipsis`, `NotImplemented`, or sentinel `object()`).

---

### 3. String Interning (`sys.intern`) & PEP 393 Compact Strings

CPython uses **PEP 393 Flexible String Representation** so ASCII strings don't waste 4 bytes per character:
1. **`PyASCIIObject`** (1-byte Latin-1/ASCII): `ascii=1`, `kind=1` -> 1 byte per char (~49 bytes base + `len(s)`).
2. **UCS-2** (`kind=2`): 2 bytes per char (BMP characters like `€`, `中`? Wait: `€` is U+20AC -> UCS-2; emoji `🚀` U+1F680 -> UCS-4).
3. **UCS-4** (`kind=4`): 4 bytes per char (if even *one* character in the string is > U+FFFF, the entire string is stored as 4 bytes/char).

**String Interning**:
- CPython automatically interns **compile-time identifier-like strings** (strings containing only `[a-zA-Z0-9_]`, variable names, attribute names, dict keys in class namespaces).
- Runtime-concatenated strings or strings with spaces/punctuation are **not** automatically interned.
- Calling `sys.intern(s)` inserts `s` into a global/per-interpreter interning dictionary, returning the canonical `PyUnicodeObject*`. Comparing two interned strings with `==` short-circuits in $O(1)$ when `a is b`!

```python
import sys

# Compile-time identifier strings are auto-interned
s1 = "user_account_id"
s2 = "user_account_id"
print("Identifier literal is:", s1 is s2)  # True

# Runtime construction with non-identifier chars is NOT auto-interned
p1 = "user-account:" + str(42)
p2 = "user-account:" + str(42)
print("Runtime string is:    ", p1 is p2)  # False

# Explicit interning deduplicates memory and enables O(1) pointer-equality fast path
i1 = sys.intern(p1)
i2 = sys.intern(p2)
print("Interned string is:   ", i1 is i2)  # True

# PEP 393 memory impact of a single 4-byte emoji
print("ASCII len 100 bytes:  ", sys.getsizeof("a" * 100))     # ~149 bytes (1B/char)
print("Emoji + 99 ASCII:     ", sys.getsizeof("🚀" + "a" * 99)) # ~476 bytes (4B/char!)
```

---

### 4. `dis` Module Bytecode Disassembly Walkthrough

CPython compiles Python source into an AST, then into a Control Flow Graph (CFG), and finally into **bytecode instructions** stored in `code_obj.co_code`. Since Python 3.11, instructions are 2 bytes each (`opcode` + `oparg`), with optional inline `CACHE` entries for PEP 659 **Specializing Adaptive Interpreter**.

Let's inspect a function using `dis.dis()` and trace every instruction:

```python
import dis

THRESHOLD = 100

def classify_score(score: int, bonus: int = 10) -> str:
    total = score + bonus
    if total >= THRESHOLD:
        return "PASS"
    return "FAIL"

dis.dis(classify_score)
```

Representative bytecode output (Python 3.12+):
```text
  6           0 RESUME                   0

  7           2 LOAD_FAST                0 (score)
              4 LOAD_FAST                1 (bonus)
              6 BINARY_OP                0 (+)
             10 STORE_FAST               2 (total)

  8          12 LOAD_FAST                2 (total)
             14 LOAD_GLOBAL              0 (THRESHOLD)
             24 POP_JUMP_IF_FALSE        2 (to 30)

  9          26 RETURN_CONST             1 ('PASS')

 10     >>   30 RETURN_CONST             2 ('FAIL')
```

**Instruction-by-Instruction Breakdown**:
- `RESUME 0`: Frame entry point; checks the eval-breaker (signals, GIL drop requests, tracing).
- `LOAD_FAST 0` / `LOAD_FAST 1`: $O(1)$ direct array index into `frame->localsplus[idx]`! That is why local variable lookups are **significantly faster** than global lookups (`LOAD_GLOBAL`).
- `BINARY_OP 0 (+)`: Pops top two stack items, adds them, pushes result. After ~2–8 executions with `int`s, PEP 659 specializes this in-place to `BINARY_OP_ADD_INT`, bypassing type dispatch!
- `STORE_FAST 2`: Pops result into `localsplus[2]` (`total`).
- `LOAD_GLOBAL 0`: Searches `f_globals` dict, then `f_builtins` dict. (PEP 659 specializes this to `LOAD_GLOBAL_MODULE` with a dict-version cache).
- `POP_JUMP_IF_FALSE`: Pops condition; if falsy, jumps to offset `30`.
- `RETURN_CONST` (3.12+): Combines `LOAD_CONST` + `RETURN_VALUE` into a single opcode.

**Loop & `FOR_ITER` Disassembly**:
```python
def sum_positive(nums: list[int]) -> int:
    acc = 0
    for n in nums:
        if n > 0:
            acc += n
    return acc

dis.dis(sum_positive)
```
In a `for` loop:
1. `GET_ITER` calls `iter(nums)` once and pushes the iterator onto the value stack.
2. `FOR_ITER` calls `tp_iternext` on the iterator. If it yields a value, it pushes it and falls through; if it raises `StopIteration`, `FOR_ITER` pops the iterator and jumps past the loop body (without Python-level exception overhead!).
3. `JUMP_BACKWARD` jumps back to `FOR_ITER` **and** checks `eval_breaker` so long-running loops can yield the GIL or handle `Ctrl+C` (`KeyboardInterrupt`).

---

### 5. `match` / `case` Structural Pattern Matching Internals (PEP 634)

`match`/`case` is **not** syntactic sugar for `if`/`elif` `isinstance` chains—it compiles to specialized opcodes (`MATCH_MAPPING`, `MATCH_SEQUENCE`, `MATCH_KEYS`, `MATCH_CLASS`, `GET_LEN`) and tests structural invariants in a decision-tree order:

```python
import dis

def route(msg):
    match msg:
        case {"op": "ADD", "x": int(x), "y": int(y)}:
            return x + y
        case [head, *tail]:
            return head
        case _:
            return None

dis.dis(route)
```
Key opcodes emitted:
- `MATCH_MAPPING`: Checks `Py_TPFLAGS_MAPPING` (not just `isinstance(..., dict)`—works for any `collections.abc.Mapping`, *never* matches `list`/`str`).
- `MATCH_KEYS`: Verifies all literal keys (`"op"`, `"x"`, `"y"`) exist in a single C call and pushes a tuple of their values.
- `MATCH_SEQUENCE`: Checks `Py_TPFLAGS_SEQUENCE` and **explicitly excludes** `str`, `bytes`, `bytearray` (so `[head, *tail]` never accidentally splits `"hello"` into `["h", "e", "l", "l", "o"]`!).

---

### 6. The GIL, `sys.getswitchinterval()`, & Free-Threaded Python 3.13/3.14 (`--disable-gil`)

**How the GIL Works (Python 3.2–3.12+)**:
- In standard CPython, the Global Interpreter Lock (`_PyRuntime.ceval.gil`) ensures only **one thread** executes Python bytecode at a time.
- Since Python 3.2, thread switching is **time-based**, not instruction-count-based. The default switch interval is **5 milliseconds** (`0.005` s):
  ```python
  import sys
  print("Default GIL switch interval (s):", sys.getswitchinterval())  # 0.005
  ```
- When a thread holds the GIL for > 5 ms and another thread is waiting, the waiting thread sets `gil_drop_request = 1` in `eval_breaker`. The running thread checks `eval_breaker` at backward jumps (`JUMP_BACKWARD`), `RESUME`, and `CALL` boundaries, drops the GIL, and waits on a condition variable.
- **I/O & C-Extension Release**: Blocking syscalls (`socket.recv`, `time.sleep`, file I/O) and heavy C extensions (`numpy`, `hashlib`, `zlib`) wrap work in `Py_BEGIN_ALLOW_THREADS` / `Py_END_ALLOW_THREADS`, releasing the GIL so other Python threads run in parallel.

**Free-Threaded Python 3.13 / 3.14 (`--disable-gil`, PEP 703)**:
- Python 3.13 introduced an experimental **free-threaded build** (`python3.13t` / `python3.14t`) compiled with `--disable-gil`.
- **How CPython survives without the GIL**:
  1. **Biased Reference Counting**: Each object tracks an owning thread ID (`ob_tid`) and separate local (`ob_ref_local`) vs shared (`ob_ref_shared`) refcounts. The owning thread updates `ob_ref_local` with zero atomic instructions; other threads use atomic `fetch_add` on `ob_ref_shared`.
  2. **mimalloc Thread-Safe Heap**: Replaces `pymalloc` with `mimalloc` so concurrent threads can allocate/free `PyObject`s without a global heap lock, and GC safely stops-the-world when needed.
  3. **Per-Object Critical Sections (`Py_BEGIN_CRITICAL_SECTION`)**: Built-in containers (`list`, `dict`, `set`) acquire lightweight per-object locks during mutations so C-level internal pointers never corrupt—though compound Python operations (`d[k] = d.get(k, 0) + 1`) still require user-level `threading.Lock`!
- Check at runtime in Python 3.13+:
  ```python
  import sys
  is_gil_enabled = getattr(sys, "_is_gil_enabled", lambda: True)()
  print("GIL active:", is_gil_enabled)
  ```

---

## 🚨 Production War Room: Edge-Case Labs & Real-World RCAs

### Incident #1: The Ghost `NameError` & UnboundLocalError in Production Hotfix
- **Severity**: P1 (500 Internal Server Error on `/checkout` after config flag toggle)
- **Symptoms**: Adding a single fallback assignment inside a rarely-taken `except` branch caused `UnboundLocalError: cannot access local variable 'TAX_RATE' where it is not associated with a value` on **every** request, even when the `except` branch never ran!
- **Root Cause Analysis**:
  Python determines variable scope **at compile time** (lexically across the entire function body), not at runtime. Because `TAX_RATE = 0.08` appeared anywhere inside `calculate_total`, the compiler marked `TAX_RATE` as a **local variable** (`STORE_FAST` / `LOAD_FAST`), shadowing the module-level global `TAX_RATE` for the *entire* function.
- **Bytecode Forensics**:
  ```python
  import dis

  TAX_RATE = 0.07

  def broken_total(price: float, fallback: bool = False) -> float:
      total = price * (1 + TAX_RATE)  # LOAD_FAST 1 (TAX_RATE) -> UnboundLocalError!
      if fallback:
          TAX_RATE = 0.08             # Forces TAX_RATE to be local for whole function
      return total

  dis.dis(broken_total)
  # Notice: `LOAD_FAST 1 (TAX_RATE)` instead of `LOAD_GLOBAL 0 (TAX_RATE)`!
  ```
- **Exact Fix**: Never reassign a global name inside a function without `global` (better: use a local variable `effective_rate = TAX_RATE` and override `effective_rate`).
  ```python
  def fixed_total(price: float, fallback: bool = False) -> float:
      effective_rate = 0.08 if fallback else TAX_RATE
      return price * (1 + effective_rate)
  ```

---

### Incident #2: `is` Comparison on Dynamically Parsed User IDs Failing Silently
- **Severity**: P1 (Authorization bypass / cache miss storm for users with `id > 256`)
- **Symptoms**: Integration tests with test users `id=1..50` passed 100%. In production, users with `id >= 257` failed `if request_user_id is cached_owner_id:` checks!
- **Root Cause Analysis**:
  Small-integer caching (`[-5, 256]`) made `int("42") is int("42")` evaluate to `True` in unit tests. In production, `int("1042") is int("1042")` created two distinct `PyLongObject`s on the heap and evaluated to `False`.
- **Memory Forensics**:
  ```python
  test_a, test_b = int("42"), int("42")
  prod_a, prod_b = int("1042"), int("1042")
  assert id(test_a) == id(test_b)   # Same small_ints slot
  assert id(prod_a) != id(prod_b)   # Different heap addresses!
  ```
- **Exact Fix**: Replace `is` with `==` for all value comparisons; enable `ruff` rule `F632` (`is-literal`) in CI.

---

### Incident #3: Silent Data Corruption from `+=` vs `+` on Mutable Default / Aliased Variables
- **Severity**: P2 (Cross-request state leakage in webhook handler)
- **Symptoms**: Batch processor mutated a shared `DEFAULT_HEADERS` list across requests when one handler used `headers += extra` while another used `headers = headers + extra`.
- **Root Cause Analysis**:
  For mutable types (`list`), `+=` emits `BINARY_OP +=` (`INPLACE_ADD`), which calls `__iadd__` and mutates the list **in-place**. Regular `+` calls `__add__` and allocates a **new** list.
- **Bytecode Forensics**:
  ```python
  import dis
  def inplace(a, b): a += b   # BINARY_OP 13 (+=) -> calls __iadd__
  def new_obj(a, b): a = a + b  # BINARY_OP 0 (+) -> calls __add__
  dis.dis(inplace)
  ```
- **Exact Fix**: Use `tuple` for immutable defaults (`DEFAULT_TAGS: tuple[str, ...] = ()`) or copy explicitly (`headers = [*DEFAULT_HEADERS, *extra]`).

---

### Incident #4: `try ... except` Swallowing `KeyboardInterrupt` & `SystemExit` During Graceful Shutdown
- **Severity**: P1 (Kubernetes pods hanging for 30s `SIGKILL` timeout on every deploy)
- **Symptoms**: Worker processes ignored `SIGTERM` / `SIGINT` during graceful shutdown, causing dropped in-flight jobs when K8s sent `SIGKILL`.
- **Root Cause Analysis**:
  A polling loop used bare `except:` (or `except BaseException:` without re-raising). In Python, `KeyboardInterrupt` and `SystemExit` inherit from `BaseException`, **not** `Exception`. Bare `except:` caught `KeyboardInterrupt` and looped forever!
- **Exact Fix**: Always catch `Exception` (never bare `except:`), and if catching `BaseException` for cleanup, always re-raise:
  ```python
  while running:
      try:
          process_next_job()
      except Exception as exc:
          logger.exception("Job failed: %s", exc)
      # KeyboardInterrupt / SystemExit propagate cleanly!
  ```

---

### Incident #5: `for ... else` Logic Inversion Bug in Retry/Auth Loop
- **Severity**: P2 (Expired tokens accepted when backup auth list was empty)
- **Symptoms**: A token verification loop over `trusted_issuers` approved requests whenever `trusted_issuers` was empty `[]`!
- **Root Cause Analysis**:
  The developer misunderstood `for ... else` as "runs if the loop didn't run" (like `if ... else`). In Python, `for ... else` means **"no `break` occurred"**—so an empty iterable executes the `else` block immediately!
- **Exact Fix**:
  ```python
  for issuer in trusted_issuers:
      if verify(token, issuer):
          break
  else:
      # Runs if loop completed WITHOUT break (including empty trusted_issuers!)
      raise PermissionError("Token not verified by any trusted issuer")
  ```

---

### Incident #6: Unbounded Memory Growth from `sys.intern()` on User-Supplied Strings
- **Severity**: P1 (OOMKill in API gateway after 48 hours uptime)
- **Symptoms**: RSS memory climbed steadily at 150 MB/hour despite `gc.collect()` finding 0 unreachable objects.
- **Root Cause Analysis**:
  In Python < 3.12 (and when references are retained), calling `sys.intern(request_id)` on high-cardinality UUIDs/URLs polluted the interpreter intern table; combined with a debug log cache holding keys, millions of unique strings stayed pinned in memory. (Note: in Python 3.x, interned strings *can* be GC'd if nothing references them, *unless* held in an app cache or C extension; however, interning high-cardinality strings wastes CPU hashing + dict resizing for zero deduplication benefit.)
- **Exact Fix**: Only `sys.intern()` **low-cardinality, high-repetition** strings (e.g., enum tags, column names, tenant IDs, HTTP header names).

---

## 🎯 Deep Technical Interview & Architecture Q&As (16 Questions)

### Q1: Why is `LOAD_FAST` faster than `LOAD_GLOBAL`, and how can you exploit this in hot loops?
**Answer**: `LOAD_FAST` indexes directly into a fixed C array (`frame->localsplus[i]`) in $O(1)$ pointer arithmetic. `LOAD_GLOBAL` performs hash-table lookups in `f_globals` and `f_builtins`. Binding a global function or constant to a local variable (`local_sqrt = math.sqrt`) before a tight loop converts `LOAD_GLOBAL` into `LOAD_FAST`.
```python
import math, timeit

def slow_loop(n: int) -> float:
    s = 0.0
    for i in range(1, n):
        s += math.sqrt(i)  # LOAD_GLOBAL math + LOAD_ATTR sqrt per iteration
    return s

def fast_loop(n: int) -> float:
    s = 0.0
    sqrt = math.sqrt      # Bound once to LOAD_FAST!
    for i in range(1, n):
        s += sqrt(i)
    return s
```

### Q2: What is the exact difference between `==` and `is`, and when does `a is b` return `True` unexpectedly?
**Answer**: `is` compares memory addresses (`id(a) == id(b)`). `==` invokes `a.__eq__(b)` (falling back to `b.__eq__(a)` or `False`). `is` can return `True` unexpectedly due to: (1) small-int cache `[-5, 256]`, (2) compile-time `co_consts` deduplication within the same code object, (3) auto-interned identifier strings, and (4) empty tuple `()` singleton.

### Q3: Why does `bool` inherit from `int` in Python (`isinstance(True, int) == True`), and what bugs can this cause?
**Answer**: Historically Python lacked a `bool` type (using `0`/`1` before 2.3). Making `bool` subclass `int` preserved backward compatibility. **Gotcha**: `True + True == 2`, `isinstance(True, int)` is `True` (so check `isinstance(x, bool)` *before* `isinstance(x, int)` in JSON/schema validators!), and `hash(True) == hash(1) == 1`, meaning `{1: "a", True: "b"}` has only **1** key (`{1: "b"}`).

### Q4: Explain LEGB scope resolution and the exact difference between `global` and `nonlocal`.
**Answer**: Python resolves names in order: **L**ocal -> **E**nclosing -> **G**lobal -> **B**uiltins.
- `global x` tells the compiler that assignments to `x` inside this function bind to the **module-level** `globals()` dict.
- `nonlocal x` binds to the **nearest enclosing function's** cell variable (`PyCellObject`). It cannot bind to module globals (raises `SyntaxError: no binding for nonlocal 'x' found`).

### Q5: How does the walrus operator `:=` (PEP 572) interact with comprehension scopes?
**Answer**: Unlike the loop target variable in `[x for x in items]` (which stays local to the comprehension), a walrus target `[y := f(x) for x in items]` binds `y` in the **enclosing function/module scope** (unless `y` is declared `global`/`nonlocal` or inside a class body, where `:=` in comprehensions is forbidden).
```python
data = [1, 5, 12, 3]
# Captures the last evaluated value of `sq` in enclosing scope
squares = [sq for n in data if (sq := n * n) > 20]
print(squares, "last sq:", sq)  # [25, 144] last sq: 9 (note: 3*3=9 was evaluated last!)
```

### Q6: Why does `try ... except ... else ... finally` execute `finally` even if `return` is in `try`? What if `finally` also has a `return`?
**Answer**: The compiler wraps `try` with an exception table; any `return` inside `try` saves the return value on the stack, executes the `finally` block, and *then* returns the saved value. **Danger**: If `finally` itself executes a `return`, `break`, or `continue`, it **silently overrides** the pending return value AND **silently suppresses** any active unhandled exception! (Python 3.14 / PEP 765 emits a `SyntaxWarning` for `return`/`break`/`continue` in `finally`).

### Q7: Explain `raise NewError(...) from original_err` vs `raise NewError(...) from None`.
**Answer**:
- `raise B from A` sets `B.__cause__ = A` (explicit chaining: "The above exception was the direct cause...").
- Plain `raise B` inside an `except` block sets `B.__context__ = A` (implicit chaining: "During handling of the above exception...").
- `raise B from None` sets `B.__cause__ = None` and `B.__suppress_context__ = True`, hiding noisy internal tracebacks from end users while keeping the clean public error.

### Q8: How does `pass` differ from `...` (`Ellipsis`) and `raise NotImplementedError`?
**Answer**:
- `pass` is a compile-time no-op statement (emits no bytecode).
- `...` (`Ellipsis`) is a singleton expression object (`builtins.Ellipsis`), commonly used in type stubs (`.pyi`), `Protocol` methods, and NumPy slicing (`arr[..., 0]`).
- `raise NotImplementedError` is a runtime exception indicating an abstract method must be overridden by subclasses.

### Q9: Why is `0.1 + 0.2 != 0.3` in Python, and how do `math.isclose` and `decimal.Decimal` solve different problems?
**Answer**: `float` uses IEEE 754 64-bit binary floating point; `0.1` and `0.2` have infinite repeating binary representations (`0.1 + 0.2 == 0.30000000000000004`).
- Use `math.isclose(a, b, rel_tol=1e-9, abs_tol=0.0)` for scientific/engineering tolerances.
- Use `decimal.Decimal("0.1")` (always constructed from `str`, never `float`!) for base-10 financial/accounting arithmetic.

### Q10: How does short-circuit evaluation work for `and`, `or`, and chained comparisons like `a < b < c`?
**Answer**:
- `x and y` returns `x` if `x` is falsy, else evaluates and returns `y` (not necessarily a `bool`!).
- `x or y` returns `x` if `x` is truthy, else evaluates and returns `y`.
- `a < f() < c` evaluates `f()` **only once** (storing it in a temporary stack slot with `COPY`/`SWAP` bytecode) and short-circuits if `a < temp` is `False`!

### Q11: What happens when you mutate a list while iterating over it with `for x in items:`?
**Answer**: `list_iterator` maintains an internal integer index (`it_index`), **not** a pointer to the element. Removing an earlier element shifts subsequent elements left by 1, causing the iterator to **skip** the next element! Inserting shifts elements right, causing **infinite loops**. Always iterate over a slice copy (`items[:]`), build a new list via comprehension, or iterate in reverse (`reversed(items)`).

### Q12: How does Python's `match` / `case` distinguish between a class pattern `case Point(x, y):` and a value check `case STATUS_OK:`?
**Answer**:
- A bare name (`case x:`) is a **capture pattern** (always matches and binds `x`).
- A dotted name (`case Status.OK:`) is a **value pattern** (compares with `==`).
- A name followed by `(...)` (`case Point(x, y):`) is a **class pattern** (checks `isinstance(subject, Point)` and matches `__match_args__` attributes).

### Q13: Why is `a, b = b, a` atomic-looking, and how does CPython actually execute it?
**Answer**: CPython evaluates the right-hand side tuple `(b, a)` completely first, pushes its elements onto the stack, swaps them (`SWAP 2` in 3.11+ instead of allocating a temporary tuple!), and stores into `a` and `b`. Note: in multi-threaded Python, it is **not** a single atomic transaction across GIL switches if `a` or `b` are attribute/dict assignments (`obj.a, obj.b = ...`).

### Q14: What is the difference between `assert cond, msg` and `if not cond: raise AssertionError(msg)`?
**Answer**: `assert` statements are completely stripped from bytecode when Python runs with `-O` (`__debug__ == False`). Never use `assert` for input validation, authentication, or state mutations (e.g., `assert user.is_admin` or `assert db.save()`), because `-O` disables both the check and the side effect!

### Q15: How do `eval()` and `exec()` differ, and why are they RCE (Remote Code Execution) vectors even with restricted `globals`?
**Answer**: `eval(expr)` evaluates a single expression and returns its value; `exec(stmt)` executes arbitrary statements and returns `None`. Passing `{"__builtins__": {}}` is **not** a sandbox: attackers can traverse `().__class__.__base__.__subclasses__()` to reach `os._wrap_close` or `subprocess.Popen` and achieve full RCE. Never pass untrusted input to `eval`/`exec`; use `ast.literal_eval()` for data literals.

### Q16: In Python 3.12+, how does PEP 709 change list/dict/set comprehension bytecode?
**Answer**: Prior to Python 3.12, `[x * 2 for x in items]` compiled into an inner hidden `<listcomp>` code object and executed `MAKE_FUNCTION` + `CALL` on every evaluation (creating a new frame). PEP 709 (Python 3.12+) **inlines** comprehensions directly into the enclosing function's bytecode using `LOAD_FAST_AND_CLEAR` / `STORE_FAST`, eliminating frame-creation overhead and making comprehensions up to 2x faster while preserving isolated variable scoping!


---

## 🛠️ CPython Compilation Pipeline: From Source Text to Adaptive Bytecode

When Python executes a `.py` file, CPython runs a 5-stage pipeline before a single instruction runs on the virtual machine:

```mermaid
flowchart LR
    classDef stage fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef vm fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    SRC["Source (.py)"]:::stage --> LEX["Tokenizer / Lexer"]:::stage
    LEX --> PEG["PEG Parser (PEP 617)"]:::stage
    PEG --> AST["AST + Constant Folding"]:::stage
    AST --> SYM["Symtable Pass"]:::stage
    SYM --> CFG["CFG Compiler"]:::stage
    CFG --> ASM["Assembler + Peephole"]:::stage
    ASM --> VM["Bytecode VM (ceval.c)"]:::vm
    VM -->|"PEP 659 (Python 3.11+)"| ADAPT["Adaptive Specializing Interpreter (in-place opcode rewrite)"]:::vm
```

### 1. The Symtable Pass (`symtable` module)
Before generating bytecode, CPython walks the AST to build a **symbol table** (`symtable.symtable()`). This is the exact pass that decides whether a name is `LOAD_FAST` (local), `LOAD_GLOBAL` (global), `LOAD_DEREF` (closure cell/free var), or `LOAD_NAME` (module/class).

```python
import symtable

source = """
TAX = 0.07
def outer(discount):
    rate = 0.10
    def inner(price):
        return price * (1 - rate) * (1 + TAX) - discount
    return inner
"""

st = symtable.symtable(source, "<demo>", "exec")
for child in st.get_children():
    print(f"Function: {child.get_name()}")
    for sym in child.get_symbols():
        print(f"  {sym.get_name():<10} local={sym.is_local()} global={sym.is_global()} free={sym.is_free()}")
    for grand in child.get_children():
        print(f"  Nested: {grand.get_name()}")
        for sym in grand.get_symbols():
            print(f"    {sym.get_name():<10} local={sym.is_local()} global={sym.is_global()} free={sym.is_free()}")
```

### 2. AST Constant Folding & Peephole Optimization
CPython's AST optimizer (`Python/ast_opt.c`) folds pure constant expressions **at compile time**:
- `SECONDS_PER_DAY = 60 * 60 * 24` becomes a single `LOAD_CONST 86400` in `co_consts`—zero runtime multiplication!
- `if False:` or `if __debug__:` (when running with `python -O`) has its dead branch **completely eliminated** from bytecode.
- **Safety guard**: CPython refuses to fold huge strings/tuples/powers (e.g., `"a" * 100_000` or `2 ** 10000`) at compile time to prevent `.pyc` bloat and compile-time DoS.

```python
import ast, dis

tree = ast.parse("x = 60 * 60 * 24; y = 'hi' * 3")
print(ast.dump(tree, indent=2))

def folded():
    return 60 * 60 * 24

print("co_consts:", folded.__code__.co_consts)  # (None, 86400) — 60*60*24 is already folded!
dis.dis(folded)
```

### 3. PEP 659 Adaptive Specializing Interpreter (Python 3.11+)
In Python 3.11+, hot bytecode instructions specialize **in-place** after a warmup threshold (typically 2–8 calls) using inline `CACHE` entries right inside `co_code`:
- `BINARY_OP +` $\to$ `BINARY_OP_ADD_INT`, `BINARY_OP_ADD_FLOAT`, or `BINARY_OP_ADD_UNICODE`
- `LOAD_ATTR` $\to$ `LOAD_ATTR_INSTANCE_VALUE` (direct slot offset, skipping dict hash lookup!) or `LOAD_ATTR_MODULE`
- `LOAD_GLOBAL` $\to$ `LOAD_GLOBAL_MODULE` or `LOAD_GLOBAL_BUILTIN`
- `CALL` $\to$ `CALL_PY_EXACT_ARGS` (inlines frame setup without allocating a heap `PyFrameObject`!)

You can observe specialization live in Python 3.11+ with `dis.dis(fn, adaptive=True)`:
```python
import dis

def add_ints(a: int, b: int) -> int:
    return a + b

# Warm up so PEP 659 specializes BINARY_OP -> BINARY_OP_ADD_INT
for _ in range(20):
    add_ints(1, 2)

dis.dis(add_ints, adaptive=True, show_caches=True)
```

---

## 🧪 Complete Edge-Case Lab: Augmented Assignment, Tuple Mutation & Evaluation Order

One of the most famous Python internals edge cases is **augmented assignment on a mutable element inside an immutable tuple**:

```python
# Lab 1: `t[0] += [3]` mutates t[0] AND raises TypeError!
t = ([1, 2], "immutable_tag")
try:
    t[0] += [3]
except TypeError as exc:
    print("Caught expected:", exc)  # 'tuple' object does not support item assignment

print("Tuple state after exception:", t)  # ([1, 2, 3], 'immutable_tag') !!
```

**Why did it both mutate AND raise `TypeError`?**
Look at the bytecode for `t[0] += [3]`:
1. `BINARY_SUBSCR` pushes `t[0]` (the list `[1, 2]`).
2. `BINARY_OP +=` calls `list.__iadd__([3])`, which **mutates the list in-place** to `[1, 2, 3]` and returns `self`.
3. `STORE_SUBSCR` tries `t[0] = <result>`, which calls `tuple.__setitem__` and **raises `TypeError`**!

By contrast, `t[0].extend([3])` succeeds cleanly without `STORE_SUBSCR`.

```python
# Lab 2: Python Evaluation Order Trap (Left-to-Right, EXCEPT Assignments!)
# In `a = b = expr`, `expr` is evaluated ONCE, then assigned left-to-right: `a = temp; b = temp`.
# That means `i = x[i] = 2` evaluates `x[i]` using the NEW `i = 2`!
i = 0
x = [10, 20, 30, 40]
i = x[i] = 2
print("i =", i, "x =", x)  # i = 2, x = [10, 20, 2, 40] (NOT x[0]!)
```

```python
# Lab 3: `except Exception as e:` Deletes `e` at Block Exit!
# CPython automatically runs `e = None; del e` at the end of the `except` block
# to break reference cycles between the exception traceback (`e.__traceback__`) and the local frame!
err_ref = None
try:
    1 / 0
except ZeroDivisionError as exc:
    err_ref = exc  # Must copy to another variable if needed outside `except`

try:
    print(exc)     # NameError: name 'exc' is not defined!
except NameError as ne:
    print("Deleted after except:", ne)
print("Preserved via err_ref:", repr(err_ref))
```

---

## 🚨 Production War Room: Additional RCAs (#7–#10)

### Incident #7: `None` Sentinel Collision in Cache / Config Lookup
- **Severity**: P2 (Repeated DB hits for keys whose legitimate cached value was `None`)
- **Symptoms**: Cache hit ratio dropped to 12% on `/users/{id}/preferences` despite Redis/in-memory cache being populated.
- **Root Cause Analysis**:
  The cache wrapper used `val = cache.get(key)` and checked `if val is None: val = fetch_from_db(key)`. Users with no preferences legitimately stored `None`, which was indistinguishable from a cache miss!
- **Exact Fix**: Use a private unique sentinel instance `_MISSING = object()`!
  ```python
  _MISSING = object()

  def get_or_load(cache: dict, key: str, loader):
      val = cache.get(key, _MISSING)
      if val is _MISSING:
          val = loader(key)
          cache[key] = val
      return val
  ```

### Incident #8: `except (A, B):` Missing Parentheses (`except A, B:`) Porting Bug
- **Severity**: P1 (Unhandled `B` crashing worker; in Python 2 legacy syntax `except A, B:` bound `A` to `B`!)
- **Symptoms**: Rare `TimeoutError` crashed the payment worker even though `except ValueError, TimeoutError:` (or tuple syntax mistakes) was thought to catch both.
- **Root Cause Analysis**:
  In Python 3, `except ValueError, TimeoutError:` is a `SyntaxError`, *unless* someone writes `except ValueError as TimeoutError:`, which shadows the builtin `TimeoutError` name with the caught `ValueError` instance!
- **Exact Fix**: Always group multiple exception types in explicit parentheses: `except (ValueError, TimeoutError) as exc:`.

### Incident #9: Bitwise `&` / `|` Operator Precedence Bug in Feature Flag Check
- **Severity**: P1 (Admin feature unlocked for all users)
- **Symptoms**: `if flags & ADMIN_FLAG == ADMIN_FLAG:` evaluated to `False` or unexpected truthiness!
- **Root Cause Analysis**:
  In Python, comparison operators (`==`, `!=`, `<`, `in`, `is`) have **lower** precedence than bitwise operators (`&`, `^`, `|`)? Wait—let's verify! In Python: `&` has **higher** precedence than `==`, EXCEPT `not`, `and`, `or` have **lower** precedence than `==`, AND in expressions like `a == 1 & b == 2`, `&` binds tighter than `==` (`1 & b`), turning it into a chained comparison `a == (1 & b) == 2`! Similarly, `if mask & FLAG_A or FLAG_B:` is `(mask & FLAG_A) or FLAG_B` which is ALWAYS truthy when `FLAG_B != 0`!
- **Exact Fix**: Always parenthesize bitwise masks and boolean checks explicitly:
  ```python
  # WRONG: FLAG_B is non-zero integer, so `or FLAG_B` is ALWAYS True!
  # if mask & FLAG_A or FLAG_B:

  # RIGHT:
  if (mask & (FLAG_A | FLAG_B)) != 0:
      ...
  ```

### Incident #10: `sys.setswitchinterval()` Misconfiguration Starving Async/IO Healthcheck Thread
- **Severity**: P1 (Kubernetes liveness probe timeout during CPU-bound JSON parsing)
- **Symptoms**: A team set `sys.setswitchinterval(0.5)` hoping to reduce GIL context-switch overhead. The healthcheck thread stopped responding for > 500 ms during bursts, failing K8s probes and triggering cascading pod restarts.
- **Root Cause Analysis**:
  Raising `setswitchinterval` to 500 ms allowed a single CPU-bound thread to monopolize the GIL for half a second before checking `eval_breaker`.
- **Exact Fix**: Keep `sys.setswitchinterval()` at default `0.005` (5 ms), and offload CPU-bound work to `ProcessPoolExecutor` or free-threaded Python 3.13t/3.14t (`--disable-gil`).

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q17–Q24)

### Q17: Why can't `lambda` contain statements like `return`, `raise`, or `x = 1`?
**Answer**: Python's grammar enforces a strict expression/statement split. `lambda` is an expression that compiles to a single `RETURN_VALUE` of its body expression. Note: you *can* use conditional expressions (`a if cond else b`) and walrus assignments (`(y := x + 1)`), though multi-line logic belongs in a named `def` for readability and proper `__name__` in tracebacks.

### Q18: What is the difference between `del x`, `x = None`, and `gc.collect()`?
**Answer**:
- `del x` unbinds the **name** `x` from the current namespace (decrementing `ob_refcnt` of the referenced object by 1; if it hits 0, `tp_dealloc` frees it immediately). It does *not* directly delete the object if other references exist.
- `x = None` rebinds `x` to the singleton `None` (also decrementing the old object's refcount).
- `gc.collect()` runs the **cyclic garbage collector** to reclaim reference cycles (e.g., `a.next = b; b.prev = a`) that reference counting alone cannot free.

### Q19: How does `str` comparison (`"abc" < "abd"`) work internally in CPython?
**Answer**: Lexicographical comparison by **Unicode code point** (`ord(c)`), implemented in C (`unicode_compare`) using the PEP 393 `kind` (1-byte, 2-byte, or 4-byte) arrays with `memcmp` when both strings share the same `kind` (ASCII vs ASCII is pure `memcmp`!).

### Q20: Why does `round(2.5)` return `2` and `round(3.5)` return `4` in Python 3?
**Answer**: Python 3 implements **round half to even** (Banker's rounding, IEEE 754 default), which eliminates cumulative upward bias in statistical/financial aggregations. If you need traditional round-half-up, use `decimal.Decimal` with `ROUND_HALF_UP`.

### Q21: What is `NotImplemented` vs `NotImplementedError`?
**Answer**:
- `NotImplemented` is a **singleton return value** used by rich comparison and binary operator dunder methods (`__eq__`, `__add__`, etc.) to tell Python's data model: *"I don't know how to operate with this other type; try its reflected method (`__radd__`, `__eq__`) next."*
- `NotImplementedError` is an **exception** raised by abstract/stub methods when a subclass forgot to override them.

### Q22: Explain `if __name__ == "__main__":` and what happens when a module is run with `python -m pkg.mod` vs `python pkg/mod.py`.
**Answer**: When Python executes a file as the entry point (via `python script.py` or `python -m pkg.mod`), its module `__name__` is set to `"__main__"`. When imported, `__name__` equals the dotted module path (e.g., `"pkg.mod"`). Using `python -m pkg.mod` also sets `__package__ = "pkg"` and adds CWD to `sys.path[0]`, making relative imports work cleanly, whereas `python pkg/mod.py` puts `pkg/` on `sys.path[0]` and breaks relative imports.

### Q23: How does `break` inside a `try ... finally` block behave?
**Answer**: `finally` **always** executes before control leaves the `try` block—even on `break`, `continue`, or `return`. If `finally` itself contains `break` or `return`, it cancels the outer `break`/`return` (discouraged and warned in Python 3.14+).

### Q24: What happens in Python 3.13+ `--disable-gil` if two threads mutate the same global integer counter `count += 1` without a lock?
**Answer**: `count += 1` is **not atomic** even with `--disable-gil`! It compiles to `LOAD_GLOBAL count`, `LOAD_CONST 1`, `BINARY_OP +=`, `STORE_GLOBAL count`. Two threads can interleave between `LOAD_GLOBAL` and `STORE_GLOBAL`, causing lost updates. Always protect shared mutable state with `threading.Lock` or `queue.Queue`.

---

## 📋 Quick-Reference Cheat Table: Python 3.12+ Core Mechanics

| Concept | CPython Mechanism | Complexity / Overhead | Production Best Practice |
| :--- | :--- | :--- | :--- |
| Local variable (`x`) | `LOAD_FAST` (`localsplus[i]`) | $O(1)$ array index | Bind hot globals to locals in tight loops |
| Global variable (`G`) | `LOAD_GLOBAL` (specialized cache) | $O(1)$ hash / cached | Avoid mutating globals; pass state explicitly |
| Small int `[-5, 256]` | Pre-allocated `_PyRuntime.small_ints` | 0 allocs | Never compare ints with `is`; always use `==` |
| String interning | `sys.intern()` canonical table | $O(1)$ `is` fast path | Intern only low-cardinality, repeated keys |
| `for` loop | `GET_ITER` + `FOR_ITER` (`tp_iternext`) | C-level loop, no exc | Never mutate a list while iterating over it |
| `match`/`case` | `MATCH_MAPPING` / `MATCH_SEQUENCE` | Decision-tree bytecode | Use for structured payloads, not simple `if`s |
| `try`/`except` (no error) | Zero-cost exception tables (3.11+) | **0 bytecode overhead** | EAFP is fast when exceptions are rare |
| GIL switching | `eval_breaker` every `5 ms` | `sys.getswitchinterval()` | Use `ProcessPoolExecutor` or `3.13t` for CPU |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 02: Data Structures & Collections ➡️](02_data_structures_collections_module.md) |
| :--- | ---: |


---

## 🧪 Complete Forensics Lab: Measuring CPython Memory, Bytecode & GIL Behavior

Run this standalone diagnostics script (`python -m ...`) to observe CPython's internal optimizations (`LOAD_FAST`, `sys.intern`, PEP 393 string widths, `co_consts` deduplication, and PEP 659 adaptive specialization) directly on your machine:

```python
"""
Module 01 Forensics Lab: CPython Internals Benchmarks & Memory Inspector
Run with: python forensics_01.py
"""
from __future__ import annotations

import dis
import gc
import sys
import timeit
import tracemalloc
from typing import Callable


def lab_small_int_and_co_consts() -> None:
    print("=== 1. Small-Int Cache [-5, 256] & co_consts Deduplication ===")
    for val in (-6, -5, 0, 256, 257, 10**6):
        a = int(str(val))
        b = int(str(val))
        print(f"  val={val:<10} | is_same_id={a is b!s:<5} | size={sys.getsizeof(a)}B")


def lab_string_interning_memory() -> None:
    print("\n=== 2. String Interning Memory Savings (100,000 repeated tags) ===")
    tags = ["PAYMENT_GATEWAY_TIMEOUT_ERR", "AUTH_TOKEN_EXPIRED", "RATE_LIMIT_EXCEEDED"]

    tracemalloc.start()
    uninterned = [f"{tags[i % 3]}" + "" for i in range(100_000)]
    # Force distinct string objects by slicing a dynamically built buffer
    uninterned = [(tags[i % 3] + "_V1")[:-3] for i in range(100_000)]
    cur1, peak1 = tracemalloc.get_traced_memory()
    tracemalloc.stop()

    tracemalloc.start()
    interned = [sys.intern((tags[i % 3] + "_V1")[:-3]) for i in range(100_000)]
    cur2, peak2 = tracemalloc.get_traced_memory()
    tracemalloc.stop()

    print(f"  Uninterned: current={cur1 / 1024:,.1f} KB | unique ids={len({id(s) for s in uninterned})}")
    print(f"  Interned:   current={cur2 / 1024:,.1f} KB | unique ids={len({id(s) for s in interned})}")
    del uninterned, interned
    gc.collect()


def lab_load_fast_vs_load_global() -> None:
    print("\n=== 3. LOAD_FAST vs LOAD_GLOBAL Tight Loop Benchmark ===")
    import math

    def via_global(n: int) -> float:
        total = 0.0
        for i in range(1, n):
            total += math.sqrt(i)
        return total

    def via_local(n: int) -> float:
        total = 0.0
        sqrt = math.sqrt
        for i in range(1, n):
            total += sqrt(i)
        return total

    t_global = timeit.timeit(lambda: via_global(50_000), number=20)
    t_local = timeit.timeit(lambda: via_local(50_000), number=20)
    print(f"  LOAD_GLOBAL (math.sqrt): {t_global:.4f}s")
    print(f"  LOAD_FAST   (local sqrt): {t_local:.4f}s (speedup: {t_global / t_local:.2f}x)")


def lab_pep393_widths() -> None:
    print("\n=== 4. PEP 393 Compact String Widths ===")
    samples = [
        ("ASCII (1B/char)", "a" * 1000),
        ("Latin-1 (1B/char)", "é" * 1000),
        ("UCS-2 BMP (2B/char)", "€" * 1000),
        ("UCS-4 Emoji (4B/char)", "🚀" + "a" * 999),
    ]
    for label, s in samples:
        print(f"  {label:<22}: {sys.getsizeof(s):>5} bytes")


if __name__ == "__main__":
    lab_small_int_and_co_consts()
    lab_string_interning_memory()
    lab_load_fast_vs_load_global()
    lab_pep393_widths()
```

---

## 🔢 Deep Dive: Truthiness, Numeric Tower (`numbers`), IEEE 754 `NaN` & `Decimal`/`Fraction`

### 1. How Python Evaluates Truthiness (`PyObject_IsTrue`)
When `if obj:`, `while obj:`, or `bool(obj)` runs, CPython calls `PyObject_IsTrue(obj)` (`Objects/object.c`):
1. If `obj is True` $\to$ `1`; if `obj is False` or `obj is None` $\to$ `0`.
2. Look up `tp_as_number->nb_bool` (`__bool__`). If defined, it **must** return a `bool` (`True`/`False`, else `TypeError`).
3. Otherwise, look up `tp_as_mapping->mp_length` or `tp_as_sequence->sq_length` (`__len__`). Returns `True` if `len(obj) != 0`, else `False`.
4. If neither `__bool__` nor `__len__` is defined, `obj` is **always truthy** (`True`).

```python
class BatchResult:
    def __init__(self, items: list[int], has_error: bool = False) -> None:
        self.items = items
        self.has_error = has_error

    def __len__(self) -> int:
        return len(self.items)

    def __bool__(self) -> bool:
        # __bool__ takes precedence over __len__!
        return not self.has_error and len(self.items) > 0

r1 = BatchResult([1, 2], has_error=True)
print("len(r1):", len(r1), "| bool(r1):", bool(r1))  # len=2, bool=False!
```

### 2. IEEE 754 Floating-Point Edge Cases (`NaN`, `-0.0`, `inf`) & `numbers` ABCs
- **`float('nan')` breaks reflexivity**: `nan = float('nan'); nan == nan` is **`False`**!
  - **Container Trap**: `[nan] == [nan]` is **`True`** (because `list.__eq__` checks element identity `a is b` *before* calling `a == b`!), whereas `float('nan') in [float('nan')]` is `True` only when the *exact same* `PyFloatObject` is in the list; two distinct `float('nan')` objects fail `==`!
  - Always check with `math.isnan(x)`, never `x == float('nan')`.
- **`-0.0 == 0.0` is `True`**, and `hash(-0.0) == hash(0.0) == 0`, yet `math.copysign(1.0, -0.0)` is `-1.0` and `1.0 / -0.0` (in IEEE 754, though Python raises `ZeroDivisionError`) preserves sign bit.
- **Python's Numeric Tower (`numbers` module)**:
  `Number` $\supset$ `Complex` $\supset$ `Real` $\supset$ `Rational` $\supset$ `Integral`.
  Use `isinstance(x, numbers.Real)` when accepting `int`, `float`, or `Fraction` (note: `decimal.Decimal` intentionally does **not** register with `numbers.Real` because `Decimal + float` raises `TypeError`!).

```python
import math
from decimal import Decimal
from fractions import Fraction
import numbers

nan1, nan2 = float("nan"), float("nan")
print("nan1 == nan2:", nan1 == nan2)          # False
print("math.isnan:  ", math.isnan(nan1))      # True
print("[nan1] == [nan1]:", [nan1] == [nan1])  # True (identity shortcut in list_richcompare!)
print("[nan1] == [nan2]:", [nan1] == [nan2])  # False (different objects, nan1 == nan2 is False)

print("Fraction('1/3') + Fraction('1/6') =", Fraction("1/3") + Fraction("1/6"))  # 1/2 exact!
print("isinstance(Decimal('1.0'), numbers.Real):", isinstance(Decimal("1.0"), numbers.Real))  # False
```

---

## ⚡ Modern Error Handling: `ExceptionGroup`, `except*` (PEP 654) & `add_note()` (PEP 678)

In concurrent / batch / `asyncio.TaskGroup` pipelines, multiple independent tasks can fail simultaneously. Python 3.11+ introduced **`ExceptionGroup`** and **`except*`** to handle multi-exception trees cleanly without losing errors:

```python
def process_user_batch(user_ids: list[int]) -> list[str]:
    errors: list[Exception] = []
    processed: list[str] = []

    for uid in user_ids:
        try:
            if uid < 0:
                err = ValueError(f"Invalid negative ID: {uid}")
                err.add_note(f"Context: batch validation for uid={uid}")  # PEP 678
                raise err
            if uid == 0:
                raise PermissionError("System UID 0 cannot be modified")
            processed.append(f"OK:{uid}")
        except Exception as exc:
            errors.append(exc)

    if errors:
        raise ExceptionGroup("Batch processing encountered errors", errors)
    return processed


try:
    process_user_batch([101, -5, 0, -9])
except* ValueError as eg:
    print(f"Handled {len(eg.exceptions)} ValueError(s):")
    for e in eg.exceptions:
        print(" ->", e, "| notes:", getattr(e, "__notes__", []))
except* PermissionError as eg:
    print(f"Handled {len(eg.exceptions)} PermissionError(s):", eg.exceptions)
```

**Key `except*` Rules**:
- Unlike `except`, **multiple `except*` clauses can execute** for a single `ExceptionGroup` (each handles and strips matching sub-exceptions; any unhandled exceptions are re-raised as a reduced `ExceptionGroup`).
- You **cannot** mix `except` and `except*` in the same `try` block.
- `break`, `continue`, and `return` are forbidden inside `except*` blocks (`SyntaxError`).

---

## 🚨 Production War Room: Additional RCAs (#11–#15)

### Incident #11: `import` Side Effects & Circular Import `AttributeError`
- **Severity**: P1 (Worker crash on startup after splitting `models.py` and `services.py`)
- **Symptoms**: `AttributeError: partially initialized module 'app.services' has no attribute 'UserService' (most likely due to a circular import)`.
- **Root Cause Analysis**:
  `models.py` imported `from app.services import UserService` at module top-level while `services.py` imported `from app.models import User`. Python inserts an empty module object into `sys.modules` *before* executing its body, so the second import saw a half-populated module.
- **Exact Fix**: Break cycles by (1) extracting shared types into a leaf module (`schemas.py`), or (2) guarding type-only imports with `if typing.TYPE_CHECKING:` (combined with `from __future__ import annotations`).

### Incident #12: `is` Check Failing on `NaN` or Dynamically Built `float`s
- **Severity**: P2 (Data-quality filter silently passing `NaN` values into ML feature store)
- **Symptoms**: `if score == float('nan'):` never triggered!
- **Root Cause Analysis**:
  IEEE 754 `NaN != NaN` is always `True`, and `NaN == NaN` is always `False`.
- **Exact Fix**: Always use `math.isnan(score)` (or `np.isnan` for NumPy scalars).

### Incident #13: `finally` Block Silently Swallowing `KeyboardInterrupt` & Real Errors via `return`
- **Severity**: P1 (Failed DB write reported `200 OK` to client!)
- **Symptoms**: `save_order()` raised `IntegrityError`, yet the API returned `{"status": "saved"}`!
- **Root Cause Analysis**:
  A developer put `return {"status": "saved"}` inside the `finally:` block. In Python, `return` inside `finally:` **discards any active unhandled exception** and overwrites any `return` from `try`/`except`!
- **Exact Fix**: Never place `return`, `break`, or `continue` inside `finally:`. Keep `finally:` strictly for resource cleanup (`close()`, `release()`, `unlink()`).

### Incident #14: `open()` Without `encoding="utf-8"` Breaking on Windows/Alpine Containers
- **Severity**: P2 (`UnicodeDecodeError: 'charmap' codec can't decode byte 0x9d`)
- **Symptoms**: CSV parser worked on macOS/Linux (`UTF-8` locale), crashed on Windows CI (`cp1252` default locale) or minimal `LANG=C` containers.
- **Exact Fix**: Always pass `encoding="utf-8"` explicitly to `open()`, `Path.read_text()`, and `Path.write_text()`.

### Incident #15: `with` Statement Suppressing Exceptions Due to Truthy `__exit__`
- **Severity**: P1 (Silent failure in custom transaction context manager)
- **Symptoms**: Exceptions raised inside `with Transaction():` disappeared without logging or rollback!
- **Root Cause Analysis**:
  `__exit__(self, exc_type, exc_val, exc_tb)` returned `True` (or forgot `return False` when returning a truthy status object). In Python's context manager protocol, **any truthy return value from `__exit__` suppresses the exception**!
- **Exact Fix**: Return `None` (falsy) or explicit `False` from `__exit__` unless intentionally suppressing a specific exception type.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q25–Q32)

### Q25: What is `from __future__ import annotations` (PEP 563), and how does it interact with `typing.get_type_hints()`?
**Answer**: `from __future__ import annotations` turns all function/variable type annotations into **lazy strings** at compile time instead of evaluating them eagerly at import time. This eliminates circular-import errors and forward-reference `NameError`s, and speeds up module import. Frameworks like Pydantic/FastAPI call `typing.get_type_hints(fn)` to resolve those strings at runtime (which requires referenced types to be in module/function globals—not hidden inside `TYPE_CHECKING` if runtime resolution is needed!).

### Q26: How does Python's `int` handle arbitrary precision without overflowing, and what is `sys.set_int_max_str_digits`?
**Answer**: `PyLongObject` dynamically allocates an array of 30-bit digits (`ob_digit`), growing as numbers exceed $2^{30}, 2^{60}, \dots$. However, converting a huge `int` to/from base-10 `str` is $O(n^2)$! To prevent **CVE-2020-10735 DoS attacks**, Python 3.11+ limits `int("1" * 5000)` / `str(10**5000)` to **4,300 digits** by default (`sys.set_int_max_str_digits()`).

### Q27: What is the difference between `bytes`, `bytearray`, and `memoryview`?
**Answer**:
- `bytes`: Immutable sequence of `0..255` integers (hashable, safe as dict keys).
- `bytearray`: Mutable sequence of `0..255` integers (not hashable, supports in-place buffer edits).
- `memoryview`: Zero-copy view over any buffer-protocol object (`bytes`, `bytearray`, `array.array`, `numpy.ndarray`), allowing $O(1)$ slicing without copying memory.

### Q28: Why does `str.encode()` / `bytes.decode()` default to `'utf-8'`, and what do `errors="surrogateescape"` vs `errors="replace"` do?
**Answer**: UTF-8 is Python 3's universal text encoding. `errors="replace"` substitutes invalid bytes with `U+FFFD` (``). `errors="surrogateescape"` maps undecodable bytes `0x80..0xFF` into lone Unicode surrogates `U+DC80..U+DCFF` so OS filenames/env vars round-trip losslessly back to the exact original `bytes` when re-encoded!

### Q29: Explain the difference between `elif` chains, dict dispatch tables, and `match`/`case` in terms of performance and maintainability.
**Answer**:
- `if`/`elif` is $O(k)$ linear checks (fastest for 2–4 branches).
- `dict` dispatch (`HANDLERS[cmd](payload)`) is **$O(1)$** hash lookup (ideal for 10–500 command/event handlers).
- `match`/`case` shines for **structural destructuring** (nested dicts/lists/dataclasses + guards), compiling to C-level type/key checks.

### Q30: What is `PYTHONOPTIMIZE=1` (`python -O`) and `PYTHONOPTIMIZE=2` (`python -OO`)?
**Answer**: `-O` sets `__debug__ = False` and strips all `assert` statements and `if __debug__:` blocks from bytecode (`.opt-1.pyc`). `-OO` additionally strips all docstrings (`__doc__ = None`) to reduce RAM in embedded/memory-constrained containers (warning: breaks libraries that inspect docstrings like `click`/`typer`/`doctest`!).

### Q31: Why does `type(1 / 2)` return `float` in Python 3, and how does `//` behave with negative numbers?
**Answer**: `/` is true division (always `float`). `//` is **floor division** (rounds toward $-\infty$, *not* toward zero!): `-7 // 2 == -4` (because $-3.5 \to -4$), whereas C/Java integer division truncates toward zero (`-3`). Use `int(-7 / 2)` if you need truncation toward zero.

### Q32: What is the difference between `sys.exit(0)`, `os._exit(0)`, and `raise SystemExit(0)`?
**Answer**: `sys.exit(code)` simply raises `SystemExit(code)`, allowing `finally` blocks, `with` context managers, `atexit` handlers, and outer `try/except BaseException` to run cleanly. `os._exit(code)` invokes the OS `_exit()` syscall **immediately**, bypassing all `finally` blocks and stdio buffer flushes (use **only** in child processes after `os.fork()`).

---

## ✅ Module 01 Mastery Checklist

- [ ] Can you explain `PyObject` (`ob_refcnt`, `ob_type`) and why `[-5, 256]` integers behave differently with `is`?
- [ ] Can you read `dis.dis()` output and distinguish `LOAD_FAST`, `LOAD_GLOBAL`, `LOAD_DEREF`, and `FOR_ITER`?
- [ ] Do you know when to use `sys.intern()` and why PEP 393 makes ASCII strings 4x smaller than emoji strings?
- [ ] Can you avoid `UnboundLocalError`, `finally` `return` traps, and `for ... else` logic inversions?
- [ ] Do you understand `sys.getswitchinterval()` (5 ms GIL) and what changes in Python 3.13t/3.14t `--disable-gil`?


---

## ⚙️ Deep Dive: Zero-Cost Exception Tables (`co_exceptiontable`) & the `ceval.c` Stack Machine

CPython is a **stack-based virtual machine** (`Python/ceval.c`), not a register machine like LuaJIT or V8. Every bytecode instruction pops operands from the per-frame value stack and pushes results back onto it.

### 1. Zero-Cost `try / except` in Python 3.11+
Prior to Python 3.11, entering a `try:` block executed `SETUP_FINALLY` on **every single iteration**—even when no exception was ever raised.
Since **Python 3.11**, `try` blocks emit **zero bytecode instructions** on the happy path! Instead, the compiler builds a compressed **Exception Table** (`code_obj.co_exceptiontable`) mapping bytecode offset ranges `[start, end) -> target_offset, stack_depth, push_lasti`.

```python
import dis

def parse_port(raw: str) -> int:
    try:
        return int(raw)
    except ValueError:
        return 8080

dis.dis(parse_port)
print("Exception table bytes:", parse_port.__code__.co_exceptiontable)
```

- **Why this matters**: Using Python's **EAFP** (*Easier to Ask for Forgiveness than Permission*) idiom inside hot loops now has **literally zero overhead** when exceptions are rare—making `try: return d[k] except KeyError:` faster than `if k in d: return d[k]` when cache hits exceed ~95%!
- **When EAFP is still slower**: If exceptions occur frequently (> 5–10% of calls), constructing the `ValueError` object + traceback frame is ~100x slower than an `if` check (LBYL).

### 2. Inspecting the Evaluation Stack & `co_stacksize`
Every `PyCodeObject` pre-computes the exact maximum stack depth (`co_stacksize`) at compile time so `_PyInterpreterFrame` never overflows or dynamically resizes its stack during execution:
```python
def complex_expr(a: int, b: int, c: int, d: int) -> int:
    return (a + b) * (c - d) + (a * c)

print("Max stack depth (co_stacksize):", complex_expr.__code__.co_stacksize)
```

---

## 🧵 Deep Dive: Subinterpreters (PEP 684 Per-Interpreter GIL) vs `--disable-gil` (PEP 703)

Python 3.12–3.14 provides **three** distinct concurrency models for scaling beyond a single core:

| Model | Memory Sharing | GIL Behavior | Best Workload |
| :--- | :--- | :--- | :--- |
| **`multiprocessing`** | Separate OS processes (IPC/pickle) | 1 GIL per process | Heavy CPU isolation, legacy C extensions |
| **Subinterpreters (PEP 684)** | Isolated namespaces in 1 process | **1 independent GIL per interpreter** (3.12+) | Multi-tenant plugins, actor pipelines |
| **Free-Threaded (`3.13t`/`3.14t`)** | Shared heap across all threads | **No GIL** (biased refcount + critical sections) | Shared-memory CPU parallelism, ML/data |

```python
import sys
import threading
import time

def cpu_burn(n: int) -> int:
    acc = 0
    for i in range(n):
        acc += (i * i) % 97
    return acc

def benchmark_threads(workers: int = 4, n: int = 500_000) -> None:
    gil_on = getattr(sys, "_is_gil_enabled", lambda: True)()
    t0 = time.perf_counter()
    threads = [threading.Thread(target=cpu_burn, args=(n,)) for _ in range(workers)]
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    elapsed = time.perf_counter() - t0
    print(f"Workers={workers} | GIL enabled={gil_on} | Elapsed={elapsed:.3f}s")

if __name__ == "__main__":
    benchmark_threads(workers=4)
```

---

## 🚨 Production War Room: Additional RCAs (#16–#18)

### Incident #16: `match` / `case` Bare Name Capturing Instead of Comparing Constant
- **Severity**: P1 (All HTTP status codes routed to `HTTP_OK` branch!)
- **Symptoms**:
  ```python
  HTTP_OK = 200
  match status:
      case HTTP_OK:   # BUG! Bare name `HTTP_OK` is a CAPTURE pattern, NOT a value check!
          return "success"
  ```
  Every status code (`404`, `500`, `403`) matched `case HTTP_OK:` and rebound local variable `HTTP_OK = 500`!
- **Root Cause Analysis**:
  In PEP 634 structural pattern matching, an **unqualified** identifier (`case NAME:`) is ALWAYS a wildcard capture pattern. Only **dotted names** (`case HttpStatus.OK:`) or literals (`case 200:`) perform value equality checks!
- **Exact Fix**: Use an `Enum` or dotted namespace (`case HttpStatus.OK:`).

### Incident #17: `from module import *` Shadowing Builtin `id` / `sum` / `list`
- **Severity**: P2 (`TypeError: 'int' object is not callable` in unrelated helper)
- **Symptoms**: After `from legacy_utils import *`, calling `sum(prices)` crashed with `TypeError` because `legacy_utils` defined a module-level variable `sum = 0` and had no `__all__`!
- **Exact Fix**: Never use `import *` in production code; always use explicit imports (`from legacy_utils import parse_fee`) and define `__all__` in library modules.

### Incident #18: C Extension Blocking the GIL Without `Py_BEGIN_ALLOW_THREADS`
- **Severity**: P1 (Entire async/multi-threaded server froze for 15 seconds on one PDF parse)
- **Symptoms**: Healthchecks, metrics, and all other threads froze whenever one thread called a third-party native C parser.
- **Root Cause Analysis**:
  The C extension executed CPU-heavy parsing while still holding the GIL, never wrapping the C loop in `Py_BEGIN_ALLOW_THREADS` / `Py_END_ALLOW_THREADS`.
- **Exact Fix**: Offload GIL-holding C extensions to a `ProcessPoolExecutor` so they run in separate OS processes with independent GILs.

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q33–Q40)

### Q33: Why does `if k in d:` vs `try: return d[k] except KeyError:` have different performance trade-offs in Python 3.11+?
**Answer**: In Python 3.11+, `try/except` has **zero** happy-path overhead (no `SETUP_FINALLY` instruction), and `d[k]` hashes `k` **once** instead of twice (`k in d` + `d[k]`). So when keys are present >95% of the time, EAFP (`try/except`) is faster; when keys are frequently missing, `d.get(k, SENTINEL)` is fastest of all (1 hash lookup, zero exceptions!).

### Q34: How does `sys.intern()` interact with garbage collection in Python 3?
**Answer**: In Python 3, the intern dictionary holds weak-like internal references (CPython's `unicode_dealloc` removes the string from `interned` when its `ob_refcnt` drops to 0, unless it is marked immortal in 3.12+ for static compile-time identifiers). Runtime `sys.intern(s)` strings are freed once all user references are dropped.

### Q35: What is the difference between `yield` in a generator and `await` in a coroutine?
**Answer**: Both suspend the frame (`_PyInterpreterFrame`) on the heap. `yield` produces a value to a synchronous consumer (`next()`), whereas `await awaitable` suspends until an `Awaitable` (`__await__`) completes and is driven by an event loop (`asyncio.run`).

### Q36: Why does `1 < 2 == True` evaluate to `False` in Python?
**Answer**: Python chains **all** comparison operators (`<`, `<=`, `>`, `>=`, `==`, `!=`, `in`, `is`)! So `1 < 2 == True` means `(1 < 2) and (2 == True)`, which is `True and False` $\to$ `False`!

### Q37: How does `with a() as x, b() as y:` handle exceptions if `b()` fails in `__enter__`?
**Answer**: Because `a().__enter__()` already succeeded, Python **guarantees** `a().__exit__(exc_type, exc_val, exc_tb)` is called to clean up `a` before propagating the error from `b().__enter__()`.

### Q38: What is `PYTHONTRACEMALLOC=1` and `PYTHONDEVMODE=1` (`python -X dev`)?
**Answer**: `-X dev` enables development diagnostics in CPython: `ResourceWarning` (unclosed files/sockets), `DeprecationWarning`, `asyncio` debug mode (slow callback warnings > 100ms), and `faulthandler` segfault tracebacks—with zero code changes.

### Q39: Why can't you assign to a literal or expression (`a + b = 5`), and what is an lvalue in Python's grammar?
**Answer**: Python's PEG grammar restricts assignment targets (`STORE_FAST`, `STORE_NAME`, `STORE_ATTR`, `STORE_SUBSCR`) to identifiers, attribute refs (`obj.x`), subscriptions (`arr[i]`), and unpacked tuples/lists of those targets.

### Q40: What does `dis.code_info(fn)` show that `dis.dis(fn)` does not?
**Answer**: `dis.code_info(fn)` prints the full `PyCodeObject` metadata header: `Argument count`, `Positional-only arguments`, `Kw-only arguments`, `Number of locals`, `Stack size`, `Flags` (`OPTIMIZED`, `NEWLOCALS`, `GENERATOR`, `COROUTINE`), `Constants`, `Names`, `Variable names`, `Free variables`, and `Cell variables`.


---

## 🔍 Deep Dive: `with` Statement Bytecode (`BEFORE_WITH` / `WITH_EXCEPT_START`) & Loop Internals

### 1. How `with` Compiles in Python 3.11+ Bytecode
The `with` statement is **not** magic syntax—it compiles to a deterministic protocol (`__enter__` + `__exit__`) guarded by the zero-cost exception table (`co_exceptiontable`):

```python
import dis

class ManagedResource:
    def __enter__(self) -> str:
        return "conn_handle"
    def __exit__(self, exc_type, exc_val, exc_tb) -> bool:
        return False

def use_resource() -> str:
    with ManagedResource() as conn:
        return conn.upper()

dis.dis(use_resource)
```
**Key Instructions**:
1. `BEFORE_WITH`: Looks up `__exit__` and `__enter__` directly on the **type** (`type(mgr).__exit__`, `type(mgr).__enter__`—bypassing `mgr.__dict__`!), pushes `__exit__` onto the stack, and calls `__enter__()`.
2. Normal exit: `LOAD_CONST None` (3x for `exc_type, exc_val, exc_tb`) $\to$ `CALL` `__exit__(None, None, None)`.
3. Exception exit: Jumps via `co_exceptiontable` to `WITH_EXCEPT_START`, which calls `__exit__(exc_type, exc_val, exc_tb)`. If `__exit__` returns a truthy value, the exception is swallowed; otherwise `RERAISE` propagates it!

### 2. `for` Loop vs `while` Loop Bytecode & `enumerate` / `zip(..., strict=True)`
- A `for i in range(n):` loop runs `range_iterator` in C (`FOR_ITER` + `JUMP_BACKWARD`), avoiding Python-level `i += 1` (`LOAD_FAST`, `LOAD_CONST`, `BINARY_OP`, `STORE_FAST`) on every iteration—making `for` **1.5x–2x faster** than `while i < n:`.
- **`zip(a, b, strict=True)` (Python 3.10+)**: By default, `zip(a, b)` silently truncates to the shorter iterable! Always pass `strict=True` when equal lengths are an invariant so mismatched inputs raise `ValueError` immediately instead of silently dropping tail records.

```python
# Silent truncation trap vs strict=True safety
ids = [1, 2, 3]
names = ["alice", "bob"]  # Missing 3rd name!

print("Silent zip:", list(zip(ids, names)))  # [(1, 'alice'), (2, 'bob')] -> 3 dropped!
try:
    list(zip(ids, names, strict=True))
except ValueError as err:
    print("Caught mismatch with strict=True:", err)
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q41–Q48)

### Q41: Why does `isinstance(x, (int, float))` work, and in Python 3.10+ why is `isinstance(x, int | float)` preferred?
**Answer**: `int | float` (PEP 604) creates a `types.UnionType` object at runtime, supported by both `isinstance()` and `issubclass()` as well as type checkers—cleaner than tuple syntax and consistent with type annotations.

### Q42: What happens if you modify a `for` loop's target variable inside the loop body?
**Answer**: Rebinding `x` inside `for x in items:` (e.g., `x = x * 2`) only rebinds the local name `x` for the remainder of that iteration—it does **not** mutate `items`, and `FOR_ITER` overwrites `x` on the next iteration.

### Q43: Explain `global` inside a nested function. Does it skip the enclosing function's local variable?
**Answer**: Yes! Declaring `global x` inside `inner()` bypasses `outer()`'s local `x` completely and binds `x` directly to the **module-level** `globals()` dictionary.

### Q44: Why is `+=` on an immutable `tuple` or `str` allowed (`s += "a"`), and how does CPython optimize `str +=`?
**Answer**: Because `str` and `tuple` do not define `__iadd__`, `s += "a"` falls back to `s = s + "a"`. CPython's `ceval.c` has a special refcount=1 `unicode_concatenate` optimization: if `s` has `ob_refcnt == 1`, it tries `realloc` in-place—but this optimization is fragile (breaks if any other reference exists) and does not apply to `tuple`.

### Q45: What is the difference between `SyntaxError`, `IndentationError`, and `TabError`?
**Answer**: `IndentationError` subclasses `SyntaxError` (raised for inconsistent indentation levels). `TabError` subclasses `IndentationError` (raised when tabs and spaces are mixed in the same block in Python 3).

### Q46: How does `del lst[1:3]` differ from `lst[1:3] = []`?
**Answer**: Both mutate `lst` in-place (`DELETE_SUBSCR` with a `slice(1, 3)` vs `STORE_SUBSCR` with `[]`) and remove indices 1 and 2 in $O(n)$ time. `del lst[:]` and `lst.clear()` both empty the list in-place (preserving references held by other variables pointing to `lst`).

### Q47: Why does `True == 1` and `False == 0`, yet `True is 1` is `False`?
**Answer**: `bool` subclasses `int`, inheriting integer value equality (`1 == 1`), so `True == 1`. However, `True` (`PyBool_Type`) and `1` (`PyLong_Type`) are distinct singleton objects at different memory addresses, so `True is 1` is `False`.

### Q48: What happens when a Python script has `# -*- coding: utf-8 -*-` vs UTF-8 BOM, and what is the default source encoding in Python 3?
**Answer**: Python 3 defaults to **UTF-8** for all `.py` source files (PEP 3120). A `# -*- coding: ... -*-` cookie on line 1 or 2 is only needed if a legacy file uses a non-UTF-8 encoding like `latin-1`.


---

## 🧬 Deep Dive: Bytecode Case Study — Chained Comparisons & Closure Variables

### 1. How CPython Compiles `a < f(x) < b` Without Evaluating `f(x)` Twice
In `low < compute(x) < high`, CPython **must** evaluate `compute(x)` only once, compare `low < temp`, short-circuit if `False`, and otherwise compare `temp < high`. Let's inspect the exact stack manipulation (`SWAP 2`, `COPY 1`) via `dis`:

```python
import dis

def in_range(low: int, x: int, high: int, fn) -> bool:
    return low < fn(x) < high

dis.dis(in_range)
```

**Trace of the Stack**:
1. `LOAD_FAST low` $\to$ stack: `[low]`
2. `LOAD_FAST fn`, `LOAD_FAST x`, `CALL` $\to$ stack: `[low, temp]`
3. `SWAP 2` $\to$ stack: `[temp, low]`
4. `COPY 1` $\to$ stack: `[temp, low, temp]`? Wait: `SWAP 2` swaps top 2 (`[low, temp]` $\to$ `[temp, low]`), then `SWAP`/`COPY` keeps `temp` underneath while comparing `low < temp`!
5. `COMPARE_OP <` $\to$ pops `low` and one `temp`, pushes `bool`.
6. `POP_JUMP_IF_FALSE` $\to$ if `False`, jumps to cleanup (`SWAP 2; POP_TOP; RETURN_CONST False`), **skipping** the second comparison!
7. Otherwise `LOAD_FAST high`, `COMPARE_OP <`, `RETURN_VALUE`.

### 2. Inspecting `LOAD_GLOBAL` vs `LOAD_DEREF` vs `LOAD_FAST` in Nested Scopes

```python
import dis

GLOBAL_SCALE = 10

def outer(bias: int):
    def inner(val: int) -> int:
        return val * GLOBAL_SCALE + bias
    return inner

fn = outer(5)
print("=== Disassembly of inner() ===")
dis.dis(fn)
# Notice:
#   LOAD_FAST  0 (val)           -> local array O(1)
#   LOAD_GLOBAL 0 (GLOBAL_SCALE) -> module globals dict
#   LOAD_DEREF 1 (bias)          -> PyCellObject dereference!
```

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q49–Q54)

### Q49: Why does `x = 1; y = 1; x is y` return `True` even if `x = 100000; y = 100000`?
**Answer**: When both statements are compiled in the **same code object** (same module or function), CPython's compiler deduplicates immutable literals in `co_consts`, so both `LOAD_CONST` instructions point to the exact same `PyLongObject` in `co_consts`! Across separate functions or runtime parsing (`int("100000")`), integers > 256 are distinct objects.

### Q50: What is `sys.setrecursionlimit()` and what happens if you set it to `1_000_000`?
**Answer**: `sys.setrecursionlimit()` caps Python call-stack depth (default `1000`) to protect the OS **C stack** from overflowing. Setting it to `1_000_000` does *not* grow the OS thread stack—deep recursion will trigger a hard **Segmentation Fault (`SIGSEGV`)** instead of a catchable `RecursionError`!

### Q51: How does `a, *mid, b = seq` work on arbitrary iterables (like generators)?
**Answer**: `UNPACK_EX` consumes `seq` into a `list`, assigns the first element to `a`, the last element to `b`, and always binds `mid` as a **`list`** (even if `seq` was a `tuple` or generator, and even if `mid` is empty `[]`).

### Q52: Why does `del` on a variable inside a `try/finally` not affect the returned value in `return x`?
**Answer**: `return x` evaluates `x` and pushes the `PyObject*` reference onto the value stack *before* the `finally` block runs. `del x` in `finally` only unbinds the local name `x`, leaving the stack reference alive to be returned!

### Q53: What is `Ellipsis` (`...`) used for in real production Python?
**Answer**: (1) Type stubs (`.pyi`) and `Protocol` / `@abstractmethod` bodies, (2) NumPy/PyTorch multi-dimensional tensor slicing (`tensor[..., 0]`), (3) `tuple[int, ...]` homogeneous variable-length tuple type hints, and (4) as a distinct sentinel when `None` is a valid value.

### Q54: How does `python -m` differ from `python script.py` for `sys.path[0]`?
**Answer**: `python dir/script.py` puts `dir/` at `sys.path[0]`, which can accidentally shadow stdlib modules (e.g., if `dir/json.py` exists!) and breaks package-relative imports. `python -m pkg.script` puts the **current working directory** at `sys.path[0]` and sets `__package__ = "pkg"`.


---

## 🧩 Deep Dive: Structural Pattern Matching (`match`/`case`) AST Evaluator & Edge Cases

`match`/`case` excels at recursive algebraic data types (like ASTs, JSON schemas, and state machines). Notice how `as`, `|` (OR-patterns), guards (`if ...`), and `__match_args__` combine cleanly:

```python
from dataclasses import dataclass


@dataclass(frozen=True, slots=True)
class Literal:
    value: int | float


@dataclass(frozen=True, slots=True)
class BinOp:
    op: str
    left: Expr
    right: Expr


Expr = Literal | BinOp


def eval_expr(node: Expr) -> float:
    """Evaluate an arithmetic AST using structural pattern matching + guards."""
    match node:
        case Literal(v):
            return float(v)
        case BinOp("+", left, right):
            return eval_expr(left) + eval_expr(right)
        case BinOp("-", left, right):
            return eval_expr(left) - eval_expr(right)
        case BinOp("*", left, right):
            return eval_expr(left) * eval_expr(right)
        case BinOp("/", left, right):
            denom = eval_expr(right)
            if denom == 0.0:
                raise ZeroDivisionError("AST division by zero")
            return eval_expr(left) / denom
        case BinOp(op, _, _):
            raise ValueError(f"Unsupported operator: {op!r}")
        case _:
            raise TypeError(f"Unexpected AST node: {node!r}")


ast_tree = BinOp("*", BinOp("+", Literal(2), Literal(3)), Literal(4))
print("AST result:", eval_expr(ast_tree))  # 20.0
```

**OR-Pattern Binding Rule**: In `case Literal(x) | BinOp(x, _, _):`, every alternative in `|` **must** bind the exact same set of variable names (otherwise `SyntaxError: alternative patterns bind different names`).

---

## 🎯 Deep Technical Interview & Architecture Q&As (Q55–Q60)

### Q55: What happens when you use `else:` after a `while` loop that exits via `break` vs condition becoming `False`?
**Answer**: Just like `for ... else`, `while cond: ... else:` runs the `else:` block **only if the loop terminated normally** (`cond` became falsy) and **never executed `break`**.

### Q56: Why does `0 or 1 and 2` evaluate to `2`?
**Answer**: Operator precedence: `not` > `and` > `or`. So `0 or (1 and 2)` $\to$ `0 or 2` $\to$ `2`.

### Q57: What is `sys.flags` and how can code inspect CLI flags like `-O`, `-B`, or `-I` at runtime?
**Answer**: `sys.flags` is a named-tuple-like struct exposing interpreter flags (`sys.flags.optimize`, `sys.flags.dont_write_bytecode`, `sys.flags.isolated`, `sys.flags.utf8_mode`).

### Q58: How does Python's `utf8_mode` (`python -X utf8` / `PYTHONUTF8=1`) affect `open()` on Windows?
**Answer**: Enabling UTF-8 mode forces `open()`, `sys.stdin`, `sys.stdout`, and `os.fsencode` to default to `UTF-8` instead of the Windows ANSI code page (`cp1252`), becoming the default in Python 3.15 (PEP 686).

### Q59: What is the difference between `continue` inside `try:` and `continue` inside `finally:`?
**Answer**: `continue` inside `try:` jumps to the next loop iteration **after** executing the `finally:` block. `continue` inside `finally:` was illegal before Python 3.8 and is discouraged/warned in Python 3.14+ (PEP 765) because it silently swallows active exceptions.

### Q60: Why is `int("1_000_000")` valid in Python, and does `str()` preserve underscores?
**Answer**: Python 3.6+ (PEP 515) allows single underscores as visual digit separators in numeric literals and `int()`/`float()` parsing (`1_000_000 == 1000000`). `str()` never outputs underscores unless formatted with `f"{n:_}"`.
