-- 오목 점수·티어·연승 (#303). 티어는 점수로 정해서 저장하지 않는다
ALTER TABLE `omok_stat`
  ADD COLUMN `score` int NOT NULL DEFAULT 1000 COMMENT '점수. 1000에서 시작, 승 +20 · 패 -15 · 무 0, 0 밑으로 안 내려감' AFTER `draw_count`,
  ADD COLUMN `win_streak` int NOT NULL DEFAULT 0 COMMENT '지금 연승. 지면 0, 무승부는 유지' AFTER `score`,
  ADD COLUMN `best_win_streak` int NOT NULL DEFAULT 0 COMMENT '최고 연승' AFTER `win_streak`;

-- 지금까지의 승·패로 점수를 채운다. 판 순서대로 0에서 멈추는 것까지 따지지 않고, 합계가 0 밑이면 0으로 둔다
UPDATE `omok_stat`
SET `score` = GREATEST(0, 1000 + `win_count` * 20 - `lose_count` * 15);

-- 연승은 판 순서대로 센다. 진 판마다 묶음 번호(grp)를 올려서, 같은 묶음의 승 수가 그 사이의 연승이다.
-- 마지막 묶음의 승 수가 지금 연승, 가장 큰 묶음의 승 수가 최고 연승이다. 무승부는 승도 패도 아니라 연승을 끊지 않는다
UPDATE `omok_stat` s
JOIN (
  SELECT r.`member_id`,
         MAX(CASE WHEN r.`grp` = r.`last_grp` THEN r.`wins` END) AS `win_streak`,
         MAX(r.`wins`) AS `best_win_streak`
  FROM (
    SELECT x.`member_id`, x.`grp`, SUM(x.`won`) AS `wins`,
           MAX(x.`grp`) OVER (PARTITION BY x.`member_id`) AS `last_grp`
    FROM (
      SELECT g.`member_id`, g.`won`,
             SUM(g.`lost`) OVER (PARTITION BY g.`member_id` ORDER BY g.`ended_at`, g.`record_id`) AS `grp`
      FROM (
        SELECT `id` AS `record_id`, `black_member_id` AS `member_id`,
               `status` = 'BLACK_WIN' AS `won`, `status` = 'WHITE_WIN' AS `lost`, `created_at` AS `ended_at`
        FROM `omok_record`
        UNION ALL
        SELECT `id`, `white_member_id`,
               `status` = 'WHITE_WIN', `status` = 'BLACK_WIN', `created_at`
        FROM `omok_record`
      ) g
    ) x
    GROUP BY x.`member_id`, x.`grp`
  ) r
  GROUP BY r.`member_id`
) t ON t.`member_id` = s.`member_id`
SET s.`win_streak` = t.`win_streak`,
    s.`best_win_streak` = t.`best_win_streak`;
