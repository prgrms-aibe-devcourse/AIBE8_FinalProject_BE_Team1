-- Hacker News 채용 글 (#165). 사람인 공고(job_posting)와 달리 경력 · 직군 · 지역이 없어 따로 둔다 (POL-JOB-18)
CREATE TABLE `hn_job_posting` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `hn_id` bigint NOT NULL COMMENT 'HN 글 번호',
  `title` varchar(255) NOT NULL COMMENT '제목',
  `link` varchar(1000) NOT NULL COMMENT '원문 링크. 없으면 HN 글 주소',
  `posted_at` datetime(6) NOT NULL COMMENT 'HN에 올린 시각 (Asia/Seoul)',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hn_job_posting_hn_id` (`hn_id`),
  KEY `idx_hn_job_posting_posted_at` (`posted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
