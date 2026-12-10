package restaurant.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

import restaurant.code.OrderStatus;
import restaurant.code.PaymentMethod;

/**
 * 주문 한 건.
 * 어떤 테이블이 어떤 메뉴를 몇 개 시켰는지와 진행 상태, 결제 정보를 저장.
 */
public class Order {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final int id; //주문id
    private final int tableNo; //테이블번호
    private final Map<String, Integer> items; // 메뉴 이름 -> 수량
    private final Map<String, Integer> unitPrices; // 메뉴 이름 -> 주문할 때의 단가 (나중에 가격이 바뀌어도 그대로)
    private final int total; //총 금액
    private final LocalDateTime orderedAt; //주문한 시각
    private final boolean kitchenOrder; //true: 주방 조리 주문, false: 홀에서 바로 제공하는 주문
    private OrderStatus status; //주문상태
    private PaymentMethod paymentMethod; //결제방법
    private LocalDateTime paidAt; //결제시간

    public Order(int id, int tableNo, Map<String, Integer> items, Map<String, Integer> unitPrices,
                 int total, OrderStatus status, LocalDateTime orderedAt, boolean kitchenOrder) {
        this.id = id;
        this.tableNo = tableNo;
        this.items = new LinkedHashMap<>(items);
        this.unitPrices = new LinkedHashMap<>(unitPrices);
        this.total = total;
        this.status = status;
        this.orderedAt = orderedAt;
        this.kitchenOrder = kitchenOrder;
    }

    public int getId() { return id; }
    public int getTableNo() { return tableNo; }
    public Map<String, Integer> getItems() { return new LinkedHashMap<>(items); }

    /* 주문할 때의 단가 */
    public int getUnitPrice(String menuName) {
        return unitPrices.getOrDefault(menuName, 0);
    }

    public int getTotal() { return total; }
    public OrderStatus getStatus() { return status; }
    public LocalDateTime getOrderedAt() { return orderedAt; }
    public boolean isKitchenOrder() { return kitchenOrder; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setStatus(OrderStatus status) { this.status = status; }

    /* 결제 처리 */
    public void pay(PaymentMethod method, LocalDateTime time) {
        this.status = OrderStatus.PAID;
        this.paymentMethod = method;
        this.paidAt = time;
    }

    /* 주문한 뒤 지난 시간(초) */
    public long getElapsedSeconds() {
        return Duration.between(orderedAt, LocalDateTime.now()).getSeconds();
    }

    /* 경과 시간 "00:00"(분,초) */
    public String getElapsedText() {
        long s = Math.max(0, getElapsedSeconds());
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    /* ex) "김치찌개 x2, 공기밥 x1" */
    public String getItemsText() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : items.entrySet()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(e.getKey()).append(" x").append(e.getValue());
        }
        return sb.toString();
    }

    /* "[조리 중] #3 12:40  김치찌개 x2, 공기밥 x1  19,000원" */
    @Override
    public String toString() {
        return String.format("[%s] #%d %s  %s%s  %,d원",
                status.getLabel(), id, orderedAt.format(TIME_FORMAT), kitchenOrder ? "" : "(홀) ", getItemsText(), total);
    }
}
