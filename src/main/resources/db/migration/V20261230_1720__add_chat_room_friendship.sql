-- 다시 친구가 되면 새 대화방을 연다 (#427). 친구를 끊으면 friend 줄이 지워지고 다시 친구가 되면 새 번호로 생겨서, 그 번호로 대화방을 구분한다
ALTER TABLE `chat_room`
  ADD COLUMN `friendship_id` bigint NULL COMMENT '대화방을 만들 때의 friend.id. 이 칸이 생기기 전에 친구를 끊은 방은 NULL',
  DROP INDEX `uk_chat_room_low_high`,
  ADD INDEX `idx_chat_room_low_high` (`low_member_id`, `high_member_id`),
  ADD UNIQUE KEY `uk_chat_room_friendship` (`friendship_id`);

-- 지금 친구인 두 사람은 쓰던 대화방을 이어서 쓴다
UPDATE `chat_room` r
  JOIN `friend` f ON f.`low_member_id` = r.`low_member_id` AND f.`high_member_id` = r.`high_member_id`
  SET r.`friendship_id` = f.`id`;
