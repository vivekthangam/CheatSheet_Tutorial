# 🟢🐹 Module 04: Vue.js 3 & Ember.js — Complete Basic-to-Advanced Guide & Interview Scenarios

| [🧭 Roadmap](00_README_frontend_roadmap.md) | [⚛️ Module 01: React Ecosystem](01_react_ecosystem_state_routing_forms_testing.md) | [🅰️ Module 02: Angular Ecosystem](02_angular_ecosystem_signals_rxjs_ngrx_testing.md) | [📄 Module 05: JS/MJS/ESM & HTML Alternatives](05_js_mjs_esm_and_html_alternatives_pug_ejs_htmx_scenarios.md) |
| --- | --- | --- | --- |

A production-grade, end-to-end engineering guide to **Vue.js 3** (Composition API, `<script setup>`, `Proxy`-based reactivity internals, `Pinia`, `Vue Router`, and `Nuxt 3` SSR) and **Ember.js** (Ember Octane, `@tracked` auto-tracking, the **Glimmer VM**, Services & Dependency Injection, **Ember Data** `Store`/Adapters, Router `model()` hooks, and Ember CLI). Every concept starts with a **plain-English mental model**, maps directly to **Java / Spring Boot analogies**, contrasts **Without-Framework vs. With-Framework**, dissects **engine internals**, builds a **real-time enterprise project**, and closes with **34 Basic-to-Advanced Interview Scenarios**.

---

## 📑 Table of Contents

