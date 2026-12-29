package mission.bank;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BankController {

    private final List<Deposit> deposits = new CopyOnWriteArrayList<>();
    private final Map<String, BankTransferStatus> statuses = new ConcurrentHashMap<>();
    private BankMode mode = BankMode.NORMAL;
    private int remaining;

    @PostMapping("/bank/deposits")
    public ResponseEntity<Map<String, String>> deposit(@RequestBody Deposit deposit) throws InterruptedException {
        // 요청을 받는 순간부터 "처리 중"이다. 응답과 무관하게 상태는 조회로 노출된다
        statuses.put(deposit.transferId(), BankTransferStatus.PROCESSING);
        switch (nextMode()) {
            case NORMAL -> complete(deposit);
            case REJECT -> {
                statuses.put(deposit.transferId(), BankTransferStatus.FAILED);
                return ResponseEntity.unprocessableContent().body(Map.of("result", "REJECTED"));
            }
            case DEPOSIT_NO_RESPONSE -> {
                complete(deposit);
                Thread.sleep(5000);
            }
            case NO_DEPOSIT_NO_RESPONSE -> {
                Thread.sleep(5000);
                statuses.put(deposit.transferId(), BankTransferStatus.FAILED);
                return ResponseEntity.internalServerError().body(Map.of("result", "ERROR"));
            }
            case LATE_DEPOSIT -> {
                Thread.sleep(5000);
                complete(deposit);
            }
            case SLOW -> {
                Thread.sleep(1000);
                complete(deposit);
            }
        }
        return ResponseEntity.ok(Map.of("result", "DEPOSITED"));
    }

    // 이체 번호의 처리 상태 조회. 받은 적 없는 번호는 NOT_FOUND
    @GetMapping("/bank/transfers/{transferId}")
    public Map<String, Object> transferStatus(@PathVariable String transferId) {
        return Map.of(
                "transferId", transferId,
                "status", statuses.getOrDefault(transferId, BankTransferStatus.NOT_FOUND)
        );
    }

    @GetMapping("/bank/deposits")
    public List<Deposit> deposits(@RequestParam String transferId) {
        return deposits.stream().filter(d -> d.transferId().equals(transferId)).toList();
    }

    @GetMapping("/bank/accounts/{accountNo}")
    public Map<String, Object> account(@PathVariable String accountNo) {
        List<Deposit> received = deposits.stream().filter(d -> d.toAccount().equals(accountNo)).toList();
        return Map.of(
                "accountNo", accountNo,
                "depositCount", received.size(),
                "totalAmount", received.stream().mapToLong(Deposit::amount).sum()
        );
    }

    @PostMapping("/bank/mode")
    public synchronized Map<String, Object> changeMode(
            @RequestParam BankMode value,
            @RequestParam(defaultValue = "-1") int times
    ) {
        mode = value;
        remaining = times;
        return Map.of("mode", mode, "times", times);
    }

    private void complete(Deposit deposit) {
        deposits.add(deposit);
        statuses.put(deposit.transferId(), BankTransferStatus.DONE);
    }

    private synchronized BankMode nextMode() {
        BankMode current = mode;
        if (remaining > 0 && --remaining == 0) {
            mode = BankMode.NORMAL;
        }
        return current;
    }
}
