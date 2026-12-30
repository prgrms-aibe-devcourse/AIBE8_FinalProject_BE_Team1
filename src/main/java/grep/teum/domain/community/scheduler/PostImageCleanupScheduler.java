package grep.teum.domain.community.scheduler;

import grep.teum.domain.community.entity.PostImage;
import grep.teum.domain.community.service.PostImageService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 올린 지 하루가 지났는데 어느 글에도 붙어 있지 않은 사진을 매일 지운다. 글을 지우거나 고치면서 빠진 사진도 여기서 지운다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PostImageCleanupScheduler {

    private final PostImageService postImageService;

    // 탈퇴 회원의 글을 지우는 10시(MemberCleanupScheduler)보다 뒤에 돈다
    @Scheduled(cron = "0 30 10 * * *")
    public void deleteUnusedImages() {
        List<PostImage> images =
                postImageService.getUnusedImages(LocalDateTime.now().minusDays(1));
        images.forEach(postImageService::deleteUnusedImage);
        log.info("글에 붙지 않은 자유게시판 사진 {}장을 지웠다", images.size());
    }
}
