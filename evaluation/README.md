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

The validator checks dataset integrity and coverage only. The score aggregator accepts human-reviewed 0/1/2 marks and reports category totals; it does not judge model answers itself. Collect raw model responses with model/runtime settings, score every case against the rubric, and execute code tasks in a sandbox where practical. Example score row: `{"id":"hold_001","score":2,"notes":"Root cause and minimal fix are correct"}`. Run `python3 scripts/score_eval_results.py --dataset held-out --scores scores.jsonl` only after every case has been scored.
