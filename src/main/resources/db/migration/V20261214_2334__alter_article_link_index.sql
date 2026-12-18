ALTER TABLE `article`
  MODIFY `link` varchar(500) NOT NULL,
  ADD INDEX `idx_article_link` (`link`);
