# 🅰️ Module 02: Angular 18/19 Ecosystem — Signals, RxJS, NgRx & Testing

| [🧭 Roadmap](00_README_frontend_roadmap.md) | [🅰️ Angular Core Guide](../frontend-web/angular_master_guide.md) | [⚛️ Module 01: React Ecosystem](01_react_ecosystem_state_routing_forms_testing.md) | [📘 TypeScript Guide](../frontend-web/typescript_master_guide.md) | [🎨 CSS & Sass Guide](../frontend-web/css_sass_master_guide.md) |
| --- | --- | --- | --- | --- |

A production-grade engineering guide to the **modern Angular 18/19 ecosystem**—covering Standalone Components, built-in control flow (`@if`, `@for`, `@defer`), **Angular Signals** and **Zoneless** change detection, **RxJS** stream orchestration (`switchMap`, `mergeMap`, `exhaustMap`, `concatMap`, `takeUntilDestroyed`), **NgRx** (`SignalStore` & Store/Effects), Typed Reactive Forms, Functional `HttpClient` Interceptors, Route Guards/Resolvers, and **Jasmine/Jest** testing. Every topic contrasts **Without-Library** vs **With-Library**, dives into Ivy/Signal internals, and culminates in **6 War Room RCAs** and an **Enterprise Banking & Real-Time Portfolio Portal**.

---

## 1. Detailed Plain-English Explanation (Start Here!)

Unlike React (where you pick separate libraries for routing, forms, and HTTP), Angular gives you a complete, officially maintained toolbox out of the box. Here is what each modern Angular piece does in plain English:

1. **Standalone Components & Control Flow (`@if`, `@for`, `@defer`):**
   Older Angular forced you to register every component inside bulky `NgModule` files. Modern Angular (v17–19) uses **Standalone Components**: each component is self-contained and simply lists what it uses in `imports: [...]`. Templates use clean `@if`, `@for (item of items; track item.id)`, and `@defer` (which automatically lazy-loads heavy charts only when the user scrolls down to them).
2. **Angular Signals (`signal`, `computed`, `effect`) & Zoneless:**
   Historically, Angular relied on `Zone.js` to guess when something changed—re-checking *every* component in the tree after every click, timer, or HTTP response. **Signals** replace guesswork with surgical precision: a `signal()` is like a smart spreadsheet cell. When `balance()` changes, Angular knows *the exact two text nodes* in HTML that read `balance()` and updates only those—allowing **Zoneless** apps that are faster and smaller.
3. **RxJS (`Observable`, `Subject`, `switchMap`, `takeUntilDestroyed`):**
   If a Signal holds a **current value**, an RxJS `Observable` represents a **stream of events over time** (HTTP calls, WebSocket market ticks, user keystrokes). Operators let you control concurrency cleanly: `switchMap` cancels old search requests when the user types a new letter, while `exhaustMap` ignores accidental double-clicks on a "Submit Payment" button. `takeUntilDestroyed()` automatically unsubscribes when a component closes so you never leak memory.
4. **NgRx (`SignalStore` & Classic Store/Effects):**
   For small state, a shared `@Injectable` Service with Signals is enough. For large enterprise apps (like banking portals), **NgRx SignalStore** gives you a structured, Signal-native state container with computed selectors and async methods, while classic **NgRx Store/Effects** gives you strict Redux-style action logs and side-effect isolation.
5. **Typed Reactive Forms & Functional Interceptors:**
   Angular's `FormGroup` tracks form values, dirty/touched state, and synchronous/async validation with full TypeScript type safety (`FormControl<number>`). Functional `HttpClient` interceptors sit in front of every API call to attach JWT tokens and refresh expired sessions automatically.
6. **Testing (Jasmine / Jest + `TestBed` + `HttpTestingController`):**
   `TestBed` spins up an isolated Angular DI container for your component or service, and `HttpTestingController` intercepts `HttpClient` requests so you can assert exact URLs, headers, and simulated 401/500 responses without a real backend.

---

## 2. For Java Developers

Angular is often called the **"Spring Boot of the Frontend"** because its architecture maps directly to Java/Spring patterns:

| Angular Ecosystem Concept | Java / Spring Boot Equivalent | Key Mental Model & Difference |
| --- | --- | --- |
| **`@Injectable({ providedIn: 'root' })`** | Spring `@Service` (Singleton Bean) | Managed by Angular's Root Injector; requested via `inject(MyService)` (like `@Autowired`). |
| **Standalone `@Component`** | Spring MVC `@Controller` + Thymeleaf view | Self-contained UI class + template declaring its own `imports`. |
| **Angular Signals** (`signal`, `computed`) | Reactive property / Excel formula cell | Synchronous, fine-grained push-pull reactivity; reading `sig()` tracks dependencies automatically. |
| **RxJS `Observable<T>`** | Project Reactor `Flux<T>` / `Mono<T>` | Lazy, composable async stream; executes only when subscribed (`.subscribe()`, `async` pipe, or `toSignal()`). |
| **`switchMap` / `exhaustMap` / `concatMap`** | Reactor `switchMap` / drop-while-busy / `concatMap` | Controls concurrency for overlapping async requests (cancel old vs ignore new vs queue). |
| **`takeUntilDestroyed()`** | `@PreDestroy` / `AutoCloseable` | Automatically completes Observable subscriptions when the component/service is destroyed. |
| **NgRx `SignalStore` / `Store`** | Application-scoped CQRS / Event-Sourced State | Centralizes domain state, derived projections (`withComputed`), and async side effects (`rxMethod` / `Effects`). |
| **Typed Reactive Forms** (`FormGroup`) | Spring `@Valid` DTO + Jakarta Bean Validation | Strongly typed form controls with sync/async `ValidatorFn`s and cross-field rules. |
| **`HttpInterceptorFn`** | Spring `ClientHttpRequestInterceptor` / Servlet `Filter` | Functional middleware `(req, next) => ...` for auth headers, retries, and 401 refresh. |
| **`CanActivateFn` / `ResolveFn`** | Spring Security `FilterChain` / Handler pre-loader | Route guards block unauthorized navigation; resolvers prefetch data before route activation. |
| **`TestBed` + `HttpTestingController`** | Spring `@WebMvcTest` + `MockRestServiceServer` | Isolated DI test harness + HTTP request matcher and mock responder. |

---

## 3. Angular 18/19 Standalone Components, Control Flow & `@defer`

### 3.1 Without-Modern-Angular (`NgModule`) vs. Standalone Components
Historically, every component had to be declared in an `NgModule`, creating circular dependency headaches and bloated bundles. Modern Angular uses **Standalone Components** (default in Angular 19) with **signal-based `input()` and `output()`**, and built-in `@if` / `@for` / `@defer` control flow (zero `CommonModule` import needed!).

```ts
// Modern Angular 18/19 Standalone Component
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { CurrencyPipe } from '@angular/common';

export interface AccountSummary {
  id: string;
  name: string;
  iban: string;
  balanceUsd: number;
  frozen: boolean;
}

@Component({
  selector: 'app-account-card',
  standalone: true,
  imports: [CurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article class="account-card" [class.frozen]="account().frozen">
      <header>
        <h3>{{ account().name }}</h3>
        @if (account().frozen) {
          <span class="badge-warn">FROZEN</span>
        } @else {
          <span class="badge-ok">ACTIVE</span>
        }
      </header>

      <p class="iban">{{ account().iban }}</p>
      <p class="balance">{{ account().balanceUsd | currency: 'USD' }}</p>

      <button type="button" (click)="selected.emit(account().id)">
        View Transactions
      </button>
    </article>
  `,
})
export class AccountCardComponent {
  // Signal-based required input & typed output (replaces @Input() / @Output() decorators)
  readonly account = input.required<AccountSummary>();
  readonly selected = output<string>();
}
```

### 3.2 `@for` with Mandatory `track` & `@defer` Lazy Views
In modern Angular:
- `@for (acc of accounts(); track acc.id)` **requires** a `track` expression—preventing accidental O(N) DOM destruction on list updates.
- `@defer` splits heavy child components (e.g., a 150 KB financial chart) into a separate JS chunk that only downloads when the user scrolls to it (`on viewport`) or hovers (`on interaction`).

```html
<section class="accounts-grid">
  @for (acc of accounts(); track acc.id; let idx = $index) {
    <app-account-card [account]="acc" (selected)="onSelectAccount($event)" />
  } @empty {
    <p class="empty-state">No active accounts found.</p>
  }
</section>

<!-- Heavy chart chunk is NOT in main.js; fetched only when scrolled into viewport! -->
@defer (on viewport; prefetch on idle) {
  <app-portfolio-performance-chart [accountId]="activeAccountId()" />
} @placeholder (minimum 200ms) {
  <div class="chart-skeleton">Scroll down to load performance chart...</div>
} @loading (after 100ms; minimum 300ms) {
  <div class="spinner">Loading interactive chart...</div>
} @error {
  <div role="alert">Chart failed to load. Please refresh.</div>
}
```

---

## 4. Fine-Grained Reactivity: Angular Signals & Zoneless Change Detection

### 4.1 Without-Signals (`Zone.js`) vs. With-Signals (Zoneless)
With `Zone.js`, Angular monkey-patches `setTimeout`, `Promise`, `addEventListener`, and `XMLHttpRequest`. Every time *any* async event fires—even an unrelated `mousemove`—Angular walks the component tree from root to leaf.

With **Signals + Zoneless** (`provideExperimentalZonelessChangeDetection()` in v18 / `provideZonelessChangeDetection()` in v19):
- **Zero `Zone.js` (~15 KB gzipped saved)** and clean stack traces.
- Angular tracks which template expressions read which `signal()`, and schedules surgical updates only when a Signal's value actually changes.

```ts
import { Component, computed, effect, signal, linkedSignal } from '@angular/core';

