package restaurant.manager;

import restaurant.model.Table;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 테이블 관리
 */
public class TableManager {
    public static final int MAX_TABLES = 20;
    public static final int TABLE_WIDTH = 110;    //배치도에서 테이블 하나의 크기
    public static final int TABLE_HEIGHT = 75;
    public static final int FLOOR_WIDTH = 440;    //배치도 크기
    public static final int FLOOR_HEIGHT = 470;

    //테이블 번호 -> 테이블. TreeMap이라 번호 순서로 정렬된다.
    private final Map<Integer, Table> tables = new TreeMap<>();

    /*
     * 테이블 불러오기
     */
    public TableManager(List<Table> loaded) {
        if (loaded != null) {
            for (Table t : loaded) {
                if (t.getNo() <= 0 || tables.containsKey(t.getNo())) {
                    continue; //번호가 잘못되었거나 중복이면 건너뛴다
                }
                //파일의 좌표가 배치도 밖이면 안쪽으로 맞춘다
                t.moveTo(clampX(t.getX()), clampY(t.getY()));
                tables.put(t.getNo(), t);
            }
        } 
    }

    private static int clampX(int x) {
        return Math.max(0, Math.min(x, FLOOR_WIDTH - TABLE_WIDTH));
    }

    private static int clampY(int y) {
        return Math.max(0, Math.min(y, FLOOR_HEIGHT - TABLE_HEIGHT));
    }

    /*
     * 지정한 번호의 테이블을 빈 자리에 다시 만든다.
     * (파일에서 테이블이 지워졌는데 결제 전 주문이 남아 있을 때 사용)
     */
    public void restore(int no) {
        if (!tables.containsKey(no)) {
            int[] pos = findEmptySpot();
            tables.put(no, new Table(no, pos[0], pos[1]));
        }
    }

    public List<Table> getAll() {
        return new ArrayList<>(tables.values());
    }

    public boolean exists(int no) {
        return tables.containsKey(no);
    }

    /* 새 테이블을 비어 있는 자리에 추가한다. 번호는 지금 가장 큰 번호 + 1 */
    public Table add() throws Exception {
        if (tables.size() >= MAX_TABLES) {
            throw new Exception("테이블은 최대 " + MAX_TABLES + "개까지 둘 수 있습니다.");
        }
        int no = 1;
        for (int n : tables.keySet()) {
            no = Math.max(no, n + 1);
        }
        int[] pos = findEmptySpot();
        Table t = new Table(no, pos[0], pos[1]);
        tables.put(no, t);
        return t;
    }

    public void remove(int no) throws Exception {
        if (!tables.containsKey(no)) {
            throw new Exception(no + "번 테이블이 없습니다.");
        }
        tables.remove(no);
    }

    /*
     * 위치를 옮긴다.
     * 배치도 밖으로 나가지 않게 맞춘다.
     */
    public void move(int no, int x, int y) throws Exception {
        Table t = tables.get(no);
        if (t == null) {
            throw new Exception(no + "번 테이블이 없습니다.");
        }
        x = clampX(x);
        y = clampY(y);
        Rectangle area = new Rectangle(x, y, TABLE_WIDTH, TABLE_HEIGHT);
        for (Table other : tables.values()) {
            if (other != t && area.intersects(new Rectangle(other.getX(), other.getY(), TABLE_WIDTH, TABLE_HEIGHT))) {
                throw new Exception(other.getNo() + "번 테이블과 겹쳐서 옮길 수 없습니다.");
            }
        }
        t.moveTo(x, y);
    }

    /* 다른 테이블과 겹치지 않는 자리를 위에서부터 찾는다.자리가 없으면 왼쪽 위 */
    private int[] findEmptySpot() {
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 3; col++) {
                Rectangle spot = new Rectangle(15 + col * 140, 15 + row * 100, TABLE_WIDTH, TABLE_HEIGHT);
                boolean free = true;
                for (Table t : tables.values()) {
                    if (spot.intersects(new Rectangle(t.getX(), t.getY(), TABLE_WIDTH, TABLE_HEIGHT))) {
                        free = false;
                        break;
                    }
                }
                if (free) {
                    return new int[]{spot.x, spot.y};
                }
            }
        }
        return new int[]{0, 0};
    }
}
