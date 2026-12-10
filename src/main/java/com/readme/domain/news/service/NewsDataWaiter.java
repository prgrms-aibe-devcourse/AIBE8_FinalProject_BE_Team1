package com.readme.domain.news.service;

import java.time.LocalDateTime;

public interface NewsDataWaiter {

    void waitUntil(LocalDateTime resetAt);
}
