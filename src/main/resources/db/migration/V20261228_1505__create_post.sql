-- 자유게시판 글 (#378). 회원은 member 도메인 데이터라 id만 둔다. 닉네임은 저장하지 않고 member에서 가져온다
CREATE TABLE `post` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT '작성자 member.id',
  `title` varchar(100) NOT NULL COMMENT '제목',
  `content` text NOT NULL COMMENT '내용 (5000자까지)',
  `source_url` varchar(500) DEFAULT NULL COMMENT '다른 글을 소개할 때 출처 링크',
  `view_count` int NOT NULL DEFAULT 0 COMMENT '조회수',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_post_member` (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 글 목록에서 나를 막은 회원을 찾을 때 쓴다. 기존 unique 키는 blocker_id로 시작해 blocked_id만으로는 못 찾는다
ALTER TABLE `member_block` ADD KEY `idx_member_block_blocked` (`blocked_id`);
