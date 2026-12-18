package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.collect.dto.SourceInfo;
import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.collect.enums.SourceFormat;
import com.readme.domain.collect.repository.SourceRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SourceServiceTest {

    @Autowired
    private SourceService sourceService;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<Long> sourceIds = new ArrayList<>();

    @AfterEach
    void deleteData() {
        sourceIds.forEach(sourceId -> jdbcTemplate.update("delete from source where id = ?", sourceId));
    }

    @Test
    void 켜진_출처는_id_종류_주소를_돌려준다() {
        Source source = saveSource();

        assertThat(sourceService.findSource(source.getId()))
                .isEqualTo(new SourceInfo(source.getId(), SourceDomain.NEWS, source.getUrl()));
    }

    @Test
    void 꺼진_출처도_id_종류_주소를_돌려준다() {
        Source source = saveSource();
        jdbcTemplate.update("update source set enabled = false where id = ?", source.getId());

        assertThat(sourceService.findSource(source.getId()))
                .isEqualTo(new SourceInfo(source.getId(), SourceDomain.NEWS, source.getUrl()));
    }

    @Test
    void 없는_출처는_출처를_찾을_수_없다는_예외를_던진다() {
        Source source = saveSource();
        jdbcTemplate.update("delete from source where id = ?", source.getId());

        assertThatThrownBy(() -> sourceService.findSource(source.getId()))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION));
    }

    private Source saveSource() {
        Source source = sourceRepository.save(new Source(
                "테스트 출처 " + UUID.randomUUID(),
                "https://news.example.com/" + UUID.randomUUID() + "/rss",
                SourceFormat.RSS_2_0,
                SourceDomain.NEWS,
                "0 0 * * * *",
                null,
                null,
                Source.DEFAULT_SUMMARY_MAX_LENGTH));
        sourceIds.add(source.getId());
        return source;
    }
}
