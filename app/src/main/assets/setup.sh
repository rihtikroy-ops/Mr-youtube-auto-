#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

# ==============================================================================
# Mr YouTube Auto — Zero-Broken-Package On-Device YouTube Shorts Installer
# Works for ANY user-configured channel niche. Installs core CLI + mryt-cli,
# builds llama.cpp / whisper.cpp / stable-diffusion.cpp safely, and runs Bridge.
# ==============================================================================

BASE_DIR="$HOME/mr_youtube_auto"
MODELS_DIR="$BASE_DIR/models"
OUTPUT_DIR="$BASE_DIR/output"
ASSETS_DIR="$BASE_DIR/assets"
BGM_DIR="$ASSETS_DIR/bgm"
BIN_DIR="$BASE_DIR/bin"
LOCK_PID_FILE="$BASE_DIR/setup.pid"
STATUS_JSON="$BASE_DIR/setup_status.json"
PREFIX_DIR="${PREFIX:-/data/data/com.termux/files/usr}"
CURRENT_STEP=0
CURRENT_STEP_LABEL="Initializing"

write_status() {
  local st="$1"
  local msg="$2"
  mkdir -p "$BASE_DIR"
  printf '{"step":%d,"total":7,"status":"%s","label":"%s","detail":"%s","updated_at":"%s"}\n' \
    "$CURRENT_STEP" "$st" \
    "$(printf '%s' "$CURRENT_STEP_LABEL" | tr '"' "'" | tr -d '\n')" \
    "$(printf '%s' "$msg" | tr '"' "'" | tr -d '\n' | head -c 220)" \
    "$(date -u '+%Y-%m-%dT%H:%M:%SZ')" > "$STATUS_JSON"
}

REQUIRED_GB=7

START_BRIDGE=0
for arg in "$@"; do
  if [ "$arg" = "--start-bridge" ]; then
    START_BRIDGE=1
  fi
done

echo "=================================================="
echo "  Mr YouTube Auto — Automated Termux AI Setup"
echo "=================================================="

mkdir -p "$BASE_DIR"

# Single-instance guard so accidental double-taps cannot collide on apt/dpkg locks
if [ -f "$LOCK_PID_FILE" ]; then
  EXISTING_PID="$(cat "$LOCK_PID_FILE" 2>/dev/null || true)"
  if [ -n "$EXISTING_PID" ] && [ "$EXISTING_PID" != "$$" ] && kill -0 "$EXISTING_PID" 2>/dev/null; then
    echo "ERROR: Setup is already running (PID: $EXISTING_PID)."
    echo "Switch to the active Termux session and wait for it to finish (do not tap RUN twice)."
    echo "If it is stuck, run: mryt-cli doctor"
    exit 2
  fi
fi
echo "$$" > "$LOCK_PID_FILE"
write_status "RUNNING" "Checking storage and Termux settings"
trap 'rc=$?; if [ $rc -ne 0 ]; then write_status "FAILED" "Stopped at step $CURRENT_STEP ($CURRENT_STEP_LABEL), exit=$rc"; fi; rm -f "$LOCK_PID_FILE"' EXIT

# Ensure Termux allows future one-tap runs from Mr YouTube Auto
mkdir -p "$HOME/.termux"
if ! grep -q '^allow-external-apps *= *true' "$HOME/.termux/termux.properties" 2>/dev/null; then
  echo 'allow-external-apps = true' >> "$HOME/.termux/termux.properties"
  command -v termux-reload-settings >/dev/null 2>&1 && termux-reload-settings || true
fi

CURRENT_STEP=1
CURRENT_STEP_LABEL="Checking storage"
FREE_KB=$(df -k "$HOME" | tail -1 | awk '{print $4}')
FREE_GB=$((FREE_KB / 1024 / 1024))
write_status "RUNNING" "Available storage: ${FREE_GB} GB"
echo "[1/7] Available storage: ${FREE_GB} GB (Recommended: >= ${REQUIRED_GB} GB)"
if [ "$FREE_GB" -lt "$REQUIRED_GB" ]; then
  echo "ERROR: Not enough free space. Need at least ${REQUIRED_GB} GB free."
  exit 1
fi

mkdir -p "$MODELS_DIR" "$OUTPUT_DIR" "$BGM_DIR" "$BIN_DIR"

CURRENT_STEP=2
CURRENT_STEP_LABEL="Installing Termux packages"
write_status "RUNNING" "Installing core packages (python, ffmpeg, git, build tools)"
echo "[2/7] Installing Termux core packages (python, ffmpeg, git, cmake, make, curl)..."
export DEBIAN_FRONTEND=noninteractive

