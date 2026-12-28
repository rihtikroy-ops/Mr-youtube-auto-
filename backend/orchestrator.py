#!/usr/bin/env python3
"""
Mr YouTube Auto — Niche-Agnostic RAM-Safe Sequential Local AI Orchestrator Bridge
Listens on http://127.0.0.1:8787 (zero cloud APIs, zero external frameworks).

Features:
- Strict isolated child subprocess per AI stage (kernel reclaims 100% RAM on exit)
- Real-time live progress reporting (/health, /pipeline/progress) & cancellation (/pipeline/cancel)
- Direct Termux model download manager (/models/download, /models/status, /models/cancel, /models/delete)
- Robust JSON extraction + retry repair loop for Qwen 2.5 3B
- Multi-language Piper TTS voice selection (English & Hindi)
- Fixed FFmpeg Ken Burns duration, xfade crossfades, subtle film grain, loudnorm audio, safe SRT escaping
"""

from __future__ import annotations

import gc
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.parse
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any

HOST = "127.0.0.1"
PORT = int(os.environ.get("MRYT_BRIDGE_PORT", "8787"))
BASE_DIR = Path(os.environ.get("MRYT_BASE_DIR", str(Path.home() / "mr_youtube_auto")))
MODELS_DIR = BASE_DIR / "models"
OUTPUT_DIR = BASE_DIR / "output"
BIN_DIR = BASE_DIR / "bin"
DEFAULT_BGM_PATH = BASE_DIR / "assets" / "bgm" / "ambient_bgm.mp3"

LLAMA_CLI = BIN_DIR / "llama.cpp" / "build" / "bin" / "llama-cli"
WHISPER_CLI = BIN_DIR / "whisper.cpp" / "build" / "bin" / "whisper-cli"
SD_CLI = BIN_DIR / "stable-diffusion.cpp" / "build" / "bin" / "sd"

QWEN_MODEL = MODELS_DIR / "qwen2.5-3b-instruct-q4_k_m.gguf"
WHISPER_MODEL = MODELS_DIR / "ggml-tiny.bin"
PIPER_EN_MODEL = MODELS_DIR / "en_US-lessac-medium.onnx"
PIPER_EN_CONFIG = MODELS_DIR / "en_US-lessac-medium.onnx.json"
PIPER_HI_MODEL = MODELS_DIR / "hi_IN-rohan-medium.onnx"
PIPER_HI_CONFIG = MODELS_DIR / "hi_IN-rohan-medium.onnx.json"
SD_MODEL = MODELS_DIR / "v1-5-pruned-emaonly-q4_0.gguf"

ACTIVE_MODEL: str = "NONE"
ACTIVE_PROC_LOCK = threading.Lock()
ACTIVE_PROC: subprocess.Popen[str] | None = None
CANCEL_REQUESTED: bool = False

LIVE_PROGRESS: dict[str, Any] = {
    "stage": "IDLE",
    "detail": "Ready",
    "percent": 0,
    "updated_at": 0,
}

MODEL_DOWNLOADS_LOCK = threading.Lock()
MODEL_DOWNLOADS: dict[str, dict[str, Any]] = {}


def set_progress(stage: str, detail: str, percent: int = 0) -> None:
    LIVE_PROGRESS["stage"] = stage
    LIVE_PROGRESS["detail"] = detail[:180]
    LIVE_PROGRESS["percent"] = max(0, min(100, int(percent)))
    LIVE_PROGRESS["updated_at"] = int(time.time() * 1000)


def get_ram_stats() -> dict[str, int]:
    total_mb = 0
    avail_mb = 0
    try:
        with open("/proc/meminfo", "r", encoding="utf-8") as fh:
            for line in fh:
                if line.startswith("MemTotal:"):
                    total_mb = int(line.split()[1]) // 1024
                elif line.startswith("MemAvailable:"):
                    avail_mb = int(line.split()[1]) // 1024
    except OSError:
        pass
    return {"total_mb": total_mb, "available_mb": avail_mb, "used_mb": max(0, total_mb - avail_mb)}


def release_memory() -> dict[str, Any]:
    global ACTIVE_MODEL
    ACTIVE_MODEL = "NONE"
    set_progress("IDLE", "Model unloaded — RAM reclaimed", 0)
    gc.collect()
    return {"status": "unloaded", "active_model": ACTIVE_MODEL, "ram": get_ram_stats()}


def cancel_active_process() -> dict[str, Any]:
    global CANCEL_REQUESTED, ACTIVE_PROC
    CANCEL_REQUESTED = True
    with ACTIVE_PROC_LOCK:
        proc = ACTIVE_PROC
        if proc is not None and proc.poll() is None:
            proc.terminate()
            try:
                proc.wait(timeout=3)
            except subprocess.TimeoutExpired:
                proc.kill()
        ACTIVE_PROC = None
    release_memory()
    return {"status": "cancelled", "ram": get_ram_stats()}


