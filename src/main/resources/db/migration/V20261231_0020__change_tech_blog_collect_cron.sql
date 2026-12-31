UPDATE `source`
SET
    `collect_cron` = '0 0 9,12,15,17 * * *',
    `updated_at` = CURRENT_TIMESTAMP
WHERE `domain` = 'TECH_BLOG';
