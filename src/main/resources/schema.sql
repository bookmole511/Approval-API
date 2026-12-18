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
