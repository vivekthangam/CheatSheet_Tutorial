# ⚛️ Module 01: React 19 Ecosystem — State, Routing, Forms & Testing

| [🧭 Roadmap](00_README_frontend_roadmap.md) | [⚛️ React Core Guide](../frontend-web/react_master_guide.md) | [🅰️ Module 02: Angular Ecosystem](02_angular_ecosystem_signals_rxjs_ngrx_testing.md) | [▲ Next.js & RSC](../frontend-web/nextjs_rsc_master_guide.md) | [📘 TypeScript Guide](../frontend-web/typescript_master_guide.md) |
| --- | --- | --- | --- | --- |

A production-grade engineering guide to the **modern React 19 ecosystem**—covering React 19's concurrent primitives and Server Components, client state (`useState`/`useReducer` vs **Zustand** vs **Redux Toolkit**), server state (**TanStack Query v5**), routing (**React Router v7**), schema-driven forms (**React Hook Form + Zod**), and full-stack-mocked testing (**Vitest + React Testing Library + MSW**). Every topic contrasts **Without-Library** vs **With-Library**, dives into engine internals, and culminates in **6 War Room RCAs** and an **E-Commerce Admin & Analytics Dashboard**.

---

## 1. Detailed Plain-English Explanation (Start Here!)

React itself is intentionally small: it only knows how to turn data into UI components and update the browser DOM efficiently. To build a real enterprise application, you assemble four specialized tools around React. Here is what each one does in plain English:

1. **React 19 Core (The Rendering Engine):**
   Think of React as a smart restaurant kitchen. When an order (state) changes, React doesn't tear down the whole dining room. Using **Fiber**, it breaks work into tiny interruptible tasks so typing in a search box never freezes while a heavy chart renders. React 19 adds built-in helpers for form submissions (`useActionState`), instant fake-it-till-it-saves UI (`useOptimistic`), and **Server Components** that run on the server and ship zero JavaScript to the browser.
2. **Client State (`useState`, `useReducer`, Zustand, Redux Toolkit):**
   **Client state** is data that *only exists in the user's browser*—like "is the sidebar collapsed?", "which rows are checked?", or "what items are in the local draft cart?".
   - `useState` / `useReducer` live inside a single component.
   - **Zustand** is a tiny, zero-boilerplate shared store—like a lightweight global notebook any component can read from.
   - **Redux Toolkit (RTK)** is an enterprise-grade state machine with strict action logs, time-travel debugging, and predictable reducers for massive teams.
3. **Server State (TanStack Query):**
   **Server state** is *not* owned by the browser—it is a **cached snapshot** of data that lives in your backend database (like `/api/orders` or `/api/products`). Unlike client state, server state goes stale the moment another user edits a record! **TanStack Query** acts like an intelligent browser-side cache: it deduplicates identical API calls, remembers data for `staleTime`, refreshes quietly in the background, and rolls back optimistic UI updates if the server returns an error.
4. **Routing (React Router v7):**
   In a Single-Page Application (SPA), clicking a link doesn't download a new HTML page from the server. **React Router** watches the browser URL (`/admin/orders/42`), swaps the matching React component on screen, pre-loads data with `loader` functions before the page renders, and blocks unauthorized users from `/admin/*` routes.
5. **Forms & Validation (React Hook Form + Zod):**
   If you wire every `<input>` to `useState`, React re-renders the entire form on every single keystroke. **React Hook Form** attaches directly to DOM inputs using `ref`s so typing is instant (zero unnecessary re-renders), while **Zod** acts as a single source of truth for validation rules and TypeScript types—checking emails, prices, and nested arrays before anything ever reaches your API.
6. **Testing (Vitest + React Testing Library + MSW):**
   - **Vitest** is the ultra-fast test runner (like JUnit).
   - **React Testing Library (RTL)** renders your component and clicks buttons the way a real user or screen reader does—never testing internal private variables.
   - **MSW (Mock Service Worker)** intercepts real `fetch()` network requests at the browser/Node boundary so your tests exercise the *entire* TanStack Query + React Hook Form pipeline without hitting a real database.

---

## 2. For Java Developers

If you come from **Java, Spring Boot, Hibernate, and JUnit**, you already know every architectural pattern in the React ecosystem—the names are simply different:

| React Ecosystem Concept | Java / Spring Boot Equivalent | Key Mental Model & Difference |
| --- | --- | --- |
| **React Component** (`function Card(props)`) | Stateless View Helper / Thymeleaf Fragment | Pure function `UI = f(props, state)`. Never mutate DOM manually; return a new JSX tree. |
| **`useState` / `useReducer`** | Local bean field / finite `StateMachine` | Calling `setState` schedules a re-render with a new immutable snapshot (never `state.count++`). |
| **Zustand Store** | Application-scoped `@Service` holding `AtomicReference<AppState>` | Components subscribe to slices via selectors `(s) => s.theme` so unrelated updates don't trigger re-renders. |
| **Redux Toolkit** (`createSlice`) | Event-sourced `CommandHandler` + immutable `Reducer` | Every state change is an explicit `Action` object dispatched through pure functions, with full audit/DevTools replay. |
| **TanStack Query** (`useQuery`) | Spring `@Cacheable` + Caffeine cache + `RestClient` | Manages TTL (`staleTime`), eviction (`gcTime`), request deduplication, retries, and optimistic rollback. |
| **React Router v7** (`loader` / `action`) | Spring MVC `@GetMapping` / `@PostMapping` + `HandlerInterceptor` | Maps URL paths to nested layouts, pre-fetches data in parallel, and enforces auth guards. |
| **Zod Schema** (`z.object(...)`) | Jakarta Bean Validation (`@NotBlank`, `@Min`, `@Email`) / Pydantic | Validates runtime JSON/form payloads *and* infers static TypeScript types via `z.infer<typeof Schema>`. |
| **React Hook Form** | Spring `@ModelAttribute` + `BindingResult` | Binds form fields, tracks `dirty`/`touched`/`errors`, and maps server 400 validation errors back to fields. |
| **Vitest + RTL** | JUnit 5 + AssertJ | Fast test runner + user-centric DOM assertions (`expect(screen.getByRole('button')).toBeDisabled()`). |
| **MSW (Mock Service Worker)** | WireMock / MockServer | Intercepts outgoing HTTP `fetch` calls at the network layer instead of mocking internal Axios/fetch functions. |

---

## 3. React 19 Core: Hooks, Fiber, Concurrent Rendering & Server Components

### 3.1 What Changed in React 19?
React 19 stabilized **Concurrent Rendering**, **Actions**, **Optimistic UI primitives**, and **React Server Components (RSC)**—eliminating years of manual `isLoading` / `isError` / `try-catch` boilerplate around async mutations.

```mermaid
flowchart LR
    subgraph R18["React 18 Manual Async Form Flow"]
        direction LR
        Sub18["Submit"] --> Load18["setLoading(true)"] --> Try18["try { await api() }"] --> Catch18["catch { setError() }"] --> Fin18["finally { setLoading(false) }"]
    end

    subgraph R19["React 19 Action Flow"]
        direction LR
        Form19["Form action={submitAction}"] --> Hook19["useActionState()"]
        Hook19 --> Pend19["isPending (true while in flight)"]
        Hook19 --> State19["state (latest result or validation error)"]
        Hook19 --> Opt19["useOptimistic() (predicted UI, auto-reverts on failure)"]
    end

    class Form19,Hook19 primary
    class Pend19,State19,Opt19 success
    class Sub18,Load18,Try18,Catch18,Fin18 neutral

    classDef primary fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef success fill:#064e3b,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef neutral fill:#0f172a,stroke:#475569,stroke-width:1.5px,color:#cbd5e1
```

### 3.2 React 19 Core Hooks in Practice

#### A. `useActionState` & `useFormStatus`
`useActionState(fn, initialState)` wraps an async form action, tracks `isPending`, and returns the latest state—even supporting progressive enhancement.

```tsx
import { useActionState } from 'react';
import { useFormStatus } from 'react-dom';

interface UpdatePriceState {
  success: boolean;
  message: string;
}

async function updateProductPriceAction(
  _prevState: UpdatePriceState,
  formData: FormData
): Promise<UpdatePriceState> {
  const sku = String(formData.get('sku') ?? '');
  const price = Number(formData.get('price'));

  if (!Number.isFinite(price) || price <= 0) {
    return { success: false, message: 'Price must be greater than $0.00' };
  }

  const res = await fetch(`/api/products/${encodeURIComponent(sku)}/price`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ price }),
  });

  if (!res.ok) {
    return { success: false, message: `Server rejected update (${res.status})` };
  }

  return { success: true, message: `Updated ${sku} to $${price.toFixed(2)}` };
}

function SubmitButton() {
  // Automatically reads the nearest parent <form>'s pending state—no prop drilling!
  const { pending } = useFormStatus();
  return (
    <button type="submit" disabled={pending} className="btn-primary">
      {pending ? 'Saving Price...' : 'Save Price'}
    </button>
  );
}

export function QuickPriceEditor({ sku, currentPrice }: { sku: string; currentPrice: number }) {
  const [state, formAction, isPending] = useActionState(updateProductPriceAction, {
    success: false,
    message: '',
  });

  return (
    <form action={formAction} aria-busy={isPending}>
      <input type="hidden" name="sku" value={sku} />
      <label>
        Price (USD)
        <input name="price" type="number" step="0.01" defaultValue={currentPrice} />
      </label>
      <SubmitButton />
      {state.message && (
        <p role="status" className={state.success ? 'text-green-600' : 'text-red-600'}>
          {state.message}
        </p>
      )}
    </form>
  );
}
```

#### B. `useOptimistic` for Instant Feedback
`useOptimistic(state, updateFn)` lets you show an immediate UI change while an async request is in flight. If the async action finishes (or fails), React automatically reconciles back to the true `state`.

```tsx
import { useOptimistic, useState, useTransition } from 'react';

interface OrderNote {
  id: string;
  text: string;
  sending?: boolean;
}

export function OrderNotesPanel({ initialNotes }: { initialNotes: OrderNote[] }) {
  const [notes, setNotes] = useState<OrderNote[]>(initialNotes);
  const [isPending, startTransition] = useTransition();

  const [optimisticNotes, addOptimisticNote] = useOptimistic(
    notes,
    (currentNotes: OrderNote[], newText: string) => [
      ...currentNotes,
      { id: `temp-${Date.now()}`, text: newText, sending: true },
    ]
  );

  function handleAddNote(formData: FormData) {
    const text = String(formData.get('note') ?? '').trim();
    if (!text) return;

    startTransition(async () => {
      addOptimisticNote(text);
      const res = await fetch('/api/orders/notes', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ text }),
      });
      if (res.ok) {
        const saved: OrderNote = await res.json();
        setNotes((prev) => [...prev, saved]);
      }
      // If !res.ok, React automatically discards the optimistic entry!
    });
  }

  return (
    <section>
      <ul>
        {optimisticNotes.map((n) => (
          <li key={n.id} style={{ opacity: n.sending ? 0.55 : 1 }}>
            {n.text} {n.sending && <small>(Saving...)</small>}
          </li>
        ))}
      </ul>
      <form action={handleAddNote}>
        <input name="note" placeholder="Add fulfillment note..." disabled={isPending} />
        <button type="submit">Add Note</button>
      </form>
    </section>
  );
}
```

