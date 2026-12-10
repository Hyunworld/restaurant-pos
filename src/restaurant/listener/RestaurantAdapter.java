package restaurant.listener;

/**
 * RestaurantListener의 모든 메소드를 빈 내용으로 구현한 어댑터 클래스.
 * MouseAdapter, WindowAdapter처럼, 필요한 메소드만 골라서 오버라이딩하면 된다.
 */
public class RestaurantAdapter implements RestaurantListener {
    @Override public void log(String message) { }
    @Override public void ordersChanged() { }
    @Override public void tablesChanged() { }
    @Override public void menuChanged() { }
    @Override public void paymentCompleted(int tableNo, int amount) { }
    @Override public void businessChanged() { }
    @Override public void clockTick() { }
}
