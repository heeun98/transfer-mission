package mission.transfer.application;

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

    // 은행 호출 전에 커밋되어야 한다. 호출 중 서버가 죽어도 이체 내역이 남는다.
    // 저장이 출금보다 먼저다 — 중복 이체 번호는 유니크 제약으로 여기서 탈락해,
    // 계좌를 건드리기 전에 트랜잭션 전체가 롤백된다
    @Transactional
    public Transfer withdrawAndSave(TransferRequest request) {
        Transfer transfer = transferRepository.save(new Transfer(
                request.transferId(), request.fromAccount(), request.toAccount(), request.amount()));
        withdraw(request.fromAccount(), request.amount());
        return transfer;
    }

    @Transactional
    public Transfer applyDepositResult(Long transferId, DepositResult result) {
        Transfer transfer = transferRepository.findById(transferId).orElseThrow();
        switch (result) {
            case SUCCESS -> transfer.complete();
            case REJECTED -> {
                // 입금되지 않은 것이 확실할 때만 돈을 돌려준다
                accountRepository.deposit(transfer.getFromAccount(), transfer.getAmount());
                transfer.fail();
            }
            case UNKNOWN -> transfer.pend();
        }
        return transfer;
    }

    private void withdraw(String accountNo, long amount) {
        int updated = accountRepository.withdraw(accountNo, amount);
        if (updated == 0) {
            if (!accountRepository.existsById(accountNo)) {
                throw new IllegalArgumentException("계좌가 없습니다.");
            }
            throw new IllegalArgumentException("잔액이 부족합니다.");
        }
    }
}