package restaurant.manager;

import restaurant.code.OrderStatus;
import restaurant.code.PaymentMethod;
import restaurant.model.Order;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 결제가 끝난 주문들로 매출 통계를 계산한다.
 * 만들 때 한 번 계산해 두고, 화면은 get 메소드로 결과만 가져간다.
 */
public class SalesStatistics {
    private int totalSales; //총 판매수량
    private int paidCount;   //결제 횟수 (한 테이블에서 한 번에 결제한 주문들은 1건)
    private final Set<String> payments = new HashSet<>();   //"테이블|결제시각" (결제 1번 = 1개)
    private int todaySales; //총 판매금액
    private final Map<String, Integer> menuQuantities = new HashMap<>(); //메뉴 -> 판매 수량
    private final Map<String, Integer> menuAmounts = new HashMap<>(); //메뉴 -> 판매 금액
    private final Map<LocalDate, Integer> salesByDate = new TreeMap<>(); //날짜 -> 매출 (날짜순 정렬)
    private final Map<Integer, Integer> salesByTable = new TreeMap<>(); //테이블 -> 매출 (번호순 정렬)
    private final Map<PaymentMethod, Integer> salesByMethod = new LinkedHashMap<>(); //결제 수단 -> 매출

    /* 전체 기간 */
    public SalesStatistics(List<Order> orders) {
        this(orders, null, null);
    }

    /*
     * 결제일이 from ~ to(둘 다 포함)인 주문만 계산한다.
     * - from 시작일 (null이면 처음부터)
     * - to   종료일 (null이면 끝까지)
     */
    public SalesStatistics(List<Order> orders, LocalDate from, LocalDate to) {
        for (PaymentMethod m : PaymentMethod.values()) {
            salesByMethod.put(m, 0);   //결제가 없는 수단도 0원으로 보이게
        }
        LocalDate today = LocalDate.now();

        for (Order o : orders) {
            if (o.getStatus() != OrderStatus.PAID) {
                continue;   //결제가 끝난 주문만 매출로 센다
            }
            int amount = o.getTotal();
            LocalDate date = o.getPaidAt().toLocalDate();
            if ((from != null && date.isBefore(from)) || (to != null && date.isAfter(to))) {
                continue;   //기간 밖
            }

            totalSales += amount;
            //메뉴마다 주문이 나뉘어 있어도, 같은 테이블에서 같은 시각에 결제한 것은 결제 1건이다
            if (payments.add(o.getTableNo() + "|" + o.getPaidAt())) {
                paidCount++;
            }
            if (date.equals(today)) {
                todaySales += amount;
            }
            salesByDate.merge(date, amount, Integer::sum);
            salesByTable.merge(o.getTableNo(), amount, Integer::sum);
            salesByMethod.merge(o.getPaymentMethod(), amount, Integer::sum);
            for (Map.Entry<String, Integer> e : o.getItems().entrySet()) {
                menuQuantities.merge(e.getKey(), e.getValue(), Integer::sum);
                menuAmounts.merge(e.getKey(), e.getValue() * o.getUnitPrice(e.getKey()), Integer::sum);
            }
        }
    }

    public int getTotalSales() { return totalSales; }
    public int getPaidCount() { return paidCount; }
    public int getTodaySales() { return todaySales; }

    /* 매출이 있었던 날 수 */
    public int getSalesDays() {
        return salesByDate.size();
    }

    /* 하루 평균 매출 (매출이 있었던 날 기준, 없으면 0) */
    public int getDailyAverage() {
        return salesByDate.isEmpty() ? 0 : totalSales / salesByDate.size();
    }

    /* 결제 1건당 평균 금액 (결제가 없으면 0) */
    public int getAverage() {
        return paidCount == 0 ? 0 : totalSales / paidCount;
    }

    /* 메뉴별 판매 수량. 많이 팔린 순서로 정렬해서 돌려준다. */
    public List<Map.Entry<String, Integer>> getMenuRanking() {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(menuQuantities.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());   //수량 내림차순
        return list;
    }

    /* 메뉴의 판매 금액 (주문할 때의 단가 기준) */
    public int getMenuAmount(String menuName) {
        return menuAmounts.getOrDefault(menuName, 0);
    }

    public Map<LocalDate, Integer> getSalesByDate() { return salesByDate; }
    public Map<Integer, Integer> getSalesByTable() { return salesByTable; }
    public Map<PaymentMethod, Integer> getSalesByMethod() { return salesByMethod; }
}
