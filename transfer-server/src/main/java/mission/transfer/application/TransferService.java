package mission.transfer.application;

import java.util.List;
import mission.transfer.domain.Account;
import mission.transfer.domain.AccountRepository;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferRepository;
import mission.transfer.infra.BankClient;
import mission.transfer.infra.DepositResult;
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
        Transfer transfer = transferProcessor.withdrawAndSave(request);

        DepositResult result = bankClient.deposit(
                request.transferId(), request.toAccount(), request.amount());

        return transferProcessor.applyDepositResult(transfer.getId(), result);
    }

    public Account getAccount(String accountNo) {
        return accountRepository.findById(accountNo)
                .orElseThrow(() -> new IllegalArgumentException("계좌가 없습니다."));
    }

    public List<Transfer> getTransfers(String transferId) {
        return transferRepository.findByTransferId(transferId);
    }
}