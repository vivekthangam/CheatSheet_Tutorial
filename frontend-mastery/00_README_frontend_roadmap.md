# 🧭 Frontend Mastery Roadmap & Architecture Suite

| [🏠 Back to Home](../README.md) | [⚛️ React Master Guide](../frontend-web/react_master_guide.md) | [🅰️ Angular Master Guide](../frontend-web/angular_master_guide.md) | [▲ Next.js & RSC Guide](../frontend-web/nextjs_rsc_master_guide.md) | [📘 TypeScript Master Guide](../frontend-web/typescript_master_guide.md) |
| --- | --- | --- | --- | --- |

A structured, production-first curriculum for mastering modern enterprise frontend engineering—bridging **core language foundations**, **React 19 ecosystem**, **Angular 18/19 Signal & RxJS architecture**, and **Next.js Server Components**. Designed with **plain-English mental models first** and **Java/Spring Boot analogies second** so backend and full-stack engineers can ramp up to staff-level frontend architecture without guesswork.

---

## 📚 Complete Curriculum & Navigation

### 1. Core Foundations (Existing Deep-Dive Guides)
| Module | Focus Area | Best For |
| --- | --- | --- |
| [📘 TypeScript Master Guide](../frontend-web/typescript_master_guide.md) | Structural typing, generics, discriminated unions, conditional/mapped types, `satisfies`, strict compiler flags | Type-safe domain modeling (like Java Generics + Sealed Interfaces) |
| [⚛️ React Master Guide](../frontend-web/react_master_guide.md) | React 18/19 core, JSX, Virtual DOM, Fiber internals, Hooks, Concurrent Rendering, Module Federation | Understanding React's rendering engine & core primitives |
| [🅰️ Angular Master Guide](../frontend-web/angular_master_guide.md) | Angular 17/18/19 platform, Standalone Components, Ivy Incremental DOM, DI, Signals, RxJS, Nx monorepos | Understanding Angular's batteries-included enterprise platform |
| [▲ Next.js & RSC Master Guide](../frontend-web/nextjs_rsc_master_guide.md) | App Router, React Server Components (RSC), Server Actions, Streaming SSR, Edge/ISR caching | Full-stack React, SEO-critical apps, BFF patterns |

### 2. Ecosystem Mastery Modules (This Suite)
| Module | Title | Key Technologies Covered |
| --- | --- | --- |
| [01 — React Ecosystem](01_react_ecosystem_state_routing_forms_testing.md) | **React 19 Ecosystem: State, Routing, Forms & Testing** | React 19 (`useActionState`, `useOptimistic`, `use`), `useState`/`useReducer` vs **Zustand** vs **Redux Toolkit**, **TanStack Query** (`staleTime`, `gcTime`, optimistic updates), **React Router v7**, **React Hook Form + Zod**, **Vitest + RTL + MSW**, 5+ War Room RCAs, **E-Commerce Admin & Analytics Dashboard** |
| [02 — Angular Ecosystem](02_angular_ecosystem_signals_rxjs_ngrx_testing.md) | **Angular 18/19 Ecosystem: Signals, RxJS, NgRx & Testing** | Standalone Components, `@if`/`@for`/`@defer`, **Angular Signals** (`signal`, `computed`, `effect`, `linkedSignal`, `resource`) & **Zoneless**, **RxJS** (`Observable`, `Subject`, `BehaviorSubject`, `switchMap`/`mergeMap`/`exhaustMap`/`concatMap`, `takeUntilDestroyed`), **NgRx** (`SignalStore` & Store/Effects), Typed Reactive Forms, `HttpClient` Functional Interceptors, Route Guards/Resolvers, **Jasmine/Jest**, 5+ War Room RCAs, **Enterprise Banking & Real-Time Portfolio Portal** |

---

## 🗺️ Recommended Learning Path

```mermaid
flowchart TD
    S1["STEP 1: Language & Type System<br/>TypeScript Master Guide (Interfaces, Discriminated Unions, Generics)"]:::primary
    S2["STEP 2: Pick Your Primary UI Framework Core"]:::accent
    R["React Path: React Master Guide + Module 01 (Ecosystem)"]:::neutral
    A["Angular Path: Angular Master Guide + Module 02 (Ecosystem)"]:::neutral
    S3["STEP 3: Full-Stack & Server Rendering<br/>Next.js & RSC Master Guide (Server Components, Streaming, Caching)"]:::success

    S1 --> S2
    S2 --> R
    S2 --> A
    R --> S3
    A --> S3

    classDef primary fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef accent fill:#312e81,stroke:#818cf8,stroke-width:2px,color:#e0e7ff
    classDef success fill:#064e3b,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef neutral fill:#0f172a,stroke:#475569,stroke-width:1.5px,color:#cbd5e1
```

---

## ⚖️ React Ecosystem vs. Angular Platform at a Glance

| Dimension | React 19 Ecosystem (Module 01) | Angular 18/19 Platform (Module 02) |
| --- | --- | --- |
| **Rendering Engine** | Virtual DOM + Fiber (Concurrent, Interruptible) | Ivy Incremental DOM + Fine-Grained Signals (Zoneless) |
| **Client State** | `useState`/`useReducer`, Zustand (atomic), Redux Toolkit | `signal()`/`computed()`, Services (`inject()`), NgRx SignalStore |
| **Server State / Caching** | TanStack Query (`useQuery`, `useMutation`, invalidation) | `HttpClient` + `rxResource`/`resource` or NgRx Effects / TanStack Query |
| **Routing** | React Router v7 (loaders, actions, nested `<Outlet />`) | `@angular/router` (lazy `loadComponent`, functional `CanActivateFn`, Resolvers) |
| **Forms & Validation** | React Hook Form + Zod (`zodResolver`, schema-first) | Typed Reactive Forms (`FormGroup`, `Validators`, custom `ValidatorFn`) |
| **Async / Streams** | Promises, `async/await`, `AbortController`, `use()` | RxJS `Observable` (`switchMap`, `exhaustMap`, `takeUntilDestroyed()`) |
| **Testing Stack** | Vitest + React Testing Library + MSW (Mock Service Worker) | Jasmine/Karma or Jest + `TestBed` + `HttpTestingController` |
| **Java / Spring Analogy** | Pick-your-own best-of-breed libraries (Spring Boot starters assembled à la carte) | Full opinionated platform (Spring Boot + Spring Security + Spring MVC + Bean Validation) |

---

## 🔗 Additional Reference Guides in `frontend-web/`

- [🟨 JavaScript Master Guide](../frontend-web/javascript_master_guide.md) — Event loop, closures, prototypes, promises, microtasks
- [🚀 Tier-1 V8 / React / TS Core Internals](../frontend-web/v8_react_ts_core_internals_interview_master_guide.md) — V8 hidden classes, JIT, Fiber lane priorities
- [🎨 CSS & Sass Master Guide](../frontend-web/css_sass_master_guide.md) — Flexbox, Grid, container queries, design tokens
- [🌐 Frontend Polyglot Technical Terms Encyclopedia](../frontend-web/frontend_polyglot_technical_terms_master_guide.md) — Glossary of browser & UI engineering terms
