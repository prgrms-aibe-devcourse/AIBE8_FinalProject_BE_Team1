package com.readme.domain.collect.service;

import com.readme.domain.collect.dto.SourceInfo;
import com.readme.domain.collect.mapper.SourceMapper;
import com.readme.domain.collect.repository.SourceRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SourceService {

    private final SourceRepository sourceRepository;
    private final SourceMapper sourceMapper;

    public SourceInfo findSource(Long sourceId) {
        return sourceRepository
                .findById(sourceId)
                .map(sourceMapper::toInfo)
                .orElseThrow(() -> new BusinessException(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION));
    }
}
