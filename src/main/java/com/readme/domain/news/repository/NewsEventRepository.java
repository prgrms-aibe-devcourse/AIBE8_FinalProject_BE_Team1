package com.readme.domain.news.repository;

import com.readme.domain.news.entity.NewsEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NewsEventRepository extends JpaRepository<NewsEvent, Long> {}
