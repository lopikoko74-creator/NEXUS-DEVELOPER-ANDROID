# Local GGUF runtime

## Native engine
- llama.cpp is pinned to upstream release tag `v1.2.0`.
- CMake FetchContent downloads the pinned source during Android CI builds.
- The APK currently targets `arm64-v8a`; both the POCO F6 test phone and HONOR Pad X8b target are ARM64 devices.
- Android NDK build is CPU-first: `GGML_NATIVE=OFF`, OpenMP and llamafile disabled, GPU offload set to zero.
- JNI exposes load, generate, and unload operations. Kotlin callers must dispatch them to an IO/background dispatcher.

## Model lifecycle
1. The user selects a local `.gguf` file with Android's document picker.
2. The app copies it into private storage using a temporary file and atomic rename.
3. The runtime validates the path and extension, then asks llama.cpp to load it.
4. Prompts are tokenized, evaluated, sampled greedily, and decoded locally.
5. The user can unload the model to release native memory.

## Current limitations
- No GGUF weights are bundled or downloaded automatically.
- The model is CPU-only at this stage; GPU/Vulkan backends are not enabled.
- Generation is currently a blocking native call that the UI must run on a background dispatcher; token streaming and cancellation are future work.
- The initial prompt template is plain text. Model-specific chat templates and tool-call parsing are not yet wired.
- Context defaults to 2048 and generation defaults to 256 tokens to keep mobile memory use bounded.
- The native runtime is not yet validated on physical devices. CI compilation is the first gate; on-device load, latency, thermal, and memory tests are still required.
