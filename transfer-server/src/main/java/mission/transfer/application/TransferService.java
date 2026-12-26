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
            // 유니크 충돌은 두 종류다. 어느 쪽인지는 요청의 이체 번호로 가린다
            return handleDuplicate(request);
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

    private Transfer handleDuplicate(TransferRequest request) {
        // 같은 이체 번호가 있다 → 같은 요청의 재전송(3단계). 기존 이체의 현재 상태를 멱등하게 돌려준다
        Transfer existing = transferRepository.findFirstByTransferId(request.transferId()).orElse(null);
        if (existing == null) {
            // 이체 번호는 처음 본다 → 의도 키(active_flag) 충돌 = 따닥(5단계). 거절한다
            throw new DuplicateIntentException("같은 내용의 이체가 이미 접수되어 처리 중입니다.");
        }
        if (existing.getAmount() != request.amount()
                || !existing.getFromAccount().equals(request.fromAccount())
                || !existing.getToAccount().equals(request.toAccount())) {
            throw new IllegalArgumentException("같은 이체 번호로 내용이 다른 요청입니다.");
        }
        return existing;
    }
}