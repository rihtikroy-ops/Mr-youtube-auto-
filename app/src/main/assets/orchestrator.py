#!/usr/bin/env python3
"""
Mr YouTube Auto — Niche-Agnostic RAM-Safe Sequential Local AI Orchestrator Bridge
Listens on http://127.0.0.1:8787 (zero cloud APIs, zero external frameworks).

Every AI stage executes inside an isolated child subprocess. When a stage
finishes, its process exits immediately so the Linux kernel reclaims 100% of
model RAM before the next model is loaded.
"""

from __future__ import annotations

import gc
import json
import os
import re
import shutil
import subprocess
import sys
import time
from http.server import BaseHTTPRequestHandler, HTTPServer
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
PIPER_MODEL = MODELS_DIR / "en_US-lessac-medium.onnx"
SD_MODEL = MODELS_DIR / "v1-5-pruned-emaonly-q4_0.gguf"

ACTIVE_MODEL: str = "NONE"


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
    gc.collect()
    return {"status": "unloaded", "active_model": ACTIVE_MODEL, "ram": get_ram_stats()}


def run_cmd(cmd: list[str], timeout_sec: int = 900, input_text: str | None = None) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        cmd,
        input=input_text,
        capture_output=True,
        text=True,
        timeout=timeout_sec,
        check=True,
    )


def hex_to_rgb(value: str, fallback: tuple[int, int, int] = (0, 245, 255)) -> tuple[int, int, int]:
    clean = value.strip().lstrip("#")
    if len(clean) == 6:
        try:
            return (int(clean[0:2], 16), int(clean[2:4], 16), int(clean[4:6], 16))
        except ValueError:
            pass
    return fallback


def handle_research(payload: dict[str, Any]) -> dict[str, Any]:
    query = str(payload.get("query", "viral youtube shorts")).strip() or "viral youtube shorts"
    max_results = min(15, max(3, int(payload.get("max_results", 8))))
    if shutil.which("yt-dlp") is None:
        raise RuntimeError("yt-dlp not installed. Run setup.sh inside Termux.")
    proc = run_cmd([
        "yt-dlp",
        "--flat-playlist",
        "--dump-json",
        f"ytsearch{max_results}:{query}",
    ], timeout_sec=120)
    items = []
    for line in proc.stdout.splitlines():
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
    return {"trending": items, "count": len(items), "query": query, "ram": get_ram_stats()}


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

    prompt = f"""You are a viral YouTube Shorts scriptwriter.
Channel niche: {niche}
Visual style: {visual_style}
Language: {language}{extra}
Trending reference titles: {json.dumps([t.get('title','') for t in trending[:5]], ensure_ascii=False)}
Task: {mode_instruction}

Respond with STRICT VALID JSON ONLY (no markdown, no explanation):
{{
  "niche": "{niche}",
  "title": "click-worthy title under 70 chars",
  "description": "SEO optimized description",
  "tags": "comma,separated,keywords,no,hashtags",
  "hashtags": "#Shorts #RelevantTag1 #RelevantTag2",
  "narration_script": "45-60 second engaging narration with strong 2-second hook",
  "scene_prompts": [
    "6 to 8 vertical 9:16 {visual_style} image prompts tailored to {niche}"
  ],
  "thumbnail_prompt": "high contrast {visual_style} YouTube thumbnail prompt for {niche}",
  "thumbnail_overlay_text": "SHORT 2-4 WORD HOOK",
  "is_part_two": {"true" if make_part_two else "false"}
}}"""

    ACTIVE_MODEL = "qwen2.5-3b-q4_k_m"
    try:
        proc = run_cmd([
            str(LLAMA_CLI),
            "-m", str(QWEN_MODEL),
            "-c", "2048",
            "-n", "900",
            "--temp", "0.75",
            "--no-display-prompt",
            "-p", prompt,
        ], timeout_sec=600)
        raw = proc.stdout.strip()
        match = re.search(r"\{[\s\S]*\}", raw)
        if not match:
            raise RuntimeError("LLM output did not contain valid JSON.")
        parsed = json.loads(match.group(0))
        return {"script": parsed, "is_part_two": make_part_two, "ram": get_ram_stats()}
    finally:
        release_memory()


