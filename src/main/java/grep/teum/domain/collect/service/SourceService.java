package grep.teum.domain.collect.service;

import grep.teum.domain.collect.api.ApiCollectorRegistry;
import grep.teum.domain.collect.dto.SourceInfo;
import grep.teum.domain.collect.dto.request.SourceCreateRequest;
import grep.teum.domain.collect.dto.response.SourceCreateResponse;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.enums.SourceFormat;
import grep.teum.domain.collect.mapper.SourceMapper;
import grep.teum.domain.collect.repository.ArticleRepository;
import grep.teum.domain.collect.repository.SourceRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SourceService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final String URL_UNIQUE_KEY = "uk_source_url";
    private static final String NAME_UNIQUE_KEY = "uk_source_name";
    private static final String COLLECTOR_KEY_UNIQUE_KEY = "uk_source_collector_key";
    private static final String SLUG_UNIQUE_KEY = "uk_source_slug";

    private final SourceRepository sourceRepository;
    private final ArticleRepository articleRepository;
    private final SourceMapper sourceMapper;
    private final ApiCollectorRegistry apiCollectorRegistry;

    public SourceInfo findSource(Long sourceId) {
        Source source = getSource(sourceId);
        return sourceMapper.toInfo(source);
    }

    public Optional<SourceInfo> findEnabledSource(Long sourceId, SourceDomain domain) {
        Optional<Source> source = sourceRepository.findByIdAndDomainAndEnabledTrue(sourceId, domain);
        return source.map(sourceMapper::toInfo);
    }

    public List<SourceInfo> findEnabledSources(SourceDomain domain) {
        List<Source> sources = sourceRepository.findAllByDomainAndEnabledTrueOrderByIdAsc(domain);
        return sourceMapper.toInfoList(sources);
    }

    public Optional<Long> findSourceIdByName(String name) {
        if (name == null || name.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);
        }

        Optional<Source> source = sourceRepository.findByName(name);
        return source.map(Source::getId);
    }

    @Transactional
    public SourceCreateResponse createSource(SourceCreateRequest request) {
        validateFormatFields(request);
        if (sourceRepository.existsByUrl(request.getUrl().strip())) {
            throw new BusinessException(ErrorCode.SOURCE_URL_DUPLICATED_EXCEPTION);
        }
        if (sourceRepository.existsByName(request.getName().strip())) {
            throw new BusinessException(ErrorCode.SOURCE_NAME_DUPLICATED_EXCEPTION);
        }

        String collectorKey = request.getCollectorKey();
        if (collectorKey != null && sourceRepository.existsByCollectorKey(collectorKey)) {
            throw new BusinessException(ErrorCode.SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION);
        }

        Source source = sourceMapper.toEntity(request);
        try {
            sourceRepository.saveAndFlush(source);
        } catch (DataIntegrityViolationException e) {
            throw toDuplicatedException(e);
        }
        return sourceMapper.toCreateResponse(source);
    }

    @Transactional
    public void changeEnabled(Long sourceId, boolean enabled) {
        Source source = getSource(sourceId);
        if (enabled) {
            source.enable();
        } else {
            source.disable(LocalDateTime.now(SEOUL));
        }
    }

    @Transactional
    public int deleteTechBlogsDisabledBefore(LocalDateTime cutoff) {
        List<Source> sources =
                sourceRepository.findAllByDomainAndEnabledFalseAndDisabledAtBefore(SourceDomain.TECH_BLOG, cutoff);

        for (Source source : sources) {
            int deletedArticles = articleRepository.deleteAllBySourceId(source.getId());
            sourceRepository.delete(source);
            log.info(
                    "꺼진 출처 삭제 sourceId={} name={} disabledAt={} 글={}",
                    source.getId(),
                    source.getName(),
                    source.getDisabledAt(),
                    deletedArticles);
        }
        return sources.size();
    }

    private Source getSource(Long sourceId) {
        return sourceRepository
                .findById(sourceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION));
    }

    private void validateFormatFields(SourceCreateRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (request.getFormat() == SourceFormat.API) {
            validateApiFields(request, errors);
        } else {
            validateFeedFields(request, errors);
        }
        validateSlug(request, errors);
        if (!errors.isEmpty()) throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION, errors);
    }

    private void validateApiFields(SourceCreateRequest request, Map<String, String> errors) {
        if (request.getSummaryMaxLength() != null) {
            errors.put("summaryMaxLength", "API 출처에는 요약 길이를 넣을 수 없습니다.");
        }
        if (request.getCollectorKey() == null || request.getCollectorKey().isBlank()) {
            errors.put("collectorKey", "API 출처에는 수집기 키를 입력해 주세요.");
        } else if (!apiCollectorRegistry.contains(request.getCollectorKey())) {
            errors.put("collectorKey", "등록되지 않은 수집기 키입니다.");
        }
    }

    private void validateFeedFields(SourceCreateRequest request, Map<String, String> errors) {
        if (request.getCollectorKey() != null) {
            errors.put("collectorKey", "RSS와 Atom 출처에는 수집기 키를 넣을 수 없습니다.");
        }
        if (request.getDailyLimit() != null) {
            errors.put("dailyLimit", "RSS와 Atom 출처에는 하루 호출 한도를 넣을 수 없습니다.");
        }
    }

    private void validateSlug(SourceCreateRequest request, Map<String, String> errors) {
        boolean techBlog = request.getDomain() == SourceDomain.TECH_BLOG;
        if (techBlog && request.getSlug() == null) {
            errors.put("slug", "기술 블로그 출처에는 slug를 입력해 주세요.");
        }
        if (!techBlog && request.getSlug() != null) {
            errors.put("slug", "기술 블로그 출처에만 slug를 넣을 수 있습니다.");
        }
    }

    private RuntimeException toDuplicatedException(DataIntegrityViolationException e) {
        if (isDuplicate(e, URL_UNIQUE_KEY)) {
            return new BusinessException(ErrorCode.SOURCE_URL_DUPLICATED_EXCEPTION);
        }
        if (isDuplicate(e, NAME_UNIQUE_KEY)) {
            return new BusinessException(ErrorCode.SOURCE_NAME_DUPLICATED_EXCEPTION);
        }
        if (isDuplicate(e, COLLECTOR_KEY_UNIQUE_KEY)) {
            return new BusinessException(ErrorCode.SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION);
        }
        if (isDuplicate(e, SLUG_UNIQUE_KEY)) {
            return new BusinessException(ErrorCode.SOURCE_SLUG_DUPLICATED_EXCEPTION);
        }
        return e;
    }

    private boolean isDuplicate(DataIntegrityViolationException e, String uniqueKey) {
        return e.getCause() instanceof ConstraintViolationException cause
                && cause.getConstraintName() != null
                && cause.getConstraintName().endsWith(uniqueKey);
    }
}
