package grep.teum.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.collect.dto.SourceInfo;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.enums.SourceFormat;
import grep.teum.domain.collect.repository.SourceRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
                .isEqualTo(new SourceInfo(source.getId(), source.getName(), null, SourceDomain.NEWS, source.getUrl()));
    }

    @Test
    void 꺼진_출처도_id_종류_주소를_돌려준다() {
        Source source = saveSource();
        jdbcTemplate.update("update source set enabled = false where id = ?", source.getId());

        assertThat(sourceService.findSource(source.getId()))
                .isEqualTo(new SourceInfo(source.getId(), source.getName(), null, SourceDomain.NEWS, source.getUrl()));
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

    @Test
    void 켜진_출처의_이름으로_출처_id를_찾는다() {
        // given
        Source source = saveSource();

        // when
        Optional<Long> sourceId = sourceService.findSourceIdByName(source.getName());

        // then
        assertThat(sourceId).contains(source.getId());
    }

    @Test
    void 꺼진_출처의_이름으로도_출처_id를_찾는다() {
        // given
        Source source = saveSource();
        jdbcTemplate.update("update source set enabled = false where id = ?", source.getId());

        // when
        Optional<Long> sourceId = sourceService.findSourceIdByName(source.getName());

        // then
        assertThat(sourceId).contains(source.getId());
    }

    @Test
    void 이름이_같은_출처가_없으면_빈_값을_돌려준다() {
        // given
        String name = "없는 출처 " + UUID.randomUUID();

        // when
        Optional<Long> sourceId = sourceService.findSourceIdByName(name);

        // then
        assertThat(sourceId).isEmpty();
    }

    @Test
    void Flyway로_넣은_GeekNews_출처의_id를_찾는다() {
        // given
        Long geekNewsId = jdbcTemplate.queryForObject("select id from source where name = 'GeekNews'", Long.class);

        // when
        Optional<Long> sourceId = sourceService.findSourceIdByName("GeekNews");

        // then
        assertThat(sourceId).contains(geekNewsId);
    }

    @Test
    void 이름이_null이면_입력값이_올바르지_않다는_예외를_던진다() {
        // given
        String name = null;

        // when & then
        assertThatThrownBy(() -> sourceService.findSourceIdByName(name))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION));
    }

    @Test
    void 이름이_공백뿐이면_입력값이_올바르지_않다는_예외를_던진다() {
        // given
        String name = "  ";

        // when & then
        assertThatThrownBy(() -> sourceService.findSourceIdByName(name))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION));
    }

    @Test
    void 출처를_끄고_다시_켜면_DB의_사용_여부가_바뀐다() {
        // given
        Long sourceId = saveSource().getId();

        // when
        sourceService.changeEnabled(sourceId, false);
        boolean enabledAfterOff = isEnabled(sourceId);
        sourceService.changeEnabled(sourceId, true);
        boolean enabledAfterOn = isEnabled(sourceId);

        // then
        assertThat(enabledAfterOff).isFalse();
        assertThat(enabledAfterOn).isTrue();
    }

    @Test
    void 없는_출처의_사용_여부를_바꾸면_출처를_찾을_수_없다는_예외를_던진다() {
        // given
        Long sourceId = Long.MAX_VALUE;

        // when & then
        assertThatThrownBy(() -> sourceService.changeEnabled(sourceId, false))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION));
    }

    private boolean isEnabled(Long sourceId) {
        return sourceRepository.findById(sourceId).orElseThrow().isEnabled();
    }

    private Source saveSource() {
        Source source = sourceRepository.save(new Source(
                "테스트 출처 " + UUID.randomUUID(),
                null,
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
