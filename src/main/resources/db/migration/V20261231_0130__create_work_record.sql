-- 월급 현황의 야근 계산에 쓸 날짜별 실제 출근·퇴근 시각 (#457)
CREATE TABLE `work_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT '회원 member.id',
  `work_date` date NOT NULL COMMENT '일한 날짜',
  `start_time` time NOT NULL COMMENT '실제 출근 시각',
  `end_time` time DEFAULT NULL COMMENT '실제 퇴근 시각. 아직 일하는 중이면 NULL',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_work_record_member_date` (`member_id`, `work_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
