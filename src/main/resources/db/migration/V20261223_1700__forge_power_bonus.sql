-- 대장간: 계정 전투력 보너스 (일반 무기를 종류마다 처음 +20으로 만들면 오른다)

ALTER TABLE `forge_profile`
  ADD COLUMN `power_bonus` int NOT NULL DEFAULT 0 COMMENT '계정 전투력 보너스 (천분율). 일반 무기를 종류마다 처음 +20으로 만들 때 4씩' AFTER `defense_reward_today`;

-- 이미 일반 무기를 +20까지 키운 회원(도감 모습 4)에게도 보너스를 준다
UPDATE `forge_profile` p
JOIN (
  SELECT `member_id`, COUNT(*) AS `mastered`
  FROM `forge_discovery`
  WHERE `tier` = 4 AND `kind` IN (
  'GREATSWORD', 'WANDERER', 'RAPIER', 'SCIMITAR', 'GUARDSMAN',
  'WOODCUTTER', 'DWARF', 'NORTHMAN', 'MINER', 'CLEAVER',
  'OAK', 'APPRENTICE', 'SHEPHERD', 'PILGRIM', 'TOTEM',
  'HUNTER', 'MILITIA', 'YEOMAN', 'HORSEBOW', 'BAMBOO',
  'THIEF', 'SKINNER', 'STILETTO', 'KRIS', 'PARRY')
  GROUP BY `member_id`
) d ON d.`member_id` = p.`member_id`
SET p.`power_bonus` = d.`mastered` * 4;
