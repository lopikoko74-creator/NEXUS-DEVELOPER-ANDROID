# NEXUS evaluation datasets

The benchmark is split to prevent tuning against the final test set:

- `validation.jsonl`: 32 development cases for prompt and adapter iteration.
- `held-out.jsonl`: 24 hidden-style release-gate cases. Do not use these examples for fine-tuning or prompt tuning.
- `model/evaluation.jsonl`: legacy starter set retained for history; the validator checks the two canonical split files.

Each JSONL record has a unique `id`, a `category`, a prompt, and observable scoring criteria. These criteria are not model outputs and do not imply that a candidate has passed.

## Run

```bash
python3 scripts/validate_eval_dataset.py
```

The current validator checks dataset integrity and coverage only. It does not claim to score model quality. Model responses must later be collected with runtime metadata and scored against the rubric, with code tasks executed in a sandbox where practical.
