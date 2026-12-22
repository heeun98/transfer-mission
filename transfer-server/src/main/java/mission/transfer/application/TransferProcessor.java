package mission.transfer.application;

import mission.transfer.domain.Account;
import mission.transfer.domain.AccountRepository;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferRepository;
import mission.transfer.infra.DepositResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TransferProcessor {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;

    public TransferProcessor(AccountRepository accountRepository, TransferRepository transferRepository) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
    }

    // 은행 호출 전에 커밋되어야 한다. 호출 중 서버가 죽어도 이체 내역이 남는다
    @Transactional
    public Transfer withdrawAndSave(TransferRequest request) {
        Account account = getAccount(request.fromAccount());
        account.withdraw(request.amount());
        return transferRepository.save(new Transfer(
                request.transferId(), request.fromAccount(), request.toAccount(), request.amount()));
    }

    @Transactional
    public Transfer applyDepositResult(Long transferId, DepositResult result) {
        Transfer transfer = transferRepository.findById(transferId).orElseThrow();
        switch (result) {
            case SUCCESS -> transfer.complete();
            case REJECTED -> {
                // 입금되지 않은 것이 확실할 때만 돈을 돌려준다
                getAccount(transfer.getFromAccount()).deposit(transfer.getAmount());
                transfer.fail();
            }
            case UNKNOWN -> transfer.pend();
        }
        return transfer;
    }

    private Account getAccount(String accountNo) {
        return accountRepository.findById(accountNo)
                .orElseThrow(() -> new IllegalArgumentException("계좌가 없습니다."));
    }
}