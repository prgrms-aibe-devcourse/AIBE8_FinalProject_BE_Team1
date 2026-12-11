-- 처음 테이블 전체 (#131). 엔티티로 빈 MySQL에 만든 뒤 mysqldump --no-data로 뽑았다
-- 테이블이 이름순이라 외래 키가 아직 없는 테이블을 가리킬 수 있어 검사를 잠시 끈다
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `article` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `published_at` datetime(6) NOT NULL,
  `source_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `guid` varchar(500) NOT NULL,
  `title` varchar(500) NOT NULL,
  `link` varchar(1000) NOT NULL,
  `summary` varchar(1000) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_source_guid` (`source_id`,`guid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `article_category` (
  `article_id` bigint NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `category` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_category_category_article` (`category`,`article_id`),
  KEY `FKmpmg53n2tm66hv5mha8yvghns` (`article_id`),
  CONSTRAINT `FKmpmg53n2tm66hv5mha8yvghns` FOREIGN KEY (`article_id`) REFERENCES `news_article` (`article_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `collect_log` (
  `call_count` int DEFAULT NULL,
  `duplicate_count` int NOT NULL,
  `saved_count` int NOT NULL,
  `skipped_count` int NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `finished_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `source_id` bigint NOT NULL,
  `started_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `error_message` varchar(255) DEFAULT NULL,
  `status` varchar(20) NOT NULL,
  `trigger_type` varchar(20) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `hn_item` (
  `top_rank` int DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `hn_id` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `posted_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `discussion_link` varchar(100) NOT NULL,
  `link` varchar(1000) NOT NULL,
  `title` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK5xqh3499oxa85i8jeooxddpf4` (`hn_id`),
  KEY `idx_hn_item_top_rank` (`top_rank`),
  KEY `idx_hn_item_posted_at` (`posted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `job_posting` (
  `created_at` datetime(6) NOT NULL,
  `deadline` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `last_seen_at` datetime(6) NOT NULL,
  `source_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `external_id` varchar(50) NOT NULL,
  `company_name` varchar(100) NOT NULL,
  `url` varchar(500) NOT NULL,
  `title` varchar(255) NOT NULL,
  `experience_level` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_job_posting_source_external` (`source_id`,`external_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `job_posting_category` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `job_posting_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `category` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_job_posting_category_posting_category` (`job_posting_id`,`category`),
  CONSTRAINT `FK8rm1d5wl1wbtgfaaughvmdbwj` FOREIGN KEY (`job_posting_id`) REFERENCES `job_posting` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `job_posting_region` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `job_posting_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `region` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_job_posting_region_posting_region` (`job_posting_id`,`region`),
  CONSTRAINT `FKff5j6mo80o9dxfrmv14sctewy` FOREIGN KEY (`job_posting_id`) REFERENCES `job_posting` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `keyword` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `display_word` varchar(50) NOT NULL,
  `normalized_word` varchar(50) NOT NULL,
  `category` varchar(20) NOT NULL,
  `type` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_keyword_normalized_word` (`normalized_word`)
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `keyword_alias` (
  `keyword_id` bigint NOT NULL,
  `alias` varchar(50) NOT NULL,
  UNIQUE KEY `uk_keyword_alias_alias` (`alias`),
  KEY `FKtg7m8l7tdm81mk3yu1ln4hee2` (`keyword_id`),
  CONSTRAINT `FKtg7m8l7tdm81mk3yu1ln4hee2` FOREIGN KEY (`keyword_id`) REFERENCES `keyword` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `member` (
  `login_fail_count` int NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `deleted_at` datetime(6) DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `locked_until` datetime(6) DEFAULT NULL,
  `nickname_updated_at` datetime(6) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `friend_code` varchar(10) NOT NULL,
  `nickname` varchar(10) DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  `google_id` varchar(255) DEFAULT NULL,
  `password` varchar(255) DEFAULT NULL,
  `role` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6gt0w1dx3k441ludai12dir2v` (`friend_code`),
  UNIQUE KEY `UKhh9kg6jti4n1eoiertn2k6qsc` (`nickname`),
  UNIQUE KEY `UKmbmcqelty0fbrvxp1q58dn57t` (`email`),
  UNIQUE KEY `UKoomxul8e398rr5bd9ora55l18` (`google_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `news_article` (
  `is_representative` bit(1) NOT NULL,
  `article_id` bigint NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `event_id` bigint DEFAULT NULL,
  `published_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `publisher_name` varchar(100) NOT NULL,
  `publisher_domain` varchar(255) NOT NULL,
  `block` varchar(20) NOT NULL,
  PRIMARY KEY (`article_id`),
  KEY `FK5p5hdiweb9kkpdwj55ob7mogs` (`event_id`),
  CONSTRAINT `FK5p5hdiweb9kkpdwj55ob7mogs` FOREIGN KEY (`event_id`) REFERENCES `news_event` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `news_event` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `rep_nouns` varchar(500) NOT NULL,
  `block` varchar(20) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `news_tag` (
  `article_id` bigint NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `keyword_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_news_tag_keyword_article` (`keyword_id`,`article_id`),
  KEY `FKecoctra8hho68t5w3sjsf515v` (`article_id`),
  CONSTRAINT `FKecoctra8hho68t5w3sjsf515v` FOREIGN KEY (`article_id`) REFERENCES `news_article` (`article_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `source` (
  `daily_limit` int DEFAULT NULL,
  `enabled` bit(1) NOT NULL,
  `summary_max_length` int DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `updated_at` datetime(6) NOT NULL,
  `collector_key` varchar(30) DEFAULT NULL,
  `collect_cron` varchar(50) NOT NULL,
  `name` varchar(100) NOT NULL,
  `url` varchar(500) NOT NULL,
  `domain` varchar(20) NOT NULL,
  `format` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK1p6mui6tjwhjf3no951m3cfqi` (`url`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `subscription` (
  `created_at` datetime(6) NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `keyword_id` bigint NOT NULL,
  `member_id` bigint NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_subscription_member_keyword` (`member_id`,`keyword_id`),
  KEY `FKcecx8jcy1fg36gqo0a0stpxij` (`keyword_id`),
  CONSTRAINT `FKcecx8jcy1fg36gqo0a0stpxij` FOREIGN KEY (`keyword_id`) REFERENCES `keyword` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET FOREIGN_KEY_CHECKS = 1;
