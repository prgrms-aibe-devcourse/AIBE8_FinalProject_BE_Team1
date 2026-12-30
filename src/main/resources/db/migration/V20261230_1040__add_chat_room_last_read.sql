-- 1:1 채팅의 안 읽은 메시지 수 (#419). 회원마다 마지막으로 읽은 메시지 번호를 저장한다
ALTER TABLE `chat_room`
  ADD COLUMN `low_last_read_message_id` bigint NOT NULL DEFAULT 0 COMMENT 'low_member_id 회원이 마지막으로 읽은 chat_room_message.id',
  ADD COLUMN `high_last_read_message_id` bigint NOT NULL DEFAULT 0 COMMENT 'high_member_id 회원이 마지막으로 읽은 chat_room_message.id',
  ADD INDEX `idx_chat_room_high` (`high_member_id`);

-- 이미 저장된 메시지는 모두 읽은 것으로 시작한다
UPDATE `chat_room` r
  JOIN (SELECT `chat_room_id`, MAX(`id`) AS `last_id` FROM `chat_room_message` GROUP BY `chat_room_id`) m
    ON m.`chat_room_id` = r.`id`
  SET r.`low_last_read_message_id` = m.`last_id`,
      r.`high_last_read_message_id` = m.`last_id`;
