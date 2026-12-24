package grep.teum.domain.game.omok.service;

import grep.teum.domain.game.omok.enums.OmokPattern;
import grep.teum.domain.game.omok.enums.Stone;

/**
 * 가운데에 내 돌을 놓았을 때 양쪽 5칸씩을 보고 한 줄의 모양을 알려 주는 표.
 *
 * <p>칸마다 빈칸·막힘(상대 돌, 판 밖)·내 돌 세 가지라 모양은 3^10 = 59,049가지다. AI가 한 수에 수십만 번 물어서 미리 다 계산해 둔다.
 */
final class OmokPatternTable {

    // 6개 이상은 이기지 않으므로, 5개 바로 바깥 칸까지 봐야 정확히 5개인지 안다
    private static final int REACH = 5;
    private static final int NEIGHBOR_COUNT = REACH * 2;
    private static final int CELL_KINDS = 3;
    private static final int EMPTY = 0;
    private static final int BLOCKED = 1;
    private static final int MINE = 2;

    private static final OmokPattern[] PATTERNS = createPatterns();

    private OmokPatternTable() {}

    static OmokPattern patternAt(Stone[][] cells, Stone stone, int row, int col, int rowStep, int colStep) {
        int code = 0;
        for (int distance = REACH; distance >= -REACH; distance--) {
            if (distance != 0) {
                code = code * CELL_KINDS + kindAt(cells, stone, row + distance * rowStep, col + distance * colStep);
            }
        }
        return PATTERNS[code];
    }

    private static int kindAt(Stone[][] cells, Stone stone, int row, int col) {
        if (row < 0 || row >= OmokBoard.SIZE || col < 0 || col >= OmokBoard.SIZE) {
            return BLOCKED;
        }
        if (cells[row][col] == null) {
            return EMPTY;
        }
        return cells[row][col] == stone ? MINE : BLOCKED;
    }

    // 빈칸에 내 돌을 하나 더 놓은 모양은 번호가 항상 더 크다. 큰 번호부터 채우면 한 수 뒤의 모양을 표에서 바로 찾는다
    private static OmokPattern[] createPatterns() {
        int size = (int) Math.pow(CELL_KINDS, NEIGHBOR_COUNT);
        OmokPattern[] patterns = new OmokPattern[size];
        for (int code = size - 1; code >= 0; code--) {
            patterns[code] = classify(code, patterns);
        }
        return patterns;
    }

    private static OmokPattern classify(int code, OmokPattern[] patterns) {
        int[] kinds = new int[NEIGHBOR_COUNT];
        int rest = code;
        for (int i = 0; i < NEIGHBOR_COUNT; i++) {
            kinds[i] = rest % CELL_KINDS;
            rest /= CELL_KINDS;
        }
        if (countConnected(kinds) == OmokBoard.WIN_COUNT) {
            return OmokPattern.FIVE;
        }

        int fiveCount = 0;
        OmokPattern best = OmokPattern.NONE;
        int placeValue = 1;
        for (int kind : kinds) {
            if (kind == EMPTY) {
                OmokPattern next = patterns[code + MINE * placeValue];
                if (next == OmokPattern.FIVE) {
                    fiveCount++;
                }
                if (next.compareTo(best) < 0) {
                    best = next;
                }
            }
            placeValue *= CELL_KINDS;
        }
        return switch (best) {
            case FIVE -> fiveCount >= 2 ? OmokPattern.OPEN_FOUR : OmokPattern.FOUR;
            case OPEN_FOUR -> OmokPattern.OPEN_THREE;
            case FOUR -> OmokPattern.THREE;
            case OPEN_THREE -> OmokPattern.OPEN_TWO;
            default -> OmokPattern.NONE;
        };
    }

    // 가운데 돌과 이어진 내 돌 수. kinds는 한쪽 끝에서 반대쪽 끝까지의 순서이고 가운데 칸은 빠져 있다
    private static int countConnected(int[] kinds) {
        int count = 1;
        for (int i = REACH - 1; i >= 0 && kinds[i] == MINE; i--) {
            count++;
        }
        for (int i = REACH; i < NEIGHBOR_COUNT && kinds[i] == MINE; i++) {
            count++;
        }
        return count;
    }
}