def run_cmd(
    cmd: list[str],
    timeout_sec: int = 900,
    input_text: str | None = None,
    stage_label: str = "",
) -> str:
    global ACTIVE_PROC, CANCEL_REQUESTED
    CANCEL_REQUESTED = False
    proc = subprocess.Popen(
        cmd,
        stdin=subprocess.PIPE if input_text is not None else subprocess.DEVNULL,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
    )
    with ACTIVE_PROC_LOCK:
        ACTIVE_PROC = proc
    try:
        stdout, stderr = proc.communicate(input=input_text, timeout=timeout_sec)
        if CANCEL_REQUESTED:
            raise RuntimeError(f"Cancelled by user during {stage_label or 'execution'}.")
        if proc.returncode != 0:
            snippet = (stderr or stdout or "").strip()[-400:]
            raise RuntimeError(f"Command failed (exit {proc.returncode}): {snippet}")
        return stdout
    except subprocess.TimeoutExpired:
        proc.kill()
        proc.communicate()
        raise RuntimeError(f"Stage timed out after {timeout_sec}s.")
    finally:
        with ACTIVE_PROC_LOCK:
            if ACTIVE_PROC is proc:
                ACTIVE_PROC = None


def escape_ffmpeg_filter_path(path: Path) -> str:
    s = str(path).replace("\\", "/")
    s = s.replace(":", r"\:")
    s = s.replace("'", r"\'")
    s = s.replace(",", r"\,")
    s = s.replace("[", r"\[")
    s = s.replace("]", r"\]")
    return s


def hex_to_rgb(value: str, fallback: tuple[int, int, int] = (0, 245, 255)) -> tuple[int, int, int]:
    clean = value.strip().lstrip("#")
    if len(clean) == 6:
        try:
            return (int(clean[0:2], 16), int(clean[2:4], 16), int(clean[4:6], 16))
        except ValueError:
            pass
    return fallback


