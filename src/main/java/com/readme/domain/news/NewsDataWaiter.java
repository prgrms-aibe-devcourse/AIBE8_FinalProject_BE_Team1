package com.readme.domain.news;

import java.time.LocalDateTime;

public interface NewsDataWaiter {

    void waitUntil(LocalDateTime resetAt);
}
