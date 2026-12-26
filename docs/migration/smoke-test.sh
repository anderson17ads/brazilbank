#!/usr/bin/env bash
# End-to-end check of a running Brazil Bank, used after each migration step (docs/migration/README.md).
# It walks the main path of the bank through the HTTP API, as a client would:
#   sign up two customers, log in, open accounts, deposit, transfer, read the statement by cursor,
#   wait for the transfer notification (outbox -> RabbitMQ -> consumer) and run a job by hand.
#
# Usage: JOBS_OPERATOR=name:password docs/migration/smoke-test.sh [api-url] [management-url]
#        (defaults: http://localhost:8080 and https://localhost:8081). An operator of the operators.htpasswd file:
#        the job of step 11 requires one. The management port only answers through TLS: its certificate is checked
#        against MANAGEMENT_CA (default: management/tls/ca.crt, created by management/tls/generate-certs.sh).
# Needs only curl. Run it against a disposable database: it creates customers and accounts.
set -euo pipefail
# A failure inside $(...) also stops the script
shopt -s inherit_errexit

API=${1:-http://localhost:8080}
MANAGEMENT=${2:-https://localhost:8081}
MANAGEMENT_CA=${MANAGEMENT_CA:-management/tls/ca.crt}
RUN=$(date +%s)
OPERATOR="${JOBS_OPERATOR:?Set JOBS_OPERATOR=name:password, of an operator in operators.htpasswd}"

fail() { echo "FAILED: $*" >&2; exit 1; }
field() { sed -n "s/.*\"$1\":\"\{0,1\}\([^\",}]*\).*/\1/p" | head -1; }
# Reads the whole body before searching: "grep -q" would stop reading early and break the pipe (pipefail)
contains() { local body; body=$(cat); grep -q -- "$1" <<< "$body"; }
# A random CPF with valid check digits: the script can run many times against the same database
cpf() {
  local digits=() i sum check
  for i in 0 1 2 3 4 5 6 7 8; do digits[i]=$((RANDOM % 10)); done
  for length in 9 10; do
    sum=0
    for ((i = 0; i < length; i++)); do sum=$((sum + digits[i] * (length + 1 - i))); done
    check=$((sum * 10 % 11 % 10))
    digits[length]=$check
  done
  local IFS=; echo "${digits[*]}"
}
uuid() { cat /proc/sys/kernel/random/uuid 2>/dev/null || python3 -c 'import uuid; print(uuid.uuid4())'; }

# POST/GET with the expected status (or statuses, e.g. "200|202"); prints the body
call() {
  local expected=$1 method=$2 url=$3 token=${4:-} body=${5:-} key=${6:-}
  # The body and, on a line of its own at the end, the status: no file in between. A fixed file (/tmp/...) was
  # sometimes left unwritten on Windows (locked for a moment after the last write), and the old body was read instead.
  local args=(-s -w '\n%{http_code}' -X "$method" -H 'Content-Type: application/json')
  # "operator": an operator (HTTP Basic) instead of a customer token
  if [ "$token" = operator ]; then
    args+=(-u "$OPERATOR")
  elif [ -n "$token" ]; then
    args+=(-H "Authorization: Bearer $token")
  fi
  [ -n "$key" ] && args+=(-H "Idempotency-Key: $key")
  [[ "$url" == "$MANAGEMENT"* ]] && args+=(--cacert "$MANAGEMENT_CA")
  [ -n "$body" ] && args+=(-d "$body")
  local response status
  response=$(curl "${args[@]}" "$url") || fail "$method $url: curl failed"
  status=${response##*$'\n'}
  response=${response%$'\n'*}
  [[ "$status" =~ ^($expected)$ ]] || fail "$method $url answered $status, expected $expected: $response"
  printf '%s\n' "$response"
}

customer() { # name -> "customerId token"
  local email="smoke-$1-$RUN@example.com"
  local id token
  id=$(call 201 POST "$API/customers" "" \
    "{\"name\":\"Smoke $1\",\"email\":\"$email\",\"document\":\"$(cpf)\",\"phone\":\"11900000000\",\"birth_date\":\"1990-01-01\",\"password\":\"smoke-password-1\"}" | field id)
  token=$(call 200 POST "$API/auth/login" "" "{\"email\":\"$email\",\"password\":\"smoke-password-1\"}" | field access_token)
  echo "$id $token"
}

echo "1. readiness";            call 200 GET "$MANAGEMENT/actuator/health/readiness" > /dev/null
echo "2. Swagger";              call 200 GET "$API/v3/api-docs" > /dev/null
echo "3. sign up and log in"
ANA_LOGIN=$(customer ana); read -r ANA ANA_TOKEN <<< "$ANA_LOGIN"
BIA_LOGIN=$(customer bia); read -r BIA BIA_TOKEN <<< "$BIA_LOGIN"
echo "4. open accounts"
ANA_ACCOUNT=$(call 201 POST "$API/accounts" "$ANA_TOKEN" '{"balance":100.00,"type":"CHECKING"}' | field id)
BIA_ACCOUNT=$(call 201 POST "$API/accounts" "$BIA_TOKEN" '{"balance":0.00,"type":"CHECKING"}' | field id)
echo "5. deposit (repeated with the same key: one deposit only)"
KEY=$(uuid)
call 201 POST "$API/accounts/$ANA_ACCOUNT/deposits" "$ANA_TOKEN" '{"amount":50.00}' "$KEY" > /dev/null
call 201 POST "$API/accounts/$ANA_ACCOUNT/deposits" "$ANA_TOKEN" '{"amount":50.00}' "$KEY" > /dev/null
echo "6. transfer"
call 201 POST "$API/transfers" "$ANA_TOKEN" \
  "{\"source_account_id\":\"$ANA_ACCOUNT\",\"target_account_id\":\"$BIA_ACCOUNT\",\"amount\":30.00}" "$(uuid)" > /dev/null
echo "7. statement by cursor"
PAGE=$(call 200 GET "$API/accounts/$ANA_ACCOUNT/transactions?size=1" "$ANA_TOKEN")
CURSOR=$(echo "$PAGE" | field next_cursor)
[ -n "$CURSOR" ] && [ "$CURSOR" != "null" ] || fail "first page has no next_cursor: $PAGE"
call 200 GET "$API/accounts/$ANA_ACCOUNT/transactions?size=5&cursor=$CURSOR" "$ANA_TOKEN" | contains '"type":"DEPOSIT"' \
  || fail "the second page does not continue the statement"
echo "8. balances"
call 200 GET "$API/accounts?page=0&size=20" "$ANA_TOKEN" | contains '"balance":120' || fail "Ana should have 120.00"
call 200 GET "$API/accounts?page=0&size=20" "$BIA_TOKEN" | contains '"balance":30' || fail "Bia should have 30.00"
echo "9. another customer's account is not found"
call 404 GET "$API/accounts/$ANA_ACCOUNT/transactions" "$BIA_TOKEN" > /dev/null
echo "10. transfer notification (outbox -> RabbitMQ -> consumer)"
for _ in $(seq 1 30); do
  if call 200 GET "$API/customers/$BIA/notifications" "$BIA_TOKEN" | contains TRANSFER_RECEIVED; then NOTIFIED=yes; break; fi
  sleep 1
done
[ "${NOTIFIED:-}" = yes ] || fail "Bia was not notified within 30 seconds"
echo "11. cleanup job by hand"
# 202 with the id of the run; 200 when today's cleanup already finished (e.g. a second run of this script)
JOB=$(call '200|202' POST "$MANAGEMENT/actuator/jobs/cleanupJob" operator '{}')
EXECUTION=$(echo "$JOB" | field execution_id)
STATUS=$(echo "$JOB" | field status)
for _ in $(seq 1 30); do
  [ -z "$EXECUTION" ] || STATUS=$(call 200 GET "$MANAGEMENT/actuator/jobs/cleanupJob/$EXECUTION" operator | field status)
  [ "$STATUS" = COMPLETED ] && break
  sleep 1
done
[ "$STATUS" = COMPLETED ] || fail "cleanup run ${EXECUTION:-} ended as $STATUS"
echo "12. metrics"
call 200 GET "$MANAGEMENT/actuator/prometheus" | contains '^brazilbank_' || fail "no brazilbank_ metric"

echo "OK: every step passed"
