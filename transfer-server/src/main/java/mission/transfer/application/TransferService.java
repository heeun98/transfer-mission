package mission.transfer.application;

import java.util.List;
import mission.transfer.domain.Account;
import mission.transfer.domain.AccountRepository;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferRepository;
import mission.transfer.infra.BankClient;
import mission.transfer.infra.DepositResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final BankClient bankClient;
    private final TransactionTemplate transactionTemplate;

    public TransferService(
            AccountRepository accountRepository,
            TransferRepository transferRepository,
            BankClient bankClient,
            TransactionTemplate transactionTemplate
    ) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.bankClient = bankClient;
        this.transactionTemplate = transactionTemplate;
    }

    public Transfer transfer(TransferRequest request) {
        // 출금과 이체 내역을 은행 호출 전에 커밋한다.
        // 호출 중 서버가 죽어도 내역이 남고, 응답을 기다리는 동안 DB 트랜잭션을 붙잡지 않는다
        Transfer prepared = transactionTemplate.execute(tx -> {
            Account account = getAccount(request.fromAccount());
            account.withdraw(request.amount());
            return transferRepository.save(new Transfer(
                    request.transferId(), request.fromAccount(), request.toAccount(), request.amount()));
        });

        DepositResult result = bankClient.deposit(
                request.transferId(), request.toAccount(), request.amount());

        return transactionTemplate.execute(tx -> {
            Transfer transfer = transferRepository.findById(prepared.getId()).orElseThrow();
            switch (result) {
                case SUCCESS -> transfer.complete();
                case REJECTED -> {
                    // 입금되지 않은 것이 확실할 때만 돈을 돌려준다
                    getAccount(request.fromAccount()).deposit(request.amount());
                    transfer.fail();
                }
                case UNKNOWN -> transfer.pend();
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