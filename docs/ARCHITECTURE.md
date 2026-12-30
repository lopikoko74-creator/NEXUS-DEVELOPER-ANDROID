# NEXUS DEVELOPER ANDROID — Architecture

## Product decisions
- Intelligence executes locally on the Android device.
- GitHub Actions performs reproducible Android builds and tests.
- The agent can plan and execute approved tool classes autonomously.

## Components
1. **NEXUS CORE** — agent loop, task state, orchestration.
2. **PLANNER** — decomposes requests into verifiable steps.
3. **LOCAL LLM** — GGUF model runtime via llama.cpp.
4. **CODER** — workspace-aware code generation and edits.
5. **TOOLS** — bounded file, Git, and project operations.
6. **GITHUB** — repository, commit, workflow, artifact integration.
7. **BUILDER** — dispatches CI and tracks build results.
8. **TESTER** — evaluates test and compiler output.
9. **MEMORY** — persistent project context and checkpoints.
10. **GUARD** — permissions, secrets isolation, and approval gates.

## Execution policy
Routine workspace edits, analysis, tests, and retryable builds may run autonomously.
Deleting repositories/data, changing credentials or permissions, and publishing releases require explicit approval.

## Android constraints
Long-running tasks must use durable checkpoints and Android foreground execution where appropriate. Model size and context must be selected for device RAM. The phone UI is a control plane; GitHub Actions is the build worker.
