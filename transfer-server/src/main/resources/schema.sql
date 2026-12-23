CREATE TABLE IF NOT EXISTS account (
    account_no VARCHAR(50) PRIMARY KEY,
    balance    BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS transfer (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    transfer_id  VARCHAR(50) NOT NULL,
    from_account VARCHAR(50) NOT NULL,
    to_account   VARCHAR(50) NOT NULL,
    amount       BIGINT      NOT NULL,
    status       VARCHAR(20) NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    UNIQUE KEY uk_transfer_transfer_id (transfer_id)
);
