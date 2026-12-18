package com.readme.domain.game.omok.controller;

import com.readme.domain.game.omok.dto.request.MoveRequest;
import com.readme.domain.game.omok.dto.request.ResignRequest;
import com.readme.domain.game.omok.dto.response.OmokGameResponse;
import com.readme.domain.game.omok.service.OmokService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/omok/games")
public class OmokController implements OmokControllerDocs {

    private final OmokService omokService;

    @Override
    @PostMapping
    public ResponseEntity<OmokGameResponse> createGame() {
        return ResponseEntity.status(HttpStatus.CREATED).body(omokService.createGame());
    }

    @Override
    @GetMapping("/{gameId}")
    public ResponseEntity<OmokGameResponse> getGame(@PathVariable String gameId) {
        return ResponseEntity.ok(omokService.getGame(gameId));
    }

    @Override
    @PostMapping("/{gameId}/moves")
    public ResponseEntity<OmokGameResponse> placeStone(
            @PathVariable String gameId, @Valid @RequestBody MoveRequest request) {
        return ResponseEntity.ok(omokService.placeStone(gameId, request));
    }

    @Override
    @PostMapping("/{gameId}/undo")
    public ResponseEntity<OmokGameResponse> undo(@PathVariable String gameId) {
        return ResponseEntity.ok(omokService.undo(gameId));
    }

    @Override
    @PostMapping("/{gameId}/resign")
    public ResponseEntity<OmokGameResponse> resign(
            @PathVariable String gameId, @Valid @RequestBody ResignRequest request) {
        return ResponseEntity.ok(omokService.resign(gameId, request));
    }
}
