CREATE TABLE `job_posting_stack` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `job_posting_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `stack` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_job_posting_stack_posting_stack` (`job_posting_id`,`stack`),
  CONSTRAINT `fk_job_posting_stack_job_posting` FOREIGN KEY (`job_posting_id`) REFERENCES `job_posting` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
