-- 오목 승수 랭킹 (#281). game_record는 오목 전용이라 이름을 omok_record로 바꾼다 (대장간은 따로 forge_ 테이블을 둔다)
RENAME TABLE `game_record` TO `omok_record`;

ALTER TABLE `omok_record`
  RENAME INDEX `uk_game_record_game_id` TO `uk_omok_record_game_id`,
  RENAME INDEX `idx_game_record_black_member` TO `idx_omok_record_black_member`,
  RENAME INDEX `idx_game_record_white_member` TO `idx_omok_record_white_member`;

-- 회원별 승·패·무. 랭킹을 매번 기록 전체에서 세지 않으려고 판이 끝날 때 omok_record와 같이 올린다
-- 회원은 member 도메인 데이터라 id만 둔다
CREATE TABLE `omok_stat` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT 'member.id',
  `win_count` int NOT NULL DEFAULT 0 COMMENT '승 수',
  `lose_count` int NOT NULL DEFAULT 0 COMMENT '패 수',
  `draw_count` int NOT NULL DEFAULT 0 COMMENT '무승부 수',
  `win_reached_at` datetime(6) NULL COMMENT '지금 승 수에 오른 시각. 승 수·승률이 같으면 먼저 오른 사람이 위',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_omok_stat_member` (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 지금까지 쌓인 기록으로 처음 값을 채운다. 흑·백 자리를 한 사람 입장으로 펼쳐서 센다
INSERT INTO `omok_stat` (`member_id`, `win_count`, `lose_count`, `draw_count`, `win_reached_at`, `created_at`, `updated_at`)
SELECT g.`member_id`,
       SUM(g.`won`),
       SUM(g.`lost`),
       SUM(g.`drew`),
       MAX(CASE WHEN g.`won` = 1 THEN g.`ended_at` END),
       MIN(g.`ended_at`),
       MAX(g.`ended_at`)
FROM (
  SELECT `black_member_id` AS `member_id`,
         `status` = 'BLACK_WIN' AS `won`, `status` = 'WHITE_WIN' AS `lost`, `status` = 'DRAW' AS `drew`,
         `created_at` AS `ended_at`
  FROM `omok_record`
  UNION ALL
  SELECT `white_member_id`,
         `status` = 'WHITE_WIN', `status` = 'BLACK_WIN', `status` = 'DRAW',
         `created_at`
  FROM `omok_record`
) g
GROUP BY g.`member_id`;