1. [Detailed Plain-English Explanation (Start Here!)](#1-detailed-plain-english-explanation-start-here)
2. [For Java Developers](#2-for-java-developers)
3. [Without-Framework vs. With-Framework](#3-without-framework-vs-with-framework)
4. [Vue.js 3 Complete Guide (Basic to Advanced + Internals)](#4-vuejs-3-complete-guide-basic-to-advanced--internals)
   - [4.1 SFCs, `<script setup>`, and Composition API vs. Options API](#41-sfcs-script-setup-and-composition-api-vs-options-api)
   - [4.2 `ref` vs. `reactive` & Vue 3 `Proxy` Reactivity Internals](#42-ref-vs-reactive--vue-3-proxy-reactivity-internals)
   - [4.3 `computed`, `watch`, and `watchEffect` (Plus `onWatcherCleanup`)](#43-computed-watch-and-watcheffect-plus-onwatchercleanup)
   - [4.4 Component Communication: Props, Emits, `v-model`, Slots & `provide`/`inject`](#44-component-communication-props-emits-v-model-slots--provideinject)
   - [4.5 Pinia State Management (Setup Stores vs. Option Stores)](#45-pinia-state-management-setup-stores-vs-option-stores)
   - [4.6 Vue Router 4 (Guards, Lazy Loading, Nested Routes, Meta)](#46-vue-router-4-guards-lazy-loading-nested-routes-meta)
   - [4.7 Nuxt 3 SSR, Hybrid Rendering & Compiler Internals (`patchFlags`)](#47-nuxt-3-ssr-hybrid-rendering--compiler-internals-patchflags)
5. [Ember.js Complete Guide (Octane, Glimmer VM, Services & Ember Data)](#5-emberjs-complete-guide-octane-glimmer-vm-services--ember-data)
   - [5.1 Ember Octane Philosophy & Convention Over Configuration](#51-ember-octane-philosophy--convention-over-configuration)
   - [5.2 `@tracked` Auto-Tracking & Glimmer VM Internals](#52-tracked-auto-tracking--glimmer-vm-internals)
   - [5.3 Glimmer Components, `<template>` (`.gjs`/`.gts`), Actions & Modifiers](#53-glimmer-components-template-gjsgts-actions--modifiers)
   - [5.4 Services & Dependency Injection (`@service`)](#54-services--dependency-injection-service)
   - [5.5 Ember Data: `Store`, `Model`, Adapters, Serializers & `@ember-data/request`](#55-ember-data-store-model-adapters-serializers--ember-datarequest)
   - [5.6 Ember Router, Nested Routes, `model()` Hooks & Loading/Error Substates](#56-ember-router-nested-routes-model-hooks--loadingerror-substates)
   - [5.7 Ember CLI, Embroider Build Pipeline & QUnit Testing](#57-ember-cli-embroider-build-pipeline--qunit-testing)
6. [Real-Time Project: Enterprise Inventory & Order Fulfillment Console](#6-real-time-project-enterprise-inventory--order-fulfillment-console)
7. [34 Basic-to-Advanced Interview Scenarios (Vue.js 3 & Ember.js)](#7-34-basic-to-advanced-interview-scenarios-vuejs-3--emberjs)

---

## 1. Detailed Plain-English Explanation (Start Here!)

If you have never touched Vue.js or Ember.js before, forget the buzzwords and start with what both frameworks are trying to solve: **keeping the browser screen (the DOM) automatically in sync with your application's data without turning your codebase into spaghetti.**

### What is Vue.js 3 in Plain English?
Imagine a smart spreadsheet. When cell `C1` has the formula `=A1 + B1`, you never manually recalculate `C1` when `A1` changes—the spreadsheet tracks that `C1` depends on `A1` and `B1`, and updates `C1` automatically.

**Vue.js 3** brings that exact spreadsheet mental model to web UIs:
1. **Single-File Components (`.vue`):** Each UI piece—like a `<ProductCard />`—lives in one `.vue` file containing three clean sections: `<script setup>` (your logic), `<template>` (your HTML with `{{ }}` bindings), and `<style scoped>` (CSS that cannot leak out to break other components).
2. **Fine-Grained Reactivity (`ref` / `reactive`):** Vue wraps your data in a JavaScript `Proxy` (an invisible security guard around an object). When your template reads `price`, Vue notes: *"This template depends on `price`."* When you later run `price.value = 49.99`, Vue knows *exactly* which DOM text node to update—no manual `setState` calls and no guessing.
3. **Progressive Ecosystem (`Pinia`, `Vue Router`, `Nuxt`):** Vue's core is small and approachable, like LEGO bricks. Need shared global state? Snap in **Pinia**. Need multi-page URL navigation? Snap in **Vue Router**. Need server-side rendering (SSR) for SEO and fast initial load? Snap in **Nuxt 3**.

### What is Ember.js in Plain English?
If Vue.js is a box of modular LEGO bricks, **Ember.js** is a **fully outfitted commercial airplane cockpit** built for massive, long-lived enterprise applications (like LinkedIn, Intercom, Square, and HashiCorp Consul).

1. **Convention Over Configuration:** In many frontend stacks, two teams at the same company pick five different routers, four state libraries, and three folder layouts. Ember eliminates "decision fatigue": every Ember app puts routes in `app/routes/`, models in `app/models/`, services in `app/services/`, and components in `app/components/`. An Ember developer can jump into a 10-year-old Ember codebase on Day 1 and immediately know where everything lives.
2. **Ember Octane & `@tracked`:** Modern Ember (called **Octane**) uses native JavaScript classes with a tiny `@tracked` decorator on properties that change over time. Behind the scenes, the **Glimmer VM** (Ember's ultra-fast rendering engine) compiles templates into compact bytecode and uses revision counters to update only the exact DOM nodes affected.
3. **Batteries Included:** Ember ships with its own **Router** (where URLs are first-class citizens with `model()` data-loading hooks), **Dependency Injection** (`@service`), **Ember Data** (a full client-side ORM/cache with Adapters and Serializers), and **Ember CLI** (scaffolding, dev server, and QUnit test runner).

### Quick Side-by-Side Mental Model

| Feature | Vue.js 3 | Ember.js (Octane) |
| --- | --- | --- |
| **Core Philosophy** | Progressive, approachable, incrementally adoptable | Batteries-included, convention over configuration |
| **Reactivity Model** | `Proxy`-based `ref()` / `reactive()` + `WeakMap` dependency graph | `@tracked` properties + revision-tag auto-tracking |
| **Rendering Engine** | Hybrid Virtual DOM + Compiler `patchFlags` (Vapor Mode emerging) | **Glimmer VM** (append/update bytecode, no full VDOM tree diffing) |
| **Component Format** | `.vue` Single-File Component (`<script setup>`, `<template>`, `<style>`) | Glimmer Component `.gjs`/`.gts` (`<template>`) or `.js` + `.hbs` |
| **Global State** | **Pinia** stores (`defineStore`) | **Services** (`@service`) + **Ember Data** `Store` |
| **Data Fetching** | `fetch` / Axios / TanStack Vue Query / Nuxt `useFetch` | Router `model()` hooks + **Ember Data** `store.findRecord()` / `query()` |
| **Best Fit** | Startups to large enterprises wanting flexibility + fast ramp-up | Long-lived, multi-team enterprise apps prioritizing stability & zero-churn upgrades |

---

## 2. For Java Developers

If you come from **Java, Spring Boot, Jakarta EE, Hibernate, and Maven/Gradle**, Vue.js 3 and Ember.js map cleanly to patterns you already use every day:

| Frontend Concept (Vue 3 / Ember) | Java / Spring Boot Equivalent | Key Mental Model & Crucial Difference |
| --- | --- | --- |
| **Vue `<script setup>` / Ember Component** | Thymeleaf Fragment + Spring `@Controller` ViewModel | Holds presentation state and event handlers; renders declarative HTML templates. |
| **Vue `ref()` / `reactive()`** | `ObservableValue` / Reactive property | Mutating `.value` automatically notifies subscribed `computed` values and DOM templates. |
| **Ember `@tracked` property** | Dirty-checked entity field with version counter | Reading a `@tracked` field during render subscribes the template; reassigning it bumps the revision tag. |
| **Vue `computed()` / Ember `get fullName()`** | Lazy memoized getter (like Guava `Suppliers.memoize` invalidated on dependency change) | Cached until an underlying reactive dependency changes. Never causes side effects! |
| **Vue `provide` / `inject`** | Scoped Spring `ApplicationContext` / `ThreadLocal` for a component subtree | Ancestor provides a key/value; any deeply nested descendant injects it without prop-drilling. |
| **Pinia Store / Ember `@service`** | Spring `@Service` (Singleton Bean) | Shared singleton holding state and business actions, injected into components (`useCartStore()` or `@service cart`). |
| **Ember Dependency Injection (`@service`)** | Spring `@Autowired` / Jakarta CDI `@Inject` | Ember's `Owner` container resolves singletons lazily by name (`@service('session') auth`). |
| **Ember Data (`Store`, `Model`, `Adapter`, `Serializer`)** | **Hibernate / Spring Data JPA** (`EntityManager` + `Repository` + Jackson `JsonDeserializer`) | `Store` is the 1st-level Identity Map cache; `Adapter` handles HTTP transport; `Serializer` normalizes JSON:API / REST payloads. |
| **Vue Router / Ember Router** | Spring MVC `@RequestMapping` + `HandlerInterceptor` | Maps URLs to component hierarchies; Vue uses `beforeEach` guards, Ember uses `beforeModel()` / `model()` hooks. |
| **Ember CLI (`ember generate`, `ember test`)** | Spring Initializr + Maven Archetypes + JUnit | Standardized project generator, build pipeline, and test harness. |

---

## 3. Without-Framework vs. With-Framework

To truly appreciate *why* Vue 3's `Proxy` reactivity and Ember's `@tracked` + Glimmer VM exist, let's build the exact same **Live Order Line-Item Calculator** (quantity +/-, unit price, tax rate, and live subtotal) in:
1. **Without a Framework** (Vanilla JavaScript + manual DOM + raw `Proxy`)
2. **With Vue.js 3** (`<script setup>`)
3. **With Ember.js Octane** (`@tracked` + `<template>`)

### 3.1 Without a Framework (Vanilla JS — Manual DOM Sync Trap)
```html
<!-- index.html (Vanilla JS) -->
<div id="app">
  <h3 id="item-name"></h3>
  <button id="dec">-</button>
  <span id="qty"></span>
  <button id="inc">+</button>
  <p>Subtotal: $<span id="subtotal"></span></p>
  <p>Total (with 8% tax): $<span id="total"></span></p>
</div>

<script>
  const state = { name: 'Mechanical Keyboard', price: 120, qty: 1, taxRate: 0.08 };

  const qtyEl = document.getElementById('qty');
  const subtotalEl = document.getElementById('subtotal');
  const totalEl = document.getElementById('total');
  document.getElementById('item-name').textContent = state.name;

  function render() {
    // Problem 1: Every state change forces us to manually remember EVERY derived DOM node.
    // If someone adds a "discount badge" later and forgets to update render(), UI drifts!
    const subtotal = state.price * state.qty;
    const total = subtotal * (1 + state.taxRate);
    qtyEl.textContent = String(state.qty);
    subtotalEl.textContent = subtotal.toFixed(2);
    totalEl.textContent = total.toFixed(2);
  }

  document.getElementById('inc').addEventListener('click', () => {
    state.qty += 1;
    render(); // Problem 2: Manual re-render call at every mutation site
  });

  document.getElementById('dec').addEventListener('click', () => {
    if (state.qty > 1) {
      state.qty -= 1;
      render();
    }
  });

  render();
</script>
```
**Why this breaks at scale:**
- You must manually query DOM elements, bind listeners, and remember to call `render()` after every mutation.
- If two components share `state.qty` (e.g., a header cart badge and a checkout drawer), you have to invent your own pub/sub event bus and remember to unsubscribe when elements are removed—otherwise you leak memory.

### 3.2 With Vue.js 3 (`<script setup>`)
```vue
<!-- OrderLineItem.vue -->
<script setup lang="ts">
import { ref, computed } from 'vue';

const name = 'Mechanical Keyboard';
const price = 120;
const taxRate = 0.08;

const qty = ref(1);
const subtotal = computed(() => price * qty.value);
const total = computed(() => subtotal.value * (1 + taxRate));

function decrement() {
  if (qty.value > 1) qty.value--;
}
</script>

<template>
  <div>
    <h3>{{ name }}</h3>
    <button @click="decrement" :disabled="qty <= 1">-</button>
    <span>{{ qty }}</span>
    <button @click="qty++">+</button>
    <p>Subtotal: ${{ subtotal.toFixed(2) }}</p>
    <p>Total (with 8% tax): ${{ total.toFixed(2) }}</p>
  </div>
</template>
```
**What Vue solved:** Zero `document.getElementById`, zero manual `render()`, automatic caching on `subtotal` and `total`, and declarative `:disabled` binding.

### 3.3 With Ember.js Octane (`.gjs` Single-File Template Tag)
```gjs
// app/components/order-line-item.gjs
import Component from '@glimmer/component';
import { tracked } from '@glimmer/tracking';
import { on } from '@ember/modifier';
import { fn } from '@ember/helper';

export default class OrderLineItem extends Component {
  name = 'Mechanical Keyboard';
  price = 120;
  taxRate = 0.08;

  @tracked qty = 1;

  get subtotal() {
    return this.price * this.qty;
  }

  get total() {
    return this.subtotal * (1 + this.taxRate);
  }

  get isMinQty() {
    return this.qty <= 1;
  }

  get formattedSubtotal() {
    return this.subtotal.toFixed(2);
  }

  get formattedTotal() {
    return this.total.toFixed(2);
  }

  increment = () => {
    this.qty += 1;
  };

  decrement = () => {
    if (this.qty > 1) {
      this.qty -= 1;
    }
  };

  <template>
    <div>
      <h3>{{this.name}}</h3>
      <button type="button" disabled={{this.isMinQty}} {{on "click" this.decrement}}>-</button>
      <span>{{this.qty}}</span>
      <button type="button" {{on "click" this.increment}}>+</button>
      <p>Subtotal: ${{this.formattedSubtotal}}</p>
      <p>Total (with 8% tax): ${{this.formattedTotal}}</p>
    </div>
  </template>
}
```
**What Ember solved:** Native JavaScript getters (`get subtotal()`) automatically participate in Glimmer's auto-tracking when they read `@tracked this.qty`. No `.value` unwrapping, no `computed()` wrapper needed—just standard ES classes and `@tracked`.

---

## 4. Vue.js 3 Complete Guide (Basic to Advanced + Internals)

### 4.1 SFCs, `<script setup>`, and Composition API vs. Options API

Vue 2 popularized the **Options API** (`data()`, `methods`, `computed`, `mounted()`). Vue 3 still supports Options API, but **Composition API with `<script setup>`** is the modern standard because:
1. **Logic groups by feature, not by option type:** In Options API, a single "search + debounce + pagination" feature is scattered across `data`, `computed`, `methods`, and `watch`. In Composition API, you extract it into a reusable **composable** (`useProductSearch()`).
2. **First-class TypeScript inference:** `<script setup lang="ts">` compiles directly into the component's `setup()` function with zero `this` type-gymnastics.
3. **Zero runtime boilerplate:** Top-level bindings (`const`, `function`, `import`) are automatically exposed to `<template>`.

#### Reusable Composable Example (`useDebounceFetch.ts`)
```ts
// composables/useDebounceFetch.ts
import { ref, watch, onWatcherCleanup, type Ref } from 'vue';

export function useDebounceFetch<T>(query: Ref<string>, urlBuilder: (q: string) => string, delayMs = 300) {
  const data = ref<T | null>(null);
  const error = ref<string | null>(null);
  const isLoading = ref(false);

  watch(query, (newQuery) => {
    const trimmed = newQuery.trim();
    if (!trimmed) {
      data.value = null;
      return;
    }

    const controller = new AbortController();
    const timer = setTimeout(async () => {
      isLoading.value = true;
      error.value = null;
      try {
        const res = await fetch(urlBuilder(trimmed), { signal: controller.signal });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        data.value = (await res.json()) as T;
      } catch (err: unknown) {
        if ((err as Error).name !== 'AbortError') {
          error.value = err instanceof Error ? err.message : 'Request failed';
        }
      } finally {
        isLoading.value = false;
      }
    }, delayMs);

    // Vue 3.5+ onWatcherCleanup (or 3rd arg onCleanup in earlier 3.x)
    onWatcherCleanup(() => {
      clearTimeout(timer);
      controller.abort();
    });
  });

  return { data, error, isLoading };
}
```

---

### 4.2 `ref` vs. `reactive` & Vue 3 `Proxy` Reactivity Internals

#### `ref()` vs. `reactive()` — When to Use Which
- **`ref(initialValue)`**: Works for **any** type (primitives `number`/`string`/`boolean`, objects, arrays). Access/mutate via `.value` in `<script>`, and **auto-unwrapped** in `<template>` (`{{ count }}`, not `{{ count.value }}`). You can reassign `user.value = newUser` without losing reactivity.
- **`reactive(obj)`**: Only works for **objects, arrays, `Map`, `Set`** (not primitives). No `.value` needed. **Trap:** Destructuring `const { count } = reactive({ count: 0 })` disconnects `count` from the Proxy! (Use `toRefs(state)` if you must destructure.)

> **Production Rule of Thumb:** Default to **`ref()`** for almost everything. It makes reactive boundaries explicit (`.value` tells every reader "this is reactive") and never suffers from accidental destructuring or full-object reassignment bugs.

#### Under the Hood: Vue 3's `Proxy` + `WeakMap` Reactivity Engine
How does Vue 3 know *exactly* which `computed` or template effect to re-run when `state.price = 50` executes?

```mermaid
 flowchart LR
    TM["targetMap (WeakMap&lt;targetObject, depsMap&gt;)"]:::primary
    TO["targetObject (e.g. { price: 100, qty: 2 })"]:::accent
    DM["depsMap (Map&lt;propertyKey, depSet&gt;)"]:::success
    P["'price' -> Set&lt;ReactiveEffect&gt; [ renderEffect, totalComputedEffect ]"]:::neutral
    Q["'qty' -> Set&lt;ReactiveEffect&gt; [ renderEffect, totalComputedEffect ]"]:::neutral

    TM --> TO --> DM
    DM --> P
    DM --> Q

    classDef primary fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef accent fill:#312e81,stroke:#818cf8,stroke-width:2px,color:#e0e7ff
    classDef success fill:#064e3b,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef neutral fill:#0f172a,stroke:#475569,stroke-width:1.5px,color:#cbd5e1
```

1. **Read (`get` trap -> `track(target, key)`):**
   When a template render function or `computed` runs, Vue sets a module-level pointer `activeEffect = currentEffect`. When the code reads `proxy.price`, the `Proxy` `get` trap intercepts the read, looks up `targetMap.get(target).get('price')`, and adds `activeEffect` to that `Set`.
2. **Write (`set` trap -> `trigger(target, key)`):**
   When your code executes `proxy.price = 50`, the `Proxy` `set` trap intercepts the write, checks `Object.is(oldVal, newVal)` (if unchanged, does nothing!), looks up all `ReactiveEffect`s registered for `'price'`, and schedules them.
3. **Microtask Scheduler (`queueJob`):**
   If you mutate `qty.value++` and `price.value = 50` in the same synchronous click handler, Vue does **not** re-render the DOM twice. It pushes the component's render job into a deduplicated queue flushed on `Promise.resolve().then(...)` (the microtask queue).

Here is a simplified, working 35-line mental-model implementation of Vue 3's core reactivity engine:

```ts
type EffectFn = () => void;
let activeEffect: EffectFn | null = null;
const targetMap = new WeakMap<object, Map<string | symbol, Set<EffectFn>>>();

function track(target: object, key: string | symbol) {
  if (!activeEffect) return;
  let depsMap = targetMap.get(target);
  if (!depsMap) targetMap.set(target, (depsMap = new Map()));
  let dep = depsMap.get(key);
  if (!dep) depsMap.set(key, (dep = new Set()));
  dep.add(activeEffect);
}

function trigger(target: object, key: string | symbol) {
  const dep = targetMap.get(target)?.get(key);
  if (!dep) return;
  // Clone Set to avoid infinite loops if an effect re-adds itself
  new Set(dep).forEach((effect) => effect());
}

function reactive<T extends object>(target: T): T {
  return new Proxy(target, {
    get(obj, key, receiver) {
      track(obj, key);
      const res = Reflect.get(obj, key, receiver);
      // Deep reactivity lazily wraps nested objects on access!
      return typeof res === 'object' && res !== null ? reactive(res) : res;
    },
    set(obj, key, value, receiver) {
      const oldVal = Reflect.get(obj, key, receiver);
      const result = Reflect.set(obj, key, value, receiver);
      if (!Object.is(oldVal, value)) trigger(obj, key);
      return result;
    },
  });
}
```
Notice the **lazy deep reactivity** in `get`: unlike Vue 2 (which recursively walked every nested property upfront with `Object.defineProperty`), Vue 3 only wraps nested objects in a `Proxy` *when they are actually accessed*.

---

### 4.3 `computed`, `watch`, and `watchEffect` (Plus `onWatcherCleanup`)

| Primitive | Lazy or Eager? | Dependency Tracking | Best Use Case |
| --- | --- | --- | --- |
| **`computed(() => ...)`** | **Lazy** (only evaluates when read) & **Cached** | Automatic (tracks every reactive read inside getter) | Pure derived values (`fullName`, `filteredItems`, `totalPrice`). Never mutate state or call APIs inside! |
| **`watch(source, cb, opts)`** | **Lazy** by default (`immediate: true` makes it eager) | **Explicit** (`source` ref, getter `() => x.y`, or array) | Side effects when a *specific* value changes; gives you `(newVal, oldVal)`. |
| **`watchEffect(cb)`** | **Eager** (runs immediately on setup) | **Automatic** (tracks everything read synchronously before first `await`) | Side effects that depend on multiple reactive values (e.g., syncing canvas, logging, auto-saving). |

> **Critical `watchEffect` Trap:** Dependencies are only tracked **synchronously** before the first `await`. Anything read *after* an `await` inside `watchEffect` will **not** be tracked! Always read your reactive sources at the top of `watchEffect` before `await`.

---

### 4.4 Component Communication: Props, Emits, `v-model`, Slots & `provide`/`inject`

Vue 3.4+ introduced `defineModel()`, which eliminates the verbose `modelValue` prop + `update:modelValue` emit boilerplate.

```vue
<!-- CurrencyInput.vue -->
<script setup lang="ts">
const props = withDefaults(
  defineProps<{
    label: string;
    currency?: 'USD' | 'EUR';
  }>(),
  { currency: 'USD' }
);

// Two-way binding with parent via v-model="amount"
const model = defineModel<number>({ required: true });

const emit = defineEmits<{
  (e: 'cleared'): void;
}>();

function clear() {
  model.value = 0;
  emit('cleared');
}
</script>

<template>
  <label class="field">
    <span>{{ props.label }} ({{ props.currency }})</span>
    <input type="number" v-model.number="model" />
    <button type="button" @click="clear">Reset</button>
    <!-- Named & Scoped Slot -->
    <slot name="hint" :current="model" />
  </label>
</template>
```

For deep component trees (e.g., passing a `ThemeContext` or `FormValidationContext` 5 levels down without prop drilling), use typed `provide` / `inject` with `InjectionKey<T>`:

```ts
// keys.ts
import type { InjectionKey, Ref } from 'vue';
export const TenantKey: InjectionKey<Ref<string>> = Symbol('TenantId');
```
```ts
// Parent: provide(TenantKey, tenantId);
// Deep Child: const tenantId = inject(TenantKey); // Type is Ref<string> | undefined
```

---

### 4.5 Pinia State Management (Setup Stores vs. Option Stores)

**Pinia** replaced Vuex in Vue 3. It has no `mutations` (no `commit('SET_USER')` boilerplate), full TypeScript inference, modular stores, and DevTools time-travel support.

**Setup Store** syntax mirrors `<script setup>`: `ref()` -> state, `computed()` -> getters, `function` -> actions.

```ts
// stores/useCartStore.ts
import { defineStore } from 'pinia';
import { ref, computed } from 'vue';

export interface CartItem {
  sku: string;
  title: string;
  unitPrice: number;
  qty: number;
}

export const useCartStore = defineStore('cart', () => {
  // State
  const items = ref<CartItem[]>([]);
  const isCheckingOut = ref(false);

  // Getters
  const totalCount = computed(() => items.value.reduce((sum, i) => sum + i.qty, 0));
  const subtotal = computed(() =>
    items.value.reduce((sum, i) => sum + i.unitPrice * i.qty, 0)
  );

  // Actions
  function addItem(product: Omit<CartItem, 'qty'>) {
    const existing = items.value.find((i) => i.sku === product.sku);
    if (existing) {
      existing.qty += 1;
    } else {
      items.value.push({ ...product, qty: 1 });
    }
  }

  function removeItem(sku: string) {
    items.value = items.value.filter((i) => i.sku !== sku);
  }

  async function checkout() {
    isCheckingOut.value = true;
    try {
      const res = await fetch('/api/orders', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ items: items.value }),
      });
      if (!res.ok) throw new Error('Checkout failed');
      items.value = [];
    } finally {
      isCheckingOut.value = false;
    }
  }

  return { items, isCheckingOut, totalCount, subtotal, addItem, removeItem, checkout };
});
```

> **Pinia Destructuring Trap:** Never do `const { totalCount, items } = useCartStore()`—that breaks reactivity! Use `storeToRefs(cartStore)` for state/getters, and destructure actions directly:
> ```ts
> const cart = useCartStore();
> const { items, totalCount } = storeToRefs(cart);
> const { addItem } = cart;
> ```

---

### 4.6 Vue Router 4 (Guards, Lazy Loading, Nested Routes, Meta)

```ts
// router/index.ts
import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';
import { useAuthStore } from '@/stores/useAuthStore';

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'), // Route-level code splitting
    meta: { public: true },
  },
  {
    path: '/orders',
    component: () => import('@/layouts/OpsLayout.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        name: 'orders-list',
        component: () => import('@/views/OrdersListView.vue'),
      },
      {
        path: ':orderId',
        name: 'order-detail',
        component: () => import('@/views/OrderDetailView.vue'),
        props: true, // Passes :orderId as a component prop!
        meta: { requiredRole: 'OPS_ADMIN' },
      },
    ],
  },
];

export const router = createRouter({
  history: createWebHistory(),
  routes,
});

router.beforeEach((to) => {
  const auth = useAuthStore(); // Safe to call inside navigation guards after Pinia is installed
  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } };
  }
  if (to.meta.requiredRole && !auth.hasRole(String(to.meta.requiredRole))) {
    return { name: 'orders-list' };
  }
});
```

---

### 4.7 Nuxt 3 SSR, Hybrid Rendering & Compiler Internals (`patchFlags`)

#### Why Vue 3's Compiler Makes Its Virtual DOM Faster Than Naive VDOMs
In a traditional Virtual DOM, re-rendering a component with 50 static `<div>`s and 1 dynamic `<span>{{ count }}</span>` still diffs all 51 nodes. Vue 3's template compiler performs **static analysis at build time**:
1. **Static Hoisting:** Static elements (`<header><h1>Dashboard</h1></header>`) are hoisted outside `render()` and created once, then reused by reference.
2. **Patch Flags (`patchFlag`):** Dynamic nodes are tagged with a bitmask—for example, `1 /* TEXT */` or `2 /* CLASS */`. During updates, Vue's runtime skips diffing attributes, styles, and children when only `TEXT` can change.
3. **Block Tree:** Dynamic nodes are flattened into a `dynamicChildren` array on the root block, turning tree traversal from $O(\text{total DOM nodes})$ into $O(\text{dynamic nodes})$.

#### Nuxt 3 SSR & Nitro Engine
**Nuxt 3** is Vue's full-stack framework (analogous to Next.js for React):
- **File-based routing:** `pages/orders/[id].vue` automatically generates `/orders/:id`.
- **Universal data fetching (`useFetch` / `useAsyncData`):** Runs on the server during SSR, serializes the JSON payload into the HTML (`__NUXT_DATA__`), and **hydrates** on the client without double-fetching the API.
- **Hybrid Rendering (`routeRules`):** Serve `/marketing/**` as static pre-rendered HTML, `/blog/**` with ISR (`swr: 3600`), and `/admin/**` as client-side SPA (`ssr: false`)—all in one Nuxt app powered by the **Nitro** server engine.

---

## 5. Ember.js Complete Guide (Octane, Glimmer VM, Services & Ember Data)

### 5.1 Ember Octane Philosophy & Convention Over Configuration

Older Ember (2.x / 3.0) used `EmberObject.extend()`, `this.get('prop')` / `this.set('prop', val)`, and two-way bindings that felt unfamiliar to standard JavaScript developers. **Ember Octane** (introduced in Ember 3.15+ and standard in Ember 4.x / 5.x) modernized the entire programming model:

- **Native ES Classes (`class MyComponent extends Component`):** No `EmberObject.extend()`. Standard `constructor`, `get`ters, and arrow-function methods.
- **Angle-Bracket Invocation (`<OrderCard @order={{this.order}} />`):** Clear visual distinction between HTML tags (`<div>`), components (`<OrderCard />`), `@arguments` (passed in from parent, immutable), and HTML attributes (`class="..."`, `data-test-id`).
- **One-Way Data Flow ("Data Down, Actions Up"):** Components never mutate `@args` directly; they invoke callback actions passed by the parent (`@onSave={{this.saveOrder}}`).
- **Tracked Properties (`@tracked`):** Replaces `Ember.computed('a', 'b', fn)` dependency key strings completely.

#### Standard Ember Directory Layout
```
my-ember-app/
├── app/
│   ├── components/       # Glimmer UI components (.gjs/.gts or .js + .hbs)
│   ├── controllers/      # Route-level UI state (query params, ephemeral state)
│   ├── models/           # Ember Data Model definitions (@attr, @belongsTo, @hasMany)
│   ├── routes/           # Route handlers (beforeModel, model, afterModel)
│   ├── services/         # Singleton application services (@service)
│   ├── adapters/         # HTTP transport layer for Ember Data (JSONAPIAdapter, RESTAdapter)
│   ├── serializers/      # Payload normalization (JSONAPISerializer, RESTSerializer)
│   ├── modifiers/        # Reusable DOM lifecycle hooks ({{autofocus}}, {{on-click-outside}})
│   ├── router.js         # Central URL -> Route mapping
│   └── app.js            # Application boot & Resolver
└── tests/
    ├── unit/             # Services, models, utils
    ├── integration/      # Component rendering tests (render + click/fillIn)
    └── acceptance/       # Full app navigation tests (visit('/orders'))
```

---

### 5.2 `@tracked` Auto-Tracking & Glimmer VM Internals

Ember's **Glimmer VM** is fundamentally different from React's or Vue 3's Virtual DOM:
- React/Vue build a tree of JavaScript VNode objects in memory on re-render and diff them.
- **Glimmer VM** compiles Handlebars/GJS templates into **linear bytecode** split into two programs:
  1. **Append Program:** Runs once when a component mounts to create DOM nodes and attach dynamic **Update Opcodes** directly to those DOM locations.
  2. **Update Program:** On subsequent changes, Glimmer does **not** re-run the append program or build a full VDOM tree—it walks only the dynamic update opcodes and checks a **Revision Counter (Tag)**.

#### How `@tracked` Revision-Tag Auto-Tracking Works
Every `@tracked` property in Ember is backed by an integer **Tag** (a version counter) tied to a global monotonic `REVISION` clock:

```
Global REVISION = 100

1. Initial Render (Tracking Frame opens):
   - Template reads `this.fullName` (a native JS getter)
   - `get fullName()` reads `this.firstName` (Tag #1, rev=10) and `this.lastName` (Tag #2, rev=12)
   - Glimmer combines their tags into a Composite Tag: max(10, 12) = 12.
   - Glimmer stores "lastRenderedRevision = 12" for the {{this.fullName}} DOM text node.

2. Later, user types into firstName:
   - `this.firstName = 'Grace'`
   - Setter increments Global REVISION -> 101, sets Tag #1 rev = 101, schedules revalidation.

3. Glimmer Update Pass:
   - Checks {{this.fullName}}'s Composite Tag: max(101, 12) = 101.
   - Is 101 > lastRenderedRevision (12)? YES!
   - Re-evaluates `this.fullName`, updates that single DOM TextNode, sets lastRenderedRevision = 101.
   - Every other DOM node whose tag revision <= lastRenderedRevision is skipped in O(1) integer comparison!
```

**Why this matters:**
- You never list dependency arrays (no React `[firstName, lastName]`, no Vue `watch` sources for derived getters).
- Conditional branches work naturally: if `if (this.showDetails) return this.expensiveField;` only reads `expensiveField` when `showDetails` is `true`, `expensiveField` is only subscribed when `showDetails` is `true`.
- **Gotcha:** `@tracked` only tracks **reassignment** (`this.items = [...this.items, newItem]`). Mutating an array in-place (`this.items.push(newItem)`) or mutating a nested plain object (`this.user.name = 'X'`) does **not** trigger the `@tracked` setter! (For tracked collections, use `tracked-built-ins` like `TrackedArray` / `TrackedObject`, or reassign immutably.)

---

### 5.3 Glimmer Components, `<template>` (`.gjs`/`.gts`), Actions & Modifiers

Modern Ember 5+ uses **First-Class Component Templates (`.gjs` / `.gts`)** where JavaScript/TypeScript and `<template>` live in the same file with strict lexical scoping (no global component/helper lookup magic—everything is explicitly `import`ed).

```gts
// app/components/stock-badge.gts
import Component from '@glimmer/component';
import { tracked } from '@glimmer/tracking';
import { on } from '@ember/modifier';
import { action } from '@ember/object';
import { service } from '@ember/service';
import type InventoryService from 'my-app/services/inventory';

export interface StockBadgeSignature {
  Args: {
    sku: string;
    threshold?: number;
    onRestockRequested?: (sku: string) => void;
  };
  Element: HTMLDivElement; // ...attributes splattributes target
}

export default class StockBadge extends Component<StockBadgeSignature> {
  @service declare inventory: InventoryService;
  @tracked isRequesting = false;

  get stockCount(): number {
    return this.inventory.getStockForSku(this.args.sku);
  }

  get isLowStock(): boolean {
    const min = this.args.threshold ?? 10;
    return this.stockCount < min;
  }

  @action
  async requestRestock() {
    this.isRequesting = true;
    try {
      await this.args.onRestockRequested?.(this.args.sku);
    } finally {
      this.isRequesting = false;
    }
  }

  <template>
    {{!-- ...attributes forwards caller's class, data-test-*, aria-* to this root div --}}
    <div class="stock-badge {{if this.isLowStock 'stock-badge--low'}}" ...attributes>
      <span>SKU {{@sku}}: {{this.stockCount}} units</span>
      {{#if this.isLowStock}}
        <button
          type="button"
          disabled={{this.isRequesting}}
          {{on "click" this.requestRestock}}
        >
          {{if this.isRequesting "Requesting..." "Request Restock"}}
        </button>
      {{/if}}
    </div>
  </template>
}
```

#### Custom Element Modifiers (`ember-modifier`)
Modifiers are Ember's clean replacement for `didInsertElement` / `willDestroyElement` lifecycle hooks. They attach directly to any DOM element (`<input {{autofocus}} />`) and automatically clean up when the element leaves the DOM:

```ts
// app/modifiers/autofocus.ts
import { modifier } from 'ember-modifier';

export default modifier(function autofocus(element: HTMLElement) {
  element.focus();
  // Optional cleanup function runs automatically on element teardown
  return () => {
    // e.g. remove window listeners or ResizeObserver.disconnect()
  };
});
```

---

### 5.4 Services & Dependency Injection (`@service`)

An Ember **Service** is a long-lived singleton (created lazily on first injection, destroyed only when the `ApplicationInstance` shuts down). Unlike Components (which mount and unmount as the user navigates), Services hold cross-cutting state: authentication session, shopping cart, WebSocket connection, feature flags, or notification toasts.

```ts
// app/services/toast-notifications.ts
import Service from '@ember/service';
import { tracked } from '@glimmer/tracking';
import { TrackedArray } from 'tracked-built-ins';

export interface ToastMessage {
  id: string;
  level: 'info' | 'success' | 'error';
  text: string;
}

export default class ToastNotificationsService extends Service {
  toasts = new TrackedArray<ToastMessage>([]);
  private timers = new Set<ReturnType<typeof setTimeout>>();

  push(text: string, level: ToastMessage['level'] = 'info', durationMs = 4000) {
    const id = crypto.randomUUID();
    this.toasts.push({ id, level, text });

    const timer = setTimeout(() => {
      this.dismiss(id);
      this.timers.delete(timer);
    }, durationMs);
    this.timers.add(timer);
  }

  dismiss(id: string) {
    const idx = this.toasts.findIndex((t) => t.id === id);
    if (idx !== -1) this.toasts.splice(idx, 1);
  }

  willDestroy() {
    super.willDestroy();
    // Crucial: prevent leaked timers in QUnit integration/acceptance tests!
    this.timers.forEach((t) => clearTimeout(t));
    this.timers.clear();
  }
}
```
Any component or route injects it via `@service declare toastNotifications: ToastNotificationsService;` (or `@service('toast-notifications') declare toasts: ToastNotificationsService;`).

---

### 5.5 Ember Data: `Store`, `Model`, Adapters, Serializers & `@ember-data/request`

**Ember Data** (`ember-data` / WarpDrive) is a normalized client-side data layer—the closest frontend equivalent to **Hibernate / Spring Data JPA**:

1. **Identity Map (`Store`):** Every fetched record is cached by `(type, id)` in `store`. If 5 components ask for `order #42`, they all point to the *exact same* reactive `Model` instance. Updating `order.status = 'SHIPPED'` updates all 5 components simultaneously.
2. **Relationships (`@belongsTo`, `@hasMany`):** Normalized graph links between models (e.g., `Order` hasMany `OrderLine`, `OrderLine` belongsTo `Product`).
3. **Adapter:** Knows *where* and *how* to fetch over HTTP (base URL, auth headers, URL conventions).
4. **Serializer:** Translates your backend's JSON format (REST, camelCase, snake_case, or JSON:API) into Ember Data's normalized cache format.

```ts
// app/models/order.ts
import Model, { attr, hasMany, type AsyncHasMany } from '@ember-data/model';
import type OrderLineModel from './order-line';

export default class OrderModel extends Model {
  @attr('string') declare orderNumber: string;
  @attr('string') declare status: 'PENDING' | 'PACKED' | 'SHIPPED';
  @attr('number') declare totalCents: number;
  @attr('date') declare createdAt: Date;

  @hasMany('order-line', { async: false, inverse: 'order' })
  declare lines: AsyncHasMany<OrderLineModel>;

  get formattedTotal(): string {
    return `$${(this.totalCents / 100).toFixed(2)}`;
  }
}
```

```ts
// app/adapters/application.ts
import RESTAdapter from '@ember-data/adapter/rest';
import { service } from '@ember/service';
import type AuthService from 'my-app/services/auth';

export default class ApplicationAdapter extends RESTAdapter {
  @service declare auth: AuthService;

  namespace = 'api/v1';

  get headers(): Record<string, string> {
    return this.auth.token
      ? { Authorization: `Bearer ${this.auth.token}` }
      : {};
  }
}
```

> **Modern Ember 5+ Note (`@ember-data/request`):** Newer Ember Data versions modularized into `@ember-data/request` (a composable `fetch` handler chain like middleware) + `@ember-data/json-api` / `@ember-data/model`, reducing bundle size and allowing non-JSON:API REST/GraphQL endpoints without heavy Adapter subclasses.

---

### 5.6 Ember Router, Nested Routes, `model()` Hooks & Loading/Error Substates

In Ember, **the URL drives the application**. When a user navigates to `/orders/42`, Ember runs a deterministic lifecycle pipeline on each matched route:

```mermaid
 flowchart LR
    URL["URL: /orders/42"]:::primary
    BM["1. beforeModel(transition)<br/>Auth check -> router.transitionTo('login') if unauthenticated"]:::accent
    M["2. model(params)<br/>Async data fetch (Router PAUSES until Promise resolves)"]:::primary
    Load["While pending -> orders/loading.gts"]:::warn
    Err["If rejected -> orders/error.gts"]:::danger
    AM["3. afterModel(model)<br/>Post-fetch redirects (e.g. if order.isArchived)"]:::accent
    SC["4. setupController(ctrl, model)<br/>Attaches resolved model as this.model"]:::success

    URL --> BM --> M
    M -->|pending| Load
    M -->|rejected| Err
    M -->|resolved| AM --> SC

    classDef primary fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef accent fill:#312e81,stroke:#818cf8,stroke-width:2px,color:#e0e7ff
    classDef success fill:#064e3b,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef warn fill:#78350f,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef danger fill:#7f1d1d,stroke:#ef4444,stroke-width:2px,color:#fef2f2
```

```ts
// app/router.ts
import EmberRouter from '@ember/routing/router';
import config from 'my-app/config/environment';

export default class Router extends EmberRouter {
  location = config.locationType;
  rootURL = config.rootURL;
}

Router.map(function () {
  this.route('login');
  this.route('orders', function () {
    this.route('detail', { path: '/:order_id' });
  });
});
```

```ts
// app/routes/orders/detail.ts
import Route from '@ember/routing/route';
import { service } from '@ember/service';
import type Store from '@ember-data/store';
import type RouterService from '@ember/routing/router-service';
import type AuthService from 'my-app/services/auth';
import type Transition from '@ember/routing/transition';

export default class OrdersDetailRoute extends Route {
  @service declare store: Store;
  @service declare auth: AuthService;
  @service declare router: RouterService;

  beforeModel(transition: Transition) {
    if (!this.auth.isAuthenticated) {
      this.auth.attemptedTransition = transition;
      this.router.transitionTo('login');
    }
  }

  async model(params: { order_id: string }) {
    // Uses Ember Data Identity Map; returns cached record or fetches GET /api/v1/orders/:id
    return this.store.findRecord('order', params.order_id, { include: 'lines' });
  }
}
```

---

### 5.7 Ember CLI, Embroider Build Pipeline & QUnit Testing

- **Ember CLI:** `ember new`, `ember generate component stock-badge -gc`, `ember serve`, `ember test --server`.
- **Embroider:** Ember's modern build system that compiles Ember apps into standard **Vite / Webpack** compatible JavaScript, enabling true tree-shaking, route-level code splitting, and `<template>` (`.gjs`/`.gts`) compilation.
- **QUnit + `@ember/test-helpers`:** Built-in test waiter system automatically pauses `await click('button')` or `await visit('/orders')` until all pending Ember Data requests, animations, and settled runloop tasks finish—eliminating flaky `sleep(500)` calls in tests!

```ts
// tests/integration/components/stock-badge-test.ts
import { module, test } from 'qunit';
import { setupRenderingTest } from 'my-app/tests/helpers';
import { render, click } from '@ember/test-helpers';
import { hbs } from 'ember-cli-htmlbars';

module('Integration | Component | stock-badge', function (hooks) {
  setupRenderingTest(hooks);

  test('shows restock button only when stock is below threshold', async function (assert) {
    let requestedSku: string | null = null;
    this.set('handleRestock', (sku: string) => {
      requestedSku = sku;
    });

    const inventory = this.owner.lookup('service:inventory');
    inventory.setStock('SKU-100', 4);

    await render(hbs`
      <StockBadge @sku="SKU-100" @threshold={{10}} @onRestockRequested={{this.handleRestock}} />
    `);

    assert.dom('.stock-badge').hasClass('stock-badge--low');
    assert.dom('button').hasText('Request Restock');

    await click('button');
    assert.strictEqual(requestedSku, 'SKU-100');
  });
});
```

---

## 6. Real-Time Project: Enterprise Inventory & Order Fulfillment Console

Let's build a cohesive, production-structured **Order Fulfillment & Inventory Console** showing:
1. **Vue 3 + Pinia + Vue Router** implementation (API client, Pinia store with optimistic fulfillment & rollback, search/filter composable, and Order Detail view).
2. **Ember Octane + `@tracked` + `@service`** equivalent for the core fulfillment workflow so you can compare both architectures side by side.

### 6.1 Vue 3 Implementation (`src/`)

#### A. Pinia Fulfillment Store with Optimistic Update & Rollback (`src/stores/useFulfillmentStore.ts`)
```ts
import { defineStore } from 'pinia';
import { ref, computed } from 'vue';

export type OrderStatus = 'PENDING' | 'PICKING' | 'SHIPPED' | 'CANCELLED';

export interface FulfillmentOrder {
  id: string;
  customerName: string;
  status: OrderStatus;
  itemCount: number;
  totalUsd: number;
  updatedAt: string;
}

export const useFulfillmentStore = defineStore('fulfillment', () => {
  const orders = ref<FulfillmentOrder[]>([]);
  const statusFilter = ref<OrderStatus | 'ALL'>('ALL');
  const searchQuery = ref('');
  const isLoading = ref(false);
  const errorMessage = ref<string | null>(null);

  const filteredOrders = computed(() => {
    const q = searchQuery.value.trim().toLowerCase();
    return orders.value.filter((order) => {
      const matchesStatus = statusFilter.value === 'ALL' || order.status === statusFilter.value;
      const matchesQuery =
        !q ||
        order.id.toLowerCase().includes(q) ||
        order.customerName.toLowerCase().includes(q);
      return matchesStatus && matchesQuery;
    });
  });

  const pendingCount = computed(
    () => orders.value.filter((o) => o.status === 'PENDING').length
  );

  async function fetchOrders(signal?: AbortSignal) {
    isLoading.value = true;
    errorMessage.value = null;
    try {
      const res = await fetch('/api/v1/fulfillment/orders', { signal });
      if (!res.ok) throw new Error(`Failed to load orders (${res.status})`);
      orders.value = (await res.json()) as FulfillmentOrder[];
    } catch (err: unknown) {
      if ((err as Error).name !== 'AbortError') {
        errorMessage.value = err instanceof Error ? err.message : 'Unknown error';
      }
    } finally {
      isLoading.value = false;
    }
  }

  async function advanceOrderStatus(orderId: string, nextStatus: OrderStatus) {
    const target = orders.value.find((o) => o.id === orderId);
    if (!target) return;

    const previousStatus = target.status;
    // Optimistic update
    target.status = nextStatus;

    try {
      const res = await fetch(`/api/v1/fulfillment/orders/${encodeURIComponent(orderId)}/status`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: nextStatus }),
      });
      if (!res.ok) throw new Error(`Server rejected status change (${res.status})`);
    } catch (err) {
      // Rollback on failure
      target.status = previousStatus;
      errorMessage.value = err instanceof Error ? err.message : 'Failed to update status';
    }
  }

  return {
    orders,
    statusFilter,
    searchQuery,
    isLoading,
    errorMessage,
    filteredOrders,
    pendingCount,
    fetchOrders,
    advanceOrderStatus,
  };
});
```

#### B. Vue 3 Dashboard View (`src/views/FulfillmentDashboardView.vue`)
```vue
<script setup lang="ts">
import { onMounted, onUnmounted } from 'vue';
import { storeToRefs } from 'pinia';
import { useFulfillmentStore, type OrderStatus } from '@/stores/useFulfillmentStore';

const store = useFulfillmentStore();
const { filteredOrders, statusFilter, searchQuery, isLoading, errorMessage, pendingCount } =
  storeToRefs(store);

const controller = new AbortController();

onMounted(() => {
  store.fetchOrders(controller.signal);
});

onUnmounted(() => {
  controller.abort();
});

const statusOptions: Array<OrderStatus | 'ALL'> = ['ALL', 'PENDING', 'PICKING', 'SHIPPED'];
</script>

<template>
  <section class="console">
    <header class="console__header">
      <h1>Order Fulfillment Console</h1>
      <span class="badge">{{ pendingCount }} Pending</span>
    </header>

    <div class="console__filters">
      <input
        v-model="searchQuery"
        type="search"
        placeholder="Search by Order ID or Customer..."
        aria-label="Search orders"
      />
      <select v-model="statusFilter" aria-label="Filter by status">
        <option v-for="status in statusOptions" :key="status" :value="status">
          {{ status }}
        </option>
      </select>
    </div>

    <p v-if="errorMessage" role="alert" class="error">{{ errorMessage }}</p>
    <p v-else-if="isLoading">Loading fulfillment queue...</p>

    <table v-else class="orders-table">
      <thead>
        <tr>
          <th>Order ID</th>
          <th>Customer</th>
          <th>Items</th>
          <th>Total</th>
          <th>Status</th>
          <th>Action</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="order in filteredOrders" :key="order.id">
          <td>
            <RouterLink :to="{ name: 'order-detail', params: { orderId: order.id } }">
              {{ order.id }}
            </RouterLink>
          </td>
          <td>{{ order.customerName }}</td>
          <td>{{ order.itemCount }}</td>
          <td>${{ order.totalUsd.toFixed(2) }}</td>
          <td>{{ order.status }}</td>
          <td>
            <button
              v-if="order.status === 'PENDING'"
              type="button"
              @click="store.advanceOrderStatus(order.id, 'PICKING')"
            >
              Start Picking
            </button>
            <button
              v-else-if="order.status === 'PICKING'"
              type="button"
              @click="store.advanceOrderStatus(order.id, 'SHIPPED')"
            >
              Mark Shipped
            </button>
          </td>
        </tr>
      </tbody>
    </table>
  </section>
</template>
```

### 6.2 Ember Octane Equivalent (`app/services/fulfillment.ts` + `app/components/fulfillment-console.gts`)

```ts
// app/services/fulfillment.ts
import Service from '@ember/service';
import { tracked } from '@glimmer/tracking';
import { TrackedArray } from 'tracked-built-ins';

export type OrderStatus = 'PENDING' | 'PICKING' | 'SHIPPED';

export interface FulfillmentOrder {
  id: string;
  customerName: string;
  status: OrderStatus;
  totalUsd: number;
}

export default class FulfillmentService extends Service {
  orders = new TrackedArray<FulfillmentOrder>([]);
  @tracked errorMessage: string | null = null;

  async loadOrders() {
    this.errorMessage = null;
    const res = await fetch('/api/v1/fulfillment/orders');
    if (!res.ok) {
      this.errorMessage = `HTTP ${res.status}`;
      return;
    }
    const payload = (await res.json()) as FulfillmentOrder[];
    this.orders.splice(0, this.orders.length, ...payload);
  }

  async advanceStatus(order: FulfillmentOrder, nextStatus: OrderStatus) {
    const prev = order.status;
    // Note: if order is a plain object, replace the element in TrackedArray so Glimmer tracks it
    const idx = this.orders.indexOf(order);
    if (idx === -1) return;

    this.orders[idx] = { ...order, status: nextStatus };
    try {
      const res = await fetch(`/api/v1/fulfillment/orders/${encodeURIComponent(order.id)}/status`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: nextStatus }),
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
    } catch (err) {
      this.orders[idx] = { ...order, status: prev };
      this.errorMessage = err instanceof Error ? err.message : 'Update failed';
    }
  }
}
```

---

## 7. 34 Basic-to-Advanced Interview Scenarios (Vue.js 3 & Ember.js)

### Part A: Vue.js 3 Scenarios (Scenarios 1–17)

#### Scenario 1 (Basic — Vue): Destructuring a `reactive()` Object Breaks UI Updates
- **Symptom:** A developer writes `const state = reactive({ count: 0 }); const { count } = state;`. Clicking a button that runs `count++` does not update the template.
- **Root Cause:** `reactive()` wraps the *object* in a `Proxy`. Extracting a primitive property `count` into a local variable copies the number `0` by value—detaching it completely from the `Proxy`'s `get`/`set` traps.
- **Fix:** Use `ref(0)` directly, or convert properties with `toRefs(state)` so each destructured property remains a `Ref` linked to the original `Proxy`.
```ts
// BAD: loses reactivity
const state = reactive({ count: 0 });
let { count } = state;

// GOOD: stays reactive
const state = reactive({ count: 0 });
const { count } = toRefs(state);
count.value++;
```

#### Scenario 2 (Basic — Vue): Reassigning a `reactive()` Variable Loses Reactivity
- **Symptom:** `let user = reactive({ name: 'Alice' });` followed by `user = reactive({ name: 'Bob' })` after a `fetch()`. The template still shows `Alice`.
- **Root Cause:** Templates bind to the *original* `Proxy` reference captured during `setup()`. Reassigning the local `let user` variable points the variable to a brand-new `Proxy`, while the template still watches the old one.
- **Fix:** Use `const user = ref<User | null>(null)` and reassign `user.value = fetchedUser`, or use `Object.assign(user, fetchedUser)` on a `reactive` object.

#### Scenario 3 (Basic — Vue): Missing `:key` or Using Array Index as `:key` in `v-for`
- **Symptom:** Deleting the first row in a `v-for` list of `<OrderRow>` components with local checkbox state causes the *wrong* row to remain checked.
- **Root Cause:** By default (or with `:key="index"`), Vue uses an **"in-place patch"** strategy: it reuses component instances at index `0`, `1`, `2` and only updates props. Local component state (like `isChecked`) stays attached to index `0` instead of moving with the item.
- **Fix:** Always bind `:key="item.id"` using a unique, stable database/domain identifier.

#### Scenario 4 (Basic — Vue): Mutating a Prop Directly Inside a Child Component
- **Symptom:** A child component executes `props.order.status = 'SHIPPED'` or `props.title = 'New'`, triggering a Vue runtime warning (`Attempting to mutate prop`) or subtle parent-child state desync.
- **Root Cause:** Props follow **one-way data flow** (parent -> child). Mutating primitive props fails; mutating nested objects inside props silently mutates parent state without emitting an event, making bugs impossible to trace.
- **Fix:** Use `defineModel()` (Vue 3.4+) or emit an explicit event `emit('update:status', 'SHIPPED')` so the parent owns the mutation.

#### Scenario 5 (Basic — Vue): `v-if` vs. `v-show` Performance Tradeoff
- **Symptom:** Toggling a heavy `<AnalyticsChart />` modal repeatedly causes a 300ms UI freeze on every open.
- **Root Cause:** `v-if` **destroys and recreates** the component and its DOM subtree (re-running `onMounted`, re-fetching data, re-initializing Canvas/SVG) on every toggle.
- **Fix:** Use `v-show` for elements that toggle frequently (toggles CSS `display: none`, keeping the component mounted), and `v-if` for rare/conditional blocks or permission-gated UI that shouldn't mount at all when hidden.

#### Scenario 6 (Intermediate — Vue): `watchEffect` Stops Reacting After an `await`
- **Symptom:** Inside `watchEffect(async () => { const user = await fetchUser(); console.log(selectedTab.value); })`, changing `selectedTab.value` never re-runs the effect.
- **Root Cause:** Vue's synchronous `activeEffect` tracking stack only captures reactive reads *before* the function yields at the first `await`. Once `await` suspends execution, `activeEffect` is popped off the stack.
- **Fix:** Read all reactive dependencies *synchronously* before any `await`, or use `watch([userId, selectedTab], async ([id, tab]) => { ... })`.

#### Scenario 7 (Intermediate — Vue): Race Condition in `watch` Search Input
- **Symptom:** User types `"vue"` then quickly `"vuejs"`. The `"vue"` API response arrives *after* `"vuejs"` and overwrites the screen with stale results.
- **Root Cause:** Concurrent async `fetch()` calls resolve out of order.
- **Fix:** Cancel the previous in-flight request using `AbortController` inside `onWatcherCleanup()` (Vue 3.5+) or `onCleanup`:
```ts
watch(searchQuery, (q) => {
  const controller = new AbortController();
  onWatcherCleanup(() => controller.abort());
  fetch(`/api/search?q=${encodeURIComponent(q)}`, { signal: controller.signal })
    .then((r) => r.json())
    .then((data) => (results.value = data))
    .catch((e) => { if (e.name !== 'AbortError') throw e; });
});
```

#### Scenario 8 (Intermediate — Vue): Destructuring Pinia Store Breaks Reactivity
- **Symptom:** `const { items, totalCount } = useCartStore();` renders initial values, then never updates when `addItem()` runs.
- **Root Cause:** A Pinia store is a `reactive` object under the hood. Direct destructuring detaches `ref` and `computed` properties from the store proxy.
- **Fix:** Wrap state and getters with `storeToRefs(store)`; destructure actions normally (`const { addItem } = store`).

#### Scenario 9 (Intermediate — Vue): `getActivePinia()` Error in Vue Router `beforeEach` Guard
- **Symptom:** Calling `const auth = useAuthStore()` at the top level of `router/index.ts` throws `Error: [🍍]: "getActivePinia()" was called but there was no active Pinia`.
- **Root Cause:** `router/index.ts` is imported and evaluated *before* `app.use(createPinia())` runs in `main.ts`.
- **Fix:** Call `useAuthStore()` **inside** the `router.beforeEach((to) => { const auth = useAuthStore(); ... })` callback, which only executes after the app and Pinia are installed.

#### Scenario 10 (Intermediate — Vue): Memory Leak from Global Event Listeners in `onMounted`
- **Symptom:** Navigating back and forth between `/dashboard` and `/orders` causes `window` `resize` handlers to fire 10x, slowing down the browser.
- **Root Cause:** `window.addEventListener('resize', onResize)` was registered in `onMounted` without removing it in `onUnmounted`.
- **Fix:** Always pair `onMounted` registrations (`addEventListener`, `setInterval`, `WebSocket`, `IntersectionObserver`) with `onUnmounted` cleanup (or use `onScopeDispose` inside composables).

#### Scenario 11 (Intermediate — Vue): `computed` Getter Mutating State Causes Infinite Loop
- **Symptom:** Browser tab freezes or Vue logs `Maximum recursive updates exceeded` when rendering a sorted list.
- **Root Cause:** Writing `items.value.sort(...)` inside a `computed` getter mutates the original `items` array in-place, which triggers `items`'s `Proxy` `set` trap, invalidating the `computed`, which re-runs and sorts again infinitely.
- **Fix:** Keep `computed` 100% pure: clone before sorting (`[...items.value].sort(...)` or `items.value.toSorted(...)`).

#### Scenario 12 (Intermediate — Vue): `nextTick()` Needed Before Measuring DOM Dimensions
- **Symptom:** After setting `showDrawer.value = true`, immediately calling `drawerRef.value.scrollHeight` returns `0` or throws `Cannot read properties of null`.
- **Root Cause:** Vue batches DOM updates asynchronously onto the microtask queue. Immediately after `showDrawer.value = true`, the DOM has not been patched yet.
- **Fix:** `await nextTick()` before reading layout properties (`scrollHeight`, `getBoundingClientRect()`, `.focus()`).

#### Scenario 13 (Advanced — Vue): Deep `watch` Performance Bottleneck on Large Tables
- **Symptom:** Watching a 5,000-row table with `watch(rows, cb, { deep: true })` causes noticeable input lag on every keystroke.
- **Root Cause:** `{ deep: true }` recursively traverses every object and property in the 5,000-row array to register dependencies and compare values.
- **Fix:** Use `shallowRef` for large immutable datasets (only triggers on `.value = newArray`), or watch a specific primitive/getter (`watch(() => rows.value.length, cb)`), or use Vue 3.5 `{ deep: 1 }` depth-limited watching.

#### Scenario 14 (Advanced — Vue): `shallowRef` + `triggerRef` for Third-Party Mutable Instances
- **Symptom:** Storing a Three.js `Scene` or ECharts instance inside `ref(chart)` causes proxy errors (`Illegal invocation`) or massive CPU overhead.
- **Root Cause:** Deep `Proxy` wrapping intercepts internal private slots (`#private`) or thousands of internal math properties inside third-party library objects.
- **Fix:** Store non-plain library instances in `shallowRef<Chart | null>(null)` or `markRaw(chartInstance)` so Vue never wraps their internals in a `Proxy`.

#### Scenario 15 (Advanced — Vue): Nuxt 3 Hydration Mismatch (`Hydration node mismatch`)
- **Symptom:** Nuxt 3 logs `[Vue warn]: Hydration text content mismatch` when rendering `new Date().toLocaleTimeString()` or `window.innerWidth`.
- **Root Cause:** The server renders HTML with server time/timezone (or without `window`), while the client hydrates milliseconds later with browser time/timezone. The server HTML and initial client VDOM diverge.
- **Fix:** Render deterministic/UTC values on SSR, or wrap browser-only UI in `<ClientOnly>` or populate client-specific values inside `onMounted()`.

#### Scenario 16 (Advanced — Vue): Nuxt 3 Double-Fetching on Client Navigation vs. SSR
- **Symptom:** Using raw `fetch()` inside `onMounted()` in Nuxt 3 results in blank SEO HTML and slow LCP; using raw `fetch()` at top-level `<script setup>` fetches *twice* (once on server, once on client hydration).
- **Root Cause:** Top-level `fetch()` has no payload serialization bridge between Nitro SSR and client hydration.
- **Fix:** Always use `useFetch()` or `useAsyncData()` in Nuxt 3—Nitro executes it on the server, serializes the response into `__NUXT_DATA__`, and hydrates it on the client with zero duplicate network call.

#### Scenario 17 (Advanced — Vue): Custom `v-model` Modifiers & `defineExpose` Encapsulation
- **Symptom:** A parent component tries to call `inputComponentRef.value.focus()` on a `<script setup>` child component, but gets `TypeError: focus is not a function`.
- **Root Cause:** Components using `<script setup>` are **closed by default**—internal functions and refs are private and not exposed on the component instance (`$refs`).
- **Fix:** Explicitly expose only the public imperative API in the child via `defineExpose({ focus })`.

---

### Part B: Ember.js & Cross-Framework Scenarios (Scenarios 18–34)

#### Scenario 18 (Basic — Ember): Mutating a `@tracked` Array In-Place (`push()`) Doesn't Update UI
- **Symptom:** `@tracked items = ['A', 'B'];` followed by `this.items.push('C')` inside an action does not re-render the `{{#each this.items}}` list.
- **Root Cause:** `@tracked` instruments the property's **getter and setter** on the class instance. Calling `.push()` mutates the array internally without invoking the `items = ...` setter, so the revision tag is never dirtied.
- **Fix:** Reassign immutably (`this.items = [...this.items, 'C']`) or use `TrackedArray` from `tracked-built-ins` (`items = new TrackedArray(['A', 'B'])`).

#### Scenario 19 (Basic — Ember): Mutating `@args` Inside a Glimmer Component
- **Symptom:** Executing `this.args.count += 1` throws `TypeError: Cannot assign to read only property 'count'`.
- **Root Cause:** In Ember Octane, `this.args` is frozen/read-only to enforce **Data Down, Actions Up (DDAU)**.
- **Fix:** Invoke an action callback passed from the parent: `this.args.onIncrement?.()`.

#### Scenario 20 (Basic — Ember): Missing `this.` Prefix in `.hbs` / `<template>`
- **Symptom:** Writing `{{userName}}` in an Octane template renders nothing (or fails strict-mode compilation in `.gjs`/`.gts`), even though `userName = 'Alice'` is defined on the class.
- **Root Cause:** In Octane, bare `{{foo}}` refers to a **local block param** (`as |foo|`) or an imported helper—*never* a property on `this`. Component properties require `{{this.userName}}` and passed arguments require `{{@userName}}`.
- **Fix:** Always qualify component class properties with `this.` and incoming arguments with `@`.

#### Scenario 21 (Basic — Ember): Unbound `this` Inside Event Handler (`{{on "click" this.save}}`)
- **Symptom:** Clicking a button triggers `TypeError: Cannot read properties of undefined (reading 'store')` inside `save()`.
- **Root Cause:** Passing `this.save` as a bare function reference to `{{on "click" ...}}` loses the class instance `this` binding when the DOM invokes the callback.
- **Fix:** Decorate the method with `@action` (`@action save() { ... }`) or define it as an arrow-function class field (`save = () => { ... }`).

#### Scenario 22 (Basic — Ember): `...attributes` Order Precedence in Glimmer Components
- **Symptom:** A caller passes `<PrimaryButton class="btn-danger" />`, but the component's default `class="btn-primary"` overrides or gets overwritten unexpectedly.
- **Root Cause:** Attribute order in the template controls override precedence for non-`class` attributes, while `class` attributes merge. For `type`, `disabled`, or `aria-*`, attributes written *after* `...attributes` win; attributes written *before* `...attributes` act as defaults that the caller can override.
- **Fix:** Put default attributes *before* `...attributes` (`<button type="button" ...attributes>`), and mandatory non-overridable attributes *after*.

#### Scenario 23 (Intermediate — Ember): `model()` Hook Not Re-Running When Query Params Change
- **Symptom:** Navigating from `/orders?status=PENDING` to `/orders?status=SHIPPED` updates the URL, but the route's `model(params)` hook does not re-execute.
- **Root Cause:** By default in Ember Router, query parameter changes only update the controller properties and do *not* trigger a full route `model()` refresh unless opted in.
- **Fix:** Configure `queryParams: { status: { refreshModel: true } }` on the `Route` class.

#### Scenario 24 (Intermediate — Ember): Dynamic Segment `model()` Hook Skipped on `LinkTo` with Model
- **Symptom:** Navigating via `<LinkTo @route="orders.detail" @model={{order}}>` skips `model(params)` in `OrdersDetailRoute`.
- **Root Cause:** When you pass an already-loaded `model` object (instead of an `id` string) to `<LinkTo>` or `router.transitionTo('orders.detail', order)`, Ember intentionally skips `model()` because you already supplied the model! However, refreshing the browser at `/orders/42` *does* run `model(params)`.
- **Fix:** Pass the ID (`@model={{order.id}}`) when you always want `model()` to run (e.g., to fetch extra relationships via `include: 'lines'`), or use `afterModel()` for logic that must run regardless.

#### Scenario 25 (Intermediate — Ember): `this.store.findAll()` vs. `this.store.query()` Caching Trap
- **Symptom:** Calling `this.store.findAll('order')` shows stale data briefly on second visit, whereas `this.store.query('order', { status: 'PENDING' })` always hits the network.
- **Root Cause:** `findAll('order')` returns cached records immediately from the `Store` Identity Map if any exist and refreshes in the background (`backgroundReload: true` by default). `query()` always executes a network request because the server controls filtering/pagination.
- **Fix:** Pass `{ reload: true }` to `findAll` when fresh data is mandatory before rendering, or use `query()` for filtered/paginated endpoints.

#### Scenario 26 (Intermediate — Ember): Memory Leak in Ember Service (`setInterval` / `WebSocket`) Breaking QUnit Tests
- **Symptom:** Individual tests pass, but running the full QUnit suite hangs or throws `Error: Calling set on destroyed object` / `Assertion failed: You have turned on testing mode, which disabled the run-loop's autorun`.
- **Root Cause:** An Ember Service started a `setInterval` or `WebSocket` listener and never cleaned it up when the test's `ApplicationInstance` was torn down.
- **Fix:** Implement `willDestroy()` on the Service (or use `registerDestructor(this, ...)` from `@ember/destroyable`) to clear all timers, sockets, and event listeners.

#### Scenario 27 (Intermediate — Ember): Glimmer Auto-Tracking `Assertion Failed: You attempted to update ... after it was already used in the same computation`
- **Symptom:** Reading `this.total` in a getter or template, and *during that same render pass* mutating `this.count = 5` inside another getter, throws an Ember backtracking re-render assertion.
- **Root Cause:** Glimmer enforces **one-way rendering purity**. Mutating a `@tracked` property *while* Glimmer is mid-computation invalidates tags that were already consumed in the same frame, which would cause infinite render loops.
- **Fix:** Never mutate `@tracked` state inside a `get`ter or during rendering. Perform state mutations only in event handlers (`@action`), route hooks, or async callbacks.

#### Scenario 28 (Intermediate — Ember): Custom Serializer Needed for Non-JSON:API Spring Boot Backend
- **Symptom:** Spring Boot returns `{ "id": 1, "order_number": "ORD-9", "total_cents": 4500 }`, but Ember Data expects JSON:API `{ "data": { "id": "1", "type": "order", "attributes": { ... } } }` and fails to populate `@attr`s.
- **Root Cause:** Ember Data's default `JSONAPISerializer` expects the JSON:API spec format.
- **Fix:** Extend `RESTSerializer` (or `JSONSerializer`), override `keyForAttribute(attr) { return underscore(attr); }`, and implement `normalizeResponse`—or migrate to `@ember-data/request` with a lightweight custom handler.

#### Scenario 29 (Advanced — Ember): Route `loading` and `error` Substates Not Rendering
- **Symptom:** Navigating to `/orders/42` freezes on the previous screen for 2 seconds while `model()` fetches, instead of showing a spinner.
- **Root Cause:** Ember only enters the `loading` substate if `model()` returns a Promise *and* a matching `loading` template (`app/templates/orders/loading.hbs` or `app/templates/loading.hbs`) exists. Furthermore, if you catch errors inside `model()` and return `null`, the `error` substate never triggers.
- **Fix:** Create `orders/loading.gts` and `orders/error.gts` (or `application/loading.gts`), and let `model()` reject on fatal HTTP errors so Ember transitions to the `error` substate automatically.

#### Scenario 30 (Advanced — Ember): Classic `Controller` Singleton State Leaking Across Route Visits
- **Symptom:** User searches `"keyboard"` on `/orders`, navigates to `/customers`, comes back to `/orders`, and `"keyboard"` is still in the search box!
- **Root Cause:** In Ember, **Controllers are singletons**—they are *not* destroyed when leaving a route. Any `@tracked searchQuery = ''` on `OrdersController` persists for the entire app session.
- **Fix:** Reset controller state in `Route.resetController(controller, isExiting)` when `isExiting` is `true`, or move ephemeral UI state into a Glimmer `<Component>` rendered inside the route template (which *does* destroy on route exit).

#### Scenario 31 (Advanced — Ember): Ember Concurrency (`@restartableTask` / `@dropTask`) vs. Raw `async` Actions
- **Symptom:** Double-clicking a "Submit Payment" button fires two `POST /api/payments` requests, or rapid typing in an autocomplete fires overlapping `fetch()` calls.
- **Root Cause:** Plain `async` methods have no built-in cancellation or concurrency policy when invoked multiple times or when the component unmounts.
- **Fix:** Use `ember-concurrency` tasks (`@dropTask` ignores clicks while running; `@restartableTask` cancels the previous in-flight task and automatically cancels on component `willDestroy`).

#### Scenario 32 (Advanced — Cross-Framework): Vue 3 `Proxy` + VDOM PatchFlags vs. Ember `@tracked` + Glimmer VM Bytecode
- **Question:** How do Vue 3 and Ember Octane differ in how they detect changes and update the DOM?
- **Answer:**
  - **Vue 3** uses **ES6 `Proxy`** objects (`WeakMap<target, Map<key, Set<Effect>>>`) to track property reads/writes, combined with a **compiler-optimized Virtual DOM** (`patchFlags` + static hoisting + block tree) that diffs only dynamic nodes.
  - **Ember Octane** uses **`@tracked` revision counters (Tags)** and the **Glimmer VM**, which compiles templates into linear **append** and **update** bytecode. On updates, Glimmer does not build or diff a VDOM tree—it walks dynamic update opcodes and skips any node whose composite tag revision hasn't changed ($O(1)$ integer comparison).

#### Scenario 33 (Advanced — Cross-Framework): Pinia Store vs. Ember `@service` + Ember Data
- **Question:** When migrating a team between Vue 3 and Ember, how do you map global state and server caching?
- **Answer:**
  - In **Vue 3**, **Pinia** handles client/domain stores (or Pinia for client state + **TanStack Vue Query** for server state caching, deduplication, and background refetching).
  - In **Ember**, **`@service`** handles client/application singleton state (auth, toasts, UI prefs), while **Ember Data `Store`** acts as the normalized Identity Map + ORM for server entities.

#### Scenario 34 (Advanced — Cross-Framework): Designing an Enterprise Multi-Tenant Auth & Route Guard Flow
- **Question:** A user bookmarks `/orders/99` while logged out. How do both Vue Router and Ember Router handle redirecting to `/login` and returning to `/orders/99` after login?
- **Answer:**
  - **Vue Router:** `router.beforeEach((to) => { if (to.meta.requiresAuth && !auth.isAuthenticated) return { name: 'login', query: { redirect: to.fullPath } }; })`. After login succeeds, call `router.replace(String(route.query.redirect || '/'))`.
  - **Ember Router:** In `beforeModel(transition)`, save `this.auth.attemptedTransition = transition` and call `this.router.transitionTo('login')`. After login succeeds, call `this.auth.attemptedTransition.retry()`—Ember replays the exact saved transition including dynamic segments and query params!

---

## 8. Advanced Patterns, Testing & Production Checklists (Vue 3 & Ember Octane)

### 8.1 Vue 3 Built-In Structural Components: `<Teleport>`, `<Suspense>`, `<KeepAlive>` & `v-memo`

#### A. `<Teleport to="body">`
Modals, tooltips, and toast notifications often break when rendered inside a parent with `overflow: hidden` or `z-index` stacking contexts. `<Teleport>` keeps the component's **logical parent** (props, emits, `provide`/`inject`, Pinia) intact while physically mounting its DOM nodes under `<body>` (or `#modal-root`).

```vue
<template>
  <Teleport to="body">
    <div v-if="isOpen" class="modal-backdrop" role="dialog" aria-modal="true">
      <div class="modal-panel">
        <slot />
      </div>
    </div>
  </Teleport>
</template>
```

#### B. `<KeepAlive>` & Lifecycle Hooks (`onActivated` / `onDeactivated`)
Wrapping dynamic tab components in `<KeepAlive :max="5">` caches component instances in memory instead of destroying them on tab switch.
- `onMounted` runs **only once** when first created.
- `onActivated` runs **every time** the cached tab becomes visible again (ideal for refreshing stale timestamps or resuming WebSocket subscriptions).
- `onDeactivated` runs when switching away (ideal for pausing polling timers).

#### C. `v-memo` for High-Frequency 1,000+ Row Lists
When rendering a 1,000-row table where only `selectedOrderId` changes on click, `v-memo="[item.id === selectedOrderId, item.status]"` tells Vue to skip VDOM diffing for the other 998 rows completely unless one of the memoized expressions changes.

#### D. `effectScope()` for Library & Plugin Authors
When creating reactive `computed`/`watch` effects outside a `.vue` component (e.g., in a shared singleton or custom plugin), wrap them in `effectScope()` so calling `scope.stop()` disposes all nested watchers and computeds in one call, preventing memory leaks.

---

### 8.2 Vue 3 Testing: Vitest + `@vue/test-utils` + Pinia

```ts
// tests/FulfillmentDashboardView.spec.ts
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import { createTestingPinia } from '@pinia/testing';
import FulfillmentDashboardView from '@/views/FulfillmentDashboardView.vue';
import { useFulfillmentStore } from '@/stores/useFulfillmentStore';

describe('FulfillmentDashboardView', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('filters orders by search query and advances status optimistically', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue({
      ok: true,
      json: async () => [
        { id: 'ORD-101', customerName: 'Acme Corp', status: 'PENDING', itemCount: 3, totalUsd: 450, updatedAt: '' },
        { id: 'ORD-102', customerName: 'Globex', status: 'SHIPPED', itemCount: 1, totalUsd: 99, updatedAt: '' },
      ],
    } as Response);

    const wrapper = mount(FulfillmentDashboardView, {
      global: {
        plugins: [
          createTestingPinia({
            createSpy: vi.fn,
            stubActions: false, // Run real store actions against mocked fetch
          }),
        ],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    });

    await flushPromises();

    expect(wrapper.text()).toContain('ORD-101');
    expect(wrapper.text()).toContain('ORD-102');

    // Filter by search input
    const searchInput = wrapper.get('input[type="search"]');
    await searchInput.setValue('Acme');

    expect(wrapper.text()).toContain('ORD-101');
    expect(wrapper.text()).not.toContain('ORD-102');

    // Trigger optimistic status transition
    const store = useFulfillmentStore();
    expect(store.pendingCount).toBe(1);
    await wrapper.get('button').trigger('click');
    await flushPromises();
    expect(store.pendingCount).toBe(0);
  });
});
```

---

### 8.3 Ember Octane Component + Acceptance Test for the Fulfillment Console

```gts
// app/components/fulfillment-console.gts
import Component from '@glimmer/component';
import { tracked } from '@glimmer/tracking';
import { service } from '@ember/service';
import { on } from '@ember/modifier';
import { fn } from '@ember/helper';
import { eq } from 'ember-truth-helpers';
import type FulfillmentService from 'my-app/services/fulfillment';
import type { FulfillmentOrder, OrderStatus } from 'my-app/services/fulfillment';

export default class FulfillmentConsole extends Component {
  @service declare fulfillment: FulfillmentService;
  @tracked searchQuery = '';
  @tracked statusFilter: OrderStatus | 'ALL' = 'ALL';

  get filteredOrders(): FulfillmentOrder[] {
    const q = this.searchQuery.trim().toLowerCase();
    return this.fulfillment.orders.filter((order) => {
      const matchesStatus =
        this.statusFilter === 'ALL' || order.status === this.statusFilter;
      const matchesQuery =
        !q ||
        order.id.toLowerCase().includes(q) ||
        order.customerName.toLowerCase().includes(q);
      return matchesStatus && matchesQuery;
    });
  }

  updateSearch = (event: Event) => {
    this.searchQuery = (event.target as HTMLInputElement).value;
  };

  updateStatusFilter = (event: Event) => {
    this.statusFilter = (event.target as HTMLSelectElement).value as OrderStatus | 'ALL';
  };

  advance = (order: FulfillmentOrder, nextStatus: OrderStatus) => {
    void this.fulfillment.advanceStatus(order, nextStatus);
  };

  <template>
    <section class="console" data-test-fulfillment-console>
      <h1>Order Fulfillment Console</h1>

      <div class="console__filters">
        <input
          type="search"
          value={{this.searchQuery}}
          placeholder="Search by Order ID or Customer..."
          data-test-search-input
          {{on "input" this.updateSearch}}
        />
        <select data-test-status-select {{on "change" this.updateStatusFilter}}>
          <option value="ALL">ALL</option>
          <option value="PENDING">PENDING</option>
          <option value="PICKING">PICKING</option>
          <option value="SHIPPED">SHIPPED</option>
        </select>
      </div>

      {{#if this.fulfillment.errorMessage}}
        <p role="alert" data-test-error>{{this.fulfillment.errorMessage}}</p>
      {{/if}}

      <table>
        <tbody>
          {{#each this.filteredOrders as |order|}}
            <tr data-test-order-row={{order.id}}>
              <td>{{order.id}}</td>
              <td>{{order.customerName}}</td>
              <td data-test-order-status>{{order.status}}</td>
              <td>
                {{#if (eq order.status "PENDING")}}
                  <button
                    type="button"
                    data-test-advance-btn
                    {{on "click" (fn this.advance order "PICKING")}}
                  >
                    Start Picking
                  </button>
                {{/if}}
              </td>
            </tr>
          {{/each}}
        </tbody>
      </table>
    </section>
  </template>
}
```

```ts
// tests/acceptance/fulfillment-test.ts
import { module, test } from 'qunit';
import { visit, fillIn, click } from '@ember/test-helpers';
import { setupApplicationTest } from 'my-app/tests/helpers';

module('Acceptance | fulfillment console', function (hooks) {
  setupApplicationTest(hooks);

  test('filters orders and advances status', async function (assert) {
    const fulfillment = this.owner.lookup('service:fulfillment');
    fulfillment.orders.push(
      { id: 'ORD-101', customerName: 'Acme Corp', status: 'PENDING', totalUsd: 450 },
      { id: 'ORD-102', customerName: 'Globex', status: 'SHIPPED', totalUsd: 99 }
    );

    await visit('/orders');
    assert.dom('[data-test-order-row]').exists({ count: 2 });

    await fillIn('[data-test-search-input]', 'Acme');
    assert.dom('[data-test-order-row]').exists({ count: 1 });
    assert.dom('[data-test-order-row="ORD-101"]').exists();
  });
});
```

---

### 8.4 Ember Classic -> Ember Octane Migration Playbook

If you inherit a legacy Ember 3.x codebase, migrate incrementally in this exact order:
1. **Replace `this.get('a.b')` / `this.set('a', val)`** with native ES property access and `@tracked` fields.
2. **Replace `Ember.computed('a', 'b', fn)`** with native JS `get fullName()` getters—zero dependency keys needed.
3. **Replace `Mixins`** (`Ember.Mixin`) with **Utility functions**, **Services** (`@service`), or **Element Modifiers** (`ember-modifier`)—Mixins cause diamond-inheritance collisions and break static TypeScript analysis.
4. **Convert Classic Components (`Component.extend`)** to **Glimmer Components (`@glimmer/component`)**—removing `didInsertElement` in favor of modifiers (`{{did-insert}}` / custom `modifier()`).
5. **Adopt `.gjs` / `.gts` Template Tags** and **Embroider** for Vite/Webpack tree-shaking and strict-mode lexical scoping.

---

### 8.5 Bonus Staff-Level Interview Scenarios (Scenarios 35–40)

#### Scenario 35 (Advanced — Vue): `effectScope()` Leak in Custom Composable Singletons
- **Symptom:** A custom plugin creates `watch()` and `computed()` dynamically per modal session, and memory grows linearly over hours even after modals close.
- **Root Cause:** Effects created outside a component's `setup()` have no parent component scope to automatically stop them on unmount.
- **Fix:** Create an `const scope = effectScope(); scope.run(() => { /* watch/computed */ });` and call `scope.stop()` when the session/modal tears down.

#### Scenario 36 (Advanced — Vue): `<KeepAlive>` Stale Data After Route Parameter Changes
- **Symptom:** Wrapping `<RouterView>` in `<KeepAlive>` causes `/orders/1` and `/orders/2` to show `/orders/1`'s data when switching back and forth.
- **Root Cause:** `onMounted` only fires once for a cached component. Switching `:orderId` re-activates the cached instance without re-running `onMounted`.
- **Fix:** Watch `() => props.orderId` (or `route.params.orderId`) or fetch inside `onActivated()`, and bind `:key="$route.fullPath"` on `<component :is="Component" :key="route.fullPath" />` if separate cached instances per ID are desired.

#### Scenario 37 (Advanced — Vue): `defineCustomElement` for Micro-Frontend / Framework-Agnostic Widgets
- **Symptom:** A Vue 3 `<OrderStatusBadge />` needs to be embedded inside a legacy Ember.js or JSP/Spring Boot page without rewriting either app.
- **Root Cause:** Standard Vue components require mounting a Vue app instance and managing lifecycle manually.
- **Fix:** Compile it as a standard Web Component using `defineCustomElement` from `vue`:
```ts
import { defineCustomElement } from 'vue';
import OrderStatusBadge from './OrderStatusBadge.ce.vue';
customElements.define('order-status-badge', defineCustomElement(OrderStatusBadge));
```
Now any HTML, Ember `.hbs`, or Thymeleaf template can render `<order-status-badge order-id="42"></order-status-badge>` natively with Shadow DOM style encapsulation.

#### Scenario 38 (Advanced — Ember): Dynamic Service Lookup via `getOwner(this)`
- **Symptom:** A utility class or plain helper (not a Component or Route) needs to access `@service('analytics')`, but `@service` decorator throws or is `undefined` because the class wasn't instantiated by Ember's DI container.
- **Root Cause:** `@service` relies on Ember's `Owner` (`ApplicationInstance`) metadata attached at container instantiation time.
- **Fix:** Pass an owned object or use `import { getOwner } from '@ember/owner';` -> `getOwner(context)?.lookup('service:analytics')`.

#### Scenario 39 (Advanced — Ember): `ember-concurrency` vs. `AbortController` in Route `model()`
- **Symptom:** User rapidly clicks between `/orders/1`, `/orders/2`, and `/orders/3`. Slow response for `/orders/1` wastes bandwidth and throws unhandled errors after navigation moved on.
- **Root Cause:** `Route.model()` does not automatically cancel raw `fetch()` calls when a transition is aborted.
- **Fix:** Track an `AbortController` per route and abort it in `willTransition` / `deactivate()` on the Route, or use `ember-concurrency` tasks that cancel automatically on deactivation.

#### Scenario 40 (Advanced — Cross-Framework): Choosing Between Vue 3, Nuxt 3, and Ember.js for a New Enterprise Project
- **Question:** A VP of Engineering asks you to choose between Vue 3 (SPA), Nuxt 3 (SSR), and Ember.js for a new 5-year B2B SaaS portal. How do you decide?
- **Answer:**
  - Choose **Nuxt 3 (Vue 3)** if **SEO, fast First Contentful Paint (SSR), and hybrid rendering** matter, or if you want a modern, fast-growing talent pool with clean TypeScript ergonomics (`<script setup>` + Pinia + Nitro).
  - Choose **Vue 3 SPA (Vite + Pinia + Vue Router)** if the app is behind a login wall (internal ops console, admin dashboard) where SSR adds unneeded server complexity.
  - Choose **Ember.js (Octane + Embroider)** if you have a **large multi-team organization** prioritizing **strict conventions, zero-churn major upgrades, built-in normalized ORM (`Ember Data`), and deterministic QUnit test waiters**—or if you are extending an existing Ember ecosystem.

---

## 9. Nuxt 3 Full-Stack SSR Deep Dive & 5 Production War Room RCAs

### 9.1 Nuxt 3 Full-Stack Architecture (`useFetch`, Nitro Server Routes & Middleware)

When Vue 3 is deployed with **Nuxt 3**, you gain a full-stack server engine (**Nitro**) that runs the same codebase on Node.js, Cloudflare Workers, Vercel Edge, or Deno:

1. **Never use raw `$fetch` directly inside `<script setup>` top-level!**
   If you call `await $fetch('/api/orders')` in `<script setup>`, Nitro executes it on the server during SSR *and* the browser executes it **a second time** during hydration. Always use **`useFetch('/api/orders')`** or **`useAsyncData('orders', () => $fetch('/api/orders'))`**, which automatically transfers the server response payload to the client inside `<script id="__NUXT_DATA__">`.
   - Use `$fetch` *only* inside event handlers (button clicks, form submits) or inside `server/api/` handlers.

2. **Nitro Server API Routes (`server/api/`):**
   Create `server/api/fulfillment/orders.get.ts` and Nuxt automatically exposes `GET /api/fulfillment/orders` with end-to-end TypeScript return-type inference in `useFetch('/api/fulfillment/orders')`!

```ts
// server/api/fulfillment/orders.get.ts
import { defineEventHandler, getQuery, createError } from 'h3';

export default defineEventHandler(async (event) => {
  const query = getQuery(event);
  const status = typeof query.status === 'string' ? query.status : 'ALL';

  // Server-only secrets stay safe in runtimeConfig (never shipped to browser)
  const config = useRuntimeConfig(event);

  const upstream = await $fetch(`${config.erpBaseUrl}/orders`, {
    headers: { 'X-Api-Key': config.erpApiKey },
    query: status !== 'ALL' ? { status } : undefined,
  }).catch(() => {
    throw createError({ statusCode: 502, statusMessage: 'Upstream ERP unavailable' });
  });

  return upstream;
});
```

3. **Route Middleware (`middleware/auth.ts`):**
```ts
// middleware/auth.ts
export default defineNuxtRouteMiddleware((to) => {
  const auth = useAuthStore();
  if (!auth.isAuthenticated && to.path !== '/login') {
    return navigateTo({ path: '/login', query: { redirect: to.fullPath } });
  }
});
```

4. **Hybrid Rendering Rules (`nuxt.config.ts`):**
```ts
// nuxt.config.ts
export default defineNuxtConfig({
  routeRules: {
    '/': { prerender: true },                  // Build-time static HTML
    '/catalog/**': { swr: 300 },               // Stale-while-revalidate 5 mins
    '/console/**': { ssr: false },             // Client-only SPA for internal ops
    '/api/**': { cors: true },
  },
});
```

---

### 9.2 Production War Room RCAs (5 Real-World Incidents)

#### War Room RCA #1: Cross-Request State Pollution in Nuxt 3 SSR (Security Incident!)
- **Severity:** SEV-1 (User A briefly saw User B's cached account name on SSR!)
- **Symptom:** Under load in Nuxt 3 production, refreshing `/console` occasionally rendered another customer's profile in the SSR HTML before client hydration overwrote it.
- **Root Cause:** A developer declared `const currentUser = ref<User | null>(null)` at the **module top-level** of `composables/useAuth.ts` (outside `export function useAuth()`) instead of using `useState('currentUser', () => null)` or a Pinia store registered per-app-instance. In Node.js SSR, module-level variables are **shared across all concurrent HTTP requests** in the same Node process!
- **Fix:**
  1. Never store request-scoped or user-scoped state in module-level `ref()` / `reactive()` in SSR apps.
  2. Use Nuxt's `useState('key', () => initial)` or Pinia (`defineStore`), which Nitro isolates per-request via `nuxtApp`.
  3. Add an automated concurrency integration test firing parallel requests with different `Authorization` cookies and asserting zero cross-leakage.

#### War Room RCA #2: Vue 2 -> Vue 3 Migration `v-for` + `v-if` Precedence Crash
- **Severity:** SEV-2 (Blank page crash on `/orders` after Vue 3 upgrade)
- **Symptom:** Template `<tr v-for="order in orders" v-if="order.isActive" :key="order.id">` worked in Vue 2, but throws `TypeError: Cannot read properties of undefined (reading 'isActive')` in Vue 3.
- **Root Cause:**
  - In **Vue 2**, `v-for` had higher precedence than `v-if` (loop ran first, then `v-if` filtered each item).
  - In **Vue 3**, **`v-if` has higher precedence than `v-for`**. So `v-if="order.isActive"` is evaluated *outside* the `v-for` loop, where `order` is `undefined`!
- **Fix:** Never combine `v-if` and `v-for` on the same element. Either filter in a `computed(() => orders.value.filter(o => o.isActive))` (which is also much faster) or wrap `<template v-for="order in orders" :key="order.id"><tr v-if="order.isActive">...</tr></template>`.

#### War Room RCA #3: Vue Router Infinite Navigation Redirect Loop
- **Severity:** SEV-2 (Browser throws `RangeError: Maximum call stack size exceeded` / `Detected an infinite redirection in a navigation guard`)
- **Symptom:** Unauthenticated user visits `/orders` and browser hangs.
- **Root Cause:**
  ```ts
  // BAD: /login also enters beforeEach, and if meta.public wasn't checked, it redirects to /login forever!
  router.beforeEach((to) => {
    if (!auth.isAuthenticated) return { name: 'login' };
  });
  ```
- **Fix:** Always guard against redirecting to the destination you are already heading to:
  ```ts
  router.beforeEach((to) => {
    if (!auth.isAuthenticated && to.name !== 'login') {
      return { name: 'login', query: { redirect: to.fullPath } };
    }
  });
  ```

#### War Room RCA #4: Ember Acceptance Tests Hanging Forever (`settled()` Timeout)
- **Severity:** SEV-2 (CI pipeline timing out after 10 minutes on QUnit acceptance tests)
- **Symptom:** `await visit('/orders')` never resolves in CI, failing with `Testem timed out`.
- **Root Cause:** A live-polling dashboard component started a recursive `later(this, this.poll, 5000)` using `@ember/runloop`'s `later()`. Ember's `@ember/test-helpers` `settled()` waiter explicitly waits for all pending `@ember/runloop` timers (`later`, `debounce`, `throttle`) to drain before resolving `visit()`! Because `poll()` rescheduled itself every 5 seconds infinitely, `settled()` waited forever.
- **Fix:**
  1. Use native `setTimeout` / `setInterval` (or `ember-concurrency` tasks with `Ember.testing` checks) instead of `@ember/runloop` `later()` for infinite background polling.
  2. Always cancel timers in `willDestroy()` / `registerDestructor(this, () => clearInterval(id))`.

#### War Room RCA #5: Ember Data `unloadAll()` Leaving Stale Detached Record References in Components
- **Severity:** SEV-3 (`Error: Attempted to handle event ... on <model> while in state root.deleted.saved` or stale UI)
- **Symptom:** After calling `this.store.unloadAll('order')` on logout or tenant switch, a lingering component still holds a reference to an old `OrderModel` and crashes when accessing relationships.
- **Root Cause:** `unloadAll()` detaches records from the `Store` Identity Map, but any JavaScript closure or `@tracked` field still holding a reference to the unloaded `Model` instance now points to a torn-down record.
- **Fix:** On tenant switch or logout, perform a clean route transition away from tenant-scoped routes (or full page reload `window.location.assign('/login')` on logout, which guarantees 100% memory/store/service isolation).

---

## 10. Quick-Reference Cheat Sheet: Vue 3 vs. Ember Octane

| Task | Vue.js 3 (`<script setup>`) | Ember.js Octane (`.gts` / `.ts`) |
| --- | --- | --- |
| **Declare reactive primitive** | `const count = ref(0);` (`count.value++`) | `@tracked count = 0;` (`this.count++`) |
| **Declare derived state** | `const doubled = computed(() => count.value * 2);` | `get doubled() { return this.count * 2; }` |
| **Conditional rendering** | `v-if="cond"` / `v-else-if` / `v-else` | `{{#if this.cond}} ... {{else}} ... {{/if}}` |
| **List rendering** | `v-for="item in items" :key="item.id"` | `{{#each this.items as |item|}} ... {{/each}}` |
| **Event listener** | `@click="handleClick"` | `{{on "click" this.handleClick}}` |
| **Pass props / args** | `<Card :order="order" @save="onSave" />` | `<Card @order={{this.order}} @onSave={{this.onSave}} />` |
| **Two-way input binding** | `v-model="query"` / `defineModel()` | `value={{this.query}} {{on "input" this.setQuery}}` |
| **DOM element lifecycle** | `onMounted()` / `onUnmounted()` or custom `v-directive` | Custom `modifier()` (`{{autofocus}}`) |
| **Global singleton state** | Pinia `defineStore('cart', () => ...)` | Ember `@service` (`@service declare cart: CartService;`) |
| **Server data & caching** | TanStack Vue Query or Nuxt `useFetch()` | Ember Data `Store` (`this.store.findRecord(...)`) |
| **Route navigation guard** | `router.beforeEach((to) => ...)` | `Route.beforeModel(transition)` |
| **Async side-effect cleanup** | `onWatcherCleanup(() => controller.abort())` | `registerDestructor()` or `ember-concurrency` `@restartableTask` |
| **Testing stack** | Vitest + `@vue/test-utils` + MSW | QUnit + `@ember/test-helpers` (`visit`, `click`, `fillIn`) |

---

### Study & Mastery Checklist
- [ ] Can you explain Vue 3's `Proxy` + `WeakMap<target, Map<key, Set<Effect>>>` tracking without looking at notes?
- [ ] Can you explain why Ember's Glimmer VM uses **append/update bytecode + revision tags** instead of full VDOM tree diffing?
- [ ] Do you know why destructuring `reactive()` or Pinia stores breaks reactivity (and how `toRefs` / `storeToRefs` fixes it)?
- [ ] Can you implement `AbortController` cleanup in Vue `watch` (`onWatcherCleanup`) and explain `ember-concurrency` `@restartableTask`?
- [ ] Can you trace Ember Router's `beforeModel -> model -> afterModel -> setupController` pipeline and `loading`/`error` substates?

---

## 11. Deep-Dive Internals: Vue 3 Vapor Mode, `@ember-data/request` & Scenarios 41–46

### 11.1 Vue 3 Vapor Mode (No-Virtual-DOM Compilation)
Vue 3.6+ introduces **Vapor Mode** (inspired by SolidJS's fine-grained DOM compilation):
- **Standard Vue 3:** Compiles `<template>` into `h()` / `_createElementVNode()` calls that allocate VNode objects and diff `dynamicChildren` via `patchFlags`.
- **Vapor Mode (`<script setup vapor>`):** Compiles `<template>` directly into **imperative DOM creation + fine-grained `renderEffect` bindings**—eliminating the Virtual DOM runtime and VNode memory allocations completely!
  ```ts
  // Conceptual compiled output of <span>{{ count }}</span> in Vapor Mode:
  const n0 = template('<span> </span>')();
  const textNode = n0.firstChild;
  renderEffect(() => setText(textNode, count.value));
  ```
- **Why it matters:** Vapor Mode is opt-in per-component (`vapor` attribute) and interoperable with existing VDOM Vue components, cutting memory usage and mount/update latency on massive dashboards and mobile devices.

---

### 11.2 Modern Ember Data (`@ember-data/request` & Handler Middleware Chain)
Legacy Ember Data forced every backend API through `Adapter` + `Serializer` subclasses. Modern **Ember Data 5.x (WarpDrive)** replaces monolithic Adapters with a composable **`RequestManager`** middleware pipeline (very similar to Express/Koa middleware or Java `ClientHttpRequestInterceptor`):

```ts
// app/services/request-manager.ts
import RequestManager from '@ember-data/request';
import Fetch from '@ember-data/request/fetch';
import { service } from '@ember/service';
import type AuthService from 'my-app/services/auth';
import type { Handler, RequestContext, NextFn } from '@ember-data/request';

export default class AppRequestManager extends RequestManager {
  @service declare auth: AuthService;

  constructor(args?: Record<string, unknown>) {
    super(args);

    const authHandler: Handler = {
      request: async <T>(context: RequestContext, next: NextFn<T>) => {
        const headers = new Headers(context.request.headers);
        if (this.auth.token) {
          headers.set('Authorization', `Bearer ${this.auth.token}`);
        }
        return next({ ...context.request, headers });
      },
    };

    const retry401Handler: Handler = {
      request: async <T>(context: RequestContext, next: NextFn<T>) => {
        try {
          return await next(context.request);
        } catch (err: unknown) {
          if ((err as { status?: number }).status === 401) {
            await this.auth.refreshAccessToken();
            return next(context.request);
          }
          throw err;
        }
      },
    };

    this.use([authHandler, retry401Handler, Fetch]);
  }
}
```
Notice how clean this is compared to subclassing `RESTAdapter`: you get testable, composable request/response handlers, built-in `AbortController` support, and zero JSON:API ceremony when talking to standard REST/GraphQL Spring Boot APIs.

---

### 11.3 Additional Staff/Principal Interview Scenarios (Scenarios 41–46)

#### Scenario 41 (Advanced — Vue): `defineAsyncComponent` with Loading, Error & Timeout States
- **Symptom:** A heavy `<RichTextEditor />` (or `<PdfViewer />`) bloats the initial `index.js` bundle by 800 KB, hurting First Contentful Paint (FCP).
- **Root Cause:** Static `import RichTextEditor from './RichTextEditor.vue'` bundles the editor into the main chunk even for users who never open the editor tab.
- **Fix:** Use `defineAsyncComponent` with explicit loading, error, and timeout handling:
```ts
import { defineAsyncComponent } from 'vue';
import EditorSkeleton from './EditorSkeleton.vue';
import EditorLoadError from './EditorLoadError.vue';

const RichTextEditor = defineAsyncComponent({
  loader: () => import('./RichTextEditor.vue'),
  loadingComponent: EditorSkeleton,
  delay: 200, // Avoid flashing skeleton on fast networks
  errorComponent: EditorLoadError,
  timeout: 10_000,
});
```

#### Scenario 42 (Advanced — Vue): `watch` Triggering Twice on Array Mutation + `deep: true`
- **Symptom:** Watching a `ref<Order[]>([])` with `{ deep: true }` logs `newVal === oldVal` inside the callback, making it impossible to diff what changed.
- **Root Cause:** When mutating an object or array in-place (e.g., `orders.value.push(item)`), `newVal` and `oldVal` point to the **exact same array reference** in memory!
- **Fix:** Either replace the array immutably (`orders.value = [...orders.value, item]`) if you need `oldVal !== newVal`, or watch a derived getter (`watch(() => orders.value.length, (newLen, oldLen) => ...)`).

#### Scenario 43 (Advanced — Vue): Custom `v-permission` Directive vs. Wrapper Component
- **Symptom:** Dozens of buttons need RBAC hiding (`'OPS_ADMIN'`), and wrapping every button in `<PermissionGate role="OPS_ADMIN">` creates noisy template nesting.
- **Root Cause:** Structural permission checks can be encapsulated either in a renderless wrapper component or a custom directive.
- **Fix & Tradeoff:** A custom directive `v-permission="'OPS_ADMIN'"` removes the element in `mounted(el, binding)` if the user lacks the role (`el.parentNode?.removeChild(el)`). **Gotcha:** Directives do not prevent child component setup/API calls inside `<Child v-permission="..." />` because `mounted` runs *after* child setup—for heavy components with `onMounted` fetches, always use `v-if="auth.hasRole('OPS_ADMIN')"`!

#### Scenario 44 (Advanced — Ember): `TrackedMap` / `TrackedSet` vs. Reassigning `new Map()`
- **Symptom:** Storing selected row IDs in `@tracked selectedIds = new Set<string>()` and calling `this.selectedIds.add(id)` does not update the selected count badge.
- **Root Cause:** Standard ES `Set.prototype.add` and `Map.prototype.set` mutate internal slots without triggering `@tracked` property reassignment.
- **Fix:** Use `TrackedSet` / `TrackedMap` from `tracked-built-ins` (`selectedIds = new TrackedSet<string>()`), which instruments `.add()`, `.delete()`, `.clear()`, and `.size` with Glimmer revision tags!

#### Scenario 45 (Advanced — Ember): Strict Mode `.gts` Helper & Modifier Imports (`htmlSafe` XSS Trap)
- **Symptom:** Rendering user-submitted HTML comments with `{{{comment.body}}}` (triple-stash) or `htmlSafe(comment.body)` opens a Stored XSS vulnerability.
- **Root Cause:** Double-stash `{{comment.body}}` in Handlebars/Glimmer automatically HTML-escapes `<script>` tags. Triple-stash `{{{...}}}` and `htmlSafe()` explicitly bypass escaping.
- **Fix:** Never pass untrusted user input to `{{{...}}}` or `htmlSafe()`. Sanitize with `DOMPurify.sanitize(html)` first if rich HTML is genuinely required.

#### Scenario 46 (Advanced — Cross-Framework): Microtask Batching & DOM Measurement Timing (`nextTick` vs. Ember `afterRender`)
- **Question:** You update a list in state and immediately need to scroll the container to the newly added bottom row. How do Vue 3 and Ember handle DOM measurement timing?
- **Answer:**
  - **Vue 3:** DOM updates are flushed asynchronously on the microtask queue (`queueJob`). Call `await nextTick(); containerRef.value?.scrollTo({ top: containerRef.value.scrollHeight });`.
  - **Ember Octane:** Glimmer schedules revalidation asynchronously via Ember's runloop/scheduler. Use `await Promise.resolve()` / `next()` from `@ember/runloop` (or better yet, attach a custom **Element Modifier** `{{scroll-into-view}}` directly on the newly rendered row so it runs deterministically right after the element is inserted into the DOM!).

---

## 12. Real-World Architecture Decision Matrix: Vue 3 vs. Ember.js

| Decision Criteria | Choose **Vue.js 3 / Nuxt 3** | Choose **Ember.js (Octane + Embroider)** |
| --- | --- | --- |
| **Team Background** | Mixed frontend/Java/Python devs; fast 1-week onboarding | Enterprise teams valuing strict conventions & long-term stability |
| **Rendering Performance** | Compiler `patchFlags` + Block Tree (+ upcoming Vapor Mode) | Glimmer VM bytecode + $O(1)$ `@tracked` tag validation |
| **SEO / Public SSR** | **Nuxt 3** (Nitro SSR, ISR, edge deployment) | **FastBoot** (available, though smaller ecosystem than Nuxt) |
| **Client ORM / Normalized Cache** | Pinia + TanStack Vue Query | **Ember Data** (`Store` Identity Map + `@ember-data/request`) |
| **Upgrade Path Over 5–10 Years** | Good (Vue 2 -> 3 had breaking changes; 3.x is very stable) | **Industry-leading** (RFC process, codemods, deprecation warnings) |
| **Bundle Size (Hello World)** | ~16–20 KB gzipped | Larger baseline runtime, mitigated by Embroider tree-shaking |

---

## 13. Security, Accessibility (a11y) & Performance Tuning Playbook

### 13.1 XSS & Security Hardening (Vue 3 & Ember Octane)

Both Vue 3 (`{{ expr }}`) and Ember (`{{expr}}`) auto-escape HTML text interpolations by default, converting `<script>` to `&lt;script&gt;`. However, two escape hatches routinely cause security vulnerabilities in code reviews:

1. **Vue `v-html` / Ember `{{{triple-stash}}}` or `htmlSafe()`:**
   Never pass raw user input or unvalidated API markdown into `v-html` or `htmlSafe()`. Always sanitize with `DOMPurify`:
   ```ts
   import DOMPurify from 'dompurify';
   const safeBioHtml = computed(() => DOMPurify.sanitize(rawUserBio.value));
   ```
2. **`javascript:` URL Injection in `:href` / `href={{...}}`:**
   Even with text escaping, binding `<a :href="userWebsite">` allows an attacker to submit `javascript:alert(document.cookie)`. Always validate URL protocols:
   ```ts
   export function safeExternalUrl(raw: string): string {
     try {
       const url = new URL(raw);
       return url.protocol === 'https:' || url.protocol === 'http:' ? url.toString() : '#';
     } catch {
       return '#';
     }
   }
   ```
3. **CSRF & HttpOnly Cookies:**
   Store JWTs or session IDs in `HttpOnly; Secure; SameSite=Lax` cookies rather than `localStorage` whenever possible, so even a third-party script vulnerability cannot exfiltrate tokens.

---

### 13.2 Accessibility (a11y) in Dynamic SPAs

Single-page applications must announce route transitions and async status updates to screen readers:

1. **Focus Management on Route Change:**
   - **Vue Router:** In `router.afterEach((to) => { document.title = String(to.meta.title ?? 'Ops Console'); nextTick(() => document.getElementById('main-heading')?.focus()); });`.
   - **Ember Router:** Use `ember-a11y-refocus` or a `routeDidChange` listener on `RouterService` to move focus to the main landmark heading (`tabindex="-1"`).
2. **ARIA Live Regions for Optimistic Updates & Toasts:**
   ```html
   <div aria-live="polite" aria-atomic="true" class="sr-only">
     {{ statusAnnouncement }}
   </div>
   ```
   When an order moves from `PENDING` to `PICKING`, update `statusAnnouncement` to `"Order ORD-101 moved to Picking"` so screen-reader users receive immediate feedback without focus jumping away from their button.

---

### 13.3 Production Performance Tuning Checklist

#### Vue.js 3 Performance Checklist
- [ ] **Route-level lazy loading:** Every route in `vue-router` uses `() => import('@/views/...')` so initial JS stays lean.
- [ ] **`shallowRef` / `markRaw` for large datasets & SDKs:** Charts (ECharts, D3), maps (Mapbox), and 10,000-row read-only tables never incur deep `Proxy` wrapping.
- [ ] **`v-memo` on hot `v-for` rows:** Skip VDOM diffing on unchanged rows in high-frequency tables.
- [ ] **Computed purity & stability:** No side effects or in-place `.sort()`/`.reverse()` inside `computed()`.
- [ ] **Nuxt SSR payload trimming:** Use `pick: ['id', 'name', 'status']` in `useFetch()` so `__NUXT_DATA__` doesn't serialize huge unused fields into the HTML document.

#### Ember.js Performance Checklist
- [ ] **Embroider + Vite/Webpack:** Enable static-components and route splitting in `ember-cli-build.js` so unused addons and routes are tree-shaken.
- [ ] **Avoid `@tracked` object churn in tight loops:** Batch updates or use `TrackedArray` / `TrackedMap` cleanly instead of cloning 5,000-item arrays on every keystroke.
- [ ] **Lazy Ember Data relationships:** Prefer `{ async: false }` with explicit `include` query parameters (`store.findRecord('order', id, { include: 'lines' })`) to prevent **N+1 HTTP request waterfalls** when rendering a table of 50 orders!
- [ ] **Destroyable cleanup:** Every `setInterval`, `IntersectionObserver`, `ResizeObserver`, and `WebSocket` uses `registerDestructor(this, ...)` or `willDestroy()` so long-lived SPAs never leak memory across route transitions.

---

### 13.4 N+1 Query Waterfall Fix (Ember Data & Vue/Pinia Comparison)

A classic enterprise performance bug happens when rendering 50 orders where each row displays `order.customer.name`:
- **Naive (N+1 Waterfall):** Fetching `/api/orders` (1 request) then lazily resolving `@belongsTo('customer', { async: true })` for each row triggers **50 separate `GET /api/customers/:id` calls**!
- **Fix in Ember Data:**
  ```ts
  // Single HTTP request with sideloaded/included customers:
  return this.store.query('order', { include: 'customer', page: 1, limit: 50 });
  ```
  And mark the relationship `@belongsTo('customer', { async: false, inverse: 'orders' })` so accessing `order.customer.name` reads synchronously from the Identity Map with zero extra network calls.
- **Fix in Vue 3 / Pinia:**
  Normalize or return a joined DTO from your Spring Boot / Nitro BFF endpoint (`OrderSummaryDto` containing `customerName`), or batch-fetch missing customer IDs in a single `POST /api/customers/batch` call.

---

## 14. Enterprise Forms, Validation & Server Error Mapping (Vue 3 & Ember.js)

Enterprise forms require three things: instant client-side feedback, type-safe schemas, and clean mapping of backend `400 Bad Request` / `422 Unprocessable Entity` field errors back to specific `<input>` controls.

### 14.1 Vue 3: `VeeValidate` + `Zod` with Server Error Mapping

```vue
<!-- CreateOrderForm.vue -->
<script setup lang="ts">
import { useForm } from 'vee-validate';
import { toTypedSchema } from '@vee-validate/zod';
import { z } from 'zod';

const orderSchema = toTypedSchema(
  z.object({
    customerEmail: z.string().email('Enter a valid customer email'),
    sku: z.string().min(4, 'SKU must be at least 4 characters'),
    quantity: z.number().int().min(1).max(500),
  })
);

const { defineField, errors, handleSubmit, setErrors, isSubmitting } = useForm({
  validationSchema: orderSchema,
  initialValues: { customerEmail: '', sku: '', quantity: 1 },
});

const [customerEmail, emailAttrs] = defineField('customerEmail');
const [sku, skuAttrs] = defineField('sku');
const [quantity, qtyAttrs] = defineField('quantity');

const onSubmit = handleSubmit(async (values) => {
  const res = await fetch('/api/v1/orders', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(values),
  });

  if (res.status === 422) {
    // Map Spring Boot / Zod backend field errors directly to form inputs
    const payload = (await res.json()) as { fieldErrors: Record<string, string> };
    setErrors(payload.fieldErrors);
    return;
  }
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
});
</script>

<template>
  <form @submit="onSubmit" novalidate>
    <div>
      <label>Customer Email</label>
      <input v-model="customerEmail" v-bind="emailAttrs" type="email" />
      <span v-if="errors.customerEmail" role="alert">{{ errors.customerEmail }}</span>
    </div>

    <div>
      <label>SKU</label>
      <input v-model="sku" v-bind="skuAttrs" type="text" />
      <span v-if="errors.sku" role="alert">{{ errors.sku }}</span>
    </div>

    <div>
      <label>Quantity</label>
      <input v-model.number="quantity" v-bind="qtyAttrs" type="number" />
      <span v-if="errors.quantity" role="alert">{{ errors.quantity }}</span>
    </div>

    <button type="submit" :disabled="isSubmitting">
      {{ isSubmitting ? 'Submitting...' : 'Create Order' }}
    </button>
  </form>
</template>
```

### 14.2 Ember Octane: Buffering Edits Before Saving (Avoiding Dirty `Model` Trap)

In Ember Data, binding `<input>` directly to a `Model` attribute (`@order.customerEmail`) mutates the Identity Map record immediately—so if the user clicks "Cancel" or navigates away, the dirty changes stay in the global `Store`!
Instead, buffer form edits in local `@tracked` fields (or `ember-changeset` / `TrackedObject`) and only commit to the `Model` on valid submit:

```ts
// app/components/edit-order-form.ts (conceptual pattern)
import Component from '@glimmer/component';
import { tracked } from '@glimmer/tracking';
import { action } from '@ember/object';
import type OrderModel from 'my-app/models/order';

export default class EditOrderForm extends Component<{ Args: { order: OrderModel } }> {
  @tracked draftStatus = this.args.order.status;
  @tracked fieldError: string | null = null;
  @tracked isSaving = false;

  @action
  async save(event: SubmitEvent) {
    event.preventDefault();
    this.isSaving = true;
    this.fieldError = null;
    try {
      this.args.order.status = this.draftStatus;
      await this.args.order.save();
    } catch (err) {
      // Roll back unpersisted model attributes on server failure
      this.args.order.rollbackAttributes();
      this.fieldError = err instanceof Error ? err.message : 'Save failed';
    } finally {
      this.isSaving = false;
    }
  }
}
```
Notice `order.rollbackAttributes()`—one of Ember Data's most convenient features, reverting any unsaved `Model` property changes back to their last persisted server values!
