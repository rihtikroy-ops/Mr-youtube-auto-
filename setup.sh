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

REQUIRED_GB=7

echo "=================================================="
echo "  Mr YouTube Auto — Local AI Setup Installer"
echo "=================================================="

FREE_KB=$(df -k "$HOME" | tail -1 | awk '{print $4}')
FREE_GB=$((FREE_KB / 1024 / 1024))
echo "[1/7] Available storage: ${FREE_GB} GB (Recommended: >= ${REQUIRED_GB} GB)"
if [ "$FREE_GB" -lt "$REQUIRED_GB" ]; then
  echo "ERROR: Not enough free space. Need at least ${REQUIRED_GB} GB free."
  exit 1
fi

mkdir -p "$MODELS_DIR" "$OUTPUT_DIR" "$BGM_DIR" "$BIN_DIR"

echo "[2/7] Installing Termux dependencies (python, ffmpeg, git, cmake, clang)..."
pkg update -y && pkg upgrade -y
pkg install -y python ffmpeg git cmake clang make curl wget libopenblas pkg-config termux-api

echo "[3/7] Installing yt-dlp, Pillow, requests, and piper-tts..."
pip install --upgrade pip
pip install yt-dlp pillow requests || true
pip install piper-tts || echo "NOTE: Install piper binary release if pip wheel unavailable on your CPU arch."

echo "[4/7] Building llama.cpp (ARM64 CPU optimized)..."
if [ ! -d "$BIN_DIR/llama.cpp" ]; then
  git clone --depth 1 https://github.com/ggerganov/llama.cpp "$BIN_DIR/llama.cpp"
fi
cmake -B "$BIN_DIR/llama.cpp/build" "$BIN_DIR/llama.cpp" -DCMAKE_BUILD_TYPE=Release
cmake --build "$BIN_DIR/llama.cpp/build" --target llama-cli -j"$(nproc)"

echo "[5/7] Building whisper.cpp..."
if [ ! -d "$BIN_DIR/whisper.cpp" ]; then
  git clone --depth 1 https://github.com/ggerganov/whisper.cpp "$BIN_DIR/whisper.cpp"
fi
cmake -B "$BIN_DIR/whisper.cpp/build" "$BIN_DIR/whisper.cpp" -DCMAKE_BUILD_TYPE=Release
cmake --build "$BIN_DIR/whisper.cpp/build" --target whisper-cli -j"$(nproc)"

echo "[6/7] Building stable-diffusion.cpp..."
if [ ! -d "$BIN_DIR/stable-diffusion.cpp" ]; then
  git clone --recursive --depth 1 https://github.com/leejet/stable-diffusion.cpp "$BIN_DIR/stable-diffusion.cpp"
fi
cmake -B "$BIN_DIR/stable-diffusion.cpp/build" "$BIN_DIR/stable-diffusion.cpp" -DCMAKE_BUILD_TYPE=Release
cmake --build "$BIN_DIR/stable-diffusion.cpp/build" --target sd -j"$(nproc)"

echo "[7/7] Downloading open-source quantized models..."

QWEN_FILE="$MODELS_DIR/qwen2.5-3b-instruct-q4_k_m.gguf"
if [ ! -f "$QWEN_FILE" ]; then
  echo " -> Qwen 2.5 3B Instruct Q4_K_M (~1.93 GB)"
  curl -L -C - -o "$QWEN_FILE" \
    "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf"
fi

WHISPER_FILE="$MODELS_DIR/ggml-tiny.bin"
if [ ! -f "$WHISPER_FILE" ]; then
  echo " -> Whisper.cpp ggml-tiny.bin (~75 MB)"
  curl -L -C - -o "$WHISPER_FILE" \
    "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin"
fi

PIPER_ONNX="$MODELS_DIR/en_US-lessac-medium.onnx"
PIPER_JSON="$MODELS_DIR/en_US-lessac-medium.onnx.json"
if [ ! -f "$PIPER_ONNX" ]; then
  echo " -> Piper TTS voice model (~63 MB)"
  curl -L -C - -o "$PIPER_ONNX" \
    "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx"
  curl -L -C - -o "$PIPER_JSON" \
    "https://huggingface.co/rhasspy/piper-voices/resolve/main/en/en_US/lessac/medium/en_US-lessac-medium.onnx.json"
fi

SD_FILE="$MODELS_DIR/v1-5-pruned-emaonly-q4_0.gguf"
if [ ! -f "$SD_FILE" ]; then
  echo " -> Download quantized SD 1.5 GGUF into:"
  echo "    $SD_FILE"
  echo "    (from https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF)"
fi

echo ""
echo "Optional: Place your royalty-free looping background track at:"
echo "  $BGM_DIR/ambient_bgm.mp3"
echo ""
echo "Setup complete! Start the RAM-safe local bridge with:"
echo "  python $BASE_DIR/orchestrator.py"
echo "=================================================="
