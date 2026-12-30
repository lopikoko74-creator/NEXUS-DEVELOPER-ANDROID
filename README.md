# NEXUS DEVELOPER ANDROID

Autonomous Android development agent powered by a local GGUF model and GitHub Actions build infrastructure.

## Product architecture
- **Local intelligence:** llama.cpp native runtime, built for Android ARM64.
- **Model storage:** user-selected GGUF files are copied to app-private storage.
- **Remote builds:** GitHub Actions builds and tests Android projects.
- **Autonomy:** structured task and plan models, registered-tool executor, explicit approval gates, and a validated run-state machine.
- **Privacy:** prompts and model inference stay on the device; GitHub access will be used only for repository/build operations.
- **Honesty:** unavailable tools and failed operations are reported as failures; the app does not claim that a draft has been executed.

## Implemented
- Android Compose application shell and task history.
- SQLite persistence for agent task runs and local multi-turn chat history.
- Bounded conversation-window builder that keeps recent turns in chronological order.
- GitHub Actions Android build and unit-test workflow.
- GitHub REST client for repository metadata, source-file reads, README preview, and recent Actions runs.
- GitHub token encryption using an AES-GCM key held in Android Keystore.
- Native llama.cpp integration pinned to upstream `v1.2.0`.
- Android NDK/CMake build for `arm64-v8a`.
- JNI model load, local prompt generation, and unload operations.
- Automatic low-memory profile: 1024-token context and at most two CPU threads below 6 GiB RAM; larger devices use 2048 tokens and at most four threads.
- GGUF file picker and private app-storage import.
- Embedded NEXUS system prompt and model-native chat-template formatting when recognized, with a fallback for unsupported templates.
- Structured agent plans, tool registry, sequential executor, and approval gates.
- Run-state lifecycle with invalid-transition protection.
- Validation and human-scoring scripts for model evaluation datasets.

## Not yet implemented
- Token-by-token streaming and generation cancellation.
- Structured tool-call parsing.
- Concrete Android filesystem / Git / GitHub tool adapters.
- Repository editing, commits, and workflow dispatch from the Android agent.
- Durable background agent execution and end-to-end repair loop.
- Final NEXUS model weights and model-specific fine-tuning.

## Model selection
Model choice remains open: Qwen3.5-2B, Qwen2.5-Coder-1.5B-Instruct, and Qwen3-1.7B are candidates. We will benchmark coding correctness, debugging, Russian instruction following, tool discipline, and Android memory/latency before choosing and packaging a final GGUF. No final NEXUS model has been produced yet.

## Build
Push to `main` to trigger Android CI. The workflow runs unit tests, installs Android NDK/CMake, builds the native llama.cpp library and debug APK, and uploads the APK artifact.

## Runtime notes
See [local model runtime](docs/LOCAL_MODEL_RUNTIME.md), [model selection criteria](model/MODEL_SELECTION.md), [evaluation rubric](model/evaluation-rubric.md), and [agent architecture](docs/ARCHITECTURE.md).
