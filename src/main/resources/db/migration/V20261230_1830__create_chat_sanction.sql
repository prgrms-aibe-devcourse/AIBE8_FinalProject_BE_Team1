-- 가려진 채팅 메시지를 보낸 회원 경고와 채팅 금지 (#436)
-- 가려진 메시지마다 한 줄을 쌓고, 경고인지 금지인지는 created_at을 순서대로 보고 계산한다
CREATE TABLE `chat_sanction` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT '가려진 메시지를 보낸 회원 member.id',
  `target_type` varchar(20) NOT NULL COMMENT 'CHAT_MESSAGE',
  `target_id` bigint NOT NULL COMMENT '가려진 메시지의 id',
  `created_at` datetime(6) NOT NULL COMMENT '메시지가 가려진 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chat_sanction_target` (`target_type`, `target_id`),
  KEY `idx_chat_sanction_member` (`member_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
