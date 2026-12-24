CREATE TABLE `newsdata_collect_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `collect_log_id` bigint NOT NULL COMMENT 'collect_log.id',
  `category` varchar(20) NOT NULL COMMENT '카테고리',
  `fetched_count` int NOT NULL COMMENT '받은 기사 수',
  `saved_count` int NOT NULL COMMENT '새로 저장한 기사 수',
  `duplicate_count` int NOT NULL COMMENT '중복으로 버린 기사 수',
  `skipped_count` int NOT NULL COMMENT '중복이 아닌 이유로 제외한 기사 수',
  `used_credits` int NOT NULL COMMENT '쓴 크레딧',
  `stop_reason` varchar(50) NOT NULL COMMENT '수집을 멈춘 이유',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_newsdata_collect_detail_log_category` (`collect_log_id`, `category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
