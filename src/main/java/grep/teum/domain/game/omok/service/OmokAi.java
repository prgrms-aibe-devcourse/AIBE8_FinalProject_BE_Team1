package grep.teum.domain.game.omok.service;

import grep.teum.domain.game.omok.dto.Position;
import grep.teum.domain.game.omok.enums.OmokPattern;
import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.entity.OmokStat;
import grep.teum.domain.game.record.enums.OmokTier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/**
 * 상대가 없을 때 대신 두는 중수 AI. 놓을 만한 자리 몇 곳만 골라 네 수 앞까지 읽는다 (알파-베타).
 *
 * <p>5와 열린 4는 놓치지 않지만, 네 수보다 긴 연속 공격은 읽지 못해서 사람이 이길 수 있다.
 */
@Component
public class OmokAi {

    // 전적에 남지 않아 점수·티어는 처음 값 그대로다
    public static final GamePlayerResponse PLAYER =
            new GamePlayerResponse("오목 AI", OmokStat.START_SCORE, OmokTier.of(OmokStat.START_SCORE), 0, 0, 0, 0, 0);

    // 난이도: 몇 수 앞까지 읽는지(내 수 포함)와 수마다 살펴볼 자리 수
    private static final int SEARCH_DEPTH = 4;
    private static final int CANDIDATE_COUNT = 8;
    // 가장 좋은 수와 점수 차이가 이만큼 안쪽이면 비슷한 수로 보고, 그중 무작위로 골라 판마다 다르게 둔다
    private static final int SIMILAR_SCORE_GAP = 800;
    private static final int SIMILAR_MOVE_COUNT = 3;

