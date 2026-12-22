package mission.transfer.api;

import java.time.LocalDateTime;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferStatus;

public record TransferResponse(
        String transferId,
        String fromAccount,
        String toAccount,
        long amount,
        TransferStatus status,
        String message,
        LocalDateTime createdAt
) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(
                transfer.getTransferId(),
                transfer.getFromAccount(),
                transfer.getToAccount(),
                transfer.getAmount(),
                transfer.getStatus(),
                messageOf(transfer.getStatus()),
                transfer.getCreatedAt()
        );
    }

    private static String messageOf(TransferStatus status) {
        return switch (status) {
            case DEPOSITING -> "이체를 처리하고 있습니다.";
            case PENDING -> "은행 응답이 늦어져 이체 결과를 확인 중입니다. 완료되기 전까지 다시 보내지 마세요.";
            case COMPLETED -> "이체가 완료되었습니다.";
            case FAILED -> "은행이 이체를 거절했습니다. 출금된 금액은 모두 돌려드렸습니다.";
        };
    }
}
