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
- Deleting files, installing dependencies, changing permissions or secrets, deleting repositories, and publishing releases require approval.
- Read-only inspection and test execution do not require approval.

## Task persistence
- Task runs are stored in the app-private SQLite database.
- New runs must begin at revision zero and CREATED state.
- Updates use compare-and-set revision checks, preventing stale UI/workers from overwriting newer run state.
- The history query is bounded; no credentials or model prompts are stored by this layer.
- Schema upgrades must use explicit migrations. The current version refuses an unknown migration rather than deleting task history.

## Current implementation boundary
The task model, plan model, action policy, tool registry, executor contract, run-state machine, and SQLite task-history store are implemented. The Android UI can create and persist task drafts. No concrete filesystem, GitHub, shell, or model tools are registered yet, and task execution is not connected.

## Android constraints
Long-running tasks must use durable checkpoints and Android foreground execution where appropriate. Model size and context must be selected for device RAM. The phone UI is a control plane; GitHub Actions is the build worker.


## Local conversation history
- User and assistant turns are persisted in a dedicated SQLite database in app-private storage.
- The model receives at most the latest eight turns, in chronological order.
- Prompt assembly has a strict 10,000-character budget by default.
- Clearing chat history does not remove task runs or model files.
- Chat history is not synchronized to a cloud service.

## Execution failure behavior
- A failed tool stops subsequent plan steps.
- A missing tool is reported as unavailable and prevents later dependent steps from running.
- Approval gates block the current and all later steps until the user explicitly approves the protected action.


## GitHub connection
- Fine-grained personal access tokens are encrypted with AES-GCM; the AES key is generated and retained by Android Keystore.
- Tokens are sent only in HTTPS Authorization headers and are never placed in URLs or application logs.
- The current client supports repository metadata, bounded source-file reads, and recent GitHub Actions run status.
- Suggested fine-grained token permissions for current read features: Metadata read, Contents read, and Actions read when CI status is requested.
- Local chat history is retained up to 500 messages; older messages are pruned on append.
- The current Android screen can save a token, verify repository access, read a bounded README preview, and display recent workflow runs.
- Remote source writes, commits, workflow dispatch, and release publishing are not yet exposed. They must be added as explicit tools with approval gates where appropriate.
