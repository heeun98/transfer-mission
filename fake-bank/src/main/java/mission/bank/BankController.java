package mission.bank;

import java.util.List;
import java.util.Map;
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
    private BankMode mode = BankMode.NORMAL;
    private int remaining;

    @PostMapping("/bank/deposits")
    public ResponseEntity<Map<String, String>> deposit(@RequestBody Deposit deposit) throws InterruptedException {
        switch (nextMode()) {
            case NORMAL -> deposits.add(deposit);
            case REJECT -> {
                return ResponseEntity.unprocessableContent().body(Map.of("result", "REJECTED"));
            }
            case DEPOSIT_NO_RESPONSE -> {
                deposits.add(deposit);
                Thread.sleep(5000);
            }
            case NO_DEPOSIT_NO_RESPONSE -> {
                Thread.sleep(5000);
                return ResponseEntity.internalServerError().body(Map.of("result", "ERROR"));
            }
            case LATE_DEPOSIT -> {
                Thread.sleep(5000);
                deposits.add(deposit);
            }
            case SLOW -> {
                Thread.sleep(1000);
                deposits.add(deposit);
            }
        }
        return ResponseEntity.ok(Map.of("result", "DEPOSITED"));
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

    private synchronized BankMode nextMode() {
        BankMode current = mode;
        if (remaining > 0 && --remaining == 0) {
            mode = BankMode.NORMAL;
        }
        return current;
    }
}
