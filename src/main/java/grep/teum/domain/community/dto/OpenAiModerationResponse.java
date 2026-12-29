package grep.teum.domain.community.dto;

import java.util.List;

public record OpenAiModerationResponse(List<Result> results) {

    public record Result(Categories categories) {}

    // 값이 빠진 응답을 "음란 사진 아님"으로 읽지 않게 boolean이 아니라 Boolean으로 받는다
    public record Categories(Boolean sexual) {}
}