# Check for another active apt/dpkg process before calling apt-get (avoids infinite lock loop)
WAIT_SEC=0
MAX_WAIT_SEC=20
while command -v pgrep >/dev/null 2>&1; do
  HELD_PIDS=""
  for proc in apt apt-get dpkg; do
    p="$(pgrep -x "$proc" 2>/dev/null | tr '\n' ' ' || true)"
    HELD_PIDS="${HELD_PIDS}${p}"
  done
  HELD_PIDS="$(echo "$HELD_PIDS" | sed 's/  */ /g; s/^ //; s/ $//')"
  if [ -z "$HELD_PIDS" ]; then
    break
  fi
  if [ "$WAIT_SEC" -ge "$MAX_WAIT_SEC" ]; then
    echo "ERROR: dpkg/apt is locked by another Termux process (PID: $HELD_PIDS)."
    echo "Fix (run once inside Termux):"
    echo "  kill -9 $HELD_PIDS && dpkg --configure -a"
    echo "Then tap RUN Automatic Setup again."
    exit 1
  fi
  echo " -> Waiting for existing apt/dpkg process (PID: $HELD_PIDS)... (${WAIT_SEC}s/${MAX_WAIT_SEC}s)"
  sleep 5
  WAIT_SEC=$((WAIT_SEC + 5))
done

# Safely repair any previously interrupted package install
dpkg --configure -a --force-confnew >/dev/null 2>&1 || true

# Single update pass + core package install (strictly Termux-verified packages only)
if ! apt-get update -y -o Acquire::Retries=3 -o DPkg::Lock::Timeout=60; then
  echo " -> Mirror check fallback via pkg update..."
  pkg update -y
fi
apt-get install -y \
  -o Dpkg::Options::="--force-confnew" \
  -o DPkg::Lock::Timeout=60 \
  python ffmpeg git cmake clang make curl wget libopenblas pkg-config termux-api

# Install optional mirror-dependent packages individually without failing setup if absent on a mirror
for opt_pkg in libwebp libass espeak-ng espeak; do
  if apt-get install -y -o Dpkg::Options::="--force-confnew" -o DPkg::Lock::Timeout=30 "$opt_pkg" >/dev/null 2>&1; then
    echo " [OK] Optional package installed: $opt_pkg"
  else
    echo " [SKIP] Optional package unavailable on this mirror: $opt_pkg (safe to skip)"
  fi
done

# Install default built-in CLI: mryt-cli
cat > "$BIN_DIR/mryt-cli" <<'EOF_CLI'
#!/usr/bin/env python3
import argparse
import json
import os
import shutil
import signal
import subprocess
import sys
import urllib.request
from pathlib import Path

BASE_DIR = Path(os.environ.get("MRYT_BASE_DIR", str(Path.home() / "mr_youtube_auto")))
BRIDGE_URL = os.environ.get("MRYT_BRIDGE_URL", "http://127.0.0.1:8787").rstrip("/")
PID_FILE = BASE_DIR / "bridge.pid"
SETUP_PID = BASE_DIR / "setup.pid"
ORCH_PATH = BASE_DIR / "orchestrator.py"


