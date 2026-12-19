# Module 03: React & Angular Interview Scenarios — Basic to Production War Room (52 Scenarios)

| [🏠 Frontend Roadmap](./00_README_frontend_roadmap.md) | [⚛️ Module 01: React 19 Ecosystem](./01_react_ecosystem_state_routing_forms_testing.md) | [🅰️ Module 02: Angular 18/19 Ecosystem](./02_angular_ecosystem_signals_rxjs_ngrx_testing.md) | [⚛️ React Master Guide](../frontend-web/react_master_guide.md) | [🅰️ Angular Master Guide](../frontend-web/angular_master_guide.md) |
| --- | --- | --- | --- | --- |

---

## Detailed Plain-English Explanation (Start Here!)

Modern frontend interviews are no longer about centering a `<div>` or reciting lifecycle method names. Senior and Staff interviewers test whether you understand **how the rendering engine actually schedules work, tracks state, and avoids subtle browser-side concurrency bugs**:

- **In React**, everything revolves around **immutable snapshots + render-and-diff (Fiber)**. Every render is a pure function of `(props, state)` that creates a closure for that specific render. Almost every React bug—stale closures, infinite `useEffect` loops, wasted re-renders, `Context` thrashing, hydration mismatches—comes from misunderstanding **closures, referential equality (`Object.is`), and when effects/renders run**.
- **In Angular**, everything revolves around **Dependency Injection + reactive primitives (`Signals` & `RxJS`) + Incremental DOM (Ivy)**. Angular is a batteries-included platform where almost every bug—`switchMap` cancelling writes, leaked `Observable` subscriptions, `shareReplay(1)` holding zombie streams, `NG0100` expression-changed errors, `Zone.js` thrashing—comes from misunderstanding **RxJS flattening operators, subscription lifetimes, and change detection**.

The 4 tiers in this guide mirror how real engineering loops level candidates:
1. **Basic (Junior)**: Component primitives, keys/tracking, basic hooks (`useState`, `useEffect`), Signals, standalone components, typed forms, routing, and functional interceptors.
2. **Intermediate (Mid-Level)**: Stale closures, memoization, `Zustand` vs `Redux Toolkit`, `TanStack Query`, `RxJS` flattening (`switchMap`/`mergeMap`/`exhaustMap`), `OnPush`, `NgRx`, and testing (`Vitest`+`RTL`+`MSW`, `TestBed`).
3. **Advanced (Senior)**: React Fiber lanes, `useTransition`, React Server Components (RSC), React 19 (`useActionState`, `useOptimistic`), Zoneless Angular, `effect()`/`untracked()`, hierarchical DI, `shareReplay({ refCount: true })`, and `@defer`.
4. **Production War Room (Staff)**: Real production incidents—race conditions, token-refresh 401 stampedes, killed NgRx effect streams, `Zone.js` 60fps jank, RSC secret leaks, and hydration mismatches.

---

## For Java Developers

If you come from **Java / Spring Boot**, use this mental translation table to map frontend concepts to backend equivalents you already know:

| Java / Spring Boot Concept | React / Angular Equivalent | Key Mental Shift in Interviews |
| --- | --- | --- |
| Spring `@Service` / `@Autowired` Singleton | Angular `inject()` + `@Injectable({ providedIn: 'root' })` | Angular has a **hierarchical DI tree** (root, route, component), not just one flat Spring `ApplicationContext`. React uses `Context` or module imports instead of a DI container. |
| Servlet `Filter` / `OncePerRequestFilter` | Angular `HttpInterceptorFn` / `fetch` wrapper | Functional interceptors wrap outgoing HTTP requests and incoming responses (auth headers, 401 token refresh, logging). |
| Java `CompletableFuture` | `Promise` (1 value) vs Angular `RxJS Observable` (0..N values over time, cancellable) | A `Promise` cannot be cancelled once started; an `Observable` is lazy and **cancellable via `unsubscribe()`** (which is how `switchMap` cancels stale HTTP requests!). |
| Reactor `Flux` / `Mono` (Project Reactor) | `RxJS` (`switchMap`, `mergeMap`, `exhaustMap`) | If you know Spring WebFlux `flatMap` vs `concatMap`, `RxJS` is the exact same reactive streams model in TypeScript! |
| Thymeleaf / JSP Server Templates | React Server Components (RSC) + Streaming SSR | RSCs run *only* on the server (can query DB directly, zero client JS bundle) and stream UI chunks to the browser. |
| Immutable DTOs / Java `record` | React State (`useState`, `Redux Toolkit`, `Zustand`) & Angular `Signals` | Mutating an array/object in place (`arr.push(x)`) keeps the same memory reference, so React (`Object.is`) and Angular `OnPush` won't know anything changed! |
| Hibernate L1/L2 Cache + `@Transactional` | `TanStack Query` (`staleTime`, `gcTime`, optimistic rollback) | `TanStack Query` is a **server-state cache**, not global UI state—it handles deduplication, background refetching, and retries automatically. |

---

## Tier 1: Basic (Junior) — Scenarios 1–13

### Scenario 1: [React] Virtual DOM, Reconciliation & Why Array Index `key`s Break State

**Scenario / Question:**
You render a list of editable `<TaskRow key={index} />` items. When a user deletes the *first* task, the text disappears from row 1, but the **checked checkbox state** from row 1 jumps onto row 2! Why does this happen?

**Plain-English Intuition:**
React's Virtual DOM reconciliation uses `key` to match elements between the old render and the new render—like nametags at a conference. If you use `index` (`0, 1, 2`) as the nametag and delete person `0`, person `1` is now standing in spot `0` wearing nametag `"0"`. React thinks *"Oh, item `"0"` is still here!"* and reuses the old DOM node and local `useState` from the deleted item!

**What the Interviewer Evaluates:**
- Understanding Virtual DOM diffing heuristics (same type + same `key` = reuse Fiber & state).
- Knowing when `index` as `key` is dangerous (reordering, inserting, deleting, stateful children) vs. acceptable (static, never-reordered lists).

**Standout Technical Answer with Commented Code:**
```tsx
interface Task {
  id: string;
  title: string;
}

function TaskList({ tasks, onDelete }: { tasks: Task[]; onDelete: (id: string) => void }) {
  return (
    <ul>
      {tasks.map((task) => (
        // GOOD: Stable, unique database/UUID `task.id` preserves each row's local state.
        // BAD: `key={index}` shifts keys on delete and scrambles local checkbox/input state.
        <TaskRow key={task.id} task={task} onDelete={onDelete} />
      ))}
    </ul>
  );
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What if I use `key={Math.random()}` to guarantee uniqueness?"
- *Winning Answer:* **Never!** `Math.random()` generates a *new* key on every render, forcing React to **unmount and remount** every single row on every keystroke—destroying focus, animations, and local state while tanking performance.

---

### Scenario 2: [React] `useState` Batching & Functional Updaters

**Scenario / Question:**
A user clicks a `+3` button whose handler calls `setCount(count + 1)` three times in a row. Why does `count` only increment by `1`, and what happens in React 18+ if those calls happen inside a `setTimeout`?

**Plain-English Intuition:**
`count` inside a click handler is a **frozen constant** for that render (say `0`). Calling `setCount(count + 1)` three times literally says `setCount(0 + 1)` three times! React **batches** all three updates and re-renders once with `1`. Passing a **functional updater** `setCount(prev => prev + 1)` queues three functions that each receive the latest pending state (`0 -> 1 -> 2 -> 3`). In React 18+, **Automatic Batching** applies even inside `setTimeout`, `Promise.then`, and native event listeners!

**What the Interviewer Evaluates:**
- Understanding state as a per-render snapshot.
- Knowing functional updaters (`prev => prev + 1`) and React 18+ Automatic Batching.

**Standout Technical Answer with Commented Code:**
```tsx
import { useState } from 'react';

