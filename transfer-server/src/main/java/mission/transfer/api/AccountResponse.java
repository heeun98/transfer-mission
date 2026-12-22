package mission.transfer.api;

import mission.transfer.domain.Account;

public record AccountResponse(String accountNo, long balance) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getAccountNo(), account.getBalance());
    }
}