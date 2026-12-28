package mission.transfer.application;

import java.util.List;
import mission.transfer.domain.Account;
import mission.transfer.domain.AccountRepository;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferRepository;
import mission.transfer.infra.BankClient;
import mission.transfer.infra.BankClient.DepositResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final BankClient bankClient;
    private final TransactionTemplate transactions;

    public TransferService(
            AccountRepository accountRepository,
            TransferRepository transferRepository,
            BankClient bankClient,
            TransactionTemplate transactions
    ) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.bankClient = bankClient;
        this.transactions = transactions;
    }

    @Transactional(propagation = Propagation.NEVER)
    public Transfer transfer(TransferRequest request) {
        Transfer pending = withdrawAndCreateTransfer(request);
        DepositResult result = bankClient.deposit(request.transferId(), request.toAccount(), request.amount());
        return resolveTransfer(pending, result);
    }

    private Transfer withdrawAndCreateTransfer(TransferRequest request) {
        return transactions.execute(tx -> {
            getAccount(request.fromAccount()).withdraw(request.amount());
            return transferRepository.save(new Transfer(
                    request.transferId(), request.fromAccount(), request.toAccount(), request.amount()));
        });
    }

    private Transfer resolveTransfer(Transfer pending, DepositResult result) {
        if (result == DepositResult.UNKNOWN) {
            return pending;
        }

        return transactions.execute(tx -> {
            Transfer transfer = transferRepository.findById(pending.getId()).orElseThrow();
            if (result == DepositResult.SUCCESS) {
                transfer.complete();
            } else if (result == DepositResult.REJECTED) {
                getAccount(transfer.getFromAccount()).deposit(transfer.getAmount());
                transfer.fail();
            }
            return transfer;
        });
    }

    public Account getAccount(String accountNo) {
        return accountRepository.findById(accountNo)
                .orElseThrow(() -> new IllegalArgumentException("계좌가 없습니다."));
    }

    public List<Transfer> getTransfers(String transferId) {
        return transferRepository.findByTransferId(transferId);
    }
}
