package grep.teum.domain.collect.mapper;

import grep.teum.domain.collect.dto.response.CollectStatusResponse;
import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import java.time.LocalDateTime;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CollectLogMapper {

    @Mapping(target = "sourceId", source = "source.id")
    @Mapping(target = "lastStatus", source = "lastLog.status")
    @Mapping(target = "lastStartedAt", source = "lastLog.startedAt")
    @Mapping(target = "lastFinishedAt", source = "lastLog.finishedAt")
    @Mapping(target = "lastErrorMessage", source = "lastLog.errorMessage")
    @Mapping(target = "lastSuccessStartedAt", source = "lastSuccessStartedAt")
    CollectStatusResponse toStatusResponse(Source source, CollectLog lastLog, LocalDateTime lastSuccessStartedAt);
}
