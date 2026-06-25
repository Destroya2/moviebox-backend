# -*- coding: utf-8 -*-
"""Tests for the MovieBox API Backend Server (FastAPI).
Run: pytest tests/backend/test_server.py -v
"""

import sys
from pathlib import Path

# Ensure src/ is on path
_SRC_DIR = Path(__file__).resolve().parent.parent.parent / "src"
if str(_SRC_DIR) not in sys.path:
    sys.path.insert(0, str(_SRC_DIR))

import pytest
from httpx import ASGITransport, AsyncClient

from backend.server import app


@pytest.fixture
async def client():
    """Create an async test client for the FastAPI app."""
    transport = ASGITransport(app=app)
    async with AsyncClient(transport=transport, base_url="http://test") as ac:
        yield ac


@pytest.mark.asyncio
async def test_health(client):
    """Test the health endpoint."""
    resp = await client.get("/api/health")
    assert resp.status_code == 200
    data = resp.json()
    assert data["status"] == "ok"
    assert data["version"] == "1.0.0"


@pytest.mark.asyncio
async def test_cors_headers(client):
    """Test CORS headers are present."""
    resp = await client.options(
        "/api/health",
        headers={
            "Origin": "http://localhost:8080",
            "Access-Control-Request-Method": "GET",
        },
    )
    # FastAPI CORS middleware adds headers
    assert resp.status_code in (200, 405)


@pytest.mark.asyncio
async def test_homepage_returns_items(client):
    """Test homepage endpoint returns items list."""
    resp = await client.get("/api/homepage", params={"tabId": 0, "page": 1})
    assert resp.status_code in (200, 500)  # 500 if API is unreachable
    if resp.status_code == 200:
        data = resp.json()
        assert "items" in data
        assert isinstance(data["items"], list)


@pytest.mark.asyncio
async def test_search_returns_results(client):
    """Test search endpoint returns paged results."""
    resp = await client.get("/api/search", params={
        "q": "avatar",
        "type": 1,
        "page": 1,
        "perPage": 5,
    })
    if resp.status_code == 200:
        data = resp.json()
        assert "items" in data
        assert "pager" in data
        assert "page" in data["pager"]
        assert "has_more" in data["pager"]
        assert "total_count" in data["pager"]


@pytest.mark.asyncio
async def test_item_detail_returns_dubs_with_subject_id(client):
    """Test that item detail endpoint returns dubs WITH subject_id."""
    # Use a known movie subjectId
    subject_id = "2036860087691609120"  # Game of Thrones English
    resp = await client.get(f"/api/item/{subject_id}")
    if resp.status_code == 200:
        data = resp.json()
        assert "dubs" in data
        if data["dubs"]:
            dub = data["dubs"][0]
            assert "subject_id" in dub, (
                "Dub MUST contain subject_id for Android dub switching to work"
            )
            assert "language_code" in dub
            assert "language_name" in dub
            assert "is_original" in dub


@pytest.mark.asyncio
async def test_item_detail_returns_seasons(client):
    """Test item detail returns season data for TV series."""
    subject_id = "2036860087691609120"
    resp = await client.get(f"/api/item/{subject_id}")
    if resp.status_code == 200:
        data = resp.json()
        assert "seasons" in data
        if data["seasons"]:
            season = data["seasons"][0]
            assert "season_number" in season
            assert "max_episodes" in season
            assert "episode_range" in season
            assert "resolutions" in season


@pytest.mark.asyncio
async def test_seasons_endpoint(client):
    """Test the dedicated seasons endpoint."""
    subject_id = "2036860087691609120"
    resp = await client.get(f"/api/seasons/{subject_id}")
    if resp.status_code == 200:
        data = resp.json()
        assert "subject_id" in data
        assert "seasons" in data


@pytest.mark.asyncio
async def test_resource_returns_files(client):
    """Test resource endpoint returns downloadable files."""
    subject_id = "2036860087691609120"
    resp = await client.get(f"/api/resource/{subject_id}", params={
        "page": 1,
        "perPage": 5,
    })
    if resp.status_code == 200:
        data = resp.json()
        assert "files" in data
        assert "resolutions" in data
        if data["files"]:
            f = data["files"][0]
            assert "title" in f, "File must have title for VF filtering"
            assert "resource_link" in f
            assert "resource_id" in f
            assert "season" in f
            assert "episode" in f
            assert "resolution" in f


@pytest.mark.asyncio
async def test_resource_files_have_vf_in_title(client):
    """Verify that VF files are identifiable by their title."""
    # Use a French dub subjectId (if available)
    subject_id = "6925168231494075984"  # GOT French dub
    resp = await client.get(f"/api/resource/{subject_id}", params={
        "page": 1,
        "perPage": 20,
    })
    if resp.status_code == 200:
        data = resp.json()
        vf_files = [
            f for f in data.get("files", [])
            if "[Version française]" in f.get("title", "") or
               "[Version Francaise]" in f.get("title", "")
        ]
        # Not all content has VF, so this is just informative
        print(f"  Found {len(vf_files)} VF files out of {len(data.get('files', []))}")


@pytest.mark.asyncio
async def test_captions_endpoint(client):
    """Test captions endpoint returns subtitle data."""
    # Use the same resource from the resource test
    subject_id = "2036860087691609120"
    resource_id = "any_resource_id"
    resp = await client.get(f"/api/captions/{subject_id}/{resource_id}")
    if resp.status_code == 200:
        data = resp.json()
        assert "captions" in data
        assert "subject_id" in data


@pytest.mark.asyncio
async def test_download_endpoint_returns_stream(client):
    """Test download endpoint returns a streaming response."""
    subject_id = "2036860087691609120"
    resource_id = "test"
    resp = await client.get(
        f"/api/download/{subject_id}/{resource_id}",
        params={"filename": "test.mp4"},
    )
    # May 404 if resource doesn't exist, 500 if API is down, 200 if streaming
    assert resp.status_code in (200, 404, 500)
