package grep.teum.domain.collect.mapper;

import grep.teum.domain.collect.dto.SourceInfo;
import grep.teum.domain.collect.dto.request.SourceCreateRequest;
import grep.teum.domain.collect.dto.response.SourceCreateResponse;
import grep.teum.domain.collect.entity.Source;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SourceMapper {

    SourceInfo toInfo(Source source);

    List<SourceInfo> toInfoList(List<Source> sources);

    @Mapping(target = "name", expression = "java(request.getName().strip())")
    @Mapping(target = "url", expression = "java(request.getUrl().strip())")
    Source toEntity(SourceCreateRequest request);

    @Mapping(target = "sourceId", source = "id")
    SourceCreateResponse toCreateResponse(Source source);
}
