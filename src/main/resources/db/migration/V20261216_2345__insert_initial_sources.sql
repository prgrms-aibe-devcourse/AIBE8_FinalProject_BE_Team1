INSERT INTO `source`
  (`name`, `url`, `format`, `domain`, `collect_cron`, `daily_limit`, `collector_key`, `summary_max_length`, `enabled`, `created_at`, `updated_at`)
VALUES
  ('이투데이', 'https://rss.etoday.co.kr/eto/etoday_news_all.xml', 'RSS_2_0', 'NEWS', '0 0/5 * * * *', NULL, NULL, NULL, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('TechCrunch', 'https://techcrunch.com/feed/', 'RSS_2_0', 'NEWS', '0 0/5 * * * *', NULL, NULL, NULL, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('NewsData.io', 'https://newsdata.io/api', 'API', 'NEWS', '0 0 6,18 * * *', 200, 'NEWSDATA', NULL, 0, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('GeekNews', 'https://news.hada.io/rss/news', 'ATOM', 'TECH_FEED', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('Hacker News', 'https://hacker-news.firebaseio.com/v0', 'API', 'TECH_FEED', '0 0/30 * * * *', 2100, 'HACKER_NEWS', NULL, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('사람인', 'https://oapi.saramin.co.kr/job-search', 'API', 'JOB', '0 0 6,20 * * *', 500, 'SARAMIN', NULL, 0, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('토스', 'https://toss.tech/rss.xml', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('카카오', 'https://tech.kakao.com/feed', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('카카오페이', 'https://tech.kakaopay.com/rss', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('LY', 'https://techblog.lycorp.co.jp/ko/feed/index.xml', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('우아한형제들', 'https://techblog.woowahan.com/feed/', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('뱅크샐러드', 'https://corp.banksalad.com/blog/rss.xml', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('버즈빌', 'https://tech.buzzvil.com/feed.xml', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('올리브영', 'https://oliveyoung.tech/rss.xml', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00'),
  ('인프랩', 'https://tech.inflab.com/rss.xml', 'RSS_2_0', 'TECH_BLOG', '0 0 * * * *', NULL, NULL, 150, 1, '2026-12-16 23:45:00', '2026-12-16 23:45:00');
