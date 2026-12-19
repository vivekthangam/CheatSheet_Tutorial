| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 20: Browser Automation](20_browser_automation_playwright_and_selenium.md) | [➡️ Module 22: PyTorch & Deep Learning](22_pytorch_neural_networks_and_deep_learning.md) |
| :--- | :--- | :--- |

# 🤖 Module 21: Scikit-Learn, Gradient Boosting (XGBoost & LightGBM) & Hyperparameter Tuning

## Detailed Plain-English Explanation (Start Here!)

If you have never used Python machine learning libraries before, here is what everything in this module does in plain everyday language:

* **What is Scikit-Learn (`scikit-learn`)?** It is Python's standard toolkit for **tabular Machine Learning**—meaning predicting numbers (like house prices) or categories (like "will this customer cancel?") from spreadsheet-style rows and columns. Every model in Scikit-Learn follows the exact same 3-step pattern: `.fit(X, y)` to learn from examples, `.transform(X)` to clean or reshape data, and `.predict(X)` to make predictions on new data.
* **What is a `Pipeline` and what is "Data Leakage"?** Before feeding data into a model, you usually have to fill in missing values, scale numbers so large numbers don't drown out small ones, and turn text labels into numbers. **Data leakage** happens when your model accidentally peeks at the test/answer data during preparation (for example, calculating the average age across *all* rows before splitting into training and test sets). A `Pipeline` (paired with `ColumnTransformer`) chains your data-cleaning steps and your model into one sealed box so that every calculation is learned *only* from training data.
* **What is Gradient Boosting (`XGBoost` & `LightGBM`)?** Imagine a team of decision trees where the first tree makes a rough guess, the second tree specifically studies the mistakes the first tree made, the third tree studies the remaining mistakes, and so on. Combining hundreds of small mistake-correcting trees produces one of the most accurate algorithms in the world for spreadsheet data. `XGBoost` and `LightGBM` are super-fast C++/GPU implementations of this idea.
* **What is Hyperparameter Tuning (`GridSearchCV`, `Optuna`)?** A model has settings you choose *before* training—like how deep a tree can grow or how fast it learns. Hyperparameter tuning automatically tries combinations of those settings using **Cross-Validation** (splitting your training data into multiple folds so you don't overfit to one lucky split) to find the best configuration.
* **Need deeper plain-English definitions?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for a full breakdown of ML, NumPy, and Python internals.

## For Java Developers

If you are coming from Java and are familiar with OOP, interfaces, design patterns, and JVM ML libraries (**Smile**, **Oracle Tribuo**, **Weka**, **XGBoost4J**), Python's ecosystem replaces compile-time Java interfaces with Scikit-Learn's uniform duck-typed `fit` / `transform` / `predict` protocol, backed by native C/C++/CUDA arrays (`numpy`, `scipy`, `pandas`, `polars`).

---

## 📑 Table of Contents

1. [The Tabular ML Landscape: Java vs Python](#1-the-tabular-ml-landscape-java-vs-python)
2. [Scikit-Learn Core Architecture: Estimator, Transformer, Predictor & Pipeline](#2-scikit-learn-core-architecture-estimator-transformer-predictor--pipeline)
3. [Preprocessing & `ColumnTransformer`: Preventing Data Leakage](#3-preprocessing--columntransformer-preventing-data-leakage)
4. [Supervised Learning: Regression & Classification](#4-supervised-learning-regression--classification)
5. [Unsupervised Learning: Clustering & Dimensionality Reduction](#5-unsupervised-learning-clustering--dimensionality-reduction)
6. [Cross-Validation, Calibration & Evaluation Metrics](#6-cross-validation-calibration--evaluation-metrics)
7. [Hyperparameter Tuning: `GridSearchCV`, `RandomizedSearchCV` & `Optuna`](#7-hyperparameter-tuning-gridsearchcv-randomizedsearchcv--optuna)
8. [Gradient Boosting Powerhouses: `XGBoost` & `LightGBM`](#8-gradient-boosting-powerhouses-xgboost--lightgbm)
9. [Model Explainability: Permutation Importance & Feature Attribution](#9-model-explainability-permutation-importance--feature-attribution)
10. [Model Serialization & Cross-Language Deployment: `joblib` & `ONNX`](#10-model-serialization--cross-language-deployment-joblib--onnx)
11. [Final Real-Time Project: Production Customer Churn & Credit Risk Scoring Engine](#11-final-real-time-project-production-customer-churn--credit-risk-scoring-engine)

---

## 1. The Tabular ML Landscape: Java vs Python

In enterprise Java, you may have encountered **Smile** (Statistical Machine Intelligence and Learning Engine), **Oracle Tribuo**, **Weka**, **Apache Spark MLlib**, or **XGBoost4J** (JNI wrappers). Java excels at low-latency, high-concurrency microservice serving, whereas Python dominates **data exploration, feature engineering, cross-validation, and model training** due to its unified C-backed array ecosystem (`numpy`, `scipy`, `pandas`, `polars`, `pyarrow`) and Scikit-Learn's cohesive API.

### Java vs Python ML Ecosystem Map

| Domain / Concept | Java Ecosystem | Python Ecosystem | Key Architectural Difference |
| :--- | :--- | :--- | :--- |
| **Core ML Library** | Smile / Oracle Tribuo / Weka | `scikit-learn` | Unified `fit`/`transform`/`predict` duck-typed protocol across 200+ algorithms |
| **Pipeline & ETL** | Tribuo `TransformationMap` / Spark `Pipeline` | `sklearn.pipeline.Pipeline` + `ColumnTransformer` | Declarative column routing with `set_output(transform="pandas")` & zero leakage |
| **Gradient Boosting** | `ml.dmlc:xgboost4j` (JNI) | `xgboost`, `lightgbm`, `catboost` | Native C++/CUDA bindings consuming NumPy/Pandas/Arrow buffers directly |
| **Hyperparameter Search** | Spark `CrossValidator` + `ParamGridBuilder` | `GridSearchCV`, `RandomizedSearchCV`, `optuna` | Optuna adds Bayesian TPE sampling & trial pruning |
| **Model Persistence** | Java `Serializable` / Tribuo Protobuf | `joblib` (mmap NumPy) / `skl2onnx` | `joblib` compresses large NumPy arrays; ONNX exports to Java/C++/Rust |
| **Numerical Backend** | EJML / ND4J / Netlib-Java | `numpy` + `scipy` (OpenBLAS / MKL / LAPACK) | Vectorized SIMD/BLAS operations release the Python GIL |

---

## 2. Scikit-Learn Core Architecture: Estimator, Transformer, Predictor & Pipeline

### (a) Description & Input/Output (I/O) Shapes and Types

Scikit-Learn enforces a strict, uniform data contract across every algorithm:

* **Feature Matrix (`X`)**:
  * **Accepted Types**: `numpy.ndarray`, `pandas.DataFrame`, `polars.DataFrame` (via array protocol), or `scipy.sparse.spmatrix` (`csr_matrix`, `csc_matrix`).
  * **Required Shape**: `(n_samples, n_features)` — **always 2D**, even if you have 1 feature `(n_samples, 1)` or 1 sample `(1, n_features)`. Passing a 1D array raises `ValueError: Expected 2D array, got 1D array instead`.
  * **Dtype**: `np.float64` or `np.float32` for numeric estimators. String/categorical columns must be encoded (e.g., `OneHotEncoder`, `OrdinalEncoder`, `TargetEncoder`) before passing to linear/tree estimators.
* **Target Vector (`y`)**:
  * **Accepted Types**: `numpy.ndarray`, `pandas.Series`, or Python `list`.
  * **Required Shape**: `(n_samples,)` — **1D** for single-output regression or classification, or `(n_samples, n_outputs)` for multi-output tasks.
  * **Dtype**: `float64`/`float32` (regression), `int64` or `str` (classification—internally mapped via `LabelEncoder` into `classes_`).
* **The Four Core Interfaces (Duck-Typed Mixins)**:
  1. **Estimator** (`BaseEstimator`): `fit(X, y=None) -> self`. Learns statistics/weights from training data and stores learned attributes with a **trailing underscore** (e.g., `coef_`, `mean_`, `feature_importances_`, `classes_`).
  2. **Transformer** (`TransformerMixin`): `transform(X) -> X_out` and `fit_transform(X, y=None) -> X_out`. Outputs `(n_samples, n_features_out)`.
  3. **Predictor** (`ClassifierMixin` / `RegressorMixin`):
     * `predict(X) -> y_pred` with shape `(n_samples,)`.
     * `predict_proba(X) -> probs` (classifiers) with shape `(n_samples, n_classes)` where rows sum to `1.0`.
     * `decision_function(X) -> scores` (SVMs/linear models) with raw signed margins.
     * `score(X, y) -> float` (accuracy for classifiers, $R^2$ for regressors).

### (b) Java Equivalent Comparison

In Java (**Oracle Tribuo** or **Smile**), contracts are enforced at compile time via interfaces and generics:

```java
// Java (Oracle Tribuo style)
MutableDataset<Regressor> trainData = ...;
Trainer<Regressor> trainer = new LinearSGDTrainer(new SquaredLoss(), SGD.getSimpleSGD(0.01), 10, 1000);
Model<Regressor> model = trainer.train(trainData);
Prediction<Regressor> prediction = model.predict(example);
double value = prediction.getOutput().getValues()[0];
```

In Python (`scikit-learn`), there is no compile-time interface check. Instead, inheriting from `BaseEstimator` + `TransformerMixin` or `ClassifierMixin` gives you `get_params()`, `set_params()`, `fit_transform()`, `score()`, and HTML/text reprs automatically. Scikit-Learn also ships `sklearn.utils.estimator_checks.check_estimator(MyCustomEstimator())`—a full test suite verifying that your custom class obeys the Scikit-Learn contract!

### (c) How to Do It WITHOUT Scikit-Learn (Pure NumPy) & Why We Need It

Let's implement **Standardization + Ridge Regression (L2-regularized OLS)** from scratch using pure NumPy:
$$\hat{\theta} = (X^T X + \lambda I)^{-1} X^T y$$

```python
import numpy as np

# 1. Generate synthetic data: y = 4.0*x0 - 2.5*x1 + 10.0 + noise
rng = np.random.default_rng(42)
X_train = rng.normal(loc=50.0, scale=15.0, size=(300, 2))
y_train = 4.0 * X_train[:, 0] - 2.5 * X_train[:, 1] + 10.0 + rng.normal(0.0, 2.0, size=300)

X_test = rng.normal(loc=50.0, scale=15.0, size=(100, 2))
y_test = 4.0 * X_test[:, 0] - 2.5 * X_test[:, 1] + 10.0 + rng.normal(0.0, 2.0, size=100)

# 2. Manual StandardScaler (CRITICAL: compute mean & std ONLY on X_train!)
train_mean = X_train.mean(axis=0)  # shape: (2,)
train_std = X_train.std(axis=0)    # shape: (2,)

X_train_scaled = (X_train - train_mean) / train_std
X_test_scaled = (X_test - train_mean) / train_std  # Apply train statistics to test!

# 3. Manual Ridge Regression with Bias Column (do NOT regularize the intercept!)
X_train_b = np.c_[np.ones((X_train_scaled.shape[0], 1)), X_train_scaled]  # (300, 3)
X_test_b = np.c_[np.ones((X_test_scaled.shape[0], 1)), X_test_scaled]     # (100, 3)

alpha = 1.0  # L2 penalty
reg_matrix = alpha * np.eye(X_train_b.shape[1])
reg_matrix[0, 0] = 0.0  # Never penalize the bias/intercept term

# Solve linear system (A * theta = b) instead of explicit matrix inversion for stability
A = X_train_b.T @ X_train_b + reg_matrix
b = X_train_b.T @ y_train
theta = np.linalg.solve(A, b)

# 4. Predict & Compute RMSE / R^2 manually
y_pred = X_test_b @ theta
rmse = np.sqrt(np.mean((y_test - y_pred) ** 2))
ss_res = np.sum((y_test - y_pred) ** 2)
ss_tot = np.sum((y_test - np.mean(y_test)) ** 2)
r2 = 1.0 - (ss_res / ss_tot)

print(f"Manual Ridge | Intercept: {theta[0]:.3f}, Coefs: {theta[1:].round(3)}")
print(f"Manual Ridge | Test RMSE: {rmse:.4f}, R2: {r2:.4f}")
```

**Why we need Scikit-Learn instead of manual NumPy:**
1. **Zero Data Leakage**: In manual code, it is dangerously easy to scale `X` before `train_test_split`, or compute missing-value medians across the entire dataset—accidentally leaking information about the test set into training and making your accuracy look artificially high. `Pipeline` + `ColumnTransformer` enforces "learn only from training rows" inside every cross-validation fold.
2. **Numerical & Algorithmic Edge Cases**: Real-world spreadsheets have columns where every value is identical (causing division by zero when scaling), duplicate/correlated columns, and sparse text features with 100,000+ columns (where manual matrix math runs out of RAM). Scikit-Learn handles these safely using battle-tested C/Cython solvers (`L-BFGS`, `SAGA`, `liblinear`).
3. **Composable Introspection**: `get_params()` / `set_params()` lets you inspect, clone, tune via grid search, and save your entire data-cleaning + modeling pipeline as a single file.

For more on these concepts, see [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).

### (d) How Scikit-Learn Works Internally

1. **Parameter Introspection & Cloning**: `BaseEstimator.__init__` must simply assign arguments to `self.<param> = <param>` without mutating them. `get_params(deep=True)` uses Python's `inspect.signature` to discover all constructor parameters, allowing nested parameter addressing like `preprocessor__num__scaler__with_mean=False` inside `GridSearchCV`.
2. **Pipeline Execution Graph**: `Pipeline` stores a list of `(name, step)` pairs.
   * During `fit(X, y)`: iterates over steps `0 .. n-2`, calling `Xt = step.fit_transform(Xt, y)` (or `fit` then `transform`), then calls `steps[-1].fit(Xt, y)`.
   * During `predict(X)`: iterates over `0 .. n-2` calling `Xt = step.transform(Xt)` (never `fit`!), then calls `steps[-1].predict(Xt)`.
3. **Cython & BLAS/LAPACK**: Performance-critical kernels (decision tree CART splitting, `KMeans` Lloyd's iterations, `NearestNeighbors` KD-Tree/Ball-Tree, `HistGradientBoosting`) are written in **Cython** (`.pyx` compiled to native C extensions) with `nogil` blocks and OpenMP parallelism.

### (e) Performance & CPU/Memory Considerations

* **`float32` vs `float64`**: Scikit-Learn defaults to `float64`. For large tabular datasets (>1M rows), casting numeric arrays to `np.float32` cuts RAM usage by 50% and improves CPU L1/L2 cache hit rates.
* **`n_jobs=-1`**: Uses `joblib` (`loky` process backend by default) to parallelize across CPU cores for `RandomForest`, `Bagging`, `cross_val_score`, and `GridSearchCV`. Avoid setting `n_jobs=-1` on *both* an outer `GridSearchCV` and an inner `RandomForest` simultaneously unless you want oversubscription—prefer `n_jobs=-1` on the outer loop and `n_jobs=1` on the inner estimator (or vice versa).
* **Sparse Matrices**: `OneHotEncoder(sparse_output=True)` outputs a `scipy.sparse.csr_matrix`. If a dataset has 50,000 categorical levels, keeping it sparse saves gigabytes of RAM!

---

## 3. Preprocessing & `ColumnTransformer`: Preventing Data Leakage

Real-world enterprise tables contain continuous numbers, skewed monetary amounts, missing values (`NaN`), dates, and categorical strings. `ColumnTransformer` applies distinct transformation pipelines to distinct column subsets and concatenates the outputs horizontally.

### Modern Scikit-Learn Feature: `set_output(transform="pandas")`

Historically, Scikit-Learn transformers stripped DataFrame column names and returned raw `np.ndarray`s. Since Scikit-Learn 1.2+, calling `.set_output(transform="pandas")` preserves DataFrame column names through the entire preprocessing pipeline!

### (f) Heavily Commented Runnable Example: Custom Transformer + `ColumnTransformer` + `Pipeline`

```python
import numpy as np
import pandas as pd
from sklearn.base import BaseEstimator, TransformerMixin
from sklearn.compose import ColumnTransformer
from sklearn.impute import SimpleImputer
from sklearn.linear_model import LogisticRegression
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import (
    OneHotEncoder,
    OrdinalEncoder,
    RobustScaler,
    StandardScaler,
    TargetEncoder,
)

# 1. Build a realistic mixed-type enterprise dataset
rng = np.random.default_rng(7)
n_rows = 800
df = pd.DataFrame({
    "age": rng.integers(18, 75, size=n_rows).astype(float),
    "annual_income": rng.lognormal(mean=10.8, sigma=0.85, size=n_rows),  # Heavily right-skewed
    "tenure_months": rng.integers(1, 120, size=n_rows).astype(float),
    "tier": rng.choice(["free", "silver", "gold", "platinum"], size=n_rows, p=[0.4, 0.3, 0.2, 0.1]),
    "city": rng.choice([f"city_{i:02d}" for i in range(25)], size=n_rows),  # High-cardinality!
})

# Inject realistic missing values (NaN)
df.loc[rng.choice(n_rows, 40, replace=False), "age"] = np.nan
df.loc[rng.choice(n_rows, 25, replace=False), "annual_income"] = np.nan
df.loc[rng.choice(n_rows, 20, replace=False), "tier"] = np.nan

# Synthetic binary target (churn=1)
logit = (
    -0.025 * df["age"].fillna(40.0)
    + 0.7 * (df["tier"] == "free").astype(float)
    - 0.015 * df["tenure_months"]
    + 0.3 * (df["city"].isin(["city_01", "city_02", "city_03"])).astype(float)
)
probs = 1.0 / (1.0 + np.exp(-logit))
y = (rng.random(n_rows) < probs).astype(int)

# 2. Custom Transformer (like a custom Tribuo Transformation)
class SafeLog1pTransformer(BaseEstimator, TransformerMixin):
    """Applies log(1 + max(x, 0)) to tame right-skewed financial features."""

    def fit(self, X, y=None):
        # Stateless transformer: nothing to learn, must still return self
        return self

    def transform(self, X):
        X_arr = np.asarray(X, dtype=np.float64)
        return np.log1p(np.clip(X_arr, a_min=0.0, a_max=None))

    def get_feature_names_out(self, input_features=None):
        # Required when using set_output(transform="pandas")
        return np.asarray(input_features, dtype=object)


# 3. Train/Test Split FIRST (Zero Leakage Rule #1)
X_train, X_test, y_train, y_test = train_test_split(
    df, y, test_size=0.20, stratify=y, random_state=42
)

# 4. Route columns by semantic type
std_num_cols = ["age", "tenure_months"]
skew_num_cols = ["annual_income"]
ordinal_cols = ["tier"]
high_card_cat_cols = ["city"]

std_pipe = Pipeline([
    ("imputer", SimpleImputer(strategy="median")),
    ("scaler", StandardScaler()),
])

skew_pipe = Pipeline([
    ("imputer", SimpleImputer(strategy="median")),
    ("log1p", SafeLog1pTransformer()),
    ("scaler", RobustScaler()),  # Uses median & IQR, immune to extreme outliers
])

# Ordinal encoding preserves natural ordering: free < silver < gold < platinum
ordinal_pipe = Pipeline([
    ("imputer", SimpleImputer(strategy="constant", fill_value="free")),
    (
        "ord",
        OrdinalEncoder(
            categories=[["free", "silver", "gold", "platinum"]],
            handle_unknown="use_encoded_value",
            unknown_value=-1,
        ),
    ),
])

# TargetEncoder replaces high-cardinality categories with smoothed out-of-fold target mean
high_card_pipe = Pipeline([
    ("imputer", SimpleImputer(strategy="constant", fill_value="MISSING")),
    ("target_enc", TargetEncoder(smooth="auto", cv=5, random_state=42)),
])

preprocessor = ColumnTransformer(
    transformers=[
        ("std_num", std_pipe, std_num_cols),
        ("skew_num", skew_pipe, skew_num_cols),
        ("tier_ord", ordinal_pipe, ordinal_cols),
        ("city_te", high_card_pipe, high_card_cat_cols),
    ],
    remainder="drop",
    verbose_feature_names_out=False,
)

# Preserve Pandas DataFrame output for easy debugging!
preprocessor.set_output(transform="pandas")

full_pipeline = Pipeline([
    ("preprocess", preprocessor),
    ("clf", LogisticRegression(max_iter=1000, C=1.0, random_state=42)),
])

full_pipeline.fit(X_train, y_train)
X_train_transformed = full_pipeline.named_steps["preprocess"].transform(X_train.iloc[:3])

print("Transformed DataFrame preview:")
print(X_train_transformed)
print(f"\nTest Accuracy: {full_pipeline.score(X_test, y_test):.4f}")
```

> [!TIP]
> **When to use `OneHotEncoder` vs `OrdinalEncoder` vs `TargetEncoder`:**
> * **`OneHotEncoder(handle_unknown="ignore")`**: Best for low-cardinality nominal categories ($< 15$ unique values) with linear models or neural networks.
> * **`OrdinalEncoder`**: Best when categories have a strict rank (`low < medium < high`), or for tree-based models (`RandomForest`, `XGBoost`, `LightGBM`) on moderate cardinality.
> * **`TargetEncoder`**: Best for high-cardinality categories (e.g., 500+ zip codes or merchant IDs). Scikit-Learn's `TargetEncoder` uses internal cross-fitting during `fit_transform` to prevent target leakage!

---

## 4. Supervised Learning: Regression & Classification

### (a) Algorithm Selection Cheat Sheet

| Problem Type | Estimator | Key Hyperparameters | When to Use |
| :--- | :--- | :--- | :--- |
| **Regression** | `Ridge` / `Lasso` / `ElasticNet` | `alpha` (L2/L1 penalty), `l1_ratio` | Baseline, high-dim sparse text/tabular, need interpretability |
| **Regression** | `RandomForestRegressor` | `n_estimators`, `max_depth`, `min_samples_leaf` | Non-linear tabular data; robust out-of-the-box |
| **Regression** | `HistGradientBoostingRegressor` | `max_iter`, `learning_rate`, `max_leaf_nodes` | Large datasets ($>10k$ rows), native `NaN` & categorical support |
| **Classification** | `LogisticRegression` | `C` ($1/\lambda$), `class_weight="balanced"` | Fast baseline, calibrated probabilities |
| **Classification** | `RandomForestClassifier` | `n_estimators`, `max_features`, `class_weight` | Low variance, hard to overfit badly |
| **Classification** | `SVC` (RBF / Linear) | `C`, `gamma`, `probability=True` | Small/medium datasets ($<20k$ rows); **must scale features** |

### (b) Runnable Example: Regression & Multi-Class Classification

```python
import numpy as np
from sklearn.datasets import make_classification, make_regression
from sklearn.ensemble import HistGradientBoostingClassifier, RandomForestRegressor
from sklearn.linear_model import ElasticNet, LogisticRegression
from sklearn.metrics import (
    classification_report,
    confusion_matrix,
    mean_absolute_error,
    r2_score,
    roc_auc_score,
    root_mean_squared_error,
)
from sklearn.model_selection import train_test_split
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler

# --- PART A: REGRESSION BENCHMARK ---
X_reg, y_reg = make_regression(
    n_samples=1500, n_features=12, n_informative=7, noise=18.0, random_state=42
)
Xr_tr, Xr_te, yr_tr, yr_te = train_test_split(X_reg, y_reg, test_size=0.2, random_state=42)

reg_candidates = {
    "ElasticNet": make_pipeline(StandardScaler(), ElasticNet(alpha=0.5, l1_ratio=0.5, random_state=42)),
    "RandomForest": RandomForestRegressor(n_estimators=150, max_depth=12, n_jobs=-1, random_state=42),
}

print("=== REGRESSION BENCHMARK ===")
for name, model in reg_candidates.items():
    model.fit(Xr_tr, yr_tr)
    preds = model.predict(Xr_te)
    print(
        f"{name:14s} | RMSE: {root_mean_squared_error(yr_te, preds):7.3f} "
        f"| MAE: {mean_absolute_error(yr_te, preds):7.3f} "
        f"| R2: {r2_score(yr_te, preds):.4f}"
    )

# --- PART B: MULTI-CLASS CLASSIFICATION BENCHMARK ---
X_clf, y_clf = make_classification(
    n_samples=2000,
    n_features=16,
    n_informative=10,
    n_classes=3,
    weights=[0.6, 0.25, 0.15],
    random_state=42,
)
Xc_tr, Xc_te, yc_tr, yc_te = train_test_split(
    X_clf, y_clf, test_size=0.25, stratify=y_clf, random_state=42
)

clf_candidates = {
    "LogisticReg": make_pipeline(StandardScaler(), LogisticRegression(class_weight="balanced", max_iter=1000)),
    "HistGBM": HistGradientBoostingClassifier(max_iter=150, learning_rate=0.08, random_state=42),
}

print("\n=== MULTI-CLASS CLASSIFICATION BENCHMARK ===")
for name, model in clf_candidates.items():
    model.fit(Xc_tr, yc_tr)
    probs = model.predict_proba(Xc_te)  # Shape: (n_samples, 3)
    preds = model.predict(Xc_te)        # Shape: (n_samples,)
    ovr_auc = roc_auc_score(yc_te, probs, multi_class="ovr", average="macro")
    print(f"\n--- {name} (Macro OvR ROC-AUC: {ovr_auc:.4f}) ---")
    print("Confusion Matrix:\n", confusion_matrix(yc_te, preds))
    print(classification_report(yc_te, preds, digits=3))
```

---

## 5. Unsupervised Learning: Clustering & Dimensionality Reduction

### (a) Description & I/O

* **`PCA(n_components)`**: Projects `(n_samples, n_features)` onto orthogonal axes of maximum variance `(n_samples, n_components)` via SVD. If `0 < n_components < 1.0` (e.g., `0.95`), it automatically selects the minimum components needed to retain 95% of total variance. **Always standardize features before PCA** so high-magnitude features (e.g., income in dollars) do not dominate low-magnitude features (e.g., age).
* **`KMeans(n_clusters)`**: Minimizes within-cluster inertia $\sum \|x_i - \mu_c\|^2$. Fast ($O(n \cdot k \cdot d)$ per iteration), assumes spherical clusters of similar size.
* **`DBSCAN(eps, min_samples)`**: Density-based clustering. Finds arbitrary non-convex shapes and labels sparse outliers as `-1`. Cannot `predict()` on new data directly (fit-only).

### (b) Runnable Example: PCA + K-Means Elbow/Silhouette + DBSCAN

```python
import numpy as np
from sklearn.cluster import DBSCAN, KMeans
from sklearn.datasets import make_blobs, make_moons
from sklearn.decomposition import PCA
from sklearn.metrics import silhouette_score
from sklearn.preprocessing import StandardScaler

# 1. PCA Dimensionality Reduction
rng = np.random.default_rng(42)
X_raw = rng.normal(size=(400, 25))
latent_factor = rng.normal(size=(400, 1)) * 6.0
X_raw[:, :6] += latent_factor  # Inject strong correlated latent signal

X_scaled = StandardScaler().fit_transform(X_raw)
pca = PCA(n_components=0.85, random_state=42)
X_pca = pca.fit_transform(X_scaled)
print(f"PCA Shape: {X_raw.shape} -> {X_pca.shape} (Retained {pca.explained_variance_ratio_.sum():.2%} variance)")

# 2. K-Means Cluster Selection via Silhouette Score
X_blobs, _ = make_blobs(n_samples=500, centers=4, cluster_std=0.85, random_state=42)
X_blobs_s = StandardScaler().fit_transform(X_blobs)

print("\nK-Means Silhouette Search:")
for k in [2, 3, 4, 5, 6]:
    km = KMeans(n_clusters=k, n_init="auto", random_state=42)
    labels = km.fit_predict(X_blobs_s)
    sil = silhouette_score(X_blobs_s, labels)
    print(f"  k={k} | Inertia={km.inertia_:7.2f} | Silhouette={sil:.4f}")

# 3. DBSCAN on Non-Spherical Moons
X_moons, _ = make_moons(n_samples=350, noise=0.06, random_state=42)
X_moons_s = StandardScaler().fit_transform(X_moons)

db = DBSCAN(eps=0.30, min_samples=5)
moon_labels = db.fit_predict(X_moons_s)
n_clusters = len(set(moon_labels) - {-1})
n_outliers = int(np.sum(moon_labels == -1))
print(f"\nDBSCAN found {n_clusters} clusters and {n_outliers} noise points.")
```

---

## 6. Cross-Validation, Calibration & Evaluation Metrics

### (a) Choosing the Right Cross-Validation Splitter

1. **`StratifiedKFold`**: Standard for classification—ensures every fold has the exact same class balance.
2. **`GroupKFold` / `StratifiedGroupKFold`**: Mandatory when rows are not independent (e.g., multiple medical scans per `patient_id` or multiple orders per `customer_id`). Prevents the model from memorizing user IDs.
3. **`TimeSeriesSplit`**: Mandatory for forecasting/fraud-over-time—training folds strictly precede validation folds chronologically.

### (b) Probability Calibration (`CalibratedClassifierCV`)

Tree ensembles (`RandomForest`, `XGBoost`) and SVMs often output poorly calibrated probabilities (e.g., predicting `0.85` when the true empirical frequency is `0.70`). In credit risk or ad-bidding where `predicted_prob * loan_amount` drives financial decisions, use **Isotonic Regression** or **Platt Scaling (Sigmoid)** via `CalibratedClassifierCV`, and verify with **Brier Score Loss** (lower is better).

```python
import numpy as np
from sklearn.calibration import CalibratedClassifierCV
from sklearn.datasets import make_classification
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import brier_score_loss, roc_auc_score
from sklearn.model_selection import StratifiedKFold, cross_validate, train_test_split

X, y = make_classification(n_samples=2000, n_features=20, weights=[0.85, 0.15], random_state=42)
X_tr, X_te, y_tr, y_te = train_test_split(X, y, test_size=0.25, stratify=y, random_state=42)

# 1. Stratified K-Fold Cross-Validation
rf = RandomForestClassifier(n_estimators=150, random_state=42, n_jobs=-1)
cv = StratifiedKFold(n_splits=5, shuffle=True, random_state=42)
cv_res = cross_validate(
    rf, X_tr, y_tr, cv=cv, scoring={"auc": "roc_auc", "ap": "average_precision"}, return_train_score=True, n_jobs=-1
)
print(f"5-Fold CV ROC-AUC : {cv_res['test_auc'].mean():.4f} ± {cv_res['test_auc'].std():.4f}")
print(f"5-Fold CV PR-AUC  : {cv_res['test_ap'].mean():.4f} ± {cv_res['test_ap'].std():.4f}")

# 2. Probability Calibration Comparison
rf.fit(X_tr, y_tr)
raw_probs = rf.predict_proba(X_te)[:, 1]

calibrated_rf = CalibratedClassifierCV(
    RandomForestClassifier(n_estimators=150, random_state=42, n_jobs=-1),
    method="isotonic",
    cv=5,
)
calibrated_rf.fit(X_tr, y_tr)
cal_probs = calibrated_rf.predict_proba(X_te)[:, 1]

print(f"\nUncalibrated Brier Score: {brier_score_loss(y_te, raw_probs):.5f} | AUC: {roc_auc_score(y_te, raw_probs):.4f}")
print(f"Calibrated   Brier Score: {brier_score_loss(y_te, cal_probs):.5f} | AUC: {roc_auc_score(y_te, cal_probs):.4f}")
```

---

## 7. Hyperparameter Tuning: `GridSearchCV`, `RandomizedSearchCV` & `Optuna`

### (a) Description & I/O

* **`GridSearchCV(estimator, param_grid, cv, scoring)`**: Evaluates every point in a discrete Cartesian product.
* **`RandomizedSearchCV(estimator, param_distributions, n_iter, cv, scoring)`**: Samples `n_iter` points from continuous/discrete distributions (`scipy.stats`).
* **`Optuna` (`optuna.create_study`)**: Define-by-run Pythonic optimization framework. Accepts any Python objective function returning a scalar metric (`float`).

### (b) How Optuna Works Internally

Instead of blind grid/random sampling, Optuna's default **`TPESampler` (Tree-structured Parzen Estimator)** models two probability densities over past trials:
* $l(x)$: distribution of hyperparameters that yielded **good** scores (top quantile $\gamma$).
* $g(x)$: distribution of hyperparameters that yielded **bad** scores.
It proposes the next trial $x^*$ maximizing the Expected Improvement ratio $l(x) / g(x)$, focusing search effort on promising regions of the hyperparameter space. Combined with `MedianPruner` or `HyperbandPruner`, Optuna aborts underperforming CV folds or boosting rounds mid-flight.

### (c) Runnable Example: `GridSearchCV` vs `Optuna` Inside a `Pipeline`

```python
import optuna
from sklearn.datasets import make_classification
from sklearn.ensemble import HistGradientBoostingClassifier
from sklearn.model_selection import GridSearchCV, StratifiedKFold, cross_val_score
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler

optuna.logging.set_verbosity(optuna.logging.WARNING)

X, y = make_classification(n_samples=1000, n_features=18, n_informative=10, random_state=42)
cv = StratifiedKFold(n_splits=4, shuffle=True, random_state=42)

# --- 1. GridSearchCV with Pipeline double-underscore syntax ---
pipe = Pipeline([
    ("scaler", StandardScaler()),
    ("clf", HistGradientBoostingClassifier(random_state=42)),
])

param_grid = {
    "clf__learning_rate": [0.03, 0.1],
    "clf__max_leaf_nodes": [15, 31],
    "clf__min_samples_leaf": [10, 30],
}

grid = GridSearchCV(pipe, param_grid=param_grid, cv=cv, scoring="roc_auc", n_jobs=-1)
grid.fit(X, y)
print(f"GridSearchCV Best AUC: {grid.best_score_:.4f} | Params: {grid.best_params_}")

# --- 2. Optuna Bayesian TPE Optimization ---
def objective(trial: optuna.Trial) -> float:
    clf = HistGradientBoostingClassifier(
        learning_rate=trial.suggest_float("learning_rate", 0.01, 0.2, log=True),
        max_leaf_nodes=trial.suggest_int("max_leaf_nodes", 10, 63),
        min_samples_leaf=trial.suggest_int("min_samples_leaf", 5, 50),
        l2_regularization=trial.suggest_float("l2_regularization", 1e-4, 10.0, log=True),
        max_iter=150,
        random_state=42,
    )
    scores = cross_val_score(clf, X, y, cv=cv, scoring="roc_auc", n_jobs=-1)
    return float(scores.mean())

study = optuna.create_study(direction="maximize", sampler=optuna.samplers.TPESampler(seed=42))
study.optimize(objective, n_trials=20)
print(f"Optuna Best AUC      : {study.best_value:.4f} | Params: {study.best_params}")
```

---

## 8. Gradient Boosting Powerhouses: `XGBoost` & `LightGBM`

For structured tabular data, **XGBoost** and **LightGBM** are the industry standard—routinely outperforming deep neural networks in both accuracy and training latency.

### (a) Description & I/O Shapes/Types

* **`xgboost.XGBClassifier` / `XGBRegressor`**:
  * Inputs: `np.ndarray`, `pd.DataFrame` (set `enable_categorical=True` for `category` columns), `scipy.sparse`, or `xgb.DMatrix`.
  * Shapes: `X` is `(n_samples, n_features)`, `y` is `(n_samples,)`, `predict_proba(X)` returns `(n_samples, n_classes)`.
* **`lightgbm.LGBMClassifier` / `LGBMRegressor`**:
  * Inputs: `np.ndarray`, `pd.DataFrame` (handles `category` columns natively without one-hot encoding!), or `lgb.Dataset`.
  * Both implement Scikit-Learn's Estimator API (`fit`, `predict`, `predict_proba`, `get_params`, `set_params`).

### (b) Java Equivalent Comparison

In Java, `ml.dmlc:xgboost4j` uses JNI to call the same C++ `libxgboost` engine, but requires manual `DMatrix` construction from flattened `float[]` arrays and explicit native memory cleanup (`dmat.dispose()`). In Python, `xgboost` and `lightgbm` integrate natively with NumPy/Pandas/Arrow and Scikit-Learn `Pipeline`s.

### (c) How Gradient Boosting Works Without the Library & Why We Need It

Let's implement a manual Gradient Boosted Regressor from scratch using only NumPy + a depth-2 decision tree to demonstrate **functional gradient descent in function space**:

```python
import numpy as np
from sklearn.tree import DecisionTreeRegressor

rng = np.random.default_rng(42)
X = np.linspace(0, 10, 150).reshape(-1, 1)
y = np.sin(X[:, 0]) + 0.3 * np.cos(2 * X[:, 0]) + rng.normal(0, 0.1, size=150)

# Initial constant prediction F_0(x) = mean(y)
F = np.full_like(y, np.mean(y))
lr = 0.15

for step in range(1, 21):
    # Negative gradient of L = 0.5 * (y - F)^2 with respect to F is (y - F)
    pseudo_residuals = y - F
    weak_learner = DecisionTreeRegressor(max_depth=2, random_state=42)
    weak_learner.fit(X, pseudo_residuals)
    F += lr * weak_learner.predict(X)
    if step in (1, 5, 10, 20):
        mse = np.mean((y - F) ** 2)
        print(f"Boosting Round {step:2d} | Train MSE: {mse:.5f}")
```

**Why we need XGBoost & LightGBM:**
1. **Smarter Error Correction (Second-Order Newton Boosting)**: Instead of only looking at the direction of an error, XGBoost and LightGBM also measure how steeply the error is changing (both gradient and curvature/Hessian), allowing each new tree to pick optimal leaf weights in a single step.
2. **Histogram Binning (Speed on Millions of Rows)**: Instead of sorting every floating-point number at every tree split, continuous numbers are grouped into 256 integer buckets (`uint8`). This turns slow sorting into fast integer counting.
3. **Native Missing-Value (`NaN`) & Category Handling**: You don't have to manually fill in missing numbers—both libraries automatically learn whether missing values belong on the left or right branch of each split.

### (d) Internal Architecture: XGBoost vs LightGBM

| Architectural Dimension | XGBoost (`tree_method="hist"`) | LightGBM |
| :--- | :--- | :--- |
| **Tree Growth Policy** | **Level-wise (depth-wise)** by default (`grow_policy="lossguide"` optional) | **Leaf-wise (best-first)** — splits whichever leaf yields maximum gain |
| **Sampling & Compression** | Subsampling (`subsample`, `colsample_bytree`) | **GOSS** (keeps large-gradient samples) + **EFB** (bundles mutually exclusive sparse features) |
| **Overfitting Control** | `max_depth`, `min_child_weight`, `reg_lambda`, `reg_alpha` | `num_leaves` (keep $< 2^{\text{max\_depth}}$), `min_child_samples`, `reg_lambda` |
| **GPU Acceleration** | First-class CUDA support (`device="cuda"`) | Supported (`device="gpu"`) |

### (e) Performance & GPU/CPU Considerations

* **CPU**: Set `n_jobs=-1` (OpenMP threads). Always use `tree_method="hist"` in XGBoost (default in XGBoost $\ge 2.0$) rather than `"exact"`.
* **GPU**: In XGBoost 2.0+, pass `device="cuda"` and `tree_method="hist"`. For 1M+ rows, GPU histogram building can be **10x–30x faster** than CPU.
* **Imbalanced Classification**: Use `scale_pos_weight = count(neg) / count(pos)` in XGBoost or `is_unbalance=True` in LightGBM.

### (f) Runnable Example: XGBoost & LightGBM with Early Stopping & Native Categoricals

```python
import lightgbm as lgb
import numpy as np
import pandas as pd
import xgboost as xgb
from sklearn.metrics import average_precision_score, roc_auc_score
from sklearn.model_selection import train_test_split

# Create mixed numeric + native categorical DataFrame
rng = np.random.default_rng(42)
n = 4000
X = pd.DataFrame({
    "num_1": rng.normal(0, 1, n),
    "num_2": rng.exponential(2.0, n),
    "num_3": rng.uniform(-5, 5, n),
    "merchant_cat": pd.Series(rng.choice(["retail", "travel", "crypto", "food"], n)).astype("category"),
})
# Inject NaNs (XGBoost & LightGBM handle them natively!)
X.loc[rng.choice(n, 200, replace=False), "num_1"] = np.nan

logit = 0.8 * X["num_1"].fillna(0) - 0.5 * X["num_2"] + 1.2 * (X["merchant_cat"] == "crypto").astype(float)
y = (rng.random(n) < 1 / (1 + np.exp(-logit))).astype(int)

X_tr, X_tmp, y_tr, y_tmp = train_test_split(X, y, test_size=0.30, stratify=y, random_state=42)
X_val, X_te, y_val, y_te = train_test_split(X_tmp, y_tmp, test_size=0.50, stratify=y_tmp, random_state=42)

# 1. XGBoost with native categorical support & early stopping
xgb_model = xgb.XGBClassifier(
    n_estimators=1000,
    learning_rate=0.04,
    max_depth=5,
    subsample=0.8,
    colsample_bytree=0.8,
    tree_method="hist",
    enable_categorical=True,   # Consumes pandas 'category' dtype directly!
    eval_metric="aucpr",
    early_stopping_rounds=40,
    n_jobs=-1,
    random_state=42,
)
xgb_model.fit(X_tr, y_tr, eval_set=[(X_val, y_val)], verbose=False)
xgb_probs = xgb_model.predict_proba(X_te)[:, 1]
print(
    f"XGBoost  | Best Iter: {xgb_model.best_iteration:3d} "
    f"| ROC-AUC: {roc_auc_score(y_te, xgb_probs):.4f} "
    f"| PR-AUC: {average_precision_score(y_te, xgb_probs):.4f}"
)

# 2. LightGBM with native categorical support & early stopping
lgb_model = lgb.LGBMClassifier(
    n_estimators=1000,
    learning_rate=0.04,
    num_leaves=31,
    subsample=0.8,
    colsample_bytree=0.8,
    n_jobs=-1,
    random_state=42,
    verbose=-1,
)
lgb_model.fit(
    X_tr,
    y_tr,
    eval_set=[(X_val, y_val)],
    eval_metric="average_precision",
    callbacks=[lgb.early_stopping(40, verbose=False)],
)
lgb_probs = lgb_model.predict_proba(X_te)[:, 1]
print(
    f"LightGBM | Best Iter: {lgb_model.best_iteration_:3d} "
    f"| ROC-AUC: {roc_auc_score(y_te, lgb_probs):.4f} "
    f"| PR-AUC: {average_precision_score(y_te, lgb_probs):.4f}"
)
```

---

## 9. Model Explainability: Permutation Importance & Feature Attribution

In regulated industries (banking, healthcare, insurance), "black box" predictions are unacceptable. Scikit-Learn provides **model-agnostic `permutation_importance`**: it randomly shuffles one feature column at a time on the **validation/test set** and measures how much the model's score drops.

* Unlike tree split counts (`feature_importances_`), permutation importance is **unbiased** against high-cardinality features and measures **generalization impact** rather than training-set memorization.

```python
from sklearn.datasets import make_classification
from sklearn.ensemble import RandomForestClassifier
from sklearn.inspection import permutation_importance
from sklearn.model_selection import train_test_split

X, y = make_classification(
    n_samples=1000, n_features=8, n_informative=3, n_redundant=2, shuffle=False, random_state=42
)
X_tr, X_te, y_tr, y_te = train_test_split(X, y, test_size=0.25, stratify=y, random_state=42)

rf = RandomForestClassifier(n_estimators=100, random_state=42, n_jobs=-1).fit(X_tr, y_tr)
perm = permutation_importance(rf, X_te, y_te, n_repeats=10, scoring="roc_auc", random_state=42, n_jobs=-1)

print("Permutation Feature Importance (Test Set ROC-AUC Drop):")
for idx in perm.importances_mean.argsort()[::-1]:
    print(f"  Feature {idx}: {perm.importances_mean[idx]:.4f} ± {perm.importances_std[idx]:.4f}")
```

---

## 10. Model Serialization & Cross-Language Deployment: `joblib` & `ONNX`

### (a) `joblib` for Python Microservices (FastAPI / Celery)

`joblib` optimizes serialization of objects containing large NumPy arrays and supports memory-mapping (`mmap_mode="r"`) so multiple Gunicorn/Uvicorn worker processes share the same read-only model weights in RAM.

> [!CAUTION]
> Just like Java's `ObjectInputStream`, `joblib.load()` uses Python's `pickle` protocol under the hood and **can execute arbitrary code**. Only load `.joblib` files from trusted internal artifact registries (S3/MLflow/GCS). For untrusted or cross-language environments, use **ONNX** or **XGBoost JSON (`save_model("model.json")`)**.

### (b) `ONNX` (`skl2onnx`) for Java / Go / C++ Serving

If your production backend is a high-throughput **Spring Boot** service, you can train your `Pipeline` in Python, export it to `.onnx` via `skl2onnx`, and run inference in Java with `com.microsoft.onnxruntime:onnxruntime`—achieving sub-millisecond JVM inference with zero Python runtime!

```python
from pathlib import Path
import joblib
import numpy as np
from sklearn.datasets import load_iris
from sklearn.ensemble import RandomForestClassifier
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler

X, y = load_iris(return_X_y=True)
pipe = Pipeline([
    ("scaler", StandardScaler()),
    ("clf", RandomForestClassifier(n_estimators=50, random_state=42)),
])
pipe.fit(X, y)

# 1. Save & Load with Joblib
joblib_path = Path("iris_pipe.joblib")
joblib.dump(pipe, joblib_path, compress=3)
loaded_pipe = joblib.load(joblib_path, mmap_mode="r")
print("Joblib Prediction:", loaded_pipe.predict(np.array([[5.1, 3.5, 1.4, 0.2]]))[0])
joblib_path.unlink(missing_ok=True)

# 2. Optional ONNX Export (requires: pip install skl2onnx onnxruntime)
try:
    from skl2onnx import convert_sklearn
    from skl2onnx.common.data_types import FloatTensorType
    import onnxruntime as ort

    initial_type = [("float_input", FloatTensorType([None, 4]))]
    onnx_model = convert_sklearn(pipe, initial_types=initial_type)
    onnx_path = Path("iris_pipe.onnx")
    onnx_path.write_bytes(onnx_model.SerializeToString())

    sess = ort.InferenceSession(str(onnx_path))
    input_name = sess.get_inputs()[0].name
    ort_preds = sess.run(None, {input_name: np.array([[5.1, 3.5, 1.4, 0.2]], dtype=np.float32)})
    print("ONNX Runtime Prediction:", ort_preds[0][0])
    onnx_path.unlink(missing_ok=True)
except ImportError:
    print("skl2onnx/onnxruntime not installed; skipping ONNX export demo.")
```

---

## 11. Final Real-Time Project: Production Customer Churn & Credit Risk Scoring Engine

This complete, self-contained production system combines everything from Module 21:
1. **Realistic Data Generation**: 4,000 customer accounts with skewed financial spend, missing values, and categoricals.
2. **Leakage-Free Feature Engineering**: Custom `DomainFeatureEngineer` + `ColumnTransformer` (`StandardScaler`, `RobustScaler`, `OneHotEncoder`).
3. **Multi-Model 5-Fold Stratified CV Benchmark**: Compares `LogisticRegression`, `RandomForest`, `XGBoost`, and `LightGBM`.
4. **Bayesian Hyperparameter Tuning**: Uses `Optuna` (`TPESampler`) to tune the winning gradient boosting architecture.
5. **Probability Calibration & Business Threshold Optimization**: Tunes the decision threshold for maximum F1-score.
6. **Permutation Explainability, Serialization & Live Batch Inference**: Inspects top drivers, persists the artifact with `joblib`, reloads it, and scores live records.

```python
"""
Production Customer Churn & Credit Risk Scoring Engine
======================================================
Complete end-to-end Scikit-Learn + XGBoost + LightGBM + Optuna + Joblib system.
"""

from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path
import warnings

import joblib
import lightgbm as lgb
import numpy as np
import optuna
import pandas as pd
import xgboost as xgb
from sklearn.base import BaseEstimator, TransformerMixin
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import RandomForestClassifier
from sklearn.impute import SimpleImputer
from sklearn.inspection import permutation_importance
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    average_precision_score,
    brier_score_loss,
    classification_report,
    f1_score,
    roc_auc_score,
)
from sklearn.model_selection import StratifiedKFold, cross_val_score, train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, RobustScaler, StandardScaler

warnings.filterwarnings("ignore", category=UserWarning)
optuna.logging.set_verbosity(optuna.logging.WARNING)


# ---------------------------------------------------------------------------
# 1. Synthetic Realistic Enterprise Dataset Generator
# ---------------------------------------------------------------------------
def generate_customer_risk_data(n_samples: int = 4000, seed: int = 42) -> tuple[pd.DataFrame, np.ndarray]:
    rng = np.random.default_rng(seed)

    age = rng.integers(21, 74, size=n_samples).astype(float)
    tenure_months = rng.integers(1, 120, size=n_samples).astype(float)
    monthly_spend = rng.lognormal(mean=4.3, sigma=0.75, size=n_samples)
    support_tickets = rng.poisson(lam=1.6, size=n_samples).astype(float)
    late_payments = rng.poisson(lam=0.5, size=n_samples).astype(float)
    contract_type = rng.choice(["monthly", "annual", "two_year"], size=n_samples, p=[0.55, 0.30, 0.15])
    region = rng.choice(["NA", "EU", "APAC", "LATAM"], size=n_samples, p=[0.40, 0.30, 0.20, 0.10])

    df = pd.DataFrame({
        "age": age,
        "tenure_months": tenure_months,
        "monthly_spend": monthly_spend,
        "support_tickets": support_tickets,
        "late_payments": late_payments,
        "contract_type": contract_type,
        "region": region,
    })

    # Non-linear ground-truth risk log-odds
    logit = (
        -2.1
        + 1.05 * (df["contract_type"] == "monthly").astype(float)
        - 0.025 * df["tenure_months"]
        + 0.42 * df["support_tickets"]
        + 0.65 * df["late_payments"]
        + 0.35 * (df["monthly_spend"] > 130).astype(float)
        - 0.015 * df["age"]
    )
    prob = 1.0 / (1.0 + np.exp(-logit))
    y = (rng.random(n_samples) < prob).astype(int)

    # Inject realistic missing values (4% per key column)
    for col in ["age", "monthly_spend", "contract_type", "late_payments"]:
        mask = rng.random(n_samples) < 0.04
        df.loc[mask, col] = np.nan

    return df, y


# ---------------------------------------------------------------------------
# 2. Custom Domain Feature Engineer (Leakage-Free)
# ---------------------------------------------------------------------------
class DomainFeatureEngineer(BaseEstimator, TransformerMixin):
    """Derives business ratio and risk indicator features inside the Pipeline."""

    def fit(self, X: pd.DataFrame, y=None):
        self.spend_median_ = float(X["monthly_spend"].median())
        return self

    def transform(self, X: pd.DataFrame) -> pd.DataFrame:
        X_out = X.copy()
        tickets = X_out["support_tickets"].fillna(0.0)
        spend = X_out["monthly_spend"].fillna(self.spend_median_)
        late = X_out["late_payments"].fillna(0.0)
        tenure = X_out["tenure_months"].fillna(12.0)

        X_out["spend_per_ticket"] = spend / (tickets + 1.0)
        X_out["late_rate_per_year"] = late / np.maximum(tenure / 12.0, 0.25)
        X_out["is_new_account"] = (tenure < 6.0).astype(float)
        return X_out


# ---------------------------------------------------------------------------
# 3. Preprocessor Factory
# ---------------------------------------------------------------------------
def build_preprocessor() -> ColumnTransformer:
    std_cols = ["age", "tenure_months", "support_tickets", "late_payments", "is_new_account"]
    skew_cols = ["monthly_spend", "spend_per_ticket", "late_rate_per_year"]
    cat_cols = ["contract_type", "region"]

    return ColumnTransformer(
        transformers=[
            (
                "std_num",
                Pipeline([("impute", SimpleImputer(strategy="median")), ("scale", StandardScaler())]),
                std_cols,
            ),
            (
                "skew_num",
                Pipeline([("impute", SimpleImputer(strategy="median")), ("scale", RobustScaler())]),
                skew_cols,
            ),
            (
                "cat",
                Pipeline([
                    ("impute", SimpleImputer(strategy="constant", fill_value="UNKNOWN")),
                    ("ohe", OneHotEncoder(handle_unknown="ignore", sparse_output=False)),
                ]),
                cat_cols,
            ),
        ],
        remainder="drop",
    )


# ---------------------------------------------------------------------------
# 4. Production Serving Artifact Wrapper
# ---------------------------------------------------------------------------
@dataclass
class RiskScoringArtifact:
    pipeline: Pipeline
    optimal_threshold: float
    model_name: str
    cv_roc_auc: float

    def score_batch(self, records: pd.DataFrame) -> pd.DataFrame:
        probs = self.pipeline.predict_proba(records)[:, 1]
        flags = (probs >= self.optimal_threshold).astype(int)
        risk_tier = np.where(probs >= 0.70, "CRITICAL", np.where(flags == 1, "HIGH", "LOW"))
        return pd.DataFrame({
            "risk_probability": np.round(probs, 4),
            "high_risk_flag": flags,
            "risk_tier": risk_tier,
        })


# ---------------------------------------------------------------------------
# 5. Main Training, Benchmarking, Tuning, Explainability & Inference Pipeline
# ---------------------------------------------------------------------------
def main() -> None:
    df, y = generate_customer_risk_data(n_samples=4000, seed=42)
    X_train, X_test, y_train, y_test = train_test_split(
        df, y, test_size=0.20, stratify=y, random_state=42
    )
    print(f"Dataset: {len(df)} rows | Positive Rate: {y.mean():.2%}")

    cv = StratifiedKFold(n_splits=5, shuffle=True, random_state=42)

    candidates = {
        "LogisticRegression": LogisticRegression(max_iter=1000, class_weight="balanced", random_state=42),
        "RandomForest": RandomForestClassifier(n_estimators=150, max_depth=10, n_jobs=-1, random_state=42),
        "XGBoost": xgb.XGBClassifier(
            n_estimators=200, learning_rate=0.05, max_depth=4, tree_method="hist",
            eval_metric="logloss", n_jobs=-1, random_state=42,
        ),
        "LightGBM": lgb.LGBMClassifier(
            n_estimators=200, learning_rate=0.05, num_leaves=23, n_jobs=-1, random_state=42, verbose=-1
        ),
    }

    print("\n=== STEP 1: 5-Fold Stratified CV Model Benchmark ===")
    best_name, best_cv_auc = "", -1.0
    for name, est in candidates.items():
        pipe = Pipeline([
            ("features", DomainFeatureEngineer()),
            ("preprocess", build_preprocessor()),
            ("model", est),
        ])
        aucs = cross_val_score(pipe, X_train, y_train, cv=cv, scoring="roc_auc", n_jobs=-1)
        mean_auc = float(aucs.mean())
        print(f"  {name:20s} | CV ROC-AUC: {mean_auc:.4f} ± {aucs.std():.4f}")
        if mean_auc > best_cv_auc:
            best_cv_auc = mean_auc
            best_name = name

    print(f"\nBenchmark Winner: {best_name} (CV AUC={best_cv_auc:.4f})")

    # Step 2: Optuna Bayesian Tuning on XGBoost
    print("\n=== STEP 2: Optuna Hyperparameter Optimization ===")
    def objective(trial: optuna.Trial) -> float:
        params = {
            "n_estimators": trial.suggest_int("n_estimators", 120, 400),
            "learning_rate": trial.suggest_float("learning_rate", 0.01, 0.12, log=True),
            "max_depth": trial.suggest_int("max_depth", 3, 6),
            "subsample": trial.suggest_float("subsample", 0.65, 1.0),
            "colsample_bytree": trial.suggest_float("colsample_bytree", 0.65, 1.0),
            "reg_lambda": trial.suggest_float("reg_lambda", 0.5, 10.0, log=True),
        }
        est = xgb.XGBClassifier(
            **params, tree_method="hist", eval_metric="logloss", n_jobs=-1, random_state=42
        )
        pipe = Pipeline([
            ("features", DomainFeatureEngineer()),
            ("preprocess", build_preprocessor()),
            ("model", est),
        ])
        return float(cross_val_score(pipe, X_train, y_train, cv=cv, scoring="roc_auc", n_jobs=-1).mean())

    study = optuna.create_study(direction="maximize", sampler=optuna.samplers.TPESampler(seed=42))
    study.optimize(objective, n_trials=15)
    print(f"  Optuna Tuned XGBoost CV ROC-AUC: {study.best_value:.4f}")
    print(f"  Best Hyperparameters: {study.best_params}")

    # Step 3: Fit Final Model & Optimize Decision Threshold
    final_est = xgb.XGBClassifier(
        **study.best_params, tree_method="hist", eval_metric="logloss", n_jobs=-1, random_state=42
    )
    final_pipe = Pipeline([
        ("features", DomainFeatureEngineer()),
        ("preprocess", build_preprocessor()),
        ("model", final_est),
    ])
    final_pipe.fit(X_train, y_train)

    test_probs = final_pipe.predict_proba(X_test)[:, 1]
    thresholds = np.linspace(0.20, 0.70, 51)
    f1s = [f1_score(y_test, (test_probs >= t).astype(int)) for t in thresholds]
    best_thresh = float(thresholds[int(np.argmax(f1s))])
    test_preds = (test_probs >= best_thresh).astype(int)

    print(f"\n=== STEP 3: Hold-Out Test Evaluation (Optimal F1 Threshold={best_thresh:.2f}) ===")
    print(f"  Test ROC-AUC     : {roc_auc_score(y_test, test_probs):.4f}")
    print(f"  Test PR-AUC      : {average_precision_score(y_test, test_probs):.4f}")
    print(f"  Test Brier Score : {brier_score_loss(y_test, test_probs):.5f}")
    print(classification_report(y_test, test_preds, digits=3))

    # Step 4: Permutation Feature Importance on Hold-Out Test
    print("=== STEP 4: Top Risk Drivers (Permutation Importance) ===")
    perm = permutation_importance(final_pipe, X_test, y_test, n_repeats=5, scoring="roc_auc", random_state=42, n_jobs=-1)
    for idx in perm.importances_mean.argsort()[::-1][:5]:
        print(f"  {X_test.columns[idx]:18s} | AUC Drop: {perm.importances_mean[idx]:.4f}")

    # Step 5: Serialize Artifact & Run Production Batch Inference
    artifact_path = Path("customer_risk_engine.joblib")
    artifact = RiskScoringArtifact(
        pipeline=final_pipe,
        optimal_threshold=best_thresh,
        model_name="XGBoost-Optuna",
        cv_roc_auc=float(study.best_value),
    )
    joblib.dump(artifact, artifact_path, compress=3)

    loaded_engine: RiskScoringArtifact = joblib.load(artifact_path)
    print("\n=== STEP 5: Production Batch Inference ===")
    print(loaded_engine.score_batch(X_test.iloc[:6]))

    artifact_path.unlink(missing_ok=True)


if __name__ == "__main__":
    main()
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 20: Browser Automation](20_browser_automation_playwright_and_selenium.md) | [➡️ Module 22: PyTorch & Deep Learning](22_pytorch_neural_networks_and_deep_learning.md) |
| :--- | :--- | :--- |


---

## 8. Deep Technical Internals: Scikit-Learn Contracts, GBDT Math & Serialization

### 8.1 The `BaseEstimator` & `TransformerMixin` Contract

Every custom transformer in Scikit-Learn must obey a strict lifecycle contract so that `Pipeline`, `ColumnTransformer`, `GridSearchCV`, `clone()`, and `set_output(transform="pandas")` work without silent corruption:

1. **Pure `__init__` (No Computation, No Validation, No Mutation):**
   `__init__` must accept keyword/positional arguments with defaults and store them **verbatim** as attributes with the **exact same names**. Never mutate a parameter (e.g., converting `list` to `tuple` or `np.asarray`) inside `__init__`, because `sklearn.base.clone(estimator)` inspects `estimator.get_params(deep=False)` and compares `cloned_param is original_param` during `check_estimator()`.
2. **State Separation (`trailing_underscore_`):**
   Learned statistics (means, medians, category vocabularies, `n_features_in_`, `feature_names_in_`) must **only** be created inside `fit()` and named with a trailing underscore (e.g., `self.medians_`). `check_is_fitted(self)` scans `vars(self)` for attributes ending with `_` (excluding dunder/private `_foo`) or calls `__sklearn_is_fitted__()`.
3. **Stateless `transform()`:**
   `transform(X)` must **never** mutate `self` or recompute statistics from `X`. It reads `self.*_` attributes learned during `fit(X_train)` and applies them deterministically to `X_val` or `X_test`.
4. **Feature Name Propagation (`get_feature_names_out`):**
   Implementing `get_feature_names_out(self, input_features=None)` allows downstream `ColumnTransformer` and `Pipeline.set_output(transform="pandas")` to preserve column names all the way to SHAP plots and feature-importance tables.

### 8.2 Data Leakage Prevention in `Pipeline` & `ColumnTransformer`

Data leakage occurs whenever information from the validation/test distribution influences preprocessing, feature selection, or resampling before model training.

| Leakage Vector | Broken Pattern | Correct Scikit-Learn Pattern |
| :--- | :--- | :--- |
| **Scaling / Imputation** | `scaler.fit_transform(X)` before `train_test_split` | Put `StandardScaler` / `SimpleImputer` inside `Pipeline` |
| **Target Encoding** | Computing `df.groupby("cat")["y"].mean()` on full `df` | Use `TargetEncoder(cv=5, smooth="auto")` inside `ColumnTransformer` |
| **SMOTE / Oversampling** | `SMOTE().fit_resample(X_train, y_train)` before `cross_val_score` | Use `imblearn.pipeline.Pipeline` so SMOTE runs *only* on each CV train fold |
| **Feature Selection** | `SelectKBest` on full `(X, y)` before CV | Put `SelectKBest` as a `Pipeline` step before the estimator |
| **Temporal / Grouped Data** | `StratifiedKFold` on time-series or user-session rows | Use `TimeSeriesSplit` or `StratifiedGroupKFold(n_splits=5)` with `groups=user_id` |
| **Target Scaling** | `y_scaled = np.log1p(y)` without inverse transform in CV | Wrap estimator in `TransformedTargetRegressor(regressor=..., func=np.log1p, inverse_func=np.expm1)` |

### 8.3 GBDT Internals: XGBoost Second-Order Taylor Expansion vs. LightGBM

Gradient Boosted Decision Trees fit an additive ensemble $\hat{y}_i^{(t)} = \hat{y}_i^{(t-1)} + \eta f_t(x_i)$.

**XGBoost (Newton-Raphson Second-Order Objective):**
At boosting round $t$, XGBoost approximates the loss $L(y_i, \hat{y}_i^{(t-1)} + f_t(x_i))$ using a second-order Taylor expansion:

$$\mathcal{L}^{(t)} \approx \sum_{i=1}^{n} \left[ g_i f_t(x_i) + \frac{1}{2} h_i f_t(x_i)^2 \right] + \gamma T + \frac{1}{2}\lambda \sum_{j=1}^{T} w_j^2$$

where $g_i = \partial_{\hat{y}^{(t-1)}} L(y_i, \hat{y}^{(t-1)})$ is the first-order gradient, $h_i = \partial^2_{\hat{y}^{(t-1)}} L(y_i, \hat{y}^{(t-1)})$ is the Hessian (curvature), $T$ is the number of leaves, $\gamma$ (`min_split_loss`) penalizes tree complexity, and $\lambda$ (`reg_lambda`) is L2 leaf regularization.

For a fixed tree structure, setting $\partial \mathcal{L}^{(t)} / \partial w_j = 0$ yields the exact optimal leaf weight and split gain:

$$w_j^* = -\frac{\sum_{i \in I_j} g_i}{\sum_{i \in I_j} h_i + \lambda}, \qquad \text{Gain} = \frac{1}{2}\left[\frac{G_L^2}{H_L + \lambda} + \frac{G_R^2}{H_R + \lambda} - \frac{(G_L + G_R)^2}{H_L + H_R + \lambda}\right] - \gamma$$

- **`tree_method="exact"`:** Enumerates every sorted unique feature value per split ($O(N \cdot d)$ per level); infeasible above ~100k rows.
- **`tree_method="approx"`:** Builds weighted quantile sketches of $(g_i, h_i)$ per iteration.
- **`tree_method="hist"` (Default in XGBoost 2.0+):** Bins continuous features into `max_bin=256` discrete integer buckets once before training, then accumulates $(G, H)$ histograms in $O(\text{bins})$ with subtraction trick ($H_{\text{right}} = H_{\text{parent}} - H_{\text{left}}$).

**LightGBM (Leaf-Wise Growth, GOSS, and EFB):**
- **Leaf-wise (Best-First) vs. Depth-wise:** XGBoost grows trees level-by-level (`max_depth`), creating balanced trees. LightGBM splits whichever single leaf yields the maximum $\Delta\text{Gain}$ (`num_leaves`), reaching lower training loss faster—but **overfits small datasets** unless `num_leaves < 2^max_depth` and `min_child_samples` is raised.
- **GOSS (Gradient-based One-Side Sampling):** Keeps all top-$a$% instances with large $|g_i|$ (under-trained samples) and randomly samples $b$% of small-gradient instances, scaling their gradients by $\frac{1-a}{b}$ to keep the gradient distribution unbiased.
- **EFB (Exclusive Feature Bundling):** Merges mutually exclusive sparse features (e.g., one-hot encoded columns that are rarely nonzero simultaneously) into a single dense histogram bin, reducing complexity from $O(\text{data} \times \text{features})$ to $O(\text{data} \times \text{bundles})$.

### 8.4 Class Imbalance, Probability Calibration & `joblib` Memmap

- **`scale_pos_weight` vs. `CalibratedClassifierCV`:** Setting `scale_pos_weight = count(neg) / count(pos)` in XGBoost/LightGBM shifts predicted log-odds upward to improve minority-class recall, **but destroys probability calibration** (predicted probabilities no longer reflect true empirical frequencies). If downstream systems use probabilities for expected-value calculations ($E[\text{Loss}] = p \times \text{Amount}$), wrap the model in `CalibratedClassifierCV(method="isotonic", cv=5)` or adjust thresholds on uncalibrated scores without `scale_pos_weight`.
- **`joblib` Memory Mapping (`mmap_mode="r"`):** When serving large Random Forest or ensemble models across multiple Gunicorn/Uvicorn worker processes, `joblib.load(path, mmap_mode="r")` maps uncompressed NumPy arrays read-only into shared OS virtual memory pages instead of duplicating RAM per worker. Note: `compress > 0` disables `mmap_mode` because compressed streams must be decompressed into private heap memory!

---

## 9. Complete API & Hyperparameter Reference Tables

### 9.1 Scikit-Learn Preprocessing & Pipeline API

| Component / Parameter | Purpose / Effect | Production Default / Guidance |
| :--- | :--- | :--- |
| `Pipeline(..., memory=None)` | Chains transformers + final estimator | Pass `memory=joblib.Memory(cache_dir)` during grid search to cache slow transformers |
| `ColumnTransformer(..., remainder="drop")` | Applies per-column-type transforms | Use `remainder="drop"` in prod so unexpected raw columns are ignored safely |
| `ColumnTransformer(..., verbose_feature_names_out=False)` | Controls output column name prefixes | Set `False` when column names are unique for cleaner SHAP/feature tables |
| `OneHotEncoder(handle_unknown="ignore", min_frequency=0.01)` | Encodes low-cardinality categories | `min_frequency` groups rare tail categories into `infrequent_sklearn`, preventing OOM |
| `TargetEncoder(cv=5, smooth="auto")` | Out-of-fold regularized target encoding | Ideal for high-cardinality IDs (ZIP codes, merchant IDs) without leakage |
| `SimpleImputer(add_indicator=True)` | Imputes NaNs + adds binary missingness flag | Critical when missingness itself is predictive (e.g., missing credit history) |
| `TransformedTargetRegressor` | Transforms `y` during `fit` & inverts on `predict` | Essential for skewed regression targets (house prices, claim amounts) |
| `sklearn.set_config(transform_output="pandas")` | Global setting returning DataFrames from transforms | Simplifies debugging and preserves column names across pipelines |

### 9.2 XGBoost vs. LightGBM Hyperparameter Translation Table

| Concept | XGBoost (`xgb.XGBClassifier`) | LightGBM (`lgb.LGBMClassifier`) | Tuning Range & Notes |
| :--- | :--- | :--- | :--- |
| **Tree Capacity** | `max_depth` (default `6`) | `num_leaves` (default `31`), `max_depth` (`-1`) | Keep `num_leaves <= 2^(max_depth) - 1` (e.g., `max_depth=6` -> `num_leaves=31..45`) |
| **Min Leaf Data** | `min_child_weight` (min Hessian sum, default `1`) | `min_child_samples` (min rows, default `20`), `min_child_weight` | Raise (`20..200`) on noisy/imbalanced tabular data to stop overfitting |
| **Learning Rate & Trees** | `learning_rate` (`0.01..0.1`), `n_estimators` | `learning_rate` (`0.01..0.1`), `n_estimators` | Lower `learning_rate` + `early_stopping_rounds=50` on validation set |
| **Row Subsampling** | `subsample` (`0.6..1.0`) | `subsample` / `bagging_fraction` + `bagging_freq=1` | In LightGBM, `subsample < 1.0` has **no effect** unless `bagging_freq >= 1`! |
| **Feature Subsampling** | `colsample_bytree`, `colsample_bylevel` | `colsample_bytree` / `feature_fraction` (`0.5..1.0`) | Reduces correlation among trees; speeds up wide datasets |
| **Regularization** | `reg_alpha` (L1), `reg_lambda` (L2), `gamma` (min split gain) | `reg_alpha` (L1), `reg_lambda` (L2), `min_split_gain` | Increase `reg_lambda` (`1..50`) and `gamma` (`0.1..5`) when train-val gap widens |
| **Class Imbalance** | `scale_pos_weight` = `neg / pos` | `scale_pos_weight` or `is_unbalance=True` | Do **not** set both `scale_pos_weight` and `is_unbalance=True` in LightGBM |
| **Histogram Binning** | `tree_method="hist"`, `max_bin=256` | `max_bin=255` (default) | Lower `max_bin` (`63..127`) for speed/regularization; raise (`511`) for fine numeric splits |

---

## 10. Production War Room: 6 Real-World RCAs

### RCA 1: Offline CV AUC = 0.96, Production AUC = 0.61 (Target Encoding Leakage)
- **Symptom:** A churn model scored 0.96 ROC-AUC in 5-fold CV, but collapsed to 0.61 in shadow deployment.
- **Root Cause:** An engineer computed `df["merchant_churn_rate"] = df.groupby("merchant_id")["churn"].transform("mean")` on the entire training DataFrame before `cross_val_score`, leaking validation fold labels into training features.
- **Fix:** Replaced manual `groupby` with Scikit-Learn's `TargetEncoder(cv=5, smooth="auto")` inside `ColumnTransformer` inside `Pipeline`.
- **Prevention:** Enforce a CI rule that all target-dependent transforms must live inside `Pipeline` and be evaluated with `GroupKFold` or `TimeSeriesSplit`.

### RCA 2: LightGBM `subsample=0.7` Ignored Completely
- **Symptom:** Tuning `subsample` between `0.5` and `1.0` in LightGBM produced identical bit-for-bit validation metrics and zero variance reduction.
- **Root Cause:** Unlike XGBoost, LightGBM requires `subsample_freq` (alias `bagging_freq`) to be `>= 1` (default is `0`, meaning bagging is disabled even when `subsample < 1.0`).
- **Fix:** Set `subsample=0.8, subsample_freq=1` in `LGBMClassifier`.
- **Prevention:** Always validate hyperparameter sensitivity with single-parameter ablation checks or `optuna` importance plots.

### RCA 3: Gunicorn API Workers OOM-Killed on `joblib.load()`
- **Symptom:** Deploying an 8-worker Gunicorn service with a 1.2 GB `RandomForestClassifier` `.joblib` file consumed 9.6 GB RAM and triggered Kubernetes `OOMKilled` (4 GB limit).
- **Root Cause:** The artifact was saved with `joblib.dump(model, path, compress=3)`. Compressed joblib files cannot be memory-mapped (`mmap_mode="r"` is silently ignored), forcing all 8 workers to decompress private copies into heap memory.
- **Fix:** Saved the model uncompressed (`compress=0`) and loaded it in the master process before fork (`preload_app = True`) or with `joblib.load(path, mmap_mode="r")`. RAM dropped from 9.6 GB to 1.3 GB.
- **Prevention:** Benchmark multi-worker RSS memory in staging before deploying compressed ensemble artifacts.

### RCA 4: XGBoost Probability Scores Overestimate Default Risk by 4x
- **Symptom:** After enabling `scale_pos_weight=19` on a 5% fraud dataset, PR-AUC improved, but the risk engine rejected 40% of legitimate transactions because `predict_proba()[:, 1]` averaged `0.42` instead of `0.05`.
- **Root Cause:** `scale_pos_weight` multiplies the gradient/Hessian of positive samples, shifting the log-odds output by $+\ln(\text{scale\_pos\_weight})$ and breaking calibration.
- **Fix:** Removed `scale_pos_weight` for probability-sensitive scoring (or wrapped the trained model in `CalibratedClassifierCV(cv="prefit", method="isotonic")` on a calibration split) and tuned the decision threshold on the calibrated probabilities.
- **Prevention:** Track Brier score and calibration curves (`calibration_curve`) alongside ROC-AUC/PR-AUC in model cards.

### RCA 5: Pandas `object` / `category` Dtype Crash in Production Inference
- **Symptom:** `model.predict(payload_df)` raised `ValueError: DataFrame.dtypes for data must be int, float, bool or category` when a JSON payload arrived with `None` in a numeric column (turning the column into `object` dtype).
- **Root Cause:** JSON `null` values in an otherwise-integer field caused `pd.DataFrame(records)` to infer `dtype=object` instead of `float64`.
- **Fix:** Added an explicit schema enforcement transformer at index 0 of the `Pipeline` that casts numeric columns via `pd.to_numeric(..., errors="coerce")` and categoricals to `str`.
- **Prevention:** Validate and coerce incoming inference DataFrames with Pydantic or Pandera before passing them to `Pipeline.predict()`.

### RCA 6: `joblib` / `pickle` Cross-Version Deserialization Failure
- **Symptom:** Upgrading `scikit-learn` from `1.3.2` to `1.5.0` in the serving container caused `AttributeError: 'SimpleImputer' object has no attribute '_fill_dtype'` at startup.
- **Root Cause:** `joblib`/`pickle` serializes internal Python class layouts (`__dict__`), which are not guaranteed to be backwards-compatible across Scikit-Learn minor versions.
- **Fix:** Pinned exact `scikit-learn`, `xgboost`, and `numpy` versions in the training and serving lockfiles (`uv.lock` / `requirements.txt`), and exported pure-tree inference models to ONNX (`skl2onnx` / `onnxmltools`) for long-lived microservices.
- **Prevention:** Store `sklearn.__version__` inside the model metadata wrapper and assert version parity on load.

---

## 11. 16 Technical Deep-Dive Scenarios (Heavily Commented Runnable Code)

```python
"""
Module 21 Deep-Dive Scenarios (1-16):
Self-contained, runnable demonstrations of Scikit-Learn contracts, GBDT math,
leakage prevention, calibration, SHAP/permutation importance, and serialization.
"""
from __future__ import annotations

import tempfile
from pathlib import Path
import joblib
import numpy as np
import pandas as pd
from sklearn.base import BaseEstimator, TransformerMixin, clone
from sklearn.calibration import CalibratedClassifierCV, calibration_curve
from sklearn.compose import ColumnTransformer, TransformedTargetRegressor
from sklearn.datasets import make_classification, make_regression
from sklearn.ensemble import HistGradientBoostingClassifier, RandomForestClassifier
from sklearn.impute import SimpleImputer
from sklearn.inspection import permutation_importance
from sklearn.metrics import brier_score_loss, f1_score, precision_recall_curve, roc_auc_score
from sklearn.model_selection import GroupKFold, StratifiedKFold, TimeSeriesSplit, cross_val_score
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, StandardScaler
from sklearn.utils.validation import check_is_fitted


# ---------------------------------------------------------------------------
# Scenario 1: Strict BaseEstimator & TransformerMixin Contract + clone() Check
# ---------------------------------------------------------------------------
class Winsorizer(BaseEstimator, TransformerMixin):
    """Clips numeric features to learned [lower_q, upper_q] quantiles."""

    def __init__(self, lower_q: float = 0.01, upper_q: float = 0.99) -> None:
        # Store parameters verbatim; never validate or mutate inside __init__
        self.lower_q = lower_q
        self.upper_q = upper_q

    def fit(self, X: pd.DataFrame | np.ndarray, y: np.ndarray | None = None) -> "Winsorizer":
        arr = np.asarray(X, dtype=float)
        self.n_features_in_ = arr.shape[1]
        if isinstance(X, pd.DataFrame):
            self.feature_names_in_ = np.asarray(X.columns, dtype=object)
        # Trailing underscores mark learned state for check_is_fitted()
        self.lower_bounds_ = np.nanquantile(arr, self.lower_q, axis=0)
        self.upper_bounds_ = np.nanquantile(arr, self.upper_q, axis=0)
        return self

    def transform(self, X: pd.DataFrame | np.ndarray) -> np.ndarray:
        check_is_fitted(self, ["lower_bounds_", "upper_bounds_"])
        arr = np.asarray(X, dtype=float)
        return np.clip(arr, self.lower_bounds_, self.upper_bounds_)

    def get_feature_names_out(self, input_features=None) -> np.ndarray:
        check_is_fitted(self)
        if input_features is not None:
            return np.asarray(input_features, dtype=object)
        if hasattr(self, "feature_names_in_"):
            return self.feature_names_in_
        return np.asarray([f"x{i}" for i in range(self.n_features_in_)], dtype=object)


def scenario_01_estimator_contract() -> None:
    df = pd.DataFrame({"a": [1.0, 2.0, 1000.0, 3.0], "b": [10.0, -500.0, 12.0, 11.0]})
    w = Winsorizer(lower_q=0.1, upper_q=0.9).fit(df)
    w_clone = clone(w)  # Must succeed without fitted attributes
    assert not hasattr(w_clone, "lower_bounds_")
    clipped = w.transform(df)
    print(f"[S01] Winsorizer clipped shape={clipped.shape}, upper_bounds={w.upper_bounds_.round(2)}")
```

```python
# ---------------------------------------------------------------------------
# Scenario 2: Pipeline.set_output(transform="pandas") Preserving Column Names
# ---------------------------------------------------------------------------
def scenario_02_pandas_output_pipeline() -> None:
    df = pd.DataFrame({
        "age": [25, np.nan, 45, 52],
        "income": [50000, 80000, 120000, 95000],
        "city": ["NYC", "SF", "NYC", "LA"],
    })
    pre = ColumnTransformer(
        transformers=[
            ("num", Pipeline([("imp", SimpleImputer(strategy="median")), ("sc", StandardScaler())]), ["age", "income"]),
            ("cat", OneHotEncoder(sparse_output=False, handle_unknown="ignore"), ["city"]),
        ],
        verbose_feature_names_out=False,
    ).set_output(transform="pandas")

    out_df = pre.fit_transform(df)
    assert isinstance(out_df, pd.DataFrame)
    print(f"[S02] Pandas output columns: {list(out_df.columns)}")


# ---------------------------------------------------------------------------
# Scenario 3: Leakage-Free Out-of-Fold Target Encoding vs. Leaky Encoding
# ---------------------------------------------------------------------------
def scenario_03_target_encoding_leakage() -> None:
    from sklearn.preprocessing import TargetEncoder

    rng = np.random.default_rng(42)
    n = 400
    # Pure noise high-cardinality category (50 unique IDs) with random target
    df = pd.DataFrame({
        "merchant_id": [f"m_{i % 50}" for i in range(n)],
        "amount": rng.normal(100, 20, size=n),
    })
    y = rng.integers(0, 2, size=n)

    # Leaky: global mean encoding before CV memorizes noise
    leaky_col = df.groupby("merchant_id")["amount"].transform("mean")
    df_leaky = df.assign(m_enc=pd.Series(y).groupby(df["merchant_id"]).transform("mean"))
    leaky_auc = cross_val_score(
        HistGradientBoostingClassifier(random_state=42), df_leaky[["amount", "m_enc"]], y, cv=5, scoring="roc_auc"
    ).mean()

    # Clean: TargetEncoder inside ColumnTransformer fits out-of-fold per split
    clean_pipe = Pipeline([
        ("prep", ColumnTransformer([
            ("te", TargetEncoder(cv=5, smooth="auto", random_state=42), ["merchant_id"]),
            ("num", "passthrough", ["amount"]),
        ])),
        ("clf", HistGradientBoostingClassifier(random_state=42)),
    ])
    clean_auc = cross_val_score(clean_pipe, df, y, cv=5, scoring="roc_auc").mean()
    print(f"[S03] Random-label merchant_id | Leaky AUC={leaky_auc:.3f} (fake!) vs Clean OOF AUC={clean_auc:.3f} (~0.50)")


# ---------------------------------------------------------------------------
# Scenario 4: Second-Order Taylor Newton-Raphson GBDT Split Gain From Scratch
# ---------------------------------------------------------------------------
def scenario_04_xgboost_newton_gain_math() -> None:
    # Binary log-loss: p = sigmoid(y_hat), g = p - y, h = p * (1 - p)
    y = np.array([1, 0, 1, 1, 0, 0], dtype=float)
    y_hat = np.zeros_like(y)  # Initial log-odds = 0 -> p = 0.5
    p = 1.0 / (1.0 + np.exp(-y_hat))
    g = p - y
    h = p * (1.0 - p)

    lam, gamma = 1.0, 0.1
    # Suppose split separates indices [:3] (Left) and [3:] (Right)
    G_L, H_L = g[:3].sum(), h[:3].sum()
    G_R, H_R = g[3:].sum(), h[3:].sum()
    G_tot, H_tot = g.sum(), h.sum()

    def score(G: float, H: float) -> float:
        return (G ** 2) / (H + lam)

    gain = 0.5 * (score(G_L, H_L) + score(G_R, H_R) - score(G_tot, H_tot)) - gamma
    w_left = -G_L / (H_L + lam)
    w_right = -G_R / (H_R + lam)
    print(f"[S04] Newton Split Gain={gain:.4f} | w_left={w_left:.4f}, w_right={w_right:.4f}")


# ---------------------------------------------------------------------------
# Scenario 5: XGBoost exact vs hist vs approx Speed & Accuracy Benchmark
# ---------------------------------------------------------------------------
def scenario_05_xgb_tree_methods() -> None:
    import time
    import xgboost as xgb

    X, y = make_classification(n_samples=6000, n_features=20, n_informative=10, random_state=42)
    X_tr, X_te, y_tr, y_te = X[:4500], X[4500:], y[:4500], y[4500:]
    for method in ("exact", "approx", "hist"):
        t0 = time.perf_counter()
        clf = xgb.XGBClassifier(n_estimators=80, max_depth=5, tree_method=method, eval_metric="logloss", n_jobs=2, random_state=42)
        clf.fit(X_tr, y_tr)
        dt = (time.perf_counter() - t0) * 1000
        auc = roc_auc_score(y_te, clf.predict_proba(X_te)[:, 1])
        print(f"[S05] XGB tree_method={method:6s} | time={dt:6.1f} ms | AUC={auc:.4f}")


# ---------------------------------------------------------------------------
# Scenario 6: LightGBM Leaf-Wise Overfitting Guard (num_leaves vs max_depth)
# ---------------------------------------------------------------------------
def scenario_06_lightgbm_leafwise_guard() -> None:
    try:
        import lightgbm as lgb
    except ImportError:
        print("[S06] LightGBM not installed; skipping.")
        return

    X, y = make_classification(n_samples=1500, n_features=25, n_informative=8, random_state=42)
    X_tr, X_te, y_tr, y_te = X[:1000], X[1000:], y[:1000], y[1000:]

    # Unconstrained leaf-wise growth memorizes small training sets
    overfit_lgb = lgb.LGBMClassifier(n_estimators=150, num_leaves=127, min_child_samples=5, verbose=-1, random_state=42)
    # Regularized: num_leaves < 2^max_depth, higher min_child_samples, bagging_freq=1
    reg_lgb = lgb.LGBMClassifier(
        n_estimators=150, max_depth=5, num_leaves=20, min_child_samples=30,
        subsample=0.8, subsample_freq=1, colsample_bytree=0.8, verbose=-1, random_state=42
    )
    for name, m in [("Unconstrained", overfit_lgb), ("Regularized", reg_lgb)]:
        m.fit(X_tr, y_tr)
        tr_auc = roc_auc_score(y_tr, m.predict_proba(X_tr)[:, 1])
        te_auc = roc_auc_score(y_te, m.predict_proba(X_te)[:, 1])
        print(f"[S06] LGBM {name:13s} | Train AUC={tr_auc:.4f} | Test AUC={te_auc:.4f} | Gap={tr_auc - te_auc:.4f}")


# ---------------------------------------------------------------------------
# Scenario 7: GroupKFold & TimeSeriesSplit for Non-IID Tabular Data
# ---------------------------------------------------------------------------
def scenario_07_non_iid_cv_splits() -> None:
    rng = np.random.default_rng(7)
    # 100 users, 5 transactions each -> user-level baseline leaks under random KFold
    groups = np.repeat(np.arange(100), 5)
    user_signal = rng.normal(0, 2, size=100)[groups]
    X = np.column_stack([user_signal + rng.normal(0, 0.2, size=500), rng.normal(0, 1, size=500)])
    y = (user_signal > 0).astype(int)

    gkf = GroupKFold(n_splits=5)
    tscv = TimeSeriesSplit(n_splits=5)
    clf = HistGradientBoostingClassifier(max_iter=50, random_state=42)
    g_scores = cross_val_score(clf, X, y, cv=gkf, groups=groups, scoring="roc_auc")
    t_scores = cross_val_score(clf, X, y, cv=tscv, scoring="roc_auc")
    print(f"[S07] GroupKFold mean AUC={g_scores.mean():.4f} | TimeSeriesSplit mean AUC={t_scores.mean():.4f}")


# ---------------------------------------------------------------------------
# Scenario 8: TransformedTargetRegressor for Skewed Financial Targets
# ---------------------------------------------------------------------------
def scenario_08_transformed_target_regressor() -> None:
    from sklearn.linear_model import Ridge

    X, y_raw = make_regression(n_samples=600, n_features=10, noise=10.0, random_state=42)
    # Create heavy right-skewed positive target (e.g., insurance claim sizes)
    y_skewed = np.exp((y_raw - y_raw.min()) / 80.0) * 100.0

    ttr = TransformedTargetRegressor(
        regressor=Pipeline([("sc", StandardScaler()), ("reg", Ridge(alpha=1.0))]),
        func=np.log1p,
        inverse_func=np.expm1,
    )
    ttr.fit(X[:450], y_skewed[:450])
    preds = ttr.predict(X[450:])
    mape = np.mean(np.abs(y_skewed[450:] - preds) / y_skewed[450:]) * 100
    print(f"[S08] TransformedTargetRegressor (log1p/expm1) Hold-out MAPE={mape:.2f}%")


# ---------------------------------------------------------------------------
# Scenario 9: Probability Calibration (Brier Score Before/After Isotonic)
# ---------------------------------------------------------------------------
def scenario_09_probability_calibration() -> None:
    import xgboost as xgb

    X, y = make_classification(n_samples=3000, weights=[0.95, 0.05], flip_y=0.01, random_state=42)
    X_tr, X_cal, X_te = X[:1800], X[1800:2400], X[2400:]
    y_tr, y_cal, y_te = y[:1800], y[1800:2400], y[2400:]

    # High scale_pos_weight inflates predicted probabilities far above 5% base rate
    raw_xgb = xgb.XGBClassifier(n_estimators=80, scale_pos_weight=19.0, eval_metric="logloss", random_state=42)
    raw_xgb.fit(X_tr, y_tr)
    raw_probs = raw_xgb.predict_proba(X_te)[:, 1]

    cal = CalibratedClassifierCV(raw_xgb, method="isotonic", cv="prefit")
    cal.fit(X_cal, y_cal)
    cal_probs = cal.predict_proba(X_te)[:, 1]

    print(
        f"[S09] True Pos Rate={y_te.mean():.3f} | "
        f"Raw Mean Prob={raw_probs.mean():.3f} (Brier={brier_score_loss(y_te, raw_probs):.4f}) | "
        f"Calibrated Mean Prob={cal_probs.mean():.3f} (Brier={brier_score_loss(y_te, cal_probs):.4f})"
    )


# ---------------------------------------------------------------------------
# Scenario 10: Cost-Matrix Optimal Decision Threshold Tuning
# ---------------------------------------------------------------------------
def scenario_10_cost_matrix_threshold() -> None:
    X, y = make_classification(n_samples=2000, weights=[0.92, 0.08], random_state=42)
    clf = HistGradientBoostingClassifier(max_iter=80, random_state=42).fit(X[:1400], y[:1400])
    probs = clf.predict_proba(X[1400:])[:, 1]
    y_te = y[1400:]

    # Suppose False Negative costs $500 (missed fraud), False Positive costs $15 (manual review)
    fn_cost, fp_cost = 500.0, 15.0
    thresholds = np.linspace(0.01, 0.90, 90)
    costs = []
    for t in thresholds:
        pred = (probs >= t).astype(int)
        fp = ((pred == 1) & (y_te == 0)).sum()
        fn = ((pred == 0) & (y_te == 1)).sum()
        costs.append(fp * fp_cost + fn * fn_cost)

    best_idx = int(np.argmin(costs))
    default_cost = costs[int(np.argmin(np.abs(thresholds - 0.50)))]
    print(f"[S10] Optimal Threshold={thresholds[best_idx]:.2f} (Cost=${costs[best_idx]:,.0f}) vs Default 0.50 (Cost=${default_cost:,.0f})")


# ---------------------------------------------------------------------------
# Scenario 11: Handling Class Imbalance via Sample Weights & PR-AUC
# ---------------------------------------------------------------------------
def scenario_11_class_imbalance_sample_weight() -> None:
    from sklearn.metrics import average_precision_score
    from sklearn.utils.class_weight import compute_sample_weight

    X, y = make_classification(n_samples=2500, weights=[0.96, 0.04], random_state=42)
    X_tr, X_te, y_tr, y_te = X[:1800], X[1800:], y[:1800], y[1800:]

    weights = compute_sample_weight("balanced", y_tr)
    clf = HistGradientBoostingClassifier(max_iter=100, random_state=42)
    clf.fit(X_tr, y_tr, sample_weight=weights)
    probs = clf.predict_proba(X_te)[:, 1]
    prec, rec, thresh = precision_recall_curve(y_te, probs)
    f1_scores = 2 * prec[:-1] * rec[:-1] / np.maximum(prec[:-1] + rec[:-1], 1e-9)
    print(f"[S11] PR-AUC={average_precision_score(y_te, probs):.4f} | Max F1={f1_scores.max():.4f} @ thresh={thresh[f1_scores.argmax()]:.3f}")


# ---------------------------------------------------------------------------
# Scenario 12: Permutation Importance vs. MDI Bias on Correlated Features
# ---------------------------------------------------------------------------
def scenario_12_permutation_vs_mdi() -> None:
    rng = np.random.default_rng(42)
    X = rng.normal(size=(1000, 3))
    # Feature 2 is high-cardinality random noise; Feature 0 drives y
    X_noise_hi_card = rng.integers(0, 500, size=1000)
    X_full = np.column_stack([X[:, 0], X[:, 0] + rng.normal(0, 0.05, 1000), X_noise_hi_card])
    y = (X[:, 0] > 0).astype(int)

    rf = RandomForestClassifier(n_estimators=50, random_state=42).fit(X_full[:700], y[:700])
    perm = permutation_importance(rf, X_full[700:], y[700:], n_repeats=5, scoring="roc_auc", random_state=42)
    print(f"[S12] MDI (biased toward hi-card): {rf.feature_importances_.round(3)}")
    print(f"[S12] Permutation AUC drop       : {perm.importances_mean.round(3)}")


# ---------------------------------------------------------------------------
# Scenario 13: SHAP TreeExplainer Additivity Check (Log-Odds Space)
# ---------------------------------------------------------------------------
def scenario_13_shap_additivity() -> None:
    try:
        import shap
        import xgboost as xgb
    except ImportError:
        print("[S13] shap or xgboost not installed; skipping.")
        return

    X, y = make_classification(n_samples=500, n_features=8, random_state=42)
    model = xgb.XGBClassifier(n_estimators=40, max_depth=3, eval_metric="logloss", random_state=42).fit(X, y)
    explainer = shap.TreeExplainer(model)
    shap_vals = explainer.shap_values(X[:5])
    # In log-odds space: base_value + sum(shap_values) == raw_margin
    raw_margins = model.predict(X[:5], output_margin=True)
    reconstructed = explainer.expected_value + shap_vals.sum(axis=1)
    max_diff = np.max(np.abs(raw_margins - reconstructed))
    print(f"[S13] SHAP TreeExplainer max additivity error={max_diff:.2e}")


# ---------------------------------------------------------------------------
# Scenario 14: joblib Uncompressed Memmap Sharing vs. Compressed Serialization
# ---------------------------------------------------------------------------
def scenario_14_joblib_memmap() -> None:
    X, y = make_classification(n_samples=1000, n_features=20, random_state=42)
    rf = RandomForestClassifier(n_estimators=100, random_state=42).fit(X, y)

    with tempfile.TemporaryDirectory() as tmp:
        uncomp_path = Path(tmp) / "rf_uncompressed.joblib"
        comp_path = Path(tmp) / "rf_compressed.joblib"
        joblib.dump(rf, uncomp_path, compress=0)
        joblib.dump(rf, comp_path, compress=3)

        # mmap_mode="r" shares OS page cache across Gunicorn/Uvicorn workers
        rf_mmap = joblib.load(uncomp_path, mmap_mode="r")
        preds = rf_mmap.predict(X[:10])
        print(
            f"[S14] Uncompressed={uncomp_path.stat().st_size:,} B (mmap OK) | "
            f"Compressed={comp_path.stat().st_size:,} B | Sample preds={preds.tolist()}"
        )


# ---------------------------------------------------------------------------
# Scenario 15: Early Stopping & Learning Curve Diagnostics in XGBoost
# ---------------------------------------------------------------------------
def scenario_15_xgb_early_stopping() -> None:
    import xgboost as xgb

    X, y = make_classification(n_samples=2000, n_features=20, n_informative=10, random_state=42)
    X_tr, X_val, X_te = X[:1200], X[1200:1600], X[1600:]
    y_tr, y_val, y_te = y[:1200], y[1200:1600], y[1600:]

    clf = xgb.XGBClassifier(
        n_estimators=500, learning_rate=0.05, max_depth=4,
        early_stopping_rounds=20, eval_metric="auc", random_state=42
    )
    clf.fit(X_tr, y_tr, eval_set=[(X_val, y_val)], verbose=False)
    te_auc = roc_auc_score(y_te, clf.predict_proba(X_te)[:, 1])
    print(f"[S15] Stopped at best_iteration={clf.best_iteration} (best val AUC={clf.best_score:.4f}) | Test AUC={te_auc:.4f}")


# ---------------------------------------------------------------------------
# Scenario 16: Production Schema Coercion Guard Transformer
# ---------------------------------------------------------------------------
class SchemaGuard(BaseEstimator, TransformerMixin):
    """Coerces dirty JSON/API DataFrames to expected numeric & string dtypes."""

    def __init__(self, numeric_cols: list[str], categorical_cols: list[str]) -> None:
        self.numeric_cols = numeric_cols
        self.categorical_cols = categorical_cols

    def fit(self, X: pd.DataFrame, y=None) -> "SchemaGuard":
        self.feature_names_in_ = np.asarray(self.numeric_cols + self.categorical_cols, dtype=object)
        return self

    def transform(self, X: pd.DataFrame) -> pd.DataFrame:
        out = pd.DataFrame(index=X.index)
        for col in self.numeric_cols:
            out[col] = pd.to_numeric(X.get(col, np.nan), errors="coerce").astype(np.float64)
        for col in self.categorical_cols:
            vals = X.get(col, pd.Series("MISSING", index=X.index))
            out[col] = vals.fillna("MISSING").astype(str)
        return out


def scenario_16_schema_guard() -> None:
    dirty_payload = pd.DataFrame([
        {"age": "34", "balance": None, "tier": "GOLD"},
        {"age": "bad_str", "balance": 1200.5, "tier": None},
    ])
    guard = SchemaGuard(numeric_cols=["age", "balance"], categorical_cols=["tier"]).fit(dirty_payload)
    clean_df = guard.transform(dirty_payload)
    print(f"[S16] Coerced dtypes:\n{clean_df.dtypes.to_dict()} | values=\n{clean_df}")


if __name__ == "__main__":
    scenario_01_estimator_contract()
    scenario_02_pandas_output_pipeline()
    scenario_03_target_encoding_leakage()
    scenario_04_xgboost_newton_gain_math()
    scenario_05_xgb_tree_methods()
    scenario_06_lightgbm_leafwise_guard()
    scenario_07_non_iid_cv_splits()
    scenario_08_transformed_target_regressor()
    scenario_09_probability_calibration()
    scenario_10_cost_matrix_threshold()
    scenario_11_class_imbalance_sample_weight()
    scenario_12_permutation_vs_mdi()
    scenario_13_shap_additivity()
    scenario_14_joblib_memmap()
    scenario_15_xgb_early_stopping()
    scenario_16_schema_guard()
```


---

## 12. Production Monitoring, Drift Detection, Stacking & Readiness Checklist

### 12.1 Data Drift & Concept Drift Monitoring (PSI, KS-Test & Calibration Drift)

Deploying a Scikit-Learn or XGBoost pipeline is only half the lifecycle. In production, input feature distributions shift (**covariate shift / data drift**) and the relationship $P(Y \mid X)$ evolves (**concept drift**).

| Metric | Formula / Method | Thresholds & Action |
| :--- | :--- | :--- |
| **PSI (Population Stability Index)** | $\sum_{b=1}^{B} (A_b - E_b) \ln\left(\frac{A_b}{E_b}\right)$ | `< 0.10`: Stable; `0.10–0.25`: Moderate shift (investigate); `> 0.25`: Severe drift (retrain) |
| **KS-Test (`scipy.stats.ks_2samp`)** | $\sup_x |F_{\text{train}}(x) - F_{\text{prod}}(x)|$ | Sensitive to sample size $N$; pair `p < 0.01` with effect size (`ks_stat > 0.10`) |
| **JS Divergence** | $\frac{1}{2} D_{KL}(P \| M) + \frac{1}{2} D_{KL}(Q \| M)$ | Symmetric, bounded $[0, \ln 2]$; safe when bins have zero counts |
| **Prediction Drift** | PSI on `predict_proba()[:, 1]` | Early warning when ground-truth labels arrive with a 30–90 day delay |
| **Calibration Drift** | Rolling Brier Score / ECE | If `mean(pred_prob)` diverges from `mean(actual_y)` by `> 20%`, recalibrate |

### 12.2 `StackingClassifier` Internals (Out-of-Fold Meta-Features)

`StackingClassifier(estimators=[("xgb", ...), ("lgb", ...), ("rf", ...)], final_estimator=LogisticRegression(), cv=5)` prevents meta-learner overfitting by generating **out-of-fold (OOF)** predictions via `cross_val_predict` on the training set:
1. Each base estimator is fitted on `K-1` folds and predicts probabilities on the held-out fold, forming an `(N, M)` meta-feature matrix (where $M$ is the number of base models).
2. The `final_estimator` (usually regularized `LogisticRegression` or `RidgeClassifier`) learns optimal non-negative blending weights on the OOF matrix.
3. Finally, all base estimators are refitted on 100% of `X_train` for inference.
- **Tip:** Set `stack_method="predict_proba"` and `n_jobs=-1`; avoid `passthrough=True` if `X` is high-dimensional and `final_estimator` is unregularized.

### 12.3 Deep-Dive Scenarios (17–20): Drift, Stacking, Multi-Output & `check_estimator`

```python
"""
Module 21 Deep-Dive Scenarios (17-20):
PSI Drift Calculation, StackingClassifier OOF Blending, MultiOutput Pipelines,
and Automated Scikit-Learn Estimator Compliance Checking.
"""
from __future__ import annotations

import numpy as np
from sklearn.datasets import make_classification, make_multilabel_classification
from sklearn.ensemble import ExtraTreesClassifier, HistGradientBoostingClassifier, StackingClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import hamming_loss, roc_auc_score
from sklearn.model_selection import train_test_split
from sklearn.multioutput import MultiOutputClassifier
from sklearn.preprocessing import StandardScaler
from sklearn.pipeline import Pipeline
from sklearn.utils.estimator_checks import check_estimator


# ---------------------------------------------------------------------------
# Scenario 17: Population Stability Index (PSI) for Feature & Score Drift
# ---------------------------------------------------------------------------
def compute_psi(expected: np.ndarray, actual: np.ndarray, bins: int = 10) -> float:
    """Computes PSI using quantile bin edges learned from the training baseline."""
    quantiles = np.linspace(0, 100, bins + 1)
    edges = np.unique(np.percentile(expected, quantiles))
    if len(edges) < 2:
        return 0.0
    edges[0], edges[-1] = -np.inf, np.inf

    exp_counts, _ = np.histogram(expected, bins=edges)
    act_counts, _ = np.histogram(actual, bins=edges)

    # Smooth with 1e-6 to avoid division by zero / log(0)
    exp_pct = np.clip(exp_counts / max(len(expected), 1), 1e-6, None)
    act_pct = np.clip(act_counts / max(len(actual), 1), 1e-6, None)
    return float(np.sum((act_pct - exp_pct) * np.log(act_pct / exp_pct)))


def scenario_17_psi_drift_detection() -> None:
    rng = np.random.default_rng(42)
    train_scores = rng.beta(2, 5, size=5000)
    stable_prod = rng.beta(2, 5, size=2000)
    drifted_prod = rng.beta(4, 3, size=2000)  # Mean shifted upward!

    psi_stable = compute_psi(train_scores, stable_prod)
    psi_drift = compute_psi(train_scores, drifted_prod)
    print(f"[S17] PSI stable={psi_stable:.4f} (<0.10 OK) | PSI drifted={psi_drift:.4f} (>0.25 RETRAIN)")


# ---------------------------------------------------------------------------
# Scenario 18: StackingClassifier (Linear + Tree + ExtraTrees OOF Meta-Learner)
# ---------------------------------------------------------------------------
def scenario_18_stacking_classifier() -> None:
    X, y = make_classification(n_samples=1500, n_features=20, n_informative=10, random_state=42)
    X_tr, X_te, y_tr, y_te = train_test_split(X, y, test_size=0.25, stratify=y, random_state=42)

    estimators = [
        ("lr", Pipeline([("sc", StandardScaler()), ("clf", LogisticRegression(max_iter=500))])),
        ("et", ExtraTreesClassifier(n_estimators=80, random_state=42, n_jobs=-1)),
        ("hgb", HistGradientBoostingClassifier(max_iter=80, random_state=42)),
    ]
    stack = StackingClassifier(
        estimators=estimators,
        final_estimator=LogisticRegression(C=1.0),
        cv=5,
        stack_method="predict_proba",
        n_jobs=-1,
    )
    stack.fit(X_tr, y_tr)
    auc = roc_auc_score(y_te, stack.predict_proba(X_te)[:, 1])
    coefs = stack.final_estimator_.coef_[0].round(3)
    print(f"[S18] Stacking Test AUC={auc:.4f} | Meta-learner weights (LR, ET, HGB)={coefs.tolist()}")


# ---------------------------------------------------------------------------
# Scenario 19: Multi-Label Classification with MultiOutputClassifier
# ---------------------------------------------------------------------------
def scenario_19_multioutput_classifier() -> None:
    X, Y = make_multilabel_classification(n_samples=800, n_features=15, n_classes=4, n_labels=2, random_state=42)
    X_tr, X_te, Y_tr, Y_te = train_test_split(X, Y, test_size=0.25, random_state=42)

    multi = MultiOutputClassifier(HistGradientBoostingClassifier(max_iter=60, random_state=42), n_jobs=-1)
    multi.fit(X_tr, Y_tr)
    Y_pred = multi.predict(X_te)
    print(f"[S19] MultiOutput 4-label Hamming Loss={hamming_loss(Y_te, Y_pred):.4f}")


# ---------------------------------------------------------------------------
# Scenario 20: Automated Scikit-Learn Compliance Check (check_estimator)
# ---------------------------------------------------------------------------
def scenario_20_check_estimator_suite() -> None:
    from sklearn.base import BaseEstimator, TransformerMixin
    from sklearn.utils.validation import check_array, check_is_fitted

    class RobustClipper(BaseEstimator, TransformerMixin):
        def __init__(self, low: float = -3.0, high: float = 3.0) -> None:
            self.low = low
            self.high = high

        def fit(self, X, y=None):
            X = check_array(X, dtype=np.float64, ensure_2d=True)
            self.n_features_in_ = X.shape[1]
            return self

        def transform(self, X):
            check_is_fitted(self, "n_features_in_")
            X = check_array(X, dtype=np.float64, ensure_2d=True)
            if X.shape[1] != self.n_features_in_:
                raise ValueError(f"Expected {self.n_features_in_} features, got {X.shape[1]}")
            return np.clip(X, self.low, self.high)

    # Runs Scikit-Learn's official contract test suite against RobustClipper
    for est, check in check_estimator(RobustClipper(), generate_only=True):
        check(est)
    print("[S20] RobustClipper passed full sklearn check_estimator() contract suite!")


if __name__ == "__main__":
    scenario_17_psi_drift_detection()
    scenario_18_stacking_classifier()
    scenario_19_multioutput_classifier()
    scenario_20_check_estimator_suite()
```

### 12.4 Production Readiness Checklist (Tabular ML & GBDT)

- [ ] **Zero Leakage:** All imputers, scalers, `TargetEncoder`, and SMOTE steps live inside `Pipeline` / `ColumnTransformer`.
- [ ] **Split Integrity:** Time-ordered data uses `TimeSeriesSplit`; user/entity-grouped data uses `GroupKFold` / `StratifiedGroupKFold`.
- [ ] **Calibration & Thresholds:** Probabilities verified with Brier score & `calibration_curve`; decision threshold tuned against business FP/FN costs.
- [ ] **Schema & Missingness:** Input DataFrame dtypes coerced explicitly; `SimpleImputer(add_indicator=True)` or native GBDT `NaN` handling tested on all-null columns.
- [ ] **Artifact & Memory:** `sklearn`, `xgboost`, `lightgbm` versions pinned; large forest models saved uncompressed (`compress=0`) and loaded with `mmap_mode="r"` across workers.
- [ ] **Drift Telemetry:** Baseline feature quantiles and score histograms persisted for daily PSI monitoring.


---

## 13. Monotonic Constraints, Quantile Regression, Native Categoricals & Successive Halving

### 13.1 Monotonic & Feature Interaction Constraints in GBDTs

In regulated domains (credit underwriting, insurance pricing, medical triage), domain rules often require that increasing a feature (e.g., `debt_to_income_ratio` or `prior_defaults`) can **only** increase (or never decrease) predicted risk:
- **Monotonic Constraints (`monotone_constraints`):** In XGBoost/LightGBM, pass `(1, -1, 0, ...)` (or a dict `{"dti": 1, "income": -1}`). During split finding, the tree builder enforces that the left-child leaf weight $\le$ right-child leaf weight for `+1` constraints, pruning any split candidate that violates monotonicity.
- **Interaction Constraints (`interaction_constraints`):** Restricts which features can appear together on the same root-to-leaf path (e.g., `[["age", "income"], ["zip_code"]]`), preventing spurious high-order interactions on small datasets.

### 13.2 Quantile (Pinball) Regression for Prediction Intervals

Point estimates $\hat{y}$ hide uncertainty. Training three GBDTs with `objective="reg:quantileerror"` and `quantile_alpha=[0.1, 0.5, 0.9]` (or `HistGradientBoostingRegressor(loss="quantile", quantile=...)`) minimizes the asymmetric **pinball loss**:

$$L_\tau(y, \hat{y}) = \max\big(\tau(y - \hat{y}), (\tau - 1)(y - \hat{y})\big)$$

yielding calibrated `[p10, p50, p90]` prediction intervals without assuming Gaussian residuals.

### 13.3 Deep-Dive Scenarios (21–24): Monotonicity, Quantiles, Native Categoricals & Halving

```python
"""
Module 21 Deep-Dive Scenarios (21-24):
Monotonic Constraints in XGBoost, Quantile Regression Prediction Intervals,
HistGradientBoosting Native Categorical Splits, and HalvingRandomSearchCV.
"""
from __future__ import annotations

import numpy as np
import xgboost as xgb
from sklearn.datasets import make_regression
from sklearn.ensemble import HistGradientBoostingClassifier, HistGradientBoostingRegressor
from sklearn.experimental import enable_halving_search_cv  # noqa: F401
from sklearn.model_selection import HalvingRandomSearchCV
from sklearn.preprocessing import OrdinalEncoder


# ---------------------------------------------------------------------------
# Scenario 21: Monotonic Constraints Verification in XGBoost
# ---------------------------------------------------------------------------
def scenario_21_monotonic_constraints() -> None:
    rng = np.random.default_rng(42)
    X = rng.uniform(0, 10, size=(600, 2))
    # True relationship has noise that could cause non-monotonic splits
    y = (0.6 * X[:, 0] - 0.3 * X[:, 1] + rng.normal(0, 1.5, size=600) > 1.5).astype(int)

    clf = xgb.XGBClassifier(
        n_estimators=60,
        max_depth=4,
        monotone_constraints=(1, -1),  # Feature 0: +1 (non-decreasing), Feature 1: -1 (non-increasing)
        eval_metric="logloss",
        random_state=42,
    ).fit(X, y)

    # Sweep feature 0 from 0 -> 10 while holding feature 1 fixed at 5.0
    grid = np.column_stack([np.linspace(0, 10, 50), np.full(50, 5.0)])
    probs = clf.predict_proba(grid)[:, 1]
    diffs = np.diff(probs)
    assert np.all(diffs >= -1e-7), f"Monotonicity violated: min diff={diffs.min()}"
    print(f"[S21] XGBoost monotone_constraints=(1, -1) verified | prob range=[{probs[0]:.3f}, {probs[-1]:.3f}]")


# ---------------------------------------------------------------------------
# Scenario 22: Quantile Regression Prediction Intervals (p10 / p50 / p90)
# ---------------------------------------------------------------------------
def scenario_22_quantile_regression_intervals() -> None:
    rng = np.random.default_rng(7)
    X = rng.uniform(0, 10, size=(800, 1))
    # Heteroscedastic noise: variance grows with X
    y = 2.0 * X[:, 0] + rng.normal(0, 0.5 + 0.4 * X[:, 0])

    preds = {}
    for q in (0.1, 0.5, 0.9):
        reg = HistGradientBoostingRegressor(loss="quantile", quantile=q, max_iter=80, random_state=42)
        reg.fit(X[:600], y[:600])
        preds[q] = reg.predict(X[600:])

    coverage = np.mean((y[600:] >= preds[0.1]) & (y[600:] <= preds[0.9]))
    avg_width = np.mean(preds[0.9] - preds[0.1])
    print(f"[S22] 80% Quantile Interval empirical coverage={coverage:.1%} | avg_width={avg_width:.2f}")


# ---------------------------------------------------------------------------
# Scenario 23: HistGradientBoosting Native Categorical Splits (No One-Hot)
# ---------------------------------------------------------------------------
def scenario_23_native_categorical_splits() -> None:
    rng = np.random.default_rng(42)
    cats = np.array(["A", "B", "C", "D", "E"])
    cat_col = rng.choice(cats, size=500)
    num_col = rng.normal(0, 1, size=500)
    y = ((np.isin(cat_col, ["B", "D"])) & (num_col > -0.2)).astype(int)

    enc = OrdinalEncoder(handle_unknown="use_encoded_value", unknown_value=-1, encoded_missing_value=-2)
    X_enc = np.column_stack([enc.fit_transform(cat_col.reshape(-1, 1)), num_col])

    clf = HistGradientBoostingClassifier(categorical_features=[0], max_iter=50, random_state=42)
    clf.fit(X_enc[:400], y[:400])
    acc = clf.score(X_enc[400:], y[400:])
    print(f"[S23] Native categorical split accuracy={acc:.2%} (zero one-hot expansion)")


# ---------------------------------------------------------------------------
# Scenario 24: Successive Halving Hyperparameter Search (HalvingRandomSearchCV)
# ---------------------------------------------------------------------------
def scenario_24_halving_random_search() -> None:
    X, y = make_regression(n_samples=800, n_features=12, noise=5.0, random_state=42)
    param_dist = {
        "learning_rate": [0.02, 0.05, 0.1, 0.2],
        "max_depth": [3, 5, 7],
        "l2_regularization": [0.0, 1.0, 10.0],
    }
    search = HalvingRandomSearchCV(
        HistGradientBoostingRegressor(random_state=42),
        param_distributions=param_dist,
        resource="max_iter",
        min_resources=15,
        max_resources=90,
        factor=3,
        cv=3,
        random_state=42,
        n_jobs=-1,
    )
    search.fit(X, y)
    print(f"[S24] HalvingRandomSearchCV best_params={search.best_params_} | best_R2={search.best_score_:.4f}")


if __name__ == "__main__":
    scenario_21_monotonic_constraints()
    scenario_22_quantile_regression_intervals()
    scenario_23_native_categorical_splits()
    scenario_24_halving_random_search()
```


---

## 14. Out-of-Core Streaming (`partial_fit`), Sparse CSR Internals & Feature Hashing

### 14.1 `scipy.sparse.csr_matrix` vs. Dense `float64` Memory Math

When `OneHotEncoder(sparse_output=True)` or `TfidfVectorizer` encodes 1,000,000 rows with 50,000 unique tokens/categories:
- **Dense `float64`:** $10^6 \times 50,000 \times 8\text{ B} = \mathbf{400\text{ GB RAM}}$ (instant OOM).
- **Sparse `csr_matrix` (10 non-zeros/row):** Stores only `data` (`float64`, 80 MB), `indices` (`int32`, 40 MB), and `indptr` (`int32`, 4 MB) = **~124 MB RAM** (`3,200x` smaller!).
- **Rule:** Never call `.toarray()` inside a pipeline before an estimator that natively supports sparse matrices (`LogisticRegression`, `SGDClassifier`, `HistGradientBoostingClassifier`? No—HGBC requires dense, whereas `XGBClassifier` and `LGBMClassifier` accept CSR directly!).

### 14.2 Out-of-Core Learning (`partial_fit`) & `FeatureHasher`

For datasets larger than RAM (100 GB+ clickstreams), pair `FeatureHasher(n_features=2**18)` (stateless, zero-vocabulary-memory hashing trick) with `SGDClassifier(loss="log_loss").partial_fit(X_chunk, y_chunk, classes=[0, 1])`. Always pass `classes=...` on the **first** `partial_fit` call so the estimator knows the full label space.

### 14.3 Deep-Dive Scenarios (25–26): Sparse CSR Memory Benchmark & Streaming `partial_fit`

```python
"""
Module 21 Deep-Dive Scenarios (25-26):
Sparse CSR vs Dense Memory Footprint and Out-of-Core Streaming with FeatureHasher + partial_fit.
"""
from __future__ import annotations

import numpy as np
from scipy import sparse
from sklearn.feature_extraction import FeatureHasher
from sklearn.linear_model import SGDClassifier
from sklearn.metrics import roc_auc_score


# ---------------------------------------------------------------------------
# Scenario 25: Sparse CSR Matrix Memory Savings vs Dense Array
# ---------------------------------------------------------------------------
def scenario_25_sparse_csr_memory() -> None:
    n_rows, n_cols = 50_000, 10_000
    dense_bytes = n_rows * n_cols * 8  # float64
    # Simulate 5 non-zeros per row
    csr = sparse.random(n_rows, n_cols, density=5.0 / n_cols, format="csr", random_state=42)
    csr_bytes = csr.data.nbytes + csr.indices.nbytes + csr.indptr.nbytes
    print(f"[S25] 50k x 10k | Dense={dense_bytes / 1e9:.2f} GB vs CSR={csr_bytes / 1e6:.2f} MB ({dense_bytes / csr_bytes:.0f}x smaller)")


# ---------------------------------------------------------------------------
# Scenario 26: Out-of-Core Streaming Training with FeatureHasher + partial_fit
# ---------------------------------------------------------------------------
def scenario_26_streaming_partial_fit() -> None:
    rng = np.random.default_rng(42)
    hasher = FeatureHasher(n_features=1024, input_type="dict")
    clf = SGDClassifier(loss="log_loss", random_state=42)

    # Stream 5 chunks of 400 records without ever holding full dataset in RAM
    for chunk_id in range(5):
        records = [
            {"country": f"c_{i % 15}", "device": "ios" if i % 2 == 0 else "android", "spend": float(rng.normal(50, 15))}
            for i in range(400)
        ]
        y_chunk = np.array([1 if (r["device"] == "ios" and r["spend"] > 50) else 0 for r in records])
        X_chunk = hasher.transform(records)
        clf.partial_fit(X_chunk, y_chunk, classes=np.array([0, 1]))

    # Evaluate on fresh streaming batch
    test_recs = [{"country": f"c_{i % 15}", "device": "ios" if i % 2 == 0 else "android", "spend": float(rng.normal(50, 15))} for i in range(300)]
    y_test = np.array([1 if (r["device"] == "ios" and r["spend"] > 50) else 0 for r in test_recs])
    auc = roc_auc_score(y_test, clf.predict_proba(hasher.transform(test_recs))[:, 1])
    print(f"[S26] Out-of-core FeatureHasher + SGD partial_fit Test AUC={auc:.4f}")


if __name__ == "__main__":
    scenario_25_sparse_csr_memory()
    scenario_26_streaming_partial_fit()
```


---

## 15. Model Selection & Metric Decision Matrix (Quick Reference)

### 15.1 Which Tabular Model & Encoder Should I Use?

| Data Profile | Recommended Model | Categorical Strategy | Why |
| :--- | :--- | :--- | :--- |
| `< 10k` rows, linear/calibrated | `LogisticRegression` / `Ridge` + `SplineTransformer` | `OneHotEncoder(min_frequency=0.01)` | Low variance, fast, natively calibrated probabilities |
| `10k – 5M` rows, mixed types | `XGBClassifier(tree_method="hist")` or `LGBMClassifier` | `TargetEncoder(cv=5)` or native `enable_categorical=True` | Best accuracy/speed trade-off; handles `NaN` natively |
| `> 5M` rows or streaming | `SGDClassifier` / `XGBoost` external-memory `QuantileDMatrix` | `FeatureHasher(n_features=2**18)` | Constant RAM footprint via out-of-core streaming |
| High-cardinality IDs (`> 100` levels) | GBDT + `TargetEncoder(cv=5, smooth="auto")` | Out-of-fold smoothed target encoding | Avoids sparse explosion and one-hot tree dilution |
| Regulated / monotonic domain | `XGBClassifier(monotone_constraints=...)` | `OrdinalEncoder` + monotonic rules | Guarantees domain-compliant risk monotonicity |

### 15.2 Classification Metric Selection Guide

| Metric | Sensitive to Class Imbalance? | Evaluates Probabilities? | When to Use |
| :--- | :---: | :---: | :--- |
| **ROC-AUC** | No (can look artificially high at 1% pos) | Rank-order only | Balanced ranking quality across all thresholds |
| **PR-AUC (`average_precision_score`)** | **Yes** | Rank-order only | Fraud, anomaly, churn (`< 10%` positive rate) |
| **Brier Score / Log-Loss** | Yes | **Yes** | Pricing, expected-value risk, calibrated probabilities |
| **MCC (Matthews Corr. Coef.)** | **Yes** (balanced TP/TN/FP/FN) | Thresholded | Single-number summary of binary confusion matrix |
| **Cost-Weighted Loss** | Yes | Thresholded | When FP cost ($\text{review}$) $\neq$ FN cost ($\text{fraud}$) |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 20: Browser Automation](20_browser_automation_playwright_and_selenium.md) | [➡️ Module 22: PyTorch & Deep Learning](22_pytorch_neural_networks_and_deep_learning.md) |
| :--- | :--- | :--- |