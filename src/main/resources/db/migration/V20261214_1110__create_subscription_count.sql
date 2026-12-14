-- 회원별 구독 수 (#130). 1인 10개 제한을 조건부 UPDATE로 지킨다
CREATE TABLE `subscription_count` (
  `member_id` bigint NOT NULL COMMENT '회원. 회원당 한 행',
  `subscribed_count` int NOT NULL DEFAULT 0 COMMENT '지금 구독 중인 키워드 수',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각 (처음 구독한 때)',
  `updated_at` datetime(6) NOT NULL COMMENT '구독 수가 바뀐 시각',
  PRIMARY KEY (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
