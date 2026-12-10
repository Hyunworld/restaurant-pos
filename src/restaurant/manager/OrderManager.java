package restaurant.manager;

import restaurant.code.OrderStatus;
import restaurant.model.MenuItem;
import restaurant.model.Order;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 주문을 검증하고 보관한다. (주문 등록·조회·취소)
 */
public class OrderManager {

    private final Menu menu;
    private final List<Order> orders = new ArrayList<>();
    private int nextId = 1;

    /*
     * loaded 파일에서 불러온 지난 주문
     */
    public OrderManager(Menu menu, List<Order> loaded) {
        this.menu = menu;
        if(loaded != null) {
            for (Order o : loaded) {
                orders.add(o);
                nextId = Math.max(nextId, o.getId() + 1);   // 주문 번호가 겹치지 않게 이어서 매긴다
            }
        }
    }

    /*
     * 주문을 검사하고 저장한다.
     * 메뉴마다 조리 시간이 다르므로 메뉴마다 따로 조리·서빙한다.
     * - 주방 메뉴: 접수 상태 → 주방 화면으로
     * - 홀 제공 메뉴(공기밥·음료 등): 바로 서빙 대기 상태 → POS의 서빙 대기 목록으로
     */
    public List<Order> placeOrder(int tableNo, Map<String, Integer> items) throws Exception {
        if(items == null || items.isEmpty()) {
            throw new Exception("주문할 메뉴가 없습니다.");
        }

        //1단계: 모든 메뉴를 먼저 검사한다. 하나라도 문제가 있으면 주문 전체를 거절한다.
        for (Map.Entry<String, Integer> e : items.entrySet()) {
            MenuItem item = menu.find(e.getKey());
            if(item == null) {
                throw new Exception(e.getKey() + "은(는) 없는 메뉴입니다.");
            }
            if(item.isSoldOut()) {
                throw new Exception(e.getKey() + "은(는) 품절입니다. 장바구니에서 빼고 다시 주문해 주세요.");
            }
            if(e.getValue() <= 0) {
                throw new Exception(e.getKey() + "의 수량은 1개 이상으로 주문하세요.");
            }
        }

        //2단계: 검사를 모두 통과하면 메뉴 줄마다 주문을 하나씩 만든다.
        List<Order> created = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<String, Integer> e : items.entrySet()) {
            Map<String, Integer> one = new LinkedHashMap<>();
            one.put(e.getKey(), e.getValue());
            if(menu.find(e.getKey()).isKitchen()) {
                created.add(createOrder(tableNo, one, OrderStatus.RECEIVED, now, true));
            } else {
                created.add(createOrder(tableNo, one, OrderStatus.READY, now, false));   //주방을 거치지 않고 바로 서빙 대기
            }
        }
        return created;
    }

    /*
     * 주문 생성
     */
    private Order createOrder(int tableNo, Map<String, Integer> items, OrderStatus status,
                              LocalDateTime time, boolean kitchenOrder) {
        int total = 0;
        Map<String, Integer> unitPrices = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : items.entrySet()) {
            int price = menu.find(e.getKey()).getPrice();
            total += price * e.getValue();
            unitPrices.put(e.getKey(), price);   // 주문 시점의 가격을 기록
        }
        Order order = new Order(nextId++, tableNo, items, unitPrices, total, status, time, kitchenOrder);
        orders.add(order);
        return order;
    }

    /*
     * 주문 취소
     * 주방 주문은 조리를 시작하기 전(접수), 홀 주문은 가져다주기 전(서빙 대기)에만 가능.
     */
    public void cancel(Order order) throws Exception {
        boolean cancellable = order.getStatus() == OrderStatus.RECEIVED
                || (!order.isKitchenOrder() && order.getStatus() == OrderStatus.READY);
        if(!cancellable) {
            throw new Exception("#" + order.getId() + " 주문은 이미 " + order.getStatus().getLabel()
                    + " 상태라 취소할 수 없습니다.");
        }
        orders.remove(order);
    }

    public List<Order> getAll() {
        return new ArrayList<>(orders);
    }
}
