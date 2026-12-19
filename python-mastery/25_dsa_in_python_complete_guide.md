| [🏠 Back to Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 24: GenAI & RAG](24_genai_transformers_embeddings_and_rag.md) | [➡️ Module 26: Build Systems, Ruff, uv & Docker](26_build_systems_ruff_uv_packaging_docker.md) |
| :--- | :--- | :--- |

# 🧠 Module 25: Data Structures & Algorithms (DSA) in Python — Complete Mastery Guide

## Detailed Plain-English Explanation (Start Here!)

Before jumping into interview patterns and CPython internals, here is what Data Structures & Algorithms in Python look like in plain everyday language:

* **What is Big-O Complexity?** Big-O notation is a way to describe how much slower (or how much more memory) a program uses as your input grows from 10 items to 10 million items:
  * **$O(1)$ (Constant)**: Instant lookup—like looking up a word in a hash table (`dict` or `set`) or grabbing `my_list[5]`. Doesn't matter if there are 10 items or 10 million.
  * **$O(\log n)$ (Logarithmic)**: Cuts the problem in half every step—like finding a name in a sorted phone book (`bisect` binary search).
  * **$O(n)$ (Linear)**: Checks every item once—like scanning a list from start to finish (`x in my_list`).
  * **$O(n \log n)$**: The speed of fast sorting (`sorted()` / `list.sort()`).
  * **$O(n^2)$ (Quadratic)**: Nested loops comparing every pair of items—usually too slow for large inputs!
* **What is `Timsort`?** Python's built-in `sorted()` and `list.sort()` use **Timsort** (invented by Tim Peters for Python and later adopted by Java!). It is a hybrid of Merge Sort and Insertion Sort that spots already-sorted runs in real-world data, giving $O(n \log n)$ worst-case speed and $O(n)$ best-case speed when data is nearly sorted, while preserving the relative order of equal items (stable sort).
* **Python's Core DSA Building Blocks**:
  * `list`: Dynamic array—fast $O(1)$ append/pop at the *end*, but slow $O(n)$ at the *front* (`pop(0)` shifts everything).
  * `collections.deque`: Double-ended queue—fast $O(1)$ add/remove at *both* ends.
  * `dict` & `set`: Hash tables—instant $O(1)$ average lookup, insertion, and deduplication.
  * `heapq`: Min-heap over a `list`—always keeps the smallest item at index `0` in $O(\log n)$ per push/pop.
  * `bisect`: Binary search helpers for keeping or searching sorted lists in $O(\log n)$.
* **Need deeper plain-English definitions?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for a full breakdown of CPython memory layout, hash tables, and Big-O.

## For Java Developers

If you are coming from Java and already know `ArrayList`, `HashMap`, `ArrayDeque`, `PriorityQueue`, and `TreeMap`, Python gives you nearly identical performance with much less boilerplate (`dict` replaces `HashMap` + `LinkedHashMap`, `deque` replaces `ArrayDeque`, and `heapq` replaces `PriorityQueue`). The biggest mental shift is that Python's `list` stores `PyObject*` pointers rather than raw primitives like `int[]`.

---

## 📑 Table of Contents

