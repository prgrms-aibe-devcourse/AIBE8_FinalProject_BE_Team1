-- Hacker News 글 키워드 태그 (#196). 테크 피드 구독 모아 보기에서 쓴다. 뉴스의 news_tag와 같은 모양이다
CREATE TABLE `hn_item_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `hn_item_id` bigint NOT NULL COMMENT 'hn_item.id',
  `keyword_id` bigint NOT NULL COMMENT 'keyword.id',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hn_item_tag_keyword_hn_item` (`keyword_id`, `hn_item_id`),
  KEY `idx_hn_item_tag_hn_item` (`hn_item_id`),
  CONSTRAINT `fk_hn_item_tag_hn_item` FOREIGN KEY (`hn_item_id`) REFERENCES `hn_item` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
