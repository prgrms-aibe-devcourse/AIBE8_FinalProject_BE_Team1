package grep.teum.domain.collect.mapper;

import grep.teum.domain.collect.dto.response.CollectLogResponse;
import grep.teum.domain.collect.dto.response.CollectStatusResponse;
import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import java.time.LocalDateTime;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CollectLogMapper {

    CollectLogResponse toResponse(CollectLog collectLog);

    List<CollectLogResponse> toResponseList(List<CollectLog> collectLogs);

    @Mapping(target = "sourceId", source = "source.id")
    @Mapping(target = "lastStatus", source = "lastLog.status")
    @Mapping(target = "lastStartedAt", source = "lastLog.startedAt")
    @Mapping(target = "lastFinishedAt", source = "lastLog.finishedAt")
    @Mapping(target = "lastErrorMessage", source = "lastLog.errorMessage")
    @Mapping(target = "lastSuccessStartedAt", source = "lastSuccessStartedAt")
    CollectStatusResponse toStatusResponse(Source source, CollectLog lastLog, LocalDateTime lastSuccessStartedAt);
}
