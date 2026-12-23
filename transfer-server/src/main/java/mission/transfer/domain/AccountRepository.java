package mission.transfer.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, String> {

    // 읽고 계산해서 덮어쓰면 동시 이체에서 갱신이 유실된다. 계산을 DB에 맡겨 원자적으로 바꾼다
    @Modifying
    @Query("UPDATE Account a SET a.balance = a.balance - :amount "
            + "WHERE a.accountNo = :accountNo AND a.balance >= :amount")
    int withdraw(@Param("accountNo") String accountNo, @Param("amount") long amount);

    @Modifying
    @Query("UPDATE Account a SET a.balance = a.balance + :amount WHERE a.accountNo = :accountNo")
    int deposit(@Param("accountNo") String accountNo, @Param("amount") long amount);
}