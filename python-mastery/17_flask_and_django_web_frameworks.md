| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 16: FastAPI](16_fastapi_production_apis.md) | [Module 18: Databases & Redis ➡️](18_databases_sqlalchemy_alembic_and_redis.md) |
| :--- | :---: | ---: |

# 🌶️🎸 Module 17: Flask & Django — WSGI Microframeworks, Batteries-Included MTV & DRF

### Detailed Plain-English Explanation

**What it is & what problem it solves:**
Before async frameworks like FastAPI became popular, Python web development standardized around two dominant, battle-tested frameworks that still power a huge share of enterprise systems:
- **Flask** is a minimalist "microframework." It gives you the essentials—URL routing, request/response handling, and HTML templating—and lets you pick your own database library, validation tool, and project structure.
- **Django** is a "batteries-included" full-stack framework. Out of the box, it provides an ORM (database layer), schema migrations, user authentication, form handling, security protections, and an auto-generated Admin dashboard. **Django REST Framework (DRF)** adds a complete toolkit on top of Django for building REST APIs.

**Key Technical Terms Defined:**
- **WSGI (Web Server Gateway Interface):** Python's classic synchronous standard (PEP 3333) for connecting web servers (like Gunicorn or uWSGI) to Python web apps. Each request is handled sequentially on a worker thread or process.
- **Microframework vs. Batteries-Included:** A *microframework* (Flask) stays small and unopinionated so you assemble only the pieces you want. A *batteries-included* framework (Django) ships with integrated, opinionated components for almost every common web task.
- **Werkzeug & Jinja2:** The two core libraries powering Flask—*Werkzeug* handles low-level HTTP routing and WSGI utilities, while *Jinja2* renders dynamic HTML templates.
- **MTV (Model-Template-View):** Django's architectural pattern (similar to MVC): **Models** define database tables, **Templates** render HTML, and **Views** contain the request-handling logic.
- **ORM & `QuerySet`:** An *Object-Relational Mapper* lets you query database rows as Python objects instead of writing raw SQL. Django's `QuerySet` is *lazy*, meaning it does not hit the database until you actually iterate over or evaluate the results.
- **N+1 Query Problem:** A common performance bug where fetching 100 parent records triggers 100 extra queries to load each parent's related child records—solved in Django via `select_related` (SQL JOIN) or `prefetch_related` (batched `IN` query).
- **Serializer & ViewSet (DRF):** A *Serializer* converts Django models to/from JSON and validates input; a *ViewSet* bundles standard CRUD actions (`list`, `create`, `retrieve`, `update`, `delete`) into one class.

### For Java Developers

