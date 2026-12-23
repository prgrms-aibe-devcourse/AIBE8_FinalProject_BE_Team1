package grep.teum.domain.game.omok.controller;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.record.service.GameRecordService;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 바뀐 판을 두 사람에게 보낸다. 끝난 판이면 보내기 전에 전적을 남긴다 (AI와 둔 판은 빼고). 메시지 핸들러와 스케줄러가 같이 쓴다.
 *
 * <p>전적은 판 잠금 밖에서 남긴다. 잠금 안에서 DB에 쓰다 실패하면 끝난 판을 누구에게도 보내지 못한다.
 */
@Component
@RequiredArgsConstructor
public class OmokBoardPublisher {

    private final OmokSocketSender omokSocketSender;
    private final GameRecordService gameRecordService;

    // 스케줄러가 한 번에 바꾼 판들을 보낸다. 바뀐 판은 다음 확인 때 다시 나오지 않으므로,
    // 한 판을 못 보내거나 전적에 못 남겨도 나머지 판은 모두 처리하고 실패는 그 뒤에 던진다
    public void publishAll(List<OmokBoardResult> results) {
        IllegalStateException failure = null;
        for (OmokBoardResult result : results) {
            try {
                publish(result);
            } catch (IOException | RuntimeException e) {
                if (failure == null) {
                    failure = new IllegalStateException("바뀐 판을 보내거나 전적에 남기지 못했다");
                }
                failure.addSuppressed(e);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    // 전적을 먼저 남겨, 화면이 끝난 판을 받자마자 전적을 다시 불러도 들어가 있게 한다.
    // 남기지 못해도 판은 보내고, 저장 실패는 보낸 뒤에 던진다. 보내기도 실패하면 저장 실패를 함께 담는다
    public void publish(OmokBoardResult result) throws IOException {
        RuntimeException saveFailure = null;
        if (result.isRecordable()) {
            try {
                gameRecordService.save(result);
            } catch (RuntimeException e) {
                saveFailure = new IllegalStateException(recordOf(result) + " 판을 전적에 남기지 못했다", e);
            }
        }
        try {
            omokSocketSender.sendBoard(result);
        } catch (IOException e) {
            if (saveFailure != null) {
                e.addSuppressed(saveFailure);
            }
            throw e;
        }
        if (saveFailure != null) {
            throw saveFailure;
        }
    }

    // 남기지 못한 판을 로그로 다시 남길 수 있도록 전적 한 줄에 들어갈 값을 모두 적는다
    private String recordOf(OmokBoardResult result) {
        return "[판 번호 %s, 흑 %d, 백 %d, %s, %d수]"
                .formatted(
                        result.game().id(),
                        result.blackMemberId(),
                        result.whiteMemberId(),
                        result.game().status(),
                        result.game().moves().size());
    }
}
