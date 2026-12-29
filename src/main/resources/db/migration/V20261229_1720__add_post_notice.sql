-- 자유게시판 맨 위에 고정하는 공지 (#414). 관리자만 바꾸고, 공지는 하나뿐이다
ALTER TABLE `post`
  ADD COLUMN `notice` bit(1) NOT NULL DEFAULT b'0' COMMENT '공지로 고정한 글인지';
