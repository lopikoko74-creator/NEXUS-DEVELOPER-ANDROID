# NEXUS DEVELOPER ANDROID

Autonomous Android development agent powered by a local GGUF model and GitHub Actions build infrastructure.

## Architecture
- **Local intelligence:** on-device GGUF inference through a planned llama.cpp integration.
- **Remote builds:** GitHub Actions builds and tests Android projects.
- **Autonomy:** structured task and plan models, a registered-tool executor, explicit approval gates, and a validated run-state machine.
- **Honesty:** unavailable tools and failed operations are reported as failures; the app does not claim that a draft has been executed.

## Current implementation
Implemented:
- Android Compose application shell.
- GitHub Actions Android build and unit-test workflow.
- Task validation and structured agent plans.
- Tool registry and sequential executor contract.
- Per-run approval gates for destructive, permission, secret, dependency-installation, repository-deletion, and release-publishing actions.
- Agent run-state lifecycle with invalid-transition protection.
- Validation and human-scoring scripts for model evaluation datasets.

Not yet implemented:
- Concrete Android filesystem / Git / GitHub tool adapters.
- Local GGUF inference runtime and model weights.
- Durable task history and background execution.
- End-to-end autonomous edit, build, diagnose, and repair loop.

## Model selection
Model choice remains open: Qwen3.5-2B, Qwen2.5-Coder-1.5B-Instruct, and Qwen3-1.7B are candidates. We will benchmark coding correctness, debugging, Russian instruction following, tool discipline, and Android memory/latency before choosing and packaging a final GGUF. No final NEXUS model has been produced yet.

See [model selection criteria](model/MODEL_SELECTION.md), [evaluation rubric](model/evaluation-rubric.md), and [agent architecture](docs/ARCHITECTURE.md).

## Build
Push to `main` to trigger Android CI. The workflow runs unit tests, builds the debug APK, and uploads the APK artifact.
