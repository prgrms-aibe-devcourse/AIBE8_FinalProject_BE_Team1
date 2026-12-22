-- GeekNews 글 키워드 태그 (#280). 테크 피드 구독 모아 보기에서 쓴다.
-- 글은 collect 도메인의 article에 있다. collect가 글을 지울 때 막히지 않게 FK는 걸지 않는다
CREATE TABLE `geeknews_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `article_id` bigint NOT NULL COMMENT 'article.id',
  `keyword_id` bigint NOT NULL COMMENT 'keyword.id',
  `published_at` datetime(6) NOT NULL COMMENT '글 발행 시각. 7일 정리 기준',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_geeknews_tag_keyword_article` (`keyword_id`, `article_id`),
  KEY `idx_geeknews_tag_published_at` (`published_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
