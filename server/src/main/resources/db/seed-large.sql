-- MySQL 8.4. Run via docker-compose.bulk.yml on a fresh volume.
-- Explicit IDs let replies refer to earlier rows without relying on AUTO_INCREMENT settings.
DELIMITER //
CREATE PROCEDURE load_bulk_comments()
BEGIN
    DECLARE batch_start INT DEFAULT 1;
    DECLARE anchor_time DATETIME DEFAULT UTC_TIMESTAMP() - INTERVAL 1 DAY;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    IF @@hostname <> 'comments-bulk' OR DATABASE() <> 'comments_mentions' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Use docker-compose.bulk.yml only';
    END IF;
    IF EXISTS (SELECT 1 FROM app_user) OR EXISTS (SELECT 1 FROM item)
       OR EXISTS (SELECT 1 FROM notification_template) OR EXISTS (SELECT 1 FROM idempotency_record) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Bulk loading requires an empty database';
    END IF;

    CREATE TEMPORARY TABLE bulk_rows (
        n INT PRIMARY KEY,
        thread_id INT NOT NULL,
        parent_num INT,
        author_num INT NOT NULL,
        recipient INT NOT NULL,
        posted DATETIME NOT NULL,
        INDEX (thread_id, posted)
    );
    START TRANSACTION;
    INSERT INTO bulk_rows (n, thread_id, parent_num, author_num, recipient, posted)
    WITH RECURSIVE digits(d) AS (
        SELECT 0 UNION ALL SELECT d + 1 FROM digits WHERE d < 9
    ), numbers AS (
        SELECT 1 + a.d + 10*b.d + 100*c.d + 1000*d.d + 10000*e.d + 100000*f.d AS n
        FROM digits a CROSS JOIN digits b CROSS JOIN digits c
        CROSS JOIN digits d CROSS JOIN digits e CROSS JOIN digits f
        WHERE f.d = 0 OR (f.d = 1 AND e.d = 0)
    ), threads AS (
        SELECT n, CASE
            WHEN n <= 30000 THEN n
            WHEN n <= 40000 THEN 1
            WHEN n <= 45000 THEN 2 + (n - 40001) DIV 500
            ELSE 12 + MOD(n - 45001, 29989)
        END AS root_num FROM numbers
    )
    SELECT n, root_num,
        CASE
            WHEN n <= 30000 THEN NULL
            WHEN n <= 40000 THEN 1
            WHEN n <= 45000 THEN IF(MOD(n - 40001, 500) = 0, root_num, n - 1)
            WHEN n <= 74989 THEN root_num
            ELSE n - 29989
        END,
        1 + MOD(n, 100), 1 + MOD(n + 17, 100),
        TIMESTAMPADD(SECOND, -MOD(root_num * 7919, 90 * 86400) +
            CASE
                WHEN n <= 30000 THEN 0
                WHEN n <= 40000 THEN n - 30000
                WHEN n <= 45000 THEN 1 + MOD(n - 40001, 500)
                ELSE 1 + (n - 45001) DIV 29989
            END, anchor_time)
    FROM threads ORDER BY n;

    INSERT INTO app_user (id, username, display_name, email, role, password_hash)
    SELECT n, CONCAT('bulk', n), CONCAT('Bulk User ', n), CONCAT('bulk', n, '@example.invalid'),
           IF(n = 1, 'ADMIN', 'USER'), '!'
    FROM bulk_rows WHERE n <= 100;
    INSERT INTO item (id, type, title)
    SELECT n, 'TASK', CONCAT('Bulk task ', n) FROM bulk_rows WHERE n <= 500;
    INSERT INTO notification_template (name, subject, body)
    VALUES ('MENTION_EMAIL', '{{author}} mentioned you on {{itemTitle}}', '{{snippet}} {{link}}');

    -- Insert parents before children, retaining all FK and uniqueness checks.
    WHILE batch_start <= 110000 DO
        INSERT INTO comment (id, item_type, item_id, parent_id, root_id, author_id,
                             body, created_at, last_activity_at)
        SELECT n, 'TASK', 1 + MOD(thread_id - 1, 500), parent_num, NULLIF(thread_id, n),
               author_num, CONCAT('Review update ', n, ' for @bulk', recipient,
                   IF(MOD(n, 11) = 0, CONCAT(' and @bulk', 1 + MOD(n + 37, 100)), '')),
               posted, posted
        FROM bulk_rows WHERE n BETWEEN batch_start AND batch_start + 4999 ORDER BY n;
        SET batch_start = batch_start + 5000;
    END WHILE;

    UPDATE comment c JOIN (
        SELECT thread_id, MAX(posted) AS latest FROM bulk_rows GROUP BY thread_id
    ) t ON c.id = t.thread_id SET c.last_activity_at = t.latest;

    INSERT INTO mention (id, comment_id, user_id)
    SELECT n, n, recipient FROM bulk_rows;
    INSERT INTO mention (id, comment_id, user_id)
    SELECT 110000 + n DIV 11, n, 1 + MOD(n + 37, 100) FROM bulk_rows WHERE MOD(n, 11) = 0;

    SET batch_start = 1;
    WHILE batch_start <= 120000 DO
        INSERT INTO notification (id, comment_id, user_id, channel, status, attempts,
                                  last_error, created_at, updated_at, sent_at)
        SELECT m.id, m.comment_id, m.user_id, 'EMAIL',
               IF(failed, 'FAILED', 'SENT'), IF(failed, 3, 0),
               IF(failed, 'Simulated SMTP timeout', NULL), b.posted,
               TIMESTAMPADD(SECOND, IF(failed, 61, 1), b.posted),
               IF(failed, NULL, TIMESTAMPADD(SECOND, 1, b.posted))
        FROM (SELECT id, comment_id, user_id, MOD(id + (id DIV 100), 10) = 0 AS failed
              FROM mention WHERE id BETWEEN batch_start AND batch_start + 4999) m
        JOIN bulk_rows b ON b.n = m.comment_id ORDER BY m.id;
        SET batch_start = batch_start + 5000;
    END WHILE;
    COMMIT;
    DROP TEMPORARY TABLE bulk_rows;
END//
DELIMITER ;
CALL load_bulk_comments();
DROP PROCEDURE load_bulk_comments;
