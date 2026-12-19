ALTER TABLE `source`
  ADD COLUMN `slug` varchar(50) NULL AFTER `name`,
  ADD UNIQUE KEY `uk_source_slug` (`slug`);

UPDATE `source`
SET
    `slug` = CASE `name`
        WHEN '토스' THEN 'toss'
        WHEN '카카오' THEN 'kakao'
        WHEN '카카오페이' THEN 'kakaopay'
        WHEN 'LY' THEN 'lycorp'
        WHEN '우아한형제들' THEN 'woowahan'
        WHEN '뱅크샐러드' THEN 'banksalad'
        WHEN '버즈빌' THEN 'buzzvil'
        WHEN '올리브영' THEN 'oliveyoung'
        WHEN '인프랩' THEN 'inflab'
    END,
    `updated_at` = CURRENT_TIMESTAMP
WHERE `domain` = 'TECH_BLOG';