#### C. `use()` — Unwrapping Promises & Context Conditionally
Unlike `useContext`, the React 19 `use(resource)` API can be called inside `if` blocks and loops, and it integrates directly with `<Suspense>` when passed a Promise.

```tsx
import { Suspense, use } from 'react';

interface RevenueSummary {
  totalUsd: number;
  orderCount: number;
}

function RevenueContent({ summaryPromise }: { summaryPromise: Promise<RevenueSummary> }) {
  // Suspends rendering until summaryPromise resolves; caught by nearest ErrorBoundary if rejected
  const summary = use(summaryPromise);
  return (
    <div>
      <strong>${summary.totalUsd.toLocaleString()}</strong> across {summary.orderCount} orders
    </div>
  );
}

export function RevenueWidget({ summaryPromise }: { summaryPromise: Promise<RevenueSummary> }) {
  return (
    <Suspense fallback={<p>Loading revenue metrics...</p>}>
      <RevenueContent summaryPromise={summaryPromise} />
    </Suspense>
  );
}
```

### 3.3 Fiber & Concurrent Rendering (`useTransition` vs `useDeferredValue`)
Before Fiber (React 15), rendering was synchronous and recursive—once React started rendering 5,000 table rows, it could not pause for user keystrokes.
In **React 18/19 Fiber**, every component instance is a heap-allocated `FiberNode` linked in a tree (`child`, `sibling`, `return`). React schedules updates with **Lane priorities**:
- **SyncLane**: Urgent user input (`onChange` in an `<input>`), clicks.
- **TransitionLane**: Non-urgent UI updates (`startTransition(() => setFilter(val))`) that can be interrupted and restarted if newer input arrives.

```tsx
import { useState, useTransition, useDeferredValue, memo } from 'react';

const HeavyCatalogTable = memo(function HeavyCatalogTable({ query }: { query: string }) {
  // Expensive filtering of 10,000 rows
  const rows = Array.from({ length: 4000 }, (_, i) => `SKU-${1000 + i} Wireless Sensor`)
    .filter((item) => item.toLowerCase().includes(query.toLowerCase()));

  return (
    <ul>
      {rows.slice(0, 100).map((r) => (
        <li key={r}>{r}</li>
      ))}
    </ul>
  );
});

export function ConcurrentCatalogSearch() {
  const [input, setInput] = useState('');
  const [isPending, startTransition] = useTransition();
  const [searchQuery, setSearchQuery] = useState('');

  // Alternative when you don't control the setter (e.g., query comes from props):
  const deferredQuery = useDeferredValue(searchQuery);

  function handleChange(e: React.ChangeEvent<HTMLInputElement>) {
    const next = e.target.value;
    setInput(next); // Urgent: updates text box immediately at 60 FPS
    startTransition(() => {
      setSearchQuery(next); // Interruptible: yields to typing!
    });
  }

  return (
    <div>
      <input value={input} onChange={handleChange} placeholder="Filter 4,000 SKUs..." />
      {isPending && <span> Updating table...</span>}
      <HeavyCatalogTable query={deferredQuery} />
    </div>
  );
}
```

### 3.4 React Server Components (RSC) Boundary Rules
React Server Components run **only on the server** (in frameworks like Next.js App Router or React Router v7 RSC). They never ship their code or dependencies (like `pg`, `zod`, or `marked`) to the browser bundle.

| Capability | Server Component (Default in RSC) | Client Component (`'use client'`) |
| --- | --- | --- |
| Direct DB / Filesystem / Secret Env Access | Yes | No (must call API / Server Action) |
| `useState`, `useEffect`, `onClick`, Browser APIs | No | Yes |
| Bundle Size Impact | **0 KB** sent to client | Included in JS bundle + hydrated |
| Props Serialization | Can pass JSON-serializable data & JSX `children` to Client Components | Cannot pass non-serializable functions from Server to Client (except Server Actions) |

---

## 4. Client State Architecture: `useState`/`useReducer` vs. Zustand vs. Redux Toolkit

### 4.1 Without-Library: `useState`, `useReducer` & Context Pitfalls
For local or small-subtree state, React's built-in hooks are ideal. However, using **Context API** for frequently changing global state has a major trap: **every consumer of a Context re-renders whenever the Context `value` object changes**, even if the component only reads one untouched field.

```tsx
import { createContext, useContext, useReducer, type ReactNode } from 'react';

type FilterState = {
  category: string;
  inStockOnly: boolean;
  sortBy: 'price' | 'rating';
};

type FilterAction =
  | { type: 'SET_CATEGORY'; category: string }
  | { type: 'TOGGLE_STOCK' }
  | { type: 'SET_SORT'; sortBy: 'price' | 'rating' }
  | { type: 'RESET' };

const initialState: FilterState = { category: 'all', inStockOnly: false, sortBy: 'rating' };

function filterReducer(state: FilterState, action: FilterAction): FilterState {
  switch (action.type) {
    case 'SET_CATEGORY':
      return { ...state, category: action.category };
    case 'TOGGLE_STOCK':
      return { ...state, inStockOnly: !state.inStockOnly };
    case 'SET_SORT':
      return { ...state, sortBy: action.sortBy };
    case 'RESET':
      return initialState;
  }
}

const FilterContext = createContext<{
  state: FilterState;
  dispatch: React.Dispatch<FilterAction>;
} | null>(null);

export function FilterProvider({ children }: { children: ReactNode }) {
  const [state, dispatch] = useReducer(filterReducer, initialState);
  return <FilterContext.Provider value={{ state, dispatch }}>{children}</FilterContext.Provider>;
}

export function useFilters() {
  const ctx = useContext(FilterContext);
  if (!ctx) throw new Error('useFilters must be used inside FilterProvider');
  return ctx;
}
```

> [!WARNING]
> In `FilterProvider` above, `{ state, dispatch }` is a new object on every render, and any component calling `useFilters()` re-renders on *every* state change—even if it only reads `state.category` and `inStockOnly` changed.

### 4.2 With-Library (Atomic & Minimal): Zustand
**Zustand** solves Context re-render cascades with **selector subscriptions** powered by React's `useSyncExternalStore`. No `<Provider>` wrapper is even required!

```tsx
import { create } from 'zustand';
import { devtools, persist } from 'zustand/middleware';
import { useShallow } from 'zustand/react/shallow';

interface AdminUiState {
  sidebarCollapsed: boolean;
  selectedOrderIds: string[];
  currency: 'USD' | 'EUR' | 'GBP';
  toggleSidebar: () => void;
  toggleOrderSelection: (id: string) => void;
  clearSelection: () => void;
  setCurrency: (currency: 'USD' | 'EUR' | 'GBP') => void;
}

export const useAdminUiStore = create<AdminUiState>()(
  devtools(
    persist(
      (set) => ({
        sidebarCollapsed: false,
        selectedOrderIds: [],
        currency: 'USD',
        toggleSidebar: () => set((s) => ({ sidebarCollapsed: !s.sidebarCollapsed }), false, 'ui/toggleSidebar'),
        toggleOrderSelection: (id) =>
          set(
            (s) => ({
              selectedOrderIds: s.selectedOrderIds.includes(id)
                ? s.selectedOrderIds.filter((x) => x !== id)
                : [...s.selectedOrderIds, id],
            }),
            false,
            'ui/toggleOrderSelection'
          ),
        clearSelection: () => set({ selectedOrderIds: [] }, false, 'ui/clearSelection'),
        setCurrency: (currency) => set({ currency }, false, 'ui/setCurrency'),
      }),
      {
        name: 'admin-ui-prefs',
        // Persist only user preferences, NOT transient row selections!
        partialize: (state) => ({
          sidebarCollapsed: state.sidebarCollapsed,
          currency: state.currency,
        }),
      }
    )
  )
);

// Component ONLY re-renders when `currency` changes—never when `selectedOrderIds` changes!
export function CurrencyBadge() {
  const currency = useAdminUiStore((s) => s.currency);
  return <span className="badge">{currency}</span>;
}

// Selecting multiple fields safely with useShallow (prevents infinite re-render loops)
export function SidebarToggle() {
  const { sidebarCollapsed, toggleSidebar } = useAdminUiStore(
    useShallow((s) => ({ sidebarCollapsed: s.sidebarCollapsed, toggleSidebar: s.toggleSidebar }))
  );
  return <button onClick={toggleSidebar}>{sidebarCollapsed ? 'Expand' : 'Collapse'}</button>;
}
```

### 4.3 With-Library (Enterprise Event-Sourced): Redux Toolkit (RTK)
**Redux Toolkit** is the standard when large teams need strict immutable state transitions, middleware pipelines, Redux DevTools time-travel debugging, and normalized entity adapters.

```tsx
import { configureStore, createSlice, createEntityAdapter, type PayloadAction } from '@reduxjs/toolkit';
import { useDispatch, useSelector, type TypedUseSelectorHook } from 'react-redux';

export interface Notification {
  id: string;
  severity: 'info' | 'warn' | 'error';
  message: string;
  read: boolean;
}

const notificationsAdapter = createEntityAdapter<Notification>();

const notificationsSlice = createSlice({
  name: 'notifications',
  initialState: notificationsAdapter.getInitialState({ unreadCount: 0 }),
  reducers: {
    // RTK uses Immer under the hood—mutating `draft` produces a pure immutable update!
    notificationReceived(state, action: PayloadAction<Notification>) {
      notificationsAdapter.addOne(state, action.payload);
      if (!action.payload.read) state.unreadCount += 1;
    },
    markAsRead(state, action: PayloadAction<string>) {
      const existing = state.entities[action.payload];
      if (existing && !existing.read) {
        existing.read = true;
        state.unreadCount = Math.max(0, state.unreadCount - 1);
      }
    },
  },
});

export const { notificationReceived, markAsRead } = notificationsSlice.actions;

export const store = configureStore({
  reducer: {
    notifications: notificationsSlice.reducer,
  },
});

export type RootState = ReturnType<typeof store.getState>;
export type AppDispatch = typeof store.dispatch;
export const useAppDispatch: () => AppDispatch = useDispatch;
export const useAppSelector: TypedUseSelectorHook<RootState> = useSelector;
export const notificationsSelectors = notificationsAdapter.getSelectors<RootState>(
  (state) => state.notifications
);
```