def bridge_get(path: str, timeout: int = 4) -> dict:
    with urllib.request.urlopen(f"{BRIDGE_URL}{path}", timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def bridge_post(path: str, payload: dict, timeout: int = 600) -> dict:
    data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        f"{BRIDGE_URL}{path}",
        data=data,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def cmd_status(_args: argparse.Namespace) -> int:
    print(f"Base dir : {BASE_DIR}")
    try:
        health = bridge_get("/health")
        print("Bridge   : ONLINE", BRIDGE_URL)
        print("Active   :", health.get("active_model"))
        print("RAM (MB) :", health.get("ram"))
        print("Models   :", json.dumps(health.get("paths", {}), indent=2))
        return 0
    except Exception as exc:
        print(f"Bridge   : OFFLINE ({exc})")
        return 1


def cmd_doctor(_args: argparse.Namespace) -> int:
    print("Running mryt-cli auto-doctor...")
    for lock in (SETUP_PID,):
        if lock.exists():
            lock.unlink(missing_ok=True)
            print(" -> Cleared stale lock:", lock.name)
    subprocess.run(["dpkg", "--configure", "-a"], check=False)
    termux_props = Path.home() / ".termux" / "termux.properties"
    termux_props.parent.mkdir(parents=True, exist_ok=True)
    existing = termux_props.read_text(encoding="utf-8") if termux_props.exists() else ""
    if "allow-external-apps" not in existing:
        with open(termux_props, "a", encoding="utf-8") as fh:
            fh.write("\nallow-external-apps = true\n")
        subprocess.run(["termux-reload-settings"], check=False)
        print(" -> Enabled allow-external-apps = true")
    for name in ("ffmpeg", "git", "cmake", "python3", "yt-dlp"):
        print(f" -> {name:10s}: {shutil.which(name) or 'MISSING'}")
    sd_cache = BASE_DIR / "bin" / "stable-diffusion.cpp" / "build" / "CMakeCache.txt"
    if sd_cache.exists() and "SD_WEBP" not in sd_cache.read_text(encoding="utf-8", errors="ignore"):
        shutil.rmtree(sd_cache.parent, ignore_errors=True)
        print(" -> Cleaned stale stable-diffusion.cpp CMake cache")
    print("Doctor finished cleanly.")
    return 0


def cmd_bridge(args: argparse.Namespace) -> int:
    action = args.action
    if action in ("stop", "restart"):
        if PID_FILE.exists():
            try:
                pid = int(PID_FILE.read_text().strip())
                os.kill(pid, signal.SIGTERM)
                print(f"Stopped bridge PID {pid}")
            except Exception:
                pass
            PID_FILE.unlink(missing_ok=True)
        if action == "stop":
            return 0
    if action in ("start", "restart"):
        if not ORCH_PATH.exists():
            print("orchestrator.py missing. Tap RUN Automatic Setup in app first.")
            return 1
        log_file = open(BASE_DIR / "bridge.log", "ab")
        proc = subprocess.Popen(
            [sys.executable, str(ORCH_PATH)],
            stdout=log_file,
            stderr=subprocess.STDOUT,
            stdin=subprocess.DEVNULL,
            start_new_session=True,
        )
        print(f"Started Mr YouTube Auto bridge (PID {proc.pid}) at {BRIDGE_URL}")
        return 0
    return cmd_status(args)


def cmd_run(args: argparse.Namespace) -> int:
    try:
        res = bridge_post("/research", {"query": f"{args.niche} youtube shorts viral", "max_results": 5})
        trending = res.get("trending", [])
        print(f"Trending found: {len(trending)}")
        script_res = bridge_post("/script", {
            "trending": trending,
            "content_niche": args.niche,
            "visual_style": args.style,
            "language": args.lang,
            "custom_instructions": args.prompt or "",
        })
        print(json.dumps(script_res.get("script", {}), indent=2, ensure_ascii=False))
        return 0
    except Exception as exc:
        print("CLI run failed:", exc)
        return 1


def main() -> int:
    parser = argparse.ArgumentParser(prog="mryt-cli", description="Mr YouTube Auto Default CLI")
    sub = parser.add_subparsers(dest="cmd")
    sub.add_parser("status", help="Show bridge & model readiness")
    sub.add_parser("doctor", help="Auto-repair locks, CMake caches, and permissions")
    b = sub.add_parser("bridge", help="Control local 127.0.0.1:8787 bridge")
    b.add_argument("action", choices=["start", "stop", "restart", "status"])
    r = sub.add_parser("run", help="Test AI research + Qwen script from terminal")
    r.add_argument("--niche", default="AI & Future Tech")
    r.add_argument("--style", default="Cinematic Realistic")
    r.add_argument("--lang", default="ENGLISH", choices=["ENGLISH", "HINDI", "BILINGUAL"])
    r.add_argument("--prompt", default="")
    args = parser.parse_args()
    if args.cmd == "status":
        return cmd_status(args)
    if args.cmd == "doctor":
        return cmd_doctor(args)
    if args.cmd == "bridge":
        return cmd_bridge(args)
    if args.cmd == "run":
        return cmd_run(args)
    parser.print_help()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
EOF_CLI
chmod +x "$BIN_DIR/mryt-cli"
if [ -d "$PREFIX_DIR/bin" ]; then
  ln -sf "$BIN_DIR/mryt-cli" "$PREFIX_DIR/bin/mryt-cli" || true
fi

CURRENT_STEP=3
CURRENT_STEP_LABEL="Installing Python tools"
write_status "RUNNING" "Installing yt-dlp, Pillow, requests, higgsfield-client"
echo "[3/7] Installing yt-dlp, Pillow, requests, optional higgsfield-client & piper-tts..."
pip install --upgrade pip || true
pip install -U yt-dlp pillow requests || true
pip install -U higgsfield-client || true
pip install piper-tts || echo "NOTE: piper-tts pip wheel unavailable on Android Bionic; app uses ElevenLabs API or Android Neural TTS sync seamlessly."

CURRENT_STEP=4
CURRENT_STEP_LABEL="Building llama.cpp"
write_status "RUNNING" "Compiling llama-cli for ARM64 CPU"
echo "[4/7] Building llama.cpp (ARM64 CPU optimized)..."
if [ ! -x "$BIN_DIR/llama.cpp/build/bin/llama-cli" ] && [ ! -x "$BIN_DIR/llama.cpp/build/bin/main" ]; then
  if [ ! -d "$BIN_DIR/llama.cpp" ]; then
    git clone --depth 1 https://github.com/ggerganov/llama.cpp "$BIN_DIR/llama.cpp"
  fi
  cmake -B "$BIN_DIR/llama.cpp/build" "$BIN_DIR/llama.cpp" -DCMAKE_BUILD_TYPE=Release
  cmake --build "$BIN_DIR/llama.cpp/build" --target llama-cli -j"$(nproc)" || \
    cmake --build "$BIN_DIR/llama.cpp/build" --target main -j"$(nproc)"
else
  echo " [OK] llama-cli already compiled — skipping."
fi

CURRENT_STEP=5
CURRENT_STEP_LABEL="Building whisper.cpp"
write_status "RUNNING" "Compiling whisper-cli"
echo "[5/7] Building whisper.cpp..."
if [ ! -x "$BIN_DIR/whisper.cpp/build/bin/whisper-cli" ] && [ ! -x "$BIN_DIR/whisper.cpp/build/bin/main" ]; then
  if [ ! -d "$BIN_DIR/whisper.cpp" ]; then
    git clone --depth 1 https://github.com/ggerganov/whisper.cpp "$BIN_DIR/whisper.cpp"
  fi
  cmake -B "$BIN_DIR/whisper.cpp/build" "$BIN_DIR/whisper.cpp" -DCMAKE_BUILD_TYPE=Release
  cmake --build "$BIN_DIR/whisper.cpp/build" --target whisper-cli -j"$(nproc)" || \
    cmake --build "$BIN_DIR/whisper.cpp/build" --target main -j"$(nproc)"
else
  echo " [OK] whisper-cli already compiled — skipping."
fi

CURRENT_STEP=6
CURRENT_STEP_LABEL="Building stable-diffusion.cpp"
write_status "RUNNING" "Configuring & compiling sd-cli binary"
echo "[6/7] Building stable-diffusion.cpp..."
if [ ! -x "$BIN_DIR/stable-diffusion.cpp/build/bin/sd-cli" ] && [ ! -x "$BIN_DIR/stable-diffusion.cpp/build/bin/sd" ]; then
  if [ ! -d "$BIN_DIR/stable-diffusion.cpp" ]; then
    git clone --recursive --depth 1 https://github.com/leejet/stable-diffusion.cpp "$BIN_DIR/stable-diffusion.cpp"
  else
    git -C "$BIN_DIR/stable-diffusion.cpp" submodule update --init --recursive || true
  fi
  if pkg-config --exists libwebp 2>/dev/null || [ -f "$PREFIX_DIR/include/webp/encode.h" ]; then
    WEBP_CMAKE_ARGS=(-DSD_WEBP=ON -DSD_USE_SYSTEM_WEBP=ON)
    EXPECTED_FLAG='SD_USE_SYSTEM_WEBP:BOOL=ON'
  else
    WEBP_CMAKE_ARGS=(-DSD_WEBP=OFF)
    EXPECTED_FLAG='SD_WEBP:BOOL=OFF'
  fi
  if [ -d "$BIN_DIR/stable-diffusion.cpp/build" ] && ! grep -q "$EXPECTED_FLAG" "$BIN_DIR/stable-diffusion.cpp/build/CMakeCache.txt" 2>/dev/null; then
    echo " -> Cleaning stale CMake cache so ${WEBP_CMAKE_ARGS[*]} applies cleanly..."
    rm -rf "$BIN_DIR/stable-diffusion.cpp/build"
  fi
  cmake -B "$BIN_DIR/stable-diffusion.cpp/build" "$BIN_DIR/stable-diffusion.cpp" \
    -DCMAKE_BUILD_TYPE=Release \
    "${WEBP_CMAKE_ARGS[@]}"
  if ! cmake --build "$BIN_DIR/stable-diffusion.cpp/build" --target sd-cli -j"$(nproc)"; then
    cmake --build "$BIN_DIR/stable-diffusion.cpp/build" --target sd -j"$(nproc)" || \
      cmake --build "$BIN_DIR/stable-diffusion.cpp/build" -j"$(nproc)"
  fi
  if [ -x "$BIN_DIR/stable-diffusion.cpp/build/bin/sd-cli" ] && [ ! -e "$BIN_DIR/stable-diffusion.cpp/build/bin/sd" ]; then
    ln -sf sd-cli "$BIN_DIR/stable-diffusion.cpp/build/bin/sd" || true
  fi
else
  echo " [OK] sd-cli already compiled — skipping."
fi

CURRENT_STEP=7
CURRENT_STEP_LABEL="Downloading AI models"
write_status "RUNNING" "Downloading quantized GGUF & ONNX models"
echo "[7/7] Downloading open-source quantized models (with resume support)..."

download_model() {
  local dest="$1"
  local url="$2"
  local label="$3"
  if [ -f "$dest" ] && [ -s "$dest" ]; then
    echo " [OK] Already present: $label"
  else
    echo " -> Downloading $label"
    curl -L --fail --connect-timeout 20 --retry 3 -C - -o "${dest}.part" "$url"
    mv "${dest}.part" "$dest"
    echo " [OK] Saved $dest ($(du -h "$dest" | awk '{print $1}'))"
  fi
}

download_model \
  "$MODELS_DIR/qwen2.5-3b-instruct-q4_k_m.gguf" \
  "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf" \
  "Qwen 2.5 3B Instruct Q4_K_M (~1.93 GB)"

download_model \
  "$MODELS_DIR/ggml-tiny.bin" \
  "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin" \
  "Whisper.cpp ggml-tiny.bin (~75 MB)"

download_model \
  "$MODELS_DIR/en_US-lessac-medium.onnx" \
  "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx" \
  "Piper TTS English Lessac Medium ONNX (~63 MB)"

download_model \
  "$MODELS_DIR/en_US-lessac-medium.onnx.json" \
  "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx.json" \
  "Piper TTS English Config JSON"

download_model \
  "$MODELS_DIR/hi_IN-rohan-medium.onnx" \
  "https://huggingface.co/rhasspy/piper-voices/resolve/main/hi/hi_IN/rohan/medium/hi_IN-rohan-medium.onnx" \
  "Piper TTS Hindi Rohan Medium ONNX (~63 MB)" || echo "NOTE: Optional Hindi voice skipped (retry later if needed)."

download_model \
  "$MODELS_DIR/hi_IN-rohan-medium.onnx.json" \
  "https://huggingface.co/rhasspy/piper-voices/resolve/main/hi/hi_IN/rohan/medium/hi_IN-rohan-medium.onnx.json" \
  "Piper TTS Hindi Config JSON" || true

download_model \
  "$MODELS_DIR/v1-5-pruned-emaonly-q4_0.gguf" \
  "https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF/resolve/main/stable-diffusion-v1-5-pruned-emaonly-Q4_0.gguf" \
  "Stable Diffusion 1.5 Quantized Q4_0 (~1.65 GB)"

echo ""
echo "Default CLI installed: mryt-cli (try: mryt-cli status | mryt-cli doctor)"
echo "Optional: Place your royalty-free looping background track at:"
echo "  $BGM_DIR/ambient_bgm.mp3"
echo "=================================================="

write_status "DONE" "All 7 setup steps completed"
if [ "$START_BRIDGE" = "1" ] && [ -f "$BASE_DIR/orchestrator.py" ]; then
  echo "Starting Mr YouTube Auto local bridge on 127.0.0.1:8787..."
  if [ -f "$BASE_DIR/bridge.pid" ]; then
    OLD_PID="$(cat "$BASE_DIR/bridge.pid" 2>/dev/null || true)"
    if [ -n "$OLD_PID" ] && [ "$OLD_PID" != "$$" ]; then
      kill "$OLD_PID" 2>/dev/null || true
      sleep 0.4
    fi
  fi
  rm -f "$LOCK_PID_FILE"
  exec python3 "$BASE_DIR/orchestrator.py"
else
  echo "Setup complete! Start the RAM-safe local bridge with:"
  echo "  mryt-cli bridge start"
fi
