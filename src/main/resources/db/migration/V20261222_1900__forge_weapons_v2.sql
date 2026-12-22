-- 무기 구성 v2 (#300). 서버 무기가 v1 18종에서 디자인 시안 v2 61종으로 바뀐다 (docs/forge/weapons.md)
-- v2에서는 무기마다 희귀도가 정해져 있다. v2에 없는 code이거나 희귀도가 맞지 않는 v1 무기는
-- 같은 종류·같은 희귀도의 v2 무기(시안 순서로 첫 번째)로 옮긴다. 희귀도·단계·전투력은 그대로 둔다

-- 무기
UPDATE `forge_weapon` SET `kind` = 'AZURE' WHERE `kind` = 'WANDERER' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'DAWN' WHERE `kind` = 'WANDERER' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'GREATSWORD' WHERE `kind` = 'MOONLIGHT' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'AZURE' WHERE `kind` = 'MOONLIGHT' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'DAWN' WHERE `kind` = 'MOONLIGHT' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'GREATSWORD' WHERE `kind` = 'ELVEN' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'AZURE' WHERE `kind` = 'ELVEN' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'DAWN' WHERE `kind` = 'ELVEN' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'GREATSWORD' WHERE `kind` = 'KNIGHT' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'AZURE' WHERE `kind` = 'KNIGHT' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'DAWN' WHERE `kind` = 'KNIGHT' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'GREATSWORD' WHERE `kind` = 'AZURE' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'DAWN' WHERE `kind` = 'AZURE' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'GREATSWORD' WHERE `kind` = 'PROMISE' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'AZURE' WHERE `kind` = 'PROMISE' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'DAWN' WHERE `kind` = 'PROMISE' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'FROST' WHERE `kind` = 'WOODCUTTER' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'MAGMA' WHERE `kind` = 'WOODCUTTER' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'FROST' WHERE `kind` = 'DWARF' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'MAGMA' WHERE `kind` = 'DWARF' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'WOODCUTTER' WHERE `kind` = 'NORTHERN' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'FROST' WHERE `kind` = 'NORTHERN' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'MAGMA' WHERE `kind` = 'NORTHERN' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'WOODCUTTER' WHERE `kind` = 'HALBERD' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'FROST' WHERE `kind` = 'HALBERD' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'MAGMA' WHERE `kind` = 'HALBERD' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'WOODCUTTER' WHERE `kind` = 'CRESCENT' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'FROST' WHERE `kind` = 'CRESCENT' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'MAGMA' WHERE `kind` = 'CRESCENT' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'WOODCUTTER' WHERE `kind` = 'BULWARK' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'FROST' WHERE `kind` = 'BULWARK' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'MAGMA' WHERE `kind` = 'BULWARK' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'BLOOM' WHERE `kind` = 'APPRENTICE' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'STARGAZER' WHERE `kind` = 'APPRENTICE' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'OAK' WHERE `kind` = 'FLOWER' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'BLOOM' WHERE `kind` = 'FLOWER' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'STARGAZER' WHERE `kind` = 'FLOWER' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'OAK' WHERE `kind` = 'PRIEST' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'BLOOM' WHERE `kind` = 'PRIEST' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'STARGAZER' WHERE `kind` = 'PRIEST' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'OAK' WHERE `kind` = 'ANCIENT' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'BLOOM' WHERE `kind` = 'ANCIENT' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'STARGAZER' WHERE `kind` = 'ANCIENT' AND `rarity` = 'EPIC';
UPDATE `forge_weapon` SET `kind` = 'OAK' WHERE `kind` = 'STARGAZER' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'BLOOM' WHERE `kind` = 'STARGAZER' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'OAK' WHERE `kind` = 'EVERBLOOM' AND `rarity` = 'COMMON';
UPDATE `forge_weapon` SET `kind` = 'BLOOM' WHERE `kind` = 'EVERBLOOM' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'STARGAZER' WHERE `kind` = 'EVERBLOOM' AND `rarity` = 'EPIC';

-- 결투 기록 (결투 때 복사해 둔 양쪽 무기)
UPDATE `forge_duel` SET `challenger_kind` = 'AZURE' WHERE `challenger_kind` = 'WANDERER' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'DAWN' WHERE `challenger_kind` = 'WANDERER' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'GREATSWORD' WHERE `challenger_kind` = 'MOONLIGHT' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'AZURE' WHERE `challenger_kind` = 'MOONLIGHT' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'DAWN' WHERE `challenger_kind` = 'MOONLIGHT' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'GREATSWORD' WHERE `challenger_kind` = 'ELVEN' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'AZURE' WHERE `challenger_kind` = 'ELVEN' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'DAWN' WHERE `challenger_kind` = 'ELVEN' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'GREATSWORD' WHERE `challenger_kind` = 'KNIGHT' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'AZURE' WHERE `challenger_kind` = 'KNIGHT' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'DAWN' WHERE `challenger_kind` = 'KNIGHT' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'GREATSWORD' WHERE `challenger_kind` = 'AZURE' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'DAWN' WHERE `challenger_kind` = 'AZURE' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'GREATSWORD' WHERE `challenger_kind` = 'PROMISE' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'AZURE' WHERE `challenger_kind` = 'PROMISE' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'DAWN' WHERE `challenger_kind` = 'PROMISE' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'FROST' WHERE `challenger_kind` = 'WOODCUTTER' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'MAGMA' WHERE `challenger_kind` = 'WOODCUTTER' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'FROST' WHERE `challenger_kind` = 'DWARF' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'MAGMA' WHERE `challenger_kind` = 'DWARF' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'WOODCUTTER' WHERE `challenger_kind` = 'NORTHERN' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'FROST' WHERE `challenger_kind` = 'NORTHERN' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'MAGMA' WHERE `challenger_kind` = 'NORTHERN' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'WOODCUTTER' WHERE `challenger_kind` = 'HALBERD' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'FROST' WHERE `challenger_kind` = 'HALBERD' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'MAGMA' WHERE `challenger_kind` = 'HALBERD' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'WOODCUTTER' WHERE `challenger_kind` = 'CRESCENT' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'FROST' WHERE `challenger_kind` = 'CRESCENT' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'MAGMA' WHERE `challenger_kind` = 'CRESCENT' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'WOODCUTTER' WHERE `challenger_kind` = 'BULWARK' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'FROST' WHERE `challenger_kind` = 'BULWARK' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'MAGMA' WHERE `challenger_kind` = 'BULWARK' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'BLOOM' WHERE `challenger_kind` = 'APPRENTICE' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'STARGAZER' WHERE `challenger_kind` = 'APPRENTICE' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'OAK' WHERE `challenger_kind` = 'FLOWER' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'BLOOM' WHERE `challenger_kind` = 'FLOWER' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'STARGAZER' WHERE `challenger_kind` = 'FLOWER' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'OAK' WHERE `challenger_kind` = 'PRIEST' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'BLOOM' WHERE `challenger_kind` = 'PRIEST' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'STARGAZER' WHERE `challenger_kind` = 'PRIEST' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'OAK' WHERE `challenger_kind` = 'ANCIENT' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'BLOOM' WHERE `challenger_kind` = 'ANCIENT' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'STARGAZER' WHERE `challenger_kind` = 'ANCIENT' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `challenger_kind` = 'OAK' WHERE `challenger_kind` = 'STARGAZER' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'BLOOM' WHERE `challenger_kind` = 'STARGAZER' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'OAK' WHERE `challenger_kind` = 'EVERBLOOM' AND `challenger_rarity` = 'COMMON';
UPDATE `forge_duel` SET `challenger_kind` = 'BLOOM' WHERE `challenger_kind` = 'EVERBLOOM' AND `challenger_rarity` = 'RARE';
UPDATE `forge_duel` SET `challenger_kind` = 'STARGAZER' WHERE `challenger_kind` = 'EVERBLOOM' AND `challenger_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'AZURE' WHERE `defender_kind` = 'WANDERER' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'DAWN' WHERE `defender_kind` = 'WANDERER' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'GREATSWORD' WHERE `defender_kind` = 'MOONLIGHT' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'AZURE' WHERE `defender_kind` = 'MOONLIGHT' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'DAWN' WHERE `defender_kind` = 'MOONLIGHT' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'GREATSWORD' WHERE `defender_kind` = 'ELVEN' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'AZURE' WHERE `defender_kind` = 'ELVEN' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'DAWN' WHERE `defender_kind` = 'ELVEN' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'GREATSWORD' WHERE `defender_kind` = 'KNIGHT' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'AZURE' WHERE `defender_kind` = 'KNIGHT' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'DAWN' WHERE `defender_kind` = 'KNIGHT' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'GREATSWORD' WHERE `defender_kind` = 'AZURE' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'DAWN' WHERE `defender_kind` = 'AZURE' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'GREATSWORD' WHERE `defender_kind` = 'PROMISE' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'AZURE' WHERE `defender_kind` = 'PROMISE' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'DAWN' WHERE `defender_kind` = 'PROMISE' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'FROST' WHERE `defender_kind` = 'WOODCUTTER' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'MAGMA' WHERE `defender_kind` = 'WOODCUTTER' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'FROST' WHERE `defender_kind` = 'DWARF' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'MAGMA' WHERE `defender_kind` = 'DWARF' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'WOODCUTTER' WHERE `defender_kind` = 'NORTHERN' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'FROST' WHERE `defender_kind` = 'NORTHERN' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'MAGMA' WHERE `defender_kind` = 'NORTHERN' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'WOODCUTTER' WHERE `defender_kind` = 'HALBERD' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'FROST' WHERE `defender_kind` = 'HALBERD' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'MAGMA' WHERE `defender_kind` = 'HALBERD' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'WOODCUTTER' WHERE `defender_kind` = 'CRESCENT' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'FROST' WHERE `defender_kind` = 'CRESCENT' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'MAGMA' WHERE `defender_kind` = 'CRESCENT' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'WOODCUTTER' WHERE `defender_kind` = 'BULWARK' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'FROST' WHERE `defender_kind` = 'BULWARK' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'MAGMA' WHERE `defender_kind` = 'BULWARK' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'BLOOM' WHERE `defender_kind` = 'APPRENTICE' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'STARGAZER' WHERE `defender_kind` = 'APPRENTICE' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'OAK' WHERE `defender_kind` = 'FLOWER' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'BLOOM' WHERE `defender_kind` = 'FLOWER' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'STARGAZER' WHERE `defender_kind` = 'FLOWER' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'OAK' WHERE `defender_kind` = 'PRIEST' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'BLOOM' WHERE `defender_kind` = 'PRIEST' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'STARGAZER' WHERE `defender_kind` = 'PRIEST' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'OAK' WHERE `defender_kind` = 'ANCIENT' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'BLOOM' WHERE `defender_kind` = 'ANCIENT' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'STARGAZER' WHERE `defender_kind` = 'ANCIENT' AND `defender_rarity` = 'EPIC';
UPDATE `forge_duel` SET `defender_kind` = 'OAK' WHERE `defender_kind` = 'STARGAZER' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'BLOOM' WHERE `defender_kind` = 'STARGAZER' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'OAK' WHERE `defender_kind` = 'EVERBLOOM' AND `defender_rarity` = 'COMMON';
UPDATE `forge_duel` SET `defender_kind` = 'BLOOM' WHERE `defender_kind` = 'EVERBLOOM' AND `defender_rarity` = 'RARE';
UPDATE `forge_duel` SET `defender_kind` = 'STARGAZER' WHERE `defender_kind` = 'EVERBLOOM' AND `defender_rarity` = 'EPIC';

-- 도감: 희귀도 칸이 없어서 v1의 희귀도(에픽 3종은 에픽, 나머지는 일반)로 옮긴다.
-- 여러 v1 무기가 같은 v2 무기로 모이면 (회원, 무기, 모습)이 겹치므로 없는 칸만 넣고 옛 칸은 지운다
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'GREATSWORD', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'MOONLIGHT';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'GREATSWORD', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'ELVEN';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'GREATSWORD', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'KNIGHT';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'DAWN', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'PROMISE';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'WOODCUTTER', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'NORTHERN';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'WOODCUTTER', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'HALBERD';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'WOODCUTTER', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'CRESCENT';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'MAGMA', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'BULWARK';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'OAK', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'FLOWER';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'OAK', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'PRIEST';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'OAK', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'ANCIENT';
INSERT IGNORE INTO `forge_discovery` (`member_id`, `kind`, `tier`, `created_at`, `updated_at`)
  SELECT `member_id`, 'STARGAZER', `tier`, `created_at`, `updated_at` FROM `forge_discovery` WHERE `kind` = 'EVERBLOOM';
DELETE FROM `forge_discovery` WHERE `kind` IN ('MOONLIGHT', 'ELVEN', 'KNIGHT', 'PROMISE', 'NORTHERN', 'HALBERD', 'CRESCENT', 'BULWARK', 'FLOWER', 'PRIEST', 'ANCIENT', 'EVERBLOOM');
