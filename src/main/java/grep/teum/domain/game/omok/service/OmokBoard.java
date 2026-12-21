package grep.teum.domain.game.omok.service;

import grep.teum.domain.game.omok.dto.Position;
import grep.teum.domain.game.omok.enums.Stone;
import java.util.ArrayList;
import java.util.List;

/**
 * 15 x 15 바둑판. 돌을 놓고, 방금 놓은 돌로 다섯 개가 이어졌는지 확인한다.
 *
 * <p>규칙: 같은 색 돌이 가로·세로·대각선으로 정확히 5개 이어지면 이긴다. 6개 이상(장목)은 이기지 않는다. 3-3 금지는 아직 없다.
 */
public class OmokBoard {

    public static final int SIZE = 15;
    public static final int WIN_COUNT = 5;

    // 확인할 방향 4가지: 가로, 세로, 대각선(↘), 대각선(↙). 반대쪽은 부호를 바꿔서 같이 센다
    private static final int[][] DIRECTIONS = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};

    private final Stone[][] cells = new Stone[SIZE][SIZE];
    private int stoneCount;

    public boolean isInside(int row, int col) {
        return row >= 0 && row < SIZE && col >= 0 && col < SIZE;
    }

    public boolean isEmpty(int row, int col) {
        return cells[row][col] == null;
    }

    // 그 칸의 돌 색. 빈칸이면 null
    public Stone stoneAt(int row, int col) {
        return cells[row][col];
    }

    public void put(Stone stone, int row, int col) {
        cells[row][col] = stone;
        stoneCount++;
    }

    public void remove(int row, int col) {
        cells[row][col] = null;
        stoneCount--;
    }

    public boolean isFull() {
        return stoneCount == SIZE * SIZE;
    }

    /**
     * 방금 놓은 돌을 지나는 줄 중 정확히 5개 이어진 줄을 찾는다. 없으면 빈 목록.
     */
    public List<Position> findWinLine(int row, int col) {
        Stone stone = cells[row][col];
        for (int[] direction : DIRECTIONS) {
            List<Position> line = new ArrayList<>();
            line.add(new Position(row, col));
            line.addAll(collectSame(stone, row, col, direction[0], direction[1]));
            line.addAll(collectSame(stone, row, col, -direction[0], -direction[1]));
            if (line.size() == WIN_COUNT) {
                return line;
            }
        }
        return List.of();
    }

    // (row, col)에서 한 방향으로 나아가며 같은 색 돌을 모은다. 다른 색이나 빈칸을 만나면 멈춘다
    private List<Position> collectSame(Stone stone, int row, int col, int rowStep, int colStep) {
        List<Position> same = new ArrayList<>();
        int r = row + rowStep;
        int c = col + colStep;
        while (isInside(r, c) && cells[r][c] == stone) {
            same.add(new Position(r, c));
            r += rowStep;
            c += colStep;
        }
        return same;
    }

    /**
     * 응답에 실을 판 복사본. 원본 배열을 밖에서 바꾸지 못하게 복사해서 준다.
     */
    public Stone[][] snapshot() {
        Stone[][] copy = new Stone[SIZE][];
        for (int i = 0; i < SIZE; i++) {
            copy[i] = cells[i].clone();
        }
        return copy;
    }
}
