-- 자유게시판 글 좋아요 (#380). 글이 지워지면 DB가 좋아요도 지운다
CREATE TABLE `post_like` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `post_id` bigint NOT NULL COMMENT '좋아요를 누른 글',
  `member_id` bigint NOT NULL COMMENT '누른 회원 member.id',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_post_like_post_member` (`post_id`, `member_id`),
  KEY `idx_post_like_member` (`member_id`),
  CONSTRAINT `fk_post_like_post` FOREIGN KEY (`post_id`) REFERENCES `post` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
