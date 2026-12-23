-- 무기 잠금: 잠근 무기는 팔 수 없다 (실수로 파는 것을 막는다). 원래 있던 무기는 모두 풀린 상태로 시작한다
ALTER TABLE `forge_weapon`
  ADD COLUMN `locked` bit(1) NOT NULL DEFAULT b'0' COMMENT '잠금 여부. 잠그면 팔 수 없다' AFTER `status`;
