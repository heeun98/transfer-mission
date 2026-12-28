package mission.transfer.application;

import java.util.List;
import mission.transfer.domain.Account;
import mission.transfer.domain.AccountRepository;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferRepository;
import mission.transfer.infra.BankClient;
import mission.transfer.infra.BankClient.DepositResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final BankClient bankClient;

    public TransferService(
            AccountRepository accountRepository,
            TransferRepository transferRepository,
            BankClient bankClient
    ) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.bankClient = bankClient;
    }

    @Transactional
    public Transfer transfer(TransferRequest request) {
        Account account = getAccount(request.fromAccount());
        account.withdraw(request.amount());

        Transfer transfer = transferRepository.save(new Transfer(
                request.transferId(), request.fromAccount(), request.toAccount(), request.amount()));

        DepositResult result = bankClient.deposit(request.transferId(), request.toAccount(), request.amount());

        if (result == DepositResult.SUCCESS) {
            transfer.complete();
        } else if (result == DepositResult.REJECTED) {
            account.deposit(request.amount());
            transfer.fail();
        }
        return transfer;
    }

    public Account getAccount(String accountNo) {
        return accountRepository.findById(accountNo)
                .orElseThrow(() -> new IllegalArgumentException("계좌가 없습니다."));
    }

    public List<Transfer> getTransfers(String transferId) {
        return transferRepository.findByTransferId(transferId);
    }
}
