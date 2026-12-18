CREATE INDEX `idx_collect_log_last_success` ON `collect_log` (`source_id`, `status`, `started_at`);
