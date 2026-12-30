ALTER TABLE `keyword`
  ADD COLUMN `origin` varchar(20) NOT NULL DEFAULT 'SYSTEM' COMMENT 'SYSTEM: 기본 키워드, USER: 회원이 직접 쓴 단어' AFTER `type`,
  MODIFY COLUMN `category` varchar(20) NULL COMMENT 'USER 키워드는 NULL';

ALTER TABLE `keyword`
  ALTER COLUMN `origin` DROP DEFAULT,
  ADD CONSTRAINT `chk_keyword_system_category` CHECK (`origin` = 'USER' OR `category` IS NOT NULL);
