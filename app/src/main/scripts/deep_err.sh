#!/data/data/com.termux/files/usr/bin/bash
TOKEN=$(cat ~/.gh_token 2>/dev/null | tr -d '\n\r ')
REPO="Garickbox/DeepApk"
RUN_ID="${1:-}"

if [ -z "$RUN_ID" ]; then
  RUN_ID=$(wget -qO- --timeout=30 --tries=1 --header="Authorization: Bearer $TOKEN" \
    "https://api.github.com/repos/$REPO/actions/runs?per_page=5" | python3 -c "
import sys, json
d = json.load(sys.stdin)
for r in d.get('workflow_runs', []):
    print(f\"{r['id']}  #{r['run_number']}  {r['status']}  {r['conclusion']}  {r['head_commit']['message'][:40]}\")
" | tee /dev/stderr | awk '/failure/{print $1; exit}')
fi

[ -z "$RUN_ID" ] && { echo "Нет упавших ранов"; exit 0; }

echo "═══ Jobs для run $RUN_ID ═══"
JOB_ID=$(wget -qO- --timeout=30 --tries=1 --header="Authorization: Bearer $TOKEN" \
  "https://api.github.com/repos/$REPO/actions/runs/$RUN_ID/jobs" | python3 -c "
import sys, json
d = json.load(sys.stdin)
for j in d.get('jobs', []):
    if j.get('conclusion') == 'failure':
        print(j['id'])
        break
")

[ -z "$JOB_ID" ] && { echo "Job ID не найден"; exit 1; }

wget -qO- --timeout=30 --tries=1 --header="Authorization: Bearer $TOKEN" \
  "https://api.github.com/repos/$REPO/actions/jobs/$JOB_ID/logs" \
  | grep -E "e: |FAILURE:|Exception|What went wrong|not found|ERROR" -A 3 -B 1 | tail -60