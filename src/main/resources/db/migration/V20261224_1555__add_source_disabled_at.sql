ALTER TABLE `source`
  ADD COLUMN `disabled_at` datetime(6) DEFAULT NULL COMMENT '끈 시각. 켜져 있거나 모르면 NULL';

-- DB 시간대와 관계없이 서버가 쓰는 한국 시각으로 넣는다
UPDATE `source`
SET
    `enabled` = 0,
    `disabled_at` = UTC_TIMESTAMP(6) + INTERVAL 9 HOUR,
    `updated_at` = UTC_TIMESTAMP(6) + INTERVAL 9 HOUR
WHERE `name` = '우아한형제들';
