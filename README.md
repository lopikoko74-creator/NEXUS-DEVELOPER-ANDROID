# NEXUS DEVELOPER ANDROID

Autonomous Android development agent powered by a local GGUF model and GitHub Actions build infrastructure.

## Architecture
- **Local intelligence:** on-device GGUF inference (llama.cpp integration is an upcoming milestone).
- **Remote builds:** GitHub Actions builds, tests, and publishes APK artifacts.
- **Autonomy:** agent planning, tool execution, diagnostics, and iterative repair. Destructive or externally publishing actions require explicit approval.

## Current milestone
Bootstrap Android app and CI build. The local model runtime and agent tool loop will be integrated in subsequent milestones.

## Build
Push to `main` to trigger the Android CI workflow. APK artifacts are attached to successful workflow runs.
