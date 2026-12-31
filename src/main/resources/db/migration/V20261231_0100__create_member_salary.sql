-- 월급 현황에 쓸 회원의 연봉과 근무 시간 (#454)
CREATE TABLE `member_salary` (
  `member_id` bigint NOT NULL COMMENT '회원 member.id. 회원마다 한 줄이다',
  `annual_salary` bigint NOT NULL COMMENT '연봉(세후). 원 단위',
  `work_start_time` time NOT NULL COMMENT '출근 시각',
  `work_end_time` time NOT NULL COMMENT '퇴근 시각',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
