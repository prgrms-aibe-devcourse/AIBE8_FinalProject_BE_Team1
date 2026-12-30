-- 익명 전체 채팅 메시지 신고와 자동 가림 (#435)
ALTER TABLE `chat_message`
  ADD COLUMN `hidden` bit(1) NOT NULL DEFAULT b'0' COMMENT '신고로 가린 메시지인지';
