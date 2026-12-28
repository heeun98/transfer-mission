package mission.transfer.application;

import java.util.Optional;
import mission.transfer.domain.Account;
import mission.transfer.domain.AccountRepository;
import mission.transfer.domain.Transfer;
import mission.transfer.domain.TransferRepository;
import mission.transfer.domain.TransferStatus;
import mission.transfer.infra.BankClient;
import mission.transfer.infra.BankClient.DepositResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransferServiceTest {

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final TransferRepository transfers = mock(TransferRepository.class);
    private final BankClient bank = mock(BankClient.class);
    private final TransferService service = new TransferService(accounts, transfers, bank,
            new TransactionTemplate(mock(PlatformTransactionManager.class)));
    private final TransferRequest request = new TransferRequest("t1", "A", "B", 20000);

    @ParameterizedTest
    @CsvSource({"SUCCESS, COMPLETED, 0", "REJECTED, FAILED, 1", "UNKNOWN, DEPOSITING, 0"})
    void 명시적으로_거절된_송금만_환불한다(DepositResult result, TransferStatus status, int refunds) {
        Account account = mock(Account.class);
        when(accounts.findById("A")).thenReturn(Optional.of(account));
        Transfer pending = spy(new Transfer("t1", "A", "B", 20000));
        when(pending.getId()).thenReturn(1L);
        when(transfers.save(any())).thenReturn(pending);
        when(transfers.findById(1L)).thenReturn(Optional.of(pending));
        when(bank.deposit("t1", "B", 20000)).thenReturn(result);

        assertEquals(status, service.transfer(request).getStatus());

        verify(account).withdraw(20000);
        verify(account, times(refunds)).deposit(20000);
        verify(bank).deposit("t1", "B", 20000);
    }

    @Test
    void 출금에_실패하면_이체를_저장하거나_은행에_요청하지_않는다() {
        Account account = mock(Account.class);
        when(accounts.findById("A")).thenReturn(Optional.of(account));
        doThrow(IllegalArgumentException.class).when(account).withdraw(20000);

        assertThrows(IllegalArgumentException.class, () -> service.transfer(request));

        verifyNoInteractions(transfers, bank);
    }
}
