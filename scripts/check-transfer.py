"""격리된 송금·은행 서버에서만 실행. 인자는 송금 서버 URL과 은행 URL 순서."""
import json
import sys
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from uuid import uuid4

# Java의 main(String[] args)처럼 실행 인자를 받는다. [1:]은 스크립트 이름을 제외한 나머지다.
server, bank = sys.argv[1:]
# 실행마다 새 UUID를 만들어 이전 테스트의 입금 기록과 구분한다.
run = uuid4().hex


# 공통 HTTP 요청 함수. body를 생략하면 GET, 빈 객체 {}라도 전달하면 POST로 보낸다.
def call(url, body=None):
    # Java 객체를 JSON으로 직렬화하듯 요청 본문을 JSON 문자열로 바꾼 뒤 바이트로 인코딩한다.
    data = json.dumps(body).encode() if body is not None else None
    try:
        response = urlopen(Request(url, data, {"Content-Type": "application/json"}), timeout=6)
    except HTTPError as error:
        # 송금 서버는 은행이 거절해도 HTTP 500을 반환한다. 500은 본문에서 상태를 확인하고 나머지 HTTP 오류는 다시 던진다.
        if error.code != 500:
            raise
        response = error
    # Java의 try-with-resources처럼 응답을 읽은 뒤 닫는다. JSON 객체는 Map처럼, 배열은 List처럼 읽는다.
    with response:
        return json.load(response)


# JUnit의 @ParameterizedTest처럼 아래 표의 각 행을 한 번씩 실행한다. enumerate는 0부터 행 번호 i를 붙인다.
# 각 행의 순서 = 은행 동작, 기대 이체 상태, 기대 잔액 감소액(원), 기대 입금 건수
for i, (mode, status, debit, deposits) in enumerate([
    ("NORMAL", "COMPLETED", 100, 1),
    ("REJECT", "FAILED", 0, 0),
    ("DEPOSIT_NO_RESPONSE", "DEPOSITING", 100, 1),
    ("NO_DEPOSIT_NO_RESPONSE", "DEPOSITING", 100, 0),
]):
    # Given — f 문자열은 {변수} 자리에 값을 넣는다. 실행 ID와 행 번호를 합쳐 이체 번호를 만든다.
    key = f"{run}-{i}"
    # 응답 JSON에서 balance 값을 꺼낸다. 각 행은 직전 행이 끝난 잔액에서 시작한다.
    before = call(server + "/accounts/A-1")["balance"]
    # times=1로 다음 입금 요청 한 건에만 해당 은행 동작을 적용한다.
    call(f"{bank}/bank/mode?value={mode}&times=1", {})
    # When — A-1에서 100원을 보내고 송금 API의 즉시 응답을 받는다.
    result = call(server + "/transfers", {
        "transferId": key, "fromAccount": "A-1", "toAccount": key, "amount": 100
    })
    # Then — 조회 결과는 배열이다. saved 뒤 쉼표는 정확히 한 건만 꺼내며 0건이나 여러 건이면 실패한다.
    saved, = call(f"{server}/transfers/{key}")
    balance = call(server + "/accounts/A-1")["balance"]
    # 송금 서버 기록과 별개로 은행에 실제로 입금된 내역도 조회한다.
    received = call(f"{bank}/bank/deposits?transferId={key}")
    # 네 값을 하나로 묶는다. 순서대로 송금 응답 상태, 조회 상태, 실제 차감액, 은행 입금 건수다.
    actual = result["status"], saved["status"], before - balance, len(received)
    # JUnit의 assertEquals처럼 기대값과 비교한다. 하나라도 다르면 은행 동작과 실제 값을 표시하고 중단한다.
    assert actual == (status, status, debit, deposits), (mode, actual)
    print(mode, actual)
