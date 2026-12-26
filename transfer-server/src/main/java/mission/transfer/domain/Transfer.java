package mission.transfer.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;

// 이체 이력 테이블.
// 주의: DB에는 이 엔티티에 없는 생성 컬럼 active_flag가 있다(schema.sql).
// status가 미확정(DEPOSITING·PENDING)이면 1, 확정되면 NULL로 DB가 스스로 계산하며,
// (from_account, to_account, amount, active_flag) 유니크와 묶여 따닥(5단계)을 차단한다.
// status만 바꾸면 flag는 항상 따라오므로, 어떤 경로(JPA·벌크 쿼리·수동 SQL)로 바꿔도 안전하다.
@Entity
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String transferId;

    private String fromAccount;

    private String toAccount;

    private long amount;

    @Enumerated(EnumType.STRING)
    private TransferStatus status;

    private LocalDateTime createdAt;

    protected Transfer() {
    }

    public Transfer(String transferId, String fromAccount, String toAccount, long amount) {
        this.transferId = transferId;
        this.fromAccount = fromAccount;
        this.toAccount = toAccount;
        this.amount = amount;
        this.status = TransferStatus.DEPOSITING;
        this.createdAt = LocalDateTime.now();
    }

    public void complete() {
        this.status = TransferStatus.COMPLETED;
    }

    public void fail() {
        this.status = TransferStatus.FAILED;
    }

    public void
    pend() {
        this.status = TransferStatus.PENDING;
    }

    public Long getId() {
        return id;
    }

    public String getTransferId() {
        return transferId;
    }

    public String getFromAccount() {
        return fromAccount;
    }

    public String getToAccount() {
        return toAccount;
    }

    public long getAmount() {
        return amount;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
