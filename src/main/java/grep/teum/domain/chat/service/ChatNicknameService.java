package grep.teum.domain.chat.service;

import grep.teum.domain.chat.dto.response.ChatNicknameResponse;
import grep.teum.domain.chat.entity.ChatNickname;
import grep.teum.domain.chat.repository.ChatNicknameRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChatNicknameService {

    // shortcut: 이름 조합이 2,500개라 하루에 쓰는 회원이 그 수에 가까워지면 실패한다. 그 전에 단어를 늘린다
    private static final int MAX_CREATE_ATTEMPTS = 20;
    private static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

    private final ChatNicknameRepository chatNicknameRepository;
    private final ChatNicknameCreator chatNicknameCreator;
    private final ChatNicknameGenerator chatNicknameGenerator;

    // 트랜잭션으로 묶지 않는다: 묶으면 이름을 만들 때 DB 연결을 하나 더 잡아서 동시에 온 첫 조회들이 서로 기다리다 멈춘다
    public ChatNicknameResponse getTodayNickname(Long memberId) {
        LocalDate today = LocalDate.now(KOREA_ZONE);
        createIfAbsent(memberId, today);
        ChatNickname chatNickname = chatNicknameRepository
                .findByMemberIdAndNicknameDate(memberId, today)
                .orElseThrow();
        return new ChatNicknameResponse(chatNickname.getNickname());
    }

    // 행을 잠가서 같은 회원이 동시에 보낸 메시지를 한 건씩 처리하게 한다
    @Transactional
    public String getNicknameForUpdate(Long memberId, LocalDate date) {
        createIfAbsent(memberId, date);
        return chatNicknameRepository
                .findByMemberIdAndNicknameDateForUpdate(memberId, date)
                .orElseThrow()
                .getNickname();
    }

    private void createIfAbsent(Long memberId, LocalDate date) {
        for (int attempt = 0; attempt < MAX_CREATE_ATTEMPTS; attempt++) {
            if (chatNicknameRepository.existsByMemberIdAndNicknameDate(memberId, date)) return;
            try {
                chatNicknameCreator.create(memberId, date, chatNicknameGenerator.generate());
                return;
            } catch (DataIntegrityViolationException duplicated) {
                // 다른 회원이 쓰는 이름이면 새로 뽑고 같은 회원의 동시 요청이 먼저 만들었으면 위 확인에서 끝난다
            }
        }
        throw new IllegalStateException("겹치지 않는 익명 이름을 만들지 못했습니다.");
    }
}
