package grep.teum.domain.community.entity;

import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 자유게시판 글에 붙이는 사진. 파일은 S3에 있고 여기에는 찾는 이름(storageKey)만 둔다. 글보다 먼저 올리므로 처음에는 postId가 null이다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostImage extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    private Long postId;

    @Column(nullable = false, length = 100)
    private String storageKey;

    @Column(nullable = false)
    private int sortOrder;

    public PostImage(Long memberId, String storageKey) {
        this.memberId = memberId;
        this.storageKey = storageKey;
    }

    // 내가 올렸고, 아직 다른 글에 붙지 않은 사진만 붙일 수 있다
    public boolean isAttachable(Long memberId, Long postId) {
        return this.memberId.equals(memberId) && (this.postId == null || this.postId.equals(postId));
    }

    public void attach(Long postId, int sortOrder) {
        this.postId = postId;
        this.sortOrder = sortOrder;
    }

    public void detach() {
        this.postId = null;
    }
}
