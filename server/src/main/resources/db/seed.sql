USE comments_mentions;

START TRANSACTION;

-- Optional: set @seed_<username>_hash to an individual BCrypt hash in
-- this MySQL session before sourcing the file. An unset hash disables
-- password login for that sample account without shipping a default secret.
-- Sample users
INSERT INTO app_user (
    username,
    display_name,
    email,
    role,
    password_hash
)
VALUES
    ('ananth', 'Ananth', 'ananth@example.com', 'USER', COALESCE(@seed_ananth_hash, '!')),
    ('ravi', 'Ravi Kumar', 'ravi@example.com', 'USER', COALESCE(@seed_ravi_hash, '!')),
    ('meena', 'Meena', 'meena@example.com', 'USER', COALESCE(@seed_meena_hash, '!')),
    ('kumar', 'Kumar', 'kumar@example.com', 'USER', COALESCE(@seed_kumar_hash, '!')),
    ('admin', 'Administrator', 'admin@example.com', 'ADMIN', COALESCE(@seed_admin_hash, '!'));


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