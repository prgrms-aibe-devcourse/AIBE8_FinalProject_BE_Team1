-- 오목 대전 결과 (#271). 판은 Redis에만 있다가 끝나면 사라져서, 전적을 세려고 끝난 판을 한 줄씩 남긴다.
-- 회원은 member 도메인 데이터라 id만 둔다
CREATE TABLE `game_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `game_id` varchar(36) NOT NULL COMMENT '오목 판 번호',
  `black_member_id` bigint NOT NULL COMMENT 'member.id (흑)',
  `white_member_id` bigint NOT NULL COMMENT 'member.id (백)',
  `status` varchar(20) NOT NULL COMMENT '결과 (BLACK_WIN, WHITE_WIN, DRAW)',
  `move_count` int NOT NULL COMMENT '판에 남은 수',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각 (판이 끝난 시각)',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_game_record_game_id` (`game_id`),
  KEY `idx_game_record_black_member` (`black_member_id`),
  KEY `idx_game_record_white_member` (`white_member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
