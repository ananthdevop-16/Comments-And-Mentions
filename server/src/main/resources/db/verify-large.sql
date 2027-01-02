-- Read-only checks for the initial bulk snapshot.
SELECT (SELECT COUNT(*) FROM app_user) AS users,
       (SELECT COUNT(*) FROM item) AS tasks,
       COUNT(DISTINCT item_id) AS populated_tasks,
       COUNT(*) AS comments, SUM(parent_id IS NULL) AS roots,
       SUM(parent_id IS NOT NULL) AS replies,
       (SELECT COUNT(*) FROM mention) AS mentions,
       (SELECT COUNT(*) FROM notification) AS notifications
FROM comment;

SELECT status, COUNT(*) AS total FROM notification GROUP BY status;
SELECT COUNT(*) AS wide_replies FROM comment WHERE parent_id = 1;
WITH RECURSIVE depths AS (
    SELECT id, id AS thread_id, 0 AS depth FROM comment WHERE parent_id IS NULL
    UNION ALL
    SELECT c.id, d.thread_id, d.depth + 1 FROM depths d JOIN comment c ON c.parent_id = d.id
)
SELECT COUNT(*) AS reachable, MAX(depth) AS max_depth,
       COUNT(DISTINCT IF(depth = 500, thread_id, NULL)) AS deep_threads,
       SUM(NOT (c.root_id <=> NULLIF(d.thread_id, d.id)) OR c.item_id <> root.item_id
           OR c.created_at > root.last_activity_at) AS invalid_threads
FROM depths d JOIN comment c ON c.id = d.id JOIN comment root ON root.id = d.thread_id;

SELECT COUNT(*) AS invalid_notifications
FROM notification n
JOIN comment c ON c.id = n.comment_id
JOIN app_user u ON u.id = n.user_id
LEFT JOIN mention m ON m.comment_id = n.comment_id AND m.user_id = n.user_id
WHERE m.id IS NULL OR n.user_id = c.author_id OR n.status = 'QUEUED'
   OR NOT REGEXP_LIKE(c.body, CONCAT('@', u.username, '( |$)'))
   OR (n.status = 'SENT') <> (n.sent_at IS NOT NULL);
