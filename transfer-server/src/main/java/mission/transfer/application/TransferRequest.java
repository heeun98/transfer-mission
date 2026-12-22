package mission.transfer.application;

public record TransferRequest(String transferId, String fromAccount, String toAccount, long amount) {
}
