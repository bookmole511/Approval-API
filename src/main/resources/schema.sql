CREATE TABLE IF NOT EXISTS app_user (
    id VARCHAR(36) PRIMARY KEY,
    login_id VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS refresh_token (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_refresh_token_user
        FOREIGN KEY (user_id) REFERENCES app_user (id)
);

CREATE TABLE IF NOT EXISTS approval (
    id VARCHAR(36) PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    type VARCHAR(50) NOT NULL,
    amount BIGINT,
    status VARCHAR(20) NOT NULL,
    requester_id VARCHAR(36) NOT NULL,
    current_approver VARCHAR(36),
    comment VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS approval_approver (
    approval_id VARCHAR(36) NOT NULL,
    step_order INT NOT NULL,
    approver_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (approval_id, step_order),
    CONSTRAINT fk_approval_approver_approval
        FOREIGN KEY (approval_id) REFERENCES approval (id)
);

CREATE TABLE IF NOT EXISTS approval_history (
    id VARCHAR(36) PRIMARY KEY,
    approval_id VARCHAR(36) NOT NULL,
    actor_id VARCHAR(36) NOT NULL,
    action VARCHAR(20) NOT NULL,
    comment VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_approval_history_approval
        FOREIGN KEY (approval_id) REFERENCES approval (id)
);
