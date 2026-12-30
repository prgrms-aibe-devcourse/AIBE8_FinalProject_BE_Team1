-- 자유게시판 신고와 작성 제재 (#423)
-- 신고한 순간의 내용을 복사해 두어, 글을 지워도 관리자가 확인할 수 있다. 신고 대상이 여러 테이블이라 외래 키는 걸지 않는다
CREATE TABLE `report` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `reporter_id` bigint NOT NULL COMMENT '신고한 회원 member.id',
  `reported_member_id` bigint NOT NULL COMMENT '신고당한 회원 member.id',
  `target_type` varchar(20) NOT NULL COMMENT 'POST / COMMENT',
  `target_id` bigint NOT NULL COMMENT '신고한 글이나 댓글의 id',
  `title` varchar(100) DEFAULT NULL COMMENT '신고한 순간의 제목. 댓글이면 NULL',
  `content` text NOT NULL COMMENT '신고한 순간의 내용',
  `reason` varchar(20) NOT NULL COMMENT 'ABUSE / OBSCENE / POLITICAL / SPAM / PRIVACY / COPYRIGHT / ETC',
  `status` varchar(20) NOT NULL COMMENT 'PENDING / ACCEPTED / REJECTED',
  `created_at` datetime(6) NOT NULL COMMENT '신고 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '관리자가 처리한 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_report_reporter_target` (`reporter_id`, `target_type`, `target_id`),
  KEY `idx_report_target` (`target_type`, `target_id`, `status`),
  KEY `idx_report_status` (`status`, `id`),
  KEY `idx_report_reported_member` (`reported_member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `sanction` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT '제재받은 회원 member.id',
  `report_id` bigint NOT NULL COMMENT '근거가 된 신고 report.id',
  `type` varchar(20) NOT NULL COMMENT 'WARNING / THREE_DAYS / SEVEN_DAYS',
  `ends_at` datetime(6) DEFAULT NULL COMMENT '글쓰기 정지가 풀리는 시각. 경고면 NULL',
  `created_at` datetime(6) NOT NULL COMMENT '제재한 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_sanction_member` (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE `post`
  ADD COLUMN `hidden` bit(1) NOT NULL DEFAULT b'0' COMMENT '신고로 가린 글인지';

ALTER TABLE `comment`
  ADD COLUMN `hidden` bit(1) NOT NULL DEFAULT b'0' COMMENT '신고로 가린 댓글인지';
