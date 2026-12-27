USE comments_mentions;

START TRANSACTION;

-- Sample users
INSERT INTO app_user (
    username,
    display_name,
    email,
    role
)
VALUES
    ('ananth', 'Ananth', 'ananth@example.com', 'USER'),
    ('ravi', 'Ravi Kumar', 'ravi@example.com', 'USER'),
    ('meena', 'Meena', 'meena@example.com', 'USER'),
    ('kumar', 'Kumar', 'kumar@example.com', 'USER'),
    ('admin', 'Administrator', 'admin@example.com', 'ADMIN');


-- Sample tasks
INSERT INTO item (type, title)
VALUES
    ('TASK', 'Fix payment calculation'),
    ('TASK', 'Implement authentication'),
    ('TASK', 'Update dashboard'),
    ('TASK', 'Optimize database queries'),
    ('TASK', 'Implement notification service');


-- Default email template
INSERT INTO notification_template (
    name,
    subject,
    body
)
VALUES (
    'MENTION_EMAIL',
    '{{author}} mentioned you in {{itemTitle}}',
    'Hello,

{{author}} mentioned you in {{itemTitle}}.

Comment:
{{snippet}}

View the comment:
{{link}}'
);

COMMIT;