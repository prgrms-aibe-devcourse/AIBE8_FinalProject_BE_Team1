package com.readme.domain.collect.mapper;

import com.readme.domain.collect.dto.SourceInfo;
import com.readme.domain.collect.dto.request.SourceCreateRequest;
import com.readme.domain.collect.dto.response.SourceCreateResponse;
import com.readme.domain.collect.entity.Source;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SourceMapper {

    SourceInfo toInfo(Source source);

    @Mapping(target = "name", expression = "java(request.getName().strip())")
    @Mapping(target = "url", expression = "java(request.getUrl().strip())")
    Source toEntity(SourceCreateRequest request);

    @Mapping(target = "sourceId", source = "id")
    SourceCreateResponse toCreateResponse(Source source);
}
