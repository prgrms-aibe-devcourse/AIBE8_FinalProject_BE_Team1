package grep.teum.domain.community.dto.response;

// url은 1시간만 열린다. 지나면 글을 다시 조회해 새 주소를 받는다
public record PostImageResponse(Long imageId, String url) {}
