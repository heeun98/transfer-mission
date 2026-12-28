package mission.transfer.application;

import com.zaxxer.hikari.HikariDataSource;
import mission.transfer.infra.BankClient;
import mission.transfer.infra.BankClient.DepositResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@Testcontainers
@SpringBootTest(properties = "spring.datasource.hikari.maximum-pool-size=1")
class TransferTransactionTest {

    @Container
    static final MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", mysql::getJdbcUrl);
        properties.add("spring.datasource.username", mysql::getUsername);
        properties.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired TransferService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired HikariDataSource pool;
    @MockitoBean BankClient bank;

    private final TransferRequest request = new TransferRequest("t1", "A-1", "B", 20000);

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM transfer");
        jdbc.update("UPDATE account SET balance = 1000000 WHERE account_no = 'A-1'");
    }

    @Test
    @Transactional
    void 기존_트랜잭션에서_송금을_호출하면_처리_전에_거부한다() {
        assertThrows(IllegalTransactionStateException.class, () -> service.transfer(request));

        verifyNoInteractions(bank);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM transfer", Integer.class));
        assertEquals(1000000L, jdbc.queryForObject("SELECT balance FROM account WHERE account_no = 'A-1'", Long.class));
    }

    @ParameterizedTest
    @CsvSource({"SUCCESS, COMPLETED, 980000", "REJECTED, FAILED, 1000000", "UNKNOWN, DEPOSITING, 980000"})
    void 은행_호출_전에_커밋하고_연결을_반환한다(DepositResult result, String status, long balance) {
        when(bank.deposit("t1", "B", 20000)).thenAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals(0, pool.getHikariPoolMXBean().getActiveConnections());
            assertStored("DEPOSITING", 980000);
            return result;
        });

        assertEquals(status, service.transfer(request).getStatus().name());
        verify(bank).deposit("t1", "B", 20000);
        assertStored(status, balance);
    }

    @Test
    void 거절_상태_저장에_실패하면_환불도_롤백된다() {
        when(bank.deposit("t1", "B", 20000)).thenReturn(DepositResult.REJECTED);
        // FAILED 갱신만 막아 두 번째 트랜잭션에서 DB 오류를 발생시킨다.
        jdbc.execute("ALTER TABLE transfer ADD CONSTRAINT reject_update CHECK (status <> 'FAILED')");
        try {
            var error = assertThrows(DataAccessException.class, () -> service.transfer(request));
            assertTrue(error.getMostSpecificCause().getMessage().contains("reject_update"));
            assertStored("DEPOSITING", 980000);
        } finally {
            jdbc.execute("ALTER TABLE transfer DROP CHECK reject_update");
        }
    }

    private void assertStored(String status, long balance) {
        assertEquals(status, jdbc.queryForObject("SELECT status FROM transfer WHERE transfer_id = 't1'", String.class));
        assertEquals(balance, jdbc.queryForObject("SELECT balance FROM account WHERE account_no = 'A-1'", Long.class));
    }
}
