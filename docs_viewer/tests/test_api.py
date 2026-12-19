"""Integration tests for FastAPI Docs Viewer endpoints."""

from __future__ import annotations

from fastapi.testclient import TestClient


def test_health_endpoint(client: TestClient) -> None:
    res = client.get("/api/health")
    assert res.status_code == 200
    data = res.json()
    assert data["status"] == "ok"
    assert data["total_files"] == 3


def test_home_and_view_endpoints(client: TestClient) -> None:
    home = client.get("/")
    assert home.status_code == 200
    assert "Docs Hub Home" in home.text

    py_page = client.get("/view/systems-languages/python_guide.md")
    assert py_page.status_code == 200
    assert "Python Guide" in py_page.text
    assert "highlight" in py_page.text

    missing = client.get("/view/missing/file.md")
    assert missing.status_code == 404


def test_api_files_and_raw_endpoints(client: TestClient) -> None:
    files_res = client.get("/api/files")
    assert files_res.status_code == 200
    payload = files_res.json()
    assert payload["total"] == 3
    assert "systems-languages" in payload["categories"]

    raw_res = client.get("/api/raw/systems-languages/python_guide.md")
    assert raw_res.status_code == 200
    assert "# Python Guide" in raw_res.text

    traversal = client.get("/api/raw/../../etc/passwd")
    assert traversal.status_code in (400, 404)


def test_search_ui_and_api_endpoints(client: TestClient) -> None:
    api_res = client.get("/api/search", params={"q": "Python"})
    assert api_res.status_code == 200
    data = api_res.json()
    assert data["count"] >= 1
    assert data["results"][0]["rel_path"] == "systems-languages/python_guide.md"

    ui_res = client.get("/search", params={"q": "Garbage collection"})
    assert ui_res.status_code == 200
    assert "Java Internals" in ui_res.text


def test_visualizer_endpoint(client: TestClient) -> None:
    res = client.get("/visualizer")
    assert res.status_code == 200
    assert "Interactive DSA" in res.text
    assert "buildSortSteps" in res.text