### 4.4 Client State Decision Matrix

| Criteria | `useState` / `useReducer` | Zustand | Redux Toolkit (RTK) |
| --- | --- | --- | --- |
| **Boilerplate** | Lowest (built-in) | Very Low | Moderate (slices + store) |
| **Bundle Size** | 0 KB | ~1.2 KB | ~11 KB |
| **Selector Granularity** | None with Context (re-renders all consumers) | Built-in (`useStore(s => s.field)`) | Built-in (`useSelector` + `createSelector`) |
| **Best Use Case** | Local component state, form toggles | Global UI state, auth session, filters, medium-large SPAs | Complex multi-team apps needing audit logs, undo/redo, middleware |

---

## 5. Server State Mastery: TanStack Query (React Query v5)

### 5.1 Without-Library: Why `useEffect` Fetching Breaks in Production
Writing `useEffect(() => { fetch(...) }, [id])` looks simple, but in production it causes **5 classic bugs**:
1. **Race Conditions**: User clicks Product A (slow 2s network) then Product B (fast 200ms network). Product B renders, then Product A's late response overwrites the screen!
2. **No Deduplication**: 3 components on the same page calling `useUser()` fire 3 identical `GET /api/me` requests.
3. **No Caching**: Navigating back to `/orders` shows a loading spinner again instead of instant cached data.
4. **Memory Leaks / Stale Closures**: Unmounting mid-flight without `AbortController`.
5. **No Background Revalidation**: Stale inventory counts stay on screen forever.

```tsx
// Without-Library: Manual AbortController + race protection (still lacks caching & deduplication!)
import { useEffect, useState } from 'react';

export function useManualProduct(id: string) {
  const [data, setData] = useState<unknown>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<Error | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError(null);

    fetch(`/api/products/${id}`, { signal: controller.signal })
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then((json) => {
        setData(json);
        setLoading(false);
      })
      .catch((err) => {
        if (err.name !== 'AbortError') {
          setError(err);
          setLoading(false);
        }
      });

    return () => controller.abort(); // Prevents race condition on fast `id` change
  }, [id]);

  return { data, loading, error };
}
```

### 5.2 With-Library: TanStack Query v5 (`staleTime`, `gcTime`, Keys & Optimistic Updates)

Two concepts govern TanStack Query's cache:
- **`staleTime`** (default `0`): How long fetched data is considered **fresh**. While fresh, `useQuery` returns cached data *without* firing a network request.
- **`gcTime`** (garbage-collection time, default `5 * 60 * 1000` = 5 min): How long **unused/inactive** cache entries stay in memory after all components using that query unmount.

```tsx
import {
  QueryClient,
  useQuery,
  useMutation,
  useQueryClient,
  keepPreviousData,
} from '@tanstack/react-query';

export interface Product {
  id: string;
  sku: string;
  name: string;
  price: number;
  stock: number;
}

// 1. Centralized Query Key Factory (prevents typo bugs during invalidation)
export const productKeys = {
  all: ['products'] as const,
  lists: () => [...productKeys.all, 'list'] as const,
  list: (filters: { page: number; search: string }) => [...productKeys.lists(), filters] as const,
  details: () => [...productKeys.all, 'detail'] as const,
  detail: (id: string) => [...productKeys.details(), id] as const,
};

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000, // Fresh for 30s -> eliminates redundant refetches on tab/route switch
      gcTime: 5 * 60_000,
      retry: (failureCount, error) => {
        // Never retry 4xx client errors (401/403/404)
        if (error instanceof Error && error.message.includes('404')) return false;
        return failureCount < 2;
      },
      refetchOnWindowFocus: true,
    },
  },
});

// 2. Paginated Query with `placeholderData: keepPreviousData` (zero layout flicker between pages!)
export function useProductsQuery(filters: { page: number; search: string }) {
  return useQuery({
    queryKey: productKeys.list(filters),
    queryFn: async ({ signal }) => {
      const params = new URLSearchParams({
        page: String(filters.page),
        search: filters.search,
      });
      const res = await fetch(`/api/products?${params}`, { signal });
      if (!res.ok) throw new Error(`Failed to fetch products: ${res.status}`);
      return res.json() as Promise<{ items: Product[]; total: number }>;
    },
    placeholderData: keepPreviousData,
  });
}

// 3. Optimistic Mutation with Snapshot Rollback + Guaranteed Server Sync
export function useUpdateStockMutation() {
  const qc = useQueryClient();

  return useMutation({
    mutationFn: async ({ id, delta }: { id: string; delta: number }) => {
      const res = await fetch(`/api/products/${id}/stock`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ delta }),
      });
      if (!res.ok) throw new Error(`Stock update failed: ${res.status}`);
      return res.json() as Promise<Product>;
    },

    // Step A: Cancel in-flight refetches & optimistically patch cache
    onMutate: async ({ id, delta }) => {
      await qc.cancelQueries({ queryKey: productKeys.detail(id) });
      const previousProduct = qc.getQueryData<Product>(productKeys.detail(id));

      if (previousProduct) {
        qc.setQueryData<Product>(productKeys.detail(id), {
          ...previousProduct,
          stock: Math.max(0, previousProduct.stock + delta),
        });
      }

      return { previousProduct };
    },

    // Step B: Rollback on server error
    onError: (_err, { id }, context) => {
      if (context?.previousProduct) {
        qc.setQueryData(productKeys.detail(id), context.previousProduct);
      }
    },

    // Step C: Always invalidate to guarantee eventual consistency with backend
    onSettled: (_data, _err, { id }) => {
      qc.invalidateQueries({ queryKey: productKeys.detail(id) });
      qc.invalidateQueries({ queryKey: productKeys.lists() });
    },
  });
}
```

---

## 6. Routing & Navigation: React Router v7

### 6.1 Without-Library: Raw History API Limitations
Without a router, you have to manually listen to `window.addEventListener('popstate', ...)`, parse `window.location.pathname` with regexes, call `window.history.pushState(...)`, manage scroll restoration, and handle nested layouts yourself.

```tsx
// Without-Library: Fragile manual router (no nested layouts, no loaders, no type-safe params)
import { useEffect, useState } from 'react';

export function useSimplePath() {
  const [path, setPath] = useState(() => window.location.pathname);

  useEffect(() => {
    const onPop = () => setPath(window.location.pathname);
    window.addEventListener('popstate', onPop);
    return () => window.removeEventListener('popstate', onPop);
  }, []);

  const navigate = (to: string) => {
    window.history.pushState({}, '', to);
    setPath(to);
  };

  return { path, navigate };
}
```

### 6.2 With-Library: React Router v7 (Nested Layouts, Loaders, Actions & RBAC)
React Router v7 unifies data loading (`loader`), mutations (`action`), code-splitting (`lazy`), and nested layouts (`<Outlet />`). When paired with TanStack Query, a route `loader` can call `queryClient.ensureQueryData(...)` so data starts fetching *before* the component even mounts—eliminating network waterfalls!

```tsx
import {
  createBrowserRouter,
  Navigate,
  Outlet,
  useLoaderData,
  useLocation,
  useNavigation,
  Link,
  type LoaderFunctionArgs,
} from 'react-router';
import { queryClient, productKeys } from './queries'; // from Section 5

// 1. Auth / RBAC Route Guard
interface AuthUser {
  id: string;
  role: 'ADMIN' | 'ANALYST' | 'VIEWER';
}

function useCurrentUser(): AuthUser | null {
  // In production, read from Zustand auth store or TanStack Query `/api/me`
  return { id: 'u-1', role: 'ADMIN' };
}

export function ProtectedRoute({ allowedRoles }: { allowedRoles: AuthUser['role'][] }) {
  const user = useCurrentUser();
  const location = useLocation();

  if (!user) {
    // Preserve intended destination so login redirects back cleanly
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (!allowedRoles.includes(user.role)) {
    return <Navigate to="/unauthorized" replace />;
  }

  return <Outlet />;
}

// 2. Shell Layout with Global Navigation Pending Indicator
export function AdminShellLayout() {
  const navigation = useNavigation();
  const isNavigating = navigation.state === 'loading';

  return (
    <div className="admin-shell">
      <nav aria-label="Primary">
        <Link to="/admin/analytics">Analytics</Link>
        <Link to="/admin/products">Products</Link>
        <Link to="/admin/orders">Orders</Link>
      </nav>
      {isNavigating && <div role="progressbar" aria-label="Loading route" className="top-bar-loader" />}
      <main>
        <Outlet />
      </main>
    </div>
  );
}

// 3. Route Loader integrated with TanStack Query (prefetch before render!)
export async function productDetailLoader({ params }: LoaderFunctionArgs) {
  const id = params.productId;
  if (!id) throw new Response('Missing Product ID', { status: 400 });

  return queryClient.ensureQueryData({
    queryKey: productKeys.detail(id),
    queryFn: async () => {
      const res = await fetch(`/api/products/${id}`);
      if (res.status === 404) throw new Response('Product Not Found', { status: 404 });
      if (!res.ok) throw new Response('Server Error', { status: 500 });
      return res.json();
    },
  });
}

export function ProductDetailPage() {
  const product = useLoaderData() as { id: string; name: string; price: number };
  return (
    <article>
      <h1>{product.name}</h1>
      <p>Price: ${product.price.toFixed(2)}</p>
    </article>
  );
}

// 4. Router Tree with Lazy Code Splitting
export const router = createBrowserRouter([
  { path: '/login', element: <div>Login Page</div> },
  { path: '/unauthorized', element: <div>403 Forbidden</div> },
  {
    element: <ProtectedRoute allowedRoles={['ADMIN', 'ANALYST']} />,
    children: [
      {
        path: '/admin',
        element: <AdminShellLayout />,
        children: [
          { index: true, element: <Navigate to="analytics" replace /> },
          {
            path: 'analytics',
            lazy: async () => {
              const mod = await import('./pages/AnalyticsPage');
              return { Component: mod.AnalyticsPage };
            },
          },
          {
            path: 'products/:productId',
            loader: productDetailLoader,
            element: <ProductDetailPage />,
            errorElement: <div>Failed to load product.</div>,
          },
        ],
      },
    ],
  },
]);
```

---

## 7. Forms & Schema Validation: React Hook Form + Zod

### 7.1 Without-Library: Controlled Inputs & Manual Validation
In a naive controlled form, every `<input>` calls `setState` on every keystroke. On a 30-field enterprise form with nested line items, every single character typed re-renders all 30 inputs, validation helpers, and error banners.

### 7.2 With-Library: React Hook Form + Zod (Bean Validation / Pydantic for UI)
**React Hook Form (RHF)** registers uncontrolled DOM `<input>` elements via `ref`s, isolating re-renders only to fields whose error state actually changes. **Zod** defines a single runtime validation schema that automatically generates the TypeScript type (`z.infer<typeof Schema>`).

