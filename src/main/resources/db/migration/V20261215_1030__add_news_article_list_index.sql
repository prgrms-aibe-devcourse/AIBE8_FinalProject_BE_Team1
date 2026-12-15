-- 카테고리 기사 목록 (#145). 블록, 대표 기사로 거르고 발행 시각 최신순으로 읽는다
CREATE INDEX `idx_news_article_list` ON `news_article` (`block`, `is_representative`, `published_at`);
