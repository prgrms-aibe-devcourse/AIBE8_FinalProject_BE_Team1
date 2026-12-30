UPDATE `source`
SET
    `collect_cron` = '0 0 7,19 * * *',
    `updated_at` = CURRENT_TIMESTAMP
WHERE `collector_key` IN ('NEWSDATA', 'SARAMIN');
