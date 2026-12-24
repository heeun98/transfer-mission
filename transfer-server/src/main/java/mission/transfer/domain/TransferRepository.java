package mission.transfer.domain;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    List<Transfer> findByTransferId(String transferId);

    Optional<Transfer> findFirstByTransferId(String transferId);

    List<Transfer> findByStatusInAndCreatedAtBefore(Collection<TransferStatus> statuses, LocalDateTime cutoff);

    // 조건부 상태 전이. 갱신 건수가 1인 호출자만 해당 전이를 선점한 것이다.
    // 끝난 상태(COMPLETED/FAILED)는 from에 포함되지 않으므로 다시 바뀌지 않는다
    @Modifying
    @Query("UPDATE Transfer t SET t.status = :to WHERE t.id = :id AND t.status IN :from")
    int transition(@Param("id") Long id,
                   @Param("from") Collection<TransferStatus> from,
                   @Param("to") TransferStatus to);
}