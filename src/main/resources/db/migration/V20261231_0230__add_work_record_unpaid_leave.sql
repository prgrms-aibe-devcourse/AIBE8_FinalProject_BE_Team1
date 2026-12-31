-- 날짜별 근무 기록에 무급휴가 저장 (#461)
ALTER TABLE `work_record`
  MODIFY `start_time` time DEFAULT NULL COMMENT '실제 출근 시각. 무급휴가면 NULL',
  MODIFY `end_time` time DEFAULT NULL COMMENT '실제 퇴근 시각. 아직 일하는 중이거나 무급휴가면 NULL',
  ADD COLUMN `unpaid_leave` bit(1) NOT NULL DEFAULT b'0' COMMENT '무급휴가인지';
