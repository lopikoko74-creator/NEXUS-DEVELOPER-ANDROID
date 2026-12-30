#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
WORK="${ROOT}/.model-work"
OUT="${ROOT}/dist"
MODEL_ID="Qwen/Qwen2.5-Coder-1.5B-Instruct"
LLAMA_REPO="https://github.com/ggml-org/llama.cpp.git"
QUANT="Q4_K_M"

mkdir -p "$WORK" "$OUT"
command -v python3 >/dev/null || { echo "python3 is required" >&2; exit 1; }
command -v cmake >/dev/null || { echo "cmake is required" >&2; exit 1; }
command -v git >/dev/null || { echo "git is required" >&2; exit 1; }

if [[ ! -d "$WORK/llama.cpp/.git" ]]; then
  git clone --depth 1 "$LLAMA_REPO" "$WORK/llama.cpp"
else
  git -C "$WORK/llama.cpp" pull --ff-only
fi

LLAMA_SHA="$(git -C "$WORK/llama.cpp" rev-parse HEAD)"
python3 -m venv "$WORK/venv"
# shellcheck disable=SC1091
source "$WORK/venv/bin/activate"
python -m pip install --upgrade pip
python -m pip install huggingface_hub
python -m pip install -r "$WORK/llama.cpp/requirements.txt"

python - <<'PY'
from huggingface_hub import snapshot_download
snapshot_download(
    repo_id="Qwen/Qwen2.5-Coder-1.5B-Instruct",
    local_dir=".model-work/hf-model",
)
PY

cmake -S "$WORK/llama.cpp" -B "$WORK/llama-build" \
  -DCMAKE_BUILD_TYPE=Release \
  -DGGML_NATIVE=OFF \
  -DLLAMA_BUILD_TESTS=OFF \
  -DLLAMA_BUILD_EXAMPLES=ON
cmake --build "$WORK/llama-build" --config Release --target llama-quantize llama-cli --parallel 2

python "$WORK/llama.cpp/convert_hf_to_gguf.py" \
  "$WORK/hf-model" \
  --outfile "$OUT/nexus-developer-f16.gguf" \
  --outtype f16

"$WORK/llama-build/bin/llama-quantize" \
  "$OUT/nexus-developer-f16.gguf" \
  "$OUT/nexus-developer-Q4_K_M.gguf" \
  "$QUANT"

# Validate that the produced GGUF can actually be loaded and generate tokens.
"$WORK/llama-build/bin/llama-cli" \
  --model "$OUT/nexus-developer-Q4_K_M.gguf" \
  --prompt "Write a Kotlin function that returns the sum of two integers." \
  --n-predict 48 \
  --no-display-prompt

python - <<PY
import hashlib, json, pathlib
model = pathlib.Path("$OUT/nexus-developer-Q4_K_M.gguf")
digest = hashlib.sha256()
with model.open("rb") as f:
    for block in iter(lambda: f.read(1024 * 1024), b""):
        digest.update(block)
manifest = {
    "artifact": model.name,
    "upstream_model": "$MODEL_ID",
    "upstream_license": "Apache-2.0 (verify upstream terms before redistribution)",
    "format": "GGUF",
    "quantization": "$QUANT",
    "llama_cpp_commit": "$LLAMA_SHA",
    "size_bytes": model.stat().st_size,
    "sha256": digest.hexdigest(),
    "fine_tuned": False,
    "note": "Base-model conversion and quantization; not NEXUS LoRA fine-tuning."
}
pathlib.Path("$OUT/model-manifest.json").write_text(
    json.dumps(manifest, indent=2) + "\\n", encoding="utf-8"
)
print(json.dumps(manifest, indent=2))
PY
