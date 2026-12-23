-- 혼자 하는 미니게임(HTTP 상태 코드·포트 번호 퀴즈, 지뢰찾기)의 회원별 최고 기록. 랭킹 없이 내 기록만 본다
-- 판마다 남기지 않고 게임마다 한 줄에 최고 기록과 플레이 수만 둔다. 회원은 member 도메인 데이터라 id만 둔다
CREATE TABLE `arcade_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT 'member.id',
  `game` varchar(30) NOT NULL COMMENT '게임 (HTTP_STATUS, PORT, MINESWEEPER_BEGINNER, MINESWEEPER_INTERMEDIATE, MINESWEEPER_EXPERT)',
  `play_count` int NOT NULL DEFAULT 0 COMMENT '끝낸 판 수',
  `best_score` int NULL COMMENT '최고 기록의 점수 (퀴즈는 맞힌 문제 수, 지뢰찾기는 연 칸 수). 끝낸 판이 없으면 null',
  `best_elapsed_ms` bigint NULL COMMENT '최고 기록에 걸린 시간(ms)',
  `best_played_at` datetime(6) NULL COMMENT '최고 기록을 세운 시각',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_arcade_record_member_game` (`member_id`, `game`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
