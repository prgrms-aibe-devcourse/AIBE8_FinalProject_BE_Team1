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
import org.hibernate.annotations.DynamicUpdate;

// @DynamicUpdate: 바뀐 칸만 저장한다. 없으면 글을 고치는 동안 오른 조회수를 고치기 전 값으로 덮어쓴다
@Entity
@Getter
@DynamicUpdate
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(length = 500)
    private String sourceUrl;

    @Column(nullable = false)
    private int viewCount;

    // 게시판 맨 위에 고정한 공지인지. PostRepository.changeNotice만 바꾼다
    @Column(nullable = false)
    private boolean notice;

    // 신고로 가린 글인지. PostRepository.changeHidden만 바꾼다
    @Column(nullable = false)
    private boolean hidden;

    public Post(Long memberId, String title, String content, String sourceUrl) {
        this.memberId = memberId;
        this.title = title;
        this.content = content;
        this.sourceUrl = sourceUrl;
    }

    public void update(String title, String content, String sourceUrl) {
        this.title = title;
        this.content = content;
        this.sourceUrl = sourceUrl;
    }

    // 로그인하지 않은 사람은 memberId가 null이다
    public boolean isWrittenBy(Long memberId) {
        return this.memberId.equals(memberId);
    }
}
