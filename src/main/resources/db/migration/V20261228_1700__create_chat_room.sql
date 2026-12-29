-- 친구와 1:1 채팅 (#393). 한 쌍에 대화방 하나. 작은 회원 id를 항상 앞 칸에 넣는다
CREATE TABLE `chat_room` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `low_member_id` bigint NOT NULL COMMENT 'member.id (둘 중 작은 id)',
  `high_member_id` bigint NOT NULL COMMENT 'member.id (둘 중 큰 id)',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chat_room_low_high` (`low_member_id`, `high_member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 닉네임을 바꾸면 지난 메시지에도 바뀐 닉네임이 보여야 해서 닉네임은 저장하지 않는다
CREATE TABLE `chat_room_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `chat_room_id` bigint NOT NULL COMMENT 'chat_room.id',
  `sender_id` bigint NOT NULL COMMENT '보낸 회원 member.id',
  `content` varchar(300) NOT NULL COMMENT '메시지 내용',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_chat_room_message_room` (`chat_room_id`),
  CONSTRAINT `fk_chat_room_message_room` FOREIGN KEY (`chat_room_id`) REFERENCES `chat_room` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
