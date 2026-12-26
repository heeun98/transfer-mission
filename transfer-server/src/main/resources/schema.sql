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
    -- 미확정이면 1, 확정되면 NULL. 아래 유니크와 묶여 "같은 내용의 미확정 이체는 동시에 하나"를 강제한다
    -- (NULL은 유니크 검사에서 제외되므로 확정된 이체는 몇 건이든 쌓일 수 있다)
    active_flag  TINYINT GENERATED ALWAYS AS (IF(status IN ('DEPOSITING', 'PENDING'), 1, NULL)) STORED,
    UNIQUE KEY uk_transfer_transfer_id (transfer_id),
    UNIQUE KEY uk_transfer_active_intent (from_account, to_account, amount, active_flag)
);
