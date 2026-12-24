-- 익명 전체 채팅. 익명 이름은 한국 시간 날짜마다 회원에게 하나씩 정하고 같은 날에는 겹치지 않는다
CREATE TABLE `chat_nickname` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT 'member.id',
  `nickname_date` date NOT NULL COMMENT '이름을 쓰는 날짜 (한국 시간)',
  `nickname` varchar(20) NOT NULL COMMENT '익명 이름 (형용사 + 개발 단어)',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chat_nickname_member_date` (`member_id`, `nickname_date`),
  UNIQUE KEY `uk_chat_nickname_date_nickname` (`nickname_date`, `nickname`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 익명 이름이 바뀌어도 지난 메시지의 이름은 그대로 보여야 해서 보낼 때의 이름을 같이 저장한다
CREATE TABLE `chat_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT '보낸 회원 member.id. 도배 제한과 신고·제재에만 쓰고 응답에 넣지 않는다',
  `nickname` varchar(20) NOT NULL COMMENT '보낼 때의 익명 이름',
  `content` varchar(300) NOT NULL COMMENT '메시지 내용',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_chat_message_member_created_at` (`member_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
