package grep.teum.domain.chat.service;

import grep.teum.domain.chat.entity.ChatNickname;
import grep.teum.domain.chat.repository.ChatNicknameRepository;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class ChatNicknameCreator {

    private final ChatNicknameRepository chatNicknameRepository;

    // 유니크 제약에 걸려도 부른 쪽 트랜잭션은 이어 가도록 따로 커밋한다
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void create(Long memberId, LocalDate nicknameDate, String nickname) {
        chatNicknameRepository.saveAndFlush(new ChatNickname(memberId, nicknameDate, nickname));
    }
}
