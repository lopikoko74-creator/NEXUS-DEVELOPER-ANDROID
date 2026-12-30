# NEXUS DEVELOPER — model selection gate

**Status: candidate evaluation. No final base model is selected. No NEXUS GGUF is approved for download.**

The previous default candidate, Qwen2.5-Coder-1.5B-Instruct, is retained as a coding-specialist baseline, not treated as the final answer.

## Candidates

| Candidate | Strength to test | Risk / limitation |
|---|---|---|
| Qwen/Qwen3.5-2B | Newer reasoning, multilingual behavior, agent/tool-use capability; Apache-2.0 | Hybrid architecture and GGUF runtime compatibility must be validated on the exact llama.cpp revision; published general benchmarks do not prove coding superiority |
| Qwen/Qwen2.5-Coder-1.5B-Instruct | Code-specialized, Apache-2.0, 32K context; established GGUF path | Older and smaller; may be weaker at planning and autonomous multi-step work |
| Qwen/Qwen3-1.7B | Compact multilingual reasoning and coding baseline; Apache-2.0 | Not code-specialized; evaluate instruction adherence and code correctness |

Official model cards:
- https://huggingface.co/Qwen/Qwen3.5-2B
- https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct
- https://huggingface.co/Qwen/Qwen3-1.7B

## Selection rules

Do not select a model by parameter count, marketing claims, or one benchmark. Evaluate all viable candidates on the same fixed prompts and runtime settings. Record:
- compile/test pass rate for generated code;
- bug-fix correctness;
- Russian instruction adherence;
- multi-step planning and tool-call JSON validity;
- hallucinated API / file / command rate;
- context retention across multi-turn tasks;
- latency, peak RAM, and thermal behavior on the target Android devices;
- repeatability across at least three runs for stochastic tasks.

Use a weighted score: code correctness 30%, debugging 20%, agent/tool discipline 15%, Russian/instruction adherence 15%, planning 10%, mobile speed and memory 10%. Publish raw outputs as well as scores. A model that fails the mobile memory budget is not a candidate regardless of benchmark score.

## Fine-tuning policy

Only fine-tune after a base model passes the first comparison. Build a curated dataset from original NEXUS tasks, human-reviewed solutions, bug-fix pairs, Kotlin/Android tasks, Python, shell, Git, Gradle and CI failures. Keep train/validation/test splits separate and remove near-duplicates. Never train on secrets, private repositories, or unlicensed source code.

Use LoRA/QLoRA only on suitable accelerator hardware. GitHub Actions is for reproducible conversion, validation and artifact packaging, not assumed to be a free GPU training service.

## Release gate

A final GGUF can be published only after:
1. exact base model and license are recorded;
2. fine-tuning status is honestly declared;
3. conversion and quantization complete;
4. GGUF loads and generates tokens with the intended chat template;
5. automated evaluation results are attached;
6. Android ARM64 smoke test and target-device memory/latency test pass;
7. SHA-256 and provenance manifest are generated.

Until then, do not call any file the final NEXUS model.
