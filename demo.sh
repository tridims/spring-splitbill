#!/usr/bin/env bash
#
# demo.sh - run a full Split Bill API scenario with verbose curl output.
#
# The script creates a group, records one expense for each split type
# (EQUAL, EXACT, PERCENTAGE), lists the expenses, and prints the settlement.
# Every HTTP call is made with `curl -v`, so request/response headers and
# connection details are shown alongside the pretty-printed JSON bodies.
#
# Requires: curl, jq
#
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:4110}"

usage() {
  cat <<'EOF'
Usage: ./demo.sh [--base-url URL]

Run a full Split Bill API scenario with verbose curl output. Creates a group,
records EQUAL, EXACT, and PERCENTAGE expenses, then prints the settlement.

Options:
  --base-url URL  API base URL (default: http://localhost:4110, or $BASE_URL)
  -h, --help      show this help

Requires: curl, jq
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --base-url)
      [[ $# -ge 2 ]] || { echo "--base-url needs a value" >&2; exit 2; }
      BASE_URL="$2"
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "unknown argument: $1" >&2
      usage >&2
      exit 2
      ;;
  esac
done

BASE_URL="${BASE_URL%/}"

for tool in curl jq; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    printf 'error: %s is required\n' "$tool" >&2
    exit 1
  fi
done

if [[ -t 1 ]]; then
  BOLD=$'\033[1m'
  CYAN=$'\033[36m'
  RED=$'\033[31m'
  RESET=$'\033[0m'
else
  BOLD=''
  CYAN=''
  RED=''
  RESET=''
fi

section() { printf '\n%s==> %s%s\n' "$BOLD$CYAN" "$*" "$RESET"; }
info()    { printf '%s\n' "$*"; }
die()     { printf '%serror:%s %s\n' "$RED" "$RESET" "$*" >&2; exit 1; }

RESPONSE=''

# request METHOD PATH [JSON_BODY]
#
# Sends one request with curl -v (headers and connection details go to
# stderr), then pretty-prints the request body and the response body.
request() {
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local url="$BASE_URL$path"
  local -a args=(-sS -v -X "$method" "$url" -H 'Accept: application/json')

  if [[ -n "$body" ]]; then
    args+=(-H 'Content-Type: application/json' --data-binary "$body")
  fi

  section "$method $path"

  if [[ -n "$body" ]]; then
    printf '%sRequest body:%s\n' "$BOLD" "$RESET"
    jq . <<<"$body"
  fi

  local raw status
  if ! raw="$(curl "${args[@]}" -w $'\n%{http_code}')"; then
    die "could not reach $url (is the API running? try: mise run run)"
  fi

  status="${raw##*$'\n'}"
  RESPONSE="${raw%$'\n'*}"

  printf '%sResponse body (HTTP %s):%s\n' "$BOLD" "$status" "$RESET"
  jq . <<<"$RESPONSE" 2>/dev/null || printf '%s\n' "$RESPONSE"

  [[ "$status" == 2* ]] || die "$method $path returned HTTP $status"
}

# json_get <jq filter> - read a value from the last JSON response.
json_get() {
  jq -er "$1" <<<"$RESPONSE"
}

# --- Preflight -------------------------------------------------------------
section "Checking API at $BASE_URL"
if ! curl -sS --connect-timeout 3 --max-time 5 -o /dev/null \
  "$BASE_URL/api/v1/groups/00000000-0000-0000-0000-000000000000"; then
  die "no API reachable at $BASE_URL (start it with: mise run run)"
fi
info "API is reachable."

# --- 1. Create a group -----------------------------------------------------
request POST "/api/v1/groups" "$(cat <<'JSON'
{
  "name": "Weekend Trip",
  "participants": ["Alice", "Bob", "Charlie"]
}
JSON
)"

GROUP_ID="$(json_get '.id')"
ALICE_ID="$(json_get '.participants[] | select(.name == "Alice") | .id')"
BOB_ID="$(json_get '.participants[] | select(.name == "Bob") | .id')"
CHARLIE_ID="$(json_get '.participants[] | select(.name == "Charlie") | .id')"

printf '\n%sSaved IDs%s\n' "$BOLD" "$RESET"
printf '  GROUP_ID=%s\n  ALICE_ID=%s\n  BOB_ID=%s\n  CHARLIE_ID=%s\n' \
  "$GROUP_ID" "$ALICE_ID" "$BOB_ID" "$CHARLIE_ID"

# --- 2. Read the group back ------------------------------------------------
request GET "/api/v1/groups/$GROUP_ID"

# --- 3. Record expenses ----------------------------------------------------
# EQUAL: the amount is divided across every participant.
request POST "/api/v1/groups/$GROUP_ID/expenses" "$(cat <<JSON
{
  "description": "Dinner",
  "amount": 100.00,
  "paid_by": "$ALICE_ID",
  "split_type": "EQUAL"
}
JSON
)"

# EXACT: each share is stated explicitly and must sum to the amount.
request POST "/api/v1/groups/$GROUP_ID/expenses" "$(cat <<JSON
{
  "description": "Snacks",
  "amount": 45.00,
  "paid_by": "$BOB_ID",
  "split_type": "EXACT",
  "splits": [
    {"participant_id": "$ALICE_ID", "amount": 15.00},
    {"participant_id": "$BOB_ID", "amount": 20.00},
    {"participant_id": "$CHARLIE_ID", "amount": 10.00}
  ]
}
JSON
)"

# PERCENTAGE: shares are percentages of the amount and must sum to 100.
request POST "/api/v1/groups/$GROUP_ID/expenses" "$(cat <<JSON
{
  "description": "Hotel",
  "amount": 200.00,
  "paid_by": "$CHARLIE_ID",
  "split_type": "PERCENTAGE",
  "splits": [
    {"participant_id": "$ALICE_ID", "percentage": 50},
    {"participant_id": "$BOB_ID", "percentage": 30},
    {"participant_id": "$CHARLIE_ID", "percentage": 20}
  ]
}
JSON
)"

# --- 4. List expenses ------------------------------------------------------
request GET "/api/v1/groups/$GROUP_ID/expenses"

# --- 5. Settlement ---------------------------------------------------------
request GET "/api/v1/groups/$GROUP_ID/settlement"

section "Done"
info "Created group $GROUP_ID with 3 expenses."
info "The settlement lists the minimized transfers needed to settle up."
