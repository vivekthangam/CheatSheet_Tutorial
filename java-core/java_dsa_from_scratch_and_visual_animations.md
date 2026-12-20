[🏠 Home](../README.md) | [📘 DSA Master Guide](../ai-algorithms/dsa_master_guide.md) | [🧩 LeetCode Patterns](../ai-algorithms/leetcode_patterns.md) | [🎯 DSA Scenarios](../scenarios/dsa_scenarios_master_guide.md) | [🎬 Interactive DSA & Sorting Animator](/visualizer)

# Java Data Structures & Algorithms From Scratch — Visual Animations & Production Guide

> **Zero-Magic Mastery:** Every data structure and algorithm in this guide is built from **raw arrays and node pointers** in Java—no `java.util.LinkedList`, `HashMap`, or `PriorityQueue` shortcuts—paired with **step-by-step Mermaid visual diagrams**, **line-by-line comments**, and **32 production & interview scenario Q&As**.

---

## Table of Contents

1. [Detailed Plain-English Explanation (Start Here!)](#detailed-plain-english-explanation-start-here)
2. [Reused Repo DSA Map](#reused-repo-dsa-map)
3. [Linked Lists From Scratch (Singly, Doubly, Circular & LRU Cache)](#linked-lists-from-scratch)
4. [Stack, Queue & Circular Deque From Scratch](#stack-queue--circular-deque-from-scratch)
5. [HashMap & HashSet From Scratch (Buckets, Chaining & Rehashing)](#hashmap--hashset-from-scratch)
6. [Min-Heap & Max-Heap From Scratch (siftUp, siftDown, O(N) Heapify)](#min-heap--max-heap-from-scratch)
7. [Binary Tree & Binary Search Tree (BST) From Scratch](#binary-tree--binary-search-tree-bst-from-scratch)
8. [Advanced Trees: AVL, Red-Black, Trie, Segment Tree & Fenwick Tree](#advanced-trees-avl-red-black-trie-segment-tree--fenwick-tree)
9. [Graphs From Scratch (BFS, DFS, Cycle, Topo, Dijkstra, Bellman-Ford, DSU, Kruskal)](#graphs-from-scratch)
10. [Sorting & Searching Algorithms with Step-by-Step Visual Diagrams](#sorting--searching-algorithms-with-step-by-step-visual-diagrams)
11. [Core Interview Patterns & Problems (Full Java Solutions)](#core-interview-patterns--problems-full-java-solutions)
12. [32 Interview Scenario-Based Q&As (Basic → Senior → Production War Room RCAs)](#32-interview-scenario-based-qas)

---

## Detailed Plain-English Explanation (Start Here!)

If Data Structures and Algorithms (DSA) ever felt abstract, strip away the jargon and picture four everyday objects:

### 1. Arrays vs. Linked Lists — *Bookshelf vs. Treasure Hunt*
- **Array (Contiguous Bookshelf):** Imagine a row of 10 numbered lockers side-by-side (`[0]` through `[9]`). If you want locker #7, you walk straight there in **1 step** ($O(1)$ random access). The catch? If the row is full and you need locker #11, you must rent a brand-new 20-locker wall and move all 10 boxes over ($O(N)$ resize). Inserting into the middle means sliding every box after it down by one.
- **Linked List (Treasure Hunt Clues):** Imagine each item is hidden in a different room, and each room holds **only the item and a sticky note pointing to the next room**. You don't need contiguous space, and adding a room in the middle just means rewriting two sticky notes ($O(1)$ once you're at the spot). The catch? To reach room #7, you *must* start at room #1 and follow 6 clues ($O(N)$ traversal).

### 2. Recursion & The Call Stack — *Nesting Dolls & Sticky Note Pile*
- When a method calls itself, Java pauses the current method, writes down *"where I left off and my local variables"* on a **stack frame** (like a sticky note), and places it on top of the **Call Stack**.
- Every recursive call adds a note on top. When the **base case** is reached (the smallest nesting doll), Java pops the top note, finishes that method, and returns the result to the note underneath.
- **Why does `StackOverflowError` happen?** Because the sticky-note pile has a fixed height (typically ~1 MB per thread). If you forget the base case or recurse 50,000 levels deep on a skewed tree, the pile hits the ceiling.

### 3. Trees & Graphs — *Company Org Chart vs. City Subway Map*
- **Tree (Strict Hierarchy):** Like a company org chart—one CEO at the top (`root`), each manager has direct reports (`children`), and **nobody reports to two bosses** (no cycles). Because there are no loops, you never get lost walking down from the CEO.
- **Graph (City Subway Map):** Stations (`vertices`) connected by tracks (`edges`). Tracks can be two-way (**undirected**) or one-way streets (**directed**), can have distances/tolls (**weights**), and **loops (cycles)** are completely normal. That's why graph traversals (BFS/DFS) always carry a `visited` notebook so you don't ride in circles forever.

### 4. Sorting Tradeoffs — *Card Hand vs. Exam Papers*
- **Insertion Sort:** How you sort playing cards in your hand—pick one card at a time and slide it into its right spot among the cards you already sorted. Blazingly fast on tiny or nearly-sorted lists ($O(N)$ best case), slow on big random piles ($O(N^2)$).
- **Merge Sort:** Split 1,000 exam papers into two stacks of 500, have two TAs sort each half, then **zipper-merge** the two sorted stacks together. Guaranteed $O(N \log N)$ even in the worst case and **stable** (ties keep their original order), at the cost of $O(N)$ extra table space.
- **Quick Sort:** Pick a random pivot score (say 75), throw everything `< 75` to the left and `>= 75` to the right, then repeat on each pile. In-place ($O(\log N)$ stack space) and **CPU-cache friendly**, which is why it's ultra-fast in practice—though a terrible pivot choice degrades it to $O(N^2)$.
- **Counting / Radix Sort:** Instead of comparing papers one-on-one, put 100 labeled bins (`0` to `100`) on the floor and drop each exam into its matching bin. Beats the $O(N \log N)$ comparison barrier ($O(N + K)$), **when keys are bounded integers**.

```mermaid
flowchart LR
    A["Need Fast Lookup by Index?"] -->|Yes| B["Array / ArrayList O(1)"]
    A -->|No| C{"Need Key-Value Lookup?"}
    C -->|Yes| D["HashMap O(1) avg / BST O(log N) ordered"]
    C -->|No| E{"Need Min/Max Priority?"}
    E -->|Yes| F["Binary Heap O(log N) push/pop"]
    E -->|No| G{"Relationships / Paths?"}
    G -->|Hierarchy| H["Tree / Trie / Segment Tree"]
    G -->|Network| I["Graph + BFS / DFS / Dijkstra"]

    style B fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style D fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style F fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style H fill:#14532d,stroke:#4ade80,color:#ffffff
    style I fill:#14532d,stroke:#4ade80,color:#ffffff
```

---

## Reused Repo DSA Map

Use this map to navigate between from-scratch internals, Java's standard library, interview patterns, and production scenarios across this repository:

| Guide | Focus Area | When to Open It |
| :--- | :--- | :--- |
| **This Guide** | From-scratch raw Java implementations, Mermaid animations, 32 RCAs | When you need to build/trace every pointer, rotation, hash bucket, or DP table yourself |
| [Java Collections Internals](java_collection.md) | `ArrayList`, `HashMap`, `ConcurrentHashMap`, `TreeMap` JDK source internals | When comparing your from-scratch code to OpenJDK's production optimizations |
| [DSA Master Guide](../ai-algorithms/dsa_master_guide.md) | Comprehensive algorithm theory, complexity proofs & cheat sheets | For high-level algorithm selection and Big-O reference |
| [LeetCode Patterns](../ai-algorithms/leetcode_patterns.md) | 20+ reusable coding interview templates & problem groupings | When drilling pattern recognition for timed coding rounds |
| [DSA Scenarios Master Guide](../scenarios/dsa_scenarios_master_guide.md) | System-level DSA case studies & architecture tradeoffs | When connecting data structures to real-world backend & distributed systems |
| [Interactive Animator](/visualizer) | Live step-by-step sorting & DSA animations | When you want to watch swaps, pivots, and pointers move in real time |

---

## Linked Lists From Scratch

### Visual Model: Singly vs. Doubly vs. Circular Linked List

```mermaid
flowchart LR
    subgraph SLL["Singly Linked List"]
        direction LR
        S1["10 | next"] --> S2["20 | next"] --> S3["30 | null"]
    end

    subgraph DLL["Doubly Linked List"]
        direction LR
        D0["null"]
        D1["prev | 10 | next"]
        D2["prev | 20 | next"]
        D3["null"]
        D1 -- "prev" --> D0
        D1 -- "next" --> D2
        D2 -- "prev" --> D1
        D2 -- "next" --> D3
    end

    subgraph CLL["Circular Linked List"]
        direction LR
        C1["10 | next"] --> C2["20 | next"] --> C3["30 | next"] --> C1
    end

    style S1 fill:#1e293b,stroke:#38bdf8,color:#ffffff
    style S2 fill:#1e293b,stroke:#38bdf8,color:#ffffff
    style S3 fill:#1e293b,stroke:#38bdf8,color:#ffffff
    style D1 fill:#1e293b,stroke:#a78bfa,color:#ffffff
    style D2 fill:#1e293b,stroke:#a78bfa,color:#ffffff
    style C1 fill:#1e293b,stroke:#34d399,color:#ffffff
    style C2 fill:#1e293b,stroke:#34d399,color:#ffffff
    style C3 fill:#1e293b,stroke:#34d399,color:#ffffff
```

### 1. Singly Linked List (Insert, Delete, Reverse, Floyd Cycle Detection, Merge)

```java
/**
 * From-scratch Singly Linked List with core interview operations:
 * insertFirst, insertLast, deleteByValue, reverseIterative, hasCycle (Floyd), mergeSorted.
 */
public class SinglyLinkedList {

    // Raw node building block: holds integer data and reference to next node
    public static class Node {
        int val;
        Node next;

        Node(int val) {
            this.val = val;
            this.next = null;
        }
    }

    private Node head; // Points to the first node (null if list is empty)
    private int size;  // Tracks element count in O(1)

    // O(1): Prepend a new node at the front
    public void insertFirst(int val) {
        Node newNode = new Node(val); // Allocate new node
        newNode.next = head;          // Point new node to current head
        head = newNode;               // Move head to new node
        size++;
    }

    // O(N): Append a new node at the tail
    public void insertLast(int val) {
        Node newNode = new Node(val);
        if (head == null) {           // Empty list edge case
            head = newNode;
            size++;
            return;
        }
        Node curr = head;
        while (curr.next != null) {   // Walk until the last node
            curr = curr.next;
        }
        curr.next = newNode;          // Link last node to newNode
        size++;
    }

    // O(N): Delete first occurrence of val
    public boolean deleteByValue(int val) {
        if (head == null) return false;       // Nothing to delete
        if (head.val == val) {                // Target is at head
            head = head.next;                 // Bypass old head
            size--;
            return true;
        }
        Node prev = head;
        Node curr = head.next;
        while (curr != null) {
            if (curr.val == val) {
                prev.next = curr.next;        // Unlink curr from chain
                curr.next = null;             // Help GC
                size--;
                return true;
            }
            prev = curr;
            curr = curr.next;
        }
        return false;                         // Value not found
    }

    // O(N) time, O(1) space: Reverse pointers in-place using 3 pointers
    public void reverseIterative() {
        Node prev = null;             // Will become the new tail's next (null)
        Node curr = head;             // Node currently being reversed
        while (curr != null) {
            Node nextTemp = curr.next; // Save next node before overwriting curr.next
            curr.next = prev;          // Reverse the pointer backwards
            prev = curr;               // Advance prev one step forward
            curr = nextTemp;           // Advance curr one step forward
        }
        head = prev;                   // prev now points to the new head
    }

    // O(N) time, O(1) space: Floyd's Tortoise & Hare cycle detection
    public static boolean hasCycle(Node head) {
        if (head == null || head.next == null) return false;
        Node slow = head;             // Moves 1 step per iteration
        Node fast = head;             // Moves 2 steps per iteration
        while (fast != null && fast.next != null) {
            slow = slow.next;
            fast = fast.next.next;
            if (slow == fast) {       // Reference equality: fast lapped slow
                return true;
            }
        }
        return false;                 // fast reached null -> no cycle
    }

    // O(N + M) time, O(1) space: Merge two sorted lists using a dummy sentinel
    public static Node mergeSorted(Node l1, Node l2) {
        Node dummy = new Node(-1);    // Dummy node eliminates head null-checks
        Node tail = dummy;            // Tracks end of merged list

        while (l1 != null && l2 != null) {
            if (l1.val <= l2.val) {
                tail.next = l1;       // Attach smaller node l1
                l1 = l1.next;         // Advance l1
            } else {
                tail.next = l2;       // Attach smaller node l2
                l2 = l2.next;         // Advance l2
            }
            tail = tail.next;         // Advance merged tail
        }
        // Attach whichever list still has remaining nodes
        tail.next = (l1 != null) ? l1 : l2;
        return dummy.next;            // Skip dummy sentinel
    }

    public int size() { return size; }
    public Node getHead() { return head; }
}
```

### 2. Doubly Linked List & Circular Linked List

```java
/**
 * Doubly Linked List with head and tail pointers for O(1) front/back operations.
 */
public class DoublyLinkedList {
    public static class DNode {
        int val;
        DNode prev;
        DNode next;
        DNode(int val) { this.val = val; }
    }

    private DNode head;
    private DNode tail;
    private int size;

    // O(1): Insert at front
    public void addFirst(int val) {
        DNode node = new DNode(val);
        if (head == null) {
            head = tail = node;       // First node is both head and tail
        } else {
            node.next = head;         // New node points forward to old head
            head.prev = node;         // Old head points back to new node
            head = node;              // Update head
        }
        size++;
    }

    // O(1): Insert at back
    public void addLast(int val) {
        DNode node = new DNode(val);
        if (tail == null) {
            head = tail = node;
        } else {
            tail.next = node;         // Old tail points forward to new node
            node.prev = tail;         // New node points back to old tail
            tail = node;              // Update tail
        }
        size++;
    }

    // O(1): Unlink an arbitrary node given its reference
    public void removeNode(DNode node) {
        if (node == null) return;
        if (node.prev != null) node.prev.next = node.next;
        else head = node.next;        // Removing head

        if (node.next != null) node.next.prev = node.prev;
        else tail = node.prev;        // Removing tail

        node.prev = null;             // Clear pointers for GC
        node.next = null;
        size--;
    }

    public int size() { return size; }
}

/**
 * Circular Singly Linked List maintaining a tail pointer.
 * tail.next is always the head, enabling O(1) insertFirst and insertLast.
 */
class CircularLinkedList {
    private static class CNode {
        int val;
        CNode next;
        CNode(int val) { this.val = val; }
    }

    private CNode tail;               // tail.next == head
    private int size;

    // O(1): Insert at front
    public void insertFirst(int val) {
        CNode node = new CNode(val);
        if (tail == null) {
            tail = node;
            tail.next = tail;         // Points to itself
        } else {
            node.next = tail.next;    // New node points to current head
            tail.next = node;         // Tail's next becomes new head
        }
        size++;
    }

    // O(1): Insert at back
    public void insertLast(int val) {
        insertFirst(val);             // Insert after tail (at head position)
        tail = tail.next;             // Advance tail so new node becomes the tail
    }

    // O(1): Remove from front
    public int removeFirst() {
        if (tail == null) throw new IllegalStateException("List is empty");
        CNode head = tail.next;
        int val = head.val;
        if (head == tail) {           // Only one element in list
            tail = null;
        } else {
            tail.next = head.next;    // Bypass old head
        }
        size--;
        return val;
    }

    public int size() { return size; }
}
```

### 3. LRU Cache From Scratch (Doubly Linked List + Raw Open-Chaining Hash Table)

An **LRU (Least Recently Used) Cache** gives $O(1)$ `get` and $O(1)$ `put` by combining:
1. A **Doubly Linked List** with dummy `head` (most recent) and dummy `tail` (least recent).
2. A **Hash Table** mapping `key -> Node` for $O(1)$ node lookup without scanning the list.

#### Side-by-Side: Pseudocode vs. Algorithm Explanation
| Pseudocode (`get` / `put`) | Plain-English Step-by-Step Explanation |
| :--- | :--- |
| `get(key):` `node = map.find(key)` | Look up the exact `Node` pointer in $O(1)$ using the hash bucket array (no linear scan). |
| `if node == null: return -1` | Cache miss — key is not stored. |
| `unlink(node); moveToFront(node)` | Detach `node` from its middle spot (`prev.next = next; next.prev = prev`) and insert right after dummy `head` (now Most Recently Used!). |
| `return node.value` | Return cached value in $O(1)$. |
| `put(key, val):` if key exists | Update `node.value`, then `unlink` + `moveToFront(node)`. |
| `else if size == capacity:` | Evict `lru = tail.prev` (Least Recently Used!), unlink from list, AND remove `lru.key` from hash buckets so memory stays bounded. |
| `node = new Node(key, val)` | Insert right after dummy `head` AND store in hash bucket array (`size++`). |

```mermaid
flowchart LR
    H["Dummy Head (MRU)"] <--> N1["Key: 3 | Val: 30"] <--> N2["Key: 1 | Val: 10"] <--> T["Dummy Tail (LRU)"]
    MAP["Hash Table Buckets"] -. "key 3" .-> N1
    MAP -. "key 1" .-> N2

    style H fill:#14532d,stroke:#4ade80,color:#ffffff
    style T fill:#7f1d1d,stroke:#f87171,color:#ffffff
    style N1 fill:#1e293b,stroke:#38bdf8,color:#ffffff
    style N2 fill:#1e293b,stroke:#38bdf8,color:#ffffff
    style MAP fill:#312e81,stroke:#818cf8,color:#ffffff
```

```java
/**
 * Complete O(1) LRU Cache built from scratch with NO java.util.HashMap or LinkedList.
 * Uses a Doubly Linked List for recency order and a raw bucket array for O(1) key lookup.
 */
public class LRUCacheFromScratch {

    private static class Node {
        int key;
        int value;
        Node prev;      // Doubly-linked list prev
        Node next;      // Doubly-linked list next
        Node hashNext;  // Separate chaining pointer for the internal hash table

        Node(int key, int value) {
            this.key = key;
            this.value = value;
        }
    }

    private final int capacity;
    private int size;
    private final Node head;      // Dummy MRU sentinel
    private final Node tail;      // Dummy LRU sentinel
    private final Node[] buckets; // Raw hash table buckets

    public LRUCacheFromScratch(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("Capacity must be > 0");
        this.capacity = capacity;
        this.size = 0;
        this.head = new Node(-1, -1);
        this.tail = new Node(-1, -1);
        head.next = tail;
        tail.prev = head;
        // Choose power-of-2 bucket count >= 2 * capacity to keep load factor <= 0.5
        int bCap = 1;
        while (bCap < capacity * 2) bCap <<= 1;
        this.buckets = new Node[bCap];
    }

    private int bucketIndex(int key) {
        int h = key ^ (key >>> 16);               // Spread bits
        return h & (buckets.length - 1);          // Fast modulo for power-of-2
    }

    private Node findInBuckets(int key) {
        Node curr = buckets[bucketIndex(key)];
        while (curr != null) {
            if (curr.key == key) return curr;
            curr = curr.hashNext;
        }
        return null;
    }

    private void insertIntoBuckets(Node node) {
        int idx = bucketIndex(node.key);
        node.hashNext = buckets[idx];             // Prepend to bucket chain
        buckets[idx] = node;
    }

    private void removeFromBuckets(Node target) {
        int idx = bucketIndex(target.key);
        Node curr = buckets[idx];
        Node prev = null;
        while (curr != null) {
            if (curr == target) {
                if (prev == null) buckets[idx] = curr.hashNext;
                else prev.hashNext = curr.hashNext;
                curr.hashNext = null;
                return;
            }
            prev = curr;
            curr = curr.hashNext;
        }
    }

    // Add node right after dummy head (Most Recently Used position)
    private void addToFront(Node node) {
        node.next = head.next;
        node.prev = head;
        head.next.prev = node;
        head.next = node;
    }

    // Unlink node from its current position in the doubly linked list
    private void unlink(Node node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    // O(1): Fetch value and promote node to MRU front
    public int get(int key) {
        Node node = findInBuckets(key);
        if (node == null) return -1;
        unlink(node);
        addToFront(node);
        return node.value;
    }

    // O(1): Insert/update key and evict LRU tail if over capacity
    public void put(int key, int value) {
        Node existing = findInBuckets(key);
        if (existing != null) {
            existing.value = value;               // Update value in-place
            unlink(existing);
            addToFront(existing);                 // Promote to MRU
            return;
        }
        if (size == capacity) {
            Node lru = tail.prev;                 // Least Recently Used is right before tail
            unlink(lru);
            removeFromBuckets(lru);
            size--;
        }
        Node fresh = new Node(key, value);
        addToFront(fresh);
        insertIntoBuckets(fresh);
        size++;
    }
}
```

---

## Stack, Queue & Circular Deque From Scratch

### Visual Model: Stack (LIFO) vs. Circular Queue / Deque (Ring Buffer)

```mermaid
flowchart LR
    subgraph STK["Stack (LIFO)"]
        direction TB
        S_TOP["Top -> 30"] --> S_MID["20"] --> S_BOT["10"]
    end

    subgraph RING["Circular Deque Ring Buffer (Capacity = 5)"]
        direction LR
        R0["0: 40"] --> R1["1: 50 (rear)"] --> R2["2: empty"] --> R3["3: empty"] --> R4["4: 10 (front)"] --> R0
    end

    style S_TOP fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style R4 fill:#14532d,stroke:#4ade80,color:#ffffff
    style R1 fill:#7c2d12,stroke:#fb923c,color:#ffffff
```

### 1. Array-Backed Stack & Linked-Node Stack

```java
/**
 * Dynamic Array-Backed Stack (LIFO) with 2x resizing.
 * Amortized O(1) push, O(1) pop, O(1) peek.
 */
public class ArrayStack {
    private int[] data;
    private int top; // Index of next free slot (also equals current size)

    public ArrayStack(int initialCapacity) {
        this.data = new int[Math.max(4, initialCapacity)];
        this.top = 0;
    }

    public void push(int val) {
        if (top == data.length) {
            resize(data.length * 2);      // Double capacity when full
        }
        data[top++] = val;                // Store at top, then increment top
    }

    public int pop() {
        if (isEmpty()) throw new IllegalStateException("Stack underflow");
        return data[--top];               // Decrement top, then return element
    }

    public int peek() {
        if (isEmpty()) throw new IllegalStateException("Stack is empty");
        return data[top - 1];
    }

    public boolean isEmpty() { return top == 0; }
    public int size() { return top; }

    private void resize(int newCap) {
        int[] copy = new int[newCap];
        System.arraycopy(data, 0, copy, 0, top);
        data = copy;
    }
}

/**
 * Linked-Node Stack: zero resizing pauses, strict O(1) worst-case per operation.
 */
class LinkedStack {
    private static class Node {
        int val;
        Node next;
        Node(int val, Node next) { this.val = val; this.next = next; }
    }

    private Node head;
    private int size;

    public void push(int val) {
        head = new Node(val, head);       // New node points to old head
        size++;
    }

    public int pop() {
        if (head == null) throw new IllegalStateException("Stack underflow");
        int val = head.val;
        head = head.next;                 // Advance head to next node
        size--;
        return val;
    }

    public int peek() {
        if (head == null) throw new IllegalStateException("Stack is empty");
        return head.val;
    }

    public boolean isEmpty() { return head == null; }
    public int size() { return size; }
}
```

### 2. Linked-Node Queue & Array Circular Deque

```java
/**
 * Linked-Node Queue (FIFO) with head (dequeue) and tail (enqueue) pointers.
 */
public class LinkedQueue {
    private static class Node {
        int val;
        Node next;
        Node(int val) { this.val = val; }
    }

    private Node head; // Front of queue (dequeue here)
    private Node tail; // Back of queue (enqueue here)
    private int size;

    // O(1): Add element to rear
    public void enqueue(int val) {
        Node node = new Node(val);
        if (tail == null) {
            head = tail = node;           // Queue was empty
        } else {
            tail.next = node;
            tail = node;
        }
        size++;
    }

    // O(1): Remove element from front
    public int dequeue() {
        if (head == null) throw new IllegalStateException("Queue is empty");
        int val = head.val;
        head = head.next;
        if (head == null) tail = null;    // Queue became empty; clear tail too
        size--;
        return val;
    }

    public int peek() {
        if (head == null) throw new IllegalStateException("Queue is empty");
        return head.val;
    }

    public boolean isEmpty() { return size == 0; }
    public int size() { return size; }
}

/**
 * Fixed-Capacity Circular Deque (Double-Ended Queue) using modular wrap-around arithmetic.
 * All 4 operations (insertFront, insertLast, deleteFront, deleteLast) are O(1).
 */
class CircularDeque {
    private final int[] buffer;
    private int front; // Points to current front element
    private int rear;  // Points to next open slot at the back
    private int size;
    private final int capacity;

    public CircularDeque(int capacity) {
        this.capacity = capacity;
        this.buffer = new int[capacity];
        this.front = 0;
        this.rear = 0;
        this.size = 0;
    }

    public boolean insertFront(int value) {
        if (isFull()) return false;
        // Move front backward with wrap-around: (front - 1 + capacity) % capacity
        front = (front - 1 + capacity) % capacity;
        buffer[front] = value;
        size++;
        return true;
    }

    public boolean insertLast(int value) {
        if (isFull()) return false;
        buffer[rear] = value;
        rear = (rear + 1) % capacity;     // Advance rear forward with wrap-around
        size++;
        return true;
    }

    public boolean deleteFront() {
        if (isEmpty()) return false;
        front = (front + 1) % capacity;   // Move front forward
        size--;
        return true;
    }

    public boolean deleteLast() {
        if (isEmpty()) return false;
        rear = (rear - 1 + capacity) % capacity; // Move rear backward
        size--;
        return true;
    }

    public int getFront() {
        if (isEmpty()) throw new IllegalStateException("Deque is empty");
        return buffer[front];
    }

    public int getRear() {
        if (isEmpty()) throw new IllegalStateException("Deque is empty");
        return buffer[(rear - 1 + capacity) % capacity];
    }

    public boolean isEmpty() { return size == 0; }
    public boolean isFull() { return size == capacity; }
}
```

---

## HashMap & HashSet From Scratch

### Visual Model: Separate Chaining, Hash Spreading & 0.75 Load Factor Rehash

```mermaid
flowchart LR
    K["Key: 'alice'"] --> H["hashCode() -> h ^ (h >>> 16)"]
    H --> M["index = h & (capacity - 1)"]
    M --> B0["Bucket 0: null"]
    M --> B1["Bucket 1: ['bob', 42] -> ['alice', 99] -> null"]
    M --> B2["Bucket 2: ['carol', 17] -> null"]
    B1 -. "size > capacity * 0.75" .-> R["Rehash: Allocate 2x Buckets & Re-index"]

    style K fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style B1 fill:#14532d,stroke:#4ade80,color:#ffffff
    style R fill:#7c2d12,stroke:#fb923c,color:#ffffff
```

### 1. Generic `HashMap<K, V>` & `HashSet<E>` From Scratch

```java
import java.util.Objects;

/**
 * From-scratch HashMap<K, V> implementing:
 * - Power-of-2 bucket array
 * - Hash spreading: h ^ (h >>> 16) to mix upper bits into lower bits
 * - Separate chaining via linked Entry nodes
 * - Load factor 0.75 automatic 2x rehashing
 */
public class MyHashMap<K, V> {

    private static class Entry<K, V> {
        final int hash;
        final K key;
        V value;
        Entry<K, V> next;

        Entry(int hash, K key, V value, Entry<K, V> next) {
            this.hash = hash;
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    private static final int DEFAULT_CAPACITY = 16;
    private static final float LOAD_FACTOR = 0.75f;

    private Entry<K, V>[] buckets;
    private int size;
    private int threshold; // Resize when size > threshold

    @SuppressWarnings("unchecked")
    public MyHashMap() {
        this.buckets = (Entry<K, V>[]) new Entry[DEFAULT_CAPACITY];
        this.threshold = (int) (DEFAULT_CAPACITY * LOAD_FACTOR);
        this.size = 0;
    }

    // Spread high-order hash bits into low-order bits (mirrors OpenJDK HashMap.hash)
    private int spreadHash(Object key) {
        if (key == null) return 0;        // Support null key at bucket 0
        int h = key.hashCode();
        return h ^ (h >>> 16);
    }

    // Average O(1): Insert or update key-value pair
    public V put(K key, V value) {
        int hash = spreadHash(key);
        int idx = hash & (buckets.length - 1);

        // 1. Check if key already exists in this bucket's chain
        Entry<K, V> curr = buckets[idx];
        while (curr != null) {
            if (curr.hash == hash && Objects.equals(curr.key, key)) {
                V oldVal = curr.value;
                curr.value = value;       // Overwrite existing value
                return oldVal;
            }
            curr = curr.next;
        }

        // 2. Insert new Entry at head of bucket chain
        buckets[idx] = new Entry<>(hash, key, value, buckets[idx]);
        size++;

        // 3. Rehash if load factor exceeded
        if (size > threshold) {
            rehash();
        }
        return null;
    }

    // Average O(1): Lookup value by key
    public V get(K key) {
        int hash = spreadHash(key);
        int idx = hash & (buckets.length - 1);
        Entry<K, V> curr = buckets[idx];
        while (curr != null) {
            if (curr.hash == hash && Objects.equals(curr.key, key)) {
                return curr.value;
            }
            curr = curr.next;
        }
        return null;
    }

    public boolean containsKey(K key) {
        int hash = spreadHash(key);
        int idx = hash & (buckets.length - 1);
        Entry<K, V> curr = buckets[idx];
        while (curr != null) {
            if (curr.hash == hash && Objects.equals(curr.key, key)) {
                return true;
            }
            curr = curr.next;
        }
        return false;
    }

    // Average O(1): Remove entry by key
    public V remove(K key) {
        int hash = spreadHash(key);
        int idx = hash & (buckets.length - 1);
        Entry<K, V> curr = buckets[idx];
        Entry<K, V> prev = null;

        while (curr != null) {
            if (curr.hash == hash && Objects.equals(curr.key, key)) {
                if (prev == null) buckets[idx] = curr.next;
                else prev.next = curr.next;
                size--;
                return curr.value;
            }
            prev = curr;
            curr = curr.next;
        }
        return null;
    }

    // O(N): Double bucket capacity and re-distribute all entries
    @SuppressWarnings("unchecked")
    private void rehash() {
        Entry<K, V>[] oldBuckets = buckets;
        int newCap = oldBuckets.length << 1;
        Entry<K, V>[] newBuckets = (Entry<K, V>[]) new Entry[newCap];
        int mask = newCap - 1;

        for (Entry<K, V> head : oldBuckets) {
            while (head != null) {
                Entry<K, V> next = head.next; // Save next before relinking
                int newIdx = head.hash & mask;
                head.next = newBuckets[newIdx];
                newBuckets[newIdx] = head;
                head = next;
            }
        }
        this.buckets = newBuckets;
        this.threshold = (int) (newCap * LOAD_FACTOR);
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }
}

/**
 * From-scratch HashSet<E> backed by MyHashMap<E, Object> with a shared dummy sentinel.
 */
class MyHashSet<E> {
    private static final Object PRESENT = new Object();
    private final MyHashMap<E, Object> map = new MyHashMap<>();

    public boolean add(E element) {
        return map.put(element, PRESENT) == null; // True if element was absent
    }

    public boolean contains(E element) {
        return map.containsKey(element);
    }

    public boolean remove(E element) {
        return map.remove(element) == PRESENT;
    }

    public int size() { return map.size(); }
}
```

---

## Min-Heap & Max-Heap From Scratch

### Visual Model: Array-Backed Complete Binary Tree & `siftUp` / `siftDown`

```mermaid
flowchart TD
    subgraph TREE["Min-Heap Tree View"]
        H0["idx 0: 5"] --> H1["idx 1: 12"]
        H0 --> H2["idx 2: 8"]
        H1 --> H3["idx 3: 20"]
        H1 --> H4["idx 4: 15"]
        H2 --> H5["idx 5: 10"]
    end

    subgraph FORMULAS["Index Math (0-based)"]
        direction LR
        F1["parent(i) = (i - 1) / 2"]
        F2["left(i) = 2*i + 1"]
        F3["right(i) = 2*i + 2"]
    end

    style H0 fill:#14532d,stroke:#4ade80,color:#ffffff
    style H1 fill:#1e293b,stroke:#38bdf8,color:#ffffff
    style H2 fill:#1e293b,stroke:#38bdf8,color:#ffffff
```

### Min-Heap & Max-Heap (`siftUp`, `siftDown`, $O(N)$ `heapify`)

```java
import java.util.Arrays;

/**
 * From-scratch Binary Heap supporting both Min-Heap and Max-Heap modes.
 * Includes O(log N) insert/extract, O(1) peek, and O(N) bottom-up Floyd heapify.
 */
public class BinaryHeap {
    private int[] heap;
    private int size;
    private final boolean isMinHeap; // true = Min-Heap, false = Max-Heap

    public BinaryHeap(int capacity, boolean isMinHeap) {
        this.heap = new int[Math.max(4, capacity)];
        this.size = 0;
        this.isMinHeap = isMinHeap;
    }

    // O(N) bottom-up Floyd heapify constructor from an existing unsorted array
    public BinaryHeap(int[] arr, boolean isMinHeap) {
        this.heap = Arrays.copyOf(arr, Math.max(4, arr.length));
        this.size = arr.length;
        this.isMinHeap = isMinHeap;
        // Start from the last non-leaf node: (size / 2) - 1 down to 0
        for (int i = (size / 2) - 1; i >= 0; i--) {
            siftDown(i);
        }
    }

    // Returns true if 'a' has higher priority than 'b'
    private boolean hasHigherPriority(int a, int b) {
        return isMinHeap ? a < b : a > b;
    }

    // O(log N): Insert value and bubble up to restore heap invariant
    public void insert(int val) {
        if (size == heap.length) {
            heap = Arrays.copyOf(heap, heap.length * 2);
        }
        heap[size] = val;
        siftUp(size);
        size++;
    }

    // O(1): Return root without removing
    public int peek() {
        if (size == 0) throw new IllegalStateException("Heap is empty");
        return heap[0];
    }

    // O(log N): Remove and return root (min or max)
    public int extractRoot() {
        if (size == 0) throw new IllegalStateException("Heap is empty");
        int root = heap[0];
        heap[0] = heap[size - 1];        // Move last leaf to root
        size--;
        if (size > 0) siftDown(0);       // Push new root down to proper level
        return root;
    }

    // Bubble element at idx upward until parent has higher or equal priority
    private void siftUp(int idx) {
        while (idx > 0) {
            int parent = (idx - 1) / 2;
            if (hasHigherPriority(heap[idx], heap[parent])) {
                swap(idx, parent);
                idx = parent;
            } else {
                break;                   // Heap property satisfied
            }
        }
    }

    // Push element at idx downward by swapping with the highest-priority child
    private void siftDown(int idx) {
        while (true) {
            int left = 2 * idx + 1;
            int right = 2 * idx + 2;
            int best = idx;

            if (left < size && hasHigherPriority(heap[left], heap[best])) {
                best = left;
            }
            if (right < size && hasHigherPriority(heap[right], heap[best])) {
                best = right;
            }
            if (best == idx) break;      // Both children are lower priority
            swap(idx, best);
            idx = best;
        }
    }

    private void swap(int i, int j) {
        int tmp = heap[i];
        heap[i] = heap[j];
        heap[j] = tmp;
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }
}
```

---

## Binary Tree & Binary Search Tree (BST) From Scratch

### Visual Model: BST 3-Case Deletion (Leaf, 1-Child, 2-Child Inorder Successor)

```mermaid
flowchart LR
    subgraph C3["Case 3: Delete Node 50 (Two Children)"]
        direction TD
        R["50 (Target)"] --> L["30"]
        R --> RT["70"]
        RT --> RL["60 (Inorder Successor)"]
        RT --> RR["80"]
    end

    C3 -- "Replace 50 with 60, then delete leaf 60" --> RES

    subgraph RES["Resulting Valid BST"]
        direction TD
        R2["60"] --> L2["30"]
        R2 --> RT2["70"]
        RT2 --> RR2["80"]
    end

    style R fill:#7f1d1d,stroke:#f87171,color:#ffffff
    style RL fill:#14532d,stroke:#4ade80,color:#ffffff
    style R2 fill:#14532d,stroke:#4ade80,color:#ffffff
```

### Complete BST & Binary Tree Algorithms From Scratch

```java
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Queue;

/**
 * Complete Binary Search Tree & Binary Tree toolkit from scratch:
 * - Insert, Search, 3-Case Delete
 * - Preorder, Inorder, Postorder (both Recursive and Iterative)
 * - Level-Order BFS
 * - Height, Diameter, LCA, Validate BST, Invert, Serialize & Deserialize
 */
public class BinarySearchTree {

    public static class TreeNode {
        int val;
        TreeNode left;
        TreeNode right;

        TreeNode(int val) { this.val = val; }
    }

    private TreeNode root;

    public TreeNode getRoot() { return root; }

    // ======================== 1. INSERT & SEARCH ========================

    public void insert(int val) {
        root = insertRec(root, val);
    }

    private TreeNode insertRec(TreeNode node, int val) {
        if (node == null) return new TreeNode(val);
        if (val < node.val) node.left = insertRec(node.left, val);
        else if (val > node.val) node.right = insertRec(node.right, val);
        // Duplicate values ignored in standard BST
        return node;
    }

    public boolean search(int val) {
        TreeNode curr = root;
        while (curr != null) {
            if (val == curr.val) return true;
            curr = (val < curr.val) ? curr.left : curr.right;
        }
        return false;
    }

    // ======================== 2. 3-CASE DELETE ========================

    public void delete(int val) {
        root = deleteRec(root, val);
    }

    private TreeNode deleteRec(TreeNode node, int val) {
        if (node == null) return null;

        if (val < node.val) {
            node.left = deleteRec(node.left, val);
        } else if (val > node.val) {
            node.right = deleteRec(node.right, val);
        } else {
            // Found target node: handle 3 cases
            // Case 1 & 2: Leaf or single child
            if (node.left == null) return node.right;
            if (node.right == null) return node.left;

            // Case 3: Two children -> find inorder successor (smallest in right subtree)
            TreeNode successor = findMin(node.right);
            node.val = successor.val;                    // Copy successor value
            node.right = deleteRec(node.right, successor.val); // Delete successor
        }
        return node;
    }

    private TreeNode findMin(TreeNode node) {
        while (node.left != null) node = node.left;
        return node;
    }

    // ======================== 3. TRAVERSALS (RECURSIVE & ITERATIVE) ========================

    public void preorderRecursive(TreeNode node, List<Integer> out) {
        if (node == null) return;
        out.add(node.val);
        preorderRecursive(node.left, out);
        preorderRecursive(node.right, out);
    }

    public List<Integer> preorderIterative(TreeNode node) {
        List<Integer> res = new ArrayList<>();
        if (node == null) return res;
        Deque<TreeNode> stack = new ArrayDeque<>();
        stack.push(node);
        while (!stack.isEmpty()) {
            TreeNode curr = stack.pop();
            res.add(curr.val);
            if (curr.right != null) stack.push(curr.right); // Push right first so left pops first
            if (curr.left != null) stack.push(curr.left);
        }
        return res;
    }

    public void inorderRecursive(TreeNode node, List<Integer> out) {
        if (node == null) return;
        inorderRecursive(node.left, out);
        out.add(node.val);
        inorderRecursive(node.right, out);
    }

    public List<Integer> inorderIterative(TreeNode node) {
        List<Integer> res = new ArrayList<>();
        Deque<TreeNode> stack = new ArrayDeque<>();
        TreeNode curr = node;
        while (curr != null || !stack.isEmpty()) {
            while (curr != null) {        // Dive left as far as possible
                stack.push(curr);
                curr = curr.left;
            }
            curr = stack.pop();
            res.add(curr.val);            // Visit node
            curr = curr.right;            // Explore right subtree
        }
        return res;
    }

    public void postorderRecursive(TreeNode node, List<Integer> out) {
        if (node == null) return;
        postorderRecursive(node.left, out);
        postorderRecursive(node.right, out);
        out.add(node.val);
    }

    // Iterative postorder using modified preorder (Root -> Right -> Left) reversed
    public List<Integer> postorderIterative(TreeNode node) {
        ArrayList<Integer> res = new ArrayList<>();
        if (node == null) return res;
        Deque<TreeNode> stack = new ArrayDeque<>();
        stack.push(node);
        while (!stack.isEmpty()) {
            TreeNode curr = stack.pop();
            res.add(curr.val);
            if (curr.left != null) stack.push(curr.left);
            if (curr.right != null) stack.push(curr.right);
        }
        java.util.Collections.reverse(res);
        return res;
    }

    // Level-Order BFS: returns list of levels
    public List<List<Integer>> levelOrderBFS(TreeNode node) {
        List<List<Integer>> levels = new ArrayList<>();
        if (node == null) return levels;
        Queue<TreeNode> q = new ArrayDeque<>();
        q.offer(node);
        while (!q.isEmpty()) {
            int levelSize = q.size();
            List<Integer> level = new ArrayList<>(levelSize);
            for (int i = 0; i < levelSize; i++) {
                TreeNode curr = q.poll();
                level.add(curr.val);
                if (curr.left != null) q.offer(curr.left);
                if (curr.right != null) q.offer(curr.right);
            }
            levels.add(level);
        }
        return levels;
    }

    // ======================== 4. CLASSIC TREE ALGORITHMS ========================

    // Height in edges (empty tree = -1, single node = 0) or nodes (empty = 0)
    public int heightNodes(TreeNode node) {
        if (node == null) return 0;
        return 1 + Math.max(heightNodes(node.left), heightNodes(node.right));
    }

    // Diameter (longest path in edges between any two nodes)
    public int diameter(TreeNode node) {
        int[] maxDiameter = new int[1];
        depthForDiameter(node, maxDiameter);
        return maxDiameter[0];
    }

    private int depthForDiameter(TreeNode node, int[] maxDiameter) {
        if (node == null) return 0;
        int leftH = depthForDiameter(node.left, maxDiameter);
        int rightH = depthForDiameter(node.right, maxDiameter);
        maxDiameter[0] = Math.max(maxDiameter[0], leftH + rightH);
        return 1 + Math.max(leftH, rightH);
    }

    // Lowest Common Ancestor (works for any Binary Tree, not just BST)
    public TreeNode lowestCommonAncestor(TreeNode node, TreeNode p, TreeNode q) {
        if (node == null || node == p || node == q) return node;
        TreeNode left = lowestCommonAncestor(node.left, p, q);
        TreeNode right = lowestCommonAncestor(node.right, p, q);
        if (left != null && right != null) return node; // p and q split across subtrees
        return (left != null) ? left : right;
    }

    // Validate BST using strict (min, max) bounds
    public boolean isValidBST(TreeNode node) {
        return validate(node, Long.MIN_VALUE, Long.MAX_VALUE);
    }

    private boolean validate(TreeNode node, long min, long max) {
        if (node == null) return true;
        if (node.val <= min || node.val >= max) return false;
        return validate(node.left, min, node.val) && validate(node.right, node.val, max);
    }

    // Invert Binary Tree (mirror left and right children)
    public TreeNode invertTree(TreeNode node) {
        if (node == null) return null;
        TreeNode temp = node.left;
        node.left = invertTree(node.right);
        node.right = invertTree(temp);
        return node;
    }

    // Serialize tree to Preorder string with '#' for nulls
    public String serialize(TreeNode node) {
        StringBuilder sb = new StringBuilder();
        serializeHelper(node, sb);
        return sb.toString();
    }

    private void serializeHelper(TreeNode node, StringBuilder sb) {
        if (node == null) {
            sb.append("#,");
            return;
        }
        sb.append(node.val).append(',');
        serializeHelper(node.left, sb);
        serializeHelper(node.right, sb);
    }

    // Deserialize Preorder string back into a TreeNode hierarchy
    public TreeNode deserialize(String data) {
        String[] tokens = data.split(",");
        int[] idx = new int[1]; // Mutable cursor across recursion
        return deserializeHelper(tokens, idx);
    }

    private TreeNode deserializeHelper(String[] tokens, int[] idx) {
        if (idx[0] >= tokens.length || tokens[idx[0]].equals("#")) {
            idx[0]++;
            return null;
        }
        TreeNode node = new TreeNode(Integer.parseInt(tokens[idx[0]++]));
        node.left = deserializeHelper(tokens, idx);
        node.right = deserializeHelper(tokens, idx);
        return node;
    }
}
```

---

## Advanced Trees: AVL, Red-Black, Trie, Segment Tree & Fenwick Tree

### 1. AVL Tree (Self-Balancing BST with LL, RR, LR, RL Rotations)

```mermaid
flowchart LR
    subgraph LL["LL Imbalance -> Right Rotate(z)"]
        direction TD
        Z1["z (BF = +2)"] --> Y1["y (BF = +1)"]
        Y1 --> X1["x"]
    end

    LL -- "Right Rotate(z)" --> LL_FIX

    subgraph LL_FIX["Balanced"]
        direction TD
        Y2["y"] --> X2["x"]
        Y2 --> Z2["z"]
    end

    subgraph LR_CASE["LR Imbalance -> Left(y) then Right(z)"]
        direction TD
        Z3["z (BF = +2)"] --> Y3["y (BF = -1)"]
        Y3 --> X3["x (right child)"]
    end

    style Z1 fill:#7f1d1d,stroke:#f87171,color:#ffffff
    style Y2 fill:#14532d,stroke:#4ade80,color:#ffffff
    style Z3 fill:#7f1d1d,stroke:#f87171,color:#ffffff
```

```java
/**
 * Self-balancing AVL Tree maintaining |height(left) - height(right)| <= 1
 * via LL, RR, LR, and RL rotations in O(log N) per insert.
 */
public class AVLTree {

    private static class Node {
        int val, height;
        Node left, right;
        Node(int val) { this.val = val; this.height = 1; }
    }

    private Node root;

    private int height(Node n) { return (n == null) ? 0 : n.height; }

    private int balanceFactor(Node n) {
        return (n == null) ? 0 : height(n.left) - height(n.right);
    }

    private void updateHeight(Node n) {
        n.height = 1 + Math.max(height(n.left), height(n.right));
    }

    // Right rotation (fixes LL imbalance)
    private Node rightRotate(Node z) {
        Node y = z.left;
        Node t3 = y.right;

        y.right = z;
        z.left = t3;

        updateHeight(z); // Update child z first
        updateHeight(y); // Then new parent y
        return y;
    }

    // Left rotation (fixes RR imbalance)
    private Node leftRotate(Node z) {
        Node y = z.right;
        Node t2 = y.left;

        y.left = z;
        z.right = t2;

        updateHeight(z);
        updateHeight(y);
        return y;
    }

    public void insert(int val) {
        root = insertRec(root, val);
    }

    private Node insertRec(Node node, int val) {
        if (node == null) return new Node(val);

        if (val < node.val) node.left = insertRec(node.left, val);
        else if (val > node.val) node.right = insertRec(node.right, val);
        else return node; // Ignore duplicates

        updateHeight(node);
        int bf = balanceFactor(node);

        // Case 1: Left-Left (LL) -> Single Right Rotate
        if (bf > 1 && val < node.left.val) {
            return rightRotate(node);
        }
        // Case 2: Right-Right (RR) -> Single Left Rotate
        if (bf < -1 && val > node.right.val) {
            return leftRotate(node);
        }
        // Case 3: Left-Right (LR) -> Left Rotate child, then Right Rotate node
        if (bf > 1 && val > node.left.val) {
            node.left = leftRotate(node.left);
            return rightRotate(node);
        }
        // Case 4: Right-Left (RL) -> Right Rotate child, then Left Rotate node
        if (bf < -1 && val < node.right.val) {
            node.right = rightRotate(node.right);
            return leftRotate(node);
        }
        return node;
    }
}
```

### 2. Red-Black Tree (5 Invariants & Insertion Fixup)

A **Red-Black Tree** guarantees $O(\log N)$ height ($h \le 2 \log_2(N + 1)$) with at most **2 rotations** per insert (fewer rotations than AVL, which is why Java's `TreeMap` and `TreeSet` use Red-Black Trees):
1. Every node is either **RED** or **BLACK**.
2. The **root** is always **BLACK**.
3. Every `NIL` leaf is **BLACK**.
4. **No two adjacent RED nodes** (a RED node cannot have a RED parent or RED child).
5. Every path from any node to its descendant `NIL` leaves has the **exact same number of BLACK nodes** (*black-height*).

```java
/**
 * Red-Black Tree supporting O(log N) insertion with parent pointers and color fixup.
 */
public class RedBlackTree {
    private static final boolean RED = true;
    private static final boolean BLACK = false;

    private static class Node {
        int val;
        boolean color;
        Node left, right, parent;
        Node(int val) { this.val = val; this.color = RED; } // New nodes start RED
    }

    private Node root;

    private void leftRotate(Node x) {
        Node y = x.right;
        x.right = y.left;
        if (y.left != null) y.left.parent = x;
        y.parent = x.parent;
        if (x.parent == null) root = y;
        else if (x == x.parent.left) x.parent.left = y;
        else x.parent.right = y;
        y.left = x;
        x.parent = y;
    }

    private void rightRotate(Node y) {
        Node x = y.left;
        y.left = x.right;
        if (x.right != null) x.right.parent = y;
        x.parent = y.parent;
        if (y.parent == null) root = x;
        else if (y == y.parent.right) y.parent.right = x;
        else y.parent.left = x;
        x.right = y;
        y.parent = x;
    }

    public void insert(int val) {
        Node z = new Node(val);
        Node y = null;
        Node x = root;
        while (x != null) {
            y = x;
            if (z.val < x.val) x = x.left;
            else if (z.val > x.val) x = x.right;
            else return; // Ignore duplicate
        }
        z.parent = y;
        if (y == null) root = z;
        else if (z.val < y.val) y.left = z;
        else y.right = z;

        fixInsert(z);
    }

    private void fixInsert(Node z) {
        while (z.parent != null && z.parent.color == RED) {
            Node grand = z.parent.parent;
            if (z.parent == grand.left) {
                Node uncle = grand.right;
                if (uncle != null && uncle.color == RED) {
                    // Case 1: Uncle is RED -> recolor parent, uncle, grandparent
                    z.parent.color = BLACK;
                    uncle.color = BLACK;
                    grand.color = RED;
                    z = grand;
                } else {
                    // Case 2: Triangle (z is right child) -> Left rotate parent
                    if (z == z.parent.right) {
                        z = z.parent;
                        leftRotate(z);
                    }
                    // Case 3: Line (z is left child) -> Recolor & Right rotate grand
                    z.parent.color = BLACK;
                    grand.color = RED;
                    rightRotate(grand);
                }
            } else {
                // Mirror cases when parent is right child of grandparent
                Node uncle = grand.left;
                if (uncle != null && uncle.color == RED) {
                    z.parent.color = BLACK;
                    uncle.color = BLACK;
                    grand.color = RED;
                    z = grand;
                } else {
                    if (z == z.parent.left) {
                        z = z.parent;
                        rightRotate(z);
                    }
                    z.parent.color = BLACK;
                    grand.color = RED;
                    leftRotate(grand);
                }
            }
        }
        root.color = BLACK; // Invariant 2: root is always BLACK
    }
}
```

### 3. Trie (Prefix Tree with Autocomplete)

```java
import java.util.ArrayList;
import java.util.List;

/**
 * Trie (Prefix Tree) for O(L) insert, search, startsWith, and prefix autocomplete.
 */
public class Trie {
    private static class TrieNode {
        TrieNode[] children = new TrieNode[26]; // Lowercase 'a'-'z'
        boolean isEndOfWord;
    }

    private final TrieNode root = new TrieNode();

    public void insert(String word) {
        TrieNode curr = root;
        for (int i = 0; i < word.length(); i++) {
            int idx = word.charAt(i) - 'a';
            if (curr.children[idx] == null) {
                curr.children[idx] = new TrieNode();
            }
            curr = curr.children[idx];
        }
        curr.isEndOfWord = true;
    }

    public boolean search(String word) {
        TrieNode node = findNode(word);
        return node != null && node.isEndOfWord;
    }

    public boolean startsWith(String prefix) {
        return findNode(prefix) != null;
    }

    public List<String> autocomplete(String prefix) {
        List<String> results = new ArrayList<>();
        TrieNode start = findNode(prefix);
        if (start == null) return results;
        dfsCollect(start, new StringBuilder(prefix), results);
        return results;
    }

    private TrieNode findNode(String str) {
        TrieNode curr = root;
        for (int i = 0; i < str.length(); i++) {
            int idx = str.charAt(i) - 'a';
            if (curr.children[idx] == null) return null;
            curr = curr.children[idx];
        }
        return curr;
    }

    private void dfsCollect(TrieNode node, StringBuilder path, List<String> results) {
        if (node.isEndOfWord) results.add(path.toString());
        for (int c = 0; c < 26; c++) {
            if (node.children[c] != null) {
                path.append((char) ('a' + c));
                dfsCollect(node.children[c], path, results);
                path.deleteCharAt(path.length() - 1); // Backtrack
            }
        }
    }
}
```

### 4. Segment Tree (with Lazy Propagation) & Fenwick Tree (BIT)

```java
/**
 * Range-Sum Segment Tree with Lazy Propagation:
 * - O(N) build
 * - O(log N) range add update
 * - O(log N) range sum query
 */
public class LazySegmentTree {
    private final int n;
    private final long[] tree;
    private final long[] lazy;

    public LazySegmentTree(int[] arr) {
        this.n = arr.length;
        this.tree = new long[4 * n];
        this.lazy = new long[4 * n];
        build(arr, 1, 0, n - 1);
    }

    private void build(int[] arr, int node, int start, int end) {
        if (start == end) {
            tree[node] = arr[start];
            return;
        }
        int mid = start + (end - start) / 2;
        build(arr, 2 * node, start, mid);
        build(arr, 2 * node + 1, mid + 1, end);
        tree[node] = tree[2 * node] + tree[2 * node + 1];
    }

    // Push pending lazy updates down to children before descending
    private void pushDown(int node, int start, int end) {
        if (lazy[node] != 0) {
            int mid = start + (end - start) / 2;
            long val = lazy[node];

            tree[2 * node] += val * (mid - start + 1);
            lazy[2 * node] += val;

            tree[2 * node + 1] += val * (end - mid);
            lazy[2 * node + 1] += val;

            lazy[node] = 0; // Clear current node's pending delta
        }
    }

    public void updateRange(int l, int r, long delta) {
        updateRec(1, 0, n - 1, l, r, delta);
    }

    private void updateRec(int node, int start, int end, int l, int r, long delta) {
        if (r < start || end < l) return; // No overlap
        if (l <= start && end <= r) {     // Total overlap: update lazily
            tree[node] += delta * (end - start + 1);
            lazy[node] += delta;
            return;
        }
        pushDown(node, start, end);
        int mid = start + (end - start) / 2;
        updateRec(2 * node, start, mid, l, r, delta);
        updateRec(2 * node + 1, mid + 1, end, l, r, delta);
        tree[node] = tree[2 * node] + tree[2 * node + 1];
    }

    public long queryRange(int l, int r) {
        return queryRec(1, 0, n - 1, l, r);
    }

    private long queryRec(int node, int start, int end, int l, int r) {
        if (r < start || end < l) return 0; // Disjoint
        if (l <= start && end <= r) return tree[node]; // Total overlap
        pushDown(node, start, end);
        int mid = start + (end - start) / 2;
        return queryRec(2 * node, start, mid, l, r)
             + queryRec(2 * node + 1, mid + 1, end, l, r);
    }
}

/**
 * Fenwick Tree / Binary Indexed Tree (BIT):
 * Ultra-compact O(N) space, O(log N) point update & prefix/range sum.
 * Uses 1-based indexing so (i & -i) isolates the lowest set bit.
 */
class FenwickTree {
    private final long[] bit;
    private final int n;

    public FenwickTree(int n) {
        this.n = n;
        this.bit = new long[n + 1];
    }

    // O(log N): Add delta to 0-based index idx
    public void add(int idx, long delta) {
        for (int i = idx + 1; i <= n; i += (i & -i)) {
            bit[i] += delta;
        }
    }

    // O(log N): Sum of elements in [0 .. idx] (0-based)
    public long prefixSum(int idx) {
        long sum = 0;
        for (int i = idx + 1; i > 0; i -= (i & -i)) {
            sum += bit[i];
        }
        return sum;
    }

    // O(log N): Sum of elements in [left .. right] (0-based, inclusive)
    public long rangeSum(int left, int right) {
        if (left == 0) return prefixSum(right);
        return prefixSum(right) - prefixSum(left - 1);
    }
}
```

---

## Graphs From Scratch

### Visual Model: BFS vs. DFS & Dijkstra Shortest-Path Relaxation

```mermaid
flowchart LR
    subgraph GRAPH["Weighted Directed Graph"]
        N0(("0")) -- "w=4" --> N1(("1"))
        N0 -- "w=1" --> N2(("2"))
        N2 -- "w=2" --> N1
        N1 -- "w=1" --> N3(("3"))
        N2 -- "w=5" --> N3
    end

    subgraph DIJK["Dijkstra Relaxation from Node 0"]
        direction TB
        D0["dist = [0, INF, INF, INF]"] --> D1["Pop 0: relax 1(4), 2(1)"]
        D1 --> D2["Pop 2(1): relax 1(1+2=3 < 4!), 3(6)"]
        D2 --> D3["Pop 1(3): relax 3(3+1=4 < 6!)"]
    end

    style N0 fill:#14532d,stroke:#4ade80,color:#ffffff
    style N3 fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
```

### 1. Graph Adjacency List, BFS, DFS, Cycle Detection & Kahn's Topological Sort

```java
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Queue;

/**
 * Graph Toolkit from scratch using raw Adjacency Lists:
 * - BFS & DFS (Recursive + Iterative)
 * - Directed Cycle Detection (3-color: 0=Unvisited, 1=Visiting, 2=Visited)
 * - Undirected Cycle Detection (parent tracking)
 * - Kahn's Topological Sort (BFS with in-degree array)
 */
public class GraphToolkit {

    public static class Edge {
        int to;
        int weight;
        Edge(int to, int weight) { this.to = to; this.weight = weight; }
    }

    private final int V;
    private final List<List<Edge>> adj;

    public GraphToolkit(int vertices) {
        this.V = vertices;
        this.adj = new ArrayList<>(vertices);
        for (int i = 0; i < vertices; i++) {
            adj.add(new ArrayList<>());
        }
    }

    public void addDirectedEdge(int u, int v, int weight) {
        adj.get(u).add(new Edge(v, weight));
    }

    public void addUndirectedEdge(int u, int v, int weight) {
        adj.get(u).add(new Edge(v, weight));
        adj.get(v).add(new Edge(u, weight));
    }

    // O(V + E): Breadth-First Search
    public List<Integer> bfs(int start) {
        List<Integer> order = new ArrayList<>();
        boolean[] visited = new boolean[V];
        Queue<Integer> q = new ArrayDeque<>();

        visited[start] = true;
        q.offer(start);

        while (!q.isEmpty()) {
            int u = q.poll();
            order.add(u);
            for (Edge e : adj.get(u)) {
                if (!visited[e.to]) {
                    visited[e.to] = true;
                    q.offer(e.to);
                }
            }
        }
        return order;
    }

    // O(V + E): Iterative Depth-First Search
    public List<Integer> dfsIterative(int start) {
        List<Integer> order = new ArrayList<>();
        boolean[] visited = new boolean[V];
        Deque<Integer> stack = new ArrayDeque<>();
        stack.push(start);

        while (!stack.isEmpty()) {
            int u = stack.pop();
            if (visited[u]) continue;
            visited[u] = true;
            order.add(u);
            // Push neighbors in reverse so lower-indexed neighbors pop first
            List<Edge> neighbors = adj.get(u);
            for (int i = neighbors.size() - 1; i >= 0; i--) {
                int v = neighbors.get(i).to;
                if (!visited[v]) stack.push(v);
            }
        }
        return order;
    }

    // O(V + E): Directed Cycle Detection using 3-color DFS (0=White, 1=Gray, 2=Black)
    public boolean hasDirectedCycle() {
        int[] state = new int[V];
        for (int i = 0; i < V; i++) {
            if (state[i] == 0 && dfsDirectedCycle(i, state)) {
                return true;
            }
        }
        return false;
    }

    private boolean dfsDirectedCycle(int u, int[] state) {
        state[u] = 1; // Gray: currently on recursion stack
        for (Edge e : adj.get(u)) {
            if (state[e.to] == 1) return true; // Back-edge to ancestor -> Cycle!
            if (state[e.to] == 0 && dfsDirectedCycle(e.to, state)) return true;
        }
        state[u] = 2; // Black: completely explored
        return false;
    }

    // O(V + E): Undirected Cycle Detection using parent tracking
    public boolean hasUndirectedCycle() {
        boolean[] visited = new boolean[V];
        for (int i = 0; i < V; i++) {
            if (!visited[i] && dfsUndirectedCycle(i, -1, visited)) {
                return true;
            }
        }
        return false;
    }

    private boolean dfsUndirectedCycle(int u, int parent, boolean[] visited) {
        visited[u] = true;
        for (Edge e : adj.get(u)) {
            if (!visited[e.to]) {
                if (dfsUndirectedCycle(e.to, u, visited)) return true;
            } else if (e.to != parent) {
                return true; // Visited neighbor that isn't immediate parent -> Cycle!
            }
        }
        return false;
    }

    // O(V + E): Kahn's Algorithm for Topological Sort (returns empty list if cycle exists)
    public List<Integer> topologicalSortKahn() {
        int[] inDegree = new int[V];
        for (int u = 0; u < V; u++) {
            for (Edge e : adj.get(u)) {
                inDegree[e.to]++;
            }
        }

        Queue<Integer> q = new ArrayDeque<>();
        for (int i = 0; i < V; i++) {
            if (inDegree[i] == 0) q.offer(i);
        }

        List<Integer> topo = new ArrayList<>();
        while (!q.isEmpty()) {
            int u = q.poll();
            topo.add(u);
            for (Edge e : adj.get(u)) {
                inDegree[e.to]--;
                if (inDegree[e.to] == 0) q.offer(e.to);
            }
        }
        // If topo.size() < V, a directed cycle prevented all nodes from reaching in-degree 0
        return (topo.size() == V) ? topo : new ArrayList<>();
    }
}
```

### 2. Dijkstra, Bellman-Ford, Union-Find (DSU) & Kruskal's MST

```java
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Shortest Paths & Minimum Spanning Tree from scratch:
 * - Dijkstra using a custom array-backed Min-Heap (no PriorityQueue)
 * - Bellman-Ford with negative-cycle detection
 * - Disjoint Set Union (Path Compression + Union by Rank)
 * - Kruskal's MST
 */
public class GraphShortestPathAndMST {

    // --- Custom Min-Heap for (vertex, distance) pairs ---
    private static class MinDistHeap {
        private int[] vertices;
        private int[] dists;
        private int size;

        MinDistHeap(int cap) {
            vertices = new int[Math.max(16, cap)];
            dists = new int[Math.max(16, cap)];
        }

        void push(int v, int d) {
            if (size == vertices.length) {
                vertices = Arrays.copyOf(vertices, vertices.length * 2);
                dists = Arrays.copyOf(dists, dists.length * 2);
            }
            vertices[size] = v;
            dists[size] = d;
            siftUp(size++);
        }

        int[] pop() {
            int[] top = new int[]{vertices[0], dists[0]};
            size--;
            vertices[0] = vertices[size];
            dists[0] = dists[size];
            if (size > 0) siftDown(0);
            return top;
        }

        boolean isEmpty() { return size == 0; }

        private void siftUp(int i) {
            while (i > 0) {
                int p = (i - 1) / 2;
                if (dists[i] < dists[p]) { swap(i, p); i = p; }
                else break;
            }
        }

        private void siftDown(int i) {
            while (true) {
                int l = 2 * i + 1, r = 2 * i + 2, best = i;
                if (l < size && dists[l] < dists[best]) best = l;
                if (r < size && dists[r] < dists[best]) best = r;
                if (best == i) break;
                swap(i, best);
                i = best;
            }
        }

        private void swap(int i, int j) {
            int tv = vertices[i]; vertices[i] = vertices[j]; vertices[j] = tv;
            int td = dists[i]; dists[i] = dists[j]; dists[j] = td;
        }
    }

    // O((V + E) log V): Dijkstra's Algorithm (non-negative weights only)
    public static int[] dijkstra(int V, List<List<GraphToolkit.Edge>> adj, int src) {
        int[] dist = new int[V];
        Arrays.fill(dist, Integer.MAX_VALUE);
        dist[src] = 0;

        MinDistHeap pq = new MinDistHeap(V);
        pq.push(src, 0);

        while (!pq.isEmpty()) {
            int[] curr = pq.pop();
            int u = curr[0], d = curr[1];
            if (d > dist[u]) continue; // Skip stale entry

            for (GraphToolkit.Edge e : adj.get(u)) {
                if (dist[u] != Integer.MAX_VALUE && dist[u] + e.weight < dist[e.to]) {
                    dist[e.to] = dist[u] + e.weight;
                    pq.push(e.to, dist[e.to]);
                }
            }
        }
        return dist;
    }

    // O(V * E): Bellman-Ford (supports negative weights; returns null if negative cycle)
    public static int[] bellmanFord(int V, int[][] edges, int src) {
        // Each edge in edges[] is {u, v, weight}
        int[] dist = new int[V];
        Arrays.fill(dist, Integer.MAX_VALUE);
        dist[src] = 0;

        // Relax all edges V - 1 times
        for (int i = 0; i < V - 1; i++) {
            boolean changed = false;
            for (int[] e : edges) {
                int u = e[0], v = e[1], w = e[2];
                if (dist[u] != Integer.MAX_VALUE && dist[u] + w < dist[v]) {
                    dist[v] = dist[u] + w;
                    changed = true;
                }
            }
            if (!changed) break; // Early exit optimization
        }

        // V-th pass: if any edge can still relax, a negative-weight cycle exists
        for (int[] e : edges) {
            int u = e[0], v = e[1], w = e[2];
            if (dist[u] != Integer.MAX_VALUE && dist[u] + w < dist[v]) {
                return null; // Negative cycle detected
            }
        }
        return dist;
    }

    // --- Disjoint Set Union (Union-Find) with Path Compression & Union by Rank ---
    public static class UnionFind {
        private final int[] parent;
        private final int[] rank;
        private int components;

        public UnionFind(int n) {
            parent = new int[n];
            rank = new int[n];
            components = n;
            for (int i = 0; i < n; i++) parent[i] = i;
        }

        // Amortized O(alpha(N)) ~ O(1)
        public int find(int x) {
            if (parent[x] != x) {
                parent[x] = find(parent[x]); // Path compression
            }
            return parent[x];
        }

        public boolean union(int a, int b) {
            int rootA = find(a);
            int rootB = find(b);
            if (rootA == rootB) return false; // Already connected (would form cycle)

            if (rank[rootA] < rank[rootB]) {
                parent[rootA] = rootB;
            } else if (rank[rootA] > rank[rootB]) {
                parent[rootB] = rootA;
            } else {
                parent[rootB] = rootA;
                rank[rootA]++;
            }
            components--;
            return true;
        }

        public int getComponents() { return components; }
    }

    // O(E log E): Kruskal's Minimum Spanning Tree
    public static int kruskalMST(int V, int[][] edges) {
        // edges[i] = {u, v, weight}
        Arrays.sort(edges, Comparator.comparingInt(e -> e[2]));
        UnionFind uf = new UnionFind(V);
        int mstWeight = 0;
        int edgesUsed = 0;

        for (int[] e : edges) {
            if (uf.union(e[0], e[1])) {
                mstWeight += e[2];
                edgesUsed++;
                if (edgesUsed == V - 1) break;
            }
        }
        return (edgesUsed == V - 1) ? mstWeight : -1; // -1 if graph is disconnected
    }
}
```

---

## Sorting & Searching Algorithms with Step-by-Step Visual Diagrams

### Master Comparison Table

| Algorithm | Best | Average | Worst | Extra Space | Stable? | In-Place? | Best Use Case |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Bubble Sort** | $O(N)$ | $O(N^2)$ | $O(N^2)$ | $O(1)$ | Yes | Yes | Teaching / tiny nearly-sorted arrays |
| **Selection Sort** | $O(N^2)$ | $O(N^2)$ | $O(N^2)$ | $O(1)$ | No | Yes | Minimizing number of memory writes ($O(N)$ swaps) |
| **Insertion Sort** | $O(N)$ | $O(N^2)$ | $O(N^2)$ | $O(1)$ | Yes | Yes | Small arrays ($N \le 32$) or nearly-sorted streams (used inside TimSort) |
| **Merge Sort** | $O(N \log N)$ | $O(N \log N)$ | $O(N \log N)$ | $O(N)$ | Yes | No | Linked lists, external sorting, guaranteed worst-case + stability |
| **Quick Sort** | $O(N \log N)$ | $O(N \log N)$ | $O(N^2)$ | $O(\log N)$ | No | Yes | General-purpose in-memory primitive sorting (high cache locality) |
| **Heap Sort** | $O(N \log N)$ | $O(N \log N)$ | $O(N \log N)$ | $O(1)$ | No | Yes | Strict $O(1)$ space + guaranteed $O(N \log N)$ worst-case |
| **Counting Sort** | $O(N + K)$ | $O(N + K)$ | $O(N + K)$ | $O(N + K)$ | Yes | No | Bounded integer keys where range $K = O(N)$ |
| **Radix Sort (LSD)** | $O(d(N + B))$ | $O(d(N + B))$ | $O(d(N + B))$ | $O(N + B)$ | Yes | No | Fixed-width integers / strings ($d$ digits, base $B$) |
| **Binary Search** | $O(1)$ | $O(\log N)$ | $O(\log N)$ | $O(1)$ | N/A | Yes | Sorted arrays, lower/upper bounds, monotonic answer spaces |

> Watch these algorithms animate live in the [Interactive DSA & Sorting Animator](/visualizer).

---

### 1. Bubble Sort, Selection Sort & Insertion Sort

```mermaid
flowchart LR
    subgraph BUB["Bubble Sort Pass 1 on [5, 1, 4, 2]"]
        direction LR
        B1["[5, 1, 4, 2] -> swap 5,1"] --> B2["[1, 5, 4, 2] -> swap 5,4"] --> B3["[1, 4, 5, 2] -> swap 5,2"] --> B4["[1, 4, 2 | 5] (5 locked)"]
    end

    subgraph SEL["Selection Sort Step 1 on [5, 1, 4, 2]"]
        direction LR
        S1["Scan min in [5, 1, 4, 2] -> min=1"] --> S2["Swap idx 0 & min -> [1 | 5, 4, 2]"]
    end

    subgraph INS["Insertion Sort Step 3 on [1, 4, 5 | 2]"]
        direction LR
        I1["key = 2"] --> I2["Shift 5, 4 right -> [1, _, 4, 5]"] --> I3["Insert 2 -> [1, 2, 4, 5]"]
    end

    style B4 fill:#14532d,stroke:#4ade80,color:#ffffff
    style S2 fill:#14532d,stroke:#4ade80,color:#ffffff
    style I3 fill:#14532d,stroke:#4ade80,color:#ffffff
```

```java
public class ElementarySorts {

    // Bubble Sort with early-exit flag: O(N) best case when already sorted
    public static void bubbleSort(int[] arr) {
        int n = arr.length;
        for (int i = 0; i < n - 1; i++) {
            boolean swapped = false;
            for (int j = 0; j < n - 1 - i; j++) {
                if (arr[j] > arr[j + 1]) {
                    swap(arr, j, j + 1);
                    swapped = true;
                }
            }
            if (!swapped) break; // Array is already sorted
        }
    }

    // Selection Sort: finds minimum in unsorted suffix and performs at most N-1 swaps
    public static void selectionSort(int[] arr) {
        int n = arr.length;
        for (int i = 0; i < n - 1; i++) {
            int minIdx = i;
            for (int j = i + 1; j < n; j++) {
                if (arr[j] < arr[minIdx]) {
                    minIdx = j;
                }
            }
            if (minIdx != i) {
                swap(arr, i, minIdx);
            }
        }
    }

    // Insertion Sort: shifts larger elements right and inserts key into sorted prefix
    public static void insertionSort(int[] arr) {
        for (int i = 1; i < arr.length; i++) {
            int key = arr[i];
            int j = i - 1;
            while (j >= 0 && arr[j] > key) {
                arr[j + 1] = arr[j];
                j--;
            }
            arr[j + 1] = key;
        }
    }

    private static void swap(int[] arr, int i, int j) {
        int t = arr[i];
        arr[i] = arr[j];
        arr[j] = t;
    }
}
```

---

### 2. Merge Sort (Divide & Zipper-Merge)

#### Side-by-Side: Pseudocode vs. Algorithm Explanation
| Pseudocode (`mergeSort`) | Plain-English Step-by-Step Explanation |
| :--- | :--- |
| `if l >= r: return` | Base case: a 1-element slice is already sorted. |
| `mid = l + (r - l) / 2` | Overflow-safe midpoint (avoids `(l + r)` overflowing Java `int`). |
| `mergeSort(a, l, mid); mergeSort(a, mid+1, r)` | Recursively sort left half and right half (`log2(N)` levels deep). |
| `while i <= mid and j <= r:` | Compare front of left half vs front of right half; pick smaller (`<=` preserves **stability**!). |
| `copy remaining left / right` | Drain whichever half still has leftover elements, then copy `tmp` back into `a[l..r]`. |

```mermaid
flowchart TD
    M0["[38, 27, 43, 3]"] --> M1["[38, 27]"]
    M0 --> M2["[43, 3]"]
    M1 --> M3["[38]"]
    M1 --> M4["[27]"]
    M2 --> M5["[43]"]
    M2 --> M6["[3]"]
    M3 --> R1["Merge -> [27, 38]"]
    M4 --> R1
    M5 --> R2["Merge -> [3, 43]"]
    M6 --> R2
    R1 --> R3["Final Merge -> [3, 27, 38, 43]"]
    R2 --> R3

    style M0 fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style R3 fill:#14532d,stroke:#4ade80,color:#ffffff
```

```java
public class MergeSort {

    public static void mergeSort(int[] arr) {
        if (arr == null || arr.length <= 1) return;
        int[] temp = new int[arr.length]; // Single reusable auxiliary buffer
        sort(arr, temp, 0, arr.length - 1);
    }

    private static void sort(int[] arr, int[] temp, int left, int right) {
        if (left >= right) return;
        int mid = left + (right - left) / 2;
        sort(arr, temp, left, mid);
        sort(arr, temp, mid + 1, right);
        merge(arr, temp, left, mid, right);
    }

    private static void merge(int[] arr, int[] temp, int left, int mid, int right) {
        System.arraycopy(arr, left, temp, left, right - left + 1);
        int i = left;      // Pointer for left half
        int j = mid + 1;   // Pointer for right half
        int k = left;      // Write pointer in arr

        while (i <= mid && j <= right) {
            if (temp[i] <= temp[j]) { // '<=' preserves stability!
                arr[k++] = temp[i++];
            } else {
                arr[k++] = temp[j++];
            }
        }
        while (i <= mid) {
            arr[k++] = temp[i++];
        }
        // Remaining right-half elements are already in place in arr
    }
}
```

---

### 3. Quick Sort (Lomuto & Hoare Partitioning)

```mermaid
flowchart LR
    Q0["Array: [4, 7, 2, 5, 1, 3] | Pivot = 3 (last)"] --> Q1["i = -1; scan j=0..4"]
    Q1 --> Q2["2 <= 3: swap(7,2) -> [4, 2, 7, 5, 1, 3]? Wait: 4>3, 7>3, 2<=3 -> swap(4,2) -> [2, 7, 4, 5, 1, 3]"]
    Q2 --> Q3["1 <= 3: swap(7,1) -> [2, 1, 4, 5, 7, 3]"]
    Q3 --> Q4["Final swap(i+1, high) -> [2, 1 | 3 | 5, 7, 4]"]

    style Q0 fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style Q4 fill:#14532d,stroke:#4ade80,color:#ffffff
```

```java
public class QuickSort {

    // Lomuto Partition: easy to reason about; places pivot at final sorted index
    public static void quickSortLomuto(int[] arr, int low, int high) {
        if (low >= high) return;
        int p = lomutoPartition(arr, low, high);
        quickSortLomuto(arr, low, p - 1);
        quickSortLomuto(arr, p + 1, high);
    }

    private static int lomutoPartition(int[] arr, int low, int high) {
        // Randomized pivot swap avoids O(N^2) on already-sorted inputs
        int randIdx = low + (int) (Math.random() * (high - low + 1));
        swap(arr, randIdx, high);

        int pivot = arr[high];
        int i = low - 1; // Boundary of elements <= pivot
        for (int j = low; j < high; j++) {
            if (arr[j] <= pivot) {
                i++;
                swap(arr, i, j);
            }
        }
        swap(arr, i + 1, high);
        return i + 1;
    }

    // Hoare Partition: ~3x fewer swaps than Lomuto; pivot is NOT guaranteed at index j
    public static void quickSortHoare(int[] arr, int low, int high) {
        if (low >= high) return;
        int split = hoarePartition(arr, low, high);
        quickSortHoare(arr, low, split);
        quickSortHoare(arr, split + 1, high);
    }

    private static int hoarePartition(int[] arr, int low, int high) {
        int pivot = arr[low + (high - low) / 2];
        int i = low - 1;
        int j = high + 1;
        while (true) {
            do { i++; } while (arr[i] < pivot);
            do { j--; } while (arr[j] > pivot);
            if (i >= j) return j;
            swap(arr, i, j);
        }
    }

    private static void swap(int[] arr, int i, int j) {
        int t = arr[i]; arr[i] = arr[j]; arr[j] = t;
    }
}
```

---

### 4. Heap Sort, Counting Sort & Radix Sort

```mermaid
flowchart LR
    subgraph HEAP_S["Heap Sort (Max-Heap)"]
        direction LR
        HS1["Build Max-Heap O(N)"] --> HS2["Swap root arr[0] with end arr[i]"] --> HS3["siftDown(0, heapSize=i)"]
    end

    subgraph RADIX["Radix Sort (LSD Base 10)"]
        direction LR
        R1["Sort by 1s digit"] --> R2["Sort by 10s digit (stable!)"] --> R3["Sort by 100s digit"]
    end

    style HS1 fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style R3 fill:#14532d,stroke:#4ade80,color:#ffffff
```

```java
import java.util.Arrays;

public class LinearAndHeapSorts {

    // O(N log N) time, O(1) space: In-place Heap Sort using Max-Heap
    public static void heapSort(int[] arr) {
        int n = arr.length;
        // 1. Build Max-Heap in O(N)
        for (int i = n / 2 - 1; i >= 0; i--) {
            siftDown(arr, n, i);
        }
        // 2. Repeatedly extract max to the end of the array
        for (int end = n - 1; end > 0; end--) {
            int tmp = arr[0];
            arr[0] = arr[end];
            arr[end] = tmp;
            siftDown(arr, end, 0); // Restore Max-Heap on reduced prefix [0 .. end-1]
        }
    }

    private static void siftDown(int[] arr, int heapSize, int i) {
        while (true) {
            int left = 2 * i + 1;
            int right = 2 * i + 2;
            int largest = i;
            if (left < heapSize && arr[left] > arr[largest]) largest = left;
            if (right < heapSize && arr[right] > arr[largest]) largest = right;
            if (largest == i) break;
            int tmp = arr[i]; arr[i] = arr[largest]; arr[largest] = tmp;
            i = largest;
        }
    }

    // O(N + K) Stable Counting Sort (supports negative numbers via min-offset)
    public static void countingSort(int[] arr) {
        if (arr.length <= 1) return;
        int min = arr[0], max = arr[0];
        for (int v : arr) {
            if (v < min) min = v;
            if (v > max) max = v;
        }
        int range = max - min + 1;
        int[] count = new int[range];
        int[] output = new int[arr.length];

        for (int v : arr) count[v - min]++;
        for (int i = 1; i < range; i++) count[i] += count[i - 1]; // Prefix sums

        // Iterate right-to-left to preserve stability
        for (int i = arr.length - 1; i >= 0; i--) {
            int idx = arr[i] - min;
            output[--count[idx]] = arr[i];
        }
        System.arraycopy(output, 0, arr, 0, arr.length);
    }

    // O(d * (N + 10)) LSD Radix Sort for non-negative integers
    public static void radixSort(int[] arr) {
        if (arr.length <= 1) return;
        int max = Arrays.stream(arr).max().getAsInt();
        for (int exp = 1; max / exp > 0; exp *= 10) {
            countingSortByDigit(arr, exp);
        }
    }

    private static void countingSortByDigit(int[] arr, int exp) {
        int n = arr.length;
        int[] output = new int[n];
        int[] count = new int[10];

        for (int v : arr) count[(v / exp) % 10]++;
        for (int i = 1; i < 10; i++) count[i] += count[i - 1];

        for (int i = n - 1; i >= 0; i--) {
            int digit = (arr[i] / exp) % 10;
            output[--count[digit]] = arr[i];
        }
        System.arraycopy(output, 0, arr, 0, n);
    }
}
```

---

### 5. Binary Search Variants (Exact, Lower Bound, Upper Bound, Rotated Sorted Array)

```mermaid
flowchart LR
    BS0["[2, 5, 8, 8, 8, 12, 16] | target = 8"] --> BS1["Exact Match: returns any index with 8 (e.g. 3)"]
    BS0 --> BS2["Lower Bound (>= 8): returns first index = 2"]
    BS0 --> BS3["Upper Bound (> 8): returns first index > 8 = 5"]

    style BS0 fill:#1e3a5f,stroke:#60a5fa,color:#ffffff
    style BS2 fill:#14532d,stroke:#4ade80,color:#ffffff
    style BS3 fill:#7c2d12,stroke:#fb923c,color:#ffffff
```

```java
public class BinarySearchVariants {

    // 1. Classic Exact Match: returns index or -1
    public static int binarySearchExact(int[] arr, int target) {
        int lo = 0, hi = arr.length - 1;
        while (lo <= hi) {
            int mid = lo + (hi - lo) / 2; // Prevents (lo + hi) integer overflow
            if (arr[mid] == target) return mid;
            if (arr[mid] < target) lo = mid + 1;
            else hi = mid - 1;
        }
        return -1;
    }

    // 2. Lower Bound: first index i where arr[i] >= target (returns arr.length if all < target)
    public static int lowerBound(int[] arr, int target) {
        int lo = 0, hi = arr.length;
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;
            if (arr[mid] < target) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    // 3. Upper Bound: first index i where arr[i] > target
    public static int upperBound(int[] arr, int target) {
        int lo = 0, hi = arr.length;
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;
            if (arr[mid] <= target) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    // 4. Search in Rotated Sorted Array (no duplicates), e.g., [4, 5, 6, 7, 0, 1, 2]
    public static int searchRotated(int[] nums, int target) {
        int lo = 0, hi = nums.length - 1;
        while (lo <= hi) {
            int mid = lo + (hi - lo) / 2;
            if (nums[mid] == target) return mid;

            // At least one half [lo..mid] or [mid..hi] is strictly sorted
            if (nums[lo] <= nums[mid]) {
                if (target >= nums[lo] && target < nums[mid]) hi = mid - 1;
                else lo = mid + 1;
            } else {
                if (target > nums[mid] && target <= nums[hi]) lo = mid + 1;
                else hi = mid - 1;
            }
        }
        return -1;
    }
}
```

---

## Core Interview Patterns & Problems (Full Java Solutions)

### 1. Two Pointers (Container With Most Water, 3Sum, Trapping Rain Water)

```java
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TwoPointersPatterns {

    // O(N) time, O(1) space: Container With Most Water
    public static int maxArea(int[] height) {
        int left = 0, right = height.length - 1;
        int best = 0;
        while (left < right) {
            int width = right - left;
            int minH = Math.min(height[left], height[right]);
            best = Math.max(best, width * minH);
            // Move the shorter wall inward; moving the taller wall can never increase minH
            if (height[left] < height[right]) left++;
            else right--;
        }
        return best;
    }

    // O(N^2) time, O(1) extra space: 3Sum (unique triplets summing to 0)
    public static List<List<Integer>> threeSum(int[] nums) {
        Arrays.sort(nums);
        List<List<Integer>> res = new ArrayList<>();
        for (int i = 0; i < nums.length - 2; i++) {
            if (i > 0 && nums[i] == nums[i - 1]) continue; // Deduplicate anchor
            if (nums[i] > 0) break;                        // Sorted: sum cannot reach 0
            int lo = i + 1, hi = nums.length - 1;
            while (lo < hi) {
                int sum = nums[i] + nums[lo] + nums[hi];
                if (sum == 0) {
                    res.add(Arrays.asList(nums[i], nums[lo], nums[hi]));
                    while (lo < hi && nums[lo] == nums[lo + 1]) lo++;
                    while (lo < hi && nums[hi] == nums[hi - 1]) hi--;
                    lo++;
                    hi--;
                } else if (sum < 0) {
                    lo++;
                } else {
                    hi--;
                }
            }
        }
        return res;
    }

    // O(N) time, O(1) space: Trapping Rain Water
    public static int trapRainWater(int[] height) {
        int left = 0, right = height.length - 1;
        int leftMax = 0, rightMax = 0, water = 0;
        while (left < right) {
            if (height[left] <= height[right]) {
                leftMax = Math.max(leftMax, height[left]);
                water += leftMax - height[left];
                left++;
            } else {
                rightMax = Math.max(rightMax, height[right]);
                water += rightMax - height[right];
                right--;
            }
        }
        return water;
    }
}
```

### 2. Sliding Window (Longest Substring Without Repeating, Minimum Window Substring)

```java
import java.util.Arrays;

public class SlidingWindowPatterns {

    // O(N) time, O(1) space (ASCII 128): Longest Substring Without Repeating Characters
    public static int lengthOfLongestSubstring(String s) {
        int[] lastSeen = new int[128];
        Arrays.fill(lastSeen, -1);
        int left = 0, best = 0;
        for (int right = 0; right < s.length(); right++) {
            char c = s.charAt(right);
            if (lastSeen[c] >= left) {
                left = lastSeen[c] + 1; // Jump left past previous occurrence
            }
            lastSeen[c] = right;
            best = Math.max(best, right - left + 1);
        }
        return best;
    }

    // O(|S| + |T|) time, O(1) space: Minimum Window Substring
    public static String minWindow(String s, String t) {
        if (s.length() < t.length()) return "";
        int[] need = new int[128];
        for (int i = 0; i < t.length(); i++) need[t.charAt(i)]++;

        int required = t.length();
        int left = 0, bestLen = Integer.MAX_VALUE, bestStart = 0;

        for (int right = 0; right < s.length(); right++) {
            char rc = s.charAt(right);
            if (need[rc] > 0) required--;
            need[rc]--;

            while (required == 0) {
                if (right - left + 1 < bestLen) {
                    bestLen = right - left + 1;
                    bestStart = left;
                }
                char lc = s.charAt(left++);
                need[lc]++;
                if (need[lc] > 0) required++; // Window is no longer valid
            }
        }
        return (bestLen == Integer.MAX_VALUE) ? "" : s.substring(bestStart, bestStart + bestLen);
    }
}
```

### 3. Monotonic Stack (Next Greater Element, Daily Temperatures, Largest Rectangle)

```java
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public class MonotonicStackPatterns {

    // O(N): Next Greater Element to the right for each index (-1 if none)
    public static int[] nextGreaterElement(int[] nums) {
        int n = nums.length;
        int[] res = new int[n];
        Arrays.fill(res, -1);
        Deque<Integer> stack = new ArrayDeque<>(); // Stores indices in decreasing value order

        for (int i = 0; i < n; i++) {
            while (!stack.isEmpty() && nums[i] > nums[stack.peek()]) {
                res[stack.pop()] = nums[i];
            }
            stack.push(i);
        }
        return res;
    }

    // O(N): Daily Temperatures (days until warmer temperature)
    public static int[] dailyTemperatures(int[] temps) {
        int n = temps.length;
        int[] ans = new int[n];
        Deque<Integer> stack = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            while (!stack.isEmpty() && temps[i] > temps[stack.peek()]) {
                int prevIdx = stack.pop();
                ans[prevIdx] = i - prevIdx;
            }
            stack.push(i);
        }
        return ans;
    }

    // O(N): Largest Rectangle in Histogram
    public static int largestRectangleArea(int[] heights) {
        int n = heights.length;
        Deque<Integer> stack = new ArrayDeque<>(); // Increasing height indices
        int maxArea = 0;

        for (int i = 0; i <= n; i++) {
            int currH = (i == n) ? 0 : heights[i]; // Sentinel 0 flushes stack at end
            while (!stack.isEmpty() && currH < heights[stack.peek()]) {
                int h = heights[stack.pop()];
                int leftBoundary = stack.isEmpty() ? -1 : stack.peek();
                int width = i - leftBoundary - 1;
                maxArea = Math.max(maxArea, h * width);
            }
            stack.push(i);
        }
        return maxArea;
    }
}
```

### 4. Backtracking (Subsets, Permutations, N-Queens)

```java
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class BacktrackingPatterns {

    // O(N * 2^N): Generate all subsets (power set)
    public static List<List<Integer>> subsets(int[] nums) {
        List<List<Integer>> res = new ArrayList<>();
        backtrackSubsets(nums, 0, new ArrayList<>(), res);
        return res;
    }

    private static void backtrackSubsets(int[] nums, int start, List<Integer> path, List<List<Integer>> res) {
        res.add(new ArrayList<>(path));
        for (int i = start; i < nums.length; i++) {
            path.add(nums[i]);
            backtrackSubsets(nums, i + 1, path, res);
            path.remove(path.size() - 1); // Undo choice
        }
    }

    // O(N * N!): Generate all permutations of distinct integers
    public static List<List<Integer>> permute(int[] nums) {
        List<List<Integer>> res = new ArrayList<>();
        boolean[] used = new boolean[nums.length];
        backtrackPermute(nums, used, new ArrayList<>(), res);
        return res;
    }

    private static void backtrackPermute(int[] nums, boolean[] used, List<Integer> path, List<List<Integer>> res) {
        if (path.size() == nums.length) {
            res.add(new ArrayList<>(path));
            return;
        }
        for (int i = 0; i < nums.length; i++) {
            if (used[i]) continue;
            used[i] = true;
            path.add(nums[i]);
            backtrackPermute(nums, used, path, res);
            path.remove(path.size() - 1);
            used[i] = false;
        }
    }

    // O(N!): N-Queens using O(1) conflict arrays for columns and both diagonals
    public static List<List<String>> solveNQueens(int n) {
        List<List<String>> solutions = new ArrayList<>();
        char[][] board = new char[n][n];
        for (char[] row : board) Arrays.fill(row, '.');

        boolean[] cols = new boolean[n];
        boolean[] diag1 = new boolean[2 * n]; // row - col + n
        boolean[] diag2 = new boolean[2 * n]; // row + col

        placeQueen(0, n, board, cols, diag1, diag2, solutions);
        return solutions;
    }

    private static void placeQueen(int row, int n, char[][] board,
                                   boolean[] cols, boolean[] diag1, boolean[] diag2,
                                   List<List<String>> solutions) {
        if (row == n) {
            List<String> snap = new ArrayList<>(n);
            for (char[] r : board) snap.add(new String(r));
            solutions.add(snap);
            return;
        }
        for (int col = 0; col < n; col++) {
            int d1 = row - col + n;
            int d2 = row + col;
            if (cols[col] || diag1[d1] || diag2[d2]) continue;

            board[row][col] = 'Q';
            cols[col] = diag1[d1] = diag2[d2] = true;
            placeQueen(row + 1, n, board, cols, diag1, diag2, solutions);
            board[row][col] = '.';
            cols[col] = diag1[d1] = diag2[d2] = false;
        }
    }
}
```

### 5. Dynamic Programming (0/1 Knapsack, LIS, LCS, Coin Change, Edit Distance)

```java
import java.util.Arrays;

public class DynamicProgrammingPatterns {

    // 1. 0/1 Knapsack (1D space-optimized): O(N * W) time, O(W) space
    public static int knapsack01(int[] weights, int[] values, int capacity) {
        int[] dp = new int[capacity + 1];
        for (int i = 0; i < weights.length; i++) {
            // Iterate capacity BACKWARDS so each item is used at most once
            for (int w = capacity; w >= weights[i]; w--) {
                dp[w] = Math.max(dp[w], dp[w - weights[i]] + values[i]);
            }
        }
        return dp[capacity];
    }

    // 2. Longest Increasing Subsequence (Patience Sorting + Binary Search): O(N log N)
    public static int lengthOfLIS(int[] nums) {
        int[] tails = new int[nums.length];
        int size = 0;
        for (int x : nums) {
            int lo = 0, hi = size;
            while (lo < hi) {
                int mid = lo + (hi - lo) / 2;
                if (tails[mid] < x) lo = mid + 1;
                else hi = mid;
            }
            tails[lo] = x;
            if (lo == size) size++;
        }
        return size;
    }

    // 3. Longest Common Subsequence (LCS): O(M * N) time, O(M * N) space
    public static int longestCommonSubsequence(String a, String b) {
        int m = a.length(), n = b.length();
        int[][] dp = new int[m + 1][n + 1];
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (a.charAt(i - 1) == b.charAt(j - 1)) {
                    dp[i][j] = 1 + dp[i - 1][j - 1];
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }
        return dp[m][n];
    }

    // 4. Coin Change (Unbounded Knapsack - fewest coins): O(N * amount) time, O(amount) space
    public static int coinChange(int[] coins, int amount) {
        int[] dp = new int[amount + 1];
        Arrays.fill(dp, amount + 1); // Sentinel "infinity"
        dp[0] = 0;
        for (int coin : coins) {
            // Iterate FORWARDS because each coin can be reused unlimited times
            for (int a = coin; a <= amount; a++) {
                dp[a] = Math.min(dp[a], dp[a - coin] + 1);
            }
        }
        return (dp[amount] > amount) ? -1 : dp[amount];
    }

    // 5. Edit Distance (Levenshtein): O(M * N) time & space
    public static int minEditDistance(String word1, String word2) {
        int m = word1.length(), n = word2.length();
        int[][] dp = new int[m + 1][n + 1];
        for (int i = 0; i <= m; i++) dp[i][0] = i;
        for (int j = 0; j <= n; j++) dp[0][j] = j;

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (word1.charAt(i - 1) == word2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1]; // No edit needed
                } else {
                    dp[i][j] = 1 + Math.min(
                        dp[i - 1][j - 1],                 // Replace
                        Math.min(dp[i - 1][j], dp[i][j - 1]) // Delete or Insert
                    );
                }
            }
        }
        return dp[m][n];
    }
}
```

---

## 32 Interview Scenario-Based Q&As

### Basic (Fundamentals & Data Structure Selection)

**Q1. You need to store 1 million user IDs and perform frequent `contains(id)` checks. Should you use an `ArrayList` or a `HashSet`?**
> **Answer:** Use a `HashSet`. `ArrayList.contains()` scans linearly in $O(N)$ (up to 1,000,000 comparisons per lookup), whereas `HashSet` computes `hashCode()`, jumps directly to the bucket, and checks in $O(1)$ average time. If memory is ultra-tight and the IDs are static, sort an `int[]` once ($O(N \log N)$) and use `binarySearch` ($O(\log N)$) to avoid object-wrapper boxing overhead.

**Q2. Why is `ArrayList` faster than `LinkedList` even for many middle insertions in modern CPUs?**
> **Answer:** CPU **cache locality**. `ArrayList` stores elements contiguously in a single array, so hardware prefetchers load whole 64-byte cache lines into L1/L2 cache, and `System.arraycopy` uses vectorized SIMD instructions. `LinkedList` scatters `Node` objects across the heap, causing a cache miss on almost every pointer hop during traversal—plus 24–32 bytes of per-node object overhead.

**Q3. When would you actually choose a `LinkedList` (or `ArrayDeque`) over an `ArrayList`?**
> **Answer:** Choose `ArrayDeque` (a circular array) for Queue/Stack/Deque workloads—it beats `LinkedList` in both speed and memory. Use a custom Doubly Linked List only when you hold a direct reference to a middle node (e.g., an **LRU Cache**) and must unlink/move it in $O(1)$ without shifting elements.

**Q4. Why does Binary Search write `mid = lo + (hi - lo) / 2` instead of `(lo + hi) / 2`?**
> **Answer:** Integer overflow. If `lo` and `hi` are large positive `int` values (e.g., `lo = 1_500_000_000`, `hi = 2_000_000_000`), `lo + hi` overflows `Integer.MAX_VALUE` (`2,147,483,647`) and wraps negative, causing `ArrayIndexOutOfBoundsException`. `lo + (hi - lo) / 2` (or `(lo + hi) >>> 1`) is overflow-safe.

**Q5. What is the difference between a Stack's `StackOverflowError` and a Heap's `OutOfMemoryError`?**
> **Answer:** `StackOverflowError` happens when the **call stack** exceeds its thread stack limit (e.g., `-Xss1m`), usually due to missing base cases or deep recursion (like DFS on a 100,000-node skewed linked list). `OutOfMemoryError: Java heap space` happens when live objects allocated with `new` exceed `-Xmx` and GC cannot reclaim enough space.

**Q6. Why is QuickSort preferred over MergeSort for sorting `int[]` primitives, while MergeSort/TimSort is preferred for `Object[]`?**
> **Answer:** Primitives have no identity, so **stability** doesn't matter; QuickSort (specifically Dual-Pivot QuickSort in `Arrays.sort(int[])`) sorts in-place ($O(\log N)$ stack) with superior cache locality. For `Object[]`, stability matters (e.g., sorting employees by department then preserving name order) and comparisons can be expensive, so TimSort (a hybrid Merge + Insertion Sort) minimizes comparisons and preserves order.

**Q7. Why does our from-scratch `BinaryHeap` build a heap in $O(N)$ instead of $O(N \log N)$?**
> **Answer:** Inserting $N$ elements one by one via `siftUp` takes $O(N \log N)$ because half the nodes are at the bottom level and may travel $\log N$ levels up. Bottom-up Floyd `heapify` calls `siftDown` from `(N/2 - 1)` down to `0`: half the nodes are leaves (0 work), a quarter move at most 1 level, an eighth at most 2, forming the convergent geometric series $\sum_{h=0}^{\log N} \frac{N}{2^{h+1}} \cdot h = O(N)$.

**Q8. How does a `HashSet` guarantee uniqueness if two different objects produce the exact same `hashCode()`?**
> **Answer:** `hashCode()` only selects the bucket. Inside that bucket's chain, `HashSet` (backed by `HashMap`) checks `Objects.equals(existingKey, newKey)`. Two unequal objects with the same `hashCode()` simply coexist in the same bucket (a hash collision).

---

### Intermediate (Complexity, Tradeoffs & Edge Cases)

**Q9. What happens if you mutate a field used in `hashCode()` after inserting an object into a `HashMap`?**
> **Answer:** The key becomes **lost (orphaned)** in the map! Its `Entry` remains in the old bucket computed from the original `hashCode()`, but future `get(key)` or `remove(key)` calls compute the *new* `hashCode()` and look in a different bucket, returning `null`. Always use immutable keys (like `String`, `Integer`, or immutable `record`s).

**Q10. Why does our `MyHashMap` use `h ^ (h >>> 16)` before masking with `buckets.length - 1`?**
> **Answer:** Because `buckets.length` is a power of 2 (e.g., 16, mask `0x0F`), `hash & (cap - 1)` only looks at the **lowest 4 bits** of `hashCode()`. If keys have hashes that differ only in their upper bits (common with pointers or aligned integers), they all collide into bucket 0! XORing the upper 16 bits into the lower 16 bits (`h ^ (h >>> 16)`) spreads entropy across the mask bits.

**Q11. When does Dijkstra's algorithm fail, and why can't you just add a constant `+C` to all edge weights to make them non-negative?**
> **Answer:** Dijkstra fails with **negative edge weights** because it greedily locks a vertex's distance once popped, assuming future paths can only add $\ge 0$. Adding a constant `+C` to every edge does *not* preserve shortest paths because a path with 5 edges gets `+5C` while a path with 2 edges gets `+2C`, unfairly penalizing longer-hop paths. Use **Bellman-Ford** instead.

**Q12. Compare AVL Trees vs. Red-Black Trees. Why did `java.util.TreeMap` choose Red-Black?**
> **Answer:** AVL trees are more strictly balanced ($|BF| \le 1$, max height $\approx 1.44 \log N$), making **lookups slightly faster**, but insertions/deletions can trigger up to $O(\log N)$ rotations on delete. Red-Black trees allow slightly looser height ($\le 2 \log N$) in exchange for **at most 2 rotations on insert and 3 on delete**, making write-heavy workloads faster—ideal for general-purpose `TreeMap`/`TreeSet`.

**Q13. Why does 0/1 Knapsack 1D DP iterate capacity `w` backwards, while Unbounded Knapsack (Coin Change) iterates forwards?**
> **Answer:** Iterating `w` **backwards** (`capacity` down to `weight[i]`) ensures `dp[w - weight[i]]` still holds the value from the *previous* item row, so item `i` can be picked **at most once**. Iterating **forwards** reads `dp[a - coin]` that may already include `coin` from the current iteration, allowing **unlimited reuse** of the same coin.

**Q14. How do you detect a cycle in a Directed Graph vs. an Undirected Graph?**
> **Answer:** In an **Undirected Graph**, a simple `visited[]` array plus passing `parent` suffices: seeing a visited neighbor that isn't `parent` means a cycle. In a **Directed Graph**, seeing a visited node is *not* enough (think of a diamond `A -> B -> D` and `A -> C -> D`); you need **3 states** (`0 = Unvisited`, `1 = On Current DFS Stack`, `2 = Finished`). A cycle exists only if you hit a node in state `1`.

**Q15. When should you use a Fenwick Tree (BIT) instead of a Segment Tree?**
> **Answer:** Use a **Fenwick Tree** for point updates + prefix/range sums (or XOR): it uses $N+1$ longs (4x less memory than Segment Tree's $4N$), has tiny constant factors, and takes 15 lines of code. Use a **Segment Tree** when you need **range updates with lazy propagation** or non-invertible range queries like **range `min` / `max`** (where `prefixMax(r) - prefixMax(l-1)` doesn't work).

**Q16. In `MergeSort`, why did we allocate a single `int[] temp = new int[arr.length]` upfront instead of allocating inside `merge()`?**
> **Answer:** Allocating `new int[right - left + 1]` inside every recursive `merge()` call creates $O(N)$ short-lived arrays across $O(N)$ calls, hammering the JVM young-gen allocator and causing unnecessary GC pressure. Reusing one pre-allocated `temp` buffer keeps total auxiliary allocation to a single array.

---

### Senior (Concurrency, Cache Locality, Scale & Memory Layout)

**Q17. Why does `HashMap` in Java 8+ convert long bucket chains into Red-Black Trees at threshold 8 (`TREEIFY_THRESHOLD = 8`)?**
> **Answer:** Under normal hashing, Poisson distribution says a bucket hitting length 8 happens with probability $< 10^{-7}$. If it happens, it's either a terrible `hashCode()` or a **HashDoS attack**. Converting the linked list (worst-case $O(N)$) into a Red-Black Tree bounds worst-case lookup to $O(\log N)$ while keeping small buckets lightweight.

**Q18. How do you make an LRU Cache thread-safe without wrapping every `get()` in a global `synchronized` lock?**
> **Answer:** A global lock serializes `get()` because `get()` mutates the doubly linked list (promoting the node to MRU). Production caches (like **Caffeine**) avoid this by: (1) **Striped/Segmented locking** across $K$ independent shards, or (2) **Lock-free ring buffers** that batch access events asynchronously and replay list promotions on a single/try-locked drain thread, keeping `get()` reads mostly non-blocking.

**Q19. Why does a Trie consume huge amounts of memory in Java, and how do you optimize it in production?**
> **Answer:** A naive `TrieNode` with `TrieNode[26]` (or `TrieNode[128]`) allocates a full array of object references at *every* character, even if only 1 child is non-null—wasting 90%+ of RAM on nulls and object headers. Production systems use **Radix Trees (Compressed Tries)** to merge single-child chains into one edge, or **Double-Array Tries / HashMap children** for sparse alphabets.

**Q20. In a distributed system, why is `hash(key) % N` disastrous when scaling cache nodes from $N$ to $N+1$?**
> **Answer:** Changing $N \to N+1$ changes `hash(key) % N` for almost **100% of keys**, triggering a massive cache miss storm (thundering herd) against the database. **Consistent Hashing** (mapping both nodes and keys onto a $[0, 2^{32}-1]$ ring with virtual nodes) ensures only $\approx \frac{1}{N}$ of keys move when a node is added or removed.

**Q21. You have 100 GB of 64-bit integers on disk and only 4 GB of RAM. How do you sort them?**
> **Answer:** **External Merge Sort**:
> 1. Stream 2 GB chunks into RAM, sort each chunk in-place with QuickSort, and write 50 sorted run files to disk.
> 2. Perform a **50-way k-merge** using a **Min-Heap** of size 50 (holding the current head element + file reader buffer from each run), streaming the merged output sequentially to disk.

**Q22. Why is `ArrayDeque` faster than `java.util.Stack` in Java?**
> **Answer:** `java.util.Stack` extends `Vector`, meaning **every single `push()` and `pop()` acquires a `synchronized` monitor lock**, even in single-threaded code. `ArrayDeque` is unsynchronized, backed by a power-of-2 circular array, and avoids both lock overhead and `LinkedList` node allocations.

**Q23. How can `QuickSort` (Lomuto or Hoare) still hit `StackOverflowError` on pathological inputs, and how do production libraries prevent it?**
> **Answer:** Worst-case partitioning (e.g., always picking the min/max pivot) creates $O(N)$ recursion depth, overflowing the call stack for $N = 10^5$. Production **Introsort** (C++ `std::sort`) and Dual-Pivot QuickSort prevent this by: (1) recursing on the **smaller** partition first and using **tail-call iteration** for the larger half (bounding stack depth to $O(\log N)$), and (2) falling back to **HeapSort** if recursion depth exceeds $2 \log_2 N$.

**Q24. How do you find the $K$-th largest element in a stream of 1 billion numbers without storing all 1 billion?**
> **Answer:** Maintain a **Min-Heap of fixed size $K$**. For each incoming number `x`: if `heap.size() < K`, `insert(x)`; else if `x > heap.peek()`, `extractRoot()` and `insert(x)`. At any moment, `heap.peek()` is the $K$-th largest element in $O(1)$ space ($O(K)$) and $O(N \log K)$ total time.

---

### Production War Room RCAs (Root Cause Analyses)

**Q25. [RCA] An e-commerce API's p99 latency spiked from 12 ms to 4.5 seconds right after a marketing campaign launched. Thread dumps show 200 threads stuck inside `HashMap.get()` on a custom `OrderKey` class. What happened?**
> **Root Cause:** `OrderKey` had a buggy `hashCode()` (e.g., returning a constant or hashing only `merchantId`, and the campaign was for a single top merchant). Millions of keys landed in **one bucket**. Even worse, `OrderKey` did not implement `Comparable`, or all keys had equal hashes in an older runtime/high-churn map, turning $O(1)$ lookups into $O(N)$ linear scans and burning 100% CPU.
> **Fix:** Fix `OrderKey.hashCode()` to combine all `equals()` fields (`Objects.hash(merchantId, orderId)`) and implement `Comparable<OrderKey>` so treeified buckets stay $O(\log N)$.

**Q26. [RCA] A microservice processing graph dependencies crashed in production with `StackOverflowError` only for one enterprise tenant, while all other tenants succeeded.**
> **Root Cause:** The service used **recursive DFS** to run topological sort / cycle detection. The enterprise tenant uploaded a linear dependency chain of 35,000 tasks (`T1 -> T2 -> ... -> T35000`), exceeding the JVM's default 1 MB thread stack (~8,000–12,000 frames).
> **Fix:** Replace recursive DFS with **Kahn's iterative BFS** (`Queue` + `inDegree[]`) or an **iterative stack-based DFS** (`ArrayDeque`), which allocates on the heap and handles millions of nodes safely.

**Q27. [RCA] A payment gateway's in-memory `LinkedBlockingQueue` (unbounded) caused a cascading `OutOfMemoryError` and 30-second GC Stop-The-World pauses during a downstream database slowdown.**
> **Root Cause:** An **unbounded queue** absorbs traffic spikes silently when consumers slow down, growing to millions of queued `Node` objects. Not only does it exhaust heap (`-Xmx`), but linked nodes promote to Old Gen and create millions of pointer edges for G1/ZGC to trace.
> **Fix:** Use a **bounded ring-buffer queue** (`ArrayBlockingQueue` or LMAX Disruptor) with explicit backpressure (reject with `429 Too Many Requests` / shed load) when full.

**Q28. [RCA] A real-time leaderboard service using `TreeMap<Integer, List<User>>` experienced high GC pause times and lock contention at 50k writes/sec.**
> **Root Cause:** `TreeMap` allocates a heap `Entry` object per score update and requires global synchronization (`Collections.synchronizedSortedMap`) for thread safety. Under 50k writes/sec, threads block on the single lock and churn young-gen `Entry` nodes.
> **Fix:** Switch to a **ConcurrentSkipListMap** for lock-free concurrent ordered access, or shard/batch updates with a **bucketed Fenwick Tree / Redis Sorted Set** when scores are bounded integers.

**Q29. [RCA] A batch job sorting 50 million records with a custom `Comparator` threw `IllegalArgumentException: Comparison method violates its general contract` in `Arrays.sort()` / `Collections.sort()`.**
> **Root Cause:** TimSort enforces strict weak ordering (transitivity, antisymmetry, reflexivity). The custom comparator used `return (int) (a.timestamp - b.timestamp)` (overflowing `int`!) or compared floating-point `NaN`s inconsistently, breaking transitivity (`A < B < C < A`).
> **Fix:** Always use `Long.compare(a.timestamp, b.timestamp)` or `Comparator.comparingLong(...)`—never subtract two numbers inside a comparator.

**Q30. [RCA] An autocomplete service built on a `Trie` OOM-killed its 4 GB Kubernetes pod when dictionary size grew from 200k to 2M phrases.**
> **Root Cause:** Each `TrieNode` allocated a `TrieNode[128]` array (~512+ bytes per node). With ~15M nodes across 2M phrases, raw array overhead alone exceeded 7.5 GB!
> **Fix:** Compact the Trie into a **Radix Tree (Compressed Trie)** or **Finite State Transducer (FST)**, or store children in a small sorted `char[]` + `TrieNode[]` pair for nodes with few branches.

**Q31. [RCA] A routing engine using Dijkstra's algorithm returned `Integer.MAX_VALUE` (or negative overflow distances!) for valid paths after a partner added "promotional discount" edges.**
> **Root Cause:** Promotional discounts were modeled as **negative edge weights** (`-5`), violating Dijkstra's non-negative invariant—and `dist[u] + e.weight` overflowed `Integer.MAX_VALUE` when `dist[u]` wasn't guarded.
> **Fix:** Switch to **Bellman-Ford** (or SPFA) if negative weights are valid without negative cycles, or remodel discounts as non-negative transformed potentials (Johnson's / A* heuristic) and always guard `dist[u] != Integer.MAX_VALUE`.

**Q32. [RCA] A caching layer's `LRU` eviction started evicting hot items unexpectedly, dropping cache hit rate from 96% to 41% every night at 02:00 UTC.**
> **Root Cause:** At 02:00 UTC, an analytics batch job ran a **full table scan** through the API, touching 500k cold keys once and flushing the entire LRU cache (**scan resistance failure**).
> **Fix:** Replace pure LRU with **W-TinyLFU** (used in Caffeine) or **2Q / Segmented LRU**, where newly seen items enter a small probationary/admission window and must prove frequency before evicting hot items in the protected main space.