@Component({
  selector: 'app-fx-converter',
  standalone: true,
  template: `
    <section>
      <label>
        Amount (USD):
        <input
          type="number"
          [value]="amountUsd()"
          (input)="amountUsd.set($any($event.target).valueAsNumber || 0)"
        />
      </label>

      <label>
        Target Currency:
        <select (change)="targetCurrency.set($any($event.target).value)">
          <option value="EUR">EUR (0.92)</option>
          <option value="GBP">GBP (0.79)</option>
          <option value="JPY">JPY (151.4)</option>
        </select>
      </label>

      <p>Converted: <strong>{{ convertedAmount() }} {{ targetCurrency() }}</strong></p>
      <p>Applied Fee: {{ feeUsd() }} USD</p>
    </section>
  `,
})
export class FxConverterComponent {
  readonly amountUsd = signal(1000);
  readonly targetCurrency = signal<'EUR' | 'GBP' | 'JPY'>('EUR');

  private readonly rates: Record<'EUR' | 'GBP' | 'JPY', number> = {
    EUR: 0.92,
    GBP: 0.79,
    JPY: 151.4,
  };

  // Lazy, memoized derived signal: recalculates ONLY when amountUsd or targetCurrency changes
  readonly feeUsd = computed(() => Number((this.amountUsd() * 0.005).toFixed(2)));

  readonly convertedAmount = computed(() => {
    const netUsd = Math.max(0, this.amountUsd() - this.feeUsd());
    return (netUsd * this.rates[this.targetCurrency()]).toFixed(2);
  });

  // Angular 19 linkedSignal: writable signal that resets whenever `targetCurrency` changes!
  readonly customSlippageBps = linkedSignal({
    source: this.targetCurrency,
    computation: (currency) => (currency === 'JPY' ? 25 : 10),
  });

  constructor() {
    // Side effect runs automatically when tracked signals change (e.g., analytics / localStorage)
    effect(() => {
      console.debug(`[FX] ${this.amountUsd()} USD -> ${this.convertedAmount()} ${this.targetCurrency()}`);
    });
  }
}
```

> [!IMPORTANT]
> Never mutate objects or arrays inside a Signal in-place (`items().push(x)`), because `Object.is` will see the same reference and skip updates. Always use `.update(list => [...list, x])` or `.set(newValue)`.

---

## 5. RxJS Mastery: Observables, Subjects, Flattening Operators & Memory-Leak Prevention

### 5.1 Cold `Observable` vs. Hot `Subject` / `BehaviorSubject`
- **`Observable`**: Cold & lazy (like Project Reactor `Flux`). Each `.subscribe()` starts an independent execution (e.g., a new `HttpClient.get()` call).
- **`Subject`**: Hot multicast event bus—no initial value; late subscribers miss past events.
- **`BehaviorSubject(initialValue)`**: Hot multicast state holder—always stores the latest value and immediately emits it to new subscribers (`subject.getValue()`).

### 5.2 The 4 Flattening Operators (Critical for Interviews & Production!)

When an outer stream (e.g., user clicks or keystrokes) triggers an inner async stream (e.g., HTTP request), you **must** choose the right flattening operator:

| Operator | Behavior When New Outer Event Arrives While Inner Is Running | Production Use Case |
| --- | --- | --- |
| **`switchMap`** | **Cancels** (unsubscribes) the previous inner Observable and switches to the new one | Typeahead search, route param changes, filter dropdowns |
| **`mergeMap`** | Runs all inner Observables **in parallel** without cancelling | Independent fire-and-forget analytics, parallel file uploads |
| **`exhaustMap`** | **Ignores** new outer events until the current inner Observable completes | Login button, "Submit Wire Transfer" (prevents double-charges!) |
| **`concatMap`** | **Queues** inner Observables and runs them strictly **one-by-one in order** | Sequential audit log writes, ordered state mutations |

```ts
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  Subject,
  catchError,
  debounceTime,
  distinctUntilChanged,
  exhaustMap,
  of,
  switchMap,
} from 'rxjs';

interface TickerQuote {
  symbol: string;
  price: number;
}

