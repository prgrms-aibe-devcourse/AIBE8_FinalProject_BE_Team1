package com.readme.domain.game.omok.service;

import com.readme.domain.game.omok.enums.GameStatus;
import com.readme.domain.game.omok.enums.Stone;
import com.readme.domain.game.omok.repository.OmokGameRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OmokBattleService {

    private final OmokGameRepository omokGameRepository;

    public OmokGame move(Long memberId, Integer row, Integer col) {
        // 회원 번호로 판 ID 조회 없으면 예외
        String gameId = omokGameRepository
                .findGameIdByMemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.OMOK_NOT_PLAYING_EXCEPTION));

        // 판 번호로 게임 조회 없으면 예외
        OmokGame game = omokGameRepository
                .findById(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.OMOK_GAME_NOT_FOUND_EXCEPTION));

        // row, col 값이 유효한지 확인
        if (row == null || col == null) {
            throw new BusinessException(ErrorCode.OMOK_OUT_OF_BOARD_EXCEPTION);
        }

        // 회원의 돌을 확인하고 해당 색의 돌을 두기
        synchronized (game) {
            Stone stone = game.stoneOf(memberId);
            game.place(stone, row, col);
            // 판이 끝나는지 확인
            if (game.getStatus() != GameStatus.PLAYING) {
                // 끝났으면 흑, 백 회원의 대국 중 기록 지우기
                omokGameRepository.deleteMember(game.getBlackMemberId());
                omokGameRepository.deleteMember(game.getWhiteMemberId());
            }
        }

        return game;
    }
}
