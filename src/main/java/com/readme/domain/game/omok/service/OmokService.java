package com.readme.domain.game.omok.service;

import com.readme.domain.game.omok.dto.request.MoveRequest;
import com.readme.domain.game.omok.dto.request.ResignRequest;
import com.readme.domain.game.omok.dto.response.OmokGameResponse;
import com.readme.domain.game.omok.mapper.OmokMapper;
import com.readme.domain.game.omok.repository.OmokGameRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 판을 찾아 규칙 객체(OmokGame)에게 넘긴다. 규칙 검사는 OmokGame·OmokBoard가 스스로 한다.
 */
@Service
@RequiredArgsConstructor
public class OmokService {

    private final OmokGameRepository omokGameRepository;
    private final OmokMapper omokMapper;

    // 판 번호는 짐작하기 어려운 무작위 8글자. 순서대로 붙이면 남의 판 번호를 쉽게 알 수 있다.
    // 참가자 검증은 실시간 대전에서 한다
    public OmokGameResponse createGame() {
        OmokGame game = new OmokGame(UUID.randomUUID().toString().substring(0, 8));
        omokGameRepository.save(game);
        return omokMapper.toResponse(game);
    }

    public OmokGameResponse getGame(String gameId) {
        return omokMapper.toResponse(findGame(gameId));
    }

    public OmokGameResponse placeStone(String gameId, MoveRequest request) {
        OmokGame game = findGame(gameId);
        // 같은 판에 요청 두 개가 거의 동시에 오면 하나가 끝날 때까지 다른 하나가 기다린다.
        // 판마다 따로 잠가서 다른 판끼리는 기다리지 않는다
        synchronized (game) {
            game.place(request.getStone(), request.getRow(), request.getCol());
            return omokMapper.toResponse(game);
        }
    }

    // 지금은 한 화면이라 바로 무른다. 실시간 대전에서는 상대가 허락했을 때만 부른다
    public OmokGameResponse undo(String gameId) {
        OmokGame game = findGame(gameId);
        synchronized (game) {
            game.undo();
            return omokMapper.toResponse(game);
        }
    }

    public OmokGameResponse resign(String gameId, ResignRequest request) {
        OmokGame game = findGame(gameId);
        synchronized (game) {
            game.resign(request.getStone());
            return omokMapper.toResponse(game);
        }
    }

    private OmokGame findGame(String gameId) {
        return omokGameRepository
                .findById(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.OMOK_GAME_NOT_FOUND_EXCEPTION));
    }
}
