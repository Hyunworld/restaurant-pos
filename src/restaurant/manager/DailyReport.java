package restaurant.manager;

import restaurant.code.OrderStatus;
import restaurant.code.PaymentMethod;
import restaurant.model.BusinessDay;
import restaurant.model.Order;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 영업 마감 정산서. 영업 개시부터 마감까지 결제된 주문을 모아 계산한다.
 */
public class DailyReport {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final LocalDate businessDate; //영업일(영업개시일)
    private final LocalDateTime openedAt; //영업시작시간
    private final LocalDateTime closedAt; //영업종료시간
    private int paidCount; //결제건수
    private int totalSales; //총매출
    private int cardSales; //카드결제금액
    private int cashSales; //현금결제금액
    private final int cancelCount; //주문취소수
    private final Map<String, int[]> menuSales = new LinkedHashMap<>(); //메뉴 -> {수량, 금액}

    /* 영업 마감 : 이번 영업 동안 결제된 주문으로 정산서를 만든다. */
    public DailyReport(BusinessDay day, LocalDateTime closedAt, List<Order> orders) {
        this.businessDate = day.getBusinessDate();
        this.openedAt = day.getOpenedAt();
        this.closedAt = closedAt;
        this.cancelCount = day.getCancelCount();

        Map<String, int[]> menu = new LinkedHashMap<>();
        Set<String> payments = new HashSet<>(); //"테이블|결제시각"
        for (Order o : orders) {
            if (o.getStatus() != OrderStatus.PAID || o.getPaidAt().isBefore(openedAt) || o.getPaidAt().isAfter(closedAt)) {
                continue; //이번 영업 동안 결제된 주문만
            }
            if (payments.add(o.getTableNo() + "|" + o.getPaidAt())) {
                paidCount++; //같은 테이블에서 한 번에 결제한 주문들은 결제 1건
            }
            totalSales += o.getTotal();
            if (o.getPaymentMethod() == PaymentMethod.CARD) {
                cardSales += o.getTotal();
            } else {
                cashSales += o.getTotal();
            }
            for (Map.Entry<String, Integer> e : o.getItems().entrySet()) {
                int[] qtyAmount = menu.computeIfAbsent(e.getKey(), k -> new int[2]);
                qtyAmount[0] += e.getValue();
                qtyAmount[1] += e.getValue() * o.getUnitPrice(e.getKey());
            }
        }
        //많이 팔린 순서로 정렬해서 저장
        List<Map.Entry<String, int[]>> list = new ArrayList<>(menu.entrySet());
        list.sort((a, b) -> b.getValue()[0] - a.getValue()[0]);
        for (Map.Entry<String, int[]> e : list) {
            menuSales.put(e.getKey(), e.getValue());
        }
    }

    /* 파일(daily_sales.csv)에서 불러올 때: 메뉴별 내역 없이 합계만 */
    public DailyReport(LocalDate businessDate, LocalDateTime openedAt, LocalDateTime closedAt,
                       int paidCount, int totalSales, int cardSales, int cashSales, int cancelCount) {
        this.businessDate = businessDate;
        this.openedAt = openedAt;
        this.closedAt = closedAt;
        this.paidCount = paidCount;
        this.totalSales = totalSales;
        this.cardSales = cardSales;
        this.cashSales = cashSales;
        this.cancelCount = cancelCount;
    }

    public LocalDate getBusinessDate() { return businessDate; }
    public LocalDateTime getOpenedAt() { return openedAt; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public int getPaidCount() { return paidCount; }
    public int getTotalSales() { return totalSales; }
    public int getCardSales() { return cardSales; }
    public int getCashSales() { return cashSales; }
    public int getCancelCount() { return cancelCount; }

    /* 메뉴별 {수량, 금액}, 많이 팔린 순서 */
    public Map<String, int[]> getMenuSales() {
        return new LinkedHashMap<>(menuSales);
    }

    /* ex) "9시간 5분" */
    public String getOperatingTimeText() {
        long minutes = Duration.between(openedAt, closedAt).toMinutes();
        return (minutes / 60) + "시간 " + (minutes % 60) + "분";
    }

    /* 한글은 글자 폭이 2칸이므로 폭을 계산해서 뒤에 공백을 채운다.(정산서 칸 맞춤용) */
    private static String padRight(String text, int width) {
        int w = 0;
        for (char ch : text.toCharArray()) {
            w += (ch >= '가' && ch <= '힣') ? 2 : 1;
        }
        return text + " ".repeat(Math.max(1, width - w));
    }

    /** 정산서 글 (화면과 reports/날짜.txt 파일에 그대로 쓴다) */
    public String toText() {
        StringBuilder sb = new StringBuilder();
        sb.append("========================================\n");
        sb.append("              영업 마감 정산서\n");
        sb.append("========================================\n");
        sb.append("영업일      ").append(businessDate).append('\n');
        sb.append("영업 개시   ").append(openedAt.format(DATE_TIME)).append('\n');
        sb.append("영업 마감   ").append(closedAt.format(DATE_TIME)).append('\n');
        sb.append("영업 시간   ").append(getOperatingTimeText()).append('\n');
        sb.append("----------------------------------------\n");
        sb.append(String.format("총 매출     %,d원%n", totalSales));
        sb.append(String.format("결제 건수   %d건%n", paidCount));
        sb.append(String.format("  카드      %,d원%n", cardSales));
        sb.append(String.format("  현금      %,d원%n", cashSales));
        sb.append(String.format("주문 취소   %d건%n", cancelCount));
        sb.append("----------------------------------------\n");
        sb.append("메뉴별 판매\n");
        if (menuSales.isEmpty()) {
            sb.append("  (판매 없음)\n");
        }
        for (Map.Entry<String, int[]> e : menuSales.entrySet()) {
            sb.append("  ").append(padRight(e.getKey(), 10))
              .append(String.format("%3d개  %,10d원%n", e.getValue()[0], e.getValue()[1]));
        }
        sb.append("========================================\n");
        return sb.toString();
    }
}
