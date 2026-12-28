# Mr YouTube Auto — Zero-Paid-API On-Device YouTube Shorts Studio

Automate a daily YouTube Shorts channel **for any niche you choose** — 100% locally on your Android device with zero paid AI APIs, strict RAM-safe sequential model orchestration, and a fluid Liquid Glass Neon interface.

## Supported Niches
Choose any preset or define your own custom blueprint right inside the app before automation starts:
- Science & Space, Tech & AI News, Motivation, History Mysteries, Finance & Money, Fitness & Health, Gaming Lore, Horror Stories, or **Custom**.

## Architecture (Strict Sequential Execution)
1. **Research & Analytics** (`yt-dlp` using your niche query + YouTube Data API v3 free quota + local Room SQLite DB)
2. **Script & SEO Brain** (**Qwen 2.5 3B Instruct Q4_K_M GGUF** via `llama.cpp`) -> Unload RAM
3. **Offline Voiceover** (**Piper TTS ONNX**) -> `.wav` -> Unload RAM
4. **Auto-Captions** (**`whisper.cpp` ggml-tiny**) -> `.srt` -> Unload RAM
5. **Visuals & Thumbnail** (**Quantized Stable Diffusion 1.5** via `stable-diffusion.cpp` + Canvas/Pillow overlay with your brand accent color) -> Unload RAM
6. **Video Render** (**FFmpeg** 1080×1920 30fps Ken Burns + vignette + optional looping royalty-free BGM + burned-in `.srt` subtitles)
7. **Auto-Upload & Schedule** (**YouTube Data API v3 OAuth 2.0** `videos.insert` + `thumbnails.set`, `madeForKids=false`)

## Step 1: Set Up Termux Local AI Bridge
1. Install **Termux** from F-Droid (`https://f-droid.org/packages/com.termux/`).
2. Export `setup.sh` and `orchestrator.py` directly from the **Setup** or **Models** tab inside the app.
3. Run:
   ```bash
   chmod +x setup.sh && ./setup.sh
   python ~/mr_youtube_auto/orchestrator.py
   ```
4. Optional: Place any royalty-free looping music track at:
   `~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3`
5. Set Android Battery Optimization to **Unrestricted** for both **Mr YouTube Auto** and **Termux**.

## Step 2: Connect Free Google Cloud OAuth 2.0 (`client_secret.json`)
Only required for logging into your own YouTube channel (no billing card needed for free YouTube Data API v3 quota):
1. Open [Google Cloud Console](https://console.cloud.google.com/) and create a free project.
2. Go to **APIs & Services → Library**, search **YouTube Data API v3**, and click **Enable**.
3. Configure **OAuth Consent Screen** (External → fill App Name & email → add your Gmail under **Test Users**).
4. Go to **Google Auth Platform → Clients → Create OAuth Client ID**.
   - Application type: **Web application** with Authorised redirect URI `http://localhost:8787/oauth2callback` (leave JavaScript origins empty) — **OR** **Desktop app** (no redirect URI field needed). Do **not** choose **Android**.
5. Download `client_secret.json`.
6. Open **Mr YouTube Auto → Setup Tab → Import JSON**, then tap **Connect YT**.
   - After signing in, your browser redirects to `http://localhost:8787/oauth2callback?code=...&state=...`. Tap **Return to Mr YouTube Auto** (if Termux is running) or copy the full URL and paste it into **Manual OAuth** in Setup.

## Open-Source Stack & Sources
- `ggerganov/llama.cpp` — Qwen 2.5 3B GGUF runner
- `rhasspy/piper` — Offline neural TTS
- `ggerganov/whisper.cpp` — Offline speech-to-SRT
- `leejet/stable-diffusion.cpp` — Quantized local SD 1.5
- `yt-dlp/yt-dlp` — Trending Shorts research for any niche
- `FFmpeg/FFmpeg` — 9:16 video rendering & burn-in captions
- `Termux/termux-app` — Local Linux runtime on Android
