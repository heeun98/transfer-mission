package mission.transfer.api;

import java.util.List;
import java.util.Map;
import mission.transfer.application.DuplicateIntentException;
import mission.transfer.application.TransferRequest;
import mission.transfer.application.TransferService;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferStatus;
import org.springframework.http.HttpStatus;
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
    public AccountResponse account(@PathVariable String accountNo) {
        return AccountResponse.from(transferService.getAccount(accountNo));
    }

    @PostMapping("/transfers")
    public ResponseEntity<TransferResponse> transfer(@RequestBody TransferRequest request) {
        Transfer transfer = transferService.transfer(request);
        return httpStatusOf(transfer.getStatus()).body(TransferResponse.from(transfer));
    }

    @GetMapping("/transfers/{transferId}")
    public List<TransferResponse> transfers(@PathVariable String transferId) {
        return transferService.getTransfers(transferId).stream()
                .map(TransferResponse::from)
                .toList();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }

    @ExceptionHandler(DuplicateIntentException.class)
    public ResponseEntity<Map<String, String>> conflict(DuplicateIntentException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
    }

    private ResponseEntity.BodyBuilder httpStatusOf(TransferStatus status) {
        return switch (status) {
            case COMPLETED -> ResponseEntity.ok();
            case FAILED -> ResponseEntity.internalServerError();
            case PENDING, DEPOSITING -> ResponseEntity.accepted();
        };
    }
}