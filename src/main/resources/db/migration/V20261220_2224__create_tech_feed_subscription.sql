-- 테크 피드 키워드 구독 (#214). 뉴스 구독(subscription)과 따로 센다 (POL-FEED-19 · 23). 키워드는 keyword 도메인 데이터라 id만 둔다
CREATE TABLE `tech_feed_subscription` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT 'member.id',
  `keyword_id` bigint NOT NULL COMMENT 'keyword.id',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tech_feed_subscription_member_keyword` (`member_id`, `keyword_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
