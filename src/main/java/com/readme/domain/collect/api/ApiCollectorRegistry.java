package com.readme.domain.collect.api;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 등록된 ApiCollector 구현을 collectorKey로 찾는다.
 */
@Component
public class ApiCollectorRegistry {

    private final Map<String, ApiCollector> collectors;

    public ApiCollectorRegistry(List<ApiCollector> collectors) {
        this.collectors =
                collectors.stream().collect(Collectors.toMap(ApiCollector::collectorKey, Function.identity()));
    }

    public boolean contains(String collectorKey) {
        return collectors.containsKey(collectorKey);
    }

    public ApiCollector get(String collectorKey) {
        ApiCollector collector = collectors.get(collectorKey);
        if (collector == null) {
            throw new BusinessException(ErrorCode.API_COLLECTOR_NOT_FOUND_EXCEPTION);
        }
        return collector;
    }
}
