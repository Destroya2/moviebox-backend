# -*- coding: utf-8 -*-
"""
MovieBox API Backend Server
FastAPI server wrapping moviebox-api v3.
Run: uvicorn backend.server:app --host 0.0.0.0 --port 8765 --reload
"""

import sys
from pathlib import Path

# Ensure the src/ directory is on the Python path so moviebox_api is importable
# without needing 'pip install -e .' (required for Render.com deployment)
_SRC_DIR = Path(__file__).resolve().parent.parent / "src"
if str(_SRC_DIR) not in sys.path:
    sys.path.insert(0, str(_SRC_DIR))

from contextlib import asynccontextmanager
from typing import Optional

from fastapi import FastAPI, HTTPException, Query
from fastapi.responses import StreamingResponse, JSONResponse
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

from moviebox_api.v3.http_client import MovieBoxHttpClient
from moviebox_api.v3.core import (
    Homepage, Search, ItemDetails, DownloadableVideoFilesDetail,
    DownloadableCaptionFileDetails, SeasonDetails,
)
from moviebox_api.v3.constants import SubjectType, CustomResolutionType, TabID


# ---- Lifespan ----
_client: Optional[MovieBoxHttpClient] = None


@asynccontextmanager
async def lifespan(app: FastAPI):
    global _client
    _client = MovieBoxHttpClient()
    async with _client:
        yield


