# NEXUS DEVELOPER ANDROID — Architecture

## Product decisions
- Intelligence executes locally on the Android device.
- GitHub Actions performs reproducible Android builds and tests.
- The agent can plan and execute approved tool classes autonomously.
- Model weights are not downloaded or bundled until candidate benchmarks and Android runtime tests pass.

## Components
1. **NEXUS CORE** — agent loop, task state, orchestration.
2. **PLANNER** — decomposes requests into verifiable steps.
3. **LOCAL LLM** — GGUF model runtime via llama.cpp; not connected yet.
4. **CODER** — workspace-aware code generation and edits; not connected yet.
5. **TOOLS** — bounded file, Git, and project operations through a registry.
6. **GITHUB** — repository, commit, workflow, artifact integration.
7. **BUILDER** — dispatches CI and tracks build results.
8. **TESTER** — evaluates test and compiler output.
9. **MEMORY** — persistent project context and checkpoints.
10. **GUARD** — permissions, secrets isolation, and approval gates.

## Agent execution contract
- A plan is data, not permission to execute.
- Every executable action must have a registered tool implementation.
- Tools execute in plan order and return an explicit success or failure result.
- A missing tool is a failure, never a simulated success.
- A tool exception is converted into a failed step with diagnostic text.
- The first action requiring approval blocks that action and every later action in the plan.
- Approval is explicit and scoped to the current execution call. It is not stored as a permanent permission.
- Deleting files, changing permissions or secrets, deleting repositories, publishing releases, and installing dependencies require approval.
- Read-only inspection and test execution do not require approval.

## Current implementation boundary
The task model, plan model, action policy, tool registry, executor contract, and run-state machine are implemented and unit-tested. No concrete filesystem, GitHub, shell, or model tools are registered yet. The Android UI currently creates a task draft only. It must not imply that code has been changed or a build has been started.

## Android constraints
Long-running tasks must use durable checkpoints and Android foreground execution where appropriate. Model size and context must be selected for device RAM. The phone UI is a control plane; GitHub Actions is the build worker.
