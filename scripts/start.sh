#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
docker info >/dev/null
[ -f .env ] || cp .env.example .env
export COMPOSE_PARALLEL_LIMIT="${COMPOSE_PARALLEL_LIMIT:-2}"
args=()
export AI_ENABLED=false
for arg in "$@"; do
  case "$arg" in
    --ai) args+=(--profile ai); export AI_ENABLED=true;;
    --monitoring) args+=(--profile monitoring);;
    *) echo "Use --ai or --monitoring"; exit 2;;
  esac
done
if [[ "$AI_ENABLED" == true ]]; then
  docker compose --profile ai up -d ollama
  model="$(sed -n 's/^OLLAMA_MODEL=//p' .env | head -n1)"
  pulled=false
  for attempt in 1 2 3; do
    if docker compose --profile ai exec -T ollama ollama pull "${model:-qwen2.5:3b}"; then pulled=true; break; fi
    sleep 5
  done
  [[ "$pulled" == true ]] || { echo "Ollama model pull failed"; exit 1; }
fi
docker compose "${args[@]}" up -d --build
echo "Dashboard: http://localhost:8090 (wait for services to initialize)"