def compute_sha256(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        while True:
            chunk = fh.read(1024 * 1024)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest()


def _model_download_worker(model_id: str, url: str, file_name: str, expected_sha: str) -> None:
    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    dest = MODELS_DIR / file_name
    part = MODELS_DIR / f"{file_name}.part"
    try:
        existing = part.stat().st_size if part.exists() else 0
        headers = {"Range": f"bytes={existing}-"} if existing > 0 else {}
        req = urllib.request.Request(url, headers=headers)
        with urllib.request.urlopen(req, timeout=30) as resp:
            status = getattr(resp, "status", 200)
            append = status == 206 and existing > 0
            cl = int(resp.headers.get("Content-Length", "0") or "0")
            total = existing + cl if append else cl
            downloaded = existing if append else 0
            mode = "ab" if append else "wb"
            with open(part, mode) as out:
                while True:
                    with MODEL_DOWNLOADS_LOCK:
                        entry = MODEL_DOWNLOADS.get(model_id)
                        if entry and entry.get("cancel"):
                            entry["status"] = "CANCELLED"
                            return
                    chunk = resp.read(256 * 1024)
                    if not chunk:
                        break
                    out.write(chunk)
                    downloaded += len(chunk)
                    with MODEL_DOWNLOADS_LOCK:
                        if model_id in MODEL_DOWNLOADS:
                            MODEL_DOWNLOADS[model_id].update({
                                "status": "DOWNLOADING",
                                "downloaded_bytes": downloaded,
                                "total_bytes": total,
                            })
        if dest.exists():
            dest.unlink()
        part.rename(dest)
        if expected_sha:
            with MODEL_DOWNLOADS_LOCK:
                if model_id in MODEL_DOWNLOADS:
                    MODEL_DOWNLOADS[model_id]["status"] = "VERIFYING"
            actual = compute_sha256(dest)
            if actual.lower() != expected_sha.lower():
                dest.unlink(missing_ok=True)
                raise RuntimeError("SHA-256 checksum mismatch.")
        with MODEL_DOWNLOADS_LOCK:
            MODEL_DOWNLOADS[model_id] = {
                "status": "VERIFIED",
                "downloaded_bytes": dest.stat().st_size,
                "total_bytes": dest.stat().st_size,
                "local_path": str(dest),
                "cancel": False,
                "error": "",
            }
    except Exception as exc:  # noqa: BLE001
        with MODEL_DOWNLOADS_LOCK:
            MODEL_DOWNLOADS[model_id] = {
                "status": "FAILED",
                "downloaded_bytes": part.stat().st_size if part.exists() else 0,
                "total_bytes": 0,
                "cancel": False,
                "error": str(exc),
            }


def handle_research(payload: dict[str, Any]) -> dict[str, Any]:
    set_progress("RESEARCH", "Searching trending YouTube Shorts via yt-dlp...", 20)
    query = str(payload.get("query", "viral youtube shorts")).strip() or "viral youtube shorts"
    max_results = min(15, max(3, int(payload.get("max_results", 8))))
    if shutil.which("yt-dlp") is None:
        raise RuntimeError("yt-dlp not installed. Run setup.sh inside Termux.")
    stdout = run_cmd([
        "yt-dlp",
        "--flat-playlist",
        "--dump-json",
        f"ytsearch{max_results}:{query}",
    ], timeout_sec=120, stage_label="RESEARCH")
    items = []
    for line in stdout.splitlines():
        if not line.strip():
            continue
        data = json.loads(line)
        items.append({
            "id": data.get("id", ""),
            "title": data.get("title", ""),
            "view_count": data.get("view_count") or 0,
            "duration": data.get("duration") or 0,
            "uploader": data.get("uploader", ""),
            "url": data.get("url") or f"https://youtube.com/shorts/{data.get('id', '')}",
        })
    items.sort(key=lambda x: x["view_count"], reverse=True)
    set_progress("RESEARCH", f"Collected {len(items)} trending Shorts", 100)
    return {"trending": items, "count": len(items), "query": query, "ram": get_ram_stats()}


_ANSI_RE = re.compile(r"\x1b\[[0-9;?]*[A-Za-z]")
_LLAMA_FLAGS_CACHE: list[str] | None = None


def _detect_llama_non_interactive_flags() -> list[str]:
    global _LLAMA_FLAGS_CACHE
    if _LLAMA_FLAGS_CACHE is not None:
        return list(_LLAMA_FLAGS_CACHE)
    flags: list[str] = []
    try:
        res = subprocess.run(
            [str(LLAMA_CLI), "--help"],
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            timeout=10,
        )
        help_txt = res.stdout or ""
    except Exception:  # noqa: BLE001
        help_txt = ""
    if "--single-turn" in help_txt:
        flags.append("--single-turn")
    elif "-no-cnv" in help_txt:
        flags.append("-no-cnv")
    elif "--no-conversation" in help_txt:
        flags.append("--no-conversation")
    if "--no-display-prompt" in help_txt:
        flags.append("--no-display-prompt")
    if "--simple-io" in help_txt:
        flags.append("--simple-io")
    if "--no-warmup" in help_txt:
        flags.append("--no-warmup")
    _LLAMA_FLAGS_CACHE = flags
    return list(flags)


def _optimal_mobile_threads() -> int:
    cores = os.cpu_count() or 4
    # On 8-core big.LITTLE phone CPUs, keeping to 4 performance threads avoids efficiency-core barrier stalls
    if cores >= 8:
        return 4
    return max(2, cores)


def _sanitize_json_newlines(text: str) -> str:
    out: list[str] = []
    in_str = False
    escaped = False
    for ch in text:
        if escaped:
            out.append(ch)
            escaped = False
            continue
        if ch == "\\" and in_str:
            out.append(ch)
            escaped = True
            continue
        if ch == '"':
            in_str = not in_str
            out.append(ch)
            continue
        if in_str and ch == "\n":
            out.append("\\n")
        elif in_str and ch == "\r":
            out.append("\\r")
        elif in_str and ch == "\t":
            out.append("\\t")
        else:
            out.append(ch)
    return "".join(out)


def _extract_json_object(raw: str) -> dict[str, Any]:
    text = _ANSI_RE.sub("", raw or "")
    if "<|im_start|>assistant" in text:
        text = text.split("<|im_start|>assistant")[-1]
    text = text.replace("<|im_end|>", "")
    text = re.sub(r"```json\s*|```", "", text)
    text = re.sub(r"\n?>\s*EOF by user.*$", "", text, flags=re.DOTALL).strip()

    # Repair accidental doubled opening braces e.g. "{{\n" emitted when prompt or prefix collides
    while text.startswith("{{"):
        text = text[1:].lstrip()

    decoder = json.JSONDecoder()
    candidates: list[dict[str, Any]] = []
    for variant in (text, re.sub(r",\s*([}\]])", r"\1", _sanitize_json_newlines(text))):
        idx = 0
        while True:
            pos = variant.find("{", idx)
            if pos == -1:
                break
            try:
                obj, end_idx = decoder.raw_decode(variant, pos)
                if isinstance(obj, dict):
                    candidates.append(obj)
                idx = max(pos + 1, end_idx)
            except json.JSONDecodeError:
                idx = pos + 1
        if candidates:
            break

    if not candidates:
        preview = text[:160].replace("\n", " ")
        raise RuntimeError(f"LLM output did not contain a valid JSON object (preview: {preview!r}).")

    # Ignore any echoed prompt template and prefer the real generated script object
    real = [
        c for c in candidates
        if c.get("title") != "click-worthy title under 70 chars"
        and ("narration_script" in c or "scene_prompts" in c or "title" in c)
    ]
    return real[-1] if real else candidates[-1]


def handle_script(payload: dict[str, Any]) -> dict[str, Any]:
    global ACTIVE_MODEL
    if not LLAMA_CLI.exists() or not QWEN_MODEL.exists():
        raise RuntimeError("llama-cli or Qwen 2.5 3B GGUF missing. Run setup.sh first.")

    niche = str(payload.get("content_niche", "General Facts")).strip()
    visual_style = str(payload.get("visual_style", "Cinematic Realistic")).strip()
    custom_instructions = str(payload.get("custom_instructions", "")).strip()
    trending = payload.get("trending", [])
    last_views = int(payload.get("last_video_views", 0))
    threshold = int(payload.get("part_two_threshold", 5000))
    last_title = str(payload.get("last_video_title", ""))
    language = str(payload.get("language", "ENGLISH"))
    make_part_two = last_views >= threshold and bool(last_title)

    mode_instruction = (
        f'Continue the previous successful video "{last_title}" as a gripping Part 2.'
        if make_part_two
        else f'Create a brand-new original 45-60 second YouTube Short in the "{niche}" niche.'
    )
    extra = f"\nCreator instructions: {custom_instructions}" if custom_instructions else ""

    prompt = f"""<|im_start|>system
You output strictly one valid JSON object only. Never output markdown fences, commentary, or extra braces.<|im_end|>
<|im_start|>user
Channel niche: {niche}
Visual style: {visual_style}
Language: {language}{extra}
Trending reference titles: {json.dumps([t.get('title','') for t in trending[:5]], ensure_ascii=False)}
Task: {mode_instruction}

Return ONE JSON object with these exact keys:
{{
  "niche": "{niche}",
  "title": "click-worthy title under 70 chars",
  "description": "SEO optimized description",
  "tags": "comma,separated,keywords,no,hashtags",
  "hashtags": "#Shorts #RelevantTag1 #RelevantTag2",
  "narration_script": "45-60 second engaging narration with strong 2-second hook",
  "scene_prompts": [
    "6 to 8 vivid vertical 9:16 {visual_style} scene prompts tailored to {niche}"
  ],
  "thumbnail_prompt": "high contrast {visual_style} YouTube thumbnail prompt for {niche}",
  "thumbnail_overlay_text": "SHORT 2-4 WORD HOOK",
  "is_part_two": {"true" if make_part_two else "false"}
}}<|im_end|>
<|im_start|>assistant
"""

    ACTIVE_MODEL = "qwen2.5-3b-q4_k_m"
    threads = _optimal_mobile_threads()
    extra_flags = _detect_llama_non_interactive_flags()
    try:
        last_err = ""
        for attempt in range(1, 3):
            set_progress("SCRIPT", f"Generating script JSON with Qwen 2.5 3B (attempt {attempt}/2)...", 30 * attempt)
            stdout = run_cmd([
                str(LLAMA_CLI),
                "-m", str(QWEN_MODEL),
                "-c", "1536",
                "-n", "700",
                "-t", str(threads),
                *extra_flags,
                "--temp", "0.55" if attempt == 2 else "0.7",
                "-p", prompt,
            ], timeout_sec=600, stage_label="SCRIPT")
            try:
                parsed = _extract_json_object(stdout)
                title = str(parsed.get("title", "")).strip() or f"{niche} Short"
                if len(title) > 70:
                    title = title[:67].rstrip() + "..."
                parsed["title"] = title
                parsed["tags"] = str(parsed.get("tags", "")).replace("#", "")
                parsed.setdefault("description", f"Watch this {niche} Short!")
                parsed.setdefault("hashtags", "#Shorts #Facts")
                parsed.setdefault("narration_script", "")
                parsed.setdefault("thumbnail_prompt", f"{visual_style} YouTube thumbnail for {niche}")
                parsed.setdefault("thumbnail_overlay_text", "WATCH TILL END")
                parsed["is_part_two"] = make_part_two
                raw_scenes = parsed.get("scene_prompts")
                scenes = [str(s).strip() for s in raw_scenes if str(s).strip()] if isinstance(raw_scenes, list) else []
                while len(scenes) < 6:
                    scenes.append(f"{visual_style} vertical 9:16 cinematic shot illustrating {niche}")
                parsed["scene_prompts"] = scenes[:8]
                if not str(parsed.get("narration_script", "")).strip():
                    raise RuntimeError("narration_script field missing or empty in Qwen output.")
                set_progress("SCRIPT", "Validated strict JSON script", 100)
                return {"script": parsed, "is_part_two": make_part_two, "ram": get_ram_stats()}
            except Exception as err:  # noqa: BLE001
                last_err = str(err)
        raise RuntimeError(f"Qwen JSON parse failed after 2 attempts: {last_err}")
    finally:
        release_memory()


def handle_voice(payload: dict[str, Any]) -> dict[str, Any]:
    global ACTIVE_MODEL
    text = str(payload.get("narration_script", "")).strip()
    language = str(payload.get("language", "ENGLISH")).upper()
    if not text:
        raise RuntimeError("narration_script is empty.")
    if shutil.which("piper") is None:
        raise RuntimeError("Piper TTS binary missing. Run setup.sh first.")

    model_path = PIPER_EN_MODEL
    used_voice = "en_US-lessac-medium"
    if language in ("HINDI", "BILINGUAL") and PIPER_HI_MODEL.exists():
        model_path = PIPER_HI_MODEL
        used_voice = "hi_IN-rohan-medium"
    elif not PIPER_EN_MODEL.exists():
        raise RuntimeError("Piper ONNX voice model missing. Download it from Models tab or run setup.sh.")

    run_dir = OUTPUT_DIR / str(payload.get("run_id", int(time.time())))
    run_dir.mkdir(parents=True, exist_ok=True)
    wav_path = run_dir / "voiceover.wav"

    ACTIVE_MODEL = f"piper-{used_voice}"
    set_progress("VOICE", f"Synthesizing voiceover with {used_voice}...", 45)
    try:
        run_cmd([
            "piper",
            "--model", str(model_path),
            "--length_scale", "1.03",
            "--noise_scale", "0.5",
            "--output_file", str(wav_path),
        ], timeout_sec=300, input_text=text, stage_label="VOICE")
        warning = ""
        if language in ("HINDI", "BILINGUAL") and used_voice.startswith("en_"):
            warning = "Hindi Piper voice not installed yet; fell back to English voice."
        set_progress("VOICE", f"Saved voiceover.wav ({used_voice})", 100)
        return {
            "wav_path": str(wav_path),
            "voice": used_voice,
            "warning": warning,
            "size_bytes": wav_path.stat().st_size,
            "ram": get_ram_stats(),
        }
    finally:
        release_memory()


def handle_captions(payload: dict[str, Any]) -> dict[str, Any]:
    global ACTIVE_MODEL
    wav_path = Path(str(payload.get("wav_path", "")))
    if not wav_path.exists():
        raise RuntimeError(f"WAV file not found: {wav_path}")
    if not WHISPER_CLI.exists() or not WHISPER_MODEL.exists():
        raise RuntimeError("whisper-cli or ggml-tiny.bin missing. Run setup.sh first.")

    out_prefix = wav_path.parent / "captions"
    ACTIVE_MODEL = "whisper-tiny"
    set_progress("CAPTIONS", "Transcribing voiceover into SRT timestamps...", 45)
    try:
        run_cmd([
            str(WHISPER_CLI),
            "-m", str(WHISPER_MODEL),
            "-f", str(wav_path),
            "-osrt",
            "-of", str(out_prefix),
            "-ml", "28",
        ], timeout_sec=300, stage_label="CAPTIONS")
        srt_path = Path(f"{out_prefix}.srt")
        set_progress("CAPTIONS", "Generated captions.srt", 100)
        return {"srt_path": str(srt_path), "exists": srt_path.exists(), "ram": get_ram_stats()}
    finally:
        release_memory()


def handle_images(payload: dict[str, Any]) -> dict[str, Any]:
    global ACTIVE_MODEL
    prompts = list(payload.get("scene_prompts", []))
    visual_style = str(payload.get("visual_style", "Cinematic Realistic")).strip()
    niche = str(payload.get("content_niche", "")).strip()
    thumb_prompt = str(payload.get("thumbnail_prompt", ""))
    overlay_text = str(payload.get("thumbnail_overlay_text", "WATCH TILL END"))
    accent_hex = str(payload.get("accent_hex", "#00F5FF"))
    if not prompts:
        raise RuntimeError("scene_prompts array is empty.")
    if not SD_CLI.exists() or not SD_MODEL.exists():
        raise RuntimeError("stable-diffusion.cpp binary or SD 1.5 GGUF missing.")

    run_dir = OUTPUT_DIR / str(payload.get("run_id", int(time.time())))
    scenes_dir = run_dir / "scenes"
    scenes_dir.mkdir(parents=True, exist_ok=True)
    generated = []
    capped = prompts[:8]
    total_jobs = len(capped) + 1
    threads = max(2, os.cpu_count() or 4)

    ACTIVE_MODEL = "sd-1.5-quantized"
    try:
        for idx, scene_prompt in enumerate(capped):
            pct = int(((idx) / total_jobs) * 100)
            set_progress("IMAGES", f"Rendering scene {idx + 1}/{len(capped)} (SD 1.5)...", pct)
            out_img = scenes_dir / f"scene_{idx:02d}.png"
            run_cmd([
                str(SD_CLI),
                "-m", str(SD_MODEL),
                "-t", str(threads),
                "-p", f"{scene_prompt}, {visual_style}, {niche}, ultra sharp, vertical 9:16 framing",
                "-n", "text, watermark, blurry, deformed, low quality",
                "-W", "512", "-H", "896",
                "--steps", "18",
                "-o", str(out_img),
            ], timeout_sec=480, stage_label=f"IMAGE {idx + 1}/{len(capped)}")
            generated.append(str(out_img))

        set_progress("IMAGES", "Rendering high-contrast thumbnail background...", int((len(capped) / total_jobs) * 100))
        thumb_raw = run_dir / "thumb_raw.png"
        run_cmd([
            str(SD_CLI),
            "-m", str(SD_MODEL),
            "-t", str(threads),
            "-p", f"{thumb_prompt or capped[0]}, {visual_style}, high contrast YouTube thumbnail",
            "-n", "text, watermark, blurry, low quality",
            "-W", "768", "-H", "432",
            "--steps", "18",
            "-o", str(thumb_raw),
        ], timeout_sec=480, stage_label="THUMBNAIL")

        thumb_final = run_dir / "thumbnail_final.jpg"
        apply_thumbnail_overlay(thumb_raw, thumb_final, overlay_text, accent_hex)
        set_progress("IMAGES", f"Finished {len(generated)} scenes + thumbnail", 100)
        return {"scene_paths": generated, "thumbnail_path": str(thumb_final), "ram": get_ram_stats()}
    finally:
        release_memory()


def apply_thumbnail_overlay(src: Path, dst: Path, text: str, accent_hex: str) -> None:
    try:
        from PIL import Image, ImageDraw, ImageFilter, ImageFont
    except ImportError:
        shutil.copy2(src, dst)
        return

    rgb = hex_to_rgb(accent_hex)
    img = Image.open(src).convert("RGBA").resize((1280, 720))
    vig = Image.new("RGBA", img.size, (0, 0, 0, 0))
    vdraw = ImageDraw.Draw(vig)
    for step in range(0, 120, 4):
        alpha = int((step / 120.0) * 180)
        pad = 120 - step
        vdraw.rectangle([pad * 2, pad, 1280 - pad * 2, 720 - pad], outline=(0, 0, 0, alpha), width=8)
    vig = vig.filter(ImageFilter.GaussianBlur(radius=30))
    img = Image.alpha_composite(img, vig)

    draw = ImageDraw.Draw(img)
    try:
        font = ImageFont.truetype("/system/fonts/Roboto-Bold.ttf", 92)
    except OSError:
        font = ImageFont.load_default()
    headline = text.upper().strip()[:26] or "WATCH TILL END"
    bbox = draw.textbbox((0, 0), headline, font=font)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    tx, ty = (1280 - tw) // 2, 720 - th - 110
    draw.text((tx, ty + 4), headline, font=font, fill=(*rgb, 255), stroke_width=8, stroke_fill=(0, 0, 0, 255))
    draw.text((tx, ty), headline, font=font, fill=(255, 255, 255, 255), stroke_width=4, stroke_fill=(*rgb, 255))
    img.convert("RGB").save(dst, "JPEG", quality=92)


def handle_render(payload: dict[str, Any]) -> dict[str, Any]:
    if shutil.which("ffmpeg") is None:
        raise RuntimeError("FFmpeg not installed. Run pkg install ffmpeg.")
    scenes = [Path(p) for p in payload.get("scene_paths", []) if Path(p).exists()]
    wav_path = Path(str(payload.get("wav_path", "")))
    srt_path = Path(str(payload.get("srt_path", "")))
    raw_bgm = str(payload.get("bgm_path", "")).strip()
    bgm_path = Path(os.path.expanduser(raw_bgm)) if raw_bgm else DEFAULT_BGM_PATH
    if not scenes or not wav_path.exists():
        raise RuntimeError("Missing scene images or voiceover.wav for FFmpeg render.")

    out_mp4 = wav_path.parent / "short_final.mp4"
    probe_out = run_cmd([
        "ffprobe", "-v", "error", "-show_entries", "format=duration",
        "-of", "default=noprint_wrappers=1:nokey=1", str(wav_path),
    ], stage_label="FFPROBE")
    total_dur = max(12.0, float(probe_out.strip() or "45.0"))
    fade_dur = 0.45
    fps = 30
    n = len(scenes)
    per_scene = (total_dur + fade_dur * max(0, n - 1)) / max(1, n)
    frames_per_scene = max(fps, int(round(per_scene * fps)))

    set_progress("RENDER", f"Encoding {n} scenes ({round(total_dur, 1)}s) with Ken Burns, crossfades & grain...", 30)

    inputs: list[str] = []
    filters: list[str] = []
    for idx, img in enumerate(scenes):
        # Single-frame input fed directly into zoompan d=frames_per_scene prevents duration multiplication
        inputs.extend(["-i", str(img)])
        zoom_dir = "min(zoom+0.0010,1.16)" if idx % 2 == 0 else "if(eq(on,1),1.15,max(zoom-0.0009,1.0))"
        filters.append(
            f"[{idx}:v]scale=1080:1920:force_original_aspect_ratio=increase,"
            f"crop=1080:1920,"
            f"zoompan=z='{zoom_dir}':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':"
            f"d={frames_per_scene}:s=1080x1920:fps={fps},"
            f"vignette=PI/4,noise=alls=4:allf=t+u,format=yuv420p[v{idx}]"
        )

    # Smooth xfade crossfade chain across all scene clips
    last_label = "v0"
    running_dur = frames_per_scene / float(fps)
    for idx in range(1, n):
        offset = max(0.2, running_dur - fade_dur)
        next_label = f"xf{idx}"
        filters.append(
            f"[{last_label}][v{idx}]xfade=transition=fade:duration={fade_dur}:offset={offset:.3f}[{next_label}]"
        )
        running_dur = offset + (frames_per_scene / float(fps))
        last_label = next_label

    v_final = f"[{last_label}]"
    if srt_path.exists():
        safe_srt = escape_ffmpeg_filter_path(srt_path)
        filters.append(
            f"[{last_label}]subtitles='{safe_srt}':force_style='Fontsize=20,Bold=1,"
            f"PrimaryColour=&H00FFFFFF,OutlineColour=&H00000000,Outline=3,Alignment=2,MarginV=120'[vsub]"
        )
        v_final = "[vsub]"

    audio_idx = n
    inputs.extend(["-i", str(wav_path)])
    if bgm_path.exists():
        bgm_idx = audio_idx + 1
        inputs.extend(["-stream_loop", "-1", "-i", str(bgm_path)])
        filters.append(
            f"[{bgm_idx}:a]volume=0.14[bgm];"
            f"[{audio_idx}:a][bgm]amix=inputs=2:duration=first:dropout_transition=2,"
            f"loudnorm=I=-16:TP=-1.5:LRA=11[aout]"
        )
    else:
        filters.append(f"[{audio_idx}:a]loudnorm=I=-16:TP=-1.5:LRA=11[aout]")
    a_final = "[aout]"

    cmd = [
        "ffmpeg", "-y", *inputs,
        "-filter_complex", ";".join(filters),
        "-map", v_final, "-map", a_final,
        "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
        "-c:a", "aac", "-b:a", "128k",
        "-t", f"{total_dur:.2f}",
        "-movflags", "+faststart",
        str(out_mp4),
    ]
    run_cmd(cmd, timeout_sec=900, stage_label="RENDER")
    set_progress("RENDER", f"Encoded {out_mp4.name} ({round(out_mp4.stat().st_size / 1_048_576, 1)} MB)", 100)
    return {
        "video_path": str(out_mp4),
        "duration_sec": round(total_dur, 2),
        "size_bytes": out_mp4.stat().st_size,
        "ram": get_ram_stats(),
    }


def model_inventory() -> dict[str, Any]:
    with MODEL_DOWNLOADS_LOCK:
        dl_copy = {k: dict(v) for k, v in MODEL_DOWNLOADS.items()}
    return {
        "models_dir": str(MODELS_DIR),
        "paths": {
            "qwen_ready": QWEN_MODEL.exists(),
            "whisper_ready": WHISPER_MODEL.exists(),
            "piper_ready": PIPER_EN_MODEL.exists() and PIPER_EN_CONFIG.exists(),
            "piper_hi_ready": PIPER_HI_MODEL.exists() and PIPER_HI_CONFIG.exists(),
            "sd_ready": SD_MODEL.exists(),
            "ffmpeg_ready": shutil.which("ffmpeg") is not None,
            "ytdlp_ready": shutil.which("yt-dlp") is not None,
            "bgm_ready": DEFAULT_BGM_PATH.exists(),
        },
        "downloads": dl_copy,
    }


class BridgeHandler(BaseHTTPRequestHandler):
    def _send(self, status: int, body: dict[str, Any]) -> None:
        raw = json.dumps(body, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def _read_json(self) -> dict[str, Any]:
        length = int(self.headers.get("Content-Length", "0"))
        if length <= 0:
            return {}
        return json.loads(self.rfile.read(length).decode("utf-8"))

    def do_GET(self) -> None:
        parsed = urllib.parse.urlparse(self.path)
        route = parsed.path
        if route == "/health":
            inv = model_inventory()
            self._send(200, {
                "ok": True,
                "active_model": ACTIVE_MODEL,
                "ram": get_ram_stats(),
                "paths": inv["paths"],
                "models_dir": inv["models_dir"],
                "progress": dict(LIVE_PROGRESS),
            })
        elif route == "/pipeline/progress":
            self._send(200, {"active_model": ACTIVE_MODEL, "progress": dict(LIVE_PROGRESS), "ram": get_ram_stats()})
        elif route == "/models/status":
            self._send(200, model_inventory())
        elif route == "/oauth2callback":
            import html as _html
            params = urllib.parse.parse_qs(parsed.query)
            err = (params.get("error") or [""])[0]
            has_code = bool((params.get("code") or [""])[0])
            deep_link = "mryoutubeauto://oauth2callback" + (f"?{parsed.query}" if parsed.query else "")
            safe_link = _html.escape(deep_link, quote=True)
            title = "OAuth Cancelled" if err else ("Authorization Received" if has_code else "OAuth Callback Ready")
            note = (
                f"Google returned error: {_html.escape(err)}"
                if err
                else "Tap below to return to Mr YouTube Auto, or copy the full URL from your browser address bar and paste it into Setup → Manual OAuth."
            )
            page = (
                "<!doctype html><html><head><meta charset='utf-8'/>"
                "<meta name='viewport' content='width=device-width,initial-scale=1'/>"
                "<title>Mr YouTube Auto — OAuth</title>"
                "<style>body{font-family:system-ui,sans-serif;background:#070B18;color:#F1F5F9;display:flex;"
                "min-height:100vh;align-items:center;justify-content:center;padding:20px;margin:0}"
                ".card{max-width:420px;width:100%;background:#111827;border:1px solid #00F5FF55;border-radius:20px;padding:24px}"
                "a,button{display:block;width:100%;box-sizing:border-box;text-align:center;margin-top:12px;padding:12px 16px;"
                "border-radius:12px;font-weight:700;border:none;text-decoration:none;cursor:pointer}"
                ".primary{background:#00F5FF;color:#041018}.secondary{background:#1F2937;color:#E5E7EB;border:1px solid #374151}"
                "</style></head><body><div class='card'><h2>"
                + _html.escape(title)
                + "</h2><p>"
                + note
                + "</p><a class='primary' href='"
                + safe_link
                + "'>Return to Mr YouTube Auto</a>"
                "<button class='secondary' onclick='navigator.clipboard.writeText(window.location.href).then(()=>this.textContent=\"Copied!\")'>Copy Full Redirect URL</button>"
                "</div></body></html>"
            ).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(page)))
            self.end_headers()
            self.wfile.write(page)
        else:
            self._send(404, {"error": "Unknown route"})

    def do_POST(self) -> None:
        try:
            payload = self._read_json()
            if self.path == "/unload":
                self._send(200, release_memory())
            elif self.path == "/pipeline/cancel":
                self._send(200, cancel_active_process())
            elif self.path == "/models/download":
                model_id = str(payload.get("id", "")).strip()
                url = str(payload.get("url", "")).strip()
                file_name = str(payload.get("file_name", "")).strip()
                expected_sha = str(payload.get("sha256", "")).strip()
                if not model_id or not url or not file_name:
                    self._send(400, {"error": "id, url, and file_name are required."})
                    return
                with MODEL_DOWNLOADS_LOCK:
                    MODEL_DOWNLOADS[model_id] = {
                        "status": "DOWNLOADING",
                        "downloaded_bytes": 0,
                        "total_bytes": 0,
                        "cancel": False,
                        "error": "",
                    }
                threading.Thread(
                    target=_model_download_worker,
                    args=(model_id, url, file_name, expected_sha),
                    daemon=True,
                ).start()
                self._send(202, {"status": "started", "id": model_id, "models_dir": str(MODELS_DIR)})
            elif self.path == "/models/cancel":
                model_id = str(payload.get("id", "")).strip()
                with MODEL_DOWNLOADS_LOCK:
                    if model_id in MODEL_DOWNLOADS:
                        MODEL_DOWNLOADS[model_id]["cancel"] = True
                self._send(200, {"status": "cancelling", "id": model_id})
            elif self.path == "/models/delete":
                file_name = Path(str(payload.get("file_name", ""))).name
                if file_name:
                    (MODELS_DIR / file_name).unlink(missing_ok=True)
                    (MODELS_DIR / f"{file_name}.part").unlink(missing_ok=True)
                self._send(200, {"status": "deleted", "file_name": file_name})
            elif self.path == "/research":
                self._send(200, handle_research(payload))
            elif self.path == "/script":
                self._send(200, handle_script(payload))
            elif self.path == "/voice":
                self._send(200, handle_voice(payload))
            elif self.path == "/captions":
                self._send(200, handle_captions(payload))
            elif self.path == "/images":
                self._send(200, handle_images(payload))
            elif self.path == "/render":
                self._send(200, handle_render(payload))
            else:
                self._send(404, {"error": "Unknown endpoint"})
        except Exception as exc:  # noqa: BLE001
            set_progress("ERROR", str(exc), 0)
            self._send(500, {"error": str(exc), "ram": get_ram_stats()})

    def log_message(self, fmt: str, *args: Any) -> None:
        sys.stdout.write(f"[bridge] {fmt % args}\n")


class ReusableThreadingHTTPServer(ThreadingHTTPServer):
    allow_reuse_address = True


if __name__ == "__main__":
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    pid_file = BASE_DIR / "bridge.pid"
    try:
        pid_file.write_text(str(os.getpid()), encoding="utf-8")
    except OSError:
        pass
    print(f"Mr YouTube Auto Bridge listening on http://{HOST}:{PORT}", flush=True)
    print(f"Base dir: {BASE_DIR}", flush=True)
    try:
        ReusableThreadingHTTPServer((HOST, PORT), BridgeHandler).serve_forever()
    finally:
        try:
            pid_file.unlink(missing_ok=True)
        except OSError:
            pass
