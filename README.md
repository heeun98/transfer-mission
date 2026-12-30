# 송금 서버 미션

고객 계좌에서 출금해 다른 은행으로 돈을 보내는 서버입니다. 급하게 만든 첫 버전이라 평소에는 잘 돌아갑니다.
무엇을 풀어야 하는지는 아래 미션 문서에 있습니다.

## 미션 문서

- [미션 소개](docs/송금미션/미션-소개.md)
- [1단계 - 응답 없는 은행](docs/송금미션/1단계-응답-없는-은행.md)
- [2단계 - 안전한 재시도](docs/송금미션/2단계-안전한-재시도.md)
- [3단계 - 같은 이체 번호](docs/송금미션/3단계-같은-이체-번호.md)
- [4단계 - 끝나지 않은 이체](docs/송금미션/4단계-끝나지-않은-이체.md)
- [5단계 - 따닥 요청](docs/송금미션/5단계-따닥-요청.md)
- [6단계 - 서버가 죽은 뒤](docs/송금미션/6단계-서버가-죽은-뒤.md)

- `transfer-server`: 송금 서버. 여기를 고칩니다.
- `fake-bank`: 다른 은행 역할을 하는 가짜 서버. 고치지 않습니다. 데이터는 메모리에만 있어 재시작하면 사라집니다.

## 실행

Java 21과 Docker가 필요합니다. **아래 세 명령을 한 터미널에서 이어서 실행하면 안 됩니다** — `bootRun`은 서버라서 끝나지 않고 그 터미널을 계속 차지하기 때문입니다. 터미널 3개를 열어 하나씩 실행합니다.

```bash
# 터미널 1: DB — 실행이 끝나면 터미널이 돌아옵니다
docker compose up -d --wait
```

```bash
# 터미널 2: 가짜 은행 (8081) — 끝나지 않습니다. 이 터미널은 열어 둡니다
./gradlew :fake-bank:bootRun
```

```bash
# 터미널 3: 송금 서버 (8080) — 끝나지 않습니다. 이 터미널도 열어 둡니다
./gradlew :transfer-server:bootRun
```

curl 같은 테스트 명령은 네 번째 터미널에서 실행합니다. 서버를 끌 때는 해당 터미널에서 `Ctrl+C`를 누릅니다.

송금 서버를 한 대 더 띄울 때:

```bash
./gradlew :transfer-server:bootRun --args='--server.port=8082'
```

DB를 처음 상태로 되돌릴 때 (`schema.sql`을 고친 뒤에도 필요합니다):

```bash
docker compose down -v
```

이미 로컬에 MySQL이 떠 있어 3306 포트가 충돌하면, `compose.override.yaml`을 만들어 호스트 포트만 바꿉니다. 송금 서버는 `SPRING_DATASOURCE_URL`로 바뀐 포트에 맞춰 띄웁니다.

```yaml
# compose.override.yaml (커밋하지 않습니다)
services:
  mysql:
    ports: !override
      - "13306:3306"
```

```bash
SPRING_DATASOURCE_URL=jdbc:mysql://localhost:13306/transfer ./gradlew :transfer-server:bootRun
```

## 송금 서버 API (8080)

고객 계좌 `A-1`에 100만 원이 들어 있습니다.

```bash
curl localhost:8080/accounts/A-1

curl -X POST localhost:8080/transfers -H 'Content-Type: application/json' \
  -d '{"transferId":"t-1","fromAccount":"A-1","toAccount":"B-1","amount":20000}'

curl localhost:8080/transfers/t-1
```

`transferId`(이체 번호)는 호출하는 쪽이 만들어 보냅니다.

### 처리 중인 이체

은행 응답을 2초 안에 받지 못하면 송금 API는 HTTP 200과 함께 `status: DEPOSITING`을 반환합니다. HTTP 200만으로 입금 성공을 판단하지 마세요.

- `DEPOSITING`은 입금 결과가 아직 확정되지 않은 상태입니다. 출금액은 사용 가능 잔액에서 제외됩니다.
- 클라이언트는 고객에게 “처리 중입니다. 다시 송금하지 마세요.”라고 안내하고, 기존 이체 번호로 `GET /transfers/{transferId}`를 조회합니다.
- 조회 결과가 처리 중이면 `POST /transfers`를 다시 호출하지 마세요. 1단계 서버는 같은 번호의 중복 요청을 차단하지 않으며 조회만으로 은행 결과를 갱신하지 않습니다.

## 은행 API (8081)

| API | 설명 |
|---|---|
| `POST /bank/deposits` | `transferId`, `toAccount`, `amount`를 받아 입금합니다. **같은 이체 번호가 와도 매번 새로 입금합니다.** |
| `GET /bank/deposits?transferId=` | 해당 번호로 지금까지 처리된 입금 목록입니다. 아직 처리 중인 요청은 나오지 않습니다. |
| `GET /bank/accounts/{accountNo}` | 받은 금액 합계와 입금 건수입니다. |

은행의 동작은 `POST /bank/mode?value=&times=`로 바꿉니다. `times`는 적용할 횟수이고, 빼면 계속 적용됩니다.

| value | 동작 |
|---|---|
| `NORMAL` | 바로 입금하고 성공을 응답합니다. |
| `REJECT` | 입금하지 않고 거절합니다(422). |
| `DEPOSIT_NO_RESPONSE` | 입금했지만 응답이 5초 늦습니다. |
| `NO_DEPOSIT_NO_RESPONSE` | 입금하지 않고 5초 뒤 500을 응답합니다. |
| `LATE_DEPOSIT` | 5초 뒤에 입금하고 응답합니다. |
| `SLOW` | 1초 뒤 입금하고 성공을 응답합니다. |

송금 서버는 은행의 응답을 2초까지만 기다립니다.
