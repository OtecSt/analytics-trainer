#!/usr/bin/env bash
# E2E smoke для analytics-trainer.
# Предусловие: docker compose up -d отработал и /healthz отвечает.
#
# Запуск:
#   bash scripts/smoke-e2e.sh

set -Eeuo pipefail

BASE="${BASE_URL:-http://localhost:8080}"
RND="$(date +%s)"
USER_NAME="user_${RND}"
USER_PASS="secret123"

green()  { printf '\033[32m%s\033[0m\n' "$*"; }
red()    { printf '\033[31m%s\033[0m\n' "$*"; }
yellow() { printf '\033[33m%s\033[0m\n' "$*"; }
bold()   { printf '\033[1m%s\033[0m\n' "$*"; }

require() { command -v "$1" >/dev/null || { red "missing: $1"; exit 1; }; }
require curl
require jq

http() {
    # http <expected> <method> <path> <token> [body]
    local expect="$1"; shift
    local method="$1"; shift
    local path="$1"; shift
    local token="${1:-}"; shift || true
    local body="${1:-}"; shift || true
    local args=(-sS -o /tmp/at_resp.json -w '%{http_code}' -X "$method" "$BASE$path"
                -H 'Accept: application/json')
    [[ -n "$token" ]] && args+=(-H "Authorization: Bearer $token")
    [[ -n "$body"  ]] && args+=(-H 'Content-Type: application/json' -d "$body")
    local code; code=$(curl "${args[@]}" || true)
    if [[ "$code" != "$expect" ]]; then
        red "FAIL  $method $path -> expected $expect, got $code"
        cat /tmp/at_resp.json || true; echo; exit 1
    fi
    green "OK    $method $path  ($code)"
}

bold "0) wait for backend"
for i in $(seq 1 60); do
    if curl -fsS "$BASE/healthz" >/dev/null 2>&1; then green "  /healthz ok"; break; fi
    [[ $i -eq 60 ]] && { red "backend not healthy"; exit 1; }
    sleep 1
done

bold "1) register $USER_NAME"
http 201 POST /api/auth/register "" "{\"username\":\"$USER_NAME\",\"password\":\"$USER_PASS\"}"
TOKEN=$(jq -r .token /tmp/at_resp.json)

bold "2) protected endpoint without token returns 401"
http 401 GET /api/me ""

bold "3) GET /api/trainers"
http 200 GET /api/trainers "$TOKEN"
TRAINERS_COUNT=$(jq 'length' /tmp/at_resp.json)
yellow "  trainers count = $TRAINERS_COUNT"
[[ "$TRAINERS_COUNT" -ge 1 ]] || { red "expected >=1 trainer"; exit 1; }
TRAINER_ID=$(jq -r '.[0].id' /tmp/at_resp.json)

bold "4) GET /api/trainers/$TRAINER_ID"
http 200 GET "/api/trainers/$TRAINER_ID" "$TOKEN"
TASKS=$(jq -r '.tasks | length' /tmp/at_resp.json)
yellow "  tasks in trainer = $TASKS"

# Берём первый TEST-task в этом тренажёре
TEST_TASK_ID=$(jq -r '[.tasks[] | select(.type=="TEST")][0].id' /tmp/at_resp.json)
[[ "$TEST_TASK_ID" != "null" ]] || { red "no TEST task in trainer"; exit 1; }

bold "5) GET /api/tasks/$TEST_TASK_ID — детали (без is_correct в options)"
http 200 GET "/api/tasks/$TEST_TASK_ID" "$TOKEN"
HAS_IS_CORRECT=$(jq '[.options[] | has("isCorrect")] | any' /tmp/at_resp.json)
[[ "$HAS_IS_CORRECT" == "false" ]] || { red "is_correct leaked to client!"; exit 1; }
green "  is_correct отсутствует в response — ok"

bold "6) wrong answer → INCORRECT, score=0"
http 201 POST "/api/tasks/$TEST_TASK_ID/attempts" "$TOKEN" '{"answer":{"selectedOptionIds":[]}}'
STATUS=$(jq -r .attempt.status /tmp/at_resp.json)
SCORE=$(jq -r .attempt.score /tmp/at_resp.json)
[[ "$STATUS" == "INCORRECT" && "$SCORE" == "0" ]] || { red "expected INCORRECT/0, got $STATUS/$SCORE"; exit 1; }

bold "7) GET /api/me — total_score = 0"
http 200 GET /api/me "$TOKEN"
TOTAL=$(jq -r .user.totalScore /tmp/at_resp.json)
[[ "$TOTAL" == "0" ]] || { red "expected totalScore=0, got $TOTAL"; exit 1; }

bold "8) BUG_HUNT задание: частичный кредит"
BUG_TASK_ID=$(curl -s -H "Authorization: Bearer $TOKEN" "$BASE/api/trainers/$TRAINER_ID" \
              | jq -r '[.tasks[] | select(.type=="BUG_HUNT")][0].id')
[[ "$BUG_TASK_ID" != "null" ]] || { yellow "  no BUG_HUNT in this trainer, skipping"; }
if [[ "$BUG_TASK_ID" != "null" ]]; then
    # Получаем ожидаемые маркеры
    EXP_MARKER=$(curl -s -H "Authorization: Bearer $TOKEN" "$BASE/api/tasks/$BUG_TASK_ID" \
                 | jq -r '.expectedMarkers[0]')
    yellow "  отправляем 1 правильный маркер: $EXP_MARKER"
    http 201 POST "/api/tasks/$BUG_TASK_ID/attempts" "$TOKEN" \
        "{\"answer\":{\"foundMarkers\":[\"$EXP_MARKER\"]}}"
    STATUS=$(jq -r .attempt.status /tmp/at_resp.json)
    SCORE=$(jq -r .attempt.score /tmp/at_resp.json)
    yellow "  status=$STATUS score=$SCORE"
    [[ "$STATUS" == "PARTIAL" || "$STATUS" == "CORRECT" ]] || { red "expected PARTIAL/CORRECT"; exit 1; }
fi

bold "9) GET /api/me/attempts"
http 200 GET /api/me/attempts "$TOKEN"
COUNT=$(jq 'length' /tmp/at_resp.json)
yellow "  attempts = $COUNT"
[[ "$COUNT" -ge 1 ]] || { red "expected >=1 attempts"; exit 1; }

bold "10) GET /api/leaderboard"
http 200 GET /api/leaderboard ""
LB_COUNT=$(jq 'length' /tmp/at_resp.json)
yellow "  leaderboard entries = $LB_COUNT"
[[ "$LB_COUNT" -ge 1 ]] || { red "expected >=1 entry"; exit 1; }

bold "11) duplicate register → 409"
http 409 POST /api/auth/register "" "{\"username\":\"$USER_NAME\",\"password\":\"$USER_PASS\"}"

bold "12) wrong login → 401"
http 401 POST /api/auth/login "" "{\"username\":\"$USER_NAME\",\"password\":\"WRONG\"}"

green ""
green "============================================================"
green " ALL E2E SCENARIOS PASSED"
green "============================================================"
