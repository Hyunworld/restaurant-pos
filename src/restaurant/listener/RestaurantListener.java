package restaurant.listener;

/**
 * 식당에서 일어난 일을 창(POS 창, 주방 창, 통계 창)에 알려주기 위한 인터페이스.
 * 버튼에 ActionListener를 등록하듯이, Restaurant에 이 리스너를 등록해 두면
 * 해당 일이 생길 때 메소드가 호출된다.
 *
 * 주의: clockTick은 시계 스레드(ClockThread)에서 호출되므로,
 * 구현하는 쪽에서 화면을 바꿀 때는 SwingUtilities.invokeLater를 사용한다.
 */
public interface RestaurantListener {
    /* 기록(로그)으로 남길 메시지 */
    void log(String message);

    /* 주문이 추가·취소되거나 상태가 바뀌었을 때 */
    void ordersChanged();

    /* 테이블이 추가·삭제되거나 위치가 바뀌었을 때 */
    void tablesChanged();

    /* 메뉴가 추가·수정·삭제되거나 품절 상태가 바뀌었을 때 */
    void menuChanged();

    /* 영업을 개시하거나 마감했을 때 */
    void businessChanged();

    /* 테이블이 결제를 마쳤을 때 */
    void paymentCompleted(int tableNo, int amount);

    /* 1초마다 호출된다. (경과 시간 표시 갱신용) */
    void clockTick();
}