```tsx
import { useForm, useFieldArray } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';

// 1. Single Source of Truth: Zod Schema (like Jakarta Bean Validation / Pydantic)
export const ProductVariantSchema = z.object({
  sku: z.string().regex(/^[A-Z0-9-]{4,20}$/, 'SKU must be 4-20 uppercase alphanumeric chars'),
  size: z.enum(['S', 'M', 'L', 'XL']),
  stock: z.coerce.number().int().min(0, 'Stock cannot be negative'),
});

export const ProductFormSchema = z
  .object({
    name: z.string().min(3, 'Product name must be at least 3 characters').max(120),
    price: z.coerce.number().positive('Price must be greater than 0'),
    discountPrice: z.coerce.number().min(0).optional(),
    category: z.enum(['electronics', 'apparel', 'home']),
    variants: z.array(ProductVariantSchema).min(1, 'At least one variant is required'),
  })
  // Cross-field validation (like @AssertTrue in Java Bean Validation)
  .refine(
    (data) => data.discountPrice === undefined || data.discountPrice < data.price,
    {
      message: 'Discount price must be strictly less than regular price',
      path: ['discountPrice'],
    }
  );

export type ProductFormValues = z.infer<typeof ProductFormSchema>;

export function ProductEditorForm({
  onSave,
}: {
  onSave: (values: ProductFormValues) => Promise<void>;
}) {
  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting, isDirty },
  } = useForm<ProductFormValues>({
    resolver: zodResolver(ProductFormSchema),
    defaultValues: {
      name: '',
      price: 0,
      category: 'electronics',
      variants: [{ sku: 'SKU-1001', size: 'M', stock: 10 }],
    },
  });

  const { fields, append, remove } = useFieldArray({ control, name: 'variants' });

  async function onSubmit(values: ProductFormValues) {
    try {
      await onSave(values);
    } catch (err) {
      // Map backend 400 field errors directly into React Hook Form!
      setError('root.serverError', {
        type: 'server',
        message: err instanceof Error ? err.message : 'Unexpected server error',
      });
    }
  }

  return (
    <form onSubmit={handleSubmit(onSubmit)} noValidate>
      <div>
        <label htmlFor="prod-name">Product Name</label>
        <input id="prod-name" {...register('name')} aria-invalid={!!errors.name} />
        {errors.name && <span role="alert">{errors.name.message}</span>}
      </div>

      <div>
        <label htmlFor="prod-price">Price ($)</label>
        <input id="prod-price" type="number" step="0.01" {...register('price')} />
        {errors.price && <span role="alert">{errors.price.message}</span>}
      </div>

      <div>
        <label htmlFor="prod-discount">Discount Price ($)</label>
        <input id="prod-discount" type="number" step="0.01" {...register('discountPrice')} />
        {errors.discountPrice && <span role="alert">{errors.discountPrice.message}</span>}
      </div>

      <fieldset>
        <legend>Variants</legend>
        {fields.map((field, index) => (
          <div key={field.id} className="variant-row">
            <input {...register(`variants.${index}.sku`)} placeholder="SKU" />
            <select {...register(`variants.${index}.size`)}>
              <option value="S">S</option>
              <option value="M">M</option>
              <option value="L">L</option>
              <option value="XL">XL</option>
            </select>
            <input type="number" {...register(`variants.${index}.stock`)} placeholder="Stock" />
            <button type="button" onClick={() => remove(index)} disabled={fields.length === 1}>
              Remove
            </button>
          </div>
        ))}
        <button
          type="button"
          onClick={() => append({ sku: '', size: 'M', stock: 0 })}
        >
          + Add Variant
        </button>
        {errors.variants?.root && <span role="alert">{errors.variants.root.message}</span>}
      </fieldset>

      {errors.root?.serverError && (
        <div role="alert" className="server-error">
          {errors.root.serverError.message}
        </div>
      )}

      <button type="submit" disabled={isSubmitting || !isDirty}>
        {isSubmitting ? 'Saving...' : 'Save Product'}
      </button>
    </form>
  );
}
```

---

## 8. Testing Strategy: Vitest + React Testing Library + MSW

### 8.1 Why MSW Beats Mocking `fetch` or `axios`
If you mock `vi.spyOn(global, 'fetch')` in every test, you test *your mock*, not your URL construction, headers, status-code handling, or TanStack Query retries. **MSW (Mock Service Worker)** intercepts real HTTP requests at the Node/Service-Worker boundary—meaning your actual `fetch()`, `QueryClient`, and `zodResolver` run end-to-end in milliseconds.

```ts
// test/mocks/server.ts
import { setupServer } from 'msw/node';
import { http, HttpResponse } from 'msw';

export const handlers = [
  http.get('/api/products', ({ request }) => {
    const url = new URL(request.url);
    const search = url.searchParams.get('search') ?? '';
    const items = [
      { id: '1', sku: 'SKU-1001', name: 'Mechanical Keyboard', price: 149, stock: 12 },
      { id: '2', sku: 'SKU-1002', name: '4K Monitor', price: 499, stock: 4 },
    ].filter((p) => p.name.toLowerCase().includes(search.toLowerCase()));

    return HttpResponse.json({ items, total: items.length });
  }),

  http.patch('/api/products/:id/stock', async ({ params, request }) => {
    const body = (await request.json()) as { delta: number };
    return HttpResponse.json({
      id: params.id,
      sku: 'SKU-1001',
      name: 'Mechanical Keyboard',
      price: 149,
      stock: 12 + body.delta,
    });
  }),
];

export const server = setupServer(...handlers);
```

```tsx
// test/ProductEditorForm.test.tsx
import { describe, it, expect, beforeAll, afterEach, afterAll, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from './mocks/server';
import { ProductEditorForm } from '../src/ProductEditorForm';

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

// CRITICAL: Create a fresh QueryClient per test with retry: false!
function createTestQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: false, gcTime: 0 },
      mutations: { retry: false },
    },
  });
}

function renderWithProviders(ui: React.ReactElement) {
  const qc = createTestQueryClient();
  return render(<QueryClientProvider client={qc}>{ui}</QueryClientProvider>);
}

describe('ProductEditorForm', () => {
  it('validates cross-field discount price before submitting', async () => {
    const user = userEvent.setup();
    const onSave = vi.fn();

    renderWithProviders(<ProductEditorForm onSave={onSave} />);

    await user.type(screen.getByLabelText(/Product Name/i), 'Ergonomic Mouse');
    await user.clear(screen.getByLabelText(/^Price/i));
    await user.type(screen.getByLabelText(/^Price/i), '100');
    await user.type(screen.getByLabelText(/Discount Price/i), '150'); // Invalid: >= Price

    await user.click(screen.getByRole('button', { name: /Save Product/i }));

    expect(
      await screen.findByText(/Discount price must be strictly less than regular price/i)
    ).toBeInTheDocument();
    expect(onSave).not.toHaveBeenCalled();
  });

  it('displays server error when API rejects save', async () => {
    const user = userEvent.setup();
    server.use(
      http.post('/api/products', () => HttpResponse.json({ message: 'Duplicate SKU' }, { status: 409 }))
    );

    const onSave = async () => {
      const res = await fetch('/api/products', { method: 'POST' });
      if (!res.ok) throw new Error('Duplicate SKU');
    };

    renderWithProviders(<ProductEditorForm onSave={onSave} />);
    await user.type(screen.getByLabelText(/Product Name/i), 'Ergonomic Mouse');
    await user.clear(screen.getByLabelText(/^Price/i));
    await user.type(screen.getByLabelText(/^Price/i), '79');
    await user.click(screen.getByRole('button', { name: /Save Product/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Duplicate SKU');
    });
  });
});
```

---

## 9. Under the Hood: Internals & Performance Mechanics

### 9.1 React Fiber Linked-List Traversal & Double Buffering
React maintains two Fiber trees in memory:
1. **`current` tree**: Represents what is currently painted on screen.
2. **`workInProgress` (WIP) tree**: Built asynchronously in the background during a render pass. Each `FiberNode` points to `child`, `sibling`, and `return` (parent), allowing React to pause at *any* node if `navigator.scheduling.isInputPending()` returns `true` (browser needs to paint a keystroke), then resume later. Once WIP finishes, React atomically swaps `root.current = workInProgress` in the synchronous **Commit Phase**.

### 9.2 Zustand & `useSyncExternalStore` (Zero Tearing)
In concurrent rendering, if a store mutated mid-render while React paused, half the screen could show old state and half new state ("UI tearing"). Zustand passes `store.subscribe` and `store.getState` into React's `useSyncExternalStore(subscribe, getSnapshot)`. React verifies that the selected slice (`selector(getState())`) hasn't changed between render start and commit using `Object.is`.

### 9.3 TanStack Query `QueryObserver` & Structural Sharing
When `useQuery` runs, it instantiates a `QueryObserver` subscribed to a `Query` entry in `QueryCache`. On every background refetch:
1. TanStack Query runs **structural sharing**: it recursively compares the new JSON response against the previous cached object.
2. Unchanged sub-objects keep their **exact original memory references** (`prev.items[0] === next.items[0]`).
3. As a result, `React.memo` child components receiving `items[0]` skip re-rendering even when the parent list refetched!

---

## 10. War Room RCAs (6 Production Post-Mortems)

### RCA 1: Stale Closure & Race Condition in `useEffect` Search
- **Symptom**: Typing `"laptop"` fast in the admin search bar occasionally showed results for `"lap"` a second later.
- **Root Cause**: `useEffect` fired a `fetch` per keystroke without `AbortController`. The `"lap"` request hit a slower backend replica (800ms) while `"laptop"` returned in 120ms, so `"lap"` overwrote state last.
- **Fix**: Replaced manual `useEffect` with TanStack Query (`queryKey: ['products', { search }]`, passing `signal` to `fetch`), or added `AbortController` cleanup in `useEffect`.

### RCA 2: Massive Re-Render Cascade from Root `Context` Value Churn
- **Symptom**: Typing 1 character in a filter input caused 400ms frame drops across the entire dashboard.
- **Root Cause**: `<AppContext.Provider value={{ user, filters, notifications, setFilters }}>` created a brand-new object literal on every render of `App`, forcing every consumer of `useAppContext()` (including unrelated charts) to re-render.
- **Fix**: Split server state into TanStack Query, moved UI/filter state into Zustand with atomic selectors (`useStore(s => s.filters)`), and memoized static auth context.

### RCA 3: TanStack Query Infinite Refetch Loop & Cache Thrashing
- **Symptom**: Browser Network tab showed `GET /api/orders` firing 20 times per second, saturating the API gateway.
- **Root Cause**: A developer passed a newly constructed object `{ status: 'OPEN' }` inside `queryKey` after mutating a timestamp field `{ since: Date.now() }` on every render, combined with `staleTime: 0`. Every render generated a brand-new `queryKey`, triggering a fresh fetch, which updated state, which re-rendered.
- **Fix**: Removed volatile `Date.now()` from `queryKey`, stabilized filter objects, and set `staleTime: 30_000`.

