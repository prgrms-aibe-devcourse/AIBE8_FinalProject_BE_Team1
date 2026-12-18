package com.readme.domain.collect.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.collect.dto.CollectResult;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;

class ApiCollectorRegistryTest {

    private final ApiCollector newsdata = new FakeCollector("NEWSDATA");
    private final ApiCollectorRegistry registry = new ApiCollectorRegistry(List.of(newsdata));

    @Test
    void collectorKey로_수집기를_찾는다() {
        assertThat(registry.get("NEWSDATA")).isSameAs(newsdata);
    }

    @Test
    void 등록되지_않은_collectorKey면_예외를_던진다() {
        assertThatThrownBy(() -> registry.get("UNKNOWN"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.API_COLLECTOR_NOT_FOUND_EXCEPTION);
    }

    private record FakeCollector(String collectorKey) implements ApiCollector {

        @Override
        public CollectResult collect(ApiCollectContext context) {
            return new CollectResult(0, 0, 0);
        }
    }
}
