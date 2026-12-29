package mission.bank;

// 은행이 이체 번호별로 기억하는 처리 상태.
// NOT_FOUND는 저장하지 않는다 — 기록이 없는 번호를 조회했을 때의 응답 값이다
public enum BankTransferStatus {
    NOT_FOUND,
    PROCESSING,
    DONE,
    FAILED
}
