-- 자유게시판 댓글 (#379). 글이 지워지면 DB가 댓글도 지운다. 글이 지워지는 순간에 댓글이 달려도 주인 없는 댓글이 남지 않는다
CREATE TABLE `comment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `post_id` bigint NOT NULL COMMENT '댓글이 달린 글',
  `member_id` bigint NOT NULL COMMENT '작성자 member.id',
  `content` varchar(500) NOT NULL COMMENT '내용',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_comment_post` (`post_id`),
  KEY `idx_comment_member` (`member_id`),
  CONSTRAINT `fk_comment_post` FOREIGN KEY (`post_id`) REFERENCES `post` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
