package grep.teum.domain.collect.api;

import grep.teum.domain.collect.dto.CollectResult;

public interface ApiCollector {

    String collectorKey(); // source.collector_key와 같은 값 (예: NEWSDATA)

    CollectResult collect(ApiCollectContext context);
}
