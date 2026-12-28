-- 자유게시판 글 사진 (#405). 사진 파일은 S3에 있다. 글이 지워지면 post_id만 비우고, 매일 도는 정리가 S3 파일과 함께 지운다
CREATE TABLE `post_image` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT '올린 회원 member.id',
  `post_id` bigint DEFAULT NULL COMMENT '붙은 글. 아직 붙지 않았거나 글에서 빠졌으면 NULL',
  `storage_key` varchar(100) NOT NULL COMMENT 'S3에서 파일을 찾는 이름',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '글에서 보일 순서',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_post_image_post` (`post_id`, `created_at`),
  KEY `idx_post_image_member` (`member_id`, `created_at`),
  CONSTRAINT `fk_post_image_post` FOREIGN KEY (`post_id`) REFERENCES `post` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
