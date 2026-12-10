#!/usr/bin/env bash
set -euo pipefail

workflow="${CI_WORKFLOW:-ci.yml}"
branch="${1:-main}"

if ! command -v gh >/dev/null 2>&1; then
  echo "需要 gh CLI：https://cli.github.com/" >&2
  exit 2
fi

run_id="$(gh run list --workflow "$workflow" --branch "$branch" --limit 1 \
  --json databaseId --jq '.[0].databaseId // empty')"

if [ -z "$run_id" ]; then
  echo "没有找到 $branch 上的 $workflow 运行记录" >&2
  exit 2
fi

echo "等待 CI run $run_id ..."
if gh run watch "$run_id" --exit-status; then
  echo "CI 通过"
  exit 0
fi

echo "CI 失败，失败日志如下（交给 agent 修复）："
gh run view "$run_id" --log-failed
exit 1
