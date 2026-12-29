package grep.teum.domain.community.controller;

import grep.teum.domain.community.dto.response.PostImageResponse;
import grep.teum.domain.community.service.PostImageService;
import grep.teum.global.security.LoginMember;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class PostImageController implements PostImageControllerDocs {

    private final PostImageService postImageService;

    @Override
    @PostMapping(value = "/posts/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PostImageResponse> createImage(
            @AuthenticationPrincipal LoginMember loginMember, @RequestParam MultipartFile file) throws IOException {
        PostImageResponse response = postImageService.createImage(loginMember.memberId(), file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