### RCA 4: Optimistic Update Ghost State After 500 Server Error
- **Symptom**: Clicking "Approve Refund" showed "Approved" immediately, stayed "Approved" even after the backend returned `500 Internal Server Error`, and confused support agents.
- **Root Cause**: `onMutate` updated `queryClient.setQueryData(...)`, but the mutation omitted `await qc.cancelQueries(...)` (allowing a stale refetch to race) and omitted `onError` rollback to `context.previousData`.
- **Fix**: Implemented the 3-step `cancelQueries` + snapshot return in `onMutate`, `setQueryData` rollback in `onError`, and `invalidateQueries` in `onSettled`.

### RCA 5: React Hook Form Async `defaultValues` Desync
- **Symptom**: Opening the "Edit Product" modal showed empty inputs on first open, even though the API returned the product.
- **Root Cause**: `defaultValues` in `useForm()` are cached **only on initial mount**. Because the product was fetched asynchronously *after* mount, `defaultValues` remained `undefined`.
- **Fix**: Passed React Hook Form's `values: productData` prop (introduced for reactive sync) or called `reset(productData)` inside `useEffect` once `productData` resolved.

### RCA 6: Vitest + MSW Test Flakiness in CI
- **Symptom**: Test B passed alone but failed randomly when run after Test A in CI.
- **Root Cause**: A singleton `QueryClient` was shared across tests, leaking cached responses from Test A into Test B, and `server.resetHandlers()` was missing in `afterEach`.
- **Fix**: Created a fresh `new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } })` per test and enforced `afterEach(() => server.resetHandlers())`.

---

## 11. Real-Time Capstone Project: E-Commerce Admin & Analytics Dashboard

This capstone brings together **every** library in Module 01 into a cohesive, production-ready application:
- **React 19** (`useTransition`, `useDeferredValue`, `useOptimistic`, `Suspense`)
- **Zustand** (sidebar, currency, date-range filter, bulk-selected order IDs, toast queue)
- **TanStack Query v5** (KPI analytics, paginated products, orders with optimistic status updates & rollback)
- **React Router v7** (nested shell layout, RBAC `ProtectedRoute`, route loaders, lazy code splitting)
- **React Hook Form + Zod** (strict product & variant editor modal with server error mapping)
- **Vitest + RTL + MSW** (full integration test suite simulating 200, 409, and 500 responses)

### 11.1 System Architecture & Folder Structure

```mermaid
 flowchart LR
    subgraph App["E-COMMERCE ADMIN & ANALYTICS DASHBOARD"]
        Router["React Router v7 (ProtectedRoute -> AdminLayout -> Lazy Pages + Loaders)"]:::primary

        subgraph Zustand["Client UI State (Zustand: useDashboardStore)"]
            Z1["currency ('USD' | 'EUR'), dateRange ('7d' | '30d' | '90d')"]:::neutral
            Z2["selectedOrderIds (Set/Array for bulk actions)"]:::neutral
            Z3["toasts[] (auto-dismissing feedback queue)"]:::neutral
        end

        subgraph TanStack["Server Cache State (TanStack Query v5)"]
            T1["useAnalyticsQuery(dateRange)"]:::neutral
            T2["useProductsQuery(filters) + useUpsertProductMutation()"]:::neutral
            T3["useOrdersQuery(filters) + useOrderStatusMutation() (Optimistic)"]:::neutral
        end

        subgraph Forms["Forms & Validation (React Hook Form + Zod)"]
            F1["ProductEditorModal (useFieldArray + zodResolver + setError)"]:::neutral
        end

        Router --> Zustand
        Router --> TanStack
        Router --> Forms
    end

    classDef primary fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef neutral fill:#0f172a,stroke:#475569,stroke-width:1.5px,color:#cbd5e1
```

```text
src/
├── schemas/
│   └── ecommerce.ts           # Zod schemas & inferred TypeScript DTOs
├── store/
│   └── useDashboardStore.ts   # Zustand UI, selection & toast store
├── api/
│   └── ecommerceQueries.ts    # QueryClient, key factories, queries & optimistic mutations
├── router.tsx                 # React Router v7 tree, RBAC guard & route loaders
├── components/
│   ├── KpiCard.tsx            # Reusable metric card with delta badge
│   ├── ToastViewport.tsx      # Accessible live-region toast notifications
│   └── ProductModal.tsx       # React Hook Form + Zod + useFieldArray editor
├── pages/
│   ├── AnalyticsPage.tsx      # Revenue KPIs, top categories & concurrent transitions
│   ├── ProductsPage.tsx       # Catalog table + modal trigger
│   └── OrdersPage.tsx         # Order fulfillment table + optimistic status + bulk actions
└── test/
    ├── mocks/handlers.ts      # MSW v2 REST handlers
    └── Dashboard.test.tsx     # Vitest + RTL + MSW integration tests
```

### 11.2 Domain Schemas & Validation (`src/schemas/ecommerce.ts`)

```ts
import { z } from 'zod';

export const CurrencySchema = z.enum(['USD', 'EUR', 'GBP']);
export type Currency = z.infer<typeof CurrencySchema>;

export const DateRangeSchema = z.enum(['7d', '30d', '90d']);
export type DateRange = z.infer<typeof DateRangeSchema>;

export const OrderStatusSchema = z.enum([
  'PENDING',
  'PROCESSING',
  'SHIPPED',
  'DELIVERED',
  'CANCELLED',
]);
export type OrderStatus = z.infer<typeof OrderStatusSchema>;

export const ProductVariantSchema = z.object({
  id: z.string().optional(),
  sku: z
    .string()
    .trim()
    .regex(/^[A-Z0-9-]{4,24}$/, 'SKU must be 4–24 uppercase letters, numbers, or hyphens'),
  label: z.string().trim().min(1, 'Variant label is required').max(40),
  stock: z.coerce.number().int('Stock must be a whole number').min(0, 'Stock cannot be negative'),
  additionalPriceCents: z.coerce.number().int().min(0).default(0),
});

export const ProductUpsertSchema = z
  .object({
    id: z.string().optional(),
    name: z.string().trim().min(3, 'Name must be at least 3 characters').max(120),
    category: z.enum(['Electronics', 'Apparel', 'Home & Office', 'Accessories']),
    basePriceUsd: z.coerce.number().positive('Base price must be greater than $0'),
    salePriceUsd: z.coerce
      .number()
      .nonnegative('Sale price cannot be negative')
      .optional()
      .or(z.literal('')),
    isActive: z.boolean().default(true),
    variants: z.array(ProductVariantSchema).min(1, 'Add at least one SKU variant'),
  })
  .refine(
    (val) => {
      if (val.salePriceUsd === '' || val.salePriceUsd === undefined) return true;
      return Number(val.salePriceUsd) < val.basePriceUsd;
    },
    {
      message: 'Sale price must be lower than base price',
      path: ['salePriceUsd'],
    }
  );

export type ProductUpsertInput = z.infer<typeof ProductUpsertSchema>;

export interface ProductRecord {
  id: string;
  name: string;
  category: 'Electronics' | 'Apparel' | 'Home & Office' | 'Accessories';
  basePriceUsd: number;
  salePriceUsd?: number;
  isActive: boolean;
  totalStock: number;
  variants: Array<{
    id: string;
    sku: string;
    label: string;
    stock: number;
    additionalPriceCents: number;
  }>;
  updatedAt: string;
}

export interface OrderRecord {
  id: string;
  orderNumber: string;
  customerName: string;
  customerEmail: string;
  totalUsd: number;
  itemCount: number;
  status: OrderStatus;
  createdAt: string;
}

export interface AnalyticsSnapshot {
  range: DateRange;
  grossRevenueUsd: number;
  revenueDeltaPct: number;
  orderCount: number;
  avgOrderValueUsd: number;
  conversionRatePct: number;
  revenueByCategory: Array<{
    category: string;
    revenueUsd: number;
    sharePct: number;
  }>;
}
```

### 11.3 Client UI & Session Store (`src/store/useDashboardStore.ts`)

```ts
import { create } from 'zustand';
import { devtools, persist } from 'zustand/middleware';
import type { Currency, DateRange } from '../schemas/ecommerce';

export interface ToastMessage {
  id: string;
  tone: 'success' | 'error' | 'info';
  title: string;
  detail?: string;
}

export interface AuthSession {
  userId: string;
  name: string;
  role: 'ADMIN' | 'MANAGER' | 'VIEWER';
}

interface DashboardState {
  session: AuthSession | null;
  currency: Currency;
  dateRange: DateRange;
  sidebarOpen: boolean;
  selectedOrderIds: string[];
  toasts: ToastMessage[];

  setSession: (session: AuthSession | null) => void;
  setCurrency: (currency: Currency) => void;
  setDateRange: (range: DateRange) => void;
  toggleSidebar: () => void;
  toggleOrderId: (orderId: string) => void;
  selectAllOrders: (orderIds: string[]) => void;
  clearSelectedOrders: () => void;
  pushToast: (toast: Omit<ToastMessage, 'id'>) => void;
  dismissToast: (id: string) => void;
}

const CURRENCY_RATES: Record<Currency, { symbol: string; rate: number }> = {
  USD: { symbol: '$', rate: 1 },
  EUR: { symbol: '€', rate: 0.92 },
  GBP: { symbol: '£', rate: 0.79 },
};

export function formatMoney(amountUsd: number, currency: Currency): string {
  const { symbol, rate } = CURRENCY_RATES[currency];
  return `${symbol}${(amountUsd * rate).toLocaleString('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

export const useDashboardStore = create<DashboardState>()(
  devtools(
    persist(
      (set) => ({
        session: { userId: 'adm-101', name: 'Elena Vance', role: 'ADMIN' },
        currency: 'USD',
        dateRange: '30d',
        sidebarOpen: true,
        selectedOrderIds: [],
        toasts: [],

        setSession: (session) => set({ session }, false, 'auth/setSession'),
        setCurrency: (currency) => set({ currency }, false, 'prefs/setCurrency'),
        setDateRange: (dateRange) => set({ dateRange }, false, 'prefs/setDateRange'),
        toggleSidebar: () =>
          set((s) => ({ sidebarOpen: !s.sidebarOpen }), false, 'ui/toggleSidebar'),

        toggleOrderId: (orderId) =>
          set(
            (s) => ({
              selectedOrderIds: s.selectedOrderIds.includes(orderId)
                ? s.selectedOrderIds.filter((id) => id !== orderId)
                : [...s.selectedOrderIds, orderId],
            }),
            false,
            'orders/toggleSelection'
          ),

        selectAllOrders: (orderIds) =>
          set({ selectedOrderIds: orderIds }, false, 'orders/selectAll'),

        clearSelectedOrders: () =>
          set({ selectedOrderIds: [] }, false, 'orders/clearSelection'),

        pushToast: (toast) =>
          set(
            (s) => ({
              toasts: [
                ...s.toasts.slice(-3), // Keep max 4 visible toasts
                { ...toast, id: `toast-${Date.now()}-${Math.random().toString(36).slice(2, 6)}` },
              ],
            }),
            false,
            'ui/pushToast'
          ),

        dismissToast: (id) =>
          set(
            (s) => ({ toasts: s.toasts.filter((t) => t.id !== id) }),
            false,
            'ui/dismissToast'
          ),
      }),
      {
        name: 'ecom-admin-prefs-v1',
        partialize: (state) => ({
          currency: state.currency,
          dateRange: state.dateRange,
          sidebarOpen: state.sidebarOpen,
        }),
      }
    )
  )
);
```

### 11.4 Server State Layer (`src/api/ecommerceQueries.ts`)

```ts
import {
  QueryClient,
  useQuery,
  useMutation,
  useQueryClient,
  keepPreviousData,
} from '@tanstack/react-query';
import type {
  AnalyticsSnapshot,
  DateRange,
  OrderRecord,
  OrderStatus,
  ProductRecord,
  ProductUpsertInput,
} from '../schemas/ecommerce';
import { useDashboardStore } from '../store/useDashboardStore';

export const dashboardQueryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      gcTime: 5 * 60_000,
      retry: (count, err) => {
        if (err instanceof Error && /40[01349]/.test(err.message)) return false;
        return count < 2;
      },
    },
  },
});

