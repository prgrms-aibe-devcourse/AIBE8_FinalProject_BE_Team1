package com.readme.domain.news.service.newsdata;

import java.time.Duration;
import java.time.LocalDateTime;

public interface NewsDataWaiter {

    void waitUntil(LocalDateTime resetAt);

    void waitFor(Duration duration);
}
