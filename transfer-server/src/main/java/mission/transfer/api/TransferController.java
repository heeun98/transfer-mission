package mission.transfer.api;

import java.util.List;
import java.util.Map;
import mission.transfer.application.TransferRequest;
import mission.transfer.application.TransferService;
import mission.transfer.domain.Account;
import mission.transfer.domain.Transfer;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping("/accounts/{accountNo}")
    public Account account(@PathVariable String accountNo) {
        return transferService.getAccount(accountNo);
    }

    @PostMapping("/transfers")
    public ResponseEntity<Transfer> transfer(@RequestBody TransferRequest request) {
        Transfer transfer = transferService.transfer(request);
        return switch (transfer.getStatus()) {
            case FAILED -> ResponseEntity.internalServerError().body(transfer);
            case PENDING -> ResponseEntity.accepted().body(transfer);
            default -> ResponseEntity.ok(transfer);
        };
    }

    @GetMapping("/transfers/{transferId}")
    public List<Transfer> transfers(@PathVariable String transferId) {
        return transferService.getTransfers(transferId);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
}
