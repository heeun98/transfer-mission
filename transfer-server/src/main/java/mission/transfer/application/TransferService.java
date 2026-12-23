package mission.transfer.application;

import java.util.List;
import mission.transfer.domain.Account;
import mission.transfer.domain.AccountRepository;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferRepository;
import mission.transfer.infra.BankClient;
import mission.transfer.infra.DepositResult;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final TransferProcessor transferProcessor;
    private final BankClient bankClient;

    public TransferService(
            AccountRepository accountRepository,
            TransferRepository transferRepository,
            TransferProcessor transferProcessor,
            BankClient bankClient
    ) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.transferProcessor = transferProcessor;
        this.bankClient = bankClient;
    }

    public Transfer transfer(TransferRequest request) {
        Transfer prepared;
        try {
            prepared = transferProcessor.withdrawAndSave(request);
        } catch (DataIntegrityViolationException e) {
            // 같은 이체 번호가 이미 있다. 새로 처리하지 않고 기존 이체의 현재 상태를 돌려준다
            return existingTransfer(request);
        }

        DepositResult result = bankClient.deposit(
                request.transferId(), request.toAccount(), request.amount());

        return transferProcessor.applyDepositResult(prepared.getId(), result);
    }

    public Account getAccount(String accountNo) {
        return accountRepository.findById(accountNo)
                .orElseThrow(() -> new IllegalArgumentException("계좌가 없습니다."));
    }

    public List<Transfer> getTransfers(String transferId) {
        return transferRepository.findByTransferId(transferId);
    }

    private Transfer existingTransfer(TransferRequest request) {
        Transfer existing = transferRepository.findFirstByTransferId(request.transferId())
                .orElseThrow(() -> new IllegalStateException(
                        "중복된 이체 번호인데 기존 이체가 없습니다: " + request.transferId()));
        if (existing.getAmount() != request.amount()
                || !existing.getFromAccount().equals(request.fromAccount())
                || !existing.getToAccount().equals(request.toAccount())) {
            throw new IllegalArgumentException("같은 이체 번호로 내용이 다른 요청입니다.");
        }
        return existing;
    }
}