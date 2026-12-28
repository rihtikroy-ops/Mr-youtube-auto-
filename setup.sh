#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

# ==============================================================================
# Mr YouTube Auto — Zero-Paid-API On-Device YouTube Shorts Installer (Termux)
# Works for ANY user-configured channel niche. Runs strictly sequentially
# so only one AI model is loaded in mobile RAM at a time.
# ==============================================================================

BASE_DIR="$HOME/mr_youtube_auto"
MODELS_DIR="$BASE_DIR/models"
OUTPUT_DIR="$BASE_DIR/output"
ASSETS_DIR="$BASE_DIR/assets"
BGM_DIR="$ASSETS_DIR/bgm"
BIN_DIR="$BASE_DIR/bin"
LOCK_PID_FILE="$BASE_DIR/setup.pid"
STATUS_JSON="$BASE_DIR/setup_status.json"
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
    echo "If it is stuck, press Ctrl+C there and run: rm -f \"$LOCK_PID_FILE\""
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
write_status "RUNNING" "Installing python, ffmpeg, git, cmake, clang"
echo "[2/7] Installing Termux dependencies (python, ffmpeg, git, cmake, clang)..."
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

# Single update pass + targeted install (skips slow 75-package unrelated pkg upgrade stalls)
if ! apt-get update -y -o Acquire::Retries=3 -o DPkg::Lock::Timeout=60; then
  echo " -> Mirror check fallback via pkg update..."
  pkg update -y
fi
apt-get install -y \
  -o Dpkg::Options::="--force-confnew" \
  -o DPkg::Lock::Timeout=60 \
  python ffmpeg git cmake clang make curl wget libopenblas libwebp pkg-config termux-api

CURRENT_STEP=3
CURRENT_STEP_LABEL="Installing Python tools"
write_status "RUNNING" "Installing yt-dlp, Pillow, requests, piper-tts"
echo "[3/7] Installing yt-dlp, Pillow, requests, and piper-tts..."
pip install --upgrade pip || true
pip install -U yt-dlp pillow requests || true
pip install piper-tts || echo "NOTE: Install piper binary release if pip wheel unavailable on your CPU arch."

CURRENT_STEP=4
CURRENT_STEP_LABEL="Building llama.cpp"
write_status "RUNNING" "Compiling llama-cli for ARM64 CPU"
echo "[4/7] Building llama.cpp (ARM64 CPU optimized)..."
if [ ! -x "$BIN_DIR/llama.cpp/build/bin/llama-cli" ]; then
  if [ ! -d "$BIN_DIR/llama.cpp" ]; then
    git clone --depth 1 https://github.com/ggerganov/llama.cpp "$BIN_DIR/llama.cpp"
  fi
  cmake -B "$BIN_DIR/llama.cpp/build" "$BIN_DIR/llama.cpp" -DCMAKE_BUILD_TYPE=Release
  cmake --build "$BIN_DIR/llama.cpp/build" --target llama-cli -j"$(nproc)"
else
  echo " [OK] llama-cli already compiled — skipping."
fi

CURRENT_STEP=5
CURRENT_STEP_LABEL="Building whisper.cpp"
write_status "RUNNING" "Compiling whisper-cli"
echo "[5/7] Building whisper.cpp..."
if [ ! -x "$BIN_DIR/whisper.cpp/build/bin/whisper-cli" ]; then
  if [ ! -d "$BIN_DIR/whisper.cpp" ]; then
    git clone --depth 1 https://github.com/ggerganov/whisper.cpp "$BIN_DIR/whisper.cpp"
  fi
  cmake -B "$BIN_DIR/whisper.cpp/build" "$BIN_DIR/whisper.cpp" -DCMAKE_BUILD_TYPE=Release
  cmake --build "$BIN_DIR/whisper.cpp/build" --target whisper-cli -j"$(nproc)"
else
  echo " [OK] whisper-cli already compiled — skipping."
fi

CURRENT_STEP=6
CURRENT_STEP_LABEL="Building stable-diffusion.cpp"
write_status "RUNNING" "Compiling sd binary (system libwebp)"
echo "[6/7] Building stable-diffusion.cpp..."
if [ ! -x "$BIN_DIR/stable-diffusion.cpp/build/bin/sd" ]; then
  if [ ! -d "$BIN_DIR/stable-diffusion.cpp" ]; then
    git clone --recursive --depth 1 https://github.com/leejet/stable-diffusion.cpp "$BIN_DIR/stable-diffusion.cpp"
  fi
  if [ -d "$BIN_DIR/stable-diffusion.cpp/build" ] && ! grep -q 'SD_USE_SYSTEM_WEBP:BOOL=ON' "$BIN_DIR/stable-diffusion.cpp/build/CMakeCache.txt" 2>/dev/null; then
    echo " -> Cleaning stale CMake cache so system libwebp is enabled..."
    rm -rf "$BIN_DIR/stable-diffusion.cpp/build"
  fi
  cmake -B "$BIN_DIR/stable-diffusion.cpp/build" "$BIN_DIR/stable-diffusion.cpp" \
    -DCMAKE_BUILD_TYPE=Release \
    -DSD_USE_SYSTEM_WEBP=ON
  cmake --build "$BIN_DIR/stable-diffusion.cpp/build" --target sd -j"$(nproc)"
else
  echo " [OK] sd already compiled — skipping."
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
    curl -L --fail --retry 3 -C - -o "${dest}.part" "$url"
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
  echo "  python3 $BASE_DIR/orchestrator.py"
fi
