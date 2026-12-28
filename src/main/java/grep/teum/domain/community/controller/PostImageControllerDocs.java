package grep.teum.domain.community.controller;

import grep.teum.domain.community.dto.response.PostImageResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import java.io.IOException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

public interface PostImageControllerDocs {

    @Operation(
            summary = "자유게시판 사진 올리기",
            description =
                    "JPG·PNG 한 장을 5MB까지 올린다(넘으면 413). 받은 imageId를 글쓰기·고치기의 imageIds에 넣어야 글에 붙고, 하루 안에 붙이지 않으면 지워진다. url은 1시간만 열린다. 음란 사진이면 400 ADULT_POST_IMAGE_EXCEPTION, 하루 30장을 넘으면 429 POST_IMAGE_LIMIT_EXCEPTION, 검사하거나 저장하지 못하면 503 POST_IMAGE_UNAVAILABLE_EXCEPTION을 준다")
    ResponseEntity<PostImageResponse> createImage(LoginMember loginMember, MultipartFile file) throws IOException;
}