    // 돌에서 이만큼 떨어진 자리까지만 살펴본다
    private static final int NEAR_DISTANCE = 2;
    private static final int WIN_SCORE = 100_000_000;
    // 이 점수 이상이면 읽은 범위 안에서 승패가 정해졌다. 이때는 무작위로 고르지 않는다
    private static final int DECIDED_SCORE = WIN_SCORE / 2;
    private static final int[][] DIRECTIONS = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};

    /**
     * 다음에 둘 자리. 빈칸이 하나 이상 있어야 한다. 판은 바꾸지 않는다.
     */
    public Position chooseMove(OmokBoard board, Stone stone) {
        Stone[][] cells = board.snapshot();
        List<Candidate> candidates = findCandidates(cells, stone);
        if (candidates.isEmpty()) {
            return findEmptyNearestToCenter(cells);
        }
        if (candidates.getFirst().attack() >= OmokPattern.FIVE.getScore()) {
            return candidates.getFirst().position();
        }

        List<ScoredMove> moves = narrow(candidates).stream()
                .map(candidate -> new ScoredMove(
                        candidate.position(),
                        scoreAfter(cells, stone, candidate.position(), SEARCH_DEPTH, -WIN_SCORE, WIN_SCORE)))
                .sorted(Comparator.comparingInt(ScoredMove::score).reversed())
                .toList();
        return pickSimilar(moves);
    }

    private Position pickSimilar(List<ScoredMove> moves) {
        int bestScore = moves.getFirst().score();
        if (Math.abs(bestScore) >= DECIDED_SCORE) {
            return moves.getFirst().position();
        }
        List<ScoredMove> similar = moves.stream()
                .filter(move -> bestScore - move.score() <= SIMILAR_SCORE_GAP)
                .limit(SIMILAR_MOVE_COUNT)
                .toList();
        return similar.get(ThreadLocalRandom.current().nextInt(similar.size())).position();
    }

    // 그 자리에 둔 뒤 상대가 최선으로 받을 때의 내 점수. 읽고 나면 판을 되돌린다
    private int scoreAfter(Stone[][] cells, Stone stone, Position position, int depth, int alpha, int beta) {
        cells[position.row()][position.col()] = stone;
        int score = -search(cells, stone.opposite(), depth - 1, -beta, -alpha);
        cells[position.row()][position.col()] = null;
        return score;
    }

    // stone이 둘 차례일 때 stone의 점수. 남은 수(depth)를 더해, 이길 때는 빨리 이기고 질 때는 늦게 지는 수를 고르게 한다
    private int search(Stone[][] cells, Stone stone, int depth, int alpha, int beta) {
        List<Candidate> candidates = findCandidates(cells, stone);
        if (candidates.isEmpty()) {
            return 0;
        }
        if (candidates.getFirst().attack() >= OmokPattern.FIVE.getScore()) {
            return WIN_SCORE - SEARCH_DEPTH + depth;
        }
        if (depth == 0) {
            return evaluate(candidates);
        }

        int best = -WIN_SCORE;
        for (Candidate candidate : narrow(candidates)) {
            int score = scoreAfter(cells, stone, candidate.position(), depth, Math.max(alpha, best), beta);
            best = Math.max(best, score);
            if (best >= beta) {
                break;
            }
        }
        return best;
    }

    // 상대가 다음 수에 5를 만들면 그 자리만, 아니면 점수가 높은 자리만 읽는다
    private List<Candidate> narrow(List<Candidate> candidates) {
        List<Candidate> blocks = candidates.stream()
                .filter(candidate -> candidate.defense() >= OmokPattern.FIVE.getScore())
                .toList();
        return blocks.isEmpty() ? candidates.stream().limit(CANDIDATE_COUNT).toList() : blocks;
    }

    // 더 읽지 않고 둘 차례인 사람의 점수를 어림한다. 바로 5를 만드는 자리는 없다
    private int evaluate(List<Candidate> candidates) {
        long blockCount = candidates.stream()
                .filter(candidate -> candidate.defense() >= OmokPattern.FIVE.getScore())
                .count();
        if (blockCount >= 2) {
            return -DECIDED_SCORE;
        }
        int score = 0;
        for (Candidate candidate : candidates) {
            if (blockCount == 0 && candidate.attack() >= OmokPattern.OPEN_FOUR.getScore()) {
                return DECIDED_SCORE;
            }
            // 상대 모양은 내가 먼저 막을 수 있어서 3 하나보다 크게 치지 않는다
            score += Math.min(candidate.attack(), OmokPattern.FOUR.getScore())
                    - Math.min(candidate.defense(), OmokPattern.OPEN_THREE.getScore());
        }
        return score;
    }

    // 돌 근처의 빈칸을 좋은 순서로. 내가 5를 만드는 자리가 있으면 항상 맨 앞이다
    private List<Candidate> findCandidates(Stone[][] cells, Stone stone) {
        List<Candidate> candidates = new ArrayList<>();
        for (int row = 0; row < OmokBoard.SIZE; row++) {
            for (int col = 0; col < OmokBoard.SIZE; col++) {
                if (cells[row][col] == null && hasStoneNear(cells, row, col)) {
                    candidates.add(new Candidate(
                            new Position(row, col),
                            scoreAt(cells, stone, row, col),
                            scoreAt(cells, stone.opposite(), row, col)));
                }
            }
        }
        candidates.sort(Comparator.comparingInt(Candidate::priority).reversed());
        return candidates;
    }

    private boolean hasStoneNear(Stone[][] cells, int row, int col) {
        int lastRow = Math.min(OmokBoard.SIZE - 1, row + NEAR_DISTANCE);
        int lastCol = Math.min(OmokBoard.SIZE - 1, col + NEAR_DISTANCE);
        for (int r = Math.max(0, row - NEAR_DISTANCE); r <= lastRow; r++) {
            for (int c = Math.max(0, col - NEAR_DISTANCE); c <= lastCol; c++) {
                if (cells[r][c] != null) {
                    return true;
                }
            }
        }
        return false;
    }

    private int scoreAt(Stone[][] cells, Stone stone, int row, int col) {
        int score = 0;
        for (int[] direction : DIRECTIONS) {
            score += OmokPatternTable.patternAt(cells, stone, row, col, direction[0], direction[1])
                    .getScore();
        }
        return score;
    }

    // 근처에 돌이 있는 빈칸이 없을 때(첫 수) 둘 자리
    private Position findEmptyNearestToCenter(Stone[][] cells) {
        int center = OmokBoard.SIZE / 2;
        Position nearest = null;
        int nearestDistance = Integer.MAX_VALUE;
        for (int row = 0; row < OmokBoard.SIZE; row++) {
            for (int col = 0; col < OmokBoard.SIZE; col++) {
                int distance = Math.abs(row - center) + Math.abs(col - center);
                if (cells[row][col] == null && distance < nearestDistance) {
                    nearest = new Position(row, col);
                    nearestDistance = distance;
                }
            }
        }
        return nearest;
    }

    // attack: 내가 두면 생기는 모양의 점수, defense: 상대가 두면 생기는 모양의 점수
    private record Candidate(Position position, int attack, int defense) {
        // 같은 모양이면 막기보다 내가 만드는 쪽이 먼저다
        private int priority() {
            return attack * 2 + defense;
        }
    }

    private record ScoredMove(Position position, int score) {}
}
