# NEXUS DEVELOPER ANDROID

Autonomous Android development agent powered by a local GGUF model and GitHub Actions build infrastructure.

## Architecture
- **Local intelligence:** on-device GGUF inference (llama.cpp integration is an upcoming milestone).
- **Remote builds:** GitHub Actions builds, tests, and publishes APK artifacts.
- **Autonomy:** agent planning, tool execution, diagnostics, and iterative repair. Destructive or externally publishing actions require explicit approval.

## Current milestone
Bootstrap Android app and CI build. Model selection is deliberately still open: Qwen3.5-2B, Qwen2.5-Coder-1.5B-Instruct, and Qwen3-1.7B are candidates. We will benchmark coding correctness, debugging, Russian instruction following, tool discipline, and Android memory/latency before choosing and packaging a final GGUF. No final NEXUS model has been produced yet.

See [model selection criteria](model/MODEL_SELECTION.md) and [evaluation rubric](model/evaluation-rubric.md).

## Build
Push to `main` to trigger the Android CI workflow. APK artifacts are attached to successful workflow runs.
