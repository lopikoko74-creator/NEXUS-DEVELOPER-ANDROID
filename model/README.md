# NEXUS DEVELOPER model pipeline

## Selected base

- Upstream: [Qwen/Qwen2.5-Coder-1.5B-Instruct](https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct)
- License: Apache-2.0 (see upstream model card and license before redistribution).
- Parameters: approximately 1.54B.
- Upstream context: 32,768 tokens.
- Target output: GGUF, Q4_K_M.
- Runtime target: llama.cpp on Android ARM64.

This is a reproducible **NEXUS-packaged derivative build**, not a model trained from scratch and not yet a fine-tuned NEXUS model. The first milestone converts the published base weights and quantizes them. NEXUS-specific behavior is initially supplied by the app's system prompt and agent tools. A later LoRA stage requires a curated, licensed training dataset and suitable accelerator hardware.

## Build it

Run the GitHub Actions workflow **Build GGUF model** manually. It downloads the upstream Hugging Face model, converts it to F16 GGUF, quantizes it to Q4_K_M, runs a short llama.cpp smoke test, and uploads the result plus provenance manifest.

The workflow can take a while and consumes several gigabytes of runner storage. It is intentionally separate from the Android APK workflow.

## Local build prerequisites

- Linux x86_64 (recommended), Python 3.10+, CMake, C++ toolchain, Git.
- Several GB of free disk space and enough RAM for conversion.
- Network access to Hugging Face and GitHub.

See `scripts/build_gguf.sh` for the reproducible pipeline.

## Integrity and provenance

The workflow writes `model-manifest.json` with the upstream model ID, license declaration, llama.cpp source revision, output quantization, output size, and SHA-256. Do not call a model release "NEXUS fine-tuned" unless an actual adapter training and merge stage has been run and evaluated.