export const ecomKeys = {
  analytics: (range: DateRange) => ['analytics', range] as const,
  products: {
    all: ['products'] as const,
    list: (filters: { search: string; category: string }) =>
      ['products', 'list', filters] as const,
  },
  orders: {
    all: ['orders'] as const,
    list: (filters: { search: string; status: string; page: number }) =>
      ['orders', 'list', filters] as const,
  },
};

async function apiJson<T>(url: string, init?: RequestInit): Promise<T> {
  const res = await fetch(url, {
    ...init,
    headers: {
      'Content-Type': 'application/json',
      ...(init?.headers ?? {}),
    },
  });
  if (!res.ok) {
    let detail = `HTTP ${res.status}`;
    try {
      const body = (await res.json()) as { message?: string };
      if (body.message) detail = body.message;
    } catch {
      // ignore non-JSON error bodies
    }
    throw new Error(detail);
  }
  return res.json() as Promise<T>;
}

export function useAnalyticsQuery(range: DateRange) {
  return useQuery({
    queryKey: ecomKeys.analytics(range),
    queryFn: ({ signal }) =>
      apiJson<AnalyticsSnapshot>(`/api/analytics?range=${range}`, { signal }),
    placeholderData: keepPreviousData,
  });
}

export function useProductsQuery(filters: { search: string; category: string }) {
  return useQuery({
    queryKey: ecomKeys.products.list(filters),
    queryFn: ({ signal }) => {
      const qs = new URLSearchParams(filters).toString();
      return apiJson<{ items: ProductRecord[]; total: number }>(`/api/products?${qs}`, { signal });
    },
    placeholderData: keepPreviousData,
  });
}

export function useUpsertProductMutation() {
  const qc = useQueryClient();
  const pushToast = useDashboardStore((s) => s.pushToast);

  return useMutation({
    mutationFn: (payload: ProductUpsertInput) => {
      const isEdit = Boolean(payload.id);
      const url = isEdit ? `/api/products/${payload.id}` : '/api/products';
      return apiJson<ProductRecord>(url, {
        method: isEdit ? 'PUT' : 'POST',
        body: JSON.stringify(payload),
      });
    },
    onSuccess: (saved) => {
      qc.invalidateQueries({ queryKey: ecomKeys.products.all });
      pushToast({ tone: 'success', title: 'Product saved', detail: saved.name });
    },
    onError: (err) => {
      pushToast({
        tone: 'error',
        title: 'Failed to save product',
        detail: err instanceof Error ? err.message : 'Unknown error',
      });
    },
  });
}

export interface OrdersListResponse {
  items: OrderRecord[];
  total: number;
}

export function useOrdersQuery(filters: { search: string; status: string; page: number }) {
  return useQuery({
    queryKey: ecomKeys.orders.list(filters),
    queryFn: ({ signal }) => {
      const qs = new URLSearchParams({
        search: filters.search,
        status: filters.status,
        page: String(filters.page),
      }).toString();
      return apiJson<OrdersListResponse>(`/api/orders?${qs}`, { signal });
    },
    placeholderData: keepPreviousData,
  });
}

