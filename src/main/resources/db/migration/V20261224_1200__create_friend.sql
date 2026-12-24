-- 친구 (#323). 한 쌍에 한 줄. 작은 회원 id를 항상 앞 칸에 넣는다. 회원은 member 도메인 데이터라 id만 둔다

CREATE TABLE `friend` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `low_member_id` bigint NOT NULL COMMENT 'member.id (둘 중 작은 id)',
  `high_member_id` bigint NOT NULL COMMENT 'member.id (둘 중 큰 id)',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각 (친구가 된 시각)',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_friend_low_high` (`low_member_id`, `high_member_id`),
  KEY `idx_friend_high` (`high_member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
