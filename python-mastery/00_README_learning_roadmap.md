| [🏠 Back to Home](../README.md) | [🐍 Module 01: Keywords & Syntax](01_keywords_syntax_variables_control_flow.md) | [🚀 Module 40: AI Engineer Zero-to-Prod](40_ai_engineer_from_zero_to_production.md) | [🎯 Module 41: 72 Interview Scenarios](41_python_aiml_interview_scenarios_basic_to_advanced.md) | [⚡ FastAPI Viewer](../docs_viewer/README.md) |
| :--- | :--- | :--- | :--- | :--- |

# 🐍 Python, Data, Web & AI/ML Mastery Curriculum: Zero-to-Production (Java-to-Python Edition)

[![Python](https://img.shields.io/badge/Python-3.12%2B-3776AB?style=for-the-badge&logo=python&logoColor=white)](https://www.python.org/)
[![Focus](https://img.shields.io/badge/Focus-Core%20%7C%20Web%20%7C%20Data%20%7C%20ML%20%7C%20GenAI-blueviolet?style=for-the-badge)](https://fastapi.tiangolo.com/)
[![Audience](https://img.shields.io/badge/Track-Plain%20English%20%2B%20Java%20Devs-success?style=for-the-badge)](https://docs.python.org/3/tutorial/)

> **Built for both complete beginners (Plain-English First) and experienced Java/Spring Boot Engineers transitioning to Python, Data Engineering, Machine Learning, Deep Learning, and GenAI.**
> Every core module contains: **Detailed Plain-English Explanation FIRST**, **For Java Developers SECOND**, **Deep Runtime & CPython Internals**, **Without-Library vs With-Library Comparisons**, **5+ War Room RCAs**, and a **Complete Real-Time Production Project** (2,050+ lines per module).

---

## 📚 Curriculum Modules (`python-mastery/`)

| Module | Title | Key Topics Covered | Line Target | Link |
| :--- | :--- | :--- | :--- | :--- |
| **00** | **Master Roadmap & Index** | Curriculum map, Java → Python translation table, 12-week roadmap, companion guides | Index | [00_README_learning_roadmap.md](00_README_learning_roadmap.md) |
| **01** | **Keywords, Syntax & Control Flow** | All 35 hard + 4 soft keywords (`match`/`case`/`type`/`_`), `PyObject`, `dis` bytecode, f-strings, walrus `:=`, loops | 2,050+ lines | [01_keywords_syntax_variables_control_flow.md](01_keywords_syntax_variables_control_flow.md) |
| **02** | **Data Structures & `collections`** | `list`, `tuple`, `set`, `dict` compact hash internals, `Counter`, `defaultdict`, `deque`, `ChainMap`, `heapq`, `bisect` | 2,050+ lines | [02_data_structures_collections_module.md](02_data_structures_collections_module.md) |
| **03** | **Functions, Decorators & Generators** | `*args`/`**kwargs`, `/`, `*`, closures, `lambda`, `map`/`filter`/`reduce`, `functools`, `itertools`, `yield`, `contextlib` | 2,050+ lines | [03_functions_functional_decorators_generators.md](03_functions_functional_decorators_generators.md) |
| **04** | **OOP, Dunders & Internals** | `@dataclass`, `ABC` vs `Protocol`, C3 MRO, complete Dunder catalog, descriptors, metaclasses, GIL & GC | 2,050+ lines | [04_oop_dunder_methods_and_internals.md](04_oop_dunder_methods_and_internals.md) |
| **05** | **System, `pathlib`, File I/O & CSV** | `os`, `sys`, `pathlib.Path`, `open()`, `io.StringIO`/`BytesIO`, `mmap`, `csv`, `shutil`/`tempfile` + ETL Watcher | 2,050+ lines | [05_os_sys_pathlib_file_io_and_csv.md](05_os_sys_pathlib_file_io_and_csv.md) |
| **06** | **`datetime`, Regex, Logging & Utils** | `datetime`/`zoneinfo`, `re` (NFA/ReDoS), `logging` vs `loguru` vs `structlog`, `python-dotenv`, `tenacity`, `tqdm` | 2,050+ lines | [06_datetime_regex_logging_and_daily_utils.md](06_datetime_regex_logging_and_daily_utils.md) |
| **07** | **JSON, XML & Serialization** | `json`, `orjson`, `xml.etree.ElementTree`, `lxml`, `xmltodict`, `defusedxml` (XXE defense), `pickle`, `tomllib` | 2,050+ lines | [07_json_xml_and_data_serialization.md](07_json_xml_and_data_serialization.md) |
| **08** | **Cryptography & `secrets`** | `secrets` CSPRNG vs `random`, `hashlib`/`hmac`, `cryptography` (Fernet, AES-GCM, RSA, Ed25519, X.509) | 2,050+ lines | [08_cryptography_and_secrets_security.md](08_cryptography_and_secrets_security.md) |
| **09** | **CLIs & Rich Terminal UIs** | `argparse` vs `click` vs `typer` + `rich` tables, progress bars, live dashboards & ANSI/PTY internals | 2,050+ lines | [09_cli_and_terminal_ui_click_typer_rich.md](09_cli_and_terminal_ui_click_typer_rich.md) |
| **10** | **NumPy & SciPy Linear Algebra** | `ndarray` strides, SIMD vectorization, broadcasting, `np.linalg`, `np.random`, `scipy.stats`/`optimize`/`sparse` | 2,050+ lines | [10_numpy_vectorization_and_linear_algebra.md](10_numpy_vectorization_and_linear_algebra.md) |
| **11** | **Pandas Data Analysis & Cleaning** | `Series`/`DataFrame`, `read_csv`/`parquet`/`sql`, `loc`/`iloc`, `groupby`/`agg`, `merge_asof`, Copy-on-Write | 2,050+ lines | [11_pandas_data_analysis_and_cleaning.md](11_pandas_data_analysis_and_cleaning.md) |
| **12** | **Polars High-Performance DataFrames** | Apache Arrow zero-copy, Rust `rayon` SIMD, `LazyFrame`, Expressions, `scan_parquet`, streaming execution | 2,050+ lines | [12_polars_high_performance_dataframes.md](12_polars_high_performance_dataframes.md) |
| **13** | **Matplotlib, Seaborn & Plotly** | `Figure`/`Axes` OO API, `subplot_mosaic`, `seaborn` stats, `plotly` WebGL interactive dashboards | 2,050+ lines | [13_matplotlib_seaborn_plotly_visualization.md](13_matplotlib_seaborn_plotly_visualization.md) |
| **14** | **Pydantic v2 Validation & Settings** | `BaseModel`, `Field`, `pydantic-core` Rust validator, discriminated unions, `TypeAdapter`, `BaseSettings` | 2,050+ lines | [14_pydantic_v2_validation_and_settings.md](14_pydantic_v2_validation_and_settings.md) |
| **15** | **HTTP Clients (`requests`, `httpx`, `aiohttp`)** | Sync vs Async, `httpx` HTTP/2, `aiohttp` `ClientSession`/pooling/semaphores/WebSockets | 2,050+ lines | [15_http_clients_requests_httpx_aiohttp.md](15_http_clients_requests_httpx_aiohttp.md) |
| **16** | **FastAPI Production APIs** | ASGI, `Depends` DI, `APIRouter`, pure ASGI middleware, SSE token streaming, WebSockets, lifespan | 2,050+ lines | [16_fastapi_production_apis.md](16_fastapi_production_apis.md) |
| **17** | **Flask & Django Web Frameworks** | `Flask` (Blueprints, SQLAlchemy, Jinja2) & `Django` (MTV, ORM, Migrations, Admin, DRF) vs Spring Boot | 2,050+ lines | [17_flask_and_django_web_frameworks.md](17_flask_and_django_web_frameworks.md) |
| **18** | **SQLAlchemy 2.0, Alembic & Redis** | Core + Async ORM, `QueuePool`, `alembic` migrations (vs Flyway/Liquibase), `redis-py` locks & caching | 2,050+ lines | [18_databases_sqlalchemy_alembic_and_redis.md](18_databases_sqlalchemy_alembic_and_redis.md) |
| **19** | **Task Queues (`Celery`, `Dramatiq`, `RQ`)** | Brokers, workers, `acks_late`, retries, DLQ, Canvas chains/chords, Beat scheduler | 2,050+ lines | [19_task_queues_celery_dramatiq_rq.md](19_task_queues_celery_dramatiq_rq.md) |
| **20** | **Browser Automation (`Playwright`, `Selenium`)** | `Selenium` 4 WebDriver vs `Playwright` sync/async, auto-waiting, network interception, CDP | 2,050+ lines | [20_browser_automation_playwright_and_selenium.md](20_browser_automation_playwright_and_selenium.md) |
| **21** | **Scikit-Learn, XGBoost & LightGBM** | `Pipeline`, `ColumnTransformer`, leakage defense, GBDT math, GridSearch, SHAP, `joblib` | 2,050+ lines | [21_scikit_learn_and_gradient_boosting.md](21_scikit_learn_and_gradient_boosting.md) |
| **22** | **PyTorch Neural Networks & DL** | `Tensor`, CUDA, `autograd`, `nn.Module`, `DataLoader`, AMP FP16/BF16, `torch.compile`, DDP, ONNX | 2,050+ lines | [22_pytorch_neural_networks_and_deep_learning.md](22_pytorch_neural_networks_and_deep_learning.md) |
| **23** | **Computer Vision (`OpenCV` & `Pillow`)** | `PIL` EXIF/ICC, `cv::Mat` BGR layout, Canny edges, contours, homography, video streams, `cv2.dnn` | 2,050+ lines | [23_computer_vision_opencv_and_pillow.md](23_computer_vision_opencv_and_pillow.md) |
| **24** | **GenAI, Transformers, Embeddings & RAG** | HuggingFace `transformers`, `sentence-transformers`, `openai`, `FAISS`/`Qdrant` HNSW, `LangGraph`, RAGAS | 2,050+ lines | [24_genai_transformers_embeddings_and_rag.md](24_genai_transformers_embeddings_and_rag.md) |
| **25** | **DSA in Python Complete Guide** | Arrays, Hashing, Sliding Window, Monotonic Stack, Trees/Tries, Graphs/Dijkstra/Union-Find, Segment Trees, DP | 2,050+ lines | [25_dsa_in_python_complete_guide.md](25_dsa_in_python_complete_guide.md) |
| **26** | **Build Systems (`uv`, `Ruff`, Docker)** | `pyproject.toml`, `uv`, `poetry`, `hatch`, `Ruff`, `mypy`/`pyright`, `src/` layout, multi-stage Docker | 2,050+ lines | [26_build_systems_ruff_uv_packaging_docker.md](26_build_systems_ruff_uv_packaging_docker.md) |
| **27** | **Unit Testing (`pytest` & Mocking)** | `pytest` AST rewriting, fixtures, `conftest.py`, `parametrize`, `MagicMock`/`AsyncMock`, `hypothesis`, `TestClient` | 2,050+ lines | [27_unit_testing_pytest_and_mocking.md](27_unit_testing_pytest_and_mocking.md) |
| **28** | **End-to-End AI/ML Capstone Project** | **ChurnGuard AI**: Polars ETL + PyTorch/Sklearn + FastAPI + SQLAlchemy/Alembic + Celery + Typer + Pytest + OTel | 2,050+ lines | [28_ai_ml_python_capstone_project.md](28_ai_ml_python_capstone_project.md) |
| **29** | **`asyncio` & `concurrent.futures`** | Event loop `_run_once()`, `TaskGroup`, `Semaphore`, `Queue`, `ThreadPoolExecutor`, `ProcessPoolExecutor` | 2,050+ lines | [29_asyncio_and_concurrent_futures.md](29_asyncio_and_concurrent_futures.md) |
| **30** | **Auth (`argon2`, `pwdlib`, `PyJWT`, `Authlib`)** | Argon2id memory-hardness, JWT HS256/RS256/EdDSA, JWKS, OAuth 2.0 + PKCE, OIDC | 2,050+ lines | [30_auth_security_argon2_pwdlib_pyjwt_authlib.md](30_auth_security_argon2_pwdlib_pyjwt_authlib.md) |
| **31** | **`APScheduler` Background Scheduling** | Zero Clock Drift, DST-aware `CronTrigger`, `SQLAlchemyJobStore`/`RedisJobStore`, `misfire_grace_time`, `coalesce` | 2,050+ lines | [31_apscheduler_background_scheduling.md](31_apscheduler_background_scheduling.md) |
| **32** | **`BeautifulSoup4` & `decimal.Decimal`** | HTML DOM scraping (`lxml`/`SoupStrainer`) + exact base-10 financial `Decimal` vs IEEE-754 `float` | 2,050+ lines | [32_beautifulsoup4_html_scraping_and_decimal.md](32_beautifulsoup4_html_scraping_and_decimal.md) |
| **33** | **Excel (`openpyxl` & `XlsxWriter`)** | OOXML internals, formulas, styles, charts, `read_only`/`write_only` & `constant_memory` streaming | 2,050+ lines | [33_excel_openpyxl_and_xlsxwriter.md](33_excel_openpyxl_and_xlsxwriter.md) |
| **34** | **`sqlite3` & `SQLModel`** | SQLite 4KB B-Tree pages, WAL mode, FTS5 `BM25` full-text search, `SQLModel` (SQLAlchemy + Pydantic) | 2,050+ lines | [34_sqlite3_and_sqlmodel.md](34_sqlite3_and_sqlmodel.md) |
| **35** | **ASGI Servers (`Uvicorn` & `Hypercorn`)** | ASGI 3.0, `uvloop`, `httptools`, HTTP/2 (`h2`), HTTP/3 (`aioquic` QUIC), Gunicorn pre-fork workers | 2,050+ lines | [35_asgi_servers_uvicorn_and_hypercorn.md](35_asgi_servers_uvicorn_and_hypercorn.md) |
| **36** | **`TensorFlow`/`Keras` & Stdlib Tools** | `tf.Tensor`, `GradientTape`, `@tf.function`/XLA, `SavedModel`/`TFLite` + `argparse`, `unittest`, `black`, `coverage.py` | 2,050+ lines | [36_tensorflow_keras_and_stdlib_tools.md](36_tensorflow_keras_and_stdlib_tools.md) |
| **37** | **Deployment (Docker, K8s & CI/CD)** | `systemd` + Nginx, multi-stage `uv` Docker, K8s Probes/Ingress/HPA, GitHub Actions, ArgoCD, Render | 2,050+ lines | [37_deployment_docker_kubernetes_cicd.md](37_deployment_docker_kubernetes_cicd.md) |
| **38** | **GenAI From Zero (Slow Deep Dive)** | Zero-assumption guide: LLMs, Tokens, Embeddings, Cosine Sim, Vector DBs, RAG, Tool Calling, Agents, LoRA | 2,050+ lines | [38_genai_from_zero_slow_deep_dive.md](38_genai_from_zero_slow_deep_dive.md) |
| **39** | **Plain-English Glossary (60+ Terms)** | Zero Clock Drift, DST, GIL, ASGI, Arrow Zero-Copy, HNSW, Backprop, FlashAttention, KV-Cache, DPO/LoRA | 2,050+ lines | [39_plain_english_glossary_and_internals_explained.md](39_plain_english_glossary_and_internals_explained.md) |
| **40** | **AI Engineer Zero-to-Production** | Scratch-to-advanced AI, ML, Neural Nets from scratch, Transformers, 8 Prod Problems & Solutions | 2,050+ lines | [40_ai_engineer_from_zero_to_production.md](40_ai_engineer_from_zero_to_production.md) |
| **41** | **Python & AI/ML Interview Scenarios (72)** | Basic → Intermediate → Senior → Staff+ War Room Q&As across Core Python, FastAPI, Data, PyTorch & GenAI | 2,050+ lines | [41_python_aiml_interview_scenarios_basic_to_advanced.md](41_python_aiml_interview_scenarios_basic_to_advanced.md) |

---

## 🔗 Companion Guides (Already in Repo)

| Companion Guide | Purpose & Focus | Link |
| :--- | :--- | :--- |
| **Python From Scratch to AI/ML (Single-Doc Overview)** | Compact all-in-one Java-to-Python quick-reference handbook | [python_from_scratch_java_to_aiml_guide.md](../systems-languages/python_from_scratch_java_to_aiml_guide.md) |
| **Python Master Guide (CPython & ML Internals)** | Deep-dive CPython VM, GIL, OpenCV, PyTorch, and 45 Senior/Staff scenarios | [python_master_guide.md](../systems-languages/python_master_guide.md) |
| **Helm 3 Troubleshooting & Fix Guide** | Production Kubernetes Helm state recovery, CRD conflicts, `--atomic` rollbacks | [HELM_FIX_GUIDE.md](../cloud-infrastructure/HELM_FIX_GUIDE.md) |
| **FastAPI Docs Viewer App (`docs_viewer/`)** | The FastAPI + `markdown-it-py` + Pygments web portal powering this documentation | [docs_viewer/README.md](../docs_viewer/README.md) |

---

## 🧭 Java → Python Big-Picture Translation Map

| Domain | Java Ecosystem | Python Ecosystem | Modules |
| :--- | :--- | :--- | :--- |
| **Core Language & Collections** | `javac`, JVM, `ArrayList`, `HashMap`, `ArrayDeque` | CPython `.pyc`, `list`, `dict`, `set`, `tuple`, `collections` | [01](01_keywords_syntax_variables_control_flow.md), [02](02_data_structures_collections_module.md) |
| **Functions, AOP & OOP** | Lambdas, Streams, Annotations, Classes, Records | Decorators, `yield`, `@dataclass`, `Protocol`, **Dunders**, MRO | [03](03_functions_functional_decorators_generators.md), [04](04_oop_dunder_methods_and_internals.md) |
| **Files, Security & CLIs** | `java.nio.file`, `java.time`, SLF4J, JCA/JCE, Picocli | `pathlib`, `os`/`sys`, `datetime`, `logging`, `cryptography`, `typer`/`rich` | [05](05_os_sys_pathlib_file_io_and_csv.md)–[09](09_cli_and_terminal_ui_click_typer_rich.md) |
| **Data, Math & Visualization** | ND4J, Spark DataFrame, JFreeChart | `numpy`, `scipy`, `pandas`, `polars`, `matplotlib`, `seaborn`, `plotly` | [10](10_numpy_vectorization_and_linear_algebra.md)–[13](13_matplotlib_seaborn_plotly_visualization.md) |
| **Web, DBs, Queues & Auth** | Spring Boot, Bean Validation, Hibernate/Flyway, Quartz | `pydantic`, `FastAPI`, `Uvicorn`, `SQLAlchemy`/`Alembic`, `Celery`, `Authlib` | [14](14_pydantic_v2_validation_and_settings.md)–[20](20_browser_automation_playwright_and_selenium.md), [29](29_asyncio_and_concurrent_futures.md)–[35](35_asgi_servers_uvicorn_and_hypercorn.md) |
| **ML, Neural Nets & GenAI** | Smile, Tribuo, DJL, LangChain4j, Spring AI | `scikit-learn`, `XGBoost`, `PyTorch`, `TensorFlow`, `OpenCV`, `RAG`/`LangGraph` | [21](21_scikit_learn_and_gradient_boosting.md)–[24](24_genai_transformers_embeddings_and_rag.md), [36](36_tensorflow_keras_and_stdlib_tools.md), [38](38_genai_from_zero_slow_deep_dive.md), [40](40_ai_engineer_from_zero_to_production.md) |
| **Build, Tests & Deploy** | Maven/Gradle, JUnit 5 + Mockito, Docker/K8s | `pyproject.toml`/`uv`/`ruff`/`mypy`, `pytest`, multi-stage Docker/K8s/Render | [25](25_dsa_in_python_complete_guide.md)–[28](28_ai_ml_python_capstone_project.md), [37](37_deployment_docker_kubernetes_cicd.md) |

---

## 🗺️ Recommended 12-Week Learning Roadmap

1. **Weeks 1–2 (Core Python)**: Modules `01` → `04` (Keywords, `collections`, Decorators, Generators, Dunders, OOP, GIL).
2. **Weeks 3–4 (Daily Stdlib, Formats, Security, CLI)**: Modules `05` → `09` (`os`/`sys`/`pathlib`, `re`/`datetime`/`logging`, JSON/XML/`defusedxml`, `cryptography`/`secrets`, `click`/`typer`/`rich`).
3. **Weeks 5–6 (Data Engineering & Visualization)**: Modules `10` → `13` (`numpy`, `scipy`, `pandas`, `polars`, `matplotlib`/`seaborn`/`plotly`).
4. **Weeks 7–8 (Web, DBs, Queues, Scheduling & Scraping)**: Modules `14` → `20` & `29` → `35` (`pydantic`, `httpx`/`aiohttp`, `FastAPI`/`Uvicorn`/`Hypercorn`, `Flask`/`Django`, `SQLAlchemy`/`Alembic`/`Redis`, `Celery`/`Dramatiq`/`RQ`, `APScheduler`, `Playwright`/`BeautifulSoup4`, `SQLite`/`SQLModel`).
5. **Weeks 9–10 (ML, Neural Networks, CV & GenAI)**: Modules `21` → `24`, `36`, `38`, `39`, `40` (`scikit-learn`/`XGBoost`, `PyTorch`, `TensorFlow`, `OpenCV`/`Pillow`, `transformers`/RAG/`LangGraph`, AI Engineer Zero-to-Prod).
6. **Weeks 11–12 (DSA, Packaging, Testing, Deployment & Interview Prep)**: Modules `25` → `28`, `37`, `41` (Python DSA, `uv`/`Ruff`/`mypy`, `pytest`, ChurnGuard AI Capstone, Docker/K8s/CI-CD/Render, 72 Interview Scenarios).
