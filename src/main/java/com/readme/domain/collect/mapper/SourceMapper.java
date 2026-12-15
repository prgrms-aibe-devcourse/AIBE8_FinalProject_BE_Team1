package com.readme.domain.collect.mapper;

import com.readme.domain.collect.dto.SourceInfo;
import com.readme.domain.collect.dto.request.SourceCreateRequest;
import com.readme.domain.collect.entity.Source;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SourceMapper {

    SourceInfo toInfo(Source source);

    Source toEntity(SourceCreateRequest request);
}
