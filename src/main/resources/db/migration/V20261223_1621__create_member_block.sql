-- 회원 차단 (#322). 막은 방향마다 한 줄. 회원은 member 도메인 데이터라 id만 둔다

CREATE TABLE `member_block` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `blocker_id` bigint NOT NULL COMMENT 'member.id (막은 회원)',
  `blocked_id` bigint NOT NULL COMMENT 'member.id (막힌 회원)',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각 (차단한 시각)',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_member_block_blocker_blocked` (`blocker_id`, `blocked_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