app = FastAPI(title="MovieBox API Backend", version="1.0.0", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def get_client() -> MovieBoxHttpClient:
    assert _client is not None, "Client not initialized"
    return _client


# ==================== MODELS ====================

class SearchResult(BaseModel):
    subject_id: str
    title: str
    subject_type: int
    release_date: str
    cover_url: Optional[str] = None
    genre: list[str]
    language: list[str]
    country_name: str
    imdb_rating: float
    duration_seconds: int
    has_resource: bool
    is_cam: bool

    class Config:
        from_attributes = True


class PagerInfo(BaseModel):
    page: int
    has_more: bool
    total_count: int


class SearchResponse(BaseModel):
    items: list[dict]
    pager: dict


class DubInfo(BaseModel):
    language_code: str
    language_name: str
    is_original: bool


class SeasonInfoResp(BaseModel):
    season_number: int
    max_episodes: int
    episode_range: str
    resolutions: list[dict]


class ItemDetailResponse(BaseModel):
    subject_id: str
    title: str
    subject_type: int
    release_date: str
    cover_url: Optional[str] = None
    description: str
    genre: list[str]
    country_name: str
    language: list[str]
    imdb_rating: float
    duration_seconds: int
    has_resource: bool
    is_cam: bool
    dubs: list[dict]
    subtitles: list[str]
    cast: list[dict]
    seasons: list[dict]
    trailer_url: Optional[str] = None


class VideoFileInfo(BaseModel):
    season: int
    episode: int
    title: str
    resource_link: str
    size: int
    resource_id: str
    resolution: int
    codec_name: str
    duration: int


class ResourceResponse(BaseModel):
    subject_title: str
    total_episodes: int
    files: list[dict]
    resolutions: list[dict]
    pager: dict


class CaptionInfo(BaseModel):
    id: str
    language_code: str
    language_name: str
    url: str
    size: int
    delay: int


class CaptionsResponse(BaseModel):
    captions: list[dict]
    subject_id: str


# ==================== ENDPOINTS ====================

@app.get("/api/homepage")
async def homepage(
    tab_id: int = Query(0, alias="tabId"),
    page: int = Query(1),
):
    """Get homepage content."""
    try:
        client = get_client()
        hp = Homepage(client)
        # We need to set attrs directly
        hp._page_number = page
        hp._tab_id = tab_id
        content = await hp.get_content()
        # Flatten to list of subjects
        items = []
        for section in content.get("items", []):
            for subject in section.get("subjects", []):
                items.append({
                    "subject_id": subject.get("subjectId", ""),
                    "title": subject.get("title", ""),
                    "subject_type": subject.get("subjectType", 0),
                    "release_date": subject.get("releaseDate", ""),
                    "cover_url": (subject.get("cover") or {}).get("url", ""),
                    "genre": [g.strip() for g in subject.get("genre", "").split(",") if g.strip()],
                    "language": [l.strip() for l in subject.get("language", "").split(",") if l.strip()],
                    "country_name": subject.get("countryName", ""),
                    "imdb_rating": float(subject.get("imdbRatingValue") or 0),
                    "duration_seconds": subject.get("durationSeconds", 0),
                    "has_resource": subject.get("hasResource", False),
                    "is_cam": subject.get("isCam", False),
                })
        return {"items": items}
    except Exception as e:
        raise HTTPException(500, str(e))


@app.get("/api/search")
async def search(
    q: str = Query(..., alias="q"),
    subject_type: int = Query(0, alias="type"),
    page: int = Query(1),
    per_page: int = Query(20, alias="perPage"),
):
    """Search movies, TV series, etc."""
    try:
        client = get_client()
        st = SubjectType.ALL
        for t in SubjectType:
            if t.value == subject_type:
                st = t
                break
        s = Search(client, q, st, page, per_page)
        content = await s.get_content()
        items = []
        for subject in content.get("items", []):
            items.append({
                "subject_id": subject.get("subjectId", ""),
                "title": subject.get("title", ""),
                "subject_type": subject.get("subjectType", 0),
                "release_date": subject.get("releaseDate", ""),
                "cover_url": (subject.get("cover") or {}).get("url", ""),
                "genre": [g.strip() for g in subject.get("genre", "").split(",") if g.strip()],
                "language": [l.strip() for l in subject.get("language", "").split(",") if l.strip()],
                "country_name": subject.get("countryName", ""),
                "imdb_rating": float(subject.get("imdbRatingValue") or 0),
                "duration_seconds": subject.get("durationSeconds", 0),
                "has_resource": subject.get("hasResource", False),
                "is_cam": subject.get("isCam", False),
            })
        pager = content.get("pager", {})
        return {
            "items": items,
            "pager": {
                "page": pager.get("page", 1),
                "has_more": pager.get("hasMore", False),
                "total_count": pager.get("totalCount", 0),
            }
        }
    except Exception as e:
        raise HTTPException(500, str(e))


@app.get("/api/item/{subject_id}")
async def item_detail(subject_id: str):
    """Get item details including dubs, subtitles, seasons, cast."""
    try:
        client = get_client()
        details = ItemDetails(client, include_seasons=True)
        item = await details.get_content_model(subject_id)

        # Extract season data
        seasons_data = []
        if item.seasons:
            for s in item.seasons.seasons:
                seasons_data.append({
                    "season_number": s.se,
                    "max_episodes": s.max_ep,
                    "episode_range": s.all_ep,
                    "resolutions": [{"resolution": r.resolution.value, "ep_num": r.ep_num} for r in s.resolutions],
                })

        return {
            "subject_id": item.subject_id,
            "title": item.title,
            "subject_type": item.subject_type.value,
            "release_date": str(item.release_date) if item.release_date else "",
            "cover_url": str(item.cover.url) if item.cover and item.cover.url else "",
            "description": item.description,
            "genre": item.genre,
            "country_name": item.country_name,
            "language": item.language,
            "imdb_rating": float(item.imdb_rating_value or 0),
            "duration_seconds": item.duration_seconds,
            "has_resource": item.has_resource,
            "is_cam": item.is_cam,
            "dubs": [{"subject_id": d.subject_id, "language_code": d.lan_code, "language_name": d.lan_name, "is_original": d.original} for d in item.dubs],
            "subtitles": item.subtitles,
            "cast": [{"name": s.name, "character": s.character, "avatar_url": str(s.avatar_url) if s.avatar_url else None} for s in item.staff_list[:20]],
            "seasons": seasons_data,
            "trailer_url": str(item.trailer.video_address.url) if item.trailer and item.trailer.video_address else None,
        }
    except Exception as e:
        raise HTTPException(500, str(e))


@app.get("/api/seasons/{subject_id}")
async def season_info(subject_id: str):
    """Get season info for a TV series."""
    try:
        client = get_client()
        sd = SeasonDetails(client)
        model = await sd.get_content_model(subject_id)
        seasons = []
        for s in model.seasons:
            seasons.append({
                "season_number": s.se,
                "max_episodes": s.max_ep,
                "episode_range": s.all_ep,
                "resolutions": [{"resolution": r.resolution.value, "ep_num": r.ep_num} for r in s.resolutions],
            })
        return {"subject_id": model.subject_id, "seasons": seasons}
    except Exception as e:
        raise HTTPException(500, str(e))


@app.get("/api/resource/{subject_id}")
async def resource(
    subject_id: str,
    resolution: Optional[int] = Query(None),
    page: int = Query(1),
    per_page: int = Query(50, alias="perPage"),
):
    """Get downloadable video files for a subject."""
    try:
        client = get_client()
        res_type = CustomResolutionType(f"{resolution}P") if resolution else CustomResolutionType.BEST
        dl = DownloadableVideoFilesDetail(
            client,
            page=page,
            per_page=per_page,
            resolution=res_type,
        )
        model = await dl.get_content_model(subject_id)

        files = []
        for f in model.list:
            files.append({
                "season": f.season,
                "episode": f.episode,
                "title": f.title,
                "resource_link": str(f.resource_link),
                "size": f.size,
                "resource_id": f.resource_id,
                "resolution": f.resolution,
                "codec_name": f.codec_name,
                "duration": f.duration,
            })

        resolutions = []
        for cr in model.collection_resolutions:
            resolutions.append({
                "resolution": cr.resolution.value,
                "average_size": cr.average_size,
                "ep_num": cr.ep_num,
            })

        return {
            "subject_title": model.subject_title,
            "total_episodes": model.total_episode,
            "files": files,
            "resolutions": resolutions,
            "pager": {
                "page": model.pager.page,
                "has_more": model.pager.has_more,
                "total_count": model.pager.total_count,
            }
        }
    except Exception as e:
        raise HTTPException(500, str(e))


@app.get("/api/captions/{subject_id}/{resource_id}")
async def captions(subject_id: str, resource_id: str):
    """Get available subtitle files for a resource."""
    try:
        client = get_client()
        cap = DownloadableCaptionFileDetails(client)
        model = await cap.get_content_model(subject_id, resource_id)
        captions_list = []
        for c in model.external_captions:
            captions_list.append({
                "id": c.id,
                "language_code": c.lan,
                "language_name": c.lan_name,
                "url": str(c.url),
                "size": c.size,
                "delay": c.delay,
            })
        return {"captions": captions_list, "subject_id": model.subject_id}
    except Exception as e:
        raise HTTPException(500, str(e))


@app.get("/api/download/{subject_id}/{resource_id}")
async def download_file(
    subject_id: str,
    resource_id: str,
    filename: str = Query("video.mp4"),
):
    """Stream download a video file through the backend."""
    try:
        client = get_client()
        # First get the resource info to find the download URL
        dl = DownloadableVideoFilesDetail(client, resolution=CustomResolutionType.BEST)
        model = await dl.get_content_model(subject_id)

        # Find the matching file
        target_file = None
        for f in model.list:
            if f.resource_id == resource_id:
                target_file = f
                break

        if not target_file:
            raise HTTPException(404, f"Resource {resource_id} not found")

        download_url = str(target_file.resource_link)

        # Stream the file
        import httpx
        async def stream_file():
            async with httpx.AsyncClient(timeout=300.0, follow_redirects=True) as hc:
                async with hc.stream("GET", download_url, headers={
                    "User-Agent": "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36",
                    "Accept": "*/*",
                }) as resp:
                    async for chunk in resp.aiter_bytes(8192):
                        yield chunk

        return StreamingResponse(
            stream_file(),
            media_type="video/mp4",
            headers={"Content-Disposition": f'attachment; filename="{filename}"'}
        )
    except HTTPException:
        raise
    except Exception as e:
        raise HTTPException(500, str(e))


@app.get("/api/health")
async def health():
    return {"status": "ok", "version": "1.0.0"}


if __name__ == "__main__":
    import uvicorn
    import os
    port = int(os.environ.get("PORT", 8765))
    uvicorn.run(app, host="0.0.0.0", port=port)
