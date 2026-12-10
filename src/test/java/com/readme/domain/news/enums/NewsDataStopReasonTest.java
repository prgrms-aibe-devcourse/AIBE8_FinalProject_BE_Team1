package com.readme.domain.news.enums;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.global.exception.ErrorCode;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class NewsDataStopReasonTest {

    @Test
    void 호출_한도_초과는_멈추지_않는다() {
        assertThat(NewsDataStopReason.fromError(ErrorCode.NEWSDATA_RATE_LIMITED_EXCEPTION))
                .isEmpty();
    }

    @ParameterizedTest
    @EnumSource(names = {"NEWSDATA_UNAUTHORIZED_EXCEPTION", "NEWSDATA_FORBIDDEN_EXCEPTION"})
    void 인증_실패와_권한_없음은_회차를_멈춘다(ErrorCode errorCode) {
        Optional<NewsDataStopReason> reason = NewsDataStopReason.fromError(errorCode);

        assertThat(reason).contains(NewsDataStopReason.ACCESS_DENIED);
        assertThat(reason.get().isStopsRun()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(names = {"NEWSDATA_UNAVAILABLE_EXCEPTION", "NEWSDATA_INVALID_REQUEST_EXCEPTION"})
    void 서버_오류와_잘못된_요청은_카테고리만_멈춘다(ErrorCode errorCode) {
        Optional<NewsDataStopReason> reason = NewsDataStopReason.fromError(errorCode);

        assertThat(reason).contains(NewsDataStopReason.REQUEST_FAILED);
        assertThat(reason.get().isStopsRun()).isFalse();
    }

    @Test
    void NewsData와_상관없는_오류는_요청_실패다() {
        assertThat(NewsDataStopReason.fromError(ErrorCode.INTERNAL_SERVER_ERROR_EXCEPTION))
                .contains(NewsDataStopReason.REQUEST_FAILED);
    }
}
