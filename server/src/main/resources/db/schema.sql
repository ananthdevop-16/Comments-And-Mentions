USE comments_mentions;

-- 1. App User
CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    display_name VARCHAR(150) NOT NULL,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    password_hash VARCHAR(255) NOT NULL,

    CONSTRAINT uk_user_username
        UNIQUE (username),

    CONSTRAINT chk_user_role
        CHECK (role IN ('USER', 'ADMIN'))
);


-- 2. Item
CREATE TABLE IF NOT EXISTS item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    type VARCHAR(30) NOT NULL,
    title VARCHAR(255) NOT NULL,

    CONSTRAINT uk_item_type_id
            UNIQUE (type, id)
);


-- 3. Comment
CREATE TABLE IF NOT EXISTS comment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    item_type VARCHAR(30) NOT NULL,
    item_id BIGINT NOT NULL,
    parent_id BIGINT NULL,
    root_id BIGINT NULL,
    author_id BIGINT NOT NULL,
    body VARCHAR(5000) NOT NULL,

    created_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    edited_at DATETIME(6) NULL,

    deleted BOOLEAN NOT NULL DEFAULT FALSE,

    last_activity_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT fk_comment_item
        FOREIGN KEY (item_type, item_id)
        REFERENCES item(type, id),

    CONSTRAINT fk_comment_parent
        FOREIGN KEY (parent_id)
        REFERENCES comment(id),

    CONSTRAINT fk_comment_root
        FOREIGN KEY (root_id)
        REFERENCES comment(id),

    CONSTRAINT fk_comment_author
        FOREIGN KEY (author_id)
        REFERENCES app_user(id),

    INDEX idx_comment_item_activity (
        item_type,
        item_id,
        parent_id,
        last_activity_at
    ),

    INDEX idx_comment_root_created (
        root_id,
        created_at
    )
);


-- 4. Mention
CREATE TABLE IF NOT EXISTS mention (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    comment_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,

    CONSTRAINT fk_mention_comment
        FOREIGN KEY (comment_id)
        REFERENCES comment(id),

    CONSTRAINT fk_mention_user
        FOREIGN KEY (user_id)
        REFERENCES app_user(id),

    CONSTRAINT uk_mention_comment_user
        UNIQUE (comment_id, user_id)
);


-- 5. Notification
CREATE TABLE IF NOT EXISTS notification (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    comment_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,

    channel VARCHAR(20) NOT NULL DEFAULT 'EMAIL',
    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED',

    attempts INT NOT NULL DEFAULT 0,
    last_error TEXT NULL,

    created_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    updated_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    sent_at DATETIME(6) NULL,

    CONSTRAINT fk_notification_comment
        FOREIGN KEY (comment_id)
        REFERENCES comment(id),

    CONSTRAINT fk_notification_user
        FOREIGN KEY (user_id)
        REFERENCES app_user(id),

    CONSTRAINT uk_notification_comment_user_channel
        UNIQUE (comment_id, user_id, channel),

    CONSTRAINT chk_notification_status
        CHECK (status IN ('QUEUED', 'SENT', 'FAILED')),

    CONSTRAINT chk_notification_channel
        CHECK (channel IN ('EMAIL')),

    CONSTRAINT chk_notification_attempts
        CHECK (attempts BETWEEN 0 AND 3),

    INDEX idx_notification_user_created (
        user_id,
        created_at
    ),

    INDEX idx_notification_status_created (
        status,
        created_at
    ),

    INDEX idx_notification_created (
        created_at
    ),

    INDEX idx_notification_status_updated (
        status,
        updated_at
    )
);


-- 6. Notification Template
CREATE TABLE IF NOT EXISTS notification_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    body TEXT NOT NULL,

    CONSTRAINT uk_template_name
        UNIQUE (name)
);

-- 7. Comment request idempotency
CREATE TABLE IF NOT EXISTS idempotency_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    response_body JSON,
    response_status INT,
    created_at TIMESTAMP(6) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    UNIQUE KEY uk_user_idempotency_key (user_id, idempotency_key),
    INDEX idx_idempotency_expiry (expires_at)
);
