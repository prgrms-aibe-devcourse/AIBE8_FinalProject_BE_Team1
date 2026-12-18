package com.readme.domain.collect.api;

import com.readme.domain.collect.dto.CollectResult;

/**
 * API 출처 수집기. 담당자가 자기 패키지에서 구현하고 @Component로 등록한다.
 * API 호출·파싱·저장은 collect() 안에서 하고 호출 전마다 QuotaGuard로 한도를 확인한다.
 */
public interface ApiCollector {

    String collectorKey(); // source.collector_key와 같은 값 (예: NEWSDATA)

    CollectResult collect(ApiCollectContext context);
}
