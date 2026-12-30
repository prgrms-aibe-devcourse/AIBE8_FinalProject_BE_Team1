package grep.teum.domain.community.service;

import grep.teum.domain.community.dto.response.PostImageResponse;
import grep.teum.domain.community.entity.PostImage;
import grep.teum.domain.community.enums.PostImageType;
import grep.teum.domain.community.repository.PostImageRepository;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PostImageService {

    // 검사할 때마다 요금이 붙어서 한 회원이 하루에 올릴 수 있는 장수를 막는다
    private static final int MAX_IMAGES_PER_DAY = 30;

    private final PostImageRepository postImageRepository;
    private final PostImageModerator postImageModerator;
    private final PostImageStorage postImageStorage;
    private final MemberService memberService;

    // AWS를 기다리는 동안 DB 연결을 붙잡지 않게 @Transactional을 붙이지 않는다.
    // 줄을 먼저 저장해야 거절된 사진도 하루 장수에 들어가고, 중간에 실패해도 매일 도는 정리가 S3 파일까지 지운다
    public PostImageResponse createImage(Long memberId, byte[] file) {
        PostImageType type = PostImageType.find(file)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_POST_IMAGE_EXCEPTION));
        // 탈퇴해도 Access Token은 만료될 때까지 쓸 수 있어서 회원이 있는지 확인한다
        memberService.getMember(memberId);
        validateDailyLimit(memberId);
        String key = "posts/%s.%s".formatted(UUID.randomUUID(), type.getExtension());
        PostImage image = postImageRepository.save(new PostImage(memberId, key));
        if (postImageModerator.isAdult(file, type)) {
            throw new BusinessException(ErrorCode.ADULT_POST_IMAGE_EXCEPTION);
        }
        postImageStorage.save(key, file, type);
        return toResponse(image);
    }

    private void validateDailyLimit(Long memberId) {
        long count = postImageRepository.countByMemberIdAndCreatedAtAfter(
                memberId, LocalDateTime.now().minusDays(1));
        if (count >= MAX_IMAGES_PER_DAY) {
            throw new BusinessException(ErrorCode.POST_IMAGE_LIMIT_EXCEPTION);
        }
    }

    @Transactional(readOnly = true)
    public List<PostImageResponse> getImages(Long postId) {
        return postImageRepository.findAllByPostIdOrderBySortOrder(postId).stream()
                .map(this::toResponse)
                .toList();
    }

    // 사진이 없는 글은 결과에 나오지 않는다
    @Transactional(readOnly = true)
    public Map<Long, List<PostImageResponse>> getImagesByPostIds(Collection<Long> postIds) {
        return postImageRepository.findAllByPostIdInOrderBySortOrder(postIds).stream()
                .collect(Collectors.groupingBy(
                        PostImage::getPostId, Collectors.mapping(this::toResponse, Collectors.toList())));
    }

    // 글의 사진을 imageIds와 같게 맞춘다. 빠진 사진은 글에서 떼고, 파일은 매일 도는 정리가 지운다
    @Transactional
    public void attachImages(Long memberId, Long postId, List<Long> imageIds) {
        postImageRepository.findAllByPostIdOrderBySortOrder(postId).stream()
                .filter(image -> !imageIds.contains(image.getId()))
                .forEach(PostImage::detach);
        Map<Long, PostImage> images = postImageRepository.findAllById(imageIds).stream()
                .filter(image -> image.isAttachable(memberId, postId))
                .collect(Collectors.toMap(PostImage::getId, Function.identity()));
        // 없는 사진, 남의 사진, 같은 번호를 두 번 보낸 경우 모두 개수가 달라진다
        if (images.size() != imageIds.size()) {
            throw new BusinessException(ErrorCode.POST_IMAGE_NOT_FOUND_EXCEPTION);
        }
        for (int order = 0; order < imageIds.size(); order++) {
            images.get(imageIds.get(order)).attach(postId, order);
        }
    }

    @Transactional(readOnly = true)
    public List<PostImage> getUnusedImages(LocalDateTime createdBefore) {
        return postImageRepository.findAllByPostIdIsNullAndCreatedAtBefore(createdBefore);
    }

    // S3에서 지우지 못하면 예외가 나서 줄도 남고, 다음 날 다시 지운다
    @Transactional
    public void deleteUnusedImage(PostImage image) {
        if (postImageRepository.deleteUnattached(image.getId()) == 1) {
            postImageStorage.delete(image.getStorageKey());
        }
    }

    private PostImageResponse toResponse(PostImage image) {
        return new PostImageResponse(image.getId(), postImageStorage.createUrl(image.getStorageKey()));
    }
}
