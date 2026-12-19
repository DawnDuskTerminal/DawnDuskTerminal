RAGDOLL_TOOLS="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
RAGDOLL_ROOT="$(cd "$RAGDOLL_TOOLS/../.." && pwd)"
export RAGDOLL_ROOT
export RAGDOLL_OUT="${RAGDOLL_OUT:-$RAGDOLL_ROOT/tmp/ragdoll}"
mkdir -p "$RAGDOLL_OUT"
export TMPDIR="$RAGDOLL_OUT"
export UV_CACHE_DIR="$RAGDOLL_OUT/uv-cache"
run(){ uv run --offline --no-project "$@"; }
