-- 1:1 채팅방 나가기 (#420). 회원마다 나갈 때 마지막이던 메시지 번호를 저장한다. 그 번호까지는 나간 회원에게 보이지 않는다
ALTER TABLE `chat_room`
  ADD COLUMN `low_left_message_id` bigint NOT NULL DEFAULT 0 COMMENT 'low_member_id 회원이 나갈 때 마지막이던 chat_room_message.id. 나간 적 없으면 0',
  ADD COLUMN `high_left_message_id` bigint NOT NULL DEFAULT 0 COMMENT 'high_member_id 회원이 나갈 때 마지막이던 chat_room_message.id. 나간 적 없으면 0';
