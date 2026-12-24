-- 친구 대국인지. 지금까지의 판은 모두 랜덤 매칭이라 0이다
ALTER TABLE `omok_record`
  ADD COLUMN `friend_game` bit(1) NOT NULL DEFAULT b'0' COMMENT '친구 대국 여부. 1이면 점수·전적에 세지 않고 상대 전적에만 쓴다';