export function Counter() {
  const [count, setCount] = useState(0);

  const handleAddThree = () => {
    // BAD: `count` is 0 for all three calls -> final value is 1.
    // setCount(count + 1); setCount(count + 1); setCount(count + 1);

    // GOOD: Functional updaters receive the latest queued state -> final value is 3.
    setCount((prev) => prev + 1);
    setCount((prev) => prev + 1);
    setCount((prev) => prev + 1);
  };

  return <button onClick={handleAddThree}>Count: {count}</button>;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What if you genuinely need to force React to flush a state update synchronously (e.g., to measure DOM scroll height right after)?"
- *Winning Answer:* Wrap the state update in `flushSync(() => setItems(...))` from `react-dom`—use it sparingly because it opts out of batching.

---

### Scenario 3: [React] `useEffect` Dependency Array, Cleanup & Infinite Loops

**Scenario / Question:**
You write a `useEffect` that fetches a user profile and calls `setUser(data)`, or passes `[options]` where `const options = { page: 1 }` is created inside the component body. Why does it trigger an infinite network loop?

**Plain-English Intuition:**
React compares `useEffect` dependencies using `Object.is` (reference equality for objects/arrays). Creating `const options = { page: 1 }` inside the component body allocates a **brand-new object reference** on every render. When `setUser(data)` triggers a re-render, `options !== prevOptions`, so `useEffect` runs again -> calls `setUser` -> re-renders -> infinite loop!

**What the Interviewer Evaluates:**
- Understanding `Object.is` reference comparison in dependency arrays.
- Knowing when to return a cleanup function (`AbortController`, `clearInterval`).
- Recognizing React 18/19 StrictMode double-invocation in dev to surface missing cleanups.

**Standout Technical Answer with Commented Code:**
```tsx
import { useEffect, useState } from 'react';

export function UserProfile({ userId }: { userId: string }) {
  const [user, setUser] = useState<{ name: string } | null>(null);

  useEffect(() => {
    const controller = new AbortController();

    fetch(`/api/users/${userId}`, { signal: controller.signal })
      .then((res) => res.json())
      .then((data) => setUser(data))
      .catch((err) => {
        if (err.name !== 'AbortError') console.error(err);
      });

    // Cleanup aborts in-flight request on unmount or before `userId` changes!
    return () => controller.abort();
  }, [userId]); // Primitive dependency -> stable across renders!

  return <div>{user?.name ?? 'Loading...'}</div>;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why does my `useEffect` run *twice* on mount in local development even with `[]`?"
- *Winning Answer:* React **StrictMode** intentionally mounts -> unmounts (runs cleanup) -> remounts components in development to catch missing cleanup functions (like unclosed WebSockets or un-aborted fetches). It only happens in dev, never in production.

---

### Scenario 4: [React] Controlled vs Uncontrolled Inputs & `useRef`

**Scenario / Question:**
When should you use a **controlled** input (`value` + `onChange`) vs. an **uncontrolled** input (`ref`), and what else is `useRef` used for besides DOM nodes?

**Plain-English Intuition:**
- **Controlled**: React state is the single source of truth (`<input value={text} onChange={e => setText(e.target.value)} />`). Great for instant validation, character counters, or disabling Submit while typing—at the cost of a re-render per keystroke.
- **Uncontrolled**: The DOM itself holds the value, and you read `inputRef.current.value` on submit. Zero re-renders while typing (used by React Hook Form!).
- `useRef` is also a **mutable box** (`{ current: value }`) that persists across renders **without** triggering a re-render when `.current` changes (ideal for `timerId`, `WebSocket`, or previous-value tracking).

**What the Interviewer Evaluates:**
- Trade-offs between controlled and uncontrolled inputs.
- Knowing `useRef` mutations don't trigger re-renders.

**Standout Technical Answer with Commented Code:**
```tsx
import { useRef } from 'react';

export function QuickSearch({ onSearch }: { onSearch: (q: string) => void }) {
  const inputRef = useRef<HTMLInputElement>(null);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    // Uncontrolled: reads DOM value only on submit -> 0 re-renders while typing.
    onSearch(inputRef.current?.value ?? '');
  };

  return (
    <form onSubmit={handleSubmit}>
      <input ref={inputRef} defaultValue="" placeholder="Search..." />
      <button type="submit">Go</button>
    </form>
  );
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What happens if you pass `value={undefined}` initially and then later change it to `value="abc"`?"
- *Winning Answer:* React logs a warning: *"A component is changing an uncontrolled input to be controlled."* Always initialize controlled state to `""` (empty string), never `undefined`.

---

### Scenario 5: [React] React Router v7: Nested `<Outlet />`, Dynamic Params & Protected Routes

**Scenario / Question:**
How do you build a dashboard layout with a persistent sidebar, nested child routes (`/dashboard/users/:userId`), and an authentication guard that redirects unauthenticated users to `/login` while preserving where they wanted to go?

**Plain-English Intuition:**
`<Outlet />` acts as a placeholder slot inside a parent layout route where the matched child route renders—keeping the sidebar mounted without re-rendering it. An `<AuthGuard />` wrapper route checks auth state and renders `<Navigate to="/login" state={{ from: location }} replace />` so the user can be redirected back after logging in.

**What the Interviewer Evaluates:**
- Nested routing with `<Outlet />`.
- Redirecting with `replace` (so the Back button doesn't loop) and `state.from`.

**Standout Technical Answer with Commented Code:**
```tsx
import { Navigate, Outlet, Route, Routes, useLocation, useParams } from 'react-router-dom';

function RequireAuth({ isAuthenticated }: { isAuthenticated: boolean }) {
  const location = useLocation();
  if (!isAuthenticated) {
    // `replace` prevents `/login` -> Back -> `/dashboard` infinite redirect loop.
    return <Navigate to="/login" state={{ from: location }} replace />;
  }
  return <Outlet />;
}

function UserDetail() {
  const { userId } = useParams<{ userId: string }>();
  return <h2>User ID: {userId}</h2>;
}

export function AppRoutes({ isAuthenticated }: { isAuthenticated: boolean }) {
  return (
    <Routes>
      <Route path="/login" element={<div>Login Page</div>} />
      <Route element={<RequireAuth isAuthenticated={isAuthenticated} />}>
        <Route path="/dashboard" element={<div>Sidebar <Outlet /></div>}>
          <Route path="users/:userId" element={<UserDetail />} />
        </Route>
      </Route>
    </Routes>
  );
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why use `<Link to="...">` instead of `<a href="...">`?"
- *Winning Answer:* `<a href="...">` triggers a full browser page reload, wiping all in-memory React state, TanStack Query cache, and JS bundles. `<Link>` intercepts the click and uses the History API (`pushState`) for instant client-side navigation.

---

### Scenario 6: [React] `React Hook Form` + `Zod`: Uncontrolled Performance & Schema Validation

**Scenario / Question:**
Why does a 40-field enterprise form built with `useState` feel laggy on every keystroke, and how do **React Hook Form (RHF)** + **Zod** solve both performance and type-safe validation?

**Plain-English Intuition:**
A 40-field `useState` form re-renders the entire form tree on every single keystroke. RHF registers inputs as **uncontrolled `ref`s**—typing mutates the DOM directly with **zero React re-renders**, only subscribing to errors/dirty state when needed. Pairing it with **Zod** (`zodResolver`) gives you one schema that validates at runtime *and* infers the exact TypeScript form type (`z.infer<typeof schema>`).

**What the Interviewer Evaluates:**
- Uncontrolled `register()` vs `Controller` (for third-party UI libraries).
- Single source of truth for types & runtime validation via `zodResolver`.

**Standout Technical Answer with Commented Code:**
```tsx
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';

const signupSchema = z.object({
  email: z.string().email('Invalid email'),
  age: z.coerce.number().min(18, 'Must be 18+'),
});

type SignupForm = z.infer<typeof signupSchema>;

export function Signup() {
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<SignupForm>({
    resolver: zodResolver(signupSchema),
  });

  const onSubmit = (data: SignupForm) => console.log(data);

  return (
    <form onSubmit={handleSubmit(onSubmit)}>
      <input {...register('email')} />
      {errors.email && <span>{errors.email.message}</span>}
      <input type="number" {...register('age')} />
      {errors.age && <span>{errors.age.message}</span>}
      <button disabled={isSubmitting}>Submit</button>
    </form>
  );
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What if you're using a third-party component like Material UI `<Select>` that doesn't expose a native DOM `ref`?"
- *Winning Answer:* Wrap it in RHF's `<Controller name="..." control={control} render={({ field }) => <MuiSelect {...field} />} />` so RHF bridges controlled props for just that field without re-rendering the rest of the form.

---

### Scenario 7: [Angular] Standalone Components, `@if` / `@for` (`track`) & `@defer`

**Scenario / Question:**
In Angular 17–19, why are `NgModule`s no longer recommended for new apps, and why does the new `@for` control flow **require** a `track` expression when `*ngFor` made `trackBy` optional?

**Plain-English Intuition:**
Standalone components (`standalone: true`, default in Angular 19) import their own dependencies directly—eliminating `NgModule` boilerplate and enabling **granular tree-shaking and lazy loading per component**.
With `*ngFor`, forgetting `trackBy` silently caused Angular to destroy and recreate every DOM node in a list whenever the array reference changed. `@for` makes `track` **mandatory** so developers get fast, keyed DOM diffing by default.

**What the Interviewer Evaluates:**
- Standalone architecture vs legacy `NgModule`.
- `@if` / `@for (...; track item.id)` / `@empty` ergonomics and performance.

**Standout Technical Answer with Commented Code:**
```typescript
import { Component, signal } from '@angular/core';

interface Item { id: number; name: string; }

@Component({
  selector: 'app-inventory',
  standalone: true,
  template: `
    @if (items().length > 0) {
      @for (item of items(); track item.id) {
        <div>{{ $index + 1 }}. {{ item.name }}</div>
      }
    } @else {
      <p>No items in inventory.</p>
    }
  `,
})
export class InventoryComponent {
  items = signal<Item[]>([{ id: 1, name: 'Widget' }]);
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why shouldn't you blindly write `track $index` for every `@for` loop?"
- *Winning Answer:* Same reason as React's `key={index}`: if items are inserted, deleted, or reordered, `track $index` reuses the wrong component instances and scrambles local DOM/form state. Use a unique ID (`track item.id`), and only use `track $index` for static/primitive lists.

---

### Scenario 8: [Angular] Ivy & Incremental DOM vs React Virtual DOM

**Scenario / Question:**
How does Angular's **Ivy (Incremental DOM)** differ from React's **Virtual DOM** in memory usage and bundle size?

**Plain-English Intuition:**
- **React Virtual DOM**: Every render allocates a **new tree of JS objects** in memory representing the UI, diffs it against the previous tree, and patches the real DOM.
- **Angular Ivy (Incremental DOM)**: Compiles every template into a set of **imperative JS instructions** (`ɵɵelementStart`, `ɵɵtext`, `ɵɵproperty`). When data changes, those instructions update the real DOM **in place**—allocating **zero intermediate Virtual DOM tree** unless elements are actually added/removed! Plus, every instruction is **tree-shakeable** (if you don't use `@if` or pipes, they aren't bundled).

**What the Interviewer Evaluates:**
- Understanding Incremental DOM (memory efficiency, in-place mutation) vs Virtual DOM (tree allocation + diffing).
- Knowing Ivy's locality principle (components compile independently without needing global `NgModule` metadata).

**Standout Technical Answer with Commented Code:**
```typescript
// What you write in Angular template:
// <button [disabled]="isLoading()">Save</button>

// Conceptual Ivy compiled instructions (zero VDOM allocation on update!):
// Creation pass:
//   ɵɵelementStart(0, "button");
//   ɵɵtext(1, "Save");
//   ɵɵelementEnd();
// Update pass (only touches property if `isLoading()` changed):
//   ɵɵproperty("disabled", ctx.isLoading());
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If Incremental DOM allocates less memory, why is React sometimes faster on initial render or massive dynamic trees?"
- *Winning Answer:* Virtual DOM is pure JS object creation, while Incremental DOM has a slightly higher per-component instruction overhead—though in practice, **minimizing how often change detection runs** (`OnPush` / `Signals` / `React.memo`) matters 100x more than VDOM vs Incremental DOM!

---

### Scenario 9: [Angular] Dependency Injection (`providedIn: 'root'` vs Component `providers`)

**Scenario / Question:**
When should an Angular service use `@Injectable({ providedIn: 'root' })` vs. registering it in a component's `providers: [MyService]` array, and why is `inject()` preferred over constructor injection?

**Plain-English Intuition:**
- `providedIn: 'root'` creates a **single app-wide singleton** that is **tree-shakeable** (if no component injects it, it's stripped from the final bundle!).
- Component-level `providers: [WizardStateService]` creates a **fresh instance per component instance** (and destroys it when the component unmounts—great for per-modal or per-tab state).
- `inject()` (Angular 14+) works in **functions** (like functional guards, interceptors, and composable helpers) and avoids giant constructor parameter lists with `super(...)` inheritance pain.

**What the Interviewer Evaluates:**
- Tree-shakeable singletons (`providedIn: 'root'`) vs scoped instances (`providers: []`).
- Modern `inject()` function benefits.

**Standout Technical Answer with Commented Code:**
```typescript
import { Component, Injectable, inject } from '@angular/core';

@Injectable({ providedIn: 'root' }) // App-wide tree-shakeable singleton
export class AuthService {
  isLoggedIn() { return true; }
}

@Injectable() // Scoped: each ModalComponent gets its own isolated instance!
export class ModalFormState {
  dirty = false;
}

@Component({
  selector: 'app-modal',
  standalone: true,
  providers: [ModalFormState],
  template: `...`,
})
export class ModalComponent {
  private auth = inject(AuthService);
  private formState = inject(ModalFormState);
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Can you call `inject()` inside `ngOnInit()` or a click handler?"
- *Winning Answer:* **No!** `inject()` only works inside an **injection context** (class field initializers, constructor, or factory functions). Calling it later in `ngOnInit` throws `NG0203: inject() must be called from an injection context` (unless you pass an `Injector` to `runInInjectionContext()`).

---

### Scenario 10: [Angular] Signals Basics (`signal`, `computed`, `effect`)

**Scenario / Question:**
How do Angular **Signals** (`signal`, `computed`, `effect`) differ from plain class properties or `BehaviorSubject`?

**Plain-English Intuition:**
A `Signal` is a **reactive value wrapper** that knows *who* is reading it.
- `signal(0)` holds mutable state.
- `computed(() => count() * 2)` is **lazy and memoized**: it only recalculates when `count()` actually changes AND someone reads `double()`.
- `effect(() => ...)` runs side effects (logging, `localStorage`) automatically when any signal read inside it changes—with **no manual `.subscribe()` or `.unsubscribe()`**!

**What the Interviewer Evaluates:**
- Glitch-free, lazy memoization of `computed()`.
- Automatic dependency tracking (no dependency array like React's `useEffect`!).

**Standout Technical Answer with Commented Code:**
```typescript
import { Component, computed, effect, signal } from '@angular/core';

@Component({
  selector: 'app-cart',
  standalone: true,
  template: `
    <p>Qty: {{ qty() }} | Total: {{ total() }}</p>
    <button (click)="qty.update(q => q + 1)">+1</button>
  `,
})
export class CartComponent {
  qty = signal(1);
  price = signal(25);

  // Lazy & memoized: automatically tracks `qty` and `price`!
  total = computed(() => this.qty() * this.price());

  constructor() {
    // Automatically cleans up when CartComponent is destroyed!
    effect(() => console.log('Cart total changed:', this.total()));
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If `qty` is `1` and you call `qty.set(1)` (same value), does `computed` or `effect` re-run?"
- *Winning Answer:* **No.** Signals use equality checking (`Object.is` by default) and skip notifications when the value hasn't changed.

---

### Scenario 11: [Angular] RxJS Basics: Cold `Observable` vs `Subject` vs `BehaviorSubject`

**Scenario / Question:**
Why does subscribing twice to `http.get('/api/users')` fire **two** HTTP requests, whereas subscribing twice to a `BehaviorSubject` does not?

**Plain-English Intuition:**
- A **Cold `Observable`** (like `HttpClient.get`) is like a **Netflix movie**: every subscriber gets their own independent playback from the start (2 subscribers = 2 HTTP requests).
- A **`Subject`** is like a **live TV broadcast** (hot/multicast): subscribers share the same stream, and latecomers miss past events.
- A **`BehaviorSubject`** is a `Subject` with a **current value**—late subscribers immediately receive the latest value upon subscribing.

**What the Interviewer Evaluates:**
- Cold vs Hot observables.
- Knowing `BehaviorSubject` requires an initial value and exposes `.getValue()`.

**Standout Technical Answer with Commented Code:**
```typescript
import { BehaviorSubject } from 'rxjs';

export class ThemeService {
  // Private writable BehaviorSubject; public readonly Observable!
  private themeSubject = new BehaviorSubject<'light' | 'dark'>('light');
  theme$ = this.themeSubject.asObservable();

  setTheme(mode: 'light' | 'dark') {
    this.themeSubject.next(mode);
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why should a service expose `themeSubject.asObservable()` instead of making `themeSubject` `public`?"
- *Winning Answer:* Encapsulation! If `themeSubject` is `public`, any component can call `.next()` or `.complete()` and corrupt global state. `.asObservable()` exposes a read-only stream.

---

### Scenario 12: [Angular] Typed Reactive Forms (`NonNullableFormBuilder`)

**Scenario / Question:**
In older Angular, `form.value.email` was typed as `any` and calling `form.reset()` turned every string field into `null`! How do Angular 14+ **Typed Forms** and `NonNullableFormBuilder` fix this?

**Plain-English Intuition:**
Angular's `FormGroup` and `FormControl` are now **strictly typed** by default: `new FormControl('')` infers `FormControl<string | null>` (because `.reset()` resets to `null`). Injecting `NonNullableFormBuilder` (`nonNullable: true`) ensures `.reset()` reverts to the **initial value** (`''`), so `form.getRawValue().email` is guaranteed `string`, never `null` or `undefined`!

**What the Interviewer Evaluates:**
- `FormControl<T>` strict typing.
- `form.value` (partial, excludes disabled controls) vs `form.getRawValue()` (includes disabled controls!).

**Standout Technical Answer with Commented Code:**
```typescript
import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `<form [formGroup]="form" (ngSubmit)="submit()">...</form>`,
})
export class LoginComponent {
  private fb = inject(NonNullableFormBuilder);

  form = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    rememberMe: [false],
  });

  submit() {
    if (this.form.invalid) return;
    // `getRawValue()` is strictly `{ email: string; rememberMe: boolean }`!
    const payload = this.form.getRawValue();
    console.log(payload.email.toLowerCase());
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why is `form.value.email` still typed as `string | undefined` even with `NonNullableFormBuilder`?"
- *Winning Answer:* Because if a control is **disabled** (`form.controls.email.disable()`), Angular omits it from `form.value`! Use `form.getRawValue()` when you need all fields guaranteed present.

---

### Scenario 13: [Angular] Functional HTTP Interceptors & Route Guards

**Scenario / Question:**
How do you attach a Bearer JWT token to every outgoing `HttpClient` request and protect an admin route in modern Angular without class-based `implements HttpInterceptor` / `CanActivate` boilerplate?

**Plain-English Intuition:**
Angular 15+ replaced verbose class-based interceptors and guards with **plain TypeScript functions** (`HttpInterceptorFn`, `CanActivateFn`) that can directly call `inject()` to grab `AuthService` or `Router`!

**What the Interviewer Evaluates:**
- Functional `HttpInterceptorFn` + `req.clone()` (HTTP requests are immutable!).
- Functional `CanActivateFn` returning `boolean | UrlTree`.

**Standout Technical Answer with Commented Code:**
```typescript
import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = localStorage.getItem('jwt');
  // HttpRequest is immutable -> must clone to add headers!
  const authReq = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;
  return next(authReq);
};

export const adminGuard: CanActivateFn = () => {
  const router = inject(Router);
  const isAdmin = true; // inject(AuthService).isAdmin()
  // Returning a UrlTree is cleaner than calling `router.navigate()` + returning `false`.
  return isAdmin ? true : router.createUrlTree(['/forbidden']);
};
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "How do you register `authInterceptor` in a standalone Angular app?"
- *Winning Answer:* In `app.config.ts`: `provideHttpClient(withInterceptors([authInterceptor]))`. Note that `HttpInterceptorFn`s execute in the **exact array order** listed.

---
## Tier 2: Intermediate (Mid-Level) — Scenarios 14–26

### Scenario 14: [React] Stale Closures in `useEffect` / `setInterval`

**Scenario / Question:**
You create a `setInterval` inside `useEffect(..., [])` that logs `count` every second. Even after clicking "Increment" five times, the interval keeps logging `0`! Why?

**Plain-English Intuition:**
When the component first mounts, `count` is `0`. The `useEffect` callback captures that initial render's `count` (`0`) inside its JavaScript closure. Because the dependency array is `[]`, the effect never re-runs—so the `setInterval` callback is permanently staring at a **photograph of `count = 0`** from render #1!

**What the Interviewer Evaluates:**
- Understanding lexical closures per render in React.
- Knowing the 3 fixes: functional updater (`setCount(c => c + 1)`), `useRef` mirror for reading latest state without restarting the interval, or adding `[count]` (if restarting the timer is acceptable).

**Standout Technical Answer with Commented Code:**
```tsx
import { useEffect, useRef, useState } from 'react';

export function LiveTicker() {
  const [count, setCount] = useState(0);
  const latestCount = useRef(count);
  latestCount.current = count; // Always points to latest value without restarting interval

  useEffect(() => {
    const id = setInterval(() => {
      // GOOD: Reads `.current` from mutable ref -> never stale!
      console.log('Latest count:', latestCount.current);
      // If updating state, functional updater also avoids stale closure:
      // setCount(c => c + 1);
    }, 1000);
    return () => clearInterval(id);
  }, []);

  return <button onClick={() => setCount((c) => c + 1)}>Count: {count}</button>;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Is it safe to write `latestCount.current = count` directly during render?"
- *Winning Answer:* Strictly speaking in React Concurrent Rendering, mutating refs during render can tear if a render is abandoned—the purist pattern is updating `latestCount.current = count` inside a `useLayoutEffect` or `useEffect`, or using React 19's `useEffectEvent`!

---

### Scenario 15: [React] `useMemo` & `useCallback` + `React.memo`: When They Help vs Hurt

**Scenario / Question:**
A teammate wraps *every* function in `useCallback` and *every* component in `React.memo`. Why can this actually make an app **slower**, and when do they actually help?

**Plain-English Intuition:**
`useCallback`, `useMemo`, and `React.memo` aren't free—they allocate memory for dependency arrays and run `Object.is` comparisons on every render. Wrapping a cheap `<Button onClick={useCallback(...)} />` costs more than just re-rendering `<Button />`! They only pay off when:
1. A child is **genuinely expensive** (e.g., 500-row chart/table) AND wrapped in `React.memo`, so `useCallback` keeps its prop reference stable.
2. A computation is **CPU-heavy** (sorting/filtering 10,000 items).
3. A value/callback is a **dependency of `useEffect`** in a custom hook.

**What the Interviewer Evaluates:**
- Knowing `useCallback` is useless *unless* the child is memoized (`React.memo`) or it's in an effect dependency array.
- Knowing the **React Compiler** (React 19) automates memoization at build time.

**Standout Technical Answer with Commented Code:**
```tsx
import { memo, useCallback, useMemo, useState } from 'react';

const ExpensiveChart = memo(function ExpensiveChart({
  data,
  onPointClick,
}: {
  data: number[];
  onPointClick: (idx: number) => void;
}) {
  return <div onClick={() => onPointClick(0)}>Points: {data.length}</div>;
});

export function Dashboard({ rawItems }: { rawItems: number[] }) {
  const [filter, setFilter] = useState(0);

  // 1. Memoize expensive array transformation so `ExpensiveChart` gets a stable `data` ref.
  const filtered = useMemo(
    () => rawItems.filter((n) => n > filter),
    [rawItems, filter]
  );

  // 2. Memoize callback ONLY because `ExpensiveChart` is wrapped in `React.memo`.
  const handlePointClick = useCallback((idx: number) => {
    console.log('Clicked', idx);
  }, []);

  return <ExpensiveChart data={filtered} onPointClick={handlePointClick} />;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why does `<ExpensiveChart data={filtered}><Icon /></ExpensiveChart>` STILL re-render even with `React.memo`?"
- *Winning Answer:* Because `children` is just a prop (`<Icon />` = `React.createElement(Icon)`), which creates a **new React element object** on every parent render, failing `React.memo`'s shallow prop comparison!

---

### Scenario 16: [React] `useReducer` + Context Splitting

**Scenario / Question:**
You put `{ state, dispatch }` into a single React Context. Why does every component that only needs `dispatch` (like a "Add Item" button) still re-render whenever `state` changes?

**Plain-English Intuition:**
When a `Context.Provider`'s `value` changes, **every** consumer calling `useContext(AppContext)` re-renders—even if it only destructures `dispatch` (which never changes!). The fix is **Context Splitting**: put `state` in `StateContext` and `dispatch` in `DispatchContext`. Since `dispatch` from `useReducer` has a **guaranteed stable identity forever**, buttons that only consume `DispatchContext` never re-render!

**What the Interviewer Evaluates:**
- Understanding React Context propagation (no built-in selector support).
- Context splitting pattern (`StateContext` + `DispatchContext`).

**Standout Technical Answer with Commented Code:**
```tsx
import { createContext, Dispatch, useContext, useReducer } from 'react';

type Action = { type: 'inc' } | { type: 'dec' };
const StateCtx = createContext<number>(0);
const DispatchCtx = createContext<Dispatch<Action>>(() => {});

export function CounterProvider({ children }: { children: React.ReactNode }) {
  const [count, dispatch] = useReducer((s: number, a: Action) => (a.type === 'inc' ? s + 1 : s - 1), 0);
  return (
    <StateCtx.Provider value={count}>
      {/* `dispatch` identity is guaranteed stable by React -> consumers never re-render on `count` change */}
      <DispatchCtx.Provider value={dispatch}>{children}</DispatchCtx.Provider>
    </StateCtx.Provider>
  );
}

export function IncrementButton() {
  const dispatch = useContext(DispatchCtx);
  return <button onClick={() => dispatch({ type: 'inc' })}>+</button>;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What if `StateCtx` holds a large object `{ user, theme, notifications }` and components only want `theme`?"
- *Winning Answer:* React Context has no selector mechanism (`useContextSelector` isn't built-in). Either split into smaller contexts (`ThemeContext`, `UserContext`) or switch to **Zustand** / **Redux Toolkit**, which support fine-grained slice selectors!

---

### Scenario 17: [React] `Zustand` vs `Redux Toolkit`

**Scenario / Question:**
When choosing a client state manager for a new React app, how do you decide between **Zustand** and **Redux Toolkit (RTK)**?

**Plain-English Intuition:**
- **Zustand**: Minimalist, hook-based external store (~1 KB). No `<Provider>` boilerplate, direct `set`/`get` actions, and granular selector subscriptions (`useStore(s => s.user)`). Ideal for **small-to-medium apps or isolated UI state** (modals, filters, multi-step wizards).
- **Redux Toolkit (RTK)**: Opinionated, structured architecture with `createSlice` (uses **Immer** so you can write `state.items.push(x)` safely!), Redux DevTools time-travel debugging, middleware (`listenerMiddleware`), and strict action-event traceability. Ideal for **large teams / complex domain state** (collaborative editors, trading terminals) where auditability and strict conventions matter.

**What the Interviewer Evaluates:**
- Knowing neither is for *server cache* (use TanStack Query / RTK Query for that!).
- Understanding Immer structural sharing in RTK vs Zustand selectors.

**Standout Technical Answer with Commented Code:**
```ts
// Zustand: zero-boilerplate store with selector-based subscriptions
import { create } from 'zustand';

interface CartStore {
  items: string[];
  addItem: (item: string) => void;
}

export const useCartStore = create<CartStore>((set) => ({
  items: [],
  addItem: (item) => set((state) => ({ items: [...state.items, item] })),
}));

// In component: ONLY re-renders when `items.length` changes!
// const count = useCartStore((s) => s.items.length);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "In Redux Toolkit's `createSlice`, why doesn't `state.items.push(action.payload)` violate React immutability?"
- *Winning Answer:* RTK wraps reducers in **Immer**, which passes a `Proxy` (`draft`)—Immer records your mutations and produces a brand-new immutable object with structural sharing under the hood.

---

### Scenario 18: [React] `TanStack Query`: `staleTime` vs `gcTime`, Query Keys & Invalidation

**Scenario / Question:**
Explain the difference between `staleTime` and `gcTime` (formerly `cacheTime`) in **TanStack Query**. Why does TanStack Query refetch on window focus by default?

**Plain-English Intuition:**
- **`staleTime`** (default `0`): *"How long is cached data considered **fresh**?"* While fresh, mounting 5 components with the same `queryKey` reads from cache with **0 network requests**. Once stale, TanStack Query returns the cached data *immediately* (fast UI!) while silently refetching in the background (**stale-while-revalidate**).
- **`gcTime`** (default `5 minutes`): *"How long should **unused** cached data (0 active observers/mounted components) stay in memory before garbage collection?"*
Refetching on window focus ensures users returning to a stale browser tab after 10 minutes see up-to-date data automatically.

**What the Interviewer Evaluates:**
- Clear distinction between `staleTime` (freshness) and `gcTime` (memory retention).
- Hierarchical `queryKey`s (`['orders', { status, page }]`) for targeted `invalidateQueries`.

**Standout Technical Answer with Commented Code:**
```tsx
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

export function useOrders(status: string) {
  return useQuery({
    queryKey: ['orders', status], // Deterministic key: refetch when `status` changes
    queryFn: () => fetch(`/api/orders?status=${status}`).then((r) => r.json()),
    staleTime: 30_000, // Fresh for 30s -> no duplicate network calls on quick tab switches
    gcTime: 5 * 60_000, // Keep inactive cache for 5 min
  });
}

export function useCreateOrder() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: { total: number }) => fetch('/api/orders', { method: 'POST', body: JSON.stringify(body) }),
    onSuccess: () => {
      // Invalidates ALL `['orders', ...]` queries regardless of status filter!
      qc.invalidateQueries({ queryKey: ['orders'] });
    },
  });
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If `gcTime` is shorter than `staleTime` (e.g., `staleTime: 10 min`, `gcTime: 1 min`), what happens when the user navigates away for 2 minutes and comes back?"
- *Winning Answer:* Because there were 0 active subscribers for 2 minutes (`> gcTime`), the cache entry was **garbage-collected**! When the user returns, TanStack Query has no cached data and must show a loading spinner and fetch from scratch. `gcTime` should always be `>= staleTime`.

---

### Scenario 19: [React] React Router Data Loaders, `useNavigation` & Error Boundaries

**Scenario / Question:**
Why do traditional `useEffect` fetches inside nested components cause **network waterfalls** (parent loads -> renders child -> child starts fetching), and how do React Router `loader`s fix this?

**Plain-English Intuition:**
With `useEffect`, a child component cannot even start fetching until its parent finishes fetching and mounts it (a serial waterfall). React Router's **`loader` functions** run **in parallel for all matched routes** *as soon as the user clicks the link*, before the components even render!

**What the Interviewer Evaluates:**
- Eliminating fetch-on-render waterfalls.
- Global pending UI via `useNavigation().state === 'loading'` and route-scoped `errorElement`.

**Standout Technical Answer with Commented Code:**
```tsx
import { createBrowserRouter, useLoaderData, useNavigation } from 'react-router-dom';

async function userLoader({ params }: { params: { id?: string } }) {
  const res = await fetch(`/api/users/${params.id}`);
  if (!res.ok) throw new Response('Not Found', { status: 404 });
  return res.json();
}

function UserPage() {
  const user = useLoaderData() as { name: string };
  const navigation = useNavigation();
  if (navigation.state === 'loading') return <div>Navigating...</div>;
  return <h1>{user.name}</h1>;
}

export const router = createBrowserRouter([
  { path: '/users/:id', element: <UserPage />, loader: userLoader, errorElement: <div>User error!</div> },
]);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "How do you combine React Router `loader`s with **TanStack Query** so you get both parallel preloading AND client-side caching?"
- *Winning Answer:* Call `queryClient.ensureQueryData({ queryKey, queryFn })` inside the `loader`! That fetches on the first visit (parallelized) and resolves instantaneously from TanStack Query's cache on subsequent visits.

---

### Scenario 20: [Angular] `RxJS` Flattening Operators: `switchMap` vs `mergeMap` vs `exhaustMap` vs `concatMap`

**Scenario / Question:**
Give a concrete UI use-case for each of the 4 RxJS flattening operators: `switchMap`, `mergeMap`, `exhaustMap`, and `concatMap`.

**Plain-English Intuition:**
All 4 subscribe to an inner `Observable` (like an HTTP request) when an outer event fires—they differ in **what happens when a new outer event arrives while the previous inner Observable is still running**:
1. **`switchMap`** ("Cancel previous"): Typeahead **search box**—cancel the old HTTP search if the user types a new letter.
2. **`mergeMap`** ("Run all in parallel"): **Batch delete / analytics pings**—fire all requests concurrently without cancelling any.
3. **`exhaustMap`** ("Ignore new until done"): **Login / Checkout submit button**—ignore frantic double-clicks while the payment request is in flight!
4. **`concatMap`** ("Queue sequentially"): **Ordered file uploads / step-by-step DB writes**—run #2 only after #1 completes.

**What the Interviewer Evaluates:**
- Exact behavioral distinction of all 4 operators.
- Recognizing the danger of `switchMap` on writes (see War Room Scenario 46!).

**Standout Technical Answer with Commented Code:**
```typescript
import { FormControl } from '@angular/forms';
import { debounceTime, distinctUntilChanged, exhaustMap, switchMap } from 'rxjs';

// 1. Search typeahead -> `switchMap` cancels stale HTTP requests!
searchControl.valueChanges.pipe(
  debounceTime(300),
  distinctUntilChanged(),
  switchMap((query) => http.get(`/api/search?q=${query}`))
);

// 2. Submit button -> `exhaustMap` ignores double-clicks while request is in flight!
submitClick$.pipe(
  exhaustMap(() => http.post('/api/checkout', payload))
);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "In a search typeahead with `switchMap`, if the user types `'a'`, then `'ab'` 50ms later, does `switchMap` actually cancel the network request in the browser?"
- *Winning Answer:* **Yes!** Angular's `HttpClient` wraps `XMLHttpRequest` / `fetch` with `AbortController`—when `switchMap` unsubscribes from the inner `HttpClient` observable, the browser aborts the in-flight HTTP request!

---

### Scenario 21: [Angular] `RxJS` Memory Leaks & `takeUntilDestroyed`

**Scenario / Question:**
Why do `HttpClient.get()` subscriptions auto-complete without leaking, whereas subscribing to `router.events`, `interval(1000)`, or a shared `BehaviorSubject` inside a component causes a **memory leak** if not unsubscribed?

**Plain-English Intuition:**
`HttpClient.get()` emits 1 value and calls `complete()`, which tears down the subscription automatically. Infinite streams (`interval`, `fromEvent`, `BehaviorSubject`, `ActivatedRoute.params`) **never complete**—if the component is destroyed while still subscribed, the `Observable` holds a reference to the component's closure (`this`), keeping the entire detached component tree pinned in memory forever!

**What the Interviewer Evaluates:**
- Knowing finite vs infinite observables.
- Using `async` pipe, `toSignal()`, or Angular 16+ `takeUntilDestroyed()` instead of manual `Subject` + `ngOnDestroy` boilerplate.

**Standout Technical Answer with Commented Code:**
```typescript
import { Component, DestroyRef, inject, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { interval } from 'rxjs';

@Component({ selector: 'app-poller', standalone: true, template: '' })
export class PollerComponent implements OnInit {
  private destroyRef = inject(DestroyRef);

  ngOnInit() {
    // Automatically unsubscribes when PollerComponent is destroyed!
    interval(5000)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((tick) => console.log('Poll', tick));
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why did `takeUntilDestroyed()` throw `NG0203` when called inside `ngOnInit()` without passing `this.destroyRef`?"
- *Winning Answer:* Calling `takeUntilDestroyed()` with no arguments calls `inject(DestroyRef)` internally, which only works in an **injection context** (constructor or field initializer). Inside `ngOnInit()`, you must pass `this.destroyRef` captured as a class field!

---

### Scenario 22: [Angular] `ChangeDetectionStrategy.OnPush` & Immutability

**Scenario / Question:**
You switch a component to `ChangeDetectionStrategy.OnPush`, and suddenly clicking "Add Item" (`this.items.push(newItem)`) no longer updates the UI! Why?

**Plain-English Intuition:**
With `Default` strategy, Angular checks every component in the tree on every browser event. With `OnPush`, Angular **skips** checking the component unless:
1. An `@Input()` / `input()` **reference** changes (`===` fails).
2. A DOM event originates inside the component (or its children).
3. An `async` pipe emits or a **Signal** read in the template updates.
4. You manually call `cdr.markForCheck()`.
Mutating `this.items.push(newItem)` keeps the **same array reference**, so if `items` came from an `@Input()`, `OnPush` assumes nothing changed!

**What the Interviewer Evaluates:**
- Exact triggers for `OnPush`.
- Immutable array/object updates (`[...items, newItem]`) or `Signals`.

**Standout Technical Answer with Commented Code:**
```typescript
import { ChangeDetectionStrategy, Component, input } from '@angular/core';

@Component({
  selector: 'app-user-list',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `@for (u of users(); track u) { <li>{{ u }}</li> }`,
})
export class UserListComponent {
  // Signal-based `input()` automatically marks the view dirty when parent passes a new array!
  users = input.required<string[]>();
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What is the difference between `ChangeDetectorRef.markForCheck()` and `detectChanges()`?"
- *Winning Answer:* `markForCheck()` flags this component and its ancestors as dirty for the **next** scheduled change-detection cycle; `detectChanges()` runs change detection **synchronously right now** on this component and its children.

---

### Scenario 23: [Angular] `NgRx` Store / Effects vs `NgRx SignalStore`

**Scenario / Question:**
When would you choose classic **NgRx Store + Effects** vs **NgRx SignalStore** (`signalStore`) in an Angular 18/19 enterprise app?

**Plain-English Intuition:**
- **Classic NgRx Store + Effects**: Event-driven Redux architecture (`Action -> Reducer -> Selector`, `Effect` for side effects). Best when multiple unrelated features react to the **same global event** (`[Auth] Logout` clears Cart, Notifications, and Profile simultaneously) and you want Redux DevTools time-travel.
- **NgRx SignalStore**: Lightweight, Signal-first, **zero-action-boilerplate** store with `withState`, `withComputed`, `withMethods`, and `rxMethod` for async RxJS streams. Ideal for **feature-level or component-scoped state** without writing 4 files (`actions.ts`, `reducer.ts`, `selectors.ts`, `effects.ts`).

**What the Interviewer Evaluates:**
- Architectural trade-offs (global event-bus vs local/feature SignalStore).
- Understanding `rxMethod` for bridging Signals + RxJS cancellation in SignalStore.

**Standout Technical Answer with Commented Code:**
```typescript
import { computed, inject } from '@angular/core';
import { signalStore, withComputed, withMethods, withState, patchState } from '@ngrx/signals';

export const CounterStore = signalStore(
  { providedIn: 'root' },
  withState({ count: 0 }),
  withComputed(({ count }) => ({
    double: computed(() => count() * 2),
  })),
  withMethods((store) => ({
    increment: () => patchState(store, { count: store.count() + 1 }),
  }))
);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Can `NgRx SignalStore` still handle RxJS race conditions like `switchMap` for search?"
- *Winning Answer:* **Yes!** Use `rxMethod<string>(pipe(debounceTime(300), switchMap(...)))` from `@ngrx/signals/rxjs-interop`, which gives you full RxJS cancellation inside a SignalStore!

---

### Scenario 24: [Angular] `toSignal()` & `toObservable()` Interop

**Scenario / Question:**
You have an existing `HttpClient` service returning `Observable<User[]>` and want to use it with Signals in your template without the `async` pipe. What happens if you call `toSignal(this.userService.getUsers())` inside `ngOnInit()`?

**Plain-English Intuition:**
`toSignal()` subscribes to the `Observable` immediately and stores the latest emission in a Signal, automatically unsubscribing when the component is destroyed via `DestroyRef`. Because it injects `DestroyRef`, calling `toSignal()` inside `ngOnInit()` throws `NG0203`! Always initialize `toSignal()` as a **class field** (or pass `{ injector }`).

**What the Interviewer Evaluates:**
- Knowing `toSignal()` requires an injection context and an `initialValue` (unless `requireSync: true` for `BehaviorSubject`).
- Knowing `toObservable()` emits asynchronously via an `effect()` (so rapid synchronous signal updates coalesce into the final value!).

**Standout Technical Answer with Commented Code:**
```typescript
import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { HttpClient } from '@angular/common/http';

@Component({
  selector: 'app-users',
  standalone: true,
  template: `@for (u of users(); track u) { <div>{{ u }}</div> }`,
})
export class UsersComponent {
  private http = inject(HttpClient);
  // Field initializer = valid injection context! Auto-unsubscribes on destroy.
  users = toSignal(this.http.get<string[]>('/api/users'), { initialValue: [] });
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If a Signal changes `1 -> 2 -> 3` synchronously in one function, what does `toObservable(mySignal)` emit?"
- *Winning Answer:* It only emits **`3`**! Because `toObservable` uses an Angular `effect()` under the hood, which schedules and coalesces updates after synchronous execution finishes.

---

### Scenario 25: [Angular] Testing with `TestBed` & `HttpTestingController`

**Scenario / Question:**
How do you unit-test an Angular service that injects `HttpClient` without making real network calls, and how do you assert that no unexpected HTTP requests were fired?

**Plain-English Intuition:**
Use `provideHttpClient()` + `provideHttpClientTesting()` in `TestBed.configureTestingModule`. Inject `HttpTestingController` to intercept outgoing requests (`httpMock.expectOne('/api/users')`), flush mock JSON responses (`req.flush([...])`), and call `httpMock.verify()` in `afterEach` to fail the test if any unexpected or unfulfilled requests remain!

**What the Interviewer Evaluates:**
- Modern standalone testing setup (`provideHttpClientTesting()` instead of deprecated `HttpClientTestingModule`).
- Always calling `httpMock.verify()`.

**Standout Technical Answer with Commented Code:**
```typescript
import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

describe('Users API', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify()); // Ensures no dangling/unexpected requests

  it('fetches users', () => {
    let result: string[] = [];
    http.get<string[]>('/api/users').subscribe((res) => (result = res));

    const req = httpMock.expectOne('/api/users');
    expect(req.request.method).toBe('GET');
    req.flush(['Alice', 'Bob']);
    expect(result).toEqual(['Alice', 'Bob']);
  });
});
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "In a component test using Signals or `OnPush`, why do you call `fixture.detectChanges()` (or `await fixture.whenStable()`)?"
- *Winning Answer:* `TestBed` doesn't run automatic change detection on component creation—calling `fixture.detectChanges()` triggers initial binding and template updates so `nativeElement.textContent` reflects your Signal/state values.

---

### Scenario 26: [React] Testing with Vitest + React Testing Library + MSW

**Scenario / Question:**
Why does **React Testing Library (RTL)** discourage testing internal component state or mocking `fetch` globally with `vi.fn()`, and how does **MSW (Mock Service Worker)** improve integration tests?

**Plain-English Intuition:**
Testing internal state (`wrapper.state().isOpen`) couples tests to implementation details—refactoring `useState` to `useReducer` breaks tests even when the UI still works! RTL tests **user-visible behavior** (`getByRole('button', { name: /submit/i })`, `userEvent.click()`). **MSW** intercepts actual `fetch`/`axios` requests at the network layer, so your real `TanStack Query` / `React Router` / error-handling code runs unmodified!

**What the Interviewer Evaluates:**
- Accessible queries (`getByRole`, `getByLabelText`) over `getByTestId`.
- `findBy*` (async) vs `getBy*` (sync throws) vs `queryBy*` (asserting absence).
- Network-level mocking with MSW.

**Standout Technical Answer with Commented Code:**
```tsx
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';

const server = setupServer(
  http.get('/api/profile', () => HttpResponse.json({ name: 'Ada' }))
);

// beforeAll(() => server.listen()); afterEach(() => server.resetHandlers()); afterAll(() => server.close());

test('displays loaded user name after clicking load', async () => {
  const user = userEvent.setup();
  render(<ProfileWidget />);
  await user.click(screen.getByRole('button', { name: /load profile/i }));
  // `findByText` automatically waits/retries until the async MSW response renders!
  expect(await screen.findByText('Ada')).toBeInTheDocument();
});
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why use `queryByText('Error')` instead of `getByText('Error')` when asserting an element is NOT in the DOM?"
- *Winning Answer:* `getByText` **throws immediately** if the element isn't found, before `expect(...).not.toBeInTheDocument()` even runs! `queryByText` returns `null` when absent.

---
## Tier 3: Advanced (Senior) — Scenarios 27–39

### Scenario 27: [React] Fiber Architecture: Work-In-Progress Tree, Time-Slicing & Lanes

**Scenario / Question:**
Why did React rewrite its core reconciler from the legacy Stack Reconciler to **Fiber** in React 16+, and how does Fiber enable **Concurrent Rendering** without freezing the browser's main thread?

**Plain-English Intuition:**
The old Stack Reconciler walked the component tree **recursively**: once it started rendering 5,000 components, it couldn't pause until the entire JS call stack finished—causing dropped frames if the user typed or clicked!
**Fiber** turns the tree into a **linked list of Fiber nodes** (`child`, `sibling`, `return`) processed in a `while` loop. Because it's an iterative loop, React can **pause** rendering mid-tree every ~5ms, let the browser paint a keystroke (high-priority **Lane**), and resume—or throw away—the **Work-In-Progress (WIP)** tree before swapping it atomically during the synchronous **Commit phase**!

**What the Interviewer Evaluates:**
- Two phases: **Render phase** (pure, interruptible, builds WIP tree) vs. **Commit phase** (synchronous, mutates DOM, runs `useLayoutEffect`).
- Priority **Lanes** (SyncLane for typing vs TransitionLane for background filtering).

**Standout Technical Answer with Commented Code:**
```tsx
// Render phase MUST be pure (can run multiple times or be aborted by Fiber!).
// Commit phase runs ONCE after WIP tree is complete:
function FiberLifecycleDemo({ value }: { value: string }) {
  // BAD: Side effects directly in render body can execute twice or on abandoned renders!
  // localStorage.setItem('val', value);

  // GOOD: Side effects belong in `useEffect` / `useLayoutEffect` (Commit phase).
  return <div>{value}</div>;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What is the difference between `useEffect` and `useLayoutEffect` in the Commit phase?"
- *Winning Answer:* `useLayoutEffect` runs **synchronously after DOM mutations, BEFORE the browser paints**—use it only for measuring DOM layout (`getBoundingClientRect`) to prevent visual flicker. `useEffect` runs **asynchronously after the browser paints**, keeping UI responsive.

---

### Scenario 28: [React] Concurrent Rendering: `useTransition` vs `useDeferredValue` vs Debouncing

**Scenario / Question:**
Typing into a search box that filters 10,000 rows feels sluggish. When should you use `useTransition`, `useDeferredValue`, or `debounce`?

**Plain-English Intuition:**
- **`debounce(300ms)`**: Delays work by a fixed timer—even on a fast M3 MacBook, the user artificially waits 300ms! Great for **network API calls** (reduces server load), bad for local CPU filtering.
- **`useTransition`**: Wraps the *state setter* (`startTransition(() => setFilter(val))`). The input updates immediately at 60fps (`SyncLane`), while the 10,000-row list renders interruptibly in the background (`TransitionLane`)—with an `isPending` boolean!
- **`useDeferredValue(query)`**: Used when you **don't control the state setter** (e.g., `query` comes from props or a parent). React keeps the old list visible while rendering the new list in the background.

**What the Interviewer Evaluates:**
- Knowing `useTransition` is for *setters you own*, `useDeferredValue` is for *values/props*, and `debounce` is for *network throttling*.

**Standout Technical Answer with Commented Code:**
```tsx
import { useState, useTransition } from 'react';

export function FilterableTable({ rows }: { rows: string[] }) {
  const [input, setInput] = useState('');
  const [filter, setFilter] = useState('');
  const [isPending, startTransition] = useTransition();

  const onChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const next = e.target.value;
    setInput(next); // Urgent: keep input responsive at 60fps!
    startTransition(() => {
      setFilter(next); // Non-urgent: interruptible by next keystroke!
    });
  };

  const visible = rows.filter((r) => r.includes(filter));
  return (
    <>
      <input value={input} onChange={onChange} />
      {isPending && <span>Updating...</span>}
      <ul>{visible.map((r, i) => <li key={i}>{r}</li>)}</ul>
    </>
  );
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Can you wrap a controlled `<input>`'s `setInput(e.target.value)` inside `startTransition`?"
- *Winning Answer:* **No!** Controlled inputs must update synchronously; putting `setInput` in `startTransition` makes typing feel laggy or drop characters. Keep `setInput` urgent and only defer the derived heavy view state.

---

### Scenario 29: [React] React Server Components (RSC) vs SSR & `"use client"` Boundaries

**Scenario / Question:**
How do **React Server Components (RSC)** differ from traditional **Server-Side Rendering (SSR)**, and does `"use client"` mean a component *doesn't* render on the server?

**Plain-English Intuition:**
- **Traditional SSR**: Renders components to HTML on the server, **then downloads ALL component JS to the browser** to hydrate everything!
- **RSC**: Server Components run **ONLY on the server**—they can `await db.query(...)` directly, import heavy markdown/date libraries, and ship **0 KB of JavaScript** to the browser!
- **`"use client"`** marks the **serialization boundary** where interactivity (`useState`, `onClick`) begins. Crucial subtlety: `"use client"` components **still pre-render to HTML during SSR** for fast First Contentful Paint, and then hydrate on the client!

**What the Interviewer Evaluates:**
- RSC (0 KB client JS, direct DB access, non-interactive) vs Client Components (hydrated, interactive).
- Knowing props passed from Server -> Client must be **JSON-serializable** (no functions or class instances!).

**Standout Technical Answer with Commented Code:**
```tsx
// ServerComponent.tsx (NO "use client" -> 0 KB shipped to browser!)
import { db } from '@/lib/db';
import { LikeButton } from './LikeButton'; // Client Component

export default async function PostPage({ id }: { id: string }) {
  const post = await db.post.findUnique({ where: { id } });
  // Pass only serializable primitives/JSON across the boundary:
  return (
    <article>
      <h1>{post.title}</h1>
      <LikeButton postId={post.id} initialLikes={post.likes} />
    </article>
  );
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If you import a Server Component *inside* a `'use client'` file, does it still run on the server?"
- *Winning Answer:* **No!** Importing a component into a `"use client"` module pulls it into the client bundle (turning it into a Client Component—and crashing if it imports `fs` or `db`). Instead, pass the Server Component as **`children`** prop from a Server parent into the Client wrapper!

---

### Scenario 30: [React] React 19: `useActionState`, `useOptimistic` & `use()`

**Scenario / Question:**
How do React 19's `useActionState` and `useOptimistic` simplify form mutations and instant UI feedback compared to manual `isLoading` + `error` `useState` boilerplate?

**Plain-English Intuition:**
- **`useActionState(actionFn, initialState)`**: Automatically tracks `[state, formAction, isPending]` for async form submissions or Server Actions—eliminating manual `try/catch/finally` + `setIsLoading(true)` boilerplate.
- **`useOptimistic(serverState, updateFn)`**: Immediately shows the predicted new UI state (e.g., adding a comment) while the async request is in flight, and **automatically reverts** to `serverState` when the action settles or fails!

**What the Interviewer Evaluates:**
- Fluency with React 19 primitives (`useActionState`, `useOptimistic`, `use(Promise)`).

**Standout Technical Answer with Commented Code:**
```tsx
import { useActionState, useOptimistic } from 'react';

export function LikeCounter({ likes, onLike }: { likes: number; onLike: () => Promise<number> }) {
  const [optimisticLikes, addOptimistic] = useOptimistic(likes, (curr, delta: number) => curr + delta);

  const [error, submitAction, isPending] = useActionState(async () => {
    addOptimistic(1); // Instant UI update!
    try {
      await onLike();
      return null;
    } catch {
      return 'Failed to save like';
    }
  }, null);

  return (
    <form action={submitAction}>
      <button disabled={isPending}>Likes: {optimisticLikes}</button>
      {error && <span>{error}</span>}
    </form>
  );
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Unlike hooks like `useState`, can `use(promise)` or `use(Context)` in React 19 be called inside an `if` block?"
- *Winning Answer:* **Yes!** `use()` is the one React hook-like API that **can** be called conditionally inside `if` statements and loops (though `use(promise)` still requires a `<Suspense>` boundary above it).

---

### Scenario 31: [React] `TanStack Query` Optimistic Updates with Rollback

**Scenario / Question:**
Walk through how to implement an optimistic "Toggle Todo" mutation in **TanStack Query** that updates the cache immediately, rolls back cleanly if the server returns HTTP 500, and avoids race conditions with in-flight refetches.

**Plain-English Intuition:**
In `useMutation`:
1. **`onMutate`**: **Cancel** any in-flight `['todos']` refetches (`cancelQueries`) so stale server responses don't overwrite your optimistic edit! Snapshot the previous cache (`getQueryData`), then optimistically update (`setQueryData`), and return `{ previous }`.
2. **`onError`**: Restore `{ previous }` from context!
3. **`onSettled`**: Always `invalidateQueries(['todos'])` so client and server converge.

**What the Interviewer Evaluates:**
- Knowing `await qc.cancelQueries(...)` is critical to prevent stale-refetch overwrite races.
- Clean rollback in `onError` + reconciliation in `onSettled`.

**Standout Technical Answer with Commented Code:**
```tsx
import { useMutation, useQueryClient } from '@tanstack/react-query';

interface Todo { id: string; done: boolean; }

export function useToggleTodo() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => fetch(`/api/todos/${id}/toggle`, { method: 'POST' }),
    onMutate: async (id) => {
      await qc.cancelQueries({ queryKey: ['todos'] }); // Prevent in-flight refetch race!
      const previous = qc.getQueryData<Todo[]>(['todos']);
      qc.setQueryData<Todo[]>(['todos'], (old = []) =>
        old.map((t) => (t.id === id ? { ...t, done: !t.done } : t))
      );
      return { previous };
    },
    onError: (_err, _id, ctx) => {
      if (ctx?.previous) qc.setQueryData(['todos'], ctx.previous); // Rollback!
    },
    onSettled: () => qc.invalidateQueries({ queryKey: ['todos'] }),
  });
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If you only need optimistic UI in *one* component (not shared across the cache), is there a simpler alternative in TanStack Query v5?"
- *Winning Answer:* Yes! Use `const { variables, isPending } = useMutation(...)`—render `variables` directly in the UI while `isPending` is true, with zero manual cache manipulation or rollback code!

---

### Scenario 32: [React] `Zustand` Transient Updates & Selector Stability

**Scenario / Question:**
In a real-time stock ticker or canvas app updating 60 times/sec, how do you read **Zustand** state inside a `requestAnimationFrame` loop or WebGL canvas *without* triggering 60 React re-renders per second?

**Plain-English Intuition:**
Zustand stores live *outside* React's component tree! You can call `useStore.getState()` anywhere (even outside React) or subscribe imperatively with `useStore.subscribe(...)` inside `useEffect` to mutate a DOM ref or Canvas directly—**bypassing React's reconciler completely**!

**What the Interviewer Evaluates:**
- Transient updates (`subscribe` + `getState()`).
- Using `useShallow` when a selector returns an object/array of multiple fields.

**Standout Technical Answer with Commented Code:**
```tsx
import { useEffect, useRef } from 'react';
import { create } from 'zustand';

const usePriceStore = create(() => ({ price: 100 }));

export function HighFreqTicker() {
  const spanRef = useRef<HTMLSpanElement>(null);

  useEffect(() => {
    // Transient subscription: updates DOM directly at 60fps with ZERO React re-renders!
    return usePriceStore.subscribe((state) => {
      if (spanRef.current) spanRef.current.textContent = `$${state.price}`;
    });
  }, []);

  return <span ref={spanRef}>${usePriceStore.getState().price}</span>;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why does `const { a, b } = useStore(s => ({ a: s.a, b: s.b }))` cause unnecessary re-renders (or infinite loops in React 18+ `useSyncExternalStore`)?"
- *Winning Answer:* Returning a new object literal `{ a: s.a, b: s.b }` creates a **new reference every time** `getSnapshot` runs! Wrap it in Zustand v5's `useShallow(s => ({ a: s.a, b: s.b }))` or select primitives individually.

---

### Scenario 33: [Angular] Zoneless Angular & Signal-Driven Rendering

**Scenario / Question:**
How does **Zoneless Angular** (`provideExperimentalZonelessChangeDetection` / Angular 19+ zoneless) know *when* to re-render without `Zone.js` monkey-patching `setTimeout`, `Promise`, and DOM events?

**Plain-English Intuition:**
Historically, `Zone.js` patched every browser async API (`click`, `setTimeout`, `fetch`) and told Angular *"Something happened—check the entire component tree!"* That bloated bundles (~35 KB) and caused unnecessary change detection runs.
In **Zoneless Angular**, Angular only schedules change detection when notified by **explicit reactive signals**:
1. A **Signal** read in a template changes.
2. An `async` pipe emits.
3. A template `(click)` / event listener fires.
4. `ChangeDetectorRef.markForCheck()` is called.

**What the Interviewer Evaluates:**
- Understanding what `Zone.js` actually did (and why removing it improves INP/TBT and stack traces).
- Knowing that mutating plain class properties (`this.count++` inside `setTimeout`) will **stop updating the UI** in Zoneless mode!

**Standout Technical Answer with Commented Code:**
```typescript
import { ApplicationConfig, Component, provideExperimentalZonelessChangeDetection, signal } from '@angular/core';

export const appConfig: ApplicationConfig = {
  providers: [provideExperimentalZonelessChangeDetection()],
};

@Component({
  selector: 'app-timer',
  standalone: true,
  template: `<p>Ticks: {{ ticks() }}</p>`,
})
export class TimerComponent {
  ticks = signal(0);
  constructor() {
    // In Zoneless mode, `this.plainCount++` would NOT update the template!
    // Updating a Signal automatically notifies Angular's scheduler.
    setInterval(() => this.ticks.update((t) => t + 1), 1000);
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "In Zoneless Angular, if you use a third-party jQuery/chart library callback that isn't a Signal, how do you update the template?"
- *Winning Answer:* Either update a **`signal()`** inside the callback (recommended!) or call `ChangeDetectorRef.markForCheck()`.

---

### Scenario 34: [Angular] `effect()` Pitfalls (`untracked()`, Infinite Loops & Writing Signals)

**Scenario / Question:**
Why does Angular's `effect()` throw an error by default if you write to a `signal` inside it, and when should you use `untracked()`?

**Plain-English Intuition:**
`effect()` tracks *every* signal read inside it and re-runs whenever any of them change. If you read `a()` and write `b.set(a() + 1)` inside an `effect()`, and another `effect()` reads `b()` and writes `a.set(...)`, you get an **infinite reactive cascade**! Angular blocks signal writes inside `effect()` by default to push you toward **`computed()`** or **`linkedSignal()`** for derived state. And if you *only* want to react to `userId()` while *reading* `theme()` without re-running when `theme` changes, wrap `theme()` in `untracked(() => this.theme())`!

**What the Interviewer Evaluates:**
- Preferring `computed()` / `linkedSignal()` over `effect()` for derived state.
- Using `untracked()` to prevent accidental dependencies.

**Standout Technical Answer with Commented Code:**
```typescript
import { Component, effect, signal, untracked } from '@angular/core';

@Component({ selector: 'app-logger', standalone: true, template: '' })
export class LoggerComponent {
  userId = signal(1);
  locale = signal('en-US');

  constructor() {
    effect(() => {
      const id = this.userId(); // Tracked: re-runs when `userId` changes
      const loc = untracked(() => this.locale()); // NOT tracked!
      console.log(`Log user ${id} with locale ${loc}`);
    });
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "In Angular 19, what replaced the common `effect(..., { allowSignalWrites: true })` pattern for writable state that resets when a source signal changes?"
- *Winning Answer:* **`linkedSignal()`**! For example, `selectedPage = linkedSignal(() => (this.category(), 1))` gives you a writable signal that automatically resets to `1` whenever `category()` changes, with zero `effect()` boilerplate.

---

### Scenario 35: [Angular] Hierarchical DI Modifiers & `InjectionToken`

**Scenario / Question:**
How do you inject a plain TypeScript interface/config object (like `API_BASE_URL`) into Angular DI, and what do `@Optional()`, `@Self()`, and `@SkipSelf()` do?

**Plain-English Intuition:**
TypeScript `interface`s vanish at runtime, so Angular can't use an interface as a DI key—use an **`InjectionToken<AppConfig>`**.
When resolving dependencies up the component/injector tree, modifiers control the search:
- `optional: true`: Return `null` instead of throwing `NullInjectorError` if missing.
- `self: true`: Only look on *this* element's injector (don't walk up to parent).
- `skipSelf: true`: Start searching at the *parent* injector (used to avoid infinite recursion when decorating a service!).

**What the Interviewer Evaluates:**
- `InjectionToken` for non-class dependencies (config, `WINDOW`, feature flags).
- `inject(Token, { optional: true, skipSelf: true })` syntax.

**Standout Technical Answer with Commented Code:**
```typescript
import { InjectionToken, inject } from '@angular/core';

export interface ApiConfig { baseUrl: string; timeoutMs: number; }
export const API_CONFIG = new InjectionToken<ApiConfig>('API_CONFIG');

// Usage in a service or component:
export class ApiClient {
  // Returns `null` if no provider was registered, instead of crashing at startup!
  private config = inject(API_CONFIG, { optional: true });
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What does `host: true` (`@Host()`) do in a directive?"
- *Winning Answer:* Stops the DI lookup at the **host component's view boundary**—useful for form directives (`ControlContainer`) that should only bind to a parent form in the same template, not leak across projected content.

---

### Scenario 36: [Angular] `RxJS` Multicasting: `shareReplay({ bufferSize: 1, refCount: true })`

**Scenario / Question:**
You cache a user's permissions `Observable` in a service with `this.http.get('/api/perms').pipe(shareReplay(1))` so 5 components don't fire 5 HTTP calls. What is the subtle difference between `shareReplay(1)` and `shareReplay({ bufferSize: 1, refCount: true })`?

**Plain-English Intuition:**
- `shareReplay(1)` defaults to `refCount: false`: once subscribed, the source `Observable` **never unsubscribes** even when 0 components are listening! For an HTTP call that's okay (it completes), *but* for an infinite stream (WebSocket, `interval`, `store$`), `refCount: false` leaks the upstream subscription forever!
- `shareReplay({ bufferSize: 1, refCount: true })` **tears down** the upstream subscription when the subscriber count drops to `0`, and re-subscribes if a new subscriber arrives later.

**What the Interviewer Evaluates:**
- Understanding `refCount: true` vs `false`.
- Preventing zombie streams and memory leaks in shared services.

**Standout Technical Answer with Commented Code:**
```typescript
import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { shareReplay } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class PermissionsService {
  private http = inject(HttpClient);

  // Shares 1 HTTP response across all concurrent subscribers, and cleans up when 0 subscribers remain.
  readonly permissions$ = this.http
    .get<string[]>('/api/permissions')
    .pipe(shareReplay({ bufferSize: 1, refCount: true }));
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If `http.get('/api/permissions')` fails with HTTP 500 while using `shareReplay(1)`, what happens to *future* subscribers?"
- *Winning Answer:* `shareReplay` **caches the error** too! Every future subscriber will immediately receive that same 500 error without retrying the HTTP call unless you catch/reset or use `share({ resetOnError: true })`.

---

### Scenario 37: [Angular] `NgRx` Entity & Memoized `createSelector`

**Scenario / Question:**
In a large `NgRx` store holding 5,000 orders, why should you store them with `@ngrx/entity` (`EntityState<Order>`) instead of a plain `Order[]` array, and how does `createSelector` prevent expensive re-computations?

**Plain-English Intuition:**
Updating or looking up one order in a 5,000-element `Order[]` array requires an `O(n)` `.map()` / `.find()`. **`@ngrx/entity`** normalizes the collection into `{ ids: string[], entities: Record<string, Order> }` for `O(1)` lookup by ID and built-in CRUD adapters (`upsertOne`, `updateOne`).
`createSelector` **memoizes** its projector function: it only recomputes when its input slices (`selectAllOrders`, `selectFilter`) change by reference!

**What the Interviewer Evaluates:**
- Normalized state (`ids` + `entities` dictionary).
- `createSelector` memoization.

**Standout Technical Answer with Commented Code:**
```typescript
import { createEntityAdapter, EntityState } from '@ngrx/entity';
import { createSelector } from '@ngrx/store';

interface Order { id: string; status: 'open' | 'closed'; }
const adapter = createEntityAdapter<Order>();

export interface OrdersState extends EntityState<Order> {
  filter: 'all' | 'open';
}

const { selectAll } = adapter.getSelectors();

// Memoized: ONLY re-filters when `orders` or `filter` reference changes!
export const selectFilteredOrders = createSelector(
  selectAll,
  (state: OrdersState) => state.filter,
  (orders, filter) => (filter === 'all' ? orders : orders.filter((o) => o.status === 'open'))
);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why does `createSelector` memoization break if you pass dynamic arguments like `selectOrderById(id)` incorrectly as a plain factory function called inside a template?"
- *Winning Answer:* Calling a selector factory inside a template creates a new selector instance on every change detection cycle, wiping its memoization cache! Create the selector once per component (`order$ = this.store.select(selectOrderById(this.id))`) or pass a Signal.

---

### Scenario 38: [Angular] `@defer` Triggers & Bundle-Splitting Architecture

**Scenario / Question:**
Your Angular dashboard loads a heavy 400 KB charting library (`echarts`) on the initial route, hurting Lighthouse LCP/TBT scores. How does `@defer` fix this in 5 lines of template code?

**Plain-English Intuition:**
`@defer` is compiler-level **template lazy loading**: Angular automatically splits the deferred component (and its transitive dependencies like `echarts`) into a separate JS chunk, and only downloads + renders it when a declarative trigger fires (`on viewport`, `on interaction`, `on idle`, `when condition`), showing `@placeholder` and `@loading` in the meantime!

**What the Interviewer Evaluates:**
- Knowing `@defer` triggers (`on viewport`, `on idle`, `on hover`, `when`) and `@placeholder (minimum 300ms)` to prevent layout flash.
- Knowing the deferred component MUST be **standalone** and not referenced outside `@defer` in the same file.

**Standout Technical Answer with Commented Code:**
```html
@defer (on viewport) {
  <!-- Heavy ECharts component is split into its own JS chunk and loaded only when scrolled into view! -->
  <app-revenue-chart [data]="chartData()" />
} @placeholder (minimum 200ms) {
  <div class="chart-skeleton">Chart loads when visible...</div>
} @loading (after 100ms) {
  <app-spinner />
} @error {
  <p>Failed to load chart.</p>
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why didn't `@defer` split `app-revenue-chart` into a separate bundle even though I put it inside `@defer`?"
- *Winning Answer:* Because `RevenueChartComponent` was probably also referenced directly in the TypeScript file (e.g., via `@ViewChild(RevenueChartComponent)` or `console.log(RevenueChartComponent)`), forcing the bundler to include it in the eager main chunk!

---

### Scenario 39: [React + Angular] Offloading Heavy Work with Web Workers

**Scenario / Question:**
Whether using React or Angular, parsing a 50 MB CSV or computing a complex diff freezes the UI—animations stutter and clicks don't register—even with `useTransition` or `OnPush`. Why, and how do you fix it?

**Plain-English Intuition:**
`useTransition` and `Signals` still run on the browser's **single main UI thread**! If a single synchronous JS loop (`csv.parse()`) takes 800ms, the browser cannot paint or handle clicks for 800ms. A **Web Worker** runs in a separate OS background thread, keeping the main thread at a silky 60fps.

**What the Interviewer Evaluates:**
- Knowing main-thread limits (16.6ms budget per 60fps frame).
- Using Web Workers (`new Worker(new URL('./parser.worker', import.meta.url))`) + `Transferable` `ArrayBuffer`s to avoid slow JSON cloning.

**Standout Technical Answer with Commented Code:**
```typescript
// Main thread (works identically in React or Angular!)
const worker = new Worker(new URL('./csv.worker', import.meta.url), { type: 'module' });

export function parseCsvOffThread(buffer: ArrayBuffer): Promise<number> {
  return new Promise((resolve) => {
    worker.onmessage = (e: MessageEvent<number>) => resolve(e.data);
    // Transfer ownership of `buffer` (zero-copy!) instead of cloning 50 MB!
    worker.postMessage(buffer, [buffer]);
  });
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Can a Web Worker directly update a React `useState` or Angular `DOM` element?"
- *Winning Answer:* **No.** Web Workers have no access to `window` or the DOM—they communicate back to the main thread via `postMessage`, where React/Angular updates state/signals.

---
## Tier 4: Production War Room (Staff) — Scenarios 40–52

### Scenario 40: [React] War Room — `useEffect` Race Condition Showing Wrong User's Data

**Scenario / Question:**
Users report a critical privacy/UX bug: clicking Tab "User A" (slow 900ms API) and quickly clicking Tab "User B" (fast 100ms API) shows User B's profile for a moment—then **overwrites it with User A's profile**! Why did this happen, and how do you fix it?

**Plain-English Intuition:**
Classic out-of-order network **race condition**: Request A started first, Request B finished first (`setUser(B)`), and 800ms later Request A finally resolved and called `setUser(A)`, overwriting B! Without cancellation (`AbortController`) or a stale-request guard (`let ignore = false`), React has no idea Request A is obsolete.

**What the Interviewer Evaluates:**
- Recognizing out-of-order async resolution in `useEffect`.
- Fixing with `AbortController` + `ignore` boolean flag in cleanup (or better yet: **TanStack Query**, which handles request cancellation & keying automatically!).

**Standout Technical Answer with Commented Code:**
```tsx
import { useEffect, useState } from 'react';

export function UserViewer({ userId }: { userId: string }) {
  const [data, setData] = useState<string | null>(null);

  useEffect(() => {
    let ignore = false;
    const controller = new AbortController();

    fetch(`/api/users/${userId}`, { signal: controller.signal })
      .then((r) => r.text())
      .then((text) => {
        // Even if fetch resolved just before abort, `ignore` blocks stale state overwrite!
        if (!ignore) setData(text);
      })
      .catch((err) => {
        if (err.name !== 'AbortError') console.error(err);
      });

    return () => {
      ignore = true;
      controller.abort();
    };
  }, [userId]);

  return <pre>{data}</pre>;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If you use `AbortController`, why do you *still* need `let ignore = true`?"
- *Winning Answer:* If the `fetch` promise already resolved and queued its `.then()` microtask right before `controller.abort()` ran, `AbortError` won't fire—`ignore` guarantees the queued `.then()` never calls `setData`!

---

### Scenario 41: [React] War Room — `Context.Provider` Inline Object Thrashing 60fps

**Scenario / Question:**
After adding a `ThemeProvider` at the root of a 300-component dashboard, typing in a search input starts lagging badly. React DevTools Profiler shows all 300 components re-rendering on every keystroke! What is the root cause?

**Plain-English Intuition:**
`App` holds `const [search, setSearch] = useState('')` and renders `<AuthContext.Provider value={{ user, logout }}>`. Every keystroke re-renders `App`, which creates a **brand-new object literal** `{ user, logout }` (`!==` previous render's object). React Context checks `Object.is(prevValue, nextValue)`, sees a new object reference, and **forces every consumer in the entire tree to re-render**—even `React.memo` components!

**What the Interviewer Evaluates:**
- Knowing `Context.Provider value={{ ... }}` bypasses `React.memo` on consumers!
- Fixing with `useMemo` for the context value, `useCallback` for `logout`, and pushing `search` state down into a leaf component (or splitting contexts).

**Standout Technical Answer with Commented Code:**
```tsx
import { createContext, useCallback, useMemo, useState } from 'react';

const AuthCtx = createContext<{ user: string | null; logout: () => void } | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<string | null>('Ada');
  const logout = useCallback(() => setUser(null), []);

  // CRITICAL: Memoize the Provider value so unrelated parent renders don't re-render all consumers!
  const value = useMemo(() => ({ user, logout }), [user, logout]);

  return <AuthCtx.Provider value={value}>{children}</AuthCtx.Provider>;
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why didn't wrapping `<Sidebar />` in `React.memo` stop it from re-rendering when `AuthCtx` changed?"
- *Winning Answer:* `React.memo` only blocks re-renders triggered by **parent props**—it does **not** block re-renders triggered by a `useContext(...)` subscription inside the component!

---

### Scenario 42: [React] War Room — `RSC` Accidentally Leaking Server Secrets into Client Bundle

**Scenario / Question:**
In a Next.js App Router app, a developer passes the full `user` database object from a Server Component to a `<UserBadge user={user} />` Client Component—or imports `lib/env.ts` (containing `STRIPE_SECRET_KEY`) into a utility shared with a `"use client"` file. In production, the secret key or `passwordHash` appears in the browser's Network/JS payload! How do you prevent this?

**Plain-English Intuition:**
Anything passed as props across a `"use client"` boundary is **serialized into the HTML/RSC flight payload** sent to the browser! And any module imported by a `"use client"` file is bundled into client JS.
Defense-in-depth:
1. Install **`import 'server-only'`** at the top of `db.ts` / `env.ts` so importing it from a `"use client"` file fails **at build time**!
2. Use a **Data Transfer Object (DTO)** mapper on the server to pick *only* `{ id, displayName }` instead of passing raw ORM rows.

**What the Interviewer Evaluates:**
- Understanding RSC serialization boundaries as a security perimeter.
- Knowing `server-only` package and React's experimental `taintObjectReference`.

**Standout Technical Answer with Commented Code:**
```ts
// lib/secrets.ts
import 'server-only'; // Build FAILS if any "use client" module imports this file!

export const STRIPE_SECRET = process.env.STRIPE_SECRET_KEY!;

// DTO mapper: never pass raw DB entities across `"use client"` boundaries!
export function toPublicUserDto(row: { id: string; name: string; passwordHash: string }) {
  return { id: row.id, name: row.name };
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What if `NEXT_PUBLIC_` isn't on `process.env.STRIPE_SECRET_KEY`—could it still leak?"
- *Winning Answer:* Even if `process.env.STRIPE_SECRET_KEY` is `undefined` in client JS, if a **Server Component** reads `STRIPE_SECRET_KEY` and passes it (or an object containing it) as a prop to a `"use client"` component, RSC **serializes it straight into the browser HTML**!

---

### Scenario 43: [React] War Room — `TanStack Query` Infinite Refetch Loop

**Scenario / Question:**
Your monitoring shows a single browser tab firing 50 requests/second to `/api/search`. You inspect the code and see `useQuery({ queryKey: ['search', new Date()], ... })` or `queryKey: ['search', { filters }]` combined with a component re-rendering on `onSuccess` / `useEffect`. What caused the infinite loop?

**Plain-English Intuition:**
TanStack Query hashes `queryKey` structurally, *unless* you put a changing value like `new Date()` or a function/class instance into `queryKey`—every render produces a **brand-new `queryKey`**, triggering a brand-new fetch, which updates state, which re-renders, which creates a new `queryKey`! Another classic cause: `onSuccess` (removed in v5!) or `useEffect` calling `setState` -> changing a query param -> refetching forever.

**What the Interviewer Evaluates:**
- Deterministic, JSON-serializable `queryKey`s (primitives & plain objects).
- Never putting `new Date()`, `Math.random()`, or unstable class instances in `queryKey`.

**Standout Technical Answer with Commented Code:**
```tsx
import { useQuery } from '@tanstack/react-query';

// BAD: `new Date()` changes every millisecond -> infinite cache misses & network loop!
// useQuery({ queryKey: ['logs', new Date()], ... })

// GOOD: Truncate/normalize timestamps to a stable bucket (e.g., minute/day string)
export function useDailyLogs(dateIsoDay: string) {
  return useQuery({
    queryKey: ['logs', dateIsoDay], // e.g., '2026-12-19' -> stable!
    queryFn: () => fetch(`/api/logs?day=${dateIsoDay}`).then((r) => r.json()),
    staleTime: 60_000,
  });
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why did TanStack Query v5 remove `onSuccess` and `onError` callbacks from `useQuery`?"
- *Winning Answer:* Because developers used `onSuccess` to call `setState` (duplicating server state into local state and causing extra renders/loops) or showed duplicate toasts when 5 components shared the same query! Side effects belong in `QueryCache` global callbacks or `useMutation`.

---

### Scenario 44: [React] War Room — `Redux Toolkit` / `Zustand` Selector Returning New Array Reference

**Scenario / Question:**
In production with React 18/19, a component using `useSelector(s => s.items.filter(x => x.active))` or Zustand `useStore(s => s.items.filter(...))` starts throwing `"The result of getSnapshot should be cached to avoid an infinite loop"` or re-renders on *every* unrelated store dispatch! Why?

**Plain-English Intuition:**
`.filter()` and `.map()` **always allocate a brand-new array reference** (`[] !== []`). Every time *any* Redux action or Zustand `set()` runs anywhere in the app, the selector runs, returns a new array `!==` previous array, and forces the component to re-render—and in `useSyncExternalStore` (used by Zustand), returning a new reference on consecutive `getSnapshot` calls without state changing triggers an **infinite render loop**!

**What the Interviewer Evaluates:**
- Recognizing `.filter()` / `.map()` inside selectors as a critical bug.
- Fixing with **RTK `createSelector`** (memoized) or **Zustand `useShallow` / `useMemo`** in the component.

**Standout Technical Answer with Commented Code:**
```tsx
import { createSelector } from '@reduxjs/toolkit';
import { useMemo } from 'react';

// RTK: Memoized selector (returns SAME array reference unless `state.items` changes!)
export const selectActiveItems = createSelector(
  [(state: { items: { id: string; active: boolean }[] }) => state.items],
  (items) => items.filter((x) => x.active)
);

// Zustand alternative: select the raw `items` reference, then filter with `useMemo`:
// const items = useStore((s) => s.items);
// const active = useMemo(() => items.filter((x) => x.active), [items]);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Does `useShallow` from Zustand fix `useStore(useShallow(s => s.items.filter(x => x.active)))`?"
- *Winning Answer:* Yes, `useShallow` compares the *elements* of the returned array shallowly—so if the filtered items are the same object references, it preserves the previous array reference! Selecting raw `items` + `useMemo` is even cheaper because `.filter()` doesn't run on unrelated store updates.

---

### Scenario 45: [React] War Room — `React Hook Form` `useFieldArray` Reordering Bug

**Scenario / Question:**
In a dynamic invoice builder using RHF's `useFieldArray`, users can add, remove, and reorder line items. When they delete row 0, row 1's validation error or input value gets stuck on the wrong row! What did the developer forget?

**Plain-English Intuition:**
Just like React's `key={index}` bug (Scenario 1), developers often write `fields.map((field, index) => <input key={index} ... />)` instead of **`key={field.id}`**! RHF's `useFieldArray` generates a unique `field.id` specifically for React's `key` prop—and you must **never** name your own backend database field `id` without configuring `keyName: 'rhfId'`, or RHF will overwrite your database `id`!

**What the Interviewer Evaluates:**
- Using `key={field.id}` (not `index`) in `useFieldArray`.
- Knowing the `keyName` option when items already have a database `id` field.

**Standout Technical Answer with Commented Code:**
```tsx
import { useFieldArray, useForm } from 'react-hook-form';

export function InvoiceItems() {
  const { control, register } = useForm({ defaultValues: { lines: [{ desc: '' }] } });
  const { fields, remove } = useFieldArray({ control, name: 'lines', keyName: 'rhfId' });

  return (
    <>
      {fields.map((field, index) => (
        // CRITICAL: Use RHF's generated `field.rhfId` (or `field.id`), NEVER `index`!
        <div key={field.rhfId}>
          <input {...register(`lines.${index}.desc`)} />
          <button type="button" onClick={() => remove(index)}>Remove</button>
        </div>
      ))}
    </>
  );
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why do we still use `lines.${index}.desc` in `register(...)` if `key` uses `field.rhfId`?"
- *Winning Answer:* `key` tracks the React component instance across reorders, while `register(\`lines.${index}.desc\`)` tells RHF its current array position in the submitted JSON array.

---

### Scenario 46: [Angular] War Room — `switchMap` on a Save/Delete Mutation Silently Cancelling Writes

**Scenario / Question:**
In an Angular admin table, clicking "Delete" on Row 1 and immediately clicking "Delete" on Row 2 results in Row 1 **reappearing on page refresh**, with no error toast shown! You check the code and see `deleteAction$.pipe(switchMap(id => this.http.delete(\`/api/items/${id}\`)))`. What happened?

**Plain-English Intuition:**
`switchMap` **unsubscribes from (cancels)** the first `http.delete` as soon as the user clicks Delete on Row 2! In the browser, `AbortController` aborts the HTTP connection—either before the server received it, or mid-flight so the client never sees the response/error!
**Rule of thumb**: **NEVER use `switchMap` for mutations (`POST`, `PUT`, `DELETE`)**—only use `switchMap` for idempotent **reads** (`GET`). Use `mergeMap` (parallel deletes), `concatMap` (sequential ordered writes), or `exhaustMap` (single-submit lock).

**What the Interviewer Evaluates:**
- Recognizing `switchMap` on mutations as a data-loss / silent-cancellation bug.
- Choosing `mergeMap` / `concatMap` / `exhaustMap` appropriately.

**Standout Technical Answer with Commented Code:**
```typescript
import { mergeMap } from 'rxjs';

// BAD: Clicking Delete on Row 2 cancels Row 1's HTTP DELETE!
// delete$.pipe(switchMap((id) => this.http.delete(`/api/items/${id}`)))

// GOOD: `mergeMap` lets every delete request complete concurrently without cancelling!
delete$.pipe(
  mergeMap((id) => this.http.delete(`/api/items/${id}`))
);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What if the user clicks Delete *twice* on the **exact same Row 1**?"
- *Winning Answer:* Track in-flight IDs (or disable the button while pending), or group by ID / use `exhaustMap` per row so duplicate clicks on the same item are ignored while concurrent deletes on *different* rows use `mergeMap`.

---

### Scenario 47: [Angular] War Room — `shareReplay(1)` Causing Memory & WebSocket Leaks

**Scenario / Question:**
Users leave your Angular trading dashboard open, switch routes back and forth, and browser memory climbs steadily while old WebSocket price feeds stay open in the Network tab! You find `prices$ = this.ws.connect().pipe(shareReplay(1))` in a root service. Why didn't `takeUntilDestroyed()` in the component close the WebSocket?

**Plain-English Intuition:**
`shareReplay(1)` defaults to `refCount: false`. That means `shareReplay` holds its **own permanent subscription** to `this.ws.connect()` forever—even after every component unsubscribes! `takeUntilDestroyed()` only unsubscribed the *component* from `shareReplay`, leaving `shareReplay` -> `WebSocket` running forever!

**What the Interviewer Evaluates:**
- Diagnosing `shareReplay(1)` (`refCount: false`) leaks on infinite streams.
- Fixing with `shareReplay({ bufferSize: 1, refCount: true })` (or `share({ resetOnRefCountZero: true })`).

**Standout Technical Answer with Commented Code:**
```typescript
import { shareReplay } from 'rxjs';

// GOOD: When the last component unsubscribes (`refCount === 0`),
// `shareReplay` unsubscribes from `ws.connect()`, closing the WebSocket!
const prices$ = ws.connect().pipe(
  shareReplay({ bufferSize: 1, refCount: true })
);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "If `refCount: true` tears down the stream when the last subscriber leaves, what happens if a new component subscribes 5 seconds later?"
- *Winning Answer:* It **re-subscribes** to the source (`ws.connect()`) fresh—which is exactly what you want for WebSockets/intervals, whereas for a one-off static `HttpClient.get('/config')` you might intentionally keep `refCount: false` so config is cached for the entire session.

---

### Scenario 48: [Angular] War Room — `NG0100: ExpressionChangedAfterItHasBeenCheckedError`

**Scenario / Question:**
In dev mode, Angular throws `NG0100: ExpressionChangedAfterItHasBeenCheckedError: Expression has changed after it was checked. Previous value: 'false'. Current value: 'true'`. Why does this happen, and why does it "disappear" in production (while leaving stale UI behind)?

**Plain-English Intuition:**
Angular enforces **unidirectional data flow**: during a change-detection pass, a parent renders `[isLoading]="loading"`, then checks its child. If the child's `ngAfterViewInit()` or `ngOnInit()` **synchronously mutates the parent's `loading = true`** *during* the same check pass, the parent's DOM still says `false` while the model says `true`!
In **dev mode**, Angular runs a second verification pass to catch this bug and throws `NG0100`. In **prod mode**, the second pass is skipped, so the error disappears—but the UI is left **inconsistent/stale** until the next event!

**What the Interviewer Evaluates:**
- Understanding unidirectional data flow and why `NG0100` is a real bug, not "dev-only noise."
- Fixing with **Signals** / `computed()`, moving state derivation earlier, or `ChangeDetectorRef` / `afterNextRender`.

**Standout Technical Answer with Commented Code:**
```typescript
import { AfterViewInit, Component, signal } from '@angular/core';

@Component({
  selector: 'app-panel',
  standalone: true,
  template: `<p>Ready: {{ ready() }}</p>`,
})
export class PanelComponent implements AfterViewInit {
  ready = signal(false);

  ngAfterViewInit() {
    // BAD: Synchronously mutating state bound in THIS template during `ngAfterViewInit` -> NG0100!
    // this.ready.set(true);

    // GOOD: Defer DOM-dependent post-view updates to a microtask or `afterNextRender`:
    queueMicrotask(() => this.ready.set(true));
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "Why is `setTimeout(..., 0)` discouraged compared to `queueMicrotask` or `afterNextRender`?"
- *Winning Answer:* `setTimeout` triggers a full macrotask (and in Zone.js apps, a whole new global `ApplicationRef.tick()`), whereas `afterNextRender` / `queueMicrotask` is cleaner and works seamlessly in Zoneless Angular.

---

### Scenario 49: [Angular] War Room — `HttpInterceptor` Refresh-Token Infinite Loop & 401 Stampede

**Scenario / Question:**
Your `authInterceptor` catches `401 Unauthorized`, calls `authService.refreshToken()`, and retries the failed request. In production, two bugs hit simultaneously:
1. When the `/refresh` endpoint itself returns `401`, the interceptor catches it and calls `/refresh` in an **infinite loop**!
2. When a page fires 6 API calls at once with an expired JWT, **6 parallel `/refresh` calls** fire, invalidating each other's rotating refresh tokens!

**Plain-English Intuition:**
1. **Infinite loop**: Skip interception for `/auth/refresh` (or use an `HttpContextToken`).
2. **401 Stampede**: Use a shared `isRefreshing` flag + `BehaviorSubject<string | null>(null)` as a **mutex/queue**: the *first* 401 triggers `/refresh`, while the other 5 401s **wait** (`filter(token => token !== null), take(1)`) on the `BehaviorSubject` and then retry with the new token!

**What the Interviewer Evaluates:**
- Handling concurrent 401s cleanly (token refresh mutex).
- Preventing `/refresh` from intercepting itself.

**Standout Technical Answer with Commented Code:**
```typescript
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { BehaviorSubject, catchError, filter, switchMap, take, throwError } from 'rxjs';

let isRefreshing = false;
const token$ = new BehaviorSubject<string | null>(null);

export const refreshInterceptor: HttpInterceptorFn = (req, next) => {
  return next(req).pipe(
    catchError((err: HttpErrorResponse) => {
      if (err.status !== 401 || req.url.includes('/auth/refresh')) {
        return throwError(() => err); // Never intercept `/auth/refresh`!
      }
      if (!isRefreshing) {
        isRefreshing = true;
        token$.next(null);
        // Simulate refresh call -> on success: `isRefreshing = false; token$.next(newToken);`
      }
      return token$.pipe(
        filter((t): t is string => t !== null),
        take(1),
        switchMap((newToken) => next(req.clone({ setHeaders: { Authorization: `Bearer ${newToken}` } })))
      );
    })
  );
};
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What happens to the 5 waiting requests if the `/auth/refresh` call *fails* (e.g., refresh token expired)?"
- *Winning Answer:* You MUST reset `isRefreshing = false` in `finalize()` and either emit an error or redirect to `/login`—otherwise `token$` stays `null` forever and the 5 waiting requests hang indefinitely!

---

### Scenario 50: [Angular] War Room — `Zone.js` Thrashing from `mousemove` / WebSocket Stream

**Scenario / Question:**
A user moves their mouse over a D3/Canvas chart or receives 100 WebSocket ticks/sec, and the entire Angular app lags at 10fps. Chrome DevTools Flamegraph shows `ApplicationRef.tick()` running 100+ times per second! How do you fix it?

**Plain-English Intuition:**
`Zone.js` patches `addEventListener('mousemove', ...)` and `WebSocket.onmessage`, so **every single mousemove pixel or WebSocket tick** triggers a full top-down Angular change-detection pass!
Fix:
1. Best long-term fix: Migrate to **Zoneless Angular + Signals + `OnPush`**.
2. Immediate Zone.js fix: Run high-frequency listeners inside **`ngZone.runOutsideAngular(...)`** and only re-enter Angular (`ngZone.run(...)` or update a Signal) when you actually need to update the UI!

**What the Interviewer Evaluates:**
- Diagnosing `Zone.js` change-detection thrashing in Chrome DevTools.
- Using `NgZone.runOutsideAngular` vs Zoneless Angular.

**Standout Technical Answer with Commented Code:**
```typescript
import { inject, NgZone, OnInit, Component } from '@angular/core';

@Component({ selector: 'app-canvas', standalone: true, template: '<canvas></canvas>' })
export class CanvasComponent implements OnInit {
  private ngZone = inject(NgZone);

  ngOnInit() {
    // Runs outside Zone.js -> 0 Angular change detection cycles on mousemove!
    this.ngZone.runOutsideAngular(() => {
      window.addEventListener('mousemove', (e) => {
        // Draw directly to canvas at 60fps...
        if (e.clientX > 1000) {
          // Only re-enter Angular when crossing a threshold that updates template!
          this.ngZone.run(() => console.log('Threshold crossed'));
        }
      });
    });
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "In Angular 19, can you also coalesce DOM events in Zone.js without rewriting everything?"
- *Winning Answer:* Yes—`provideZoneChangeDetection({ eventCoalescing: true })` batches multiple synchronous DOM events (like bubbling clicks) into a single change detection pass!

---

### Scenario 51: [Angular] War Room — `NgRx` Effect Missing `catchError` Killing the Stream Forever

**Scenario / Question:**
In an `NgRx` app, a user triggers a `loadUsers` action while offline. The API returns `500`, an error toast appears—and then **clicking "Retry" does nothing forever**! Even subsequent `loadUsers` actions are completely ignored until the user refreshes the browser! Why?

**Plain-English Intuition:**
In RxJS, an `error` notification **terminates** the Observable stream! If you put `catchError` on the **outer** `actions$` pipe instead of **inside** the `switchMap` inner pipe, the first HTTP error kills the entire `loadUsers$` Effect subscription permanently!

**What the Interviewer Evaluates:**
- Knowing RxJS error-termination semantics.
- Always placing `catchError` **inside** `switchMap` / `mergeMap` / `exhaustMap` so the outer `actions$` stream stays alive forever!

**Standout Technical Answer with Commented Code:**
```typescript
import { inject } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { catchError, map, of, switchMap } from 'rxjs';

export const loadUsers$ = createEffect(
  (actions$ = inject(Actions), api = inject(UsersApi)) =>
    actions$.pipe(
      ofType(loadUsers),
      switchMap(() =>
        api.getAll().pipe(
          map((users) => loadUsersSuccess({ users })),
          // CRITICAL: `catchError` MUST be inside `switchMap`, NOT on the outer `actions$` pipe!
          catchError((err) => of(loadUsersFailure({ error: err.message })))
        )
      )
    ),
  { functional: true }
);
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "What if you forget `catchError` inside `switchMap`—does NgRx itself have any safety net?"
- *Winning Answer:* NgRx Effects automatically resubscribes up to 10 times by default (`useEffectsErrorHandler`), *but* relying on that hides bugs and after 10 errors the effect dies permanently—always handle `catchError` inside the inner pipe!

---

### Scenario 52: [React + Angular] War Room — Hydration Mismatch & CLS Spikes

**Scenario / Question:**
In an SSR app (Next.js or Angular SSR), users see a flash of broken layout and the console logs `Hydration failed because the server rendered HTML didn't match the client` (React) or `NG0500: Hydration mismatch` (Angular). You check the component and find `new Date().toLocaleTimeString()` or `typeof window !== 'undefined' ? window.innerWidth : 0` rendered directly in the template. Why does this break hydration, and how do you fix it?

**Plain-English Intuition:**
During **SSR**, the server renders HTML using Node.js (`window` is `undefined`, timezone is UTC). When the HTML arrives in the browser, React/Angular **hydrates** by walking the existing server DOM nodes and expecting the client's first render to produce the **exact same DOM**! If the client renders a local timezone time or `window.innerWidth`, the trees don't match—forcing the framework to **discard the server DOM and re-render from scratch** (causing layout shift / CLS and slow interactivity!).

**What the Interviewer Evaluates:**
- Understanding SSR -> Client Hydration parity.
- Fixing by deferring browser-only values (`window`, `localStorage`, local time) to `useEffect` / `afterNextRender` (or using CSS media queries / `suppressHydrationWarning` for timestamps).

**Standout Technical Answer with Commented Code:**
```tsx
// React: Defer client-only values until AFTER hydration completes!
import { useEffect, useState } from 'react';

export function LocalClock() {
  const [time, setTime] = useState<string>('--:--'); // Matches server HTML during hydration!

  useEffect(() => {
    setTime(new Date().toLocaleTimeString()); // Updates cleanly post-hydration
  }, []);

  return <span>{time}</span>;
}
```
```typescript
// Angular SSR: Use `afterNextRender` (only runs in browser, never on SSR server!)
import { afterNextRender, Component, signal } from '@angular/core';

@Component({ selector: 'app-viewport', standalone: true, template: `<p>Width: {{ width() }}</p>` })
export class ViewportComponent {
  width = signal<number | string>('auto');
  constructor() {
    afterNextRender(() => this.width.set(window.innerWidth));
  }
}
```

**Follow-Up Trap & Winning Answer:**
- *Trap:* "In Angular 19, how can you hydrate *heavy* sections of an SSR page lazily without blocking initial interactivity?"
- *Winning Answer:* **Incremental Hydration** (`@defer (hydrate on viewport)` or `@defer (hydrate on interaction)`), which keeps the server-rendered HTML visible and only downloads + hydrates that component's JS when the user scrolls to it or clicks it!
