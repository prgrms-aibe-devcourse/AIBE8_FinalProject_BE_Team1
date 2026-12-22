-- 천년의 대장간 (#278). 회원은 member 도메인 데이터라 id만 둔다

CREATE TABLE `forge_profile` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT 'member.id',
  `gold` bigint NOT NULL DEFAULT 0 COMMENT '골드',
  `last_attendance_date` date NULL COMMENT '마지막 출석 날짜',
  `attendance_streak` int NOT NULL DEFAULT 0 COMMENT '연속 출석 일수',
  `representative_weapon_id` bigint NULL COMMENT 'forge_weapon.id. 결투와 랭킹에 쓴다',
  `duel_win_count` int NOT NULL DEFAULT 0 COMMENT '결투 승 수 (신청 + 방어)',
  `duel_draw_count` int NOT NULL DEFAULT 0 COMMENT '결투 무승부 수 (신청 + 방어)',
  `duel_lose_count` int NOT NULL DEFAULT 0 COMMENT '결투 패 수 (신청 + 방어)',
  `duel_count_date` date NULL COMMENT '결투 신청 횟수를 센 날짜',
  `duel_count_today` int NOT NULL DEFAULT 0 COMMENT '오늘 결투 신청 횟수 (하루 10번)',
  `defense_reward_date` date NULL COMMENT '방어 보상 횟수를 센 날짜',
  `defense_reward_today` int NOT NULL DEFAULT 0 COMMENT '오늘 방어 보상 받은 횟수 (하루 10번, 넘으면 0골드)',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_forge_profile_member` (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `forge_weapon` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT 'member.id (가진 회원)',
  `kind` varchar(20) NOT NULL COMMENT '무기 종류 (18종)',
  `rarity` varchar(10) NOT NULL COMMENT '희귀도 (COMMON, RARE, EPIC)',
  `level` int NOT NULL COMMENT '강화 단계 (+1 ~ +20)',
  `power` int NOT NULL COMMENT '전투력. 랭킹 정렬용으로 저장',
  `best_level` int NOT NULL COMMENT '가장 높이 올랐던 단계',
  `status` varchar(10) NOT NULL COMMENT '상태 (ACTIVE, DESTROYED, AWAKENED)',
  `level_reached_at` datetime(6) NOT NULL COMMENT '지금 단계에 오른 시각. 전투력이 같으면 먼저 오른 무기가 위',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_forge_weapon_member` (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `forge_discovery` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `member_id` bigint NOT NULL COMMENT 'member.id',
  `kind` varchar(20) NOT NULL COMMENT '무기 종류',
  `tier` int NOT NULL COMMENT '본 모습 (0~3)',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_forge_discovery_member_kind_tier` (`member_id`, `kind`, `tier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `forge_duel` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `challenger_id` bigint NOT NULL COMMENT 'member.id (신청한 회원)',
  `defender_id` bigint NULL COMMENT 'member.id (방어한 회원). 더미와 겨루면 NULL',
  `challenger_kind` varchar(20) NOT NULL COMMENT '신청한 쪽 대표 무기 종류 (결투 때 값 복사)',
  `challenger_rarity` varchar(10) NOT NULL COMMENT '신청한 쪽 무기 희귀도',
  `challenger_level` int NOT NULL COMMENT '신청한 쪽 무기 단계',
  `challenger_power` int NOT NULL COMMENT '신청한 쪽 전투력',
  `defender_kind` varchar(20) NULL COMMENT '방어한 쪽 무기 종류. 더미면 NULL',
  `defender_rarity` varchar(10) NULL COMMENT '방어한 쪽 무기 희귀도. 더미면 NULL',
  `defender_level` int NULL COMMENT '방어한 쪽 무기 단계. 더미면 NULL',
  `defender_power` int NOT NULL COMMENT '방어한 쪽 전투력. 더미는 신청한 쪽과 같음',
  `challenger_score` decimal(10,2) NOT NULL COMMENT '신청한 쪽 점수 = 전투력 x 운(0.95~1.05)',
  `defender_score` decimal(10,2) NOT NULL COMMENT '방어한 쪽 점수. 저장한 점수끼리 비교해 결과를 정한다',
  `result` varchar(10) NOT NULL COMMENT '신청한 쪽 기준 결과 (WIN, DRAW, LOSE)',
  `challenger_reward_gold` bigint NOT NULL COMMENT '신청한 쪽이 받은 골드 (전투력 차이 배수 적용 후)',
  `defender_reward_gold` bigint NULL COMMENT '방어한 쪽이 받은 골드. 하루 10번 넘으면 0, 더미면 NULL',
  `created_at` datetime(6) NOT NULL COMMENT '생성 시각 (결투한 시각)',
  `updated_at` datetime(6) NOT NULL COMMENT '수정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_forge_duel_challenger` (`challenger_id`),
  KEY `idx_forge_duel_defender` (`defender_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