@Component({
  selector: 'app-ticker-search',
  standalone: true,
  template: `
    <input
      type="search"
      placeholder="Search ticker (e.g. AAPL)..."
      (input)="searchInput$.next($any($event.target).value)"
    />
    <button type="button" (click)="buyOrder$.next('AAPL')">Buy AAPL (Double-Click Safe)</button>

    @for (q of quotes(); track q.symbol) {
      <div>{{ q.symbol }}: {{ q.price }}</div>
    }
  `,
})
export class TickerSearchComponent {
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);

  readonly searchInput$ = new Subject<string>();
  readonly buyOrder$ = new Subject<string>();
  readonly quotes = signal<TickerQuote[]>([]);

  constructor() {
    // 1. switchMap cancels stale HTTP requests; catchError INSIDE switchMap keeps stream alive!
    this.searchInput$
      .pipe(
        debounceTime(250),
        distinctUntilChanged(),
        switchMap((term) => {
          if (!term.trim()) return of([]);
          return this.http.get<TickerQuote[]>(`/api/quotes?q=${encodeURIComponent(term)}`).pipe(
            catchError(() => of([])) // Inner catchError prevents outer search stream from dying!
          );
        }),
        takeUntilDestroyed(this.destroyRef) // Zero memory leaks on component destroy
      )
      .subscribe((results) => this.quotes.set(results));

    // 2. exhaustMap ignores rapid double-clicks until POST /api/orders completes
    this.buyOrder$
      .pipe(
        exhaustMap((symbol) =>
          this.http.post('/api/orders', { symbol, qty: 1 }).pipe(catchError(() => of(null)))
        ),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe();
  }
}
```

---

## 6. State Management: NgRx `SignalStore` vs. Classic NgRx Store/Effects

### 6.1 Without-Library: Service with Signals vs. BehaviorSubject
For small-to-medium apps, a root-injected `@Injectable({ providedIn: 'root' })` service holding private `signal()`s and exposing `.asReadonly()` views is clean and zero-dependency.

### 6.2 With-Library: NgRx `SignalStore` (Modern Standard)
`@ngrx/signals` eliminates Redux boilerplate while keeping strict structure:
- `withState`: Initial reactive state (every top-level property becomes a Signal automatically).
- `withComputed`: Memoized derived Signals.
- `withMethods`: Synchronous `patchState` updates + `rxMethod` for RxJS async orchestration.

```ts
import { computed, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { patchState, signalStore, withComputed, withMethods, withState } from '@ngrx/signals';
import { rxMethod } from '@ngrx/signals/rxjs-interop';
import { pipe, switchMap, tap, catchError, of } from 'rxjs';

export interface Holding {
  symbol: string;
  shares: number;
  avgCostUsd: number;
  livePriceUsd: number;
}

interface WatchlistState {
  holdings: Holding[];
  loading: boolean;
  error: string | null;
  filter: string;
}

const initialState: WatchlistState = {
  holdings: [],
  loading: false,
  error: null,
  filter: '',
};

export const WatchlistStore = signalStore(
  { providedIn: 'root' },
  withState(initialState),
  withComputed(({ holdings, filter }) => ({
    filteredHoldings: computed(() => {
      const q = filter().trim().toLowerCase();
      return q ? holdings().filter((h) => h.symbol.toLowerCase().includes(q)) : holdings();
    }),
    totalMarketValueUsd: computed(() =>
      holdings().reduce((sum, h) => sum + h.shares * h.livePriceUsd, 0)
    ),
  })),
  withMethods((store, http = inject(HttpClient)) => ({
    setFilter(filter: string) {
      patchState(store, { filter });
    },
    loadHoldings: rxMethod<string>(
      pipe(
        tap(() => patchState(store, { loading: true, error: null })),
        switchMap((accountId) =>
          http.get<Holding[]>(`/api/accounts/${accountId}/holdings`).pipe(
            tap((holdings) => patchState(store, { holdings, loading: false })),
            catchError((err: Error) => {
              patchState(store, { loading: false, error: err.message });
              return of([]);
            })
          )
        )
      )
    ),
  }))
);
```

### 6.3 Classic NgRx Store + Effects (Event-Sourced Enterprise Pattern)
When multiple independent feature modules must react to the same domain event (e.g., `AuthActions.logoutSucceeded` clears Portfolio cache, Audit log, and WebSocket), classic NgRx `Store` + `Effects` shines:

```ts
import { createActionGroup, createFeature, createReducer, emptyProps, on, props } from '@ngrx/store';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { catchError, exhaustMap, map, of } from 'rxjs';

export const TransferActions = createActionGroup({
  source: 'WireTransfer',
  events: {
    'Submit Transfer': props<{ toIban: string; amountUsd: number }>(),
    'Transfer Succeeded': props<{ txId: string }>(),
    'Transfer Failed': props<{ error: string }>(),
    'Reset Status': emptyProps(),
  },
});

export const transferFeature = createFeature({
  name: 'transfer',
  reducer: createReducer(
    { submitting: false, lastTxId: null as string | null, error: null as string | null },
    on(TransferActions.submitTransfer, (state) => ({ ...state, submitting: true, error: null })),
    on(TransferActions.transferSucceeded, (state, { txId }) => ({
      ...state,
      submitting: false,
      lastTxId: txId,
    })),
    on(TransferActions.transferFailed, (state, { error }) => ({
      ...state,
      submitting: false,
      error,
    }))
  ),
});

export const submitTransferEffect = createEffect(
  (actions$ = inject(Actions), http = inject(HttpClient)) =>
    actions$.pipe(
      ofType(TransferActions.submitTransfer),
      exhaustMap(({ toIban, amountUsd }) =>
        http.post<{ txId: string }>('/api/transfers', { toIban, amountUsd }).pipe(
          map((res) => TransferActions.transferSucceeded({ txId: res.txId })),
          catchError((err: Error) => of(TransferActions.transferFailed({ error: err.message })))
        )
      )
    ),
  { functional: true }
);
```

---

## 7. Typed Reactive Forms, `HttpClient` Functional Interceptors & Route Guards/Resolvers

### 7.1 Typed Reactive Forms (`NonNullableFormBuilder` + Cross-Field Validators)

```ts
import { Component, inject } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';

function differentAccountsValidator(group: AbstractControl): ValidationErrors | null {
  const from = group.get('fromAccountId')?.value;
  const to = group.get('toAccountId')?.value;
  return from && to && from === to ? { sameAccount: true } : null;
}

@Component({
  selector: 'app-internal-transfer-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <form [formGroup]="form" (ngSubmit)="submit()">
      <input formControlName="fromAccountId" placeholder="From Account" />
      <input formControlName="toAccountId" placeholder="To Account" />
      <input type="number" formControlName="amountUsd" placeholder="Amount" />
      <input formControlName="memo" placeholder="Memo (optional)" />

      @if (form.hasError('sameAccount')) {
        <p role="alert">Source and destination accounts must be different.</p>
      }
      @if (form.controls.amountUsd.errors?.['max']) {
        <p role="alert">Single transfer limit is $50,000.</p>
      }

      <button type="submit" [disabled]="form.invalid">Send Transfer</button>
    </form>
  `,
})
export class InternalTransferFormComponent {
  private readonly fb = inject(NonNullableFormBuilder);

  // Strongly typed: form.getRawValue().amountUsd is guaranteed `number` (never null/undefined!)
  readonly form = this.fb.group(
    {
      fromAccountId: ['', [Validators.required]],
      toAccountId: ['', [Validators.required]],
      amountUsd: [0, [Validators.required, Validators.min(1), Validators.max(50_000)]],
      memo: [''],
    },
    { validators: [differentAccountsValidator] }
  );

  submit() {
    if (this.form.invalid) return;
    const payload = this.form.getRawValue();
    console.log('Submitting typed payload:', payload);
  }
}
```

### 7.2 Functional `HttpClient` Interceptor (JWT + 401 Refresh-Token Lock)
In Angular 18/19, interceptors are pure functions (`HttpInterceptorFn`) registered via `provideHttpClient(withInterceptors([authInterceptor]))`. Notice how a `BehaviorSubject` coordinates concurrent 401s so only **one** `/api/auth/refresh` request fires even if 5 API calls fail simultaneously!

```ts
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { BehaviorSubject, catchError, filter, switchMap, take, throwError } from 'rxjs';

let isRefreshing = false;
const refreshedToken$ = new BehaviorSubject<string | null>(null);

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  // Skip auth header & refresh logic for auth endpoints themselves (prevents infinite 401 loop!)
  if (req.url.includes('/api/auth/')) {
    return next(req);
  }

  const token = sessionStorage.getItem('access_token');
  const authReq = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(authReq).pipe(
    catchError((err: unknown) => {
      if (!(err instanceof HttpErrorResponse) || err.status !== 401) {
        return throwError(() => err);
      }

      if (!isRefreshing) {
        isRefreshing = true;
        refreshedToken$.next(null);

        // Call refresh endpoint via fetch/AuthService; simplified here:
        return next(req.clone({ url: '/api/auth/refresh', method: 'POST', body: {} })).pipe(
          switchMap((event: any) => {
            const newToken = event?.body?.accessToken ?? 'refreshed-jwt';
            sessionStorage.setItem('access_token', newToken);
            isRefreshing = false;
            refreshedToken$.next(newToken);
            return next(req.clone({ setHeaders: { Authorization: `Bearer ${newToken}` } }));
          }),
          catchError((refreshErr) => {
            isRefreshing = false;
            sessionStorage.removeItem('access_token');
            return throwError(() => refreshErr);
          })
        );
      }

      // Queue concurrent 401 requests until the single refresh completes
      return refreshedToken$.pipe(
        filter((t): t is string => t !== null),
        take(1),
        switchMap((newToken) =>
          next(req.clone({ setHeaders: { Authorization: `Bearer ${newToken}` } }))
        )
      );
    })
  );
};
```

### 7.3 Functional Route Guards (`CanActivateFn`) & Resolvers (`ResolveFn`)

```ts
import { inject } from '@angular/core';
import { CanActivateFn, ResolveFn, Router } from '@angular/router';
import { HttpClient } from '@angular/common/http';

export const roleGuard = (allowedRoles: string[]): CanActivateFn => {
  return (_route, state) => {
    const router = inject(Router);
    const userRole = sessionStorage.getItem('user_role');

    if (!userRole) {
      return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
    }
    return allowedRoles.includes(userRole) ? true : router.createUrlTree(['/forbidden']);
  };
};

export const accountResolver: ResolveFn<unknown> = (route) => {
  const http = inject(HttpClient);
  const id = route.paramMap.get('accountId')!;
  return http.get(`/api/accounts/${id}`);
};
```

---

## 8. Testing Strategy: Jasmine / Jest + `TestBed` + `HttpTestingController`

```ts
import { TestBed, fakeAsync, tick } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TickerSearchComponent } from './ticker-search.component';

describe('TickerSearchComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TickerSearchComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    // Guarantees zero unexpected or un-flushed HTTP calls remain!
    httpMock.verify();
  });

  it('debounces keystrokes and cancels stale search via switchMap', fakeAsync(() => {
    const fixture = TestBed.createComponent(TickerSearchComponent);
    const comp = fixture.componentInstance;
    fixture.detectChanges();

    comp.searchInput$.next('AA');
    tick(100); // Under 250ms debounce -> no HTTP request yet
    comp.searchInput$.next('AAPL');
    tick(250); // Debounce elapsed -> fires single request for AAPL

    const req = httpMock.expectOne('/api/quotes?q=AAPL');
    expect(req.request.method).toBe('GET');
    req.flush([{ symbol: 'AAPL', price: 214.5 }]);

    fixture.detectChanges();
    expect(comp.quotes()).toEqual([{ symbol: 'AAPL', price: 214.5 }]);
  }));
});
```

---

## 9. Under the Hood: Internals & Performance Mechanics

### 9.1 Ivy Incremental DOM vs. Virtual DOM
At compile time, Angular's Ivy compiler turns `@if` and `<div>{{ name() }}</div>` into flat static instructions (`ɵɵelementStart`, `ɵɵtextInterpolate1`, `ɵɵelementEnd`). Unlike React's Virtual DOM, Ivy **allocates zero intermediate tree objects** during change detection—only dirty-checking bindings in-place, which drastically lowers GC pressure in long-running trading/banking dashboards.

### 9.2 Signal Push-Pull Dependency Graph
Angular Signals use a **two-phase push-pull** algorithm:
1. **Push (Dirty Notification)**: Calling `price.set(105)` synchronously marks dependent `computed()` nodes and template `LView` consumers as `DIRTY`—without immediately recalculating them!
2. **Pull (Lazy Evaluation)**: Only when a template or `effect()` actually reads `total()` does `computed()` recompute, memoize the result, and clear its `DIRTY` flag. Unread `computed()` chains cost **zero CPU**.

---

## 10. War Room RCAs (6 Production Post-Mortems)

### RCA 1: Memory Leak & Browser Tab Crash from Unclosed WebSocket Subscription
- **Symptom**: Traders keeping the portfolio tab open for 4 hours saw browser RAM climb from 180 MB to 2.4 GB before crashing.
- **Root Cause**: A child ticker component subscribed to `marketStreamService.ticks$` inside `ngOnInit()` without `takeUntilDestroyed()` or `async` pipe. Every route switch leaked another active callback closure holding component DOM refs.
- **Fix**: Added `takeUntilDestroyed(this.destroyRef)` to every `.subscribe()` and converted template streams to `toSignal()`.

### RCA 2: Duplicate Wire Transfer / Double-Charge on Slow 3G Network
- **Symptom**: Two customers were charged twice after double-clicking "Confirm Wire".
- **Root Cause**: The submit stream used `mergeMap(() => http.post('/api/wires', ...))`, which executes every click in parallel.
- **Fix**: Switched `mergeMap` to **`exhaustMap`**, which drops all subsequent clicks until the in-flight `POST` settles.

### RCA 3: Typeahead Search Permanently Frozen After Single 503 Error
- **Symptom**: After one transient backend `503`, typing in the search bar never fired another API call until page reload.
- **Root Cause**: `catchError(() => of([]))` was placed on the **outer** `.pipe(...)` after `switchMap`. In RxJS, an error terminates the stream; outer `catchError` caught it and completed the outer `searchInput$` subscription permanently.
- **Fix**: Moved `catchError(() => of([]))` **inside** `switchMap`'s inner observable so only the failed HTTP call recovers, keeping the outer `searchInput$` alive.

### RCA 4: Zone.js Change Detection Thrashing at 60Hz
- **Symptom**: Rendering a live order-book WebSocket at 20 ticks/sec pinned CPU at 95%.
- **Root Cause**: Every WebSocket `onmessage` inside `Zone.js` triggered full-tree dirty checking across 400 components.
- **Fix**: Migrated components to `ChangeDetectionStrategy.OnPush` + Signals and enabled Zoneless change detection (`provideZonelessChangeDetection()`).

### RCA 5: `@for` Track-By-Index Destroying Input Focus
- **Symptom**: Typing into an editable row inside a `@for` table lost focus after 1 character whenever the list sorted.
- **Root Cause**: Developer wrote `@for (row of rows(); track $index)`. When row order changed, Angular reused DOM nodes by array index rather than entity identity.
- **Fix**: Changed to `track row.id`.

### RCA 6: Infinite 401 Token Refresh Storm in `HttpInterceptorFn`
- **Symptom**: Expired JWT triggered thousands of `POST /api/auth/refresh` requests per second, triggering WAF rate-limiting.
- **Root Cause**: The 401 interceptor intercepted its *own* `/api/auth/refresh` 401 response and recursively called `/api/auth/refresh` again.
- **Fix**: Added an early bypass `if (req.url.includes('/api/auth/')) return next(req);` and synchronized concurrent 401s behind `isRefreshing` + `BehaviorSubject`.

---

## 11. Real-Time Capstone Project: Enterprise Banking & Real-Time Portfolio Portal

This capstone integrates **every** modern Angular 18/19 capability into a mission-critical **Enterprise Banking & Real-Time Portfolio Portal**:
- **Zoneless & Standalone Components** (`@if`, `@for`, `@defer`, `input()`, `output()`, `OnPush`)
- **Angular Signals** (`signal`, `computed`, `effect`, `toSignal`)
- **RxJS** (`BehaviorSubject`, `switchMap`, `exhaustMap`, `retry` with backoff, `shareReplay`, `takeUntilDestroyed`)
- **NgRx `SignalStore`** (`withState`, `withComputed`, `withMethods`, `rxMethod`, optimistic wire transfers)
- **Typed Reactive Forms** (`NonNullableFormBuilder`, `FormArray`, sync + async validators)
- **Functional `HttpClient` Interceptors & Route Guards/Resolvers**
- **Jasmine/Jest + `TestBed` + `HttpTestingController`**

### 11.1 System Architecture & Folder Structure

```mermaid
flowchart TD
    subgraph Portal["ENTERPRISE BANKING & REAL-TIME PORTFOLIO PORTAL"]
        subgraph Router["Router (app.routes.ts)"]
            R1["roleGuard(['TRADER', 'WEALTH_ADMIN']) -> CanActivateFn"]:::primary
            R2["portfolioResolver -> ResolveFn (prefetches accounts before render)"]:::primary
            R3["Lazy Standalone Components (@defer for heavy analytics chart)"]:::primary
        end

        subgraph Http["HTTP & Security Pipeline (withInterceptors)"]
            H1["authInterceptor (JWT Bearer + single-flight 401 refresh lock)"]:::accent
            H2["telemetryInterceptor (X-Correlation-ID + latency metrics)"]:::accent
        end

        subgraph State["State & Streaming Layer"]
            S1["MarketStreamService (RxJS WebSocket ticks + exponential backoff)"]:::success
            S2["PortfolioSignalStore (NgRx SignalStore: accounts, positions, wires)"]:::success
        end

        subgraph Features["Feature Components (OnPush + Zoneless)"]
            F1["PortfolioDashboardComponent (live P&L, holdings @for, @defer chart)"]:::neutral
            F2["WireTransferComponent (Typed FormGroup + FormArray + exhaustMap)"]:::neutral
            F3["TransactionLedgerComponent (debounced switchMap search + filter)"]:::neutral
        end

        Router --> Features
        Http --> State
        State --> Features
    end

    classDef primary fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef accent fill:#312e81,stroke:#818cf8,stroke-width:2px,color:#e0e7ff
    classDef success fill:#064e3b,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef neutral fill:#0f172a,stroke:#475569,stroke-width:1.5px,color:#cbd5e1
```

```text
src/app/
├── app.config.ts                              # Zoneless, Router, HttpClient + Interceptors, NgRx
├── app.routes.ts                              # Lazy routes, roleGuard, portfolioResolver
├── models/
│   └── banking.models.ts                      # Strict domain interfaces & status unions
├── core/
│   ├── auth.service.ts                        # Signal-based session & token lifecycle
│   ├── auth.interceptor.ts                    # Functional JWT + 401 single-flight refresh
│   ├── telemetry.interceptor.ts               # Correlation ID & request timing
│   └── auth.guard.ts                          # Functional CanActivateFn & ResolveFn
├── services/
│   └── market-stream.service.ts               # RxJS live price tick stream with backoff retry
├── store/
│   └── portfolio.store.ts                     # NgRx SignalStore + rxMethod + optimistic wire
├── features/
│   ├── dashboard/
│   │   ├── portfolio-dashboard.component.ts   # Main portfolio view + @defer chart
│   │   └── performance-chart.component.ts     # Heavy lazy-loaded chart widget
│   ├── transfer/
│   │   └── wire-transfer.component.ts         # Typed Reactive Form + exhaustMap submit
│   └── ledger/
│       └── transaction-ledger.component.ts    # Debounced switchMap search + status filter
└── testing/
    └── portfolio.spec.ts                      # Jasmine/Jest + HttpTestingController suite
```

### 11.2 Domain Models (`src/app/models/banking.models.ts`)

```ts
export type UserRole = 'TRADER' | 'WEALTH_ADMIN' | 'AUDITOR';

export interface BankAccount {
  id: string;
  label: string;
  iban: string;
  currency: 'USD' | 'EUR' | 'GBP';
  availableBalanceUsd: number;
  pendingHoldUsd: number;
  status: 'ACTIVE' | 'FROZEN';
}

export interface PortfolioPosition {
  id: string;
  symbol: string;
  assetName: string;
  assetClass: 'EQUITY' | 'ETF' | 'BOND' | 'FX';
  quantity: number;
  avgCostBasisUsd: number;
  livePriceUsd: number;
  dayChangePct: number;
}

export interface MarketTick {
  symbol: string;
  priceUsd: number;
  dayChangePct: number;
  timestampIso: string;
}

export type WireStatus = 'PENDING_AML' | 'SETTLED' | 'FAILED' | 'CANCELLED';

export interface WireTransferRecord {
  id: string;
  referenceCode: string;
  fromAccountId: string;
  beneficiaryName: string;
  beneficiaryIban: string;
  amountUsd: number;
  memo: string;
  status: WireStatus;
  createdAtIso: string;
}

export interface WireTransferRequest {
  fromAccountId: string;
  beneficiaryName: string;
  beneficiaryIban: string;
  amountUsd: number;
  memo: string;
  splitAllocations?: Array<{ costCenter: string; pct: number }>;
}

export interface AuthSession {
  userId: string;
  fullName: string;
  role: UserRole;
  accessToken: string;
}
```

### 11.3 Core Infrastructure (`src/app/core/*`)

```ts
// src/app/core/auth.service.ts
import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import type { AuthSession, UserRole } from '../models/banking.models';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly _session = signal<AuthSession | null>(this.restoreSession());

  readonly session = this._session.asReadonly();
  readonly isAuthenticated = computed(() => this._session() !== null);
  readonly currentRole = computed<UserRole | null>(() => this._session()?.role ?? null);

  getAccessToken(): string | null {
    return this._session()?.accessToken ?? null;
  }

  refreshAccessToken(): Observable<{ accessToken: string }> {
    return this.http.post<{ accessToken: string }>('/api/auth/refresh', {}).pipe(
      tap(({ accessToken }) => {
        const current = this._session();
        if (current) {
          const updated = { ...current, accessToken };
          this._session.set(updated);
          sessionStorage.setItem('bank_session', JSON.stringify(updated));
        }
      })
    );
  }

  logout(): void {
    this._session.set(null);
    sessionStorage.removeItem('bank_session');
  }

  private restoreSession(): AuthSession | null {
    try {
      const raw = sessionStorage.getItem('bank_session');
      return raw ? (JSON.parse(raw) as AuthSession) : null;
    } catch {
      return null;
    }
  }
}
```

```ts
// src/app/core/auth.interceptor.ts
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { BehaviorSubject, catchError, filter, switchMap, take, throwError } from 'rxjs';
import { AuthService } from './auth.service';

let isRefreshing = false;
const refreshSubject$ = new BehaviorSubject<string | null>(null);

export function resetAuthInterceptorStateForTests(): void {
  isRefreshing = false;
  refreshSubject$.next(null);
}

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  // Critical guard: never intercept /api/auth/* to prevent infinite 401 loops
  if (req.url.includes('/api/auth/')) {
    return next(req);
  }

  const auth = inject(AuthService);
  const token = auth.getAccessToken();
  const authedReq = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(authedReq).pipe(
    catchError((err: unknown) => {
      if (!(err instanceof HttpErrorResponse) || err.status !== 401) {
        return throwError(() => err);
      }

      if (!isRefreshing) {
        isRefreshing = true;
        refreshSubject$.next(null);

        return auth.refreshAccessToken().pipe(
          switchMap(({ accessToken }) => {
            isRefreshing = false;
            refreshSubject$.next(accessToken);
            return next(req.clone({ setHeaders: { Authorization: `Bearer ${accessToken}` } }));
          }),
          catchError((refreshErr) => {
            isRefreshing = false;
            auth.logout();
            return throwError(() => refreshErr);
          })
        );
      }

      // Queue concurrent 401 requests until the single refresh finishes
      return refreshSubject$.pipe(
        filter((newToken): newToken is string => newToken !== null),
        take(1),
        switchMap((newToken) =>
          next(req.clone({ setHeaders: { Authorization: `Bearer ${newToken}` } }))
        )
      );
    })
  );
};
```

```ts
// src/app/core/telemetry.interceptor.ts
import { HttpInterceptorFn } from '@angular/common/http';
import { tap } from 'rxjs';

export const telemetryInterceptor: HttpInterceptorFn = (req, next) => {
  const correlationId = crypto.randomUUID?.() ?? `corr-${Date.now()}`;
  const startedAt = performance.now();

  const tracedReq = req.clone({
    setHeaders: { 'X-Correlation-ID': correlationId },
  });

  return next(tracedReq).pipe(
    tap({
      finalize: () => {
        const elapsedMs = Math.round(performance.now() - startedAt);
        if (elapsedMs > 1500) {
          console.warn(`[Slow API] ${req.method} ${req.url} took ${elapsedMs}ms (${correlationId})`);
        }
      },
    })
  );
};
```

```ts
// src/app/core/auth.guard.ts
import { inject } from '@angular/core';
import { CanActivateFn, ResolveFn, Router } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { AuthService } from './auth.service';
import type { BankAccount, UserRole } from '../models/banking.models';

export const roleGuard = (allowedRoles: UserRole[]): CanActivateFn => {
  return (_route, state) => {
    const auth = inject(AuthService);
    const router = inject(Router);

    if (!auth.isAuthenticated()) {
      return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
    }

    const role = auth.currentRole();
    if (!role || !allowedRoles.includes(role)) {
      return router.createUrlTree(['/forbidden']);
    }

    return true;
  };
};

export const accountsResolver: ResolveFn<BankAccount[]> = () => {
  const http = inject(HttpClient);
  return http.get<BankAccount[]>('/api/banking/accounts');
};
```

### 11.4 Real-Time Market Stream Service (`src/app/services/market-stream.service.ts`)

```ts
import { Injectable } from '@angular/core';
import { Observable, Subject, shareReplay, timer, retry } from 'rxjs';
import type { MarketTick } from '../models/banking.models';

@Injectable({ providedIn: 'root' })
export class MarketStreamService {
  /**
   * Produces a shared, auto-reconnecting stream of live market ticks.
   * Uses exponential backoff (1s -> 2s -> 4s -> max 16s) on disconnect.
   */
  createTickerStream(wsUrl = 'wss://quotes.example-bank.internal/stream'): Observable<MarketTick> {
    return new Observable<MarketTick>((observer) => {
      const socket = new WebSocket(wsUrl);

      socket.onmessage = (event) => {
        try {
          const tick = JSON.parse(String(event.data)) as MarketTick;
          observer.next(tick);
        } catch {
          // Ignore malformed frame without tearing down socket
        }
      };

      socket.onerror = (err) => observer.error(err);
      socket.onclose = (ev) => {
        if (!ev.wasClean) {
          observer.error(new Error(`WebSocket closed unexpectedly (${ev.code})`));
        } else {
          observer.complete();
        }
      };

      // Teardown when last subscriber unsubscribes
      return () => {
        if (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING) {
          socket.close(1000, 'Client unsubscribed');
        }
      };
    }).pipe(
      retry({
        count: 5,
        delay: (_err, retryCount) => timer(Math.min(16_000, 1000 * 2 ** (retryCount - 1))),
      }),
      shareReplay({ bufferSize: 1, refCount: true })
    );
  }
}
```

### 11.5 NgRx `PortfolioSignalStore` (`src/app/store/portfolio.store.ts`)

```ts
import { computed, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { patchState, signalStore, withComputed, withMethods, withState } from '@ngrx/signals';
import { rxMethod } from '@ngrx/signals/rxjs-interop';
import { catchError, exhaustMap, forkJoin, of, pipe, switchMap, tap } from 'rxjs';
import type {
  BankAccount,
  MarketTick,
  PortfolioPosition,
  WireTransferRecord,
  WireTransferRequest,
} from '../models/banking.models';

interface PortfolioState {
  accounts: BankAccount[];
  positions: PortfolioPosition[];
  recentWires: WireTransferRecord[];
  selectedAccountId: string | null;
  loading: boolean;
  wireSubmitting: boolean;
  error: string | null;
}

const initialState: PortfolioState = {
  accounts: [],
  positions: [],
  recentWires: [],
  selectedAccountId: null,
  loading: false,
  wireSubmitting: false,
  error: null,
};

export const PortfolioSignalStore = signalStore(
  { providedIn: 'root' },
  withState(initialState),
  withComputed(({ accounts, positions, selectedAccountId }) => ({
    selectedAccount: computed(
      () => accounts().find((a) => a.id === selectedAccountId()) ?? accounts()[0] ?? null
    ),
    totalCashUsd: computed(() =>
      accounts().reduce((sum, a) => sum + a.availableBalanceUsd, 0)
    ),
    totalMarketValueUsd: computed(() =>
      positions().reduce((sum, p) => sum + p.quantity * p.livePriceUsd, 0)
    ),
    totalUnrealizedPnlUsd: computed(() =>
      positions().reduce((sum, p) => sum + p.quantity * (p.livePriceUsd - p.avgCostBasisUsd), 0)
    ),
    netWorthUsd: computed(() => {
      const cash = accounts().reduce((sum, a) => sum + a.availableBalanceUsd, 0);
      const equity = positions().reduce((sum, p) => sum + p.quantity * p.livePriceUsd, 0);
      return cash + equity;
    }),
  })),
  withMethods((store, http = inject(HttpClient)) => ({
    selectAccount(accountId: string) {
      patchState(store, { selectedAccountId: accountId });
    },

    applyMarketTick(tick: MarketTick) {
      patchState(store, {
        positions: store.positions().map((pos) =>
          pos.symbol === tick.symbol
            ? { ...pos, livePriceUsd: tick.priceUsd, dayChangePct: tick.dayChangePct }
            : pos
        ),
      });
    },

    loadPortfolio: rxMethod<void>(
      pipe(
        tap(() => patchState(store, { loading: true, error: null })),
        switchMap(() =>
          forkJoin({
            accounts: http.get<BankAccount[]>('/api/banking/accounts'),
            positions: http.get<PortfolioPosition[]>('/api/banking/positions'),
            recentWires: http.get<WireTransferRecord[]>('/api/banking/wires?limit=20'),
          }).pipe(
            tap(({ accounts, positions, recentWires }) =>
              patchState(store, {
                accounts,
                positions,
                recentWires,
                selectedAccountId: store.selectedAccountId() ?? accounts[0]?.id ?? null,
                loading: false,
              })
            ),
            catchError((err: Error) => {
              patchState(store, { loading: false, error: err.message });
              return of(null);
            })
          )
        )
      )
    ),

    // Optimistic Wire Transfer with exhaustMap (double-click safe) + full rollback on error
    submitWireTransfer: rxMethod<WireTransferRequest>(
      pipe(
        tap(() => patchState(store, { wireSubmitting: true, error: null })),
        exhaustMap((req) => {
          const prevAccounts = store.accounts();
          const prevWires = store.recentWires();
          const tempId = `temp-wire-${Date.now()}`;

          // Optimistically deduct balance & prepend pending wire
          const optimisticWire: WireTransferRecord = {
            id: tempId,
            referenceCode: 'PENDING...',
            fromAccountId: req.fromAccountId,
            beneficiaryName: req.beneficiaryName,
            beneficiaryIban: req.beneficiaryIban,
            amountUsd: req.amountUsd,
            memo: req.memo,
            status: 'PENDING_AML',
            createdAtIso: new Date().toISOString(),
          };

          patchState(store, {
            accounts: prevAccounts.map((a) =>
              a.id === req.fromAccountId
                ? {
                    ...a,
                    availableBalanceUsd: a.availableBalanceUsd - req.amountUsd,
                    pendingHoldUsd: a.pendingHoldUsd + req.amountUsd,
                  }
                : a
            ),
            recentWires: [optimisticWire, ...prevWires],
          });

          return http.post<WireTransferRecord>('/api/banking/wires', req).pipe(
            tap((confirmed) =>
              patchState(store, {
                wireSubmitting: false,
                recentWires: store.recentWires().map((w) => (w.id === tempId ? confirmed : w)),
              })
            ),
            catchError((err: Error) => {
              // Rollback both account balance and wire list!
              patchState(store, {
                wireSubmitting: false,
                accounts: prevAccounts,
                recentWires: prevWires,
                error: err.message || 'Wire transfer failed and was reverted.',
              });
              return of(null);
            })
          );
        })
      )
    ),
  }))
);
```

### 11.6 Wire Transfer Typed Reactive Form (`src/app/features/transfer/wire-transfer.component.ts`)

```ts
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import {
  AbstractControl,
  AsyncValidatorFn,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { catchError, map, of, timer, switchMap } from 'rxjs';
import { PortfolioSignalStore } from '../../store/portfolio.store';

function ibanChecksumValidator(http: HttpClient): AsyncValidatorFn {
  return (control: AbstractControl) => {
    const iban = String(control.value ?? '').trim();
    if (!iban || iban.length < 15) return of(null);

    return timer(300).pipe(
      switchMap(() =>
        http.get<{ valid: boolean }>(`/api/banking/iban/validate?iban=${encodeURIComponent(iban)}`).pipe(
          map((res) => (res.valid ? null : { invalidIban: true })),
          catchError(() => of(null))
        )
      )
    );
  };
}

function splitAllocationSumValidator(control: AbstractControl): ValidationErrors | null {
  const arr = control.value as Array<{ costCenter: string; pct: number }> | undefined;
  if (!arr || arr.length === 0) return null;
  const total = arr.reduce((sum, item) => sum + Number(item.pct || 0), 0);
  return total === 100 ? null : { allocationSumInvalid: { expected: 100, actual: total } };
}

@Component({
  selector: 'app-wire-transfer',
  standalone: true,
  imports: [ReactiveFormsModule, CurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section aria-labelledby="wire-heading" class="wire-panel">
      <h2 id="wire-heading">Initiate Institutional Wire Transfer</h2>

      @if (store.error()) {
        <div role="alert" class="alert-error">{{ store.error() }}</div>
      }

      <form [formGroup]="form" (ngSubmit)="onSubmit()" novalidate>
        <div class="field">
          <label for="wire-from">Source Account</label>
          <select id="wire-from" formControlName="fromAccountId">
            @for (acc of store.accounts(); track acc.id) {
              <option [value]="acc.id" [disabled]="acc.status === 'FROZEN'">
                {{ acc.label }} ({{ acc.availableBalanceUsd | currency: 'USD' }})
              </option>
            }
          </select>
        </div>

        <div class="field">
          <label for="wire-beneficiary">Beneficiary Name</label>
          <input id="wire-beneficiary" formControlName="beneficiaryName" />
          @if (form.controls.beneficiaryName.touched && form.controls.beneficiaryName.errors) {
            <span role="alert">Beneficiary name is required (min 3 chars).</span>
          }
        </div>

        <div class="field">
          <label for="wire-iban">Beneficiary IBAN</label>
          <input id="wire-iban" formControlName="beneficiaryIban" placeholder="DE89370400440532013000" />
          @if (form.controls.beneficiaryIban.pending) {
            <small>Verifying IBAN checksum...</small>
          }
          @if (form.controls.beneficiaryIban.errors?.['invalidIban']) {
            <span role="alert">IBAN failed banking checksum verification.</span>
          }
        </div>

        <div class="field">
          <label for="wire-amount">Amount (USD)</label>
          <input id="wire-amount" type="number" step="0.01" formControlName="amountUsd" />
          @if (exceedsAvailableBalance()) {
            <span role="alert">Amount exceeds available balance!</span>
          }
        </div>

        <div class="field">
          <label for="wire-memo">Compliance Memo</label>
          <input id="wire-memo" formControlName="memo" />
        </div>

        <fieldset formArrayName="splitAllocations">
          <legend>Cost Center Split (Optional — must total 100%)</legend>
          @for (ctrl of splitAllocations.controls; track $index; let i = $index) {
            <div [formGroupName]="i" class="split-row">
              <input formControlName="costCenter" placeholder="Cost Center (e.g. DESK-FX)" />
              <input type="number" formControlName="pct" placeholder="%" />
              <button type="button" (click)="removeAllocation(i)">Remove</button>
            </div>
          }
          <button type="button" (click)="addAllocation()">+ Add Cost Center Split</button>
          @if (splitAllocations.errors?.['allocationSumInvalid']) {
            <span role="alert">Cost center percentages must sum to 100%.</span>
          }
        </fieldset>

        <button
          type="submit"
          [disabled]="form.invalid || form.pending || exceedsAvailableBalance() || store.wireSubmitting()"
        >
          {{ store.wireSubmitting() ? 'Transmitting Wire...' : 'Authorize &amp; Send Wire' }}
        </button>
      </form>
    </section>
  `,
})
export class WireTransferComponent {
  readonly store = inject(PortfolioSignalStore);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly http = inject(HttpClient);

  readonly form = this.fb.group({
    fromAccountId: ['', [Validators.required]],
    beneficiaryName: ['', [Validators.required, Validators.minLength(3)]],
    beneficiaryIban: [
      '',
      {
        validators: [Validators.required, Validators.pattern(/^[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}$/)],
        asyncValidators: [ibanChecksumValidator(this.http)],
      },
    ],
    amountUsd: [0, [Validators.required, Validators.min(1), Validators.max(1_000_000)]],
    memo: ['', [Validators.maxLength(140)]],
    splitAllocations: this.fb.array<ReturnType<typeof this.createSplitGroup>>([], {
      validators: [splitAllocationSumValidator],
    }),
  });

  readonly exceedsAvailableBalance = computed(() => {
    const selectedId = this.form.controls.fromAccountId.value;
    const acc = this.store.accounts().find((a) => a.id === selectedId);
    if (!acc) return false;
    return this.form.controls.amountUsd.value > acc.availableBalanceUsd;
  });

  get splitAllocations() {
    return this.form.controls.splitAllocations;
  }

  private createSplitGroup() {
    return this.fb.group({
      costCenter: ['', [Validators.required]],
      pct: [100, [Validators.required, Validators.min(1), Validators.max(100)]],
    });
  }

  addAllocation(): void {
    this.splitAllocations.push(this.createSplitGroup());
  }

  removeAllocation(index: number): void {
    this.splitAllocations.removeAt(index);
  }

  onSubmit(): void {
    if (this.form.invalid || this.exceedsAvailableBalance()) return;
    const raw = this.form.getRawValue();
    this.store.submitWireTransfer({
      fromAccountId: raw.fromAccountId,
      beneficiaryName: raw.beneficiaryName,
      beneficiaryIban: raw.beneficiaryIban,
      amountUsd: raw.amountUsd,
      memo: raw.memo,
      splitAllocations: raw.splitAllocations.length > 0 ? raw.splitAllocations : undefined,
    });
  }
}
```

### 11.7 Real-Time Portfolio Dashboard & Lazy Chart (`src/app/features/dashboard/*`)

```ts
// src/app/features/dashboard/performance-chart.component.ts
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import type { PortfolioPosition } from '../../models/banking.models';

@Component({
  selector: 'app-performance-chart',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="chart-box" aria-label="Portfolio Allocation Breakdown">
      <h3>Asset Allocation ({{ positions().length }} Positions)</h3>
      @for (pos of positions(); track pos.id) {
        <div class="bar-row">
          <span>{{ pos.symbol }} ({{ pos.assetClass }})</span>
          <span>{{ (pos.quantity * pos.livePriceUsd).toFixed(2) }} USD</span>
        </div>
      }
    </section>
  `,
})
export class PerformanceChartComponent {
  readonly positions = input.required<PortfolioPosition[]>();
}
```

```ts
// src/app/features/dashboard/portfolio-dashboard.component.ts
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { PortfolioSignalStore } from '../../store/portfolio.store';
import { MarketStreamService } from '../../services/market-stream.service';
import { PerformanceChartComponent } from './performance-chart.component';

@Component({
  selector: 'app-portfolio-dashboard',
  standalone: true,
  imports: [CurrencyPipe, DecimalPipe, PerformanceChartComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section aria-labelledby="portfolio-title">
      <header class="dashboard-header">
        <h1 id="portfolio-title">Institutional Portfolio &amp; Treasury</h1>
        <input
          type="search"
          aria-label="Filter holdings"
          placeholder="Filter symbol or asset..."
          [value]="symbolFilter()"
          (input)="symbolFilter.set($any($event.target).value)"
        />
      </header>

      @if (store.loading()) {
        <p role="status">Synchronizing accounts and live positions...</p>
      } @else {
        <div class="kpi-strip">
          <article class="kpi">
            <span>Net Worth</span>
            <strong>{{ store.netWorthUsd() | currency: 'USD' }}</strong>
          </article>
          <article class="kpi">
            <span>Liquid Cash</span>
            <strong>{{ store.totalCashUsd() | currency: 'USD' }}</strong>
          </article>
          <article class="kpi">
            <span>Market Value</span>
            <strong>{{ store.totalMarketValueUsd() | currency: 'USD' }}</strong>
          </article>
          <article class="kpi">
            <span>Unrealized P&amp;L</span>
            <strong [class.positive]="store.totalUnrealizedPnlUsd() >= 0">
              {{ store.totalUnrealizedPnlUsd() | currency: 'USD' }}
            </strong>
          </article>
        </div>

        <h2>Holdings</h2>
        <table>
          <thead>
            <tr>
              <th>Symbol</th>
              <th>Asset</th>
              <th>Qty</th>
              <th>Live Price</th>
              <th>Day %</th>
              <th>Unrealized P&amp;L</th>
            </tr>
          </thead>
          <tbody>
            @for (pos of filteredPositions(); track pos.id) {
              <tr>
                <td><strong>{{ pos.symbol }}</strong></td>
                <td>{{ pos.assetName }}</td>
                <td>{{ pos.quantity | number: '1.0-4' }}</td>
                <td>{{ pos.livePriceUsd | currency: 'USD' }}</td>
                <td>{{ pos.dayChangePct | number: '1.2-2' }}%</td>
                <td>
                  {{ (pos.quantity * (pos.livePriceUsd - pos.avgCostBasisUsd)) | currency: 'USD' }}
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="6">No holdings match "{{ symbolFilter() }}".</td>
              </tr>
            }
          </tbody>
        </table>

        <!-- Heavy chart bundle deferred until scrolled into view -->
        @defer (on viewport; prefetch on idle) {
          <app-performance-chart [positions]="store.positions()" />
        } @placeholder {
          <div class="chart-placeholder">Scroll down to render allocation breakdown...</div>
        }
      }
    </section>
  `,
})
export class PortfolioDashboardComponent implements OnInit {
  readonly store = inject(PortfolioSignalStore);
  private readonly marketStream = inject(MarketStreamService);
  private readonly destroyRef = inject(DestroyRef);

  readonly symbolFilter = signal('');

  readonly filteredPositions = computed(() => {
    const q = this.symbolFilter().trim().toLowerCase();
    if (!q) return this.store.positions();
    return this.store
      .positions()
      .filter(
        (p) => p.symbol.toLowerCase().includes(q) || p.assetName.toLowerCase().includes(q)
      );
  });

  ngOnInit(): void {
    this.store.loadPortfolio();

    this.marketStream
      .createTickerStream()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((tick) => this.store.applyMarketTick(tick));
  }
}
```

### 11.8 Transaction Ledger, Routes & Zoneless App Config

```ts
// src/app/features/ledger/transaction-ledger.component.ts
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, catchError, debounceTime, distinctUntilChanged, of, switchMap } from 'rxjs';
import type { WireTransferRecord } from '../../models/banking.models';

@Component({
  selector: 'app-transaction-ledger',
  standalone: true,
  imports: [CurrencyPipe, DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section aria-labelledby="ledger-heading">
      <h2 id="ledger-heading">Wire &amp; Settlement Ledger</h2>
      <input
        type="search"
        aria-label="Search wire reference or beneficiary"
        placeholder="Search reference or beneficiary..."
        (input)="search$.next($any($event.target).value)"
      />

      <table>
        <thead>
          <tr>
            <th>Reference</th>
            <th>Beneficiary</th>
            <th>Amount</th>
            <th>Status</th>
            <th>Timestamp</th>
          </tr>
        </thead>
        <tbody>
          @for (wire of wires(); track wire.id) {
            <tr>
              <td>{{ wire.referenceCode }}</td>
              <td>{{ wire.beneficiaryName }}</td>
              <td>{{ wire.amountUsd | currency: 'USD' }}</td>
              <td>{{ wire.status }}</td>
              <td>{{ wire.createdAtIso | date: 'short' }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="5">No matching wire transfers.</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class TransactionLedgerComponent {
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);

  readonly search$ = new Subject<string>();
  readonly wires = signal<WireTransferRecord[]>([]);

  constructor() {
    this.search$
      .pipe(
        debounceTime(250),
        distinctUntilChanged(),
        switchMap((q) =>
          this.http
            .get<WireTransferRecord[]>(`/api/banking/wires?q=${encodeURIComponent(q)}`)
            .pipe(catchError(() => of([])))
        ),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((rows) => this.wires.set(rows));

    // Initial load
    this.search$.next('');
  }
}
```

```ts
// src/app/app.routes.ts
import { Routes } from '@angular/router';
import { accountsResolver, roleGuard } from './core/auth.guard';

export const APP_ROUTES: Routes = [
  { path: '', redirectTo: 'portfolio', pathMatch: 'full' },
  {
    path: 'portfolio',
    canActivate: [roleGuard(['TRADER', 'WEALTH_ADMIN', 'AUDITOR'])],
    resolve: { accounts: accountsResolver },
    loadComponent: () =>
      import('./features/dashboard/portfolio-dashboard.component').then(
        (m) => m.PortfolioDashboardComponent
      ),
  },
  {
    path: 'transfer',
    canActivate: [roleGuard(['TRADER', 'WEALTH_ADMIN'])],
    loadComponent: () =>
      import('./features/transfer/wire-transfer.component').then(
        (m) => m.WireTransferComponent
      ),
  },
  {
    path: 'ledger',
    canActivate: [roleGuard(['TRADER', 'WEALTH_ADMIN', 'AUDITOR'])],
    loadComponent: () =>
      import('./features/ledger/transaction-ledger.component').then(
        (m) => m.TransactionLedgerComponent
      ),
  },
];
```

```ts
// src/app/app.config.ts
import { ApplicationConfig, provideExperimentalZonelessChangeDetection } from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { APP_ROUTES } from './app.routes';
import { authInterceptor } from './core/auth.interceptor';
import { telemetryInterceptor } from './core/telemetry.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideExperimentalZonelessChangeDetection(),
    provideRouter(APP_ROUTES, withComponentInputBinding()),
    provideHttpClient(withInterceptors([telemetryInterceptor, authInterceptor])),
  ],
};
```

### 11.9 Comprehensive Test Suite (`src/app/testing/portfolio.spec.ts`)

```ts
import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuthService } from '../core/auth.service';
import { authInterceptor, resetAuthInterceptorStateForTests } from '../core/auth.interceptor';
import { PortfolioSignalStore } from '../store/portfolio.store';

describe('Enterprise Banking Portal — Integration Suite', () => {
  let httpMock: HttpTestingController;
  let http: HttpClient;

  beforeEach(() => {
    resetAuthInterceptorStateForTests();
    sessionStorage.setItem(
      'bank_session',
      JSON.stringify({
        userId: 'u-1',
        fullName: 'Ada Trader',
        role: 'TRADER',
        accessToken: 'expired-jwt',
      })
    );

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        AuthService,
        PortfolioSignalStore,
      ],
    });

    httpMock = TestBed.inject(HttpTestingController);
    http = TestBed.inject(HttpClient);
  });

  afterEach(() => {
    httpMock.verify();
    sessionStorage.clear();
  });

  it('coalesces concurrent 401 responses into a single /api/auth/refresh call', () => {
    let accountsResult: unknown;
    let positionsResult: unknown;

    http.get('/api/banking/accounts').subscribe((r) => (accountsResult = r));
    http.get('/api/banking/positions').subscribe((r) => (positionsResult = r));

    const req1 = httpMock.expectOne('/api/banking/accounts');
    const req2 = httpMock.expectOne('/api/banking/positions');
    expect(req1.request.headers.get('Authorization')).toBe('Bearer expired-jwt');

    req1.flush({ message: 'Expired' }, { status: 401, statusText: 'Unauthorized' });
    req2.flush({ message: 'Expired' }, { status: 401, statusText: 'Unauthorized' });

    // Only ONE refresh call must be issued!
    const refreshReq = httpMock.expectOne('/api/auth/refresh');
    refreshReq.flush({ accessToken: 'fresh-jwt-999' });

    // Both original requests replay with the new JWT
    const retry1 = httpMock.expectOne('/api/banking/accounts');
    const retry2 = httpMock.expectOne('/api/banking/positions');
    expect(retry1.request.headers.get('Authorization')).toBe('Bearer fresh-jwt-999');
    expect(retry2.request.headers.get('Authorization')).toBe('Bearer fresh-jwt-999');

    retry1.flush([{ id: 'acc-1', availableBalanceUsd: 10000 }]);
    retry2.flush([]);

    expect(accountsResult).toEqual([{ id: 'acc-1', availableBalanceUsd: 10000 }]);
    expect(positionsResult).toEqual([]);
  });

  it('optimistically deducts balance on wire submit and rolls back on 500 error', () => {
    const store = TestBed.inject(PortfolioSignalStore);
    store.loadPortfolio();

    httpMock.expectOne('/api/banking/accounts').flush([
      {
        id: 'acc-1',
        label: 'Treasury USD',
        iban: 'US123',
        currency: 'USD',
        availableBalanceUsd: 50_000,
        pendingHoldUsd: 0,
        status: 'ACTIVE',
      },
    ]);
    httpMock.expectOne('/api/banking/positions').flush([]);
    httpMock.expectOne('/api/banking/wires?limit=20').flush([]);

    store.submitWireTransfer({
      fromAccountId: 'acc-1',
      beneficiaryName: 'Acme Corp',
      beneficiaryIban: 'DE89370400440532013000',
      amountUsd: 10_000,
      memo: 'Q1 Settlement',
    });

    // Optimistic state applied immediately before server responds
    expect(store.accounts()[0].availableBalanceUsd).toBe(40_000);
    expect(store.recentWires().length).toBe(1);

    // Server rejects wire with 500
    const wireReq = httpMock.expectOne('/api/banking/wires');
    wireReq.flush({ message: 'AML Gateway Timeout' }, { status: 500, statusText: 'Server Error' });

    // Balance and wire list cleanly rolled back!
    expect(store.accounts()[0].availableBalanceUsd).toBe(50_000);
    expect(store.recentWires().length).toBe(0);
    expect(store.error()).toBeTruthy();
  });
});
```

---

### 11.10 Production Deployment, Zoneless Migration & Interview Readiness Checklist

- **Standalone & Control Flow**: Use Standalone Components + `@if` / `@for (x of list(); track x.id)` / `@defer` for zero `NgModule` overhead and automatic chunk splitting.
- **Signals & Zoneless**: Store UI state in `signal()`, derive projections with `computed()`, and enable `provideExperimentalZonelessChangeDetection()` (v18) / `provideZonelessChangeDetection()` (v19) with `ChangeDetectionStrategy.OnPush`.
- **RxJS Operator Discipline**:
  - `switchMap` for cancellable reads (search, route params).
  - `exhaustMap` for idempotency-critical writes (wire transfers, login, checkout).
  - `concatMap` for strictly ordered sequential writes.
  - `mergeMap` for parallel independent operations.
  - Always place `catchError` **inside** flattening operators so the outer stream never terminates.
  - Always attach `takeUntilDestroyed(destroyRef)` to manual `.subscribe()` calls.
- **HTTP & Security**: Use functional `HttpInterceptorFn`s, bypass `/api/auth/*` in 401 refresh logic, and coordinate concurrent 401s with a `BehaviorSubject` lock.
- **Testing**: Verify every HTTP flow with `HttpTestingController` + `httpMock.verify()` in `afterEach`, and test debounced RxJS pipelines deterministically with `fakeAsync` + `tick()`.

---

## 12. Angular 19 `resource()` / `rxResource()`, Signal-RxJS Interop & Staff Interview Deep-Dive

### 12.1 Angular 19 `resource()` & `rxResource()` (Signal-Native Async Loading)
In Angular 19, `resource()` (Promise-based) and `rxResource()` (RxJS-based) bridge **Signals** and **async HTTP fetching** declaratively—automatically cancelling in-flight requests when reactive `request` signals change, and exposing `.value()`, `.isLoading()`, `.error()`, and `.reload()` as Signals!

```ts
import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { rxResource } from '@angular/core/rxjs-interop';
import type { WireTransferRecord } from './models/banking.models';

@Component({
  selector: 'app-account-wires-panel',
  standalone: true,
  template: `
    <section>
      <select (change)="selectedAccountId.set($any($event.target).value)">
        <option value="acc-1">Treasury USD</option>
        <option value="acc-2">Treasury EUR</option>
      </select>
      <button type="button" (click)="wiresResource.reload()">Refresh</button>

      @if (wiresResource.isLoading()) {
        <p role="status">Loading wires...</p>
      } @else if (wiresResource.error()) {
        <p role="alert">Error loading wires.</p>
      } @else {
        <ul>
          @for (w of wiresResource.value() ?? []; track w.id) {
            <li>{{ w.referenceCode }} — {{ w.amountUsd }} USD ({{ w.status }})</li>
          }
        </ul>
      }
    </section>
  `,
})
export class AccountWiresPanelComponent {
  private readonly http = inject(HttpClient);
  readonly selectedAccountId = signal('acc-1');

  // Automatically re-fetches and cancels stale requests whenever selectedAccountId() changes!
  readonly wiresResource = rxResource({
    request: () => ({ accountId: this.selectedAccountId() }),
    loader: ({ request }) =>
      this.http.get<WireTransferRecord[]>(`/api/banking/accounts/${request.accountId}/wires`),
  });
}
```

### 12.2 `toSignal()` & `toObservable()` Interop Rules & Gotchas

| Helper | Direction | Key Rule / Gotcha |
| --- | --- | --- |
| **`toSignal(obs$, { initialValue })`** | `Observable<T>` -> `Signal<T>` | Must be called in an **injection context** (field initializer or constructor). Automatically unsubscribes on destroy! Without `initialValue` (or `requireSync: true` for `BehaviorSubject`), the signal type is `T \| undefined`. |
| **`toObservable(sig)`** | `Signal<T>` -> `Observable<T>` | Uses an internal `effect()`—so rapid synchronous `sig.set(1); sig.set(2);` only emits **`2`** asynchronously on the next microtask/effect flush! Never expect `toObservable` to emit intermediate synchronous writes. |

```ts
import { Component, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { debounceTime, distinctUntilChanged, switchMap, of } from 'rxjs';
import { HttpClient } from '@angular/common/http';

@Component({
  selector: 'app-interop-example',
  standalone: true,
  template: `<p>Results: {{ results().length }}</p>`,
})
export class InteropExampleComponent {
  private readonly http = inject(HttpClient);
  readonly query = signal('');

  // Signal -> Observable (debounce/switchMap) -> Signal (auto-unsubscribed!)
  readonly results = toSignal(
    toObservable(this.query).pipe(
      debounceTime(200),
      distinctUntilChanged(),
      switchMap((q) => (q ? this.http.get<unknown[]>(`/api/search?q=${q}`) : of([])))
    ),
    { initialValue: [] }
  );
}
```

### 12.3 Enterprise State Management Decision Matrix

| Approach | Best For | Pros | Watch-Outs |
| --- | --- | --- | --- |
| **Service + `signal()`** | Small/medium apps, local feature state | Zero extra dependencies, simple DI | No built-in DevTools action log or `rxMethod` |
| **NgRx `SignalStore`** | Modern Angular 18/19 feature & global state | Signal-native, minimal boilerplate, `withComputed`, `rxMethod` | Newer API; requires `@ngrx/signals` |
| **Classic NgRx `Store` + `Effects`** | Large multi-team enterprise apps (100+ devs) | Strict Redux event log, time-travel DevTools, cross-feature reactions | High boilerplate (actions, reducers, selectors, effects) |

### 12.4 Senior / Staff Angular Interview Deep-Dive Q&A

1. **Q: Why does `effect()` throw if you write to a Signal inside it by default?**
   - **A**: Writing to a Signal inside an `effect()` can create infinite reactive cycles (`A` triggers effect -> writes `B` -> triggers effect -> writes `A`). Angular blocks signal writes inside `effect()` unless you model derived state with `computed()` / `linkedSignal()` instead (which is almost always the right architectural fix).
2. **Q: When do you still need RxJS if Angular has Signals?**
   - **A**: Signals excel at **synchronous state & derived values**. RxJS excels at **asynchronous event coordination over time**: debouncing, cancelling in-flight HTTP calls (`switchMap`), preventing double-clicks (`exhaustMap`), retrying WebSockets with exponential backoff, and `forkJoin`/`combineLatest` stream orchestration.
3. **Q: What happens if you forget `track` in `@for`?**
   - **A**: Angular's compiler rejects `@for` without `track` at build time! Using `track item.id` ensures DOM nodes are moved rather than destroyed and recreated when items reorder.
4. **Q: How does `OnPush` work in a Zoneless Angular app?**
   - **A**: In Zoneless mode, Angular no longer patches browser APIs. A component re-renders **only** when a Signal read in its template changes, an `async` pipe emits, a DOM event bound in that component fires, or `ChangeDetectorRef.markForCheck()` is called.
5. **Q: Why must `catchError` be placed *inside* `switchMap` rather than on the outer `pipe`?**
   - **A**: In RxJS, an unhandled error completes/terminates the stream. An outer `catchError` catches the error *after* the outer stream has already died—so subsequent keystrokes stop working. Placing `catchError` inside `switchMap` recovers the inner HTTP Observable and keeps the outer stream alive.
6. **Q: How do you prevent 5 concurrent 401 responses from firing 5 `/api/auth/refresh` requests?**
   - **A**: Track an `isRefreshing` boolean and a `BehaviorSubject<string | null>(null)` in the functional `HttpInterceptorFn`. The first 401 triggers the refresh; the other 4 pipe `refreshSubject$.pipe(filter(Boolean), take(1), switchMap(...))` to wait for the single new token and replay their requests.

---

## 13. Enterprise Angular Scaling: SSR Hydration, Nx Boundaries & Accessibility (a11y)

### 13.1 Angular SSR & Incremental Hydration (`@defer (hydrate on ...)`)
In large banking and e-commerce portals, shipping a 400 KB JavaScript bundle and hydrating the entire page on load delays **Interaction to Next Paint (INP)** and **Total Blocking Time (TBT)**. Angular 18/19 solves this with:
1. **Non-Destructive DOM Hydration** (`provideClientHydration()`): Reuses the server-rendered HTML nodes instead of destroying and recreating them on boot.
2. **Event Replay** (`withEventReplay()`): Captures user clicks that happen *before* JavaScript finishes downloading and replays them once hydration completes.
3. **Incremental Hydration** (`@defer (hydrate on viewport)` / `hydrate on interaction`): Leaves below-the-fold widgets as static server HTML with **zero JS hydrated** until the user scrolls or interacts with them.

```ts
// app.config.ts (SSR + Event Replay + Incremental Hydration)
import { ApplicationConfig, provideExperimentalZonelessChangeDetection } from '@angular/core';
import {
  provideClientHydration,
  withEventReplay,
  withIncrementalHydration,
} from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { APP_ROUTES } from './app.routes';

export const ssrAppConfig: ApplicationConfig = {
  providers: [
    provideExperimentalZonelessChangeDetection(),
    provideRouter(APP_ROUTES),
    provideClientHydration(withEventReplay(), withIncrementalHydration()),
  ],
};
```

```html
<!-- Hydrates ONLY when scrolled into view, keeping initial TBT near zero -->
@defer (hydrate on viewport) {
  <app-portfolio-analytics-matrix [accountId]="selectedAccountId()" />
} @placeholder {
  <div class="skeleton-panel">Analytics matrix loading...</div>
}
```

### 13.2 SSR Browser-Only Guarding (`afterNextRender` vs `isPlatformBrowser`)
During SSR, `window`, `document`, `localStorage`, and `WebSocket` **do not exist** on the Node.js server. Calling `window.innerWidth` in `ngOnInit()` crashes SSR!
Use Angular's `afterNextRender()` (runs *only* in the browser after the DOM is painted) or `inject(PLATFORM_ID)`:

```ts
import { Component, PLATFORM_ID, afterNextRender, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';

@Component({
  selector: 'app-viewport-tracker',
  standalone: true,
  template: `<p>Viewport width: {{ width() }}px</p>`,
})
export class ViewportTrackerComponent {
  private readonly platformId = inject(PLATFORM_ID);
  readonly width = signal(0);

  constructor() {
    // Safe in SSR: afterNextRender never runs on the server!
    afterNextRender(() => {
      this.width.set(window.innerWidth);
    });
  }

  readStorageSafely(key: string): string | null {
    return isPlatformBrowser(this.platformId) ? sessionStorage.getItem(key) : null;
  }
}
```

### 13.3 Nx Monorepo Module Boundary Enforcement
In enterprise Angular monorepos (50+ libraries), teams enforce strict architectural layers using `@nx/enforce-module-boundaries` in `eslint.config.mjs`:

```mermaid
 flowchart LR
    App["type:app (banking-portal)"]:::primary
    Feat["type:feature (feature-wire-transfer, feature-portfolio)<br/>CANNOT import another type:feature"]:::accent
    Data["type:data-access (data-access-portfolio, data-access-auth)"]:::success
    UiUtil["type:ui / type:util (ui-design-system, util-currency)<br/>Pure presentational / pure functions (no HTTP, no feature deps)"]:::neutral

    App --> Feat
    App --> Data
    App --> UiUtil
    Feat --> Data
    Feat --> UiUtil
    Data --> UiUtil

    classDef primary fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef accent fill:#312e81,stroke:#818cf8,stroke-width:2px,color:#e0e7ff
    classDef success fill:#064e3b,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef neutral fill:#0f172a,stroke:#475569,stroke-width:1.5px,color:#cbd5e1
```

### 13.4 Enterprise Accessibility (`@angular/cdk/a11y`) & Live Announcements
Financial and government portals must meet **WCAG 2.1 AA**. Angular CDK provides `LiveAnnouncer` for screen-reader updates (such as live wire-transfer confirmations) and `cdkTrapFocus` for accessible modals:

```ts
import { Injectable, inject } from '@angular/core';
import { LiveAnnouncer } from '@angular/cdk/a11y';

@Injectable({ providedIn: 'root' })
export class BankingA11yService {
  private readonly announcer = inject(LiveAnnouncer);

  announceWireResult(referenceCode: string, status: string): void {
    void this.announcer.announce(
      `Wire transfer ${referenceCode} status updated to ${status}`,
      'polite'
    );
  }

  announceUrgentAlert(message: string): void {
    void this.announcer.announce(message, 'assertive');
  }
}
```

### 13.5 Quick Comparison: Without-Library vs. With-Library Across Angular Ecosystem

| Concern | Without-Library / Naive Approach | Recommended Angular 18/19 Solution |
| --- | --- | --- |
| **Component Registration** | Heavy `NgModule` declarations & circular imports | Standalone Components (`imports: [...]` directly) |
| **Change Detection** | `Zone.js` full-tree dirty checking | Signals (`signal`, `computed`) + `OnPush` + Zoneless |
| **Async Search / Race Conditions** | Nested `.subscribe()` without cancellation | `switchMap` + inner `catchError` + `takeUntilDestroyed` |
| **Double-Submit Protection** | Manual `isSubmitting` boolean flag (race-prone) | `exhaustMap` (ignores clicks until HTTP completes) |
| **Global Feature State** | Ad-hoc `BehaviorSubject`s scattered in services | NgRx `SignalStore` (`withState`, `withComputed`, `rxMethod`) |
| **HTTP Auth & Correlation** | Copy-pasting `Authorization` headers in every service | Functional `HttpInterceptorFn` (`authInterceptor` + `telemetryInterceptor`) |
| **Form Validation** | Template-driven `[(ngModel)]` with manual checks | `NonNullableFormBuilder` + `Validators` + `AsyncValidatorFn` |
| **Bundle & Chart Loading** | Eagerly importing 200 KB chart libs in `main.js` | `@defer (on viewport; prefetch on idle)` |

### 13.6 Production Build Optimization & Bundle Budget Checklist

1. **Enforce Strict Bundle Budgets (`angular.json`)**:
   - Set `"initial"` budget to `maximumWarning: "250kB"`, `maximumError: "500kB"` so accidental heavy imports fail CI immediately.
2. **Use `@angular/build:application` (esbuild + Vite)**:
   - Angular 18/19's default `application` builder replaces legacy Webpack with esbuild, cutting production build times by 3–5× and enabling native `@defer` chunk splitting.
3. **Tree-Shake RxJS & Material / CDK**:
   - Always import from `'rxjs'` (never `'rxjs/operators'` legacy paths) and import individual standalone components/directives rather than barrel modules.
4. **Preconnect & Image Optimization (`NgOptimizedImage`)**:
   - Use `<img ngSrc="..." width="400" height="300" priority />` for Largest Contentful Paint (LCP) hero images to enforce explicit dimensions (zero CLS) and automatic `fetchpriority="high"`.
5. **Production Security Headers**:
   - Pair Angular's built-in `DomSanitizer` XSS protection with a strict `Content-Security-Policy` (CSP) and `HttpOnly; Secure; SameSite=Strict` cookies for refresh tokens—never store long-lived refresh tokens in `localStorage`.

### 13.7 Angular Signals vs. React Hooks Quick Reference (Cross-Framework Cheat Sheet)

| Need | Angular 18/19 | React 19 |
| --- | --- | --- |
| **Local Reactive State** | `count = signal(0)` | `const [count, setCount] = useState(0)` |
| **Derived / Memoized Value** | `double = computed(() => count() * 2)` | `const double = useMemo(() => count * 2, [count])` |
| **Side Effect** | `effect(() => console.log(count()))` | `useEffect(() => console.log(count), [count])` |
| **Component Input (Prop)** | `user = input.required<User>()` | `function Card({ user }: { user: User })` |
| **Component Output (Callback)** | `saved = output<User>()` | `onSaved: (user: User) => void` |
| **DOM Element Reference** | `inputEl = viewChild<ElementRef>('myInput')` | `const inputRef = useRef<HTMLInputElement>(null)` |
| **Async Data Fetching** | `rxResource(...)` or `HttpClient` + `SignalStore` | `useQuery(...)` (TanStack Query) or `use(promise)` |
| **Lazy Chunk / Code Split** | `@defer (on viewport)` / `loadComponent` | `React.lazy()` + `<Suspense>` |
| **Global State Store** | NgRx `SignalStore` / `@Injectable({ providedIn: 'root' })` | Zustand / Redux Toolkit |
| **Form Validation** | Typed `FormGroup` + `Validators` | React Hook Form + Zod (`zodResolver`) |
