package restaurant.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 장바구니
 * 테이블 창마다 하나씩 있고, 주문하기 전에 담아 둔 메뉴와 수량을 관리한다.
 */
public class Cart {
    // 메뉴 -> 수량(LinkedHashMap이라 담은 순서가 유지)
    private final Map<MenuItem, Integer> items = new LinkedHashMap<>();

    /*
     * 장바구니 추가
     * 이미 담긴 메뉴면 수량을 더한다
     */
    public void add(MenuItem item, int qty) {
        items.merge(item, qty, Integer::sum); 
    }

    /*
     * 장바구니 목록에서 제거
     */
    public void remove(MenuItem item) {
        items.remove(item);
    }

    /*
     * 장바구니 목록 초기화
     */
    public void clear() {
        items.clear();
    }

    /*
     * 장바구니 비었는지 확인
     */
    public boolean isEmpty() {
        return items.isEmpty();
    }

    /*
     * 장바구니 합계 금액
     */
    public int getTotal() {
        int total = 0;
        for (Map.Entry<MenuItem, Integer> e : items.entrySet()) {
            total += e.getKey().getPrice() * e.getValue();
        }
        return total;
    }

    /* 담긴 메뉴 목록 */
    public List<MenuItem> getMenuItems() {
        return new ArrayList<>(items.keySet());
    }

    /* 주문할 때 넘기는 "메뉴 이름 -> 수량" */
    public Map<String, Integer> toOrderItems() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<MenuItem, Integer> e : items.entrySet()) {
            result.put(e.getKey().getName(), e.getValue());
        }
        return result;
    }

    /*
     * 화면 표시 글자
     * ex) "김치찌개 x2   18000원"
     */
    public String[] toDisplayArray() {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<MenuItem, Integer> e : items.entrySet()) {
            MenuItem m = e.getKey();
            lines.add(m.getName() + " x" + e.getValue() + "   " + (m.getPrice() * e.getValue()) + "원");
        }
        return lines.toArray(new String[0]);
    }
}
