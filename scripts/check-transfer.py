"""격리된 송금·은행 서버에서만 실행. 인자는 송금 서버 URL과 은행 URL 순서."""
import json
import sys
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from uuid import uuid4

server, bank = sys.argv[1:]
run = uuid4().hex


def call(url, body=None):
    data = json.dumps(body).encode() if body is not None else None
    try:
        response = urlopen(Request(url, data, {"Content-Type": "application/json"}), timeout=6)
    except HTTPError as error:
        if error.code != 500:
            raise
        response = error
    with response:
        return json.load(response)


# 은행 동작별 기대값은 이체 상태, 차감액(원), 입금 건수 순이다.
for i, (mode, status, debit, deposits) in enumerate([
    ("NORMAL", "COMPLETED", 100, 1),
    ("REJECT", "FAILED", 0, 0),
    ("DEPOSIT_NO_RESPONSE", "DEPOSITING", 100, 1),
    ("NO_DEPOSIT_NO_RESPONSE", "DEPOSITING", 100, 0),
]):
    key = f"{run}-{i}"
    before = call(server + "/accounts/A-1")["balance"]
    call(f"{bank}/bank/mode?value={mode}&times=1", {})
    result = call(server + "/transfers", {
        "transferId": key, "fromAccount": "A-1", "toAccount": key, "amount": 100
    })
    saved, = call(f"{server}/transfers/{key}")
    balance = call(server + "/accounts/A-1")["balance"]
    received = call(f"{bank}/bank/deposits?transferId={key}")

    # 각 송금 직전 잔액에서 직후 잔액을 빼 차감액을 구하고, 같은 이체 번호로 은행에 기록된 입금 건수를 센다.
    # 무응답 두 경우는 응답과 저장 상태가 모두 DEPOSITING이고 100원이 차감되지만, 실제 입금 건수는 다르다.
    actual = result["status"], saved["status"], before - balance, len(received)
    assert actual == (status, status, debit, deposits), (mode, actual)
    print(mode, actual)
