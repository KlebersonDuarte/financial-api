#!/usr/bin/env bash
# End-to-end smoke test against the running docker compose stack (real PostgreSQL + Flyway).
#
#   docker compose up -d --build --wait
#   ./scripts/smoke-test.sh
set -euo pipefail

API="${API_URL:-http://localhost:8080}/api/v1"
EMAIL="smoke-$(date +%s)@example.com"
PASSWORD="Senha1234"
JSON='Content-Type: application/json'
TMP="$(mktemp -d)"

fail() {
  echo "::error::$1"
  exit 1
}

# status <expected> <description> <curl args...>   (the body is saved in $TMP/body.json)
status() {
  local expected="$1" description="$2"
  shift 2
  local got
  got=$(curl -s -o "$TMP/body.json" -w '%{http_code}' "$@")
  [ "$got" = "$expected" ] || fail "$description returned $got (expected $expected): $(cat "$TMP/body.json")"
}

echo "1) Health"
status 200 "Health" "$API/health"

echo "2) Protected routes need a token (expected 401)"
status 401 "Accounts without a token" "$API/accounts"

echo "3) Register, then log in"
status 201 "Register" -X POST "$API/auth/register" -H "$JSON" \
  -d "{\"name\":\"Smoke Test\",\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}"
status 400 "Weak password" -X POST "$API/auth/register" -H "$JSON" \
  -d "{\"name\":\"Weak\",\"email\":\"weak-$EMAIL\",\"password\":\"abc\"}"
status 200 "Login" -X POST "$API/auth/login" -H "$JSON" -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}"
TOKEN=$(jq -r '.accessToken' "$TMP/body.json")
[ -n "$TOKEN" ] && [ "$TOKEN" != "null" ] || fail "No accessToken in the login response"
AUTH="Authorization: Bearer $TOKEN"

echo "4) Open an account and deposit 1000.00"
status 201 "Create account" -X POST "$API/accounts" -H "$AUTH" -H "$JSON" -d '{"name":"Smoke account"}'
ACCOUNT=$(jq -r '.id' "$TMP/body.json")
status 201 "Deposit" -X POST "$API/accounts/$ACCOUNT/deposits" -H "$AUTH" -H "$JSON" -d '{"amount":1000.00}'

echo "5) Withdrawing more than the balance is refused (expected 422)"
status 422 "Overdraft" -X POST "$API/accounts/$ACCOUNT/withdrawals" -H "$AUTH" -H "$JSON" -d '{"amount":5000.00}'
jq -e '.code == "INSUFFICIENT_FUNDS"' "$TMP/body.json" > /dev/null || fail "Overdraft did not return INSUFFICIENT_FUNDS"

echo "6) Buy 10 shares of a seeded asset (migrations ran on PostgreSQL)"
status 200 "Get asset" "$API/assets/PETR4" -H "$AUTH"
PRICE=$(jq -r '.price' "$TMP/body.json")
status 201 "Buy" -X POST "$API/accounts/$ACCOUNT/orders" -H "$AUTH" -H "$JSON" \
  -d '{"symbol":"PETR4","type":"BUY","quantity":10}'
jq -e --argjson price "$PRICE" '((.balanceAfter * 100 | round) == ((1000 - 10 * $price) * 100 | round))' "$TMP/body.json" \
  > /dev/null || fail "Balance after the purchase is wrong: $(cat "$TMP/body.json")"

echo "7) The portfolio shows the position"
status 200 "Portfolio" "$API/accounts/$ACCOUNT/portfolio" -H "$AUTH"
jq -e '.positions[0].symbol == "PETR4" and .positions[0].quantity == 10' "$TMP/body.json" > /dev/null \
  || fail "Portfolio does not show 10 PETR4: $(cat "$TMP/body.json")"

echo "8) Selling more than owned is refused (expected 422)"
status 422 "Oversell" -X POST "$API/accounts/$ACCOUNT/orders" -H "$AUTH" -H "$JSON" \
  -d '{"symbol":"PETR4","type":"SELL","quantity":11}'

echo "9) Another user cannot see this account (expected 404)"
OTHER="other-$EMAIL"
status 201 "Register other" -X POST "$API/auth/register" -H "$JSON" \
  -d "{\"name\":\"Other\",\"email\":\"$OTHER\",\"password\":\"$PASSWORD\"}"
status 200 "Login other" -X POST "$API/auth/login" -H "$JSON" -d "{\"email\":\"$OTHER\",\"password\":\"$PASSWORD\"}"
OTHER_TOKEN=$(jq -r '.accessToken' "$TMP/body.json")
status 404 "Other user's account" "$API/accounts/$ACCOUNT" -H "Authorization: Bearer $OTHER_TOKEN"

echo "10) A regular user cannot create assets (expected 403)"
status 403 "Create asset as USER" -X POST "$API/assets" -H "$AUTH" -H "$JSON" \
  -d '{"symbol":"HACK1","name":"Nope","price":1.00}'

echo "Smoke test OK"
