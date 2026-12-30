package grep.teum.domain.chat.entity;

import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false, length = 20)
    private String nickname;

    @Column(nullable = false, length = 300)
    private String content;

    // 신고로 가린 메시지인지
    @Column(nullable = false)
    private boolean hidden;

    public ChatMessage(Long memberId, String nickname, String content) {
        this.memberId = memberId;
        this.nickname = nickname;
        this.content = content;
    }

    public void changeHidden(boolean hidden) {
        this.hidden = hidden;
    }
}
