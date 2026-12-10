package restaurant.model;

/**
 * 매장 테이블 하나
 * 번호와 배치도 위의 위치(x, y)를 가진다.
 */
public class Table {
    private final int no; //테이블번호
    private int x;
    private int y;

    public Table(int no, int x, int y) {
        this.no = no;
        this.x = x;
        this.y = y;
    }

    public int getNo() { return no; }
    public int getX() { return x; }
    public int getY() { return y; }

    public void moveTo(int x, int y) {
        this.x = x;
        this.y = y;
    }
}
