# Local GGUF runtime

## Native engine
- llama.cpp is pinned to upstream release tag `v1.2.0`.
- CMake FetchContent downloads the pinned source during Android CI builds.
- The APK currently targets `arm64-v8a`; both the POCO F6 test phone and HONOR Pad X8b target are ARM64 devices.
- Android NDK build is CPU-first: `GGML_NATIVE=OFF`, OpenMP and llamafile disabled, GPU offload set to zero.
- JNI exposes load, generate, and unload operations. Kotlin callers must dispatch them to an IO/background dispatcher.
- The model's embedded chat template is used when llama.cpp recognizes it; unsupported templates fall back to a basic role-labelled prompt.
- The NEXUS system prompt is packaged in Android assets and passed separately from the user's message.

## Model lifecycle
1. The user selects a local `.gguf` file with Android's document picker.
2. The app copies it into private storage using a temporary file and atomic rename.
3. The runtime validates the path and extension, then asks llama.cpp to load it.
4. Prompts are formatted with the model's chat template when available, tokenized, evaluated, sampled greedily, and decoded locally.
5. The user can unload the model to release native memory.

## Current limitations
- No GGUF weights are bundled or downloaded automatically.
- The model is CPU-only at this stage; GPU/Vulkan backends are not enabled.
- Generation is currently a blocking native call that the UI must run on a background dispatcher; token streaming and cancellation are future work.
- Conversation history and structured tool-call parsing are not yet wired.
- Context defaults to 2048 and generation defaults to 256 tokens to keep mobile memory use bounded.
- The native runtime has passed an Android CI native build, but has not yet been validated on physical devices. On-device load, latency, thermal, and memory tests are still required.


## Device-aware inference profile
The app reads total physical RAM through Android ActivityManager before loading a model:
- Below 6 GiB: 1024-token context and at most two CPU threads.
- At or above 6 GiB: 2048-token context and at most four CPU threads.
- CPU thread count is always clamped to 1..4.
This is a conservative starting profile, not a guarantee that every GGUF fits. Actual peak RSS, load time, generation speed, and thermal behavior must still be measured on each target device.
