package mission.transfer.application;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferRepository;
import mission.transfer.infra.BankClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 결과를 모르는 채 남은 이체(PENDING, 버려진 DEPOSITING)를 주기적으로 긁어
// 은행 입금 내역과 대조해 COMPLETED/FAILED로 끝낸다. 조회만 하고, 입금 요청은 다시 보내지 않는다
@Component
public class TransferChecker {

    private static final Logger log = LoggerFactory.getLogger(TransferChecker.class);

    private final TransferRepository transferRepository;
    private final TransferProcessor transferProcessor;
    private final BankClient bankClient;
    private final Duration confirmAfter;

    public TransferChecker(
            TransferRepository transferRepository,
            TransferProcessor transferProcessor,
            BankClient bankClient,
            @Value("${transfer.confirm-after}") Duration confirmAfter
    ) {
        this.transferRepository = transferRepository;
        this.transferProcessor = transferProcessor;
        this.bankClient = bankClient;
        this.confirmAfter = confirmAfter;
    }

    @Scheduled(fixedDelayString = "${transfer.check-period}")
    public void check() {
        // confirm-after(10초) = 요청이 은행에 도달할 수 있는 상한 3초(connect 1 + read 2)
        //                      + 은행 최악 처리 5초(전제) + 여유 2초.
        // 이 시간이 지난 뒤의 조회 0건만 "영원히 없음"으로 믿을 수 있다.
        // 은행이 5초를 넘겨 처리하는 날이 오면 이 전제부터 다시 세워야 한다
        LocalDateTime cutoff = LocalDateTime.now().minus(confirmAfter);
        List<Transfer> targets =
                transferRepository.findByStatusInAndCreatedAtBefore(TransferProcessor.UNFINISHED, cutoff);

        for (Transfer transfer : targets) {
            try {
                resolve(transfer);
            } catch (Exception e) {
                log.warn("미확정 이체 확인 중 오류. 다음 주기에 다시 시도한다. transferId={}",
                        transfer.getTransferId(), e);
            }
        }
    }

    private void resolve(Transfer transfer) {
        Optional<Boolean> deposited = bankClient.findDeposited(transfer.getTransferId());
        if (deposited.isEmpty()) {
            // 은행 조회 자체가 실패 — 멈추지 않고 다음 주기에 재시도한다 (조회는 부작용이 없다)
            log.warn("은행 입금 조회 실패. 다음 주기에 다시 시도한다. transferId={}", transfer.getTransferId());
            return;
        }
        if (deposited.get()) {
            transferProcessor.confirmCompleted(transfer.getId());
            log.info("미확정 이체를 완료로 확정. transferId={}", transfer.getTransferId());
        } else {
            transferProcessor.confirmFailed(transfer.getId());
            log.info("미확정 이체를 실패로 확정하고 환불. transferId={}", transfer.getTransferId());
        }
    }
}