// Optimistic Order Status Mutation with Full Rollback Across Cached Pages
export function useUpdateOrderStatusMutation() {
  const qc = useQueryClient();
  const pushToast = useDashboardStore((s) => s.pushToast);

  return useMutation({
    mutationFn: ({ orderId, status }: { orderId: string; status: OrderStatus }) =>
      apiJson<OrderRecord>(`/api/orders/${orderId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      }),

    onMutate: async ({ orderId, status }) => {
      await qc.cancelQueries({ queryKey: ecomKeys.orders.all });
      const previousSnapshots = qc.getQueriesData<OrdersListResponse>({
        queryKey: ecomKeys.orders.all,
      });

      qc.setQueriesData<OrdersListResponse>({ queryKey: ecomKeys.orders.all }, (old) => {
        if (!old) return old;
        return {
          ...old,
          items: old.items.map((o) => (o.id === orderId ? { ...o, status } : o)),
        };
      });

      return { previousSnapshots };
    },

    onError: (err, _vars, context) => {
      context?.previousSnapshots.forEach(([key, snapshot]) => {
        if (snapshot) qc.setQueryData(key, snapshot);
      });
      pushToast({
        tone: 'error',
        title: 'Status update reverted',
        detail: err instanceof Error ? err.message : 'Server rejected status change',
      });
    },

    onSuccess: (updated) => {
      pushToast({
        tone: 'success',
        title: `Order ${updated.orderNumber} → ${updated.status}`,
      });
    },

    onSettled: () => {
      qc.invalidateQueries({ queryKey: ecomKeys.orders.all });
    },
  });
}
```

### 11.5 Routing & RBAC Shell (`src/router.tsx`)

```tsx
import {
  createBrowserRouter,
  Navigate,
  NavLink,
  Outlet,
  useLocation,
  useNavigation,
} from 'react-router';
import { useDashboardStore, type AuthSession } from './store/useDashboardStore';
import { dashboardQueryClient, ecomKeys } from './api/ecommerceQueries';
import { ToastViewport } from './components/ToastViewport';

export function RequireRole({ allowed }: { allowed: AuthSession['role'][] }) {
  const session = useDashboardStore((s) => s.session);
  const location = useLocation();

  if (!session) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }
  if (!allowed.includes(session.role)) {
    return <Navigate to="/forbidden" replace />;
  }
  return <Outlet />;
}

export function AdminDashboardLayout() {
  const navigation = useNavigation();
  const sidebarOpen = useDashboardStore((s) => s.sidebarOpen);
  const toggleSidebar = useDashboardStore((s) => s.toggleSidebar);
  const currency = useDashboardStore((s) => s.currency);
  const setCurrency = useDashboardStore((s) => s.setCurrency);
  const session = useDashboardStore((s) => s.session);

  return (
    <div className="dashboard-shell">
      <aside className={sidebarOpen ? 'sidebar open' : 'sidebar collapsed'}>
        <button type="button" onClick={toggleSidebar} aria-label="Toggle Sidebar">
          {sidebarOpen ? '« Collapse' : '»'}
        </button>
        <nav aria-label="Admin Navigation">
          <NavLink to="/admin/analytics">Analytics</NavLink>
          <NavLink to="/admin/products">Products</NavLink>
          <NavLink to="/admin/orders">Orders</NavLink>
        </nav>
      </aside>

      <div className="main-column">
        <header className="topbar">
          <span>Signed in as {session?.name} ({session?.role})</span>
          <label>
            Currency
            <select
              value={currency}
              onChange={(e) => setCurrency(e.target.value as 'USD' | 'EUR' | 'GBP')}
            >
              <option value="USD">USD ($)</option>
              <option value="EUR">EUR (€)</option>
              <option value="GBP">GBP (£)</option>
            </select>
          </label>
        </header>

        {navigation.state === 'loading' && (
          <div role="progressbar" aria-label="Loading view" className="route-progress" />
        )}

        <main className="page-content">
          <Outlet />
        </main>
      </div>

      <ToastViewport />
    </div>
  );
}

export async function analyticsLoader() {
  const range = useDashboardStore.getState().dateRange;
  return dashboardQueryClient.ensureQueryData({
    queryKey: ecomKeys.analytics(range),
    queryFn: async () => {
      const res = await fetch(`/api/analytics?range=${range}`);
      if (!res.ok) throw new Response('Analytics unavailable', { status: res.status });
      return res.json();
    },
  });
}

export const appRouter = createBrowserRouter([
  { path: '/login', element: <div>Admin Sign In</div> },
  { path: '/forbidden', element: <div>403 — Insufficient Permissions</div> },
  {
    element: <RequireRole allowed={['ADMIN', 'MANAGER']} />,
    children: [
      {
        path: '/admin',
        element: <AdminDashboardLayout />,
        children: [
          { index: true, element: <Navigate to="analytics" replace /> },
          {
            path: 'analytics',
            loader: analyticsLoader,
            lazy: async () => {
              const { AnalyticsPage } = await import('./pages/AnalyticsPage');
              return { Component: AnalyticsPage };
            },
          },
          {
            path: 'products',
            lazy: async () => {
              const { ProductsPage } = await import('./pages/ProductsPage');
              return { Component: ProductsPage };
            },
          },
          {
            path: 'orders',
            lazy: async () => {
              const { OrdersPage } = await import('./pages/OrdersPage');
              return { Component: OrdersPage };
            },
          },
        ],
      },
    ],
  },
]);
```

### 11.6 Reusable UI Components (`KpiCard.tsx`, `ToastViewport.tsx`, `ProductModal.tsx`)

```tsx
// src/components/KpiCard.tsx
import { memo } from 'react';

interface KpiCardProps {
  title: string;
  value: string;
  deltaPct?: number;
  subtitle?: string;
}

export const KpiCard = memo(function KpiCard({ title, value, deltaPct, subtitle }: KpiCardProps) {
  const isPositive = deltaPct !== undefined && deltaPct >= 0;
  return (
    <article className="kpi-card" aria-label={title}>
      <header className="kpi-title">{title}</header>
      <div className="kpi-value">{value}</div>
      <footer className="kpi-footer">
        {deltaPct !== undefined && (
          <span className={isPositive ? 'delta-up' : 'delta-down'}>
            {isPositive ? '▲' : '▼'} {Math.abs(deltaPct).toFixed(1)}%
          </span>
        )}
        {subtitle && <span className="kpi-subtitle">{subtitle}</span>}
      </footer>
    </article>
  );
});
```

```tsx
// src/components/ToastViewport.tsx
import { useEffect } from 'react';
import { useDashboardStore } from '../store/useDashboardStore';

export function ToastViewport() {
  const toasts = useDashboardStore((s) => s.toasts);
  const dismissToast = useDashboardStore((s) => s.dismissToast);

  useEffect(() => {
    if (toasts.length === 0) return;
    const timers = toasts.map((t) => setTimeout(() => dismissToast(t.id), 4500));
    return () => timers.forEach(clearTimeout);
  }, [toasts, dismissToast]);

  return (
    <div aria-live="polite" aria-label="Notifications" className="toast-viewport">
      {toasts.map((t) => (
        <div key={t.id} role="status" className={`toast toast-${t.tone}`}>
          <div>
            <strong>{t.title}</strong>
            {t.detail && <p>{t.detail}</p>}
          </div>
          <button type="button" onClick={() => dismissToast(t.id)} aria-label="Dismiss notification">
            ×
          </button>
        </div>
      ))}
    </div>
  );
}
```

```tsx
// src/components/ProductModal.tsx
import { useEffect } from 'react';
import { useForm, useFieldArray } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  ProductUpsertSchema,
  type ProductRecord,
  type ProductUpsertInput,
} from '../schemas/ecommerce';
import { useUpsertProductMutation } from '../api/ecommerceQueries';

interface ProductModalProps {
  open: boolean;
  initialProduct?: ProductRecord | null;
  onClose: () => void;
}

export function ProductModal({ open, initialProduct, onClose }: ProductModalProps) {
  const upsertMutation = useUpsertProductMutation();

  const {
    register,
    control,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<ProductUpsertInput>({
    resolver: zodResolver(ProductUpsertSchema),
    defaultValues: {
      name: '',
      category: 'Electronics',
      basePriceUsd: 0,
      salePriceUsd: '',
      isActive: true,
      variants: [{ sku: 'SKU-1000', label: 'Default', stock: 10, additionalPriceCents: 0 }],
    },
  });

  const { fields, append, remove } = useFieldArray({ control, name: 'variants' });

  // Sync async / selected product into form cleanly when modal opens
  useEffect(() => {
    if (!open) return;
    if (initialProduct) {
      reset({
        id: initialProduct.id,
        name: initialProduct.name,
        category: initialProduct.category,
        basePriceUsd: initialProduct.basePriceUsd,
        salePriceUsd: initialProduct.salePriceUsd ?? '',
        isActive: initialProduct.isActive,
        variants: initialProduct.variants,
      });
    } else {
      reset({
        name: '',
        category: 'Electronics',
        basePriceUsd: 0,
        salePriceUsd: '',
        isActive: true,
        variants: [{ sku: 'SKU-1000', label: 'Default', stock: 10, additionalPriceCents: 0 }],
      });
    }
  }, [open, initialProduct, reset]);

  if (!open) return null;

  async function onSubmit(values: ProductUpsertInput) {
    try {
      await upsertMutation.mutateAsync(values);
      onClose();
    } catch (err) {
      setError('root.serverError', {
        type: 'server',
        message: err instanceof Error ? err.message : 'Unable to save product',
      });
    }
  }

  return (
    <div role="dialog" aria-modal="true" aria-labelledby="product-modal-title" className="modal-backdrop">
      <div className="modal-panel">
        <header>
          <h2 id="product-modal-title">{initialProduct ? 'Edit Product' : 'Create Product'}</h2>
          <button type="button" onClick={onClose} aria-label="Close modal">
            ×
          </button>
        </header>

        <form onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="field">
            <label htmlFor="pm-name">Product Name</label>
            <input id="pm-name" {...register('name')} />
            {errors.name && <span role="alert">{errors.name.message}</span>}
          </div>

          <div className="field-row">
            <div className="field">
              <label htmlFor="pm-cat">Category</label>
              <select id="pm-cat" {...register('category')}>
                <option value="Electronics">Electronics</option>
                <option value="Apparel">Apparel</option>
                <option value="Home & Office">Home & Office</option>
                <option value="Accessories">Accessories</option>
              </select>
            </div>

            <div className="field">
              <label htmlFor="pm-base">Base Price (USD)</label>
              <input id="pm-base" type="number" step="0.01" {...register('basePriceUsd')} />
              {errors.basePriceUsd && <span role="alert">{errors.basePriceUsd.message}</span>}
            </div>

            <div className="field">
              <label htmlFor="pm-sale">Sale Price (USD)</label>
              <input id="pm-sale" type="number" step="0.01" {...register('salePriceUsd')} />
              {errors.salePriceUsd && <span role="alert">{errors.salePriceUsd.message}</span>}
            </div>
          </div>

          <label className="checkbox">
            <input type="checkbox" {...register('isActive')} /> Active in Storefront
          </label>

          <fieldset>
            <legend>SKU Variants</legend>
            {fields.map((field, idx) => (
              <div key={field.id} className="variant-grid">
                <div>
                  <input aria-label={`Variant ${idx + 1} SKU`} {...register(`variants.${idx}.sku`)} />
                  {errors.variants?.[idx]?.sku && (
                    <span role="alert">{errors.variants[idx]?.sku?.message}</span>
                  )}
                </div>
                <div>
                  <input aria-label={`Variant ${idx + 1} Label`} {...register(`variants.${idx}.label`)} />
                  {errors.variants?.[idx]?.label && (
                    <span role="alert">{errors.variants[idx]?.label?.message}</span>
                  )}
                </div>
                <div>
                  <input
                    type="number"
                    aria-label={`Variant ${idx + 1} Stock`}
                    {...register(`variants.${idx}.stock`)}
                  />
                  {errors.variants?.[idx]?.stock && (
                    <span role="alert">{errors.variants[idx]?.stock?.message}</span>
                  )}
                </div>
                <button type="button" onClick={() => remove(idx)} disabled={fields.length === 1}>
                  Remove
                </button>
              </div>
            ))}
            <button
              type="button"
              onClick={() => append({ sku: '', label: '', stock: 0, additionalPriceCents: 0 })}
            >
              + Add SKU Variant
            </button>
          </fieldset>

          {errors.root?.serverError && (
            <div role="alert" className="error-banner">
              {errors.root.serverError.message}
            </div>
          )}

          <footer className="modal-actions">
            <button type="button" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" disabled={isSubmitting || upsertMutation.isPending}>
              {isSubmitting || upsertMutation.isPending ? 'Saving...' : 'Save Product'}
            </button>
          </footer>
        </form>
      </div>
    </div>
  );
}
```

### 11.7 Pages: Analytics, Products & Orders (`src/pages/*`)

```tsx
// src/pages/AnalyticsPage.tsx
import { useTransition } from 'react';
import { useAnalyticsQuery } from '../api/ecommerceQueries';
import { formatMoney, useDashboardStore } from '../store/useDashboardStore';
import { KpiCard } from '../components/KpiCard';
import type { DateRange } from '../schemas/ecommerce';

const RANGES: Array<{ value: DateRange; label: string }> = [
  { value: '7d', label: 'Last 7 Days' },
  { value: '30d', label: 'Last 30 Days' },
  { value: '90d', label: 'Last 90 Days' },
];

export function AnalyticsPage() {
  const dateRange = useDashboardStore((s) => s.dateRange);
  const setDateRange = useDashboardStore((s) => s.setDateRange);
  const currency = useDashboardStore((s) => s.currency);
  const [isPending, startTransition] = useTransition();

  const { data, isLoading, isError, error, isFetching } = useAnalyticsQuery(dateRange);

  function handleRangeChange(next: DateRange) {
    startTransition(() => {
      setDateRange(next);
    });
  }

  if (isLoading) return <p role="status">Loading analytics...</p>;
  if (isError || !data) {
    return <div role="alert">Failed to load analytics: {error?.message}</div>;
  }

  return (
    <section aria-labelledby="analytics-heading">
      <div className="page-header">
        <h1 id="analytics-heading">Revenue &amp; Store Analytics</h1>
        <div role="group" aria-label="Date Range">
          {RANGES.map((r) => (
            <button
              key={r.value}
              type="button"
              aria-pressed={dateRange === r.value}
              onClick={() => handleRangeChange(r.value)}
            >
              {r.label}
            </button>
          ))}
        </div>
      </div>

      {(isPending || isFetching) && <p role="status">Refreshing metrics...</p>}

      <div className="kpi-grid">
        <KpiCard
          title="Gross Revenue"
          value={formatMoney(data.grossRevenueUsd, currency)}
          deltaPct={data.revenueDeltaPct}
          subtitle={`vs prior ${data.range}`}
        />
        <KpiCard title="Total Orders" value={data.orderCount.toLocaleString()} />
        <KpiCard
          title="Avg Order Value"
          value={formatMoney(data.avgOrderValueUsd, currency)}
        />
        <KpiCard
          title="Conversion Rate"
          value={`${data.conversionRatePct.toFixed(2)}%`}
        />
      </div>

      <section aria-label="Revenue by Category" className="category-breakdown">
        <h2>Revenue by Category</h2>
        <ul>
          {data.revenueByCategory.map((cat) => (
            <li key={cat.category}>
              <span>{cat.category}</span>
              <progress max={100} value={cat.sharePct} aria-label={`${cat.category} share`} />
              <strong>{formatMoney(cat.revenueUsd, currency)}</strong>
              <small>({cat.sharePct.toFixed(1)}%)</small>
            </li>
          ))}
        </ul>
      </section>
    </section>
  );
}
```

```tsx
// src/pages/ProductsPage.tsx
import { useDeferredValue, useState } from 'react';
import { useProductsQuery } from '../api/ecommerceQueries';
import { formatMoney, useDashboardStore } from '../store/useDashboardStore';
import { ProductModal } from '../components/ProductModal';
import type { ProductRecord } from '../schemas/ecommerce';

export function ProductsPage() {
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('all');
  const deferredSearch = useDeferredValue(search);

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<ProductRecord | null>(null);
  const currency = useDashboardStore((s) => s.currency);

  const { data, isLoading, isError } = useProductsQuery({
    search: deferredSearch,
    category,
  });

  function openCreate() {
    setEditing(null);
    setModalOpen(true);
  }

  function openEdit(product: ProductRecord) {
    setEditing(product);
    setModalOpen(true);
  }

  return (
    <section aria-labelledby="products-heading">
      <div className="page-header">
        <h1 id="products-heading">Product Catalog</h1>
        <button type="button" onClick={openCreate}>
          + New Product
        </button>
      </div>

      <div className="toolbar">
        <input
          type="search"
          aria-label="Search products"
          placeholder="Search by name or SKU..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <select
          aria-label="Filter by category"
          value={category}
          onChange={(e) => setCategory(e.target.value)}
        >
          <option value="all">All Categories</option>
          <option value="Electronics">Electronics</option>
          <option value="Apparel">Apparel</option>
          <option value="Home & Office">Home &amp; Office</option>
          <option value="Accessories">Accessories</option>
        </select>
      </div>

      {isLoading && <p role="status">Loading catalog...</p>}
      {isError && <p role="alert">Failed to load products.</p>}

      {data && (
        <table>
          <thead>
            <tr>
              <th>Product</th>
              <th>Category</th>
              <th>Base Price</th>
              <th>Stock</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {data.items.map((prod) => (
              <tr key={prod.id}>
                <td>{prod.name}</td>
                <td>{prod.category}</td>
                <td>{formatMoney(prod.basePriceUsd, currency)}</td>
                <td>{prod.totalStock}</td>
                <td>{prod.isActive ? 'Active' : 'Archived'}</td>
                <td>
                  <button type="button" onClick={() => openEdit(prod)}>
                    Edit
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <ProductModal
        open={modalOpen}
        initialProduct={editing}
        onClose={() => setModalOpen(false)}
      />
    </section>
  );
}
```

```tsx
// src/pages/OrdersPage.tsx
import { useDeferredValue, useState } from 'react';
import { useOrdersQuery, useUpdateOrderStatusMutation } from '../api/ecommerceQueries';
import { formatMoney, useDashboardStore } from '../store/useDashboardStore';
import type { OrderStatus } from '../schemas/ecommerce';

const STATUS_OPTIONS: OrderStatus[] = [
  'PENDING',
  'PROCESSING',
  'SHIPPED',
  'DELIVERED',
  'CANCELLED',
];

export function OrdersPage() {
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [page, setPage] = useState(1);
  const deferredSearch = useDeferredValue(search);

  const currency = useDashboardStore((s) => s.currency);
  const selectedOrderIds = useDashboardStore((s) => s.selectedOrderIds);
  const toggleOrderId = useDashboardStore((s) => s.toggleOrderId);
  const selectAllOrders = useDashboardStore((s) => s.selectAllOrders);
  const clearSelectedOrders = useDashboardStore((s) => s.clearSelectedOrders);

  const { data, isLoading, isError } = useOrdersQuery({
    search: deferredSearch,
    status: statusFilter,
    page,
  });

  const statusMutation = useUpdateOrderStatusMutation();

  const visibleIds = data?.items.map((o) => o.id) ?? [];
  const allSelected = visibleIds.length > 0 && visibleIds.every((id) => selectedOrderIds.includes(id));

  return (
    <section aria-labelledby="orders-heading">
      <h1 id="orders-heading">Order Fulfillment</h1>

      <div className="toolbar">
        <input
          type="search"
          aria-label="Search orders"
          placeholder="Order # or customer..."
          value={search}
          onChange={(e) => {
            setSearch(e.target.value);
            setPage(1);
          }}
        />
        <select
          aria-label="Filter by order status"
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value);
            setPage(1);
          }}
        >
          <option value="ALL">All Statuses</option>
          {STATUS_OPTIONS.map((st) => (
            <option key={st} value={st}>
              {st}
            </option>
          ))}
        </select>

        {selectedOrderIds.length > 0 && (
          <div className="bulk-bar">
            <span>{selectedOrderIds.length} selected</span>
            <button type="button" onClick={clearSelectedOrders}>
              Clear Selection
            </button>
          </div>
        )}
      </div>

      {isLoading && <p role="status">Loading orders...</p>}
      {isError && <p role="alert">Unable to fetch orders.</p>}

      {data && (
        <>
          <table>
            <thead>
              <tr>
                <th>
                  <input
                    type="checkbox"
                    aria-label="Select all visible orders"
                    checked={allSelected}
                    onChange={(e) =>
                      e.target.checked ? selectAllOrders(visibleIds) : clearSelectedOrders()
                    }
                  />
                </th>
                <th>Order #</th>
                <th>Customer</th>
                <th>Items</th>
                <th>Total</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {data.items.map((order) => (
                <tr key={order.id}>
                  <td>
                    <input
                      type="checkbox"
                      aria-label={`Select order ${order.orderNumber}`}
                      checked={selectedOrderIds.includes(order.id)}
                      onChange={() => toggleOrderId(order.id)}
                    />
                  </td>
                  <td>{order.orderNumber}</td>
                  <td>{order.customerName}</td>
                  <td>{order.itemCount}</td>
                  <td>{formatMoney(order.totalUsd, currency)}</td>
                  <td>
                    <select
                      aria-label={`Status for ${order.orderNumber}`}
                      value={order.status}
                      onChange={(e) =>
                        statusMutation.mutate({
                          orderId: order.id,
                          status: e.target.value as OrderStatus,
                        })
                      }
                    >
                      {STATUS_OPTIONS.map((st) => (
                        <option key={st} value={st}>
                          {st}
                        </option>
                      ))}
                    </select>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          <div className="pagination">
            <button type="button" disabled={page <= 1} onClick={() => setPage((p) => p - 1)}>
              Previous
            </button>
            <span>Page {page}</span>
            <button
              type="button"
              disabled={page * 20 >= data.total}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </button>
          </div>
        </>
      )}
    </section>
  );
}
```

### 11.8 End-to-End Integration Test Suite (`src/test/Dashboard.test.tsx`)

```tsx
// src/test/mocks/handlers.ts
import { http, HttpResponse } from 'msw';
import type { OrderRecord, ProductRecord } from '../../schemas/ecommerce';

export const mockOrders: OrderRecord[] = [
  {
    id: 'ord-1',
    orderNumber: 'ORD-9001',
    customerName: 'Ada Lovelace',
    customerEmail: 'ada@analytical.org',
    totalUsd: 299.5,
    itemCount: 2,
    status: 'PENDING',
    createdAt: '2026-01-10T12:00:00Z',
  },
];

export const mockProducts: ProductRecord[] = [
  {
    id: 'prod-1',
    name: 'Studio Mechanical Keyboard',
    category: 'Electronics',
    basePriceUsd: 179,
    isActive: true,
    totalStock: 25,
    variants: [{ id: 'v1', sku: 'KB-MECH-01', label: 'Tactile', stock: 25, additionalPriceCents: 0 }],
    updatedAt: '2026-01-10T12:00:00Z',
  },
];

export const dashboardHandlers = [
  http.get('/api/orders', () => {
    return HttpResponse.json({ items: mockOrders, total: mockOrders.length });
  }),

  http.patch('/api/orders/:id/status', async ({ params, request }) => {
    const body = (await request.json()) as { status: OrderRecord['status'] };
    const found = mockOrders.find((o) => o.id === params.id);
    if (!found) return HttpResponse.json({ message: 'Not found' }, { status: 404 });
    return HttpResponse.json({ ...found, status: body.status });
  }),

  http.get('/api/products', () => {
    return HttpResponse.json({ items: mockProducts, total: mockProducts.length });
  }),

  http.post('/api/products', async ({ request }) => {
    const body = (await request.json()) as Record<string, unknown>;
    return HttpResponse.json(
      {
        id: 'prod-new',
        ...body,
        totalStock: 10,
        updatedAt: new Date().toISOString(),
      },
      { status: 201 }
    );
  }),
];
```

```tsx
// src/test/Dashboard.test.tsx
import { describe, it, expect, beforeAll, afterEach, afterAll } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { setupServer } from 'msw/node';
import { http, HttpResponse } from 'msw';
import { dashboardHandlers } from './mocks/handlers';
import { OrdersPage } from '../pages/OrdersPage';
import { ProductsPage } from '../pages/ProductsPage';
import { ToastViewport } from '../components/ToastViewport';
import { useDashboardStore } from '../store/useDashboardStore';

const server = setupServer(...dashboardHandlers);

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => {
  server.resetHandlers();
  useDashboardStore.setState({ selectedOrderIds: [], toasts: [] });
});
afterAll(() => server.close());

function renderWithQuery(ui: React.ReactElement) {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: 0 }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      {ui}
      <ToastViewport />
    </QueryClientProvider>
  );
}

describe('E-Commerce Admin Dashboard Integration', () => {
  it('optimistically updates order status and rolls back on 500 error', async () => {
    const user = userEvent.setup();

    server.use(
      http.patch('/api/orders/:id/status', () =>
        HttpResponse.json({ message: 'Inventory lock conflict' }, { status: 500 })
      )
    );

    renderWithQuery(<OrdersPage />);

    const statusSelect = (await screen.findByLabelText('Status for ORD-9001')) as HTMLSelectElement;
    expect(statusSelect.value).toBe('PENDING');

    await user.selectOptions(statusSelect, 'SHIPPED');

    // Rolls back to PENDING after 500 and displays toast
    await waitFor(() => {
      expect(statusSelect.value).toBe('PENDING');
    });
    expect(await screen.findByText(/Status update reverted/i)).toBeInTheDocument();
  });

  it('creates a new product via React Hook Form + Zod modal', async () => {
    const user = userEvent.setup();
    renderWithQuery(<ProductsPage />);

    await screen.findByText('Studio Mechanical Keyboard');
    await user.click(screen.getByRole('button', { name: /\+ New Product/i }));

    await user.type(screen.getByLabelText(/Product Name/i), 'USB-C Dock Pro');
    await user.clear(screen.getByLabelText(/Base Price/i));
    await user.type(screen.getByLabelText(/Base Price/i), '129');

    await user.click(screen.getByRole('button', { name: /Save Product/i }));

    expect(await screen.findByText(/Product saved/i)).toBeInTheDocument();
  });
});
```

---

### 11.9 Production Deployment & Interview Readiness Checklist

- **State Hygiene**: Never duplicate TanStack Query server data into Zustand or Redux—keep server cache in TanStack Query and UI/ephemeral state in Zustand.
- **Query Keys**: Always use centralized key factories (`ecomKeys.orders.list(filters)`) and pass `signal` to `fetch` so canceled navigations abort in-flight HTTP requests.
- **Optimistic Updates**: Always pair `onMutate` (`cancelQueries` + snapshot) with `onError` (rollback) and `onSettled` (`invalidateQueries`).
- **Forms**: Use `zodResolver` as the single source of truth for runtime validation and TypeScript types; map backend 4xx field errors with `setError`.
- **Testing**: Prefer MSW network-level interception over mocking `fetch` or `axios` internals, and isolate `QueryClient` per test with `retry: false`.
- **Concurrency**: Wrap expensive filter/chart transitions in `startTransition` or `useDeferredValue` so user keystrokes remain responsive on `SyncLane`.
