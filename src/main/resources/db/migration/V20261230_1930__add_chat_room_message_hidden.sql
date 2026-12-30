-- 1:1 채팅 메시지 신고와 관리자 검토 (#437)
ALTER TABLE `chat_room_message`
  ADD COLUMN `hidden` bit(1) NOT NULL DEFAULT b'0' COMMENT '관리자가 신고를 승인해 가린 메시지인지';