> **For Java Developers**:
> - **Flask** is like **SparkJava / Javalin / Micronaut Lite** — a minimal, unopinionated WSGI core (`Werkzeug` + `Jinja2`) where *you* assemble SQLAlchemy, Marshmallow/Pydantic, and Blueprints.
> - **Django + DRF** is like **Spring Boot + Spring Data JPA + Hibernate + Flyway + Thymeleaf + Spring Security + Admin Dashboard** all tightly integrated into one cohesive "batteries-included" framework.

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without Frameworks (Raw WSGI) & Why We Need Flask / Django](#2-without-frameworks-raw-wsgi--why-we-need-flask--django)
3. [Flask Internals: Werkzeug, ContextLocals (`ContextVar`) & App Factory](#3-flask-internals-werkzeug-contextlocals--app-factory)
4. [Flask Blueprints, Jinja2 Templates & Flask-SQLAlchemy](#4-flask-blueprints-jinja2-templates--flask-sqlalchemy)
5. [Django Architecture & MTV (Model-Template-View) Pattern](#5-django-architecture--mtv-model-template-view-pattern)
6. [Django ORM: Lazy `QuerySet`, N+1 Fix (`select_related` vs `prefetch_related`), Migrations & Admin](#6-django-orm-lazy-queryset-n1-fix-migrations--admin)
7. [Django REST Framework (DRF): `ModelSerializer`, `ModelViewSet` & Routers](#7-django-rest-framework-drf-modelserializer-modelviewset--routers)
8. [Performance & Features Comparison (Flask vs Django vs FastAPI vs Spring Boot)](#8-performance--features-comparison)
9. [Final Real-Time Project: Flask App Factory + SQLAlchemy Service & Django/DRF Inventory System](#9-final-real-time-project)

---

## 1. Big-Picture Java-to-Python Mental Model

While **FastAPI** (Module 16) is ASGI-first and async-native, a massive portion of enterprise Python runs on **WSGI (Web Server Gateway Interface)** — Python's synchronous, thread/process-per-request equivalent to the **Java Servlet API** (run behind **Gunicorn** or **uWSGI** instead of Tomcat).

### Library Overview & Input/Output (I/O) Signatures

| Framework | Philosophy | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- |
| **`Flask`** | Minimalist microframework (`Werkzeug` + `Jinja2`) | WSGI `environ` $\to$ `flask.Request` (`request.json`, `request.args`, `request.form`) | `str` (HTML), `dict`/`list` (auto-JSONified), `flask.Response`, `render_template(...)` |
| **`Django`** | Batteries-included full-stack MTV | WSGI `environ` / ASGI `scope` $\to$ `django.http.HttpRequest` | `HttpResponse`, `JsonResponse`, `render(request, template, ctx)` |
| **`Django REST Framework (DRF)`** | REST API toolkit on top of Django | `rest_framework.request.Request` (`request.data`, `request.query_params`) | `rest_framework.response.Response` (content-negotiated JSON/Browsable API) |

### Java Spring Boot $\leftrightarrow$ Flask & Django Translation Table

| Java / Spring Boot | Flask | Django + DRF |
| :--- | :--- | :--- |
| `@SpringBootApplication` | `create_app()` App Factory | `settings.py` + `urls.py` + `manage.py` |
| `@RestController` | `Blueprint("orders", __name__, url_prefix="/orders")` | `ModelViewSet` / `APIView` + `urls.py` |
| `Thymeleaf` / `JSP` | **Jinja2** (`render_template("index.html")`) | **Django Templates (DTL)** (`render(request, ...)`) |
| `Spring Data JPA` / `Hibernate` | `Flask-SQLAlchemy` (external extension) | **Django ORM** (`models.Model`, built-in) |
| `Flyway` / `Liquibase` | `Flask-Migrate` (wraps Alembic) | **Django Migrations** (`makemigrations` / `migrate`, built-in) |
| `JOIN FETCH` (N+1 fix) | `joinedload()` / `selectinload()` (SQLAlchemy) | `select_related()` / `prefetch_related()` |
| `ThreadLocal` Security/Request Context | `request`, `g`, `current_app` (`ContextVar` proxies) | Explicit `request` parameter passed to every view |
| Built-in Admin CRUD UI | External (`Flask-Admin`) | **Django Admin** (`/admin/`, built-in!) |

---

## 2. Without Frameworks (Raw WSGI) & Why We Need Flask / Django

Python's **PEP 3333 (WSGI)** is a tiny interface: a callable `app(environ, start_response)`. Let's see how painful raw WSGI is without Flask or Django:

```python
import html
import json
from typing import Callable, Iterable
from urllib.parse import parse_qs


def raw_wsgi_app(
    environ: dict,
    start_response: Callable[[str, list[tuple[str, str]]], None],
) -> Iterable[bytes]:
    """
    Pure Python WSGI app (no Flask, no Django).
    Run with: gunicorn module:raw_wsgi_app
    """
    method = environ.get("REQUEST_METHOD", "GET")
    path = environ.get("PATH_INFO", "/")
    query = parse_qs(environ.get("QUERY_STRING", ""))

    if method == "GET" and path == "/hello":
        # Manual XSS escaping required if returning HTML!
        name = html.escape(query.get("name", ["World"])[0])
        body = f"<h1>Hello, {name}</h1>".encode("utf-8")
        start_response("200 OK", [("Content-Type", "text/html; charset=utf-8")])
        return [body]

    if method == "POST" and path == "/echo":
        try:
            content_length = int(environ.get("CONTENT_LENGTH") or 0)
        except ValueError:
            content_length = 0
        raw_body = environ["wsgi.input"].read(content_length)
        data = json.loads(raw_body.decode("utf-8"))
        out = json.dumps({"echo": data}).encode("utf-8")
        start_response("200 OK", [("Content-Type", "application/json")])
        return [out]

    start_response("404 Not Found", [("Content-Type", "application/json")])
    return [b'{"error": "Not Found"}']
```

### Why We Need Flask or Django
1. **No URL Pattern Matching**: Extracting `/users/<int:id>/orders` in raw WSGI means writing brittle regexes.
2. **Security Vulnerabilities by Default**: Raw WSGI has no CSRF protection, no signed cookie sessions, no automatic HTML XSS escaping, and no clickjacking/host-header validation.
3. **No ORM, Migrations, or Admin**: Building a CRUD back-office in raw WSGI takes weeks; Django gives you ORM + Migrations + Admin in minutes.

---

## 3. Flask Internals: Werkzeug, ContextLocals & App Factory

### How Flask Works Internally

Flask is built on two Pallets libraries:
1. **`Werkzeug`**: Handles WSGI `environ` parsing, `Map`/`Rule` URL routing, `Request`/`Response` objects, secure cookie signing (`itsdangerous`), and the interactive debugger.
2. **`Jinja2`**: Compiles HTML templates into Python bytecode, caches them, and auto-escapes variables (`{{ user_input }}`) to prevent XSS.

#### The Magic Behind `from flask import request, g, current_app`
Java developers often ask: *"How can `request` be a global import when 50 threads are handling 50 different HTTP requests simultaneously?"*
- `request`, `g` (request-scoped scratchpad), `session`, and `current_app` are **`werkzeug.local.LocalProxy`** objects backed by Python's **`contextvars.ContextVar`** (since Flask 2.2+).
- When a request enters `app.wsgi_app(environ, start_response)`, Flask pushes an **AppContext** and a **RequestContext** onto the current thread/coroutine's `ContextVar` stack, and pops them in a `finally:` block when the response finishes.

### Application Factory Pattern (`create_app`)

Never instantiate `app = Flask(__name__)` at module top-level for non-trivial apps. An **App Factory** (`create_app(config_name)`) prevents circular imports, lets you spin up isolated test instances with an in-memory SQLite DB, and keeps Blueprints decoupled.

---

## 4. Flask Blueprints, Jinja2 Templates & Flask-SQLAlchemy

### Runnable Example: Complete Flask App Factory + Blueprints + Jinja2 + Error Handling

```python
"""
Production-style Flask App Factory + Blueprints + Jinja2
Requires: pip install flask
Run: python 17_flask_example.py (uses Flask's built-in test_client to verify!)
"""

from dataclasses import dataclass
from flask import Blueprint, Flask, g, jsonify, render_template_string, request


@dataclass
class TaskItem:
    id: int
    title: str
    done: bool = False


# --- Blueprint 1: REST API (/api/tasks) ---
api_bp = Blueprint("api", __name__, url_prefix="/api")

_TASKS: dict[int, TaskItem] = {
    1: TaskItem(1, "Migrate Java DTOs to Pydantic", True),
    2: TaskItem(2, "Configure Gunicorn workers", False),
}


@api_bp.before_request
def attach_request_tenant() -> None:
    """Runs before every route in api_bp; stores tenant on request-scoped `g`."""
    g.tenant = request.headers.get("X-Tenant-Id", "default")


@api_bp.get("/tasks")
def list_tasks():
    return jsonify(
        {
            "tenant": g.tenant,
            "items": [{"id": t.id, "title": t.title, "done": t.done} for t in _TASKS.values()],
        }
    )


@api_bp.post("/tasks")
def create_task():
    data = request.get_json(silent=True) or {}
    title = str(data.get("title", "")).strip()
    if len(title) < 3:
        return jsonify({"error": "title must be at least 3 chars"}), 400
    new_id = max(_TASKS.keys(), default=0) + 1
    task = TaskItem(id=new_id, title=title)
    _TASKS[new_id] = task
    return jsonify({"id": task.id, "title": task.title, "done": task.done}), 201


# --- Blueprint 2: Server-Rendered Jinja2 UI (/ui) ---
ui_bp = Blueprint("ui", __name__, url_prefix="/ui")

HTML_TEMPLATE = """
<!doctype html>
<html>
  <head><title>Task Board</title></head>
  <body>
    <h1>Tasks ({{ tasks|length }})</h1>
    <ul>
      {% for t in tasks %}
        <li>[{{ 'x' if t.done else ' ' }}] {{ t.title }}</li>
      {% endfor %}
    </ul>
  </body>
</html>
"""


@ui_bp.get("/board")
def task_board():
    # Jinja2 auto-escapes `t.title` preventing XSS!
    return render_template_string(HTML_TEMPLATE, tasks=list(_TASKS.values()))


def create_app(testing: bool = False) -> Flask:
    app = Flask(__name__)
    app.config["TESTING"] = testing

    app.register_blueprint(api_bp)
    app.register_blueprint(ui_bp)

    @app.errorhandler(404)
    def not_found(_err):
        return jsonify({"error": "Resource not found"}), 404

    return app


if __name__ == "__main__":
    app = create_app(testing=True)
    with app.test_client() as client:
        r1 = client.get("/api/tasks", headers={"X-Tenant-Id": "acme"})
        print("GET /api/tasks:", r1.status_code, r1.get_json())

        r2 = client.post("/api/tasks", json={"title": "Deploy Flask behind Nginx"})
        print("POST /api/tasks:", r2.status_code, r2.get_json())

        r3 = client.get("/ui/board")
        print("GET /ui/board HTML length:", len(r3.text))
```

---

## 5. Django Architecture & MTV (Model-Template-View) Pattern

### How Django Works Internally

Django is an opinionated, batteries-included framework. Where Java Spring Boot is **MVC (Model-View-Controller)**, Django calls its architecture **MTV (Model-Template-View)**:
- **Model (`models.py`)**: Your domain entity + Active Record ORM (`Book.objects.filter(...)`).
- **Template (`*.html`)**: Presentation layer (like Thymeleaf/JSP).
- **View (`views.py`)**: Request handler (what Spring calls the **Controller**!).
- **URLconf (`urls.py`)**: Explicit regex/path dispatcher routing URLs to Views (what Spring's `DispatcherServlet` + `@RequestMapping` does).

```text
HTTP Request -> Gunicorn (WSGI)
                  |
                  v
         Django Middleware Chain
   (Security -> Session -> Common -> CsrfView -> Authentication)
                  |
                  v
         URLResolver (urls.py)
                  |
                  v
     View / DRF ViewSet (views.py)
       |                     |
       v                     v
 Django ORM (models.py)   Template / DRF Serializer
   |                         |
   v                         v
Database (PostgreSQL)    HttpResponse / JSON Response
```

---

## 6. Django ORM: Lazy `QuerySet`, N+1 Fix (`select_related` vs `prefetch_related`), Migrations & Admin

### 1. Lazy `QuerySet` Evaluation (Like Java `Stream<T>` + JPA `CriteriaQuery`)
Creating `qs = Order.objects.filter(status="PAID").order_by("-created_at")` executes **zero SQL queries**. The SQL is compiled and sent to PostgreSQL only when the `QuerySet` is **evaluated** (iterating `for o in qs:`, `list(qs)`, `len(qs)`, `qs[0]`, or `.exists()`).

### 2. Solving the N+1 Query Problem (`select_related` vs `prefetch_related`)
In Hibernate/JPA, accessing a `LAZY` `@ManyToOne` or `@OneToMany` association inside a loop triggers N extra `SELECT` queries. Django has the exact same trap—and two explicit solutions:

| Method | SQL Strategy | Use For | Java JPA Equivalent |
| :--- | :--- | :--- | :--- |
| **`select_related("customer", "customer__org")`** | Single SQL **`INNER/LEFT JOIN`** | **To-One** relations (`ForeignKey`, `OneToOneField`) | `JOIN FETCH o.customer` |
| **`prefetch_related("items", "tags")`** | **2 separate SQL queries** (`WHERE order_id IN (...)`) joined in Python | **To-Many** relations (`ManyToManyField`, reverse `ForeignKey`) | `@BatchSize` / `@EntityGraph` |

### 3. Atomic Updates (`F()`), Complex Filters (`Q()`), and Transactions (`@transaction.atomic`)
- `Product.objects.filter(id=1, stock__gte=qty).update(stock=F("stock") - qty)` generates `UPDATE product SET stock = stock - %s WHERE id = 1 AND stock >= %s` — **race-condition free** at the DB level!
- `Q(status="PAID") | Q(priority__gte=5)` builds `OR` / `NOT (~Q(...))` predicates.
- `@transaction.atomic` (like Spring `@Transactional`) wraps a view or service function in `BEGIN ... COMMIT` with automatic `ROLLBACK` on exception.

### 4. Migrations vs Flyway / Liquibase
- **`python manage.py makemigrations`**: Diffs your `models.py` AST against the last migration graph and auto-generates a Python migration file (`0001_initial.py`, `0002_add_index.py`).
- **`python manage.py migrate`**: Applies pending migrations inside transactions and records them in `django_migrations` (just like `flyway_schema_history`).

### 5. Django Admin (`admin.py`)
Registering a model with `@admin.register(Order)` instantly builds a production-ready, permission-aware CRUD back-office UI with search, filters, inline child editing, and bulk actions.

---

## 7. Django REST Framework (DRF): `ModelSerializer`, `ModelViewSet` & Routers

**DRF** sits on top of Django to build REST APIs rapidly:
- **`ModelSerializer`**: Bridges Django ORM `Model` $\leftrightarrow$ JSON (validates input + serializes output, similar to Spring Data REST + Jackson + Bean Validation).
- **`ModelViewSet`**: Provides `list`, `create`, `retrieve`, `update`, `partial_update`, and `destroy` in ~10 lines of code.
- **`DefaultRouter`**: Auto-generates `/orders/` and `/orders/{pk}/` URL routes.

---

## 8. Performance & Features Comparison

| Feature / Metric | Flask + Extensions | Django + DRF | FastAPI | Spring Boot (Java) |
| :--- | :--- | :--- | :--- | :--- |
| **Protocol** | WSGI (Sync) | WSGI (Sync) + ASGI | **ASGI (Async-first)** | Servlet (Tomcat) / Netty |
| **Learning Curve** | Very Low (minimal core) | Medium-High (many conventions) | Low-Medium | Medium-High |
| **Built-in ORM & Migrations** | No (use SQLAlchemy + Alembic) | **Yes (Django ORM + Migrations)** | No (use SQLAlchemy + Alembic) | Hibernate/JPA + Flyway |
| **Built-in Admin Panel** | No (Flask-Admin) | **Yes (World-class)** | No (SQLAdmin) | No (Spring Boot Admin = metrics) |
| **OpenAPI / Swagger** | Extension | Extension (`drf-spectacular`) | **Native, zero-config** | `springdoc-openapi` |
| **Best Use Case** | Small microservices, ML model wrappers, custom stacks | Content-heavy apps, SaaS back-offices, rapid CRUD, FinTech monoliths | High-concurrency APIs, LLM/SSE streaming, microservices | Enterprise JVM microservices |

---

## 9. Final Real-Time Project

Below are **two cohesive production implementations** of an **E-Commerce Order & Inventory Service**:
1. **Runnable Flask + SQLAlchemy (SQLite in-memory) Service** — executes standalone with `flask.test_client()` right now!
2. **Production Django + DRF Reference Blueprint** (`models.py`, `serializers.py`, `views.py`, `admin.py`, `urls.py`) demonstrating `select_related`, `prefetch_related`, `F()` atomic stock decrement, `@transaction.atomic`, and `ModelViewSet`.

### Part A: Complete Runnable Flask App Factory + Blueprints + SQLAlchemy Service

```python
"""
Runnable Flask App Factory + Blueprints + SQLAlchemy 2.0 Inventory Service
Requires: pip install flask sqlalchemy
Run: python 17_project_flask_inventory.py
"""

from datetime import datetime, timezone
from decimal import Decimal
from flask import Blueprint, Flask, jsonify, request
from sqlalchemy import CheckConstraint, ForeignKey, Numeric, String, create_engine, select
from sqlalchemy.orm import DeclarativeBase, Mapped, Session, mapped_column, relationship, sessionmaker


# ==============================================================================
# 1. SQLALCHEMY MODELS
# ==============================================================================
class Base(DeclarativeBase):
    pass


class SkuItem(Base):
    __tablename__ = "sku_items"
    __table_args__ = (CheckConstraint("stock >= 0", name="ck_stock_non_negative"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    sku: Mapped[str] = mapped_column(String(32), unique=True, index=True)
    unit_price: Mapped[Decimal] = mapped_column(Numeric(10, 2))
    stock: Mapped[int] = mapped_column(default=0)


class OrderRecord(Base):
    __tablename__ = "order_records"

    id: Mapped[int] = mapped_column(primary_key=True)
    sku_id: Mapped[int] = mapped_column(ForeignKey("sku_items.id"))
    quantity: Mapped[int]
    total_amount: Mapped[Decimal] = mapped_column(Numeric(12, 2))
    created_at: Mapped[datetime] = mapped_column(default=lambda: datetime.now(timezone.utc))

    sku_item: Mapped[SkuItem] = relationship()


# ==============================================================================
# 2. BLUEPRINT ROUTES
# ==============================================================================
inventory_bp = Blueprint("inventory", __name__, url_prefix="/api/v1")


@inventory_bp.post("/skus")
def create_sku():
    data = request.get_json(force=True)
    SessionLocal: sessionmaker[Session] = inventory_bp.session_factory  # type: ignore[attr-defined]
    with SessionLocal() as session:
        item = SkuItem(sku=data["sku"], unit_price=Decimal(str(data["unit_price"])), stock=int(data["stock"]))
        session.add(item)
        session.commit()
        return jsonify({"id": item.id, "sku": item.sku, "stock": item.stock}), 201


@inventory_bp.post("/orders")
def place_order():
    data = request.get_json(force=True)
    sku_code = data["sku"]
    qty = int(data["quantity"])
    if qty <= 0:
        return jsonify({"error": "quantity must be > 0"}), 400

    SessionLocal: sessionmaker[Session] = inventory_bp.session_factory  # type: ignore[attr-defined]
    with SessionLocal() as session:
        with session.begin():
            item = session.scalar(select(SkuItem).where(SkuItem.sku == sku_code).with_for_update())
            if item is None:
                return jsonify({"error": "SKU not found"}), 404
            if item.stock < qty:
                return jsonify({"error": "Insufficient stock", "available": item.stock}), 409

            item.stock -= qty
            order = OrderRecord(
                sku_id=item.id,
                quantity=qty,
                total_amount=item.unit_price * qty,
            )
            session.add(order)
        return jsonify(
            {
                "order_id": order.id,
                "sku": sku_code,
                "quantity": order.quantity,
                "total_amount": str(order.total_amount),
                "remaining_stock": item.stock,
            }
        ), 201


# ==============================================================================
# 3. APPLICATION FACTORY
# ==============================================================================
def create_app(db_url: str = "sqlite:///:memory:") -> Flask:
    app = Flask(__name__)
    engine = create_engine(db_url, echo=False)
    Base.metadata.create_all(engine)

    inventory_bp.session_factory = sessionmaker(bind=engine, expire_on_commit=False)  # type: ignore[attr-defined]
    app.register_blueprint(inventory_bp)
    return app


if __name__ == "__main__":
    app = create_app()
    with app.test_client() as client:
        r1 = client.post("/api/v1/skus", json={"sku": "LAPTOP-PRO", "unit_price": "1299.00", "stock": 5})
        print("Created SKU:", r1.status_code, r1.get_json())

        r2 = client.post("/api/v1/orders", json={"sku": "LAPTOP-PRO", "quantity": 2})
        print("Placed Order:", r2.status_code, r2.get_json())

        r3 = client.post("/api/v1/orders", json={"sku": "LAPTOP-PRO", "quantity": 10})
        print("Over-order rejected:", r3.status_code, r3.get_json())
```

### Part B: Production Django + DRF Reference Blueprint (`models.py`, `serializers.py`, `views.py`, `admin.py`, `urls.py`)

```python
# ==================== inventory/models.py ====================
from django.db import models


class Category(models.Model):
    name = models.CharField(max_length=80, unique=True)

    def __str__(self) -> str:
        return self.name


class Product(models.Model):
    sku = models.CharField(max_length=32, unique=True, db_index=True)
    name = models.CharField(max_length=150)
    category = models.ForeignKey(Category, on_delete=models.PROTECT, related_name="products")
    price = models.DecimalField(max_digits=10, decimal_places=2)
    stock = models.PositiveIntegerField(default=0)


class Order(models.Model):
    customer_email = models.EmailField(db_index=True)
    created_at = models.DateTimeField(auto_now_add=True)
    products = models.ManyToManyField(Product, related_name="orders")


# ==================== inventory/serializers.py ====================
from rest_framework import serializers


class ProductSerializer(serializers.ModelSerializer):
    category_name = serializers.CharField(source="category.name", read_only=True)

    class Meta:
        model = Product
        fields = ["id", "sku", "name", "category", "category_name", "price", "stock"]


class OrderSerializer(serializers.ModelSerializer):
    products = ProductSerializer(many=True, read_only=True)

    class Meta:
        model = Order
        fields = ["id", "customer_email", "created_at", "products"]


# ==================== inventory/views.py ====================
from django.db import transaction
from django.db.models import F
from rest_framework import status, viewsets
from rest_framework.decorators import action
from rest_framework.response import Response


class ProductViewSet(viewsets.ModelViewSet):
    # select_related prevents N+1 queries when serializing category.name!
    queryset = Product.objects.select_related("category").order_by("id")
    serializer_class = ProductSerializer

    @action(detail=True, methods=["post"])
    @transaction.atomic
    def reserve(self, request, pk=None):
        qty = int(request.data.get("quantity", 1))
        # Atomic SQL UPDATE: UPDATE inventory_product SET stock = stock - qty WHERE id=pk AND stock >= qty
        updated = Product.objects.filter(pk=pk, stock__gte=qty).update(stock=F("stock") - qty)
        if not updated:
            return Response({"error": "Insufficient stock"}, status=status.HTTP_409_CONFLICT)
        return Response({"reserved": qty}, status=status.HTTP_200_OK)


class OrderViewSet(viewsets.ReadOnlyModelViewSet):
    # prefetch_related fetches ManyToMany products + their categories in 2 batch queries!
    queryset = Order.objects.prefetch_related("products__category").order_by("-created_at")
    serializer_class = OrderSerializer


# ==================== inventory/admin.py ====================
from django.contrib import admin


@admin.register(Product)
class ProductAdmin(admin.ModelAdmin):
    list_display = ("sku", "name", "category", "price", "stock")
    list_select_related = ("category",)  # Prevents N+1 in Django Admin list view!
    search_fields = ("sku", "name")


# ==================== inventory/urls.py ====================
from django.urls import include, path
from rest_framework.routers import DefaultRouter

router = DefaultRouter()
router.register("products", ProductViewSet, basename="product")
router.register("orders", OrderViewSet, basename="order")

urlpatterns = [
    path("api/v1/", include(router.urls)),
]
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 16: FastAPI](16_fastapi_production_apis.md) | [Module 18: Databases & Redis ➡️](18_databases_sqlalchemy_alembic_and_redis.md) |
| :--- | :---: | ---: |


---

## Part II: Deep Technical Internals, Reference Tables & Production Engineering

### 5. WSGI (PEP 3333) & ASGI Internals

Both Flask (WSGI by default) and Django (WSGI or ASGI) sit on top of Python's web server gateway interfaces. Understanding the exact wire contract prevents subtle memory leaks, streaming bugs, and thread/event-loop starvation.

#### 5.1 PEP 3333 WSGI Contract
A WSGI application is any Python callable with signature `app(environ: dict, start_response: Callable) -> Iterable[bytes]`:
1. **`environ`**: A `dict` containing CGI-style keys (`REQUEST_METHOD`, `PATH_INFO`, `QUERY_STRING`, `SERVER_NAME`, `SERVER_PORT`) plus `wsgi.input` (a binary stream for the request body), `wsgi.errors`, `wsgi.version`, `wsgi.url_scheme`, `wsgi.multithread`, and `wsgi.multiprocess`.
2. **`start_response(status, response_headers, exc_info=None)`**: Called **before** yielding the first non-empty `bytes` chunk. `status` is `"200 OK"`, and `response_headers` is a `list[tuple[str, str]]`.
3. **Return Value & `.close()`**: The callable returns an iterable of `bytes` (e.g., `[b"hello"]` or a generator). Per PEP 3333, if the returned iterable has a `.close()` method, the WSGI server **must** call it when the response finishes (even on client disconnect)—this is how Flask's `ClosingIterator` triggers `teardown_request` and `teardown_appcontext`.

#### 5.2 Werkzeug `LocalProxy` & `ContextVar` Stack
In Flask 2.2+, `flask.request`, `flask.session`, `flask.current_app`, and `flask.g` are `werkzeug.local.LocalProxy` objects backed by Python's `contextvars.ContextVar` (replacing older `threading.get_ident()` locals so async routes work safely across `await` boundaries):
- **`AppContext`** (`_cv_app`): Holds `app` (`current_app`) and `g` (per-context scratchpad). Pushed automatically on request or manually via `with app.app_context():` in CLI scripts/Celery tasks.
- **`RequestContext`** (`_cv_request`): Holds `request` and `session`. Pushing a `RequestContext` automatically pushes an `AppContext` if none is active.
- **Teardown Guarantee**: `app.teardown_appcontext` functions run in **reverse registration order** inside a `finally` block when the `AppContext` pops, receiving `exc: BaseException | None`.

#### 5.3 Django MTV Request Lifecycle & Middleware Onion
1. **ASGI/WSGI Entry**: `WSGIHandler.__call__` or `ASGIHandler.__call__` converts raw server state into `HttpRequest` / `ASGIRequest`.
2. **Middleware Onion (Outside-In -> View -> Inside-Out)**:
   - Modern Django middleware (`def middleware(get_response):`) wraps `get_response`.
   - `SecurityMiddleware` -> `SessionMiddleware` -> `CommonMiddleware` -> `CsrfViewMiddleware` -> `AuthenticationMiddleware` -> `MessageMiddleware`.
   - Exceptions raised in a view are caught by `convert_exception_to_response`, passing through `process_exception` hooks in reverse order.
3. **URL Resolution**: `URLResolver` walks `urlpatterns` sequentially using compiled regex (`path()` / `re_path()`), populating `request.resolver_match`.
4. **Database Connection Lifecycle**: Django opens a DB connection lazily on the first query and closes/checks `CONN_MAX_AGE` via the `request_finished` signal.

#### 5.4 Django `QuerySet` Lazy Compilation & Evaluation Triggers
A `QuerySet` is an immutable, lazy AST (`django.db.models.sql.Query`) that **does not hit the database** when constructed or chained (`.filter()`, `.exclude()`, `.annotate()`, `.order_by()`). Each method clones the `QuerySet` and mutates the internal `Query` AST.

Evaluation occurs **only** when:
- Iterating (`for row in qs:`)
- Slicing with a step (`qs[::2]`) or indexing (`qs[0]`—triggers `LIMIT 1`)
- Calling `len(qs)`, `list(qs)`, `bool(qs)`, `repr(qs)`
- Calling terminal methods: `.get()`, `.first()`, `.last()`, `.exists()`, `.count()`, `.aggregate()`, `.update()`, `.delete()`

---

### 6. Complete API & Configuration Reference Tables

#### 6.1 Flask Production Configuration & Extension Reference

| Setting / Symbol | Default | Production Recommendation | Technical Mechanism / Failure Mode |
| :--- | :--- | :--- | :--- |
| `SECRET_KEY` | `None` | 32+ byte CSPRNG from env/vault | Signs `session` cookie via `itsdangerous.URLSafeTimedSerializer` (HMAC-SHA1/SHA256). `None` disables sessions. |
| `SESSION_COOKIE_HTTPONLY` | `True` | `True` | Blocks `document.cookie` JS access, mitigating session theft via XSS. |
| `SESSION_COOKIE_SECURE` | `False` | `True` (HTTPS) | Prevents cookie transmission over plaintext HTTP. |
| `SESSION_COOKIE_SAMESITE` | `None` | `"Lax"` or `"Strict"` | Mitigates CSRF on cross-site top-level POSTs. |
| `MAX_CONTENT_LENGTH` | `None` | e.g. `16 * 1024 * 1024` | Aborts with `413 Request Entity Too Large` before buffering huge uploads into RAM. |
| `PROPAGATE_EXCEPTIONS` | `None` | `False` (let errorhandlers run) | When `True`, bypasses `@app.errorhandler(500)` and bubbles raw exceptions to WSGI server. |
| `SQLALCHEMY_ENGINE_OPTIONS` | `{}` | `{"pool_pre_ping": True, "pool_recycle": 1800}` | Prevents `MySQL server has gone away` / stale TCP sockets after idle timeouts. |
| `ProxyFix(app, x_for=1, x_proto=1)` | Disabled | Exact hop count behind Nginx/ALB | Rewrites `REMOTE_ADDR` and `wsgi.url_scheme` from `X-Forwarded-*`. Never trust `x_for` > actual proxy count (IP spoofing). |

#### 6.2 Django `settings.py` & ORM Performance Reference

| Setting / API | Purpose | Production Value / Pattern | Pitfall if Misconfigured |
| :--- | :--- | :--- | :--- |
| `DEBUG` | Detailed tracebacks & SQL log | `False` | `DEBUG=True` leaks `settings.py` secrets in 500 pages AND stores every SQL query in `connection.queries` (unbounded RAM leak). |
| `ALLOWED_HOSTS` | Host header validation | Exact domain list `[".example.com"]` | `["*"]` enables HTTP Host header poisoning (password reset link hijacking). |
| `CONN_MAX_AGE` | Persistent DB connection TTL (sec) | `60`–`300` (or `0` with PgBouncer) | `None` (infinite) leaks connections on DB failover; `0` without pooler adds TCP+TLS+auth handshake per request. |
| `CONN_HEALTH_CHECKS` | Ping DB before reusing persistent conn | `True` (Django 4.1+) | Without it, stale pooled connections fail mid-request with `InterfaceError`. |
| `ATOMIC_REQUESTS` | Wrap every view in `transaction.atomic()` | `False` (prefer explicit `@transaction.atomic`) | `True` holds DB locks during slow external HTTP calls or streaming responses. |
| `select_related(*fields)` | SQL `JOIN` for `ForeignKey`/`OneToOne` | Always use for forward/1:1 relations in lists | Omitting causes $1 + N$ queries; using on wide nullable chains creates huge Cartesian result sets. |
| `prefetch_related(*lookups)` | Separate `WHERE id IN (...)` query + Python join | Use for `ManyToMany` and reverse `ForeignKey` | Without `Prefetch(queryset=...)`, loads all columns/rows of related table into RAM. |
| `qs.iterator(chunk_size=2000)` | Server-side cursor / chunked streaming | Use for batch exports > 10k rows | Standard `for x in qs:` caches all model instances in `qs._result_cache` -> OOM. |
| `qs.only()` / `qs.defer()` | Column projection | Narrow wide `TextField`/JSON columns | Accessing a deferred field later triggers a synchronous lazy query per row ($N+1$!). |
| `F("col") + 1` | SQL-side atomic expression | Counters, inventory, timestamps | Python `obj.col += 1; obj.save()` suffers lost-update race conditions. |

#### 6.3 Django REST Framework (DRF) Lifecycle & Security Reference

| Component | Key Methods / Attributes | Execution Order / Behavior |
| :--- | :--- | :--- |
| `APIView.dispatch()` | `initial()` -> handler -> `finalize_response()` | Runs `perform_authentication`, `check_permissions`, `check_throttles` **before** view method. |
| `Serializer.is_valid(raise_exception=True)` | `to_internal_value()` -> `run_validators()` -> `validate_<field>()` -> `validate()` | Populates `validated_data` or raises `ValidationError` (HTTP 400). Never access `.data` before `.save()` if write-only fields differ. |
| `ModelViewSet` | `list`, `create`, `retrieve`, `update`, `partial_update`, `destroy` | Override `get_queryset()` for tenant isolation; override `get_serializer_class()` for read vs write schemas. |
| `DefaultRouter` | `register(prefix, viewset, basename)` | Auto-generates `^prefix/$` (`-list`) and `^prefix/(?P<pk>[^/.]+)/$` (`-detail`) plus `@action` routes. |

---

### 7. Edge-Case Labs: Subtle Framework Traps

#### Lab 7.1: WSGI `ClosingIterator` & Generator Resource Leaks
If a Flask/WSGI route returns a generator (`yield`), the view function **returns immediately** before the body is consumed. If you open a file or DB cursor inside `with` in the view function, it closes *before* the first chunk is sent unless the `with` block is **inside** the generator or registered via `stream_with_context`.

#### Lab 7.2: Django `QuerySet` Boolean & Slicing Traps
- `if qs:` evaluates **the entire `QuerySet`** (fetching all rows into `_result_cache`) just to check non-emptiness! Always use `if qs.exists():` (executes `SELECT 1 ... LIMIT 1`).
- `qs.count()` executes `SELECT COUNT(*)`, whereas `len(qs)` fetches every row into Python memory.
- `qs[5]` executes `LIMIT 1 OFFSET 5` and hits the DB; `qs[:5]` returns a new unevaluated `QuerySet` with `LIMIT 5`.

#### Lab 7.3: Django `transaction.on_commit()` vs Immediate Side Effects
Enqueueing a Celery task or sending a webhook *inside* `@transaction.atomic` before commit causes a classic race condition: the worker picks up the task **before** PostgreSQL commits the transaction, queries the DB, and gets `DoesNotExist`. Always wrap side effects in `transaction.on_commit(lambda: my_task.delay(obj.id))`.

#### Lab 7.4: `sync_to_async(thread_sensitive=True)` Deadlocks in Django ASGI
In Django ASGI, `thread_sensitive=True` (the default) routes all sync calls to a **single** shared thread-pool thread per event loop/context to preserve thread-local DB connections. Calling an async function that calls a `thread_sensitive=True` sync function that *nestedly* calls `async_to_sync` can deadlock that single thread. Keep DB work in `async` ORM methods (`aget`, `acreate`, `aiterator`) or isolate sync blocks cleanly.

---

### 8. Production War Room: 6 Post-Mortem RCAs

#### RCA-1: The `DEBUG=True` Memory Leak (Django)
- **Symptom**: Gunicorn workers slowly climbed from 180 MB to 4 GB RSS over 6 hours, then got OOM-killed (`SIGKILL`).
- **Root Cause**: A staging config flag left `DEBUG=True` on a worker tier. Django's `CursorWrapper` appends every executed SQL statement and timing to `django.db.connection.queries` in memory. Long-running management commands and high-RPS workers accumulated millions of query strings.
- **Fix**: Enforced `DEBUG = False` via startup assertion in `wsgi.py`/`asgi.py`; added RSS `max_requests = 2000` + `max_requests_jitter = 200` to Gunicorn as a defense-in-depth circuit breaker.

#### RCA-2: `ProxyFix` IP Spoofing Bypassed Rate Limiting (Flask)
- **Symptom**: Attacker bypassed IP-based rate limiting on `/api/login` by sending `X-Forwarded-For: 1.2.3.4` with a random IP on every request.
- **Root Cause**: `ProxyFix(app, x_for=2)` was configured when there was only **1** reverse proxy (ALB). The app trusted the second-to-last IP in `X-Forwarded-For`, which was client-controlled.
- **Fix**: Set `x_for=1` matching the exact single ALB hop, and stripped untrusted forwarding headers at the edge.

#### RCA-3: Celery Task `DoesNotExist` Under High Load (Django)
- **Symptom**: 3% of order-confirmation emails failed with `Order.DoesNotExist` in Celery, even though the HTTP `POST /orders` returned `201 Created`.
- **Root Cause**: `send_confirmation.delay(order.id)` was called inside `with transaction.atomic():`. Under DB load, the commit took 40ms, while Celery dequeued and queried the read-committed DB in 8ms.
- **Fix**: Moved dispatch to `transaction.on_commit(lambda: send_confirmation.delay(order.id))`.

#### RCA-4: `UnboundLocalError` / Cross-Request Data Bleed via Mutable Default (Flask)
- **Symptom**: Users intermittently saw another user's cached permissions in `/api/me`.
- **Root Cause**: A helper attached a module-level dict `CACHE = {}` or mutable default argument `def get_perms(user, ctx={}):` instead of storing per-request state on `flask.g`.
- **Fix**: Moved request-scoped memoization onto `flask.g` (which is bound to `AppContext` and garbage-collected on teardown).

#### RCA-5: `select_related` Cartesian Explosion & OOM (Django)
- **Symptom**: An admin/API endpoint timed out (504) with 100% CPU and 2 GB RAM spike on a single request.
- **Root Cause**: A developer chained `prefetch_related` with 4 deep nested `ManyToMany` relations without `Prefetch(..., queryset=...)` filtering, plus `Serializer` instantiated `ModelSerializer` for 50,000 nested objects.
- **Fix**: Added cursor pagination (`PageNumberPagination` -> `CursorPagination`), replaced deep `ModelSerializer` nesting with lightweight `Serializer` projections, and used `.only()` inside `Prefetch()`.

#### RCA-6: CSRF Token Validation Failure Behind Multi-Domain CDN (Django)
- **Symptom**: All `POST` requests returned `403 Forbidden: CSRF verification failed. Origin checking failed`.
- **Root Cause**: Django 4.0+ enforces `Origin` header matching against `CSRF_TRUSTED_ORIGINS` for HTTPS requests. The CDN terminated TLS and forwarded `Host: internal.app` while the browser sent `Origin: https://app.example.com`.
- **Fix**: Added `"https://app.example.com"` to `CSRF_TRUSTED_ORIGINS` and configured `SECURE_PROXY_SSL_HEADER = ("HTTP_X_FORWARDED_PROTO", "https")`.

---

### 9. Deep-Dive Technical Scenarios (Scenarios 1–7)

Each scenario below is self-contained, runnable with Python's standard library (or minimal in-process mocks where noted), and heavily commented to illustrate exact framework mechanics.

#### Scenario 1: Raw PEP 3333 WSGI Server + Middleware + `ClosingIterator`
Demonstrates the exact WSGI protocol: `environ`, `start_response`, `write()`, and guaranteed `.close()` teardown even when a generator aborts early.

```python
from __future__ import annotations

import io
from typing import Callable, Iterable, Iterator


class ClosingResourceIterator:
    """Mimics Werkzeug's ClosingIterator: guarantees .close() runs after streaming."""

    def __init__(self, iterable: Iterable[bytes], on_close: Callable[[], None]) -> None:
        self._iter: Iterator[bytes] = iter(iterable)
        self._on_close = on_close
        self._closed = False

    def __iter__(self) -> Iterator[bytes]:
        return self

    def __next__(self) -> bytes:
        return next(self._iter)

    def close(self) -> None:
        if not self._closed:
            self._closed = True
            self._on_close()


def timing_wsgi_middleware(app: Callable) -> Callable:
    """Pure PEP 3333 middleware injecting X-Middleware-Checked header."""

    def wrapped(environ: dict, start_response: Callable) -> Iterable[bytes]:
        def custom_start_response(status: str, headers: list[tuple[str, str]], exc_info=None):
            headers.append(("X-Middleware-Checked", "true"))
            return start_response(status, headers, exc_info)

        return app(environ, custom_start_response)

    return wrapped


def wsgi_app(environ: dict, start_response: Callable) -> Iterable[bytes]:
    teardown_log: list[str] = environ["teardown_log"]
    path = environ.get("PATH_INFO", "/")

    if path == "/stream":
        start_response("200 OK", [("Content-Type", "text/plain")])

        def gen() -> Iterator[bytes]:
            yield b"chunk-1\n"
            yield b"chunk-2\n"

        # PEP 3333 requires the server to call .close() on the returned iterable
        return ClosingResourceIterator(
            gen(), on_close=lambda: teardown_log.append("db_session_closed")
        )

    start_response("404 Not Found", [("Content-Type", "text/plain")])
    return [b"Not Found"]


def run_wsgi_request(app: Callable, path: str) -> tuple[str, list[tuple[str, str]], bytes, list[str]]:
    """Minimal compliant WSGI server harness."""
    teardown_log: list[str] = []
    environ = {
        "REQUEST_METHOD": "GET",
        "PATH_INFO": path,
        "QUERY_STRING": "",
        "SERVER_NAME": "localhost",
        "SERVER_PORT": "8000",
        "wsgi.version": (1, 0),
        "wsgi.url_scheme": "http",
        "wsgi.input": io.BytesIO(b""),
        "wsgi.errors": io.StringIO(),
        "wsgi.multithread": True,
        "wsgi.multiprocess": False,
        "teardown_log": teardown_log,
    }
    captured_status = ""
    captured_headers: list[tuple[str, str]] = []

    def start_response(status: str, headers: list[tuple[str, str]], exc_info=None):
        nonlocal captured_status, captured_headers
        captured_status = status
        captured_headers = list(headers)
        return lambda _b: None  # Legacy write() callable per PEP 3333

    result = app(environ, start_response)
    body = bytearray()
    try:
        for chunk in result:
            body.extend(chunk)
    finally:
        if hasattr(result, "close"):
            result.close()
    return captured_status, captured_headers, bytes(body), teardown_log


if __name__ == "__main__":
    app = timing_wsgi_middleware(wsgi_app)
    status, headers, body, log = run_wsgi_request(app, "/stream")
    print("Scenario 1 ->", status, headers, body, log)
```

#### Scenario 2: Implementing `ContextVar`-Backed `LocalProxy` (How Flask `request` & `g` Work)
Shows how `contextvars.ContextVar` + `__getattr__` proxy objects isolate state across concurrent async tasks without thread-local corruption.

```python
from __future__ import annotations

import asyncio
from contextvars import ContextVar
from typing import Any, Callable, Generic, TypeVar

T = TypeVar("T")
_cv_request: ContextVar[dict[str, Any] | None] = ContextVar("cv_request", default=None)


class LocalProxy(Generic[T]):
    """Minimal replica of werkzeug.local.LocalProxy forwarding attribute/item access."""

    def __init__(self, getter: Callable[[], T]) -> None:
        object.__setattr__(self, "_getter", getter)

    def _get_current_object(self) -> T:
        return object.__getattribute__(self, "_getter")()

    def __getitem__(self, key: str) -> Any:
        return self._get_current_object()[key]  # type: ignore[index]

    def __setitem__(self, key: str, value: Any) -> None:
        self._get_current_object()[key] = value  # type: ignore[index]

    def __repr__(self) -> str:
        return repr(self._get_current_object())


def _get_req() -> dict[str, Any]:
    val = _cv_request.get()
    if val is None:
        raise RuntimeError("Working outside of request context")
    return val


current_request: LocalProxy[dict[str, Any]] = LocalProxy(_get_req)


async def handle_simulated_request(req_id: str, delay: float) -> str:
    # Each asyncio.Task gets its own ContextVar copy; token.reset() pops cleanly.
    token = _cv_request.set({"id": req_id, "user": f"user-{req_id}"})
    try:
        await asyncio.sleep(delay)  # Yield control to other concurrent requests
        return f"seen={current_request['id']} user={current_request['user']}"
    finally:
        _cv_request.reset(token)


async def scenario_2_main() -> None:
    results = await asyncio.gather(
        handle_simulated_request("A", 0.03),
        handle_simulated_request("B", 0.01),
    )
    print("Scenario 2 ->", results)


if __name__ == "__main__":
    asyncio.run(scenario_2_main())
```

#### Scenario 3: Flask Blueprints, App Factory & Per-Request DB Session Teardown
Demonstrates clean separation of concerns with Blueprints, `g` lazy connection attachment, and guaranteed `teardown_appcontext` rollback/close.

```python
from __future__ import annotations

import sqlite3
from dataclasses import dataclass, field


@dataclass
class MiniAppContext:
    g: dict = field(default_factory=dict)
    teardowns: list = field(default_factory=list)


class MiniFlaskWithTeardown:
    """Illustrates Flask's Blueprint routing + teardown_appcontext lifecycle."""

    def __init__(self) -> None:
        self.routes: dict[str, object] = {}
        self.teardown_funcs: list = []

    def register_blueprint(self, prefix: str, routes: dict[str, object]) -> None:
        for sub_path, handler in routes.items():
            self.routes[f"{prefix}{sub_path}"] = handler

    def teardown_appcontext(self, fn):
        self.teardown_funcs.append(fn)
        return fn

    def dispatch(self, path: str, fail: bool = False) -> str:
        ctx = MiniAppContext()
        exc: BaseException | None = None
        try:
            handler = self.routes[path]
            return handler(ctx.g, fail)  # type: ignore[operator]
        except BaseException as err:
            exc = err
            raise
        finally:
            # Flask runs teardowns in reverse registration order
            for fn in reversed(self.teardown_funcs):
                fn(ctx.g, exc)


def get_db(g: dict) -> sqlite3.Connection:
    if "db" not in g:
        conn = sqlite3.connect(":memory:")
        conn.execute("CREATE TABLE IF NOT EXISTS audit (msg TEXT)")
        g["db"] = conn
    return g["db"]


def build_app() -> MiniFlaskWithTeardown:
    app = MiniFlaskWithTeardown()

    @app.teardown_appcontext
    def close_db(g: dict, exc: BaseException | None) -> None:
        db: sqlite3.Connection | None = g.pop("db", None)
        if db is not None:
            if exc is not None:
                db.rollback()
            else:
                db.commit()
            db.close()

    def create_audit(g: dict, fail: bool) -> str:
        db = get_db(g)
        db.execute("INSERT INTO audit VALUES ('login')")
        if fail:
            raise RuntimeError("Simulated view crash")
        return "201 Created"

    app.register_blueprint("/api/v1", {"/audit": create_audit})
    return app


if __name__ == "__main__":
    app = build_app()
    print("Scenario 3 (ok) ->", app.dispatch("/api/v1/audit", fail=False))
    try:
        app.dispatch("/api/v1/audit", fail=True)
    except RuntimeError as e:
        print("Scenario 3 (rolled back & closed on error) ->", e)
```

#### Scenario 4: Django-Style Lazy `QuerySet` AST Compilation (`filter`, `select_related`, `LIMIT`)
Models how Django's `QuerySet` builds an immutable query AST and compiles SQL only when evaluated.

```python
from __future__ import annotations

from copy import deepcopy
from dataclasses import dataclass, field


@dataclass
class QueryAST:
    table: str
    joins: list[str] = field(default_factory=list)
    wheres: list[tuple[str, object]] = field(default_factory=list)
    limit: int | None = None


class LazyQuerySet:
    """Demonstrates Django QuerySet immutability and deferred SQL compilation."""

    def __init__(self, table: str, _ast: QueryAST | None = None) -> None:
        self._ast = _ast or QueryAST(table=table)
        self._result_cache: list[str] | None = None

    def _clone(self) -> LazyQuerySet:
        return LazyQuerySet(self._ast.table, deepcopy(self._ast))

    def filter(self, **kwargs: object) -> LazyQuerySet:
        clone = self._clone()
        for k, v in kwargs.items():
            clone._ast.wheres.append((k, v))
        return clone

    def select_related(self, relation: str) -> LazyQuerySet:
        clone = self._clone()
        clone._ast.joins.append(relation)
        return clone

    def __getitem__(self, item: slice) -> LazyQuerySet:
        clone = self._clone()
        clone._ast.limit = item.stop
        return clone

    def to_sql(self) -> tuple[str, list[object]]:
        sql = f"SELECT * FROM {self._ast.table}"
        for rel in self._ast.joins:
            sql += f" INNER JOIN {rel} ON {self._ast.table}.{rel}_id = {rel}.id"
        params: list[object] = []
        if self._ast.wheres:
            clauses = []
            for col, val in self._ast.wheres:
                clauses.append(f"{col} = ?")
                params.append(val)
            sql += " WHERE " + " AND ".join(clauses)
        if self._ast.limit is not None:
            sql += f" LIMIT {self._ast.limit}"
        return sql, params

    def evaluate(self) -> list[str]:
        if self._result_cache is None:
            sql, params = self.to_sql()
            self._result_cache = [f"EXECUTED: {sql} | params={params}"]
        return self._result_cache


if __name__ == "__main__":
    base_qs = LazyQuerySet("orders")
    filtered = base_qs.select_related("customer").filter(status="PAID")[:10]
    # Note: base_qs is untouched (immutability!)
    print("Scenario 4 (base) ->", base_qs.to_sql())
    print("Scenario 4 (eval) ->", filtered.evaluate())
```

#### Scenario 5: `select_related` (SQL JOIN) vs `prefetch_related` (2nd `IN` Query + Python Stitching)
Executes real SQLite queries to contrast the $1+N$ disaster against `select_related` (1 query) and `prefetch_related` (2 queries).

```python
from __future__ import annotations

import sqlite3


def setup_db() -> sqlite3.Connection:
    conn = sqlite3.connect(":memory:")
    conn.executescript(
        """
        CREATE TABLE author (id INTEGER PRIMARY KEY, name TEXT);
        CREATE TABLE book (id INTEGER PRIMARY KEY, title TEXT, author_id INTEGER);
        CREATE TABLE tag (id INTEGER PRIMARY KEY, label TEXT);
        CREATE TABLE book_tag (book_id INTEGER, tag_id INTEGER);

        INSERT INTO author VALUES (1, 'Ada'), (2, 'Grace');
        INSERT INTO book VALUES (10, 'Analytical Engine', 1), (11, 'Compilers', 2);
        INSERT INTO tag VALUES (100, 'math'), (101, 'systems');
        INSERT INTO book_tag VALUES (10, 100), (11, 101), (11, 100);
        """
    )
    return conn


def run_select_related(conn: sqlite3.Connection) -> tuple[int, list[tuple]]:
    # 1 query: SQL JOIN fetches book + author in a single round-trip
    rows = conn.execute(
        "SELECT book.id, book.title, author.name FROM book INNER JOIN author ON book.author_id = author.id"
    ).fetchall()
    return 1, rows


def run_prefetch_related(conn: sqlite3.Connection) -> tuple[int, dict[int, list[str]]]:
    # Query 1: Fetch primary books
    books = conn.execute("SELECT id, title FROM book").fetchall()
    book_ids = [b[0] for b in books]
    placeholders = ",".join("?" for _ in book_ids)
    # Query 2: Batch fetch all M2M tags via WHERE book_id IN (...)
    tag_rows = conn.execute(
        f"""
        SELECT bt.book_id, t.label
        FROM book_tag bt
        INNER JOIN tag t ON t.id = bt.tag_id
        WHERE bt.book_id IN ({placeholders})
        """,
        book_ids,
    ).fetchall()
    # Python-side stitching (exactly what Django's prefetch_one_level does)
    stitched: dict[int, list[str]] = {bid: [] for bid in book_ids}
    for bid, label in tag_rows:
        stitched[bid].append(label)
    return 2, stitched


if __name__ == "__main__":
    c = setup_db()
    print("Scenario 5 select_related ->", run_select_related(c))
    print("Scenario 5 prefetch_related ->", run_prefetch_related(c))
```

#### Scenario 6: Atomic `F()` / `Q()` Expressions vs Lost-Update Race Condition
Demonstrates why Python-side `stock -= 1` loses updates under concurrency, while SQL-side `SET stock = stock - 1 WHERE stock >= 1` is atomic.

```python
from __future__ import annotations

import sqlite3
from concurrent.futures import ThreadPoolExecutor


def test_atomic_f_expression() -> None:
    conn = sqlite3.connect(":memory:", check_same_thread=False)
    conn.execute("CREATE TABLE sku (id INTEGER PRIMARY KEY, stock INTEGER)")
    conn.execute("INSERT INTO sku VALUES (1, 10)")
    conn.commit()

    def reserve_atomic() -> bool:
        # Equivalent to Django: Sku.objects.filter(id=1, stock__gte=1).update(stock=F("stock") - 1)
        cur = conn.execute("UPDATE sku SET stock = stock - 1 WHERE id = 1 AND stock >= 1")
        conn.commit()
        return cur.rowcount == 1

    with ThreadPoolExecutor(max_workers=8) as pool:
        outcomes = list(pool.map(lambda _: reserve_atomic(), range(15)))

    remaining = conn.execute("SELECT stock FROM sku WHERE id = 1").fetchone()[0]
    print(f"Scenario 6 -> succeeded={sum(outcomes)} failed={outcomes.count(False)} remaining={remaining}")
    assert sum(outcomes) == 10 and remaining == 0


if __name__ == "__main__":
    test_atomic_f_expression()
```

#### Scenario 7: Security Internals — Masked CSRF Token (BREACH Mitigation) & XSS Auto-Escaping
Shows how Django masks CSRF tokens per-response using a one-time pad (`XOR`) so gzipped HTTP responses cannot leak the secret via BREACH, plus safe HTML escaping.

```python
from __future__ import annotations

import html
import secrets


def mask_csrf_secret(secret: bytes) -> bytes:
    """Django's _mask_cipher_secret: prepends a random mask and XORs the secret."""
    mask = secrets.token_bytes(len(secret))
    cipher = bytes(a ^ b for a, b in zip(secret, mask))
    return mask + cipher


def unmask_csrf_token(masked: bytes) -> bytes:
    half = len(masked) // 2
    mask, cipher = masked[:half], masked[half:]
    return bytes(a ^ b for a, b in zip(cipher, mask))


def safe_render_comment(username: str, bio: str) -> str:
    """Mimics Django template auto-escaping / format_html()."""
    return f"<div class='user'><b>{html.escape(username)}</b>: {html.escape(bio)}</div>"


if __name__ == "__main__":
    raw_secret = secrets.token_bytes(16)
    token_1 = mask_csrf_secret(raw_secret)
    token_2 = mask_csrf_secret(raw_secret)
    assert token_1 != token_2  # Different ciphertext every response (defeats BREACH)
    assert secrets.compare_digest(unmask_csrf_token(token_1), raw_secret)
    assert secrets.compare_digest(unmask_csrf_token(token_2), raw_secret)
    print("Scenario 7 CSRF -> masked tokens differ, both unmask to raw secret.")
    print("Scenario 7 XSS  ->", safe_render_comment("<script>alert(1)</script>", "hi & bye"))
```


#### Scenario 8: Django Middleware Onion & `process_exception` Hook Execution Order
Demonstrates the exact outside-in / inside-out middleware onion and how exception hooks intercept errors in reverse order.

```python
from __future__ import annotations

from typing import Callable


def make_middleware(name: str, log: list[str], catch: bool = False) -> Callable:
    def middleware(get_response: Callable[[dict], str]) -> Callable[[dict], str]:
        def inner(request: dict) -> str:
            log.append(f"enter:{name}")
            try:
                resp = get_response(request)
                log.append(f"exit:{name}")
                return resp
            except Exception as exc:
                log.append(f"exc:{name}:{type(exc).__name__}")
                if catch:
                    return f"500 Handled by {name}"
                raise

        return inner

    return middleware


def demo_middleware_onion() -> None:
    log: list[str] = []

    def view(req: dict) -> str:
        log.append("view")
        if req.get("boom"):
            raise ValueError("Bad payload")
        return "200 OK"

    # Build onion: Security -> Auth -> View
    chain = make_middleware("Security", log, catch=True)(
        make_middleware("Auth", log, catch=False)(view)
    )
    res = chain({"boom": True})
    print("Scenario 8 ->", res, log)


if __name__ == "__main__":
    demo_middleware_onion()
```

#### Scenario 9: DRF Serializer Validation Pipeline (`to_internal_value` -> `validate_<field>` -> `validate`)
Models DRF's exact 4-stage validation lifecycle and atomic `ValidationError` aggregation.

```python
from __future__ import annotations

from dataclasses import dataclass
from decimal import Decimal
from typing import Any


class ValidationError(Exception):
    def __init__(self, errors: dict[str, list[str]]) -> None:
        self.errors = errors
        super().__init__(str(errors))


@dataclass
class OrderCreateSerializer:
    initial_data: dict[str, Any]
    validated_data: dict[str, Any] | None = None
    errors: dict[str, list[str]] | None = None

    def to_internal_value(self, data: dict[str, Any]) -> dict[str, Any]:
        errs: dict[str, list[str]] = {}
        out: dict[str, Any] = {}
        try:
            out["qty"] = int(data["qty"])
        except (KeyError, TypeError, ValueError):
            errs.setdefault("qty", []).append("Must be an integer.")
        try:
            out["unit_price"] = Decimal(str(data["unit_price"]))
        except Exception:
            errs.setdefault("unit_price", []).append("Must be a valid decimal.")
        if errs:
            raise ValidationError(errs)
        return out

    def validate_qty(self, value: int) -> int:
        if value <= 0:
            raise ValidationError({"qty": ["Quantity must be positive."]})
        return value

    def validate(self, attrs: dict[str, Any]) -> dict[str, Any]:
        if attrs["qty"] * attrs["unit_price"] > Decimal("10000.00"):
            raise ValidationError({"non_field_errors": ["Order total exceeds $10,000 limit."]})
        return attrs

    def is_valid(self, raise_exception: bool = False) -> bool:
        try:
            internal = self.to_internal_value(self.initial_data)
            internal["qty"] = self.validate_qty(internal["qty"])
            self.validated_data = self.validate(internal)
            self.errors = {}
            return True
        except ValidationError as exc:
            self.validated_data = None
            self.errors = exc.errors
            if raise_exception:
                raise
            return False


if __name__ == "__main__":
    s1 = OrderCreateSerializer({"qty": 5, "unit_price": "19.99"})
    assert s1.is_valid(raise_exception=True)
    print("Scenario 9 (valid) ->", s1.validated_data)

    s2 = OrderCreateSerializer({"qty": 1000, "unit_price": "50.00"})
    assert not s2.is_valid()
    print("Scenario 9 (invalid) ->", s2.errors)
```

#### Scenario 10: DRF `DefaultRouter` & `ModelViewSet` Dynamic `get_serializer_class` / `get_queryset`
Demonstrates tenant isolation in `get_queryset()` and switching between lightweight list serializers and full detail serializers.

```python
from __future__ import annotations

from dataclasses import dataclass


@dataclass
class FakeRequest:
    tenant_id: str
    action: str  # "list" | "retrieve" | "create"


class TenantProductViewSet:
    """Simulates DRF ModelViewSet with per-action serializer and tenant scoping."""

    records = [
        {"id": 1, "tenant": "acme", "sku": "A1", "internal_cost": 4.0},
        {"id": 2, "tenant": "globex", "sku": "G1", "internal_cost": 9.0},
    ]

    def get_queryset(self, request: FakeRequest) -> list[dict]:
        # Tenant isolation MUST live in get_queryset(), never just in list()!
        return [r for r in self.records if r["tenant"] == request.tenant_id]

    def get_serializer_class(self, action: str):
        if action == "list":
            return lambda row: {"id": row["id"], "sku": row["sku"]}
        return lambda row: dict(row)

    def dispatch(self, request: FakeRequest) -> list[dict]:
        qs = self.get_queryset(request)
        ser = self.get_serializer_class(request.action)
        return [ser(row) for row in qs]


if __name__ == "__main__":
    vs = TenantProductViewSet()
    print("Scenario 10 (list acme) ->", vs.dispatch(FakeRequest("acme", "list")))
    print("Scenario 10 (detail acme) ->", vs.dispatch(FakeRequest("acme", "retrieve")))
```

#### Scenario 11: Django `Subquery` & `OuterRef` Correlated SQL Execution
Executes a real correlated subquery in SQLite (equivalent to Django's `Order.objects.annotate(latest_note=Subquery(Note.objects.filter(order=OuterRef("pk")).order_by("-created_at").values("body")[:1]))`).

```python
from __future__ import annotations

import sqlite3


def demo_correlated_subquery() -> None:
    conn = sqlite3.connect(":memory:")
    conn.executescript(
        """
        CREATE TABLE orders (id INTEGER PRIMARY KEY, code TEXT);
        CREATE TABLE notes (id INTEGER PRIMARY KEY, order_id INTEGER, body TEXT, seq INT);
        INSERT INTO orders VALUES (1, 'ORD-100'), (2, 'ORD-200');
        INSERT INTO notes VALUES
            (1, 1, 'created', 1),
            (2, 1, 'shipped', 2),
            (3, 2, 'pending', 1);
        """
    )
    # Equivalent to Django Subquery(Note.objects.filter(order=OuterRef('pk')).order_by('-seq').values('body')[:1])
    rows = conn.execute(
        """
        SELECT o.id, o.code, (
            SELECT n.body
            FROM notes n
            WHERE n.order_id = o.id
            ORDER BY n.seq DESC
            LIMIT 1
        ) AS latest_note
        FROM orders o
        """
    ).fetchall()
    print("Scenario 11 (Subquery/OuterRef) ->", rows)


if __name__ == "__main__":
    demo_correlated_subquery()
```

#### Scenario 12: `transaction.on_commit()` Deferral Hook vs Immediate Dispatch
Proves how `on_commit` prevents background workers from reading uncommitted rows and discards callbacks if the transaction rolls back.

```python
from __future__ import annotations

from contextlib import contextmanager
from typing import Callable


class TxManager:
    def __init__(self) -> None:
        self._callbacks: list[Callable[[], None]] = []
        self._in_tx = False
        self.dispatched_jobs: list[str] = []

    def on_commit(self, fn: Callable[[], None]) -> None:
        if self._in_tx:
            self._callbacks.append(fn)
        else:
            fn()

    @contextmanager
    def atomic(self):
        self._in_tx = True
        self._callbacks.clear()
        try:
            yield
            # Commit succeeded -> flush all registered on_commit hooks
            for cb in self._callbacks:
                cb()
        except Exception:
            # Rollback -> discard all hooks so ghost jobs never fire!
            self._callbacks.clear()
            raise
        finally:
            self._in_tx = False


if __name__ == "__main__":
    tx = TxManager()
    with tx.atomic():
        tx.on_commit(lambda: tx.dispatched_jobs.append("email:order-1"))
        assert tx.dispatched_jobs == []  # Not dispatched before commit!
    assert tx.dispatched_jobs == ["email:order-1"]

    try:
        with tx.atomic():
            tx.on_commit(lambda: tx.dispatched_jobs.append("email:order-2-ghost"))
            raise RuntimeError("DB constraint error")
    except RuntimeError:
        pass
    assert tx.dispatched_jobs == ["email:order-1"]  # Ghost job was NOT dispatched!
    print("Scenario 12 ->", tx.dispatched_jobs)
```

#### Scenario 13: Django ASGI vs WSGI (`sync_to_async` Thread-Sensitive vs Async ORM)
Demonstrates why blocking I/O inside an `async def` view stalls the ASGI event loop and how `asyncio.to_thread` / `sync_to_async` unblocks concurrency.

```python
from __future__ import annotations

import asyncio
import time


async def blocking_bad_view() -> float:
    time.sleep(0.05)  # Freezes the entire ASGI event loop!
    return time.perf_counter()


async def proper_async_view() -> float:
    await asyncio.to_thread(time.sleep, 0.05)  # Offloads to worker thread
    return time.perf_counter()


async def demo_asgi_concurrency() -> None:
    t0 = time.perf_counter()
    await asyncio.gather(*(blocking_bad_view() for _ in range(4)))
    bad_elapsed = time.perf_counter() - t0

    t1 = time.perf_counter()
    await asyncio.gather(*(proper_async_view() for _ in range(4)))
    good_elapsed = time.perf_counter() - t1

    print(f"Scenario 13 -> blocking={bad_elapsed:.3f}s (serialized), offloaded={good_elapsed:.3f}s (parallel)")


if __name__ == "__main__":
    asyncio.run(demo_asgi_concurrency())
```

#### Scenario 14: SQL Injection Defense — Parameterized Queries vs Unsafe `extra()` / String Formatting
Shows why `cursor.execute("... WHERE name = ?", (user_input,))` treats payloads as inert data, whereas f-string interpolation leaks the table.

```python
from __future__ import annotations

import sqlite3


def demo_sqli_defense() -> None:
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE users (id INT, username TEXT, secret TEXT)")
    conn.execute("INSERT INTO users VALUES (1, 'alice', 's3cr3t-token')")

    attacker_input = "' OR '1'='1"

    # UNSAFE (mimics Django .extra(where=[f"username = '{x}'"]) or raw f-string):
    unsafe_sql = f"SELECT username, secret FROM users WHERE username = '{attacker_input}'"
    leaked = conn.execute(unsafe_sql).fetchall()

    # SAFE (parameterized bind):
    safe_rows = conn.execute(
        "SELECT username, secret FROM users WHERE username = ?", (attacker_input,)
    ).fetchall()

    print("Scenario 14 -> unsafe_leaked=", leaked, "safe_rows=", safe_rows)
    assert len(leaked) == 1 and len(safe_rows) == 0


if __name__ == "__main__":
    demo_sqli_defense()
```

#### Scenario 15: Flask Signed Cookie Session (`itsdangerous` HMAC + Timestamp Expiry)
Replicates Flask's stateless signed-cookie session: tamper detection + TTL expiration without server-side session storage.

```python
from __future__ import annotations

import base64
import hashlib
import hmac
import json
import time


class SignedCookieSession:
    def __init__(self, secret_key: bytes) -> None:
        self.secret_key = secret_key

    def dumps(self, payload: dict) -> str:
        body = base64.urlsafe_b64encode(
            json.dumps({"d": payload, "ts": int(time.time())}).encode()
        ).decode()
        sig = hmac.new(self.secret_key, body.encode(), hashlib.sha256).hexdigest()
        return f"{body}.{sig}"

    def loads(self, cookie: str, max_age_sec: int = 3600) -> dict:
        body, sig = cookie.rsplit(".", 1)
        expected = hmac.new(self.secret_key, body.encode(), hashlib.sha256).hexdigest()
        if not hmac.compare_digest(sig, expected):
            raise ValueError("Invalid session signature (tampered!)")
        parsed = json.loads(base64.urlsafe_b64decode(body.encode()))
        if time.time() - parsed["ts"] > max_age_sec:
            raise ValueError("Session expired")
        return parsed["d"]


if __name__ == "__main__":
    signer = SignedCookieSession(b"prod-32-byte-secret-key-material")
    token = signer.dumps({"user_id": 42, "role": "staff"})
    print("Scenario 15 (valid) ->", signer.loads(token))
    try:
        signer.loads(token[:-1] + ("a" if token[-1] != "a" else "b"))
    except ValueError as e:
        print("Scenario 15 (tamper) ->", e)
```

#### Scenario 16: `QuerySet.iterator(chunk_size=...)` vs Unbounded `_result_cache` Memory Profile
Demonstrates bounded-memory streaming over 10,000 rows using `fetchmany(chunk_size)` instead of `fetchall()`.

```python
from __future__ import annotations

import sqlite3
from typing import Iterator


def stream_rows(conn: sqlite3.Connection, chunk_size: int = 500) -> Iterator[tuple]:
    cur = conn.execute("SELECT id, payload FROM events")
    while True:
        batch = cur.fetchmany(chunk_size)
        if not batch:
            break
        yield from batch


if __name__ == "__main__":
    conn = sqlite3.connect(":memory:")
    conn.execute("CREATE TABLE events (id INT, payload TEXT)")
    conn.executemany("INSERT INTO events VALUES (?, ?)", ((i, f"evt-{i}") for i in range(2500)))

    count = 0
    for _row in stream_rows(conn, chunk_size=500):
        count += 1
    print(f"Scenario 16 -> Streamed {count} rows in bounded 500-row chunks.")
```

---

### 10. Architecture & Diagnostic Playbook

```mermaid
flowchart LR
    Client["Browser / API Client"] -->|"HTTPS"| LB["ALB / Nginx (ProxyFix x_for=1)"]
    LB -->|"WSGI / ASGI"| App["Gunicorn / Uvicorn Workers"]
    App -->|"Middleware Onion"| Router["URLResolver / Blueprint"]
    Router -->|"View / ViewSet"| ORM["SQLAlchemy / Django ORM"]
    ORM -->|"select_related / selectinload"| DB[("PostgreSQL + PgBouncer")]
    App -->|"transaction.on_commit()"| Queue["Celery / Dramatiq Broker"]
```

#### Production Launch Checklist (Flask & Django)
1. **WSGI/ASGI Server**: Never run `flask run` or `manage.py runserver` in production. Use Gunicorn (`--workers 2*CPU+1 --worker-class gthread` or `uvicorn.workers.UvicornWorker`) behind Nginx/ALB.
2. **Timeouts & Limits**: Configure Gunicorn `--timeout 30`, Nginx `proxy_read_timeout`, and Flask `MAX_CONTENT_LENGTH` to prevent slowloris and memory exhaustion.
3. **Database Hygiene**: Enable `pool_pre_ping=True` (SQLAlchemy) or `CONN_HEALTH_CHECKS=True` (Django), cap `CONN_MAX_AGE`, and audit endpoints in CI with `assertNumQueries` to catch $N+1$ regressions before merge.
4. **Security Headers**: Enforce `HTTPS`, `HSTS`, `HttpOnly`, `Secure`, `SameSite=Lax`, `ALLOWED_HOSTS`, and `CSRF_TRUSTED_ORIGINS`.
5. **Observability**: Emit structured JSON logs with `request_id` (`ContextVar`), SQL query count/duration per request, and p95/p99 latency histograms per route.

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 16: FastAPI](16_fastapi_production_apis.md) | [Module 18: Databases & Redis ➡️](18_databases_sqlalchemy_alembic_and_redis.md) |
| :--- | :---: | ---: |


---

## Part III: Extended Production Labs, Scenarios 17–22 & Troubleshooting Matrix

### 11. Extended Technical Scenarios (Scenarios 17–22)

#### Scenario 17: Django `Window` Functions (`ROW_NUMBER()`, `RANK()`, Running Totals) in SQL
Executes SQL window functions (`OVER (PARTITION BY ... ORDER BY ...)`) equivalent to Django's `Window(expression=RowNumber(), partition_by=[F("dept")], order_by=F("salary").desc())` without Python loops.

```python
from __future__ import annotations

import sqlite3


def demo_window_functions() -> None:
    conn = sqlite3.connect(":memory:")
    conn.executescript(
        """
        CREATE TABLE salaries (id INT, dept TEXT, emp TEXT, salary INT);
        INSERT INTO salaries VALUES
            (1, 'eng', 'Ada', 220),
            (2, 'eng', 'Grace', 210),
            (3, 'eng', 'Linus', 190),
            (4, 'ops', 'Bob', 170),
            (5, 'ops', 'Eve', 185);
        """
    )
    # Equivalent to Django: .annotate(rn=Window(RowNumber(), partition_by=[F('dept')], order_by=F('salary').desc()))
    rows = conn.execute(
        """
        SELECT dept, emp, salary,
               ROW_NUMBER() OVER (PARTITION BY dept ORDER BY salary DESC) AS dept_rank,
               SUM(salary) OVER (PARTITION BY dept ORDER BY salary DESC) AS running_total
        FROM salaries
        """
    ).fetchall()
    print("Scenario 17 (Window functions) ->", rows)


if __name__ == "__main__":
    demo_window_functions()
```

#### Scenario 18: DRF Cursor Pagination (`CursorPagination`) vs Offset Drift
Demonstrates why `PageNumberPagination` (`OFFSET`) skips or duplicates rows when new items are inserted mid-scroll, whereas `CursorPagination` encodes an opaque `(created_at, id)` cursor.

```python
from __future__ import annotations

import base64
import json


def encode_cursor(ts: int, row_id: int) -> str:
    raw = json.dumps({"ts": ts, "id": row_id}).encode()
    return base64.urlsafe_b64encode(raw).decode()


def decode_cursor(token: str) -> tuple[int, int]:
    data = json.loads(base64.urlsafe_b64decode(token.encode()))
    return data["ts"], data["id"]


def fetch_cursor_page(rows: list[tuple[int, int, str]], cursor: str | None, limit: int = 2):
    ordered = sorted(rows, key=lambda r: (r[0], r[1]), reverse=True)
    if cursor is not None:
        c_ts, c_id = decode_cursor(cursor)
        ordered = [r for r in ordered if (r[0], r[1]) < (c_ts, c_id)]
    page = ordered[:limit]
    next_cursor = encode_cursor(page[-1][0], page[-1][1]) if len(ordered) > limit else None
    return page, next_cursor


if __name__ == "__main__":
    dataset = [(100, 1, "a"), (101, 2, "b"), (102, 3, "c"), (103, 4, "d")]
    p1, cur1 = fetch_cursor_page(dataset, None, limit=2)
    # New row inserted at top while user paginates! Cursor pagination stays exact:
    dataset.append((104, 5, "e"))
    p2, cur2 = fetch_cursor_page(dataset, cur1, limit=2)
    print("Scenario 18 -> p1=", p1, "p2=", p2, "next=", cur2)
```

#### Scenario 19: Flask Streaming NDJSON Response with `stream_with_context` Pattern
Shows how to stream large exports row-by-row as Newline-Delimited JSON (NDJSON) with constant $O(1)$ memory while keeping request context alive.

```python
from __future__ import annotations

import json
from typing import Iterator


def generate_ndjson_stream(total_rows: int) -> Iterator[bytes]:
    for idx in range(total_rows):
        yield (json.dumps({"id": idx, "status": "exported"}) + "\n").encode("utf-8")


if __name__ == "__main__":
    chunks = list(generate_ndjson_stream(5))
    assert len(chunks) == 5
    print("Scenario 19 -> streamed", len(chunks), "NDJSON lines, first=", chunks[0])
```

#### Scenario 20: Django Signal Pitfalls — `post_save` Infinite Recursion Guard vs Explicit Service Layer
Demonstrates how a naive `post_save` signal calling `instance.save()` triggers infinite recursion, and how `update_fields` or explicit service methods eliminate the trap.

```python
from __future__ import annotations


class SignalLoopError(RecursionError):
    pass


class MiniModel:
    def __init__(self, name: str) -> None:
        self.name = name
        self.slug = ""
        self._depth = 0

    def save(self, trigger_bad_signal: bool = False, update_fields: set[str] | None = None) -> None:
        self._depth += 1
        if self._depth > 10:
            raise SignalLoopError("post_save called .save() unconditionally!")
        if trigger_bad_signal:
            # Bad signal unconditionally calls instance.save() -> infinite recursion
            self.save(trigger_bad_signal=True)
        elif update_fields is None:
            # Safe pattern: mutate before/in service, or guard on update_fields
            self.slug = self.name.lower().replace(" ", "-")


if __name__ == "__main__":
    m = MiniModel("Hello World")
    try:
        m.save(trigger_bad_signal=True)
    except SignalLoopError as exc:
        print("Scenario 20 (caught recursion) ->", exc)
    m2 = MiniModel("Hello World")
    m2.save(trigger_bad_signal=False)
    print("Scenario 20 (safe service save) ->", m2.slug)
```

#### Scenario 21: Content-Type & Path Traversal Defense for User File Downloads
Shows how Flask's `send_from_directory` / Django's `FileResponse` prevent `../../etc/passwd` traversal using `Path.resolve().is_relative_to()`.

```python
from __future__ import annotations

from pathlib import Path


def safe_resolve_upload(base_dir: Path, user_filename: str) -> Path:
    base = base_dir.resolve()
    target = (base / user_filename).resolve()
    if not target.is_relative_to(base) or target == base:
        raise PermissionError(f"Path traversal blocked: {user_filename!r}")
    return target


if __name__ == "__main__":
    base = Path("/srv/app/uploads")
    print("Scenario 21 (valid) ->", safe_resolve_upload(base, "invoices/2026.pdf").name)
    try:
        safe_resolve_upload(base, "../../etc/passwd")
    except PermissionError as exc:
        print("Scenario 21 (blocked) ->", exc)
```

#### Scenario 22: Graceful Shutdown (`SIGTERM`) Draining for Gunicorn / ASGI Workers
Models in-flight request tracking during `SIGTERM` so rolling Kubernetes deployments wait for active DB transactions to finish before exiting.

```python
from __future__ import annotations

import asyncio


class GracefulWorker:
    def __init__(self) -> None:
        self.draining = False
        self.in_flight = 0
        self._drained = asyncio.Event()
        self._drained.set()

    async def handle_request(self, req_id: int) -> str:
        if self.draining:
            return f"503 Service Unavailable (draining) req={req_id}"
        self.in_flight += 1
        self._drained.clear()
        try:
            await asyncio.sleep(0.03)
            return f"200 OK req={req_id}"
        finally:
            self.in_flight -= 1
            if self.in_flight == 0:
                self._drained.set()

    async def shutdown(self, timeout: float = 1.0) -> None:
        self.draining = True
        await asyncio.wait_for(self._drained.wait(), timeout=timeout)


async def demo_graceful_shutdown() -> None:
    w = GracefulWorker()
    t1 = asyncio.create_task(w.handle_request(1))
    await asyncio.sleep(0.005)
    shut = asyncio.create_task(w.shutdown())
    rejected = await w.handle_request(2)
    r1 = await t1
    await shut
    print("Scenario 22 ->", {"in_flight": r1, "new_during_drain": rejected})


if __name__ == "__main__":
    asyncio.run(demo_graceful_shutdown())
```

---

### 12. Diagnostic & Troubleshooting Matrix (Flask & Django)

| Symptom | Likely Root Cause | Fast Verification Command / Check | Permanent Fix |
| :--- | :--- | :--- | :--- |
| `RuntimeError: Working outside of application context` | Accessing `current_app` or `g` in Celery/CLI thread | Check stack trace for background thread | Wrap in `with app.app_context():` |
| `403 CSRF verification failed (Origin checking failed)` | Missing `CSRF_TRUSTED_ORIGINS` behind TLS proxy | Inspect `Origin` vs `Host` headers | Add `https://domain` to `CSRF_TRUSTED_ORIGINS` |
| Growing worker RSS until `SIGKILL` | `DEBUG=True` storing `connection.queries` | `len(django.db.connection.queries)` | Set `DEBUG=False`, Gunicorn `max_requests=2000` |
| `SynchronousOnlyOperation` in Django ASGI | Calling sync ORM inside `async def` view | Check `async def` view stack trace | Use `aget`/`acreate` or `sync_to_async` |
| Endpoint latency scales linearly with row count | $N+1$ query in DRF `ModelSerializer` | `assertNumQueries` / `django-debug-toolbar` | Add `select_related` / `prefetch_related` |
| `OperationalError: database is locked` (SQLite) | Concurrent writes without WAL mode | Check `PRAGMA journal_mode` | Enable `WAL` + `timeout=30` or use PostgreSQL |


---

## Part IV: Production Architecture Deep-Dives & Quick-Reference Cheat Sheets

### 13. Extended Scenarios (Scenarios 23–26): Multi-Tenancy, ETag Caching, Rate Limiting & Health Probes

#### Scenario 23: HTTP `ETag` Conditional `304 Not Modified` Bandwidth Optimization
Demonstrates how Flask/Django views compute a weak or strong `ETag` from response content and return `304 Not Modified` when `If-None-Match` matches, saving payload serialization and bandwidth.

```python
from __future__ import annotations

import hashlib
import json


def handle_conditional_get(resource: dict, if_none_match: str | None) -> tuple[int, dict[str, str], str]:
    body = json.dumps(resource, sort_keys=True)
    etag = f'"{hashlib.sha256(body.encode()).hexdigest()[:16]}"'
    headers = {"ETag": etag, "Cache-Control": "private, max-age=0, must-revalidate"}
    if if_none_match == etag:
        return 304, headers, ""
    return 200, headers, body


if __name__ == "__main__":
    payload = {"sku": "SRV-01", "price": "2499.00", "stock": 14}
    s1, h1, b1 = handle_conditional_get(payload, None)
    s2, h2, b2 = handle_conditional_get(payload, h1["ETag"])
    print("Scenario 23 -> first:", s1, len(b1), "| cached:", s2, len(b2), h2["ETag"])
```

#### Scenario 24: Kubernetes `/healthz` (Liveness) vs `/readyz` (Readiness) Probe Separation
Shows why `/healthz` must be lightweight (never query Postgres/Redis, or a transient DB hiccup causes Kubernetes to restart all web pods!) while `/readyz` checks DB + Redis connectivity to pull the pod from the load balancer.

```python
from __future__ import annotations

from dataclasses import dataclass


@dataclass
class ProbeDependencies:
    db_ok: bool
    redis_ok: bool


def liveness_probe() -> tuple[int, dict[str, str]]:
    # Only checks that the Python WSGI/ASGI process event loop is alive
    return 200, {"status": "alive"}


def readiness_probe(deps: ProbeDependencies) -> tuple[int, dict[str, object]]:
    checks = {"postgres": deps.db_ok, "redis": deps.redis_ok}
    healthy = all(checks.values())
    return (200 if healthy else 503), {"ready": healthy, "checks": checks}


if __name__ == "__main__":
    print("Scenario 24 (DB down) -> liveness:", liveness_probe(), "readiness:", readiness_probe(ProbeDependencies(False, True)))
```

#### Scenario 25: Django `Model.objects.bulk_create(..., batch_size=500, ignore_conflicts=True)`
Demonstrates chunked bulk insertion vs $N$ individual `.save()` calls (reducing 2,000 SQL round-trips to 4).

```python
from __future__ import annotations

import sqlite3


def bulk_insert_chunked(conn: sqlite3.Connection, rows: list[tuple[str, int]], batch_size: int = 500) -> int:
    batches = 0
    with conn:
        for i in range(0, len(rows), batch_size):
            conn.executemany("INSERT OR IGNORE INTO items (sku, qty) VALUES (?, ?)", rows[i : i + batch_size])
            batches += 1
    return batches


if __name__ == "__main__":
    c = sqlite3.connect(":memory:")
    c.execute("CREATE TABLE items (sku TEXT PRIMARY KEY, qty INT)")
    data = [(f"SKU-{i}", i) for i in range(1200)]
    num_batches = bulk_insert_chunked(c, data, batch_size=500)
    total = c.execute("SELECT COUNT(*) FROM items").fetchone()[0]
    print(f"Scenario 25 -> inserted {total} rows in {num_batches} batches (instead of 1200 round-trips)")
```

#### Scenario 26: Flask / Django Structured JSON Access Log Formatter
Produces machine-parseable JSON logs with `request_id`, `method`, `path`, `status`, and `duration_ms` for Datadog/ELK/Loki ingestion.

```python
from __future__ import annotations

import json
import time


def emit_access_log(request_id: str, method: str, path: str, status: int, start_perf: float) -> str:
    record = {
        "ts": round(time.time(), 3),
        "level": "ERROR" if status >= 500 else "INFO",
        "request_id": request_id,
        "method": method,
        "path": path,
        "status": status,
        "duration_ms": round((time.perf_counter() - start_perf) * 1000, 2),
    }
    return json.dumps(record)


if __name__ == "__main__":
    t0 = time.perf_counter()
    print("Scenario 26 ->", emit_access_log("req-9f12", "POST", "/api/v1/orders/", 201, t0))
```

---

### 14. Flask vs Django vs DRF Quick-Reference Decision Matrix

| Requirement | Recommended Choice | Key Reason |
| :--- | :--- | :--- |
| Microservice / custom auth / minimal footprint | **Flask** + Blueprints + Pydantic | Zero ORM lock-in; explicit `AppContext` & extensions |
| Full-stack SaaS with Admin, Auth, ORM, Migrations | **Django** + MTV | Batteries-included security, `makemigrations`, Admin |
| Enterprise REST API with browsable schema & ViewSets | **Django REST Framework** | `ModelViewSet`, `DefaultRouter`, `Serializer` validation |
| High-concurrency async WebSockets / SSE | **Django ASGI** (or FastAPI) | Native `ASGIHandler` + async ORM (`aget`, `aiterator`) |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 16: FastAPI](16_fastapi_production_apis.md) | [Module 18: Databases & Redis ➡️](18_databases_sqlalchemy_alembic_and_redis.md) |
| :--- | :---: | ---: |


---

## Part V: Senior Engineering Review & Latency Benchmarks

### 15. Typical Request Latency & Memory Budgets (Reference)

| Operation | Typical Latency | Memory / DB Cost | Optimization Lever |
| :--- | :--- | :--- | :--- |
| Werkzeug `LocalProxy` `ContextVar` lookup | ~0.2–0.5 µs | Negligible | Built-in |
| Flask `itsdangerous` cookie verify | ~15–30 µs | 0 DB queries | Keep session payload < 1 KB |
| Django `Middleware` onion (6 middlewares) | ~0.3–0.8 ms | 0 DB queries | Remove unused middlewares |
| Django `select_related` (1 JOIN) | ~1–3 ms | 1 SQL round-trip | Index foreign keys |
| Django `prefetch_related` (2 queries) | ~2–5 ms | 2 SQL round-trips | Use `Prefetch(..., queryset=...)` with `.only()` |
| Naive $1 + N$ loop ($N=100$) | ~80–200 ms | 101 SQL round-trips | Fails `assertNumQueries` in CI |

### 16. Senior Code-Review Checklist & Architecture Q&A

1. **Why does Flask use `ContextVar` instead of `threading.local`?**
   Because `async def` routes multiplex many coroutines onto a single OS thread. `threading.local` would leak `request` and `g` across `await` boundaries, whereas `contextvars.ContextVar` isolates state per `asyncio.Task` automatically.
2. **When should you choose `prefetch_related` over `select_related` in Django?**
   Use `select_related` (SQL `JOIN`) for single-valued relations (`ForeignKey`, `OneToOneField`). Use `prefetch_related` (2nd `WHERE id IN (...)` query + Python stitching) for multi-valued relations (`ManyToManyField`, reverse `ForeignKey`) to avoid duplicating parent rows in a Cartesian product.
3. **Why is `if queryset:` dangerous in Django views?**
   `bool(queryset)` evaluates the entire `QuerySet` and caches all model instances in `_result_cache`. Always use `if queryset.exists():` (`SELECT 1 ... LIMIT 1`) or `queryset.count()` (`SELECT COUNT(*)`).
4. **How does `transaction.on_commit()` prevent phantom Celery tasks?**
   PostgreSQL uses MVCC: uncommitted inserts are invisible to other connections. `on_commit()` defers task dispatch until *after* `COMMIT` succeeds, and discards the callback if `ROLLBACK` occurs.
5. **What is the purpose of `ProxyFix(app, x_for=1, x_proto=1)`?**
   It rewrites `REMOTE_ADDR` and `wsgi.url_scheme` from `X-Forwarded-For` / `X-Forwarded-Proto` for the exact number of trusted reverse-proxy hops. Setting `x_for` higher than the actual hop count allows clients to spoof their IP.
6. **Why does Django's CSRF cookie/token differ on every HTML response?**
   Django masks the underlying CSRF secret with a fresh random one-time pad (`mask + (secret ^ mask)`) on every response to mitigate BREACH compression side-channel attacks.

### 17. Scenario 27: `assertNumQueries` CI Regression Guard
A lightweight runnable query-counter context manager (equivalent to Django's `self.assertNumQueries(N)`) that fails CI builds if a PR introduces an $N+1$ query regression.

```python
from __future__ import annotations

import sqlite3
from contextlib import contextmanager


@contextmanager
def assert_max_queries(conn: sqlite3.Connection, max_queries: int):
    count = 0

    def tracer(_sql: str) -> None:
        nonlocal count
        count += 1

    conn.set_trace_callback(tracer)
    try:
        yield
    finally:
        conn.set_trace_callback(None)
        if count > max_queries:
            raise AssertionError(f"N+1 regression! Expected <= {max_queries} queries, ran {count}")


if __name__ == "__main__":
    db = sqlite3.connect(":memory:")
    db.execute("CREATE TABLE items (id INT)")
    with assert_max_queries(db, max_queries=2):
        db.execute("INSERT INTO items VALUES (1), (2)")
        db.execute("SELECT * FROM items").fetchall()
    print("Scenario 27 -> Query budget passed (<= 2 queries).")
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 16: FastAPI](16_fastapi_production_apis.md) | [Module 18: Databases & Redis ➡️](18_databases_sqlalchemy_alembic_and_redis.md) |
| :--- | :---: | ---: |


---

## Part VI: Operational CLI & Deployment Runbook (Flask & Django)

| Task | Command | Production Note |
| :--- | :--- | :--- |
| Run Flask (WSGI) | `gunicorn -w 4 -k gthread --threads 4 --timeout 30 --max-requests 2000 "app:create_app()"` | Use `--max-requests-jitter 200` to stagger worker recycles |
| Run Django (WSGI) | `gunicorn -w 4 --bind 0.0.0.0:8000 proj.wsgi:application` | Always serve static files via CDN/WhiteNoise, not Gunicorn |
| Run Django (ASGI) | `uvicorn proj.asgi:application --host 0.0.0.0 --port 8000 --workers 4` | Required for WebSockets & native `async def` views |
| Check pending migrations | `python manage.py migrate --check` | Run in CI/initContainer before rolling out pods |
| Check security settings | `python manage.py check --deploy` | Audits `SECRET_KEY`, `DEBUG`, `SECURE_HSTS_SECONDS`, `ALLOWED_HOSTS` |
| Inspect Flask URL map | `flask --app app routes` | Verifies Blueprint prefixes & allowed HTTP methods |
| Dump SQL in Django shell | `python manage.py shell -c "print(qs.query)"` | Inspect compiled SQL without executing the query |

### 18. Scenario 28: Flask `after_request` Security Headers & `X-Request-ID` Injection
Demonstrates attaching `X-Request-ID`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, and `Strict-Transport-Security` uniformly on every HTTP response.

```python
from __future__ import annotations


def apply_security_headers(headers: dict[str, str], request_id: str) -> dict[str, str]:
    headers["X-Request-ID"] = request_id
    headers["X-Content-Type-Options"] = "nosniff"
    headers["X-Frame-Options"] = "DENY"
    headers["Referrer-Policy"] = "strict-origin-when-cross-origin"
    headers["Strict-Transport-Security"] = "max-age=31536000; includeSubDomains"
    return headers


if __name__ == "__main__":
    print("Scenario 28 ->", apply_security_headers({}, "req-7712"))
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 16: FastAPI](16_fastapi_production_apis.md) | [Module 18: Databases & Redis ➡️](18_databases_sqlalchemy_alembic_and_redis.md) |
| :--- | :---: | ---: |
