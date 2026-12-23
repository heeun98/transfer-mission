package mission.transfer.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    List<Transfer> findByTransferId(String transferId);

    Optional<Transfer> findFirstByTransferId(String transferId);
}
