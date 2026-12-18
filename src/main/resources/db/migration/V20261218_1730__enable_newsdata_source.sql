UPDATE `source`
SET
    `enabled` = 1,
    `updated_at` = CURRENT_TIMESTAMP
WHERE `collector_key` = 'NEWSDATA';
