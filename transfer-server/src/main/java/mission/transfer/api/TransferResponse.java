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
        LocalDateTime createdAt
) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(
                transfer.getTransferId(),
                transfer.getFromAccount(),
                transfer.getToAccount(),
                transfer.getAmount(),
                transfer.getStatus(),
                transfer.getCreatedAt()
        );
    }
}