def handle_voice(payload: dict[str, Any]) -> dict[str, Any]:
    global ACTIVE_MODEL
    text = str(payload.get("narration_script", "")).strip()
    if not text:
        raise RuntimeError("narration_script is empty.")
    if shutil.which("piper") is None or not PIPER_MODEL.exists():
        raise RuntimeError("Piper TTS binary or ONNX model missing. Run setup.sh first.")

    run_dir = OUTPUT_DIR / str(payload.get("run_id", int(time.time())))
    run_dir.mkdir(parents=True, exist_ok=True)
    wav_path = run_dir / "voiceover.wav"

    ACTIVE_MODEL = "piper-tts"
    try:
        run_cmd([
            "piper",
            "--model", str(PIPER_MODEL),
            "--length_scale", "1.05",
            "--noise_scale", "0.5",
            "--output_file", str(wav_path),
        ], timeout_sec=300, input_text=text)
        return {"wav_path": str(wav_path), "size_bytes": wav_path.stat().st_size, "ram": get_ram_stats()}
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
    try:
        run_cmd([
            str(WHISPER_CLI),
            "-m", str(WHISPER_MODEL),
            "-f", str(wav_path),
            "-osrt",
            "-of", str(out_prefix),
            "-ml", "28",
        ], timeout_sec=300)
        srt_path = Path(f"{out_prefix}.srt")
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

    ACTIVE_MODEL = "sd-1.5-quantized"
    try:
        for idx, scene_prompt in enumerate(prompts[:8]):
            out_img = scenes_dir / f"scene_{idx:02d}.png"
            run_cmd([
                str(SD_CLI),
                "-m", str(SD_MODEL),
                "-p", f"{scene_prompt}, {visual_style}, {niche}, ultra sharp, vertical 9:16 framing",
                "-n", "text, watermark, blurry, deformed, low quality",
                "-W", "512", "-H", "896",
                "--steps", "18",
                "-o", str(out_img),
            ], timeout_sec=480)
            generated.append(str(out_img))

        thumb_raw = run_dir / "thumb_raw.png"
        run_cmd([
            str(SD_CLI),
            "-m", str(SD_MODEL),
            "-p", f"{thumb_prompt or prompts[0]}, {visual_style}, high contrast YouTube thumbnail",
            "-n", "text, watermark, blurry, low quality",
            "-W", "768", "-H", "432",
            "--steps", "18",
            "-o", str(thumb_raw),
        ], timeout_sec=480)

        thumb_final = run_dir / "thumbnail_final.jpg"
        apply_thumbnail_overlay(thumb_raw, thumb_final, overlay_text, accent_hex)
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
    probe = run_cmd([
        "ffprobe", "-v", "error", "-show_entries", "format=duration",
        "-of", "default=noprint_wrappers=1:nokey=1", str(wav_path),
    ])
    total_dur = max(12.0, float(probe.stdout.strip() or "45.0"))
    per_scene = total_dur / len(scenes)
    fps = 30
    frames_per_scene = max(30, int(per_scene * fps))

    inputs: list[str] = []
    filters: list[str] = []
    for idx, img in enumerate(scenes):
        inputs.extend(["-loop", "1", "-t", f"{per_scene + 0.6:.2f}", "-i", str(img)])
        filters.append(
            f"[{idx}:v]scale=1080:1920:force_original_aspect_ratio=increase,"
            f"crop=1080:1920,"
            f"zoompan=z='min(zoom+0.0012,1.18)':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':"
            f"d={frames_per_scene}:s=1080x1920:fps={fps},"
            f"vignette=PI/4,format=yuv420p[v{idx}]"
        )

    concat_labels = "".join(f"[v{i}]" for i in range(len(scenes)))
    filters.append(f"{concat_labels}concat=n={len(scenes)}:v=1:a=0[vcat]")
    v_final = "[vcat]"
    if srt_path.exists():
        safe_srt = str(srt_path).replace(":", r"\:")
        filters.append(
            f"[vcat]subtitles='{safe_srt}':force_style='Fontsize=20,Bold=1,"
            f"PrimaryColour=&H00FFFFFF,OutlineColour=&H00000000,Outline=3,Alignment=2,MarginV=120'[vsub]"
        )
        v_final = "[vsub]"

    audio_idx = len(scenes)
    inputs.extend(["-i", str(wav_path)])
    if bgm_path.exists():
        bgm_idx = audio_idx + 1
        inputs.extend(["-stream_loop", "-1", "-i", str(bgm_path)])
        filters.append(
            f"[{bgm_idx}:a]volume=0.14[bgm];[{audio_idx}:a][bgm]amix=inputs=2:duration=first:dropout_transition=2[aout]"
        )
        a_final = "[aout]"
    else:
        a_final = f"{audio_idx}:a"

    cmd = [
        "ffmpeg", "-y", *inputs,
        "-filter_complex", ";".join(filters),
        "-map", v_final, "-map", a_final,
        "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
        "-c:a", "aac", "-b:a", "128k",
        "-shortest", "-movflags", "+faststart",
        str(out_mp4),
    ]
    run_cmd(cmd, timeout_sec=900)
    return {"video_path": str(out_mp4), "duration_sec": round(total_dur, 2), "size_bytes": out_mp4.stat().st_size, "ram": get_ram_stats()}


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
        if self.path == "/health":
            self._send(200, {
                "ok": True,
                "active_model": ACTIVE_MODEL,
                "ram": get_ram_stats(),
                "paths": {
                    "qwen_ready": QWEN_MODEL.exists(),
                    "whisper_ready": WHISPER_MODEL.exists(),
                    "piper_ready": PIPER_MODEL.exists(),
                    "sd_ready": SD_MODEL.exists(),
                    "ffmpeg_ready": shutil.which("ffmpeg") is not None,
                    "ytdlp_ready": shutil.which("yt-dlp") is not None,
                    "bgm_ready": DEFAULT_BGM_PATH.exists(),
                },
            })
        else:
            self._send(404, {"error": "Unknown route"})

    def do_POST(self) -> None:
        try:
            payload = self._read_json()
            if self.path == "/unload":
                self._send(200, release_memory())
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
            self._send(500, {"error": str(exc), "ram": get_ram_stats()})

    def log_message(self, fmt: str, *args: Any) -> None:
        sys.stdout.write(f"[bridge] {fmt % args}\n")


if __name__ == "__main__":
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    print(f"Mr YouTube Auto Bridge listening on http://{HOST}:{PORT}")
    print(f"Base dir: {BASE_DIR}")
    HTTPServer((HOST, PORT), BridgeHandler).serve_forever()
