#!/usr/bin/env bash
# 사용법: scripts/reproduce.sh <1~5>
# 5번에서 SERVER2=http://localhost:8082 를 주면 두 번째 요청을 다른 서버로 보낸다.
set -euo pipefail

SERVER=${SERVER:-http://localhost:8080}
SERVER2=${SERVER2:-$SERVER}
BANK=${BANK:-http://localhost:8081}
FROM=A-1
RUN="$(date +%s)-$RANDOM"
TO="B-$RUN"
AMOUNT=20000

balance() { curl -sS "$SERVER/accounts/$FROM" | sed -E 's/.*"balance":([0-9]+).*/\1/'; }
mode() { curl -sS -X POST "$BANK/bank/mode?value=$1${2:+&times=$2}" >/dev/null; }
transfer() { # 서버, 이체 번호
  local result
  result=$(curl -sS -w ' (HTTP %{http_code})' -X POST "$1/transfers" -H 'Content-Type: application/json' \
    -d "{\"transferId\":\"$2\",\"fromAccount\":\"$FROM\",\"toAccount\":\"$TO\",\"amount\":$AMOUNT}")
  echo "이체 응답: $result"
}
bank() { echo "받는 은행: $(curl -sS "$BANK/bank/accounts/$TO")"; }

case "${1:-}" in
  1|2|3|4|5) ;;
  *) echo "사용법: $0 <1~5>"; exit 1 ;;
esac

trap 'mode NORMAL' EXIT
before=$(balance)

case "$1" in
  1)
    mode DEPOSIT_NO_RESPONSE 1
    transfer "$SERVER" "$RUN-1"
    echo "고객이 다시 이체합니다."
    transfer "$SERVER" "$RUN-2"
    ;;
  2)
    mode DEPOSIT_NO_RESPONSE 1
    transfer "$SERVER" "$RUN-1"
    ;;
  3)
    mode SLOW
    transfer "$SERVER" "$RUN-1" &
    transfer "$SERVER" "$RUN-1" &
    wait
    ;;
  4)
    mode LATE_DEPOSIT 1
    transfer "$SERVER" "$RUN-1"
    echo "지금 은행의 입금 목록: $(curl -sS "$BANK/bank/deposits?transferId=$RUN-1")"
    sleep 5
    echo "5초 뒤 은행의 입금 목록: $(curl -sS "$BANK/bank/deposits?transferId=$RUN-1")"
    ;;
  5)
    mode SLOW
    transfer "$SERVER" "$RUN-1" &
    sleep 0.1
    transfer "$SERVER2" "$RUN-2" &
    wait
    ;;
esac

echo "---"
echo "고객 잔액: $before -> $(balance)"
bank
