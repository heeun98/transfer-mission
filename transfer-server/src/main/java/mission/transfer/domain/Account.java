package mission.transfer.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Account {

    @Id
    private String accountNo;

    private long balance;

    protected Account() {
    }

    public void withdraw(long amount) {
        if (balance < amount) {
            throw new IllegalArgumentException("잔액이 부족합니다.");
        }
        balance -= amount;
    }

    public void deposit(long amount) {
        balance += amount;
    }

    public String getAccountNo() {
        return accountNo;
    }

    public long getBalance() {
        return balance;
    }
}
