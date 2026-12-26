package mission.transfer.application;

// 이체 번호는 다르지만 (보내는 계좌, 받는 계좌, 금액)이 같은 요청이
// 아직 끝나지 않은 이체와 충돌했을 때(따닥) 던진다
public class DuplicateIntentException extends RuntimeException {

    public DuplicateIntentException(String message) {
        super(message);
    }
}