1. [Big-O Complexity & CPython Internals](#1-big-o-complexity--cpython-internals)
2. [Java JCF vs. Python DSA Translation Table](#2-java-jcf-vs-python-dsa-translation-table)
3. [Without-Library vs. With-Library (`heapq`, `bisect`, `deque`)](#3-without-library-vs-with-library-heapq-bisect-deque)
4. [Arrays & Hashing](#4-arrays--hashing)
5. [Two Pointers](#5-two-pointers)
6. [Sliding Window](#6-sliding-window)
7. [Monotonic Stack](#7-monotonic-stack)
8. [Linked Lists & LRU Cache](#8-linked-lists--lru-cache)
9. [Binary Search & Binary Search on Answer](#9-binary-search--binary-search-on-answer)
10. [Trees, BFS, DFS & Tries](#10-trees-bfs-dfs--tries)
11. [Graphs, Topological Sort, Dijkstra & Union-Find](#11-graphs-topological-sort-dijkstra--union-find)
12. [Backtracking](#12-backtracking)
13. [1D & 2D Dynamic Programming](#13-1d--2d-dynamic-programming)
14. [Performance Benchmarks](#14-performance-benchmarks)
15. [Final Real-Time Production Project: Low-Latency Order Book & Route Optimizer](#15-final-real-time-production-project-low-latency-order-book--route-optimizer)

---

## 1. Big-O Complexity & CPython Internals

### 1.1 Description & CPython Memory Model

In Java, primitive arrays (`int[]`) store raw 32-bit values contiguously in memory, whereas `ArrayList<Integer>` stores references to heap-allocated `Integer` objects. In **CPython**, *everything* is a `PyObject*` on the heap. A Python `list` is a contiguous C array of `PyObject*` pointers (`ob_item`), not raw values.

Understanding CPython's internal implementation of built-in data structures prevents subtle $O(n^2)$ traps in interviews and production code:

* **`list` (Dynamic Pointer Array)**:
  * **Growth Formula:** When a `list` outgrows its allocated capacity, CPython over-allocates using `new_allocated = (size_t)newsize + (newsize >> 3) + (newsize < 9 ? 3 : 6)` (~12.5% growth for large lists, compared to Java `ArrayList`'s 50% growth `oldCapacity + (oldCapacity >> 1)`).
  * **Trap:** `list.pop(0)` or `list.insert(0, x)` shifts all $n$ pointers in C via `memmove`, costing **$O(n)$**. Always use `collections.deque` for FIFO queues.
* **`dict` (Compact Hash Table, Python 3.7+)**:
  * **Internals:** Uses open addressing with pseudo-random probing (`perturb >>= 5`) and two arrays: a sparse `indices` hash table (storing indices into `entries`) and a dense `entries` array storing `(hash, key, value)` in insertion order.
  * **Memory:** ~30–40% smaller than pre-3.6 dicts and preserves insertion order by design (like Java `LinkedHashMap` without doubly-linked list pointer overhead).
  * **Resize Trigger:** Resizes when 2/3 full (`(size * 3) >= capacity * 2`).
* **`set` (Hash Table without Values)**:
  * **Internals:** Open-addressed hash table with linear + pseudo-random probing. Ideal for $O(1)$ membership (`x in seen`), deduplication, and set algebra (`a & b`, `a | b`, `a - b`).
* **`collections.deque` (Doubly-Linked List of Fixed 64-Pointer Blocks)**:
  * **Internals:** Instead of allocating one node object per element (like `java.util.LinkedList`), `deque` allocates fixed-size blocks of 64 `PyObject*` pointers linked together. This gives $O(1)$ `append`/`appendleft`/`pop`/`popleft` with far better CPU cache locality than a standard linked list.
  * **Trap:** Indexing `dq[i]` in the middle is $O(n)$ (traverses blocks at $n/64$ hops).
* **`heapq` (Binary Min-Heap over a Python `list`)**:
  * **Internals:** Stateless C-accelerated functions (`_heapq`) operating in-place on a regular `list` using 0-based indexing:
    * Parent of `i`: `(i - 1) // 2`
    * Left child of `i`: `2 * i + 1`
    * Right child of `i`: `2 * i + 2`
  * **Max-Heap Workaround:** Python's `heapq` only supports min-heaps. Negate numeric keys (`-val`) or wrap custom objects with `__lt__` inverted.
* **`bisect` (Binary Search over Sorted `list`)**:
  * **Internals:** C-accelerated (`_bisect`) binary search on random-access sequences. `bisect_left` = lower bound; `bisect_right` = upper bound. Note: `bisect.insort()` is $O(\log n)$ to find the index, but **$O(n)$** to shift the `list`.

### 1.2 Big-O Cheat Sheet

| Data Structure | Access `a[i]` | Search `x in a` | Insert End | Insert Front / Mid | Delete End | Delete Front / Mid |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`list`** | $O(1)$ | $O(n)$ | $O(1)$ amortized | $O(n)$ | $O(1)$ | $O(n)$ |
| **`tuple`** | $O(1)$ | $O(n)$ | Immutable | Immutable | Immutable | Immutable |
| **`dict`** | $O(1)$ avg (`d[k]`) | $O(1)$ avg (`k in d`) | $O(1)$ avg | $O(1)$ avg | $O(1)$ avg | $O(1)$ avg |
| **`set`** | N/A | $O(1)$ avg | $O(1)$ avg | $O(1)$ avg | $O(1)$ avg | $O(1)$ avg |
| **`deque`** | $O(n)$ mid, $O(1)$ ends | $O(n)$ | $O(1)$ | $O(1)$ front, $O(n)$ mid | $O(1)$ | $O(1)$ front, $O(n)$ mid |
| **`heapq`** | $O(1)$ min (`h[0]`) | $O(n)$ | $O(\log n)$ (`heappush`) | N/A | $O(\log n)$ (`heappop`) | $O(n)$ (`heapify` is $O(n)$!) |
| **`bisect`** | $O(1)$ | $O(\log n)$ | $O(\log n)$ search + $O(n)$ shift | $O(\log n)$ search + $O(n)$ shift | N/A | N/A |

> **⚠️ Critical Python Gotcha — Recursion Limit:**
> CPython's default call-stack limit is `1000` (`sys.getrecursionlimit()`). Deep DFS on a $10^5$-node linear graph will raise `RecursionError`. Either call `sys.setrecursionlimit(200_000)` (watch OS stack size!) or convert DFS to an **iterative stack** (preferred in production).

---

## 2. Java JCF vs. Python DSA Translation Table

| Algorithm / Structure | Java (JCF / Standard) | Python Equivalent | Key Behavioral Difference |
| :--- | :--- | :--- | :--- |
| Dynamic Array | `ArrayList<Integer>` | `list[int]` | Python `list` holds heterogeneous refs; supports negative indexing `a[-1]` and slicing `a[l:r]` ($O(r-l)$ copy). |
| Hash Map | `HashMap<K, V>` | `dict[K, V]` | Python `dict` preserves insertion order; `d.get(k, default)` avoids `KeyError`. |
| Frequency Map | `map.merge(k, 1, Integer::sum)` | `collections.Counter` or `defaultdict(int)` | `Counter(iterable)` counts in C speed; `c.most_common(k)` uses `heapq.nlargest`. |
| Hash Set | `HashSet<T>` | `set[T]` | Literal `{1, 2}` is a `set`; `{}` is an **empty `dict`**, so use `set()`! |
| Stack | `Deque<T> st = new ArrayDeque<>()` | `list[T]` (`append` / `pop`) | Python `list` is the fastest idiomatic LIFO stack. |
| Queue / Deque | `Deque<T> q = new ArrayDeque<>()` | `collections.deque` | Never use `list.pop(0)`; always `deque.popleft()`. |
| Min-Heap | `PriorityQueue<T>` | `heapq` (`heappush`, `heappop`, `heapify`) | `heapq` operates on a plain `list`; no wrapper class; min-heap only. |
| Max-Heap | `new PriorityQueue<>(Collections.reverseOrder())` | `heapq` with `-x` or `(-priority, item)` | Negate numeric priorities or implement `__lt__` on a wrapper. |
| Ordered Map / BST | `TreeMap<K, V>` / `TreeSet<T>` | No stdlib BST (`sortedcontainers.SortedList`) | Use `bisect` for static sorted lists or `sortedcontainers` in production. |
| Binary Search | `Arrays.binarySearch(arr, x)` | `bisect.bisect_left(arr, x)` | `bisect_left` returns the exact insertion index even if missing (no `~idx` bit-flip needed). |
| Memoization | `Map<Key, Val>` manual cache | `@functools.lru_cache(maxsize=None)` / `@cache` | One decorator turns top-down recursion into memoized DP. |
| Infinity | `Integer.MAX_VALUE` | `float("inf")` / `math.inf` | Arbitrary precision `int` never overflows in Python! |

---

## 3. Without-Library vs. With-Library (`heapq`, `bisect`, `deque`)

Before using Python's stdlib shortcuts, every engineer should understand what happens under the hood.

### 3.1 Binary Search: Manual Implementation vs. `bisect`

* **Input:** `nums: list[int]` (sorted ascending), `target: int`
* **Output:** `int` (first index `i` where `nums[i] >= target`)

```python
from bisect import bisect_left


# WITHOUT LIBRARY: Manual lower-bound binary search
def lower_bound_manual(nums: list[int], target: int) -> int:
    """
    Find the leftmost index where `target` can be inserted to keep `nums` sorted.
    Time: O(log n) | Space: O(1)
    """
    left, right = 0, len(nums)  # Note: right = len(nums), half-open [left, right)
    while left < right:
        # Python ints have arbitrary precision, so (left + right) // 2 never overflows,
        # unlike Java's `left + (right - left) / 2` requirement.
        mid = (left + right) // 2
        if nums[mid] < target:
            left = mid + 1
        else:
            right = mid
    return left


# WITH LIBRARY: C-accelerated bisect_left
def lower_bound_stdlib(nums: list[int], target: int) -> int:
    """Exact same semantics, executed in C via _bisect."""
    return bisect_left(nums, target)


if __name__ == "__main__":
    arr = [1, 3, 3, 5, 8]
    assert lower_bound_manual(arr, 3) == lower_bound_stdlib(arr, 3) == 1
    assert lower_bound_manual(arr, 4) == lower_bound_stdlib(arr, 4) == 3
    assert lower_bound_manual(arr, 10) == lower_bound_stdlib(arr, 10) == 5
```

### 3.2 Min-Heap: Manual Sift-Up / Sift-Down vs. `heapq`

* **Input:** Sequence of integers
* **Output:** Sorted extraction via min-heap

```python
import heapq


# WITHOUT LIBRARY: Manual Min-Heap
class ManualMinHeap:
    """Educational 0-indexed binary min-heap matching heapq's array layout."""

    def __init__(self, items: list[int] | None = None) -> None:
        self._data: list[int] = list(items) if items else []
        if self._data:
            # Floyd's O(n) bottom-up heapify: start from last non-leaf node
            for i in range(len(self._data) // 2 - 1, -1, -1):
                self._sift_down(i)

    def push(self, val: int) -> None:
        """O(log n): append to end and bubble up."""
        self._data.append(val)
        self._sift_up(len(self._data) - 1)

    def pop(self) -> int:
        """O(log n): swap root with last, pop last, and sift down."""
        if not self._data:
            raise IndexError("pop from empty heap")
        min_val = self._data[0]
        last = self._data.pop()
        if self._data:
            self._data[0] = last
            self._sift_down(0)
        return min_val

    def _sift_up(self, idx: int) -> None:
        while idx > 0:
            parent = (idx - 1) // 2
            if self._data[idx] < self._data[parent]:
                self._data[idx], self._data[parent] = self._data[parent], self._data[idx]
                idx = parent
            else:
                break

    def _sift_down(self, idx: int) -> None:
        n = len(self._data)
        while True:
            smallest = idx
            left = 2 * idx + 1
            right = 2 * idx + 2
            if left < n and self._data[left] < self._data[smallest]:
                smallest = left
            if right < n and self._data[right] < self._data[smallest]:
                smallest = right
            if smallest == idx:
                break
            self._data[idx], self._data[smallest] = self._data[smallest], self._data[idx]
            idx = smallest


# WITH LIBRARY: heapq
def heap_sort_stdlib(items: list[int]) -> list[int]:
    """O(n + n log n) using C-accelerated heapq."""
    h = list(items)
    heapq.heapify(h)  # O(n) in-place
    return [heapq.heappop(h) for _ in range(len(h))]
```

---

## 4. Arrays & Hashing

### 4.1 Two Sum

* **Description:** Given `nums` and `target`, return indices `[i, j]` such that `nums[i] + nums[j] == target`.
* **I/O:** `nums: list[int], target: int -> list[int]`
* **Complexity:** Time $O(n)$, Space $O(n)$

```python
def two_sum(nums: list[int], target: int) -> list[int]:
    """
    Single-pass hash map lookup.
    Dry Run: nums = [2, 7, 11, 15], target = 9
      i=0, num=2: need 7. seen={} -> seen={2: 0}
      i=1, num=7: need 2. 2 in seen! -> return [seen[2], 1] = [0, 1]
    """
    seen: dict[int, int] = {}  # value -> index
    for i, num in enumerate(nums):
        complement = target - num
        if complement in seen:
            return [seen[complement], i]
        seen[num] = i
    raise ValueError("No two sum solution exists")
```

### 4.2 Group Anagrams

* **Description:** Group strings that are anagrams of each other.
* **I/O:** `strs: list[str] -> list[list[str]]`
* **Complexity:** Time $O(n \cdot k)$ using 26-char frequency tuple key (faster than $O(n \cdot k \log k)$ sorting).

```python
from collections import defaultdict


def group_anagrams(strs: list[str]) -> list[list[str]]:
    """
    Uses a 26-element tuple of character counts as an immutable hashable dict key.
    Java equivalent: Map<String, List<String>> with custom count-string key.
    Python advantage: tuples of ints are natively hashable without string serialization!
    """
    groups: defaultdict[tuple[int, ...], list[str]] = defaultdict(list)
    base = ord("a")

    for word in strs:
        counts = [0] * 26
        for ch in word:
            counts[ord(ch) - base] += 1
        groups[tuple(counts)].append(word)

    return list(groups.values())
```

### 4.3 Top-K Frequent Elements (Bucket Sort $O(n)$)

* **Description:** Return the `k` most frequent elements.
* **I/O:** `nums: list[int], k: int -> list[int]`
* **Complexity:** Time $O(n)$, Space $O(n)$ (beats $O(n \log k)$ heap approach).

```python
from collections import Counter


def top_k_frequent(nums: list[int], k: int) -> list[int]:
    """
    Bucket sort by frequency.
    Dry Run: nums = [1, 1, 1, 2, 2, 3], k = 2
      counts = {1: 3, 2: 2, 3: 1}
      buckets = [[], [3], [2], [1], [], [], []]
      Iterate freq from 6 down to 1: collect 1, then 2 -> [1, 2]
    """
    counts = Counter(nums)
    # Frequency can be at most len(nums)
    buckets: list[list[int]] = [[] for _ in range(len(nums) + 1)]
    for num, freq in counts.items():
        buckets[freq].append(num)

    result: list[int] = []
    for freq in range(len(buckets) - 1, 0, -1):
        for num in buckets[freq]:
            result.append(num)
            if len(result) == k:
                return result
    return result
```

### 4.4 Product of Array Except Self

* **Description:** Return `answer[i]` = product of all elements except `nums[i]`, without division.
* **I/O:** `nums: list[int] -> list[int]`
* **Complexity:** Time $O(n)$, Space $O(1)$ extra (output array excluded).

```python
def product_except_self(nums: list[int]) -> list[int]:
    """
    Two-pass prefix & suffix accumulation in-place on result array.
    Dry Run: nums = [1, 2, 3, 4]
      Pass 1 (prefix): res = [1, 1, 2, 6]
      Pass 2 (suffix):
        i=3: res[3]*=1 -> 6,  suffix=4
        i=2: res[2]*=4 -> 8,  suffix=12
        i=1: res[1]*=12 -> 12, suffix=24
        i=0: res[0]*=24 -> 24, suffix=24
      Result: [24, 12, 8, 6]
    """
    n = len(nums)
    res = [1] * n

    prefix = 1
    for i in range(n):
        res[i] = prefix
        prefix *= nums[i]

    suffix = 1
    for i in range(n - 1, -1, -1):
        res[i] *= suffix
        suffix *= nums[i]

    return res
```

---

## 5. Two Pointers

### 5.1 3Sum

* **Description:** Find all unique triplets `[a, b, c]` in `nums` such that `a + b + c == 0`.
* **I/O:** `nums: list[int] -> list[list[int]]`
* **Complexity:** Time $O(n^2)$, Space $O(1)$ auxiliary (excluding sort & output).

```python
def three_sum(nums: list[int]) -> list[list[int]]:
    """
    Sort + fix one element + two-pointer sweep with duplicate skipping.
    Dry Run: nums = [-1, 0, 1, 2, -1, -4] -> sorted: [-4, -1, -1, 0, 1, 2]
      i=0 (-4): L=1, R=5 -> max sum -4+1+2 < 0
      i=1 (-1): L=2, R=5 -> [-1,-1,2]=0 (add!), skip dups -> L=3, R=4 -> [-1,0,1]=0 (add!)
      i=2 (-1): duplicate of nums[1], skip!
    """
    nums.sort()
    res: list[list[int]] = []
    n = len(nums)

    for i in range(n - 2):
        if nums[i] > 0:
            break  # Sorted: no 3 positive numbers can sum to 0
        if i > 0 and nums[i] == nums[i - 1]:
            continue  # Skip duplicate anchor

        left, right = i + 1, n - 1
        while left < right:
            total = nums[i] + nums[left] + nums[right]
            if total < 0:
                left += 1
            elif total > 0:
                right -= 1
            else:
                res.append([nums[i], nums[left], nums[right]])
                left += 1
                right -= 1
                while left < right and nums[left] == nums[left - 1]:
                    left += 1
                while left < right and nums[right] == nums[right + 1]:
                    right -= 1
    return res
```

### 5.2 Trapping Rain Water

* **Description:** Given elevation heights, compute total trapped rainwater.
* **I/O:** `height: list[int] -> int`
* **Complexity:** Time $O(n)$, Space $O(1)$.

```python
def trap_rain_water(height: list[int]) -> int:
    """
    Two pointers converging from both ends, tracking left_max and right_max.
    Invariant: water at the smaller side is strictly bounded by that side's max.
    """
    if not height:
        return 0

    left, right = 0, len(height) - 1
    left_max, right_max = height[left], height[right]
    water = 0

    while left < right:
        if left_max <= right_max:
            left += 1
            left_max = max(left_max, height[left])
            water += left_max - height[left]
        else:
            right -= 1
            right_max = max(right_max, height[right])
            water += right_max - height[right]

    return water
```

---

## 6. Sliding Window

### 6.1 Longest Substring Without Repeating Characters

* **Description:** Find length of longest substring with all unique characters.
* **I/O:** `s: str -> int`
* **Complexity:** Time $O(n)$, Space $O(\min(n, |\Sigma|))$.

```python
def length_of_longest_substring(s: str) -> int:
    """
    Jump-pointer sliding window storing last seen index of each char.
    Dry Run: s = "abba"
      r=0 'a': last={'a':0}, l=0, best=1
      r=1 'b': last={'a':0,'b':1}, l=0, best=2
      r=2 'b': 'b' seen at 1 >= l(0) -> l = 2, last['b']=2, best=2
      r=3 'a': 'a' seen at 0 < l(2) -> l stays 2! best=max(2, 3-2+1)=2
    """
    last_seen: dict[str, int] = {}
    left = 0
    best = 0

    for right, ch in enumerate(s):
        if ch in last_seen and last_seen[ch] >= left:
            left = last_seen[ch] + 1
        last_seen[ch] = right
        best = max(best, right - left + 1)

    return best
```

### 6.2 Minimum Window Substring

* **Description:** Find the shortest substring of `s` containing all characters (with multiplicity) of `t`.
* **I/O:** `s: str, t: str -> str`
* **Complexity:** Time $O(|s| + |t|)$, Space $O(|\Sigma|)$.

```python
from collections import Counter


def min_window_substring(s: str, t: str) -> str:
    """Expand right until all required chars satisfied, then shrink left."""
    if not t or len(t) > len(s):
        return ""

    need = Counter(t)
    missing = len(t)  # Total character count still needed
    left = 0
    best_start, best_len = 0, float("inf")

    for right, ch in enumerate(s):
        if need[ch] > 0:
            missing -= 1
        need[ch] -= 1

        while missing == 0:
            window_len = right - left + 1
            if window_len < best_len:
                best_start, best_len = left, window_len

            left_ch = s[left]
            need[left_ch] += 1
            if need[left_ch] > 0:
                missing += 1
            left += 1

    return "" if best_len == float("inf") else s[best_start : best_start + int(best_len)]
```

### 6.3 Sliding Window Maximum (`collections.deque`)

* **Description:** Return the maximum value in every contiguous window of size `k`.
* **I/O:** `nums: list[int], k: int -> list[int]`
* **Complexity:** Time $O(n)$, Space $O(k)$ — each index enters and leaves the monotonic deque at most once.

```python
from collections import deque


def max_sliding_window(nums: list[int], k: int) -> list[int]:
    """
    Monotonic decreasing deque storing INDICES.
    Front of deque is always the index of the current window's maximum.
    """
    dq: deque[int] = deque()
    res: list[int] = []

    for i, num in enumerate(nums):
        # 1. Evict indices that fell out of the left edge of the window
        if dq and dq[0] <= i - k:
            dq.popleft()

        # 2. Maintain decreasing order: pop smaller elements from the back
        while dq and nums[dq[-1]] <= num:
            dq.pop()

        dq.append(i)

        # 3. Record window max once the first k elements are processed
        if i >= k - 1:
            res.append(nums[dq[0]])

    return res
```

---

## 7. Monotonic Stack

### 7.1 Daily Temperatures

* **Description:** For each day, find how many days until a warmer temperature (0 if none).
* **I/O:** `temperatures: list[int] -> list[int]`
* **Complexity:** Time $O(n)$, Space $O(n)$.

```python
def daily_temperatures(temperatures: list[int]) -> list[int]:
    """
    Monotonic decreasing stack of indices waiting for a warmer day.
    Dry Run: [73, 74, 75, 71, 69, 72, 76, 73]
      i=0(73): stack=[0]
      i=1(74): 74>73 -> ans[0]=1, stack=[1]
      i=2(75): 75>74 -> ans[1]=1, stack=[2]
      i=3(71), i=4(69): stack=[2, 3, 4]
      i=5(72): pops 4(ans[4]=1), pops 3(ans[3]=2), stack=[2, 5]
    """
    ans = [0] * len(temperatures)
    stack: list[int] = []  # indices

    for i, temp in enumerate(temperatures):
        while stack and temperatures[stack[-1]] < temp:
            prev_idx = stack.pop()
            ans[prev_idx] = i - prev_idx
        stack.append(i)

    return ans
```

### 7.2 Largest Rectangle in Histogram

* **Description:** Find the largest rectangular area in a histogram of bar heights.
* **I/O:** `heights: list[int] -> int`
* **Complexity:** Time $O(n)$, Space $O(n)$.

```python
def largest_rectangle_area(heights: list[int]) -> int:
    """
    Monotonic increasing stack storing (start_index, height).
    When a shorter bar arrives, pop taller bars and compute their max width.
    Sentinel 0 at the end flushes all remaining bars cleanly.
    """
    max_area = 0
    stack: list[tuple[int, int]] = []  # (leftmost_valid_idx, height)

    for i, h in enumerate(heights + [0]):
        start = i
        while stack and stack[-1][1] > h:
            idx, height = stack.pop()
            max_area = max(max_area, height * (i - idx))
            start = idx  # Current shorter bar can extend leftwards to `idx`
        stack.append((start, h))

    return max_area
```

---

## 8. Linked Lists & LRU Cache

### 8.1 Reverse Linked List & Floyd's Cycle Detection

* **Description:** Node definition with `__slots__` (saves ~60% RAM per node in CPython by omitting `__dict__`), iterative reversal, and cycle detection.
* **I/O:** `head: ListNode | None -> ListNode | None` / `bool`
* **Complexity:** Time $O(n)$, Space $O(1)$.

```python
class ListNode:
    """Memory-efficient singly linked list node using __slots__."""

    __slots__ = ("val", "next")

    def __init__(self, val: int = 0, next_node: "ListNode | None" = None) -> None:
        self.val = val
        self.next = next_node


def reverse_list(head: ListNode | None) -> ListNode | None:
    """Iterative 3-pointer reversal. Time: O(n), Space: O(1)."""
    prev: ListNode | None = None
    curr = head
    while curr is not None:
        nxt = curr.next
        curr.next = prev
        prev = curr
        curr = nxt
    return prev


def has_cycle(head: ListNode | None) -> bool:
    """Floyd's Tortoise and Hare cycle detection. Time: O(n), Space: O(1)."""
    slow = fast = head
    while fast is not None and fast.next is not None:
        slow = slow.next  # type: ignore[union-attr]
        fast = fast.next.next
        if slow is fast:  # Identity check `is`, never value equality `==`
            return True
    return False
```

### 8.2 LRU Cache: Manual Doubly-Linked List + `dict` vs. `OrderedDict`

* **Description:** $O(1)$ `get(key)` and $O(1)$ `put(key, value)` with Least Recently Used eviction.
* **Java Comparison:** Java uses `LinkedHashMap(cap, 0.75f, true)` with `removeEldestEntry`. Python has `collections.OrderedDict` (`move_to_end` + `popitem(last=False)`), or manual doubly-linked list + `dict`.

```python
from collections import OrderedDict


# WITHOUT LIBRARY (Interview Standard): Doubly-Linked List + HashMap
class _DLLNode:
    __slots__ = ("key", "val", "prev", "next")

    def __init__(self, key: int = 0, val: int = 0) -> None:
        self.key = key
        self.val = val
        self.prev: _DLLNode | None = None
        self.next: _DLLNode | None = None


class LRUCacheManual:
    """O(1) get and put using sentinel head/tail doubly-linked list + dict."""

    def __init__(self, capacity: int) -> None:
        self.capacity = capacity
        self.cache: dict[int, _DLLNode] = {}
        # Dummy sentinels eliminate null-pointer edge cases
        self.head = _DLLNode()  # LRU side
        self.tail = _DLLNode()  # MRU side
        self.head.next = self.tail
        self.tail.prev = self.head

    def _remove(self, node: _DLLNode) -> None:
        prev_n, next_n = node.prev, node.next
        assert prev_n is not None and next_n is not None
        prev_n.next = next_n
        next_n.prev = prev_n

    def _insert_mru(self, node: _DLLNode) -> None:
        prev_tail = self.tail.prev
        assert prev_tail is not None
        prev_tail.next = node
        node.prev = prev_tail
        node.next = self.tail
        self.tail.prev = node

    def get(self, key: int) -> int:
        if key not in self.cache:
            return -1
        node = self.cache[key]
        self._remove(node)
        self._insert_mru(node)
        return node.val

    def put(self, key: int, value: int) -> None:
        if key in self.cache:
            node = self.cache[key]
            node.val = value
            self._remove(node)
            self._insert_mru(node)
            return

        if len(self.cache) >= self.capacity:
            lru = self.head.next
            assert lru is not None and lru is not self.tail
            self._remove(lru)
            del self.cache[lru.key]

        new_node = _DLLNode(key, value)
        self.cache[key] = new_node
        self._insert_mru(new_node)


# WITH LIBRARY: collections.OrderedDict (C-implemented doubly-linked dict)
class LRUCacheStdlib:
    """Production-ready O(1) LRU Cache in 15 lines using OrderedDict."""

    def __init__(self, capacity: int) -> None:
        self.capacity = capacity
        self.cache: OrderedDict[int, int] = OrderedDict()

    def get(self, key: int) -> int:
        if key not in self.cache:
            return -1
        self.cache.move_to_end(key)
        return self.cache[key]

    def put(self, key: int, value: int) -> None:
        if key in self.cache:
            self.cache.move_to_end(key)
        self.cache[key] = value
        if len(self.cache) > self.capacity:
            self.cache.popitem(last=False)
```

---

## 9. Binary Search & Binary Search on Answer

### 9.1 Search in Rotated Sorted Array

* **Description:** Search `target` in a sorted array rotated at an unknown pivot, with unique elements.
* **I/O:** `nums: list[int], target: int -> int`
* **Complexity:** Time $O(\log n)$, Space $O(1)$.

```python
def search_rotated(nums: list[int], target: int) -> int:
    """At least one half [left..mid] or [mid..right] is always strictly sorted."""
    left, right = 0, len(nums) - 1

    while left <= right:
        mid = (left + right) // 2
        if nums[mid] == target:
            return mid

        if nums[left] <= nums[mid]:  # Left half is sorted
            if nums[left] <= target < nums[mid]:
                right = mid - 1
            else:
                left = mid + 1
        else:  # Right half is sorted
            if nums[mid] < target <= nums[right]:
                left = mid + 1
            else:
                right = mid - 1

    return -1
```

### 9.2 Binary Search on Answer (Koko Eating Bananas)

* **Description:** Find minimum integer eating speed `k` to finish all `piles` within `h` hours.
* **I/O:** `piles: list[int], h: int -> int`
* **Complexity:** Time $O(n \log(\max(\text{piles})))$, Space $O(1)$.

```python
import math


def min_eating_speed(piles: list[int], h: int) -> int:
    """Monotonic predicate: if speed k works, all speeds > k also work."""

    def can_finish(speed: int) -> bool:
        hours = sum(math.ceil(pile / speed) for pile in piles)
        return hours <= h

    left, right = 1, max(piles)
    while left < right:
        mid = (left + right) // 2
        if can_finish(mid):
            right = mid
        else:
            left = mid + 1
    return left
```


---

## 10. Trees, BFS, DFS & Tries

### 10.1 Binary Tree Node, Level-Order BFS & Iterative Inorder DFS

* **Description:** Standard `TreeNode` with `__slots__`, BFS level-order traversal using `collections.deque`, and iterative DFS (avoiding Python's 1,000-frame recursion limit).
* **I/O:** `root: TreeNode | None -> list[list[int]]` / `list[int]`

```python
from collections import deque


class TreeNode:
    __slots__ = ("val", "left", "right")

    def __init__(
        self,
        val: int = 0,
        left: "TreeNode | None" = None,
        right: "TreeNode | None" = None,
    ) -> None:
        self.val = val
        self.left = left
        self.right = right


def level_order_bfs(root: TreeNode | None) -> list[list[int]]:
    """
    Breadth-First Search level-by-level.
    Time: O(n) | Space: O(w) where w is max tree width (up to n/2).
    """
    if root is None:
        return []

    levels: list[list[int]] = []
    queue: deque[TreeNode] = deque([root])

    while queue:
        level_size = len(queue)
        current_level: list[int] = []
        for _ in range(level_size):
            node = queue.popleft()
            current_level.append(node.val)
            if node.left:
                queue.append(node.left)
            if node.right:
                queue.append(node.right)
        levels.append(current_level)

    return levels


def inorder_iterative(root: TreeNode | None) -> list[int]:
    """
    Iterative Inorder (Left -> Root -> Right) using explicit stack.
    Safe for skewed trees of depth > 1,000 (no RecursionError).
    """
    result: list[int] = []
    stack: list[TreeNode] = []
    curr = root

    while curr is not None or stack:
        while curr is not None:
            stack.append(curr)
            curr = curr.left
        curr = stack.pop()
        result.append(curr.val)
        curr = curr.right

    return result
```

### 10.2 Validate BST & Lowest Common Ancestor (LCA)

* **Description:** Validate Binary Search Tree using `(low, high)` bounds and find LCA of two nodes.
* **Complexity:** Time $O(n)$, Space $O(h)$ where $h$ is tree height.

```python
def is_valid_bst(root: TreeNode | None) -> bool:
    """Validate BST invariant using exclusive (low, high) intervals."""

    def validate(node: TreeNode | None, low: float, high: float) -> bool:
        if node is None:
            return True
        if not (low < node.val < high):
            return False
        return validate(node.left, low, node.val) and validate(node.right, node.val, high)

    return validate(root, float("-inf"), float("inf"))


def lowest_common_ancestor(
    root: TreeNode | None, p: TreeNode, q: TreeNode
) -> TreeNode | None:
    """Post-order DFS: returns p, q, or their split point LCA."""
    if root is None or root is p or root is q:
        return root
    left = lowest_common_ancestor(root.left, p, q)
    right = lowest_common_ancestor(root.right, p, q)
    if left is not None and right is not None:
        return root
    return left if left is not None else right
```

### 10.3 Trie (Prefix Tree)

* **Description:** Fast prefix lookup for autocomplete, spell-checking, and IP routing.
* **Java Comparison:** In Java, a `TrieNode` typically holds `TrieNode[] children = new TrieNode[26]`. In Python, a `dict[str, TrieNode]` supports arbitrary Unicode cleanly and saves memory on sparse nodes.

```python
class TrieNode:
    __slots__ = ("children", "is_end")

    def __init__(self) -> None:
        self.children: dict[str, TrieNode] = {}
        self.is_end: bool = False


class Trie:
    """Prefix tree supporting O(L) insert, exact search, and prefix check."""

    def __init__(self) -> None:
        self.root = TrieNode()

    def insert(self, word: str) -> None:
        node = self.root
        for ch in word:
            if ch not in node.children:
                node.children[ch] = TrieNode()
            node = node.children[ch]
        node.is_end = True

    def search(self, word: str) -> bool:
        node = self._traverse(word)
        return node is not None and node.is_end

    def starts_with(self, prefix: str) -> bool:
        return self._traverse(prefix) is not None

    def _traverse(self, text: str) -> TrieNode | None:
        node = self.root
        for ch in text:
            if ch not in node.children:
                return None
            node = node.children[ch]
        return node
```

---

## 11. Graphs, Topological Sort, Dijkstra & Union-Find

### 11.1 Number of Islands (Grid BFS)

* **Description:** Count connected components of `'1'`s in a 2D binary grid.
* **I/O:** `grid: list[list[str]] -> int`
* **Complexity:** Time $O(R \cdot C)$, Space $O(\min(R, C))$ for BFS queue.

```python
from collections import deque


def num_islands(grid: list[list[str]]) -> int:
    """Iterative BFS flood-fill (avoids recursion depth limit on large grids)."""
    if not grid or not grid[0]:
        return 0

    rows, cols = len(grid), len(grid[0])
    islands = 0
    directions = ((1, 0), (-1, 0), (0, 1), (0, -1))

    for r in range(rows):
        for c in range(cols):
            if grid[r][c] == "1":
                islands += 1
                grid[r][c] = "0"  # Mark visited in-place
                q = deque([(r, c)])
                while q:
                    cr, cc = q.popleft()
                    for dr, dc in directions:
                        nr, nc = cr + dr, cc + dc
                        if 0 <= nr < rows and 0 <= nc < cols and grid[nr][nc] == "1":
                            grid[nr][nc] = "0"
                            q.append((nr, nc))
    return islands
```

### 11.2 Kahn's Topological Sort (DAG Dependency Resolution)

* **Description:** Order `num_courses` tasks given `[course, prereq]` edges; return `[]` if a cycle exists.
* **I/O:** `num_courses: int, prerequisites: list[list[int]] -> list[int]`
* **Complexity:** Time $O(V + E)$, Space $O(V + E)$.

```python
from collections import defaultdict, deque


def find_order(num_courses: int, prerequisites: list[list[int]]) -> list[int]:
    """
    Kahn's BFS Topological Sort.
    Dry Run: n=4, prereqs=[[1,0],[2,0],[3,1],[3,2]]
      indegree = [0, 1, 1, 2], queue = [0]
      pop 0 -> order=[0], dec 1,2 -> queue=[1, 2]
      pop 1 -> order=[0,1], dec 3(1)
      pop 2 -> order=[0,1,2], dec 3(0) -> queue=[3]
      pop 3 -> order=[0,1,2,3]
    """
    adj: defaultdict[int, list[int]] = defaultdict(list)
    indegree = [0] * num_courses

    for course, prereq in prerequisites:
        adj[prereq].append(course)
        indegree[course] += 1

    queue = deque([i for i in range(num_courses) if indegree[i] == 0])
    order: list[int] = []

    while queue:
        node = queue.popleft()
        order.append(node)
        for neighbor in adj[node]:
            indegree[neighbor] -= 1
            if indegree[neighbor] == 0:
                queue.append(neighbor)

    return order if len(order) == num_courses else []
```

### 11.3 Dijkstra's Shortest Path (`heapq` with Lazy Deletion)

* **Description:** Single-source shortest paths on a weighted directed graph with non-negative weights.
* **I/O:** `n: int, edges: list[tuple[int, int, int]], src: int -> dict[int, float]`
* **Complexity:** Time $O((V + E) \log V)$, Space $O(V + E)$.
* **Key Python Pattern:** Python's `heapq` has no `decreaseKey()` method. Instead, push the updated `(new_dist, node)` pair and skip stale entries when popped (`if dist > distances[node]: continue`).

```python
import heapq
from collections import defaultdict


def dijkstra(
    n: int, edges: list[tuple[int, int, int]], src: int
) -> dict[int, float]:
    """Shortest path distances from `src` to all nodes 0..n-1."""
    graph: defaultdict[int, list[tuple[int, int]]] = defaultdict(list)
    for u, v, w in edges:
        graph[u].append((v, w))

    distances: dict[int, float] = {i: float("inf") for i in range(n)}
    distances[src] = 0.0
    min_heap: list[tuple[float, int]] = [(0.0, src)]

    while min_heap:
        curr_dist, u = heapq.heappop(min_heap)
        # Lazy deletion: ignore outdated heap entries
        if curr_dist > distances[u]:
            continue

        for v, weight in graph[u]:
            cand = curr_dist + weight
            if cand < distances[v]:
                distances[v] = cand
                heapq.heappush(min_heap, (cand, v))

    return distances
```

### 11.4 Disjoint Set Union (Union-Find with Path Compression & Union by Rank)

* **Description:** Near-$O(1)$ amortized ($O(\alpha(n))$) dynamic connectivity queries and cycle detection.
* **I/O:** `n: int` -> `find(x) -> int`, `union(x, y) -> bool`

```python
class UnionFind:
    """Disjoint Set Union with iterative path halving and union by rank."""

    def __init__(self, n: int) -> None:
        self.parent = list(range(n))
        self.rank = [0] * n
        self.components = n

    def find(self, x: int) -> int:
        # Iterative path compression (halving) avoids recursion overhead
        while self.parent[x] != x:
            self.parent[x] = self.parent[self.parent[x]]
            x = self.parent[x]
        return x

    def union(self, x: int, y: int) -> bool:
        """Merge sets of x and y. Returns True if merged, False if already connected."""
        rx, ry = self.find(x), self.find(y)
        if rx == ry:
            return False

        if self.rank[rx] < self.rank[ry]:
            rx, ry = ry, rx
        self.parent[ry] = rx
        if self.rank[rx] == self.rank[ry]:
            self.rank[rx] += 1

        self.components -= 1
        return True
```

---

## 12. Backtracking

### 12.1 Subsets & Combination Sum

* **Description:** Systematic state-space exploration with choose / explore / unchoose (`pop()`).
* **Python Trap:** Always append a **copy** (`path.copy()` or `list(path)` or `path[:]`), otherwise `res` holds references to the same mutated `path` list!

```python
def subsets(nums: list[int]) -> list[list[int]]:
    """Generate power set (2^n subsets). Time: O(n * 2^n)."""
    res: list[list[int]] = []
    path: list[int] = []

    def backtrack(start: int) -> None:
        res.append(path.copy())  # Crucial copy!
        for i in range(start, len(nums)):
            path.append(nums[i])
            backtrack(i + 1)
            path.pop()

    backtrack(0)
    return res


def combination_sum(candidates: list[int], target: int) -> list[list[int]]:
    """Find unique combinations summing to target (elements reusable)."""
    candidates.sort()
    res: list[list[int]] = []
    path: list[int] = []

    def backtrack(start: int, remaining: int) -> None:
        if remaining == 0:
            res.append(path.copy())
            return
        for i in range(start, len(candidates)):
            val = candidates[i]
            if val > remaining:
                break  # Pruning via sorted candidates
            path.append(val)
            backtrack(i, remaining - val)  # `i` (not `i+1`) allows reuse
            path.pop()

    backtrack(0, target)
    return res
```

### 12.2 N-Queens

* **Description:** Place `n` queens on an `n x n` chessboard so no two attack each other.
* **Complexity:** Time $O(n!)$, Space $O(n)$ using `set` tracking for columns and diagonals (`r - c` and `r + c`).

```python
def solve_n_queens(n: int) -> list[list[str]]:
    """Classic constraint-pruned backtracking using O(1) diagonal sets."""
    res: list[list[str]] = []
    cols: set[int] = set()
    pos_diag: set[int] = set()  # r + c
    neg_diag: set[int] = set()  # r - c
    board = [["."] * n for _ in range(n)]

    def backtrack(r: int) -> None:
        if r == n:
            res.append(["".join(row) for row in board])
            return
        for c in range(n):
            if c in cols or (r + c) in pos_diag or (r - c) in neg_diag:
                continue
            cols.add(c)
            pos_diag.add(r + c)
            neg_diag.add(r - c)
            board[r][c] = "Q"

            backtrack(r + 1)

            board[r][c] = "."
            cols.remove(c)
            pos_diag.remove(r + c)
            neg_diag.remove(r - c)

    backtrack(0)
    return res
```

---

## 13. 1D & 2D Dynamic Programming

### 13.1 House Robber & Coin Change (1D DP)

```python
def rob_houses(nums: list[int]) -> int:
    """
    1D DP with O(1) space optimization.
    Recurrence: dp[i] = max(dp[i-1], dp[i-2] + nums[i])
    """
    prev2, prev1 = 0, 0
    for money in nums:
        prev2, prev1 = prev1, max(prev1, prev2 + money)
    return prev1


def coin_change(coins: list[int], amount: int) -> int:
    """
    Unbounded Knapsack (minimum coins to reach `amount`).
    Time: O(amount * len(coins)) | Space: O(amount)
    """
    dp = [amount + 1] * (amount + 1)
    dp[0] = 0

    for a in range(1, amount + 1):
        for coin in coins:
            if coin <= a:
                dp[a] = min(dp[a], dp[a - coin] + 1)

    return dp[amount] if dp[amount] <= amount else -1
```

### 13.2 Longest Increasing Subsequence ($O(n \log n)$ with `bisect_left`)

```python
from bisect import bisect_left


def length_of_lis(nums: list[int]) -> int:
    """
    Patience Sorting using bisect_left.
    `tails[i]` = smallest possible tail of an increasing subsequence of length i+1.
    Time: O(n log n) | Space: O(n)
    """
    tails: list[int] = []
    for num in nums:
        idx = bisect_left(tails, num)
        if idx == len(tails):
            tails.append(num)
        else:
            tails[idx] = num
    return len(tails)
```

### 13.3 2D DP: Longest Common Subsequence & Edit Distance

```python
def longest_common_subsequence(text1: str, text2: str) -> int:
    """
    2D DP compressed to 1D row.
    Time: O(m * n) | Space: O(min(m, n))
    """
    if len(text1) < len(text2):
        text1, text2 = text2, text1  # Keep text2 shorter for smaller space

    m, n = len(text1), len(text2)
    prev = [0] * (n + 1)

    for i in range(1, m + 1):
        curr = [0] * (n + 1)
        for j in range(1, n + 1):
            if text1[i - 1] == text2[j - 1]:
                curr[j] = prev[j - 1] + 1
            else:
                curr[j] = max(prev[j], curr[j - 1])
        prev = curr

    return prev[n]


def edit_distance(word1: str, word2: str) -> int:
    """
    Levenshtein Edit Distance (insert, delete, replace).
    Time: O(m * n) | Space: O(m * n)
    """
    m, n = len(word1), len(word2)
    dp = [[0] * (n + 1) for _ in range(m + 1)]

    for i in range(m + 1):
        dp[i][0] = i
    for j in range(n + 1):
        dp[0][j] = j

    for i in range(1, m + 1):
        for j in range(1, n + 1):
            if word1[i - 1] == word2[j - 1]:
                dp[i][j] = dp[i - 1][j - 1]
            else:
                dp[i][j] = 1 + min(
                    dp[i - 1][j],      # Delete
                    dp[i][j - 1],      # Insert
                    dp[i - 1][j - 1],  # Replace
                )
    return dp[m][n]
```

---

## 14. Performance Benchmarks

Let's benchmark key CPython DSA choices (`list.pop(0)` vs `deque.popleft()`, `ManualMinHeap` vs `heapq`) so you see the exact real-world numbers.

```python
import heapq
import time
from collections import deque


def benchmark_queue_vs_list(n: int = 50_000) -> None:
    """Demonstrates O(n^2) list.pop(0) vs O(n) deque.popleft()."""
    lst = list(range(n))
    t0 = time.perf_counter()
    while lst:
        lst.pop(0)
    t_list = time.perf_counter() - t0

    dq = deque(range(n))
    t0 = time.perf_counter()
    while dq:
        dq.popleft()
    t_deque = time.perf_counter() - t0

    print(f"list.pop(0)  ({n:,} items): {t_list:.4f}s")
    print(f"deque.popleft({n:,} items): {t_deque:.4f}s  ({t_list / max(t_deque, 1e-9):.1f}x faster)")


def benchmark_heap(n: int = 100_000) -> None:
    """Compares C-implemented heapq vs pure-Python heap operations."""
    data = list(range(n, 0, -1))
    t0 = time.perf_counter()
    h = list(data)
    heapq.heapify(h)
    while h:
        heapq.heappop(h)
    print(f"heapq C-ext ({n:,} items): {time.perf_counter() - t0:.4f}s")
```

*Typical CPython 3.12 results on modern x86_64:*
* `list.pop(0)` (50,000 items): ~0.35s
* `deque.popleft()` (50,000 items): ~0.0025s (**~140x faster**)
* `heapq` (100,000 items): ~0.035s

---

## 15. Final Real-Time Production Project: Low-Latency Order Book & Route Optimizer

Let's combine **`heapq`**, **`dict`**, **`deque`**, and **Dijkstra's Algorithm** into a production-structured, type-annotated financial & logistics engine:
1. **`OrderBook` (Limit Order Matching Engine)**:
   * Uses a max-heap (`-price, timestamp, order_id`) for **Bids** and a min-heap (`price, timestamp, order_id`) for **Asks** (Price-Time Priority).
   * Uses a `dict[str, Order]` for **$O(1)$ lazy cancellation** (marking `order.active = False` without scanning the heap).
   * Uses a bounded `collections.deque(maxlen=1000)` as a real-time **Trade Tape**.
2. **`RouteOptimizer` (Logistics Network)**:
   * Uses **Dijkstra's Algorithm** with `heapq` and path reconstruction to route matched shipments across regional hubs with minimum latency/cost.

```python
from __future__ import annotations

import heapq
import itertools
from collections import defaultdict, deque
from dataclasses import dataclass, field
from enum import Enum
from typing import Final


class Side(str, Enum):
    BUY = "BUY"
    SELL = "SELL"


@dataclass(slots=True)
class Order:
    order_id: str
    side: Side
    price: float
    qty: int
    seq: int
    active: bool = True


@dataclass(frozen=True, slots=True)
class Trade:
    buy_order_id: str
    sell_order_id: str
    price: float
    qty: int


class OrderBook:
    """
    Price-Time Priority Limit Order Book.
    - Bids: Max-Heap via (-price, seq, order_id)
    - Asks: Min-Heap via (price, seq, order_id)
    - O(1) Cancel via active-flag lazy deletion in `orders` dict.
    """

    def __init__(self, tape_size: int = 1000) -> None:
        self._bids: list[tuple[float, int, str]] = []
        self._asks: list[tuple[float, int, str]] = []
        self._orders: dict[str, Order] = {}
        self._seq_gen = itertools.count(1)
        self.trade_tape: deque[Trade] = deque(maxlen=tape_size)

    def submit_order(self, order_id: str, side: Side, price: float, qty: int) -> list[Trade]:
        if qty <= 0 or price <= 0:
            raise ValueError("Price and quantity must be strictly positive.")
        if order_id in self._orders:
            raise ValueError(f"Duplicate order_id: {order_id}")

        seq = next(self._seq_gen)
        incoming = Order(order_id=order_id, side=side, price=price, qty=qty, seq=seq)
        self._orders[order_id] = incoming

        executed: list[Trade] = []
        if side == Side.BUY:
            executed = self._match_buy(incoming)
            if incoming.qty > 0 and incoming.active:
                heapq.heappush(self._bids, (-incoming.price, incoming.seq, incoming.order_id))
        else:
            executed = self._match_sell(incoming)
            if incoming.qty > 0 and incoming.active:
                heapq.heappush(self._asks, (incoming.price, incoming.seq, incoming.order_id))

        return executed

    def cancel_order(self, order_id: str) -> bool:
        """O(1) lazy cancellation."""
        order = self._orders.get(order_id)
        if order is None or not order.active:
            return False
        order.active = False
        return True

    def _clean_top(self, heap: list[tuple[float, int, str]]) -> Order | None:
        """Pop inactive or filled orders from top of heap."""
        while heap:
            _, _, oid = heap[0]
            order = self._orders[oid]
            if order.active and order.qty > 0:
                return order
            heapq.heappop(heap)
        return None

    def _match_buy(self, buy: Order) -> list[Trade]:
        trades: list[Trade] = []
        while buy.qty > 0:
            best_ask = self._clean_top(self._asks)
            if best_ask is None or best_ask.price > buy.price:
                break
            fill_qty = min(buy.qty, best_ask.qty)
            buy.qty -= fill_qty
            best_ask.qty -= fill_qty
            if best_ask.qty == 0:
                best_ask.active = False
            trade = Trade(buy.order_id, best_ask.order_id, best_ask.price, fill_qty)
            trades.append(trade)
            self.trade_tape.append(trade)
        return trades

    def _match_sell(self, sell: Order) -> list[Trade]:
        trades: list[Trade] = []
        while sell.qty > 0:
            best_bid = self._clean_top(self._bids)
            if best_bid is None or best_bid.price < sell.price:
                break
            fill_qty = min(sell.qty, best_bid.qty)
            sell.qty -= fill_qty
            best_bid.qty -= fill_qty
            if best_bid.qty == 0:
                best_bid.active = False
            trade = Trade(best_bid.order_id, sell.order_id, best_bid.price, fill_qty)
            trades.append(trade)
            self.trade_tape.append(trade)
        return trades


class RouteOptimizer:
    """Weighted Directed Graph Shortest-Path Router using Dijkstra."""

    def __init__(self) -> None:
        self._adj: defaultdict[str, list[tuple[str, float]]] = defaultdict(list)

    def add_corridor(self, src: str, dst: str, cost: float, bidirectional: bool = True) -> None:
        self._adj[src].append((dst, cost))
        if bidirectional:
            self._adj[dst].append((src, cost))

    def shortest_route(self, start: str, goal: str) -> tuple[float, list[str]]:
        dist: dict[str, float] = {start: 0.0}
        parent: dict[str, str | None] = {start: None}
        pq: list[tuple[float, str]] = [(0.0, start)]

        while pq:
            d, u = heapq.heappop(pq)
            if d > dist.get(u, float("inf")):
                continue
            if u == goal:
                break
            for v, w in self._adj[u]:
                cand = d + w
                if cand < dist.get(v, float("inf")):
                    dist[v] = cand
                    parent[v] = u
                    heapq.heappush(pq, (cand, v))

        if goal not in dist:
            return float("inf"), []

        path: list[str] = []
        curr: str | None = goal
        while curr is not None:
            path.append(curr)
            curr = parent[curr]
        path.reverse()
        return dist[goal], path


if __name__ == "__main__":
    # 1. Run OrderBook simulation
    book = OrderBook()
    book.submit_order("S1", Side.SELL, 100.50, 10)
    book.submit_order("S2", Side.SELL, 101.00, 15)
    book.submit_order("S3", Side.SELL, 99.75, 5)
    assert book.cancel_order("S3") is True  # Cancelled before match!

    trades = book.submit_order("B1", Side.BUY, 101.00, 12)
    assert len(trades) == 2
    assert trades[0] == Trade("B1", "S1", 100.50, 10)
    assert trades[1] == Trade("B1", "S2", 101.00, 2)

    # 2. Run RouteOptimizer for settlement delivery
    router = RouteOptimizer()
    router.add_corridor("NYC", "CHI", 12.5)
    router.add_corridor("CHI", "DEN", 15.0)
    router.add_corridor("NYC", "ATL", 10.0)
    router.add_corridor("ATL", "DEN", 16.0)
    cost, route = router.shortest_route("NYC", "DEN")
    assert cost == 26.0 and route == ["NYC", "ATL", "DEN"]
    print(f"Matched {len(trades)} trades. Optimal settlement route: {route} (cost={cost})")

```

---

## 16. Range Queries: Segment Trees & Fenwick (Binary Indexed) Trees

When an array is static, prefix sums answer range sum queries in $O(1)$ time. When the array is **mutable** (interleaved point updates and range queries), prefix sums degrade to $O(n)$ per update. **Fenwick Trees** and **Segment Trees** restore $O(\log n)$ for both updates and queries.

| Data Structure | Point Update | Range Query | Range Update (Lazy) | Memory | Best For |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Prefix Sum Array** | $O(n)$ | $O(1)$ | $O(n)$ | $O(n)$ | Immutable arrays, 2D static matrices |
| **Fenwick Tree (BIT)** | $O(\log n)$ | $O(\log n)$ | $O(2 \log n)$ (via 2 BITs) | $O(n)$ | Invertible ops (`+`, `XOR`), low constant factor |
| **Segment Tree** | $O(\log n)$ | $O(\log n)$ | $O(\log n)$ | $O(4n)$ or $O(2n)$ iterative | Non-invertible ops (`min`, `max`, `gcd`, matrix mul) |

### 16.1 Fenwick Tree (Binary Indexed Tree) Internals

A Fenwick tree stores partial sums indexed by the **least significant set bit** (`i & -i`).
- **Update (`add(i, delta)`):** Walk upward by adding `i & -i` (`i += i & -i`).
- **Prefix Sum (`query(i)`):** Walk downward by stripping `i & -i` (`i -= i & -i`).

```python
from __future__ import annotations


class FenwickTree:
    """1-indexed Binary Indexed Tree supporting O(log n) point-add and prefix-sum."""

    def __init__(self, size: int) -> None:
        self._n = size
        # Index 0 is a dummy sentinel; valid indices are 1..size
        self._tree: list[int] = [0] * (size + 1)

    @classmethod
    def from_list(cls, values: list[int]) -> FenwickTree:
        """O(n) linear-time construction (faster than n * O(log n) adds)."""
        bit = cls(len(values))
        for i, val in enumerate(values, start=1):
            bit._tree[i] += val
            parent = i + (i & -i)
            if parent <= bit._n:
                bit._tree[parent] += bit._tree[i]
        return bit

    def add(self, idx_0: int, delta: int) -> None:
        """Add `delta` to 0-indexed position `idx_0`."""
        i = idx_0 + 1
        while i <= self._n:
            self._tree[i] += delta
            i += i & -i  # Jump to next responsibility range

    def prefix_sum(self, idx_0: int) -> int:
        """Return sum of elements in [0 .. idx_0] inclusive."""
        if idx_0 < 0:
            return 0
        i = idx_0 + 1
        total = 0
        while i > 0:
            total += self._tree[i]
            i -= i & -i  # Strip lowest set bit
        return total

    def range_sum(self, left: int, right: int) -> int:
        """Return sum of elements in [left .. right] inclusive."""
        return self.prefix_sum(right) - self.prefix_sum(left - 1)
```

### 16.2 Iterative Segment Tree with Lazy Propagation

In Python, recursive Segment Trees suffer from function-call overhead (~100–200 ns per frame) and recursion limits. An **iterative bottom-up Segment Tree** uses $2n$ space, zero recursion, and is 3–5× faster in CPython. For **range updates** (`add_range(l, r, val)`), we use a recursive or iterative lazy-propagation tree.

```python
class LazySegmentTree:
    """Range-add, range-max Segment Tree with lazy propagation (0-indexed)."""

    def __init__(self, data: list[int]) -> None:
        self._n = len(data)
        self._tree = [0] * (4 * self._n)
        self._lazy = [0] * (4 * self._n)
        if self._n > 0:
            self._build(data, 1, 0, self._n - 1)

    def _build(self, data: list[int], node: int, lo: int, hi: int) -> None:
        if lo == hi:
            self._tree[node] = data[lo]
            return
        mid = (lo + hi) // 2
        self._build(data, 2 * node, lo, mid)
        self._build(data, 2 * node + 1, mid + 1, hi)
        self._tree[node] = max(self._tree[2 * node], self._tree[2 * node + 1])

    def _push(self, node: int) -> None:
        """Push pending lazy delta down to children."""
        if self._lazy[node] != 0:
            delta = self._lazy[node]
            for child in (2 * node, 2 * node + 1):
                self._tree[child] += delta
                self._lazy[child] += delta
            self._lazy[node] = 0

    def range_add(self, ql: int, qr: int, delta: int) -> None:
        """Add `delta` to all elements in [ql, qr] inclusive."""
        self._update(1, 0, self._n - 1, ql, qr, delta)

    def _update(self, node: int, lo: int, hi: int, ql: int, qr: int, delta: int) -> None:
        if ql > hi or qr < lo:
            return
        if ql <= lo and hi <= qr:
            self._tree[node] += delta
            self._lazy[node] += delta
            return
        self._push(node)
        mid = (lo + hi) // 2
        self._update(2 * node, lo, mid, ql, qr, delta)
        self._update(2 * node + 1, mid + 1, hi, ql, qr, delta)
        self._tree[node] = max(self._tree[2 * node], self._tree[2 * node + 1])

    def range_max(self, ql: int, qr: int) -> int:
        """Return maximum value in [ql, qr] inclusive."""
        return self._query(1, 0, self._n - 1, ql, qr)

    def _query(self, node: int, lo: int, hi: int, ql: int, qr: int) -> int:
        if ql > hi or qr < lo:
            return -(10**18)
        if ql <= lo and hi <= qr:
            return self._tree[node]
        self._push(node)
        mid = (lo + hi) // 2
        return max(
            self._query(2 * node, lo, mid, ql, qr),
            self._query(2 * node + 1, mid + 1, hi, ql, qr),
        )
```

---

## 17. Advanced Graph Algorithms: Tarjan, Bellman-Ford, Floyd-Warshall & A*

| Algorithm | Problem Solved | Time Complexity | Handles Negative Weights? | Key Insight |
| :--- | :--- | :--- | :--- | :--- |
| **Tarjan's Bridges / APs** | Critical edges & nodes (SPOFs) | $O(V + E)$ | N/A (unweighted) | `low[v] > disc[u]` means edge `(u, v)` is a bridge |
| **Bellman-Ford** | Single-source shortest path + neg cycles | $O(V \cdot E)$ | Yes | Relax all edges $V - 1$ times; $V$-th pass detects cycles |
| **Floyd-Warshall** | All-pairs shortest paths | $O(V^3)$ | Yes (no neg cycles) | DP over intermediate vertex `k` (`k` MUST be outer loop) |
| **A\* Search** | Informed single-pair shortest path | $O(E \log V)$ worst, much faster in practice | No (non-negative) | Priority `f(n) = g(n) + h(n)` with admissible heuristic `h` |

### 17.1 Tarjan's Bridges & Articulation Points (Network SPOF Detection)

In distributed infrastructure, a **bridge** is a network link whose failure partitions the cluster; an **articulation point** is a router/node whose failure disconnects the graph.

```python
def find_bridges_and_articulation_points(
    n: int, edges: list[tuple[int, int]]
) -> tuple[list[tuple[int, int]], set[int]]:
    """
    Tarjan's DFS algorithm in O(V + E) time.
    Handles disconnected graphs and avoids Python recursion limits via sys.setrecursionlimit
    or iterative DFS when n > 1000.
    """
    adj: list[list[int]] = [[] for _ in range(n)]
    for u, v in edges:
        adj[u].append(v)
        adj[v].append(u)

    disc = [-1] * n
    low = [-1] * n
    timer = 0
    bridges: list[tuple[int, int]] = []
    articulation_points: set[int] = set()

    def dfs(u: int, parent: int) -> None:
        nonlocal timer
        disc[u] = low[u] = timer
        timer += 1
        children = 0

        for v in adj[u]:
            if v == parent:
                continue
            if disc[v] != -1:
                # Back-edge to an ancestor
                low[u] = min(low[u], disc[v])
            else:
                children += 1
                dfs(v, u)
                low[u] = min(low[u], low[v])

                # Bridge condition: no back-edge from v's subtree reaches u or above
                if low[v] > disc[u]:
                    bridges.append((min(u, v), max(u, v)))

                # Articulation point (non-root): subtree cannot bypass u
                if parent != -1 and low[v] >= disc[u]:
                    articulation_points.add(u)

        # Root is an articulation point iff it has 2+ DFS tree children
        if parent == -1 and children > 1:
            articulation_points.add(u)

    for node in range(n):
        if disc[node] == -1:
            dfs(node, -1)

    return bridges, articulation_points
```

### 17.2 Bellman-Ford (FX Arbitrage / Negative-Cycle Detection) & Floyd-Warshall

```python
def bellman_ford(
    n: int, edges: list[tuple[int, int, float]], src: int
) -> tuple[list[float], bool]:
    """
    Returns (distances, has_negative_cycle_reachable_from_src).
    Useful for detecting currency arbitrage (after taking -log(rate) as edge weights).
    """
    inf = float("inf")
    dist = [inf] * n
    dist[src] = 0.0

    # Relax all edges V - 1 times
    for _ in range(n - 1):
        updated = False
        for u, v, w in edges:
            if dist[u] != inf and dist[u] + w < dist[v]:
                dist[v] = dist[u] + w
                updated = True
        if not updated:
            break  # Early exit when converged

    # V-th pass: any further relaxation proves a negative-weight cycle
    for u, v, w in edges:
        if dist[u] != inf and dist[u] + w < dist[v]:
            return dist, True

    return dist, False


def floyd_warshall(n: int, edges: list[tuple[int, int, float]]) -> list[list[float]]:
    """All-pairs shortest paths in O(V^3) time, O(V^2) space."""
    inf = float("inf")
    dist = [[inf] * n for _ in range(n)]
    for i in range(n):
        dist[i][i] = 0.0
    for u, v, w in edges:
        dist[u][v] = min(dist[u][v], w)

    # CRITICAL: `k` (intermediate node) MUST be the outermost loop
    for k in range(n):
        dist_k = dist[k]
        for i in range(n):
            dik = dist[i][k]
            if dik == inf:
                continue
            dist_i = dist[i]
            for j in range(n):
                cand = dik + dist_k[j]
                if cand < dist_i[j]:
                    dist_i[j] = cand
    return dist
```

### 17.3 A* Search with `heapq` (Grid & Spatial Routing)

A* improves on Dijkstra by guiding the search toward the goal using an **admissible heuristic** $h(n) \le \text{true\_cost}(n, \text{goal})$. When $h$ is also **consistent** ($h(u) \le c(u, v) + h(v)$), the first time a node is popped from the min-heap, its shortest path is guaranteed.

```python
import heapq


def astar_grid(
    grid: list[list[int]],
    start: tuple[int, int],
    goal: tuple[int, int],
) -> tuple[int, list[tuple[int, int]]]:
    """
    4-directional A* pathfinding on a binary grid (0 = open, 1 = obstacle).
    Uses Manhattan distance heuristic (admissible & consistent for 4-way movement).
    """
    rows, cols = len(grid), len(grid[0])

    def heuristic(a: tuple[int, int], b: tuple[int, int]) -> int:
        return abs(a[0] - b[0]) + abs(a[1] - b[1])

    g_score: dict[tuple[int, int], int] = {start: 0}
    parent: dict[tuple[int, int], tuple[int, int] | None] = {start: None}
    # Heap entries: (f_score, g_score, node) — tie-breaking on g_score avoids stale pops
    pq: list[tuple[int, int, tuple[int, int]]] = [(heuristic(start, goal), 0, start)]

    while pq:
        _, g, curr = heapq.heappop(pq)
        if g > g_score.get(curr, 10**18):
            continue
        if curr == goal:
            path: list[tuple[int, int]] = []
            node: tuple[int, int] | None = goal
            while node is not None:
                path.append(node)
                node = parent[node]
            path.reverse()
            return g, path

        r, c = curr
        for dr, dc in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nr, nc = r + dr, c + dc
            if 0 <= nr < rows and 0 <= nc < cols and grid[nr][nc] == 0:
                nxt = (nr, nc)
                tentative_g = g + 1
                if tentative_g < g_score.get(nxt, 10**18):
                    g_score[nxt] = tentative_g
                    parent[nxt] = curr
                    f = tentative_g + heuristic(nxt, goal)
                    heapq.heappush(pq, (f, tentative_g, nxt))

    return -1, []
```

---

## 18. Advanced Dynamic Programming: Bitmask DP & Digit DP

### 18.1 Bitmask DP (Traveling Salesperson / Task Assignment, $n \le 20$)

When $n \le 20$, subsets of visited nodes fit in a single integer `mask` ($0 \le \text{mask} < 2^n$). Bitwise operations check membership (`mask & (1 << i)`), add an element (`mask | (1 << i)`), and iterate submasks in $O(3^n)$ total.

```python
def tsp_bitmask(cost: list[list[int]]) -> int:
    """
    Minimum-cost Hamiltonian cycle starting and ending at node 0.
    Time: O(n^2 * 2^n), Space: O(n * 2^n).
    """
    n = len(cost)
    full_mask = (1 << n) - 1
    inf = 10**18
    # dp[mask][u] = min cost to visit `mask` ending at node `u`
    dp = [[inf] * n for _ in range(1 << n)]
    dp[1][0] = 0  # Start at node 0 with mask = 0b0001

    for mask in range(1, 1 << n):
        if not (mask & 1):
            continue  # Must include start node 0
        for u in range(n):
            if dp[mask][u] == inf:
                continue
            curr_cost = dp[mask][u]
            # Iterate only unvisited nodes using bitwise complement
            unvisited = full_mask ^ mask
            while unvisited:
                lsb = unvisited & -unvisited
                v = lsb.bit_length() - 1
                nxt_mask = mask | lsb
                cand = curr_cost + cost[u][v]
                if cand < dp[nxt_mask][v]:
                    dp[nxt_mask][v] = cand
                unvisited ^= lsb

    return min(dp[full_mask][u] + cost[u][0] for u in range(1, n)) if n > 1 else 0
```

### 18.2 Digit DP (Counting Integers with Constraints in $[L, R]$)

Digit DP counts integers in $[0, N]$ satisfying digit-level properties (e.g., no adjacent equal digits, digit sum divisible by $K$) in $O(\text{digits} \times \text{state})$ using `@functools.lru_cache`.

```python
from functools import lru_cache


def count_no_adjacent_equal_digits(high: int) -> int:
    """Count integers in [1, high] with no two adjacent equal digits."""
    digits = [int(ch) for ch in str(high)]
    n = len(digits)

    @lru_cache(maxsize=None)
    def dp(pos: int, prev_digit: int, tight: bool, started: bool) -> int:
        if pos == n:
            return 1 if started else 0

        limit = digits[pos] if tight else 9
        total = 0
        for d in range(0, limit + 1):
            nxt_tight = tight and (d == limit)
            if not started and d == 0:
                # Leading zeros do not count toward adjacent-digit constraints
                total += dp(pos + 1, -1, nxt_tight, False)
            elif d != prev_digit:
                total += dp(pos + 1, d, nxt_tight, True)
        return total

    return dp(0, -1, True, False)
```

---

## 19. Exact & Rolling String Matching: KMP & Rabin-Karp

| Algorithm | Preprocessing | Search Time | Space | Best For |
| :--- | :--- | :--- | :--- | :--- |
| **KMP (Knuth-Morris-Pratt)** | $O(m)$ | $O(n)$ worst-case | $O(m)$ | Guaranteed linear time, streaming text |
| **Rabin-Karp (Rolling Hash)** | $O(m)$ | $O(n + m)$ avg, $O(nm)$ worst | $O(1)$ or $O(k)$ | Multi-pattern search, 2D matrix matching, plagiarism/dedup |

```python
def kmp_search(text: str, pattern: str) -> list[int]:
    """Return all 0-indexed start positions of `pattern` in `text` in O(n + m) time."""
    if not pattern:
        return list(range(len(text) + 1))

    # Build LPS (Longest Proper Prefix which is also Suffix) array
    m = len(pattern)
    lps = [0] * m
    length = 0
    i = 1
    while i < m:
        if pattern[i] == pattern[length]:
            length += 1
            lps[i] = length
            i += 1
        elif length != 0:
            length = lps[length - 1]
        else:
            lps[i] = 0
            i += 1

    # Stream through `text` without ever backing up `ti`
    matches: list[int] = []
    ti = pi = 0
    while ti < len(text):
        if text[ti] == pattern[pi]:
            ti += 1
            pi += 1
            if pi == m:
                matches.append(ti - pi)
                pi = lps[pi - 1]
        elif pi != 0:
            pi = lps[pi - 1]
        else:
            ti += 1
    return matches


def rabin_karp_multi(text: str, patterns: set[str]) -> dict[str, list[int]]:
    """
    Search for multiple equal-length patterns simultaneously using a double rolling hash
    to eliminate birthday-paradox hash collisions.
    """
    if not patterns:
        return {}
    lengths = {len(p) for p in patterns}
    if len(lengths) != 1:
        raise ValueError("All patterns must share the same length for single-pass Rabin-Karp")

    m = next(iter(lengths))
    if m > len(text):
        return {}

    base1, mod1 = 257, 1_000_000_007
    base2, mod2 = 263, 1_000_000_009

    def dual_hash(s: str) -> tuple[int, int]:
        h1 = h2 = 0
        for ch in s:
            code = ord(ch)
            h1 = (h1 * base1 + code) % mod1
            h2 = (h2 * base2 + code) % mod2
        return h1, h2

    targets: dict[tuple[int, int], list[str]] = {}
    for p in patterns:
        targets.setdefault(dual_hash(p), []).append(p)

    pow1 = pow(base1, m - 1, mod1)
    pow2 = pow(base2, m - 1, mod2)
    h1, h2 = dual_hash(text[:m])

    results: dict[str, list[int]] = {p: [] for p in patterns}
    if (h1, h2) in targets:
        substr = text[:m]
        for p in targets[(h1, h2)]:
            if substr == p:
                results[p].append(0)

    for i in range(m, len(text)):
        out_c, in_c = ord(text[i - m]), ord(text[i])
        h1 = ((h1 - out_c * pow1) * base1 + in_c) % mod1
        h2 = ((h2 - out_c * pow2) * base2 + in_c) % mod2
        if (h1, h2) in targets:
            start = i - m + 1
            substr = text[start : i + 1]
            for p in targets[(h1, h2)]:
                if substr == p:
                    results[p].append(start)

    return results
```

---

## 20. Probabilistic & Distributed Algorithms: Reservoir Sampling, Bloom Filters & Consistent Hashing

### 20.1 Reservoir Sampling (Uniform Stream Sampling in $O(1)$ Memory)

How do you sample $k$ items uniformly at random from an unbounded stream of unknown length $N$? Keep the first $k$ items; for the $i$-th item ($i \ge k$, 0-indexed), generate $j = \text{random.randint}(0, i)$ and if $j < k$, replace `reservoir[j]`. Every item has exact probability $k / N$.

```python
import random
from collections.abc import Iterable
from typing import TypeVar

T = TypeVar("T")


def reservoir_sample(stream: Iterable[T], k: int, rng: random.Random | None = None) -> list[T]:
    """Algorithm R: O(n) time, O(k) space uniform random sample."""
    r = rng or random.Random()
    reservoir: list[T] = []
    for idx, item in enumerate(stream):
        if idx < k:
            reservoir.append(item)
        else:
            j = r.randint(0, idx)
            if j < k:
                reservoir[j] = item
    return reservoir
```

### 20.2 Bloom Filter (Space-Efficient Membership with Zero False Negatives)

For $n$ expected items and target false-positive rate $p$:
- Optimal bit array size: $m = -\frac{n \ln p}{(\ln 2)^2}$
- Optimal hash count: $k = \frac{m}{n} \ln 2$

```python
import hashlib
import math


class BloomFilter:
    """Memory-compact Bloom filter using double-hashing (Kirsch-Mitzenmacher optimization)."""

    def __init__(self, expected_items: int, fp_rate: float = 0.01) -> None:
        if expected_items <= 0 or not (0.0 < fp_rate < 1.0):
            raise ValueError("Invalid BloomFilter parameters")
        self.m = max(8, int(-expected_items * math.log(fp_rate) / (math.log(2) ** 2)))
        self.k = max(1, int((self.m / expected_items) * math.log(2)))
        self._bits = bytearray((self.m + 7) // 8)

    def _hashes(self, item: str) -> list[int]:
        digest = hashlib.blake2b(item.encode("utf-8"), digest_size=16).digest()
        h1 = int.from_bytes(digest[:8], "big")
        h2 = int.from_bytes(digest[8:], "big") or 1
        return [(h1 + i * h2) % self.m for i in range(self.k)]

    def add(self, item: str) -> None:
        for bit_idx in self._hashes(item):
            self._bits[bit_idx >> 3] |= 1 << (bit_idx & 7)

    def __contains__(self, item: str) -> bool:
        return all(
            (self._bits[bit_idx >> 3] & (1 << (bit_idx & 7))) != 0
            for bit_idx in self._hashes(item)
        )
```

### 20.3 Consistent Hashing Ring with Virtual Nodes

Naive `hash(key) % N` remaps $\approx \frac{N-1}{N}$ keys whenever a cache node is added or removed (causing a cache stampede). **Consistent Hashing** maps both nodes and keys onto a $2^{32}$ ring; adding/removing a node only remaps $\approx 1/N$ keys. **Virtual nodes** (`vnodes`) prevent hot-spotting across physical servers.

```python
import bisect
import hashlib


class ConsistentHashRing:
    """Consistent hash ring with virtual nodes using O(log(N * vnodes)) lookup."""

    def __init__(self, vnodes_per_node: int = 128) -> None:
        self._vnodes = vnodes_per_node
        self._ring_keys: list[int] = []
        self._ring_nodes: dict[int, str] = {}
        self._nodes: set[str] = set()

    @staticmethod
    def _hash(key: str) -> int:
        return int.from_bytes(hashlib.blake2b(key.encode("utf-8"), digest_size=4).digest(), "big")

    def add_node(self, node: str) -> None:
        if node in self._nodes:
            return
        self._nodes.add(node)
        for v in range(self._vnodes):
            h = self._hash(f"{node}#v{v}")
            if h not in self._ring_nodes:
                bisect.insort(self._ring_keys, h)
                self._ring_nodes[h] = node

    def remove_node(self, node: str) -> None:
        if node not in self._nodes:
            return
        self._nodes.remove(node)
        for v in range(self._vnodes):
            h = self._hash(f"{node}#v{v}")
            if self._ring_nodes.get(h) == node:
                del self._ring_nodes[h]
                idx = bisect.bisect_left(self._ring_keys, h)
                if idx < len(self._ring_keys) and self._ring_keys[idx] == h:
                    self._ring_keys.pop(idx)

    def get_node(self, key: str) -> str:
        if not self._ring_keys:
            raise LookupError("Hash ring is empty")
        h = self._hash(key)
        idx = bisect.bisect_left(self._ring_keys, h)
        if idx == len(self._ring_keys):
            idx = 0  # Wrap around the ring
        return self._ring_nodes[self._ring_keys[idx]]
```

---

## 21. Production War Room: 5 Real-World Python DSA Root-Cause Analyses (RCAs)

### RCA-1: `RecursionError` in Tarjan / DFS on Production Graph of 25,000 Nodes
- **Symptom:** Graph cycle-detection service crashed with `RecursionError: maximum recursion depth exceeded` in production even though unit tests with 50 nodes passed.
- **Root Cause:** CPython's default `sys.getrecursionlimit()` is `1000`. A linear chain of 25,000 nodes exhausts the C call stack.
- **Fix:** Convert DFS to an **explicit stack** with state tracking (`ENTER`/`EXIT`), or raise `sys.setrecursionlimit` only when stack size (`resource.setrlimit`) is bounded. Iterative DFS uses heap memory (`list`) instead of C stack frames.

### RCA-2: `O(N^2)` `list.pop(0)` Stall in Async Event Consumer
- **Symptom:** Message-processing latency spiked from 2 ms to 4.8 seconds whenever the in-memory buffer grew past 50,000 events.
- **Root Cause:** Code used `queue.pop(0)` on a Python `list`. Every `pop(0)` shifts all remaining `PyObject*` pointers left by 8 bytes ($O(N)$), turning a 50k drain into $1.25 \times 10^9$ pointer copies.
- **Fix:** Replace `list` with `collections.deque` (`popleft()` is $O(1)$) or `asyncio.Queue` (backed by `collections.deque`).

### RCA-3: Quadratic String Concatenation in Log Aggregator
- **Symptom:** Batch report generator consumed 100% CPU for 12 minutes on a 40 MB payload.
- **Root Cause:** `report += line + "\n"` inside a loop. In Python, `str` is immutable; when `report` has multiple references or exceeds reallocation slack, repeated `+=` copies the entire string ($O(N^2)$).
- **Fix:** Accumulate chunks in a `list[str]` and call `"\n".join(chunks)` once ($O(N)$), or write to `io.StringIO`.

### RCA-4: Stale Heap Entries Causing `KeyError` / Wrong Dijkstra Distances
- **Symptom:** Route optimizer returned sub-optimal paths after dynamic edge-weight updates.
- **Root Cause:** Developer mutated `(priority, node)` tuples or skipped the `if d > dist[u]: continue` lazy-deletion guard after pushing updated priorities onto `heapq`.
- **Fix:** Never mutate heap items in place; always push a new `(new_dist, node)` entry and discard stale pops via `if d > dist.get(u, inf): continue` (or use a tombstone set for `OrderBook` cancellations).

### RCA-5: `bisect.insort` vs `list.sort()` Misuse in Sliding-Window Median
- **Symptom:** Real-time anomaly detector fell behind Kafka lag during market open.
- **Root Cause:** `bisect.insort` finds the insertion index in $O(\log W)$ but **shifts** elements in $O(W)$, making a sliding window of $W=50,000$ run in $O(N \cdot W)$.
- **Fix:** Use two heaps (max-heap + min-heap with lazy deletion hash map) for $O(N \log W)$ sliding-window median, or `sortedcontainers.SortedList` ($O(\log W)$ amortized).
