package restaurant.file;

import restaurant.model.BusinessDay;
import restaurant.model.MenuItem;
import restaurant.model.Order;
import restaurant.code.OrderStatus;
import restaurant.code.PaymentMethod;
import restaurant.manager.DailyReport;
import restaurant.model.Table;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 메뉴와 주문을 CSV 파일로 저장 및 불러오기.
 *
 * data/menu.csv  - 메뉴 파일- 이름,가격,품절,주방조리
 * data/orders.csv - 주문내역 파일 - 번호,테이블,메뉴(메뉴:수량:단가),합계,상태,주문시각,결제수단,결제시각
 * data/tables.csv - 테이블정보 파일 - 번호,X,Y
 * data/business.csv - 업무상태 파일 - 상태,개시시각,취소건수 (영업 중이면 OPEN, 아니면 CLOSED)
 * data/daily_sales.csv - 핀매내역 파일 - 영업일,개시,마감,결제건수,매출,카드,현금,취소건수(영업 마감할 때마다 한 줄 추가)
 * data/daily_menu.csv  - 판매메뉴 파일 - 영업일,메뉴,수량,금액 (영업 마감할 때마다 메뉴 수만큼 추가)
 * data/reports/날짜.txt - 사람이 읽는 정산서 파일
 * data/logs/날짜.log - 운영 기록 (주문·조리·서빙·결제·메뉴 변경 등을 시각과 함께 이어 씀)
 */
public class FileManager {
    private static final String MENU_HEADER = "이름,가격,품절,주방조리";
    private static final String ORDER_HEADER = "번호,테이블,메뉴,합계,상태,주문시각,결제수단,결제시각,구분";

    private final File dir; //경로
    private final File menuFile; //메뉴 파일
    private final File ordersFile; //주문내역 파일
    private final File tablesFile; //테이블정보 파일
    private final File businessFile; //업무상태 파일
    private final File dailySalesFile; //핀매내역 파일
    private final File dailyMenuFile; //판매메뉴 파일
    private final File reportsDir; //사람이 읽는 정산서 파일
    private final File logsDir; //운영 기록
    private final List<String> warnings = new ArrayList<>(); //화면에 보여줄 경고

    public FileManager(String dirName) {
        dir = new File(dirName);
        menuFile = new File(dir, "menu.csv");
        ordersFile = new File(dir, "orders.csv");
        tablesFile = new File(dir, "tables.csv");
        businessFile = new File(dir, "business.csv");
        dailySalesFile = new File(dir, "daily_sales.csv");
        dailyMenuFile = new File(dir, "daily_menu.csv");
        reportsDir = new File(dir, "reports");
        logsDir = new File(dir, "logs");
    }

    /* 쌓인 경고를 꺼내고 비운다. */
    public List<String> takeWarnings() {
        List<String> copy = new ArrayList<>(warnings);
        warnings.clear();
        return copy;
    }

    // ---------------- 메뉴 ----------------
    
    /* 메뉴 파일이 없으면 null. 형식이 잘못된 줄은 건너뛴다. */
    public List<MenuItem> loadMenu() throws IOException {
        if (!menuFile.exists()) {
            return null;
        }
        List<MenuItem> list = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new FileReader(menuFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank() || line.startsWith("이름,")) {
                    continue;   // 빈 줄, 제목 줄
                }
                String[] f = line.split(",");
                try {
                    String name = f[0].trim();
                    int price = Integer.parseInt(f[1].trim());
                    if (name.isEmpty() || price <= 0) {
                        warnings.add("menu.csv 이름이 없거나 가격이 0 이하인 줄을 건너뜀: " + line);
                        continue;
                    }
                    boolean soldOut = Boolean.parseBoolean(f[2].trim());
                    boolean kitchen = Boolean.parseBoolean(f[3].trim());
                    list.add(new MenuItem(name, price, soldOut, kitchen));
                } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
                    warnings.add("menu.csv 형식이 잘못된 줄을 건너뜀: " + line);
                }
            }
        }
        return list;
    }

    /* 메뉴 저장 */
    public void saveMenu(List<MenuItem> items) throws IOException {
        dir.mkdirs();   // data 폴더가 없으면 만든다
        try (PrintWriter out = new PrintWriter(new FileWriter(menuFile, StandardCharsets.UTF_8))) {
            out.println(MENU_HEADER);
            for (MenuItem m : items) {
                out.println(m.getName() + "," + m.getPrice() + "," + m.isSoldOut() + "," + m.isKitchen());
            }
        }
    }

    // ---------------- 테이블 배치 ----------------

    /** 테이블 파일이 없으면 null. 형식이 잘못된 줄은 건너뛴다. */
    public List<Table> loadTables() throws IOException {
        if (!tablesFile.exists()) {
            return null;
        }
        List<Table> list = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new FileReader(tablesFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank() || line.startsWith("번호,")) {
                    continue;
                }
                String[] f = line.split(",");
                try {
                    list.add(new Table(Integer.parseInt(f[0].trim()), Integer.parseInt(f[1].trim()),
                            Integer.parseInt(f[2].trim())));
                } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
                    warnings.add("tables.csv 형식이 잘못된 줄을 건너뜀: " + line);
                }
            }
        }
        return list;
    }

    /* 테이블 정보 저장 */
    public void saveTables(List<Table> tables) throws IOException {
        dir.mkdirs();
        try (PrintWriter out = new PrintWriter(new FileWriter(tablesFile, StandardCharsets.UTF_8))) {
            out.println("번호,X,Y");
            for (Table t : tables) {
                out.println(t.getNo() + "," + t.getX() + "," + t.getY());
            }
        }
    }

    // ---------------- 운영 기록 ----------------

    /* 운영 기록 한 줄을 오늘 날짜의 로그 파일 끝에 이어 쓴다. "[15:27:03] 2번 테이블 주문 #9 접수 ..." */
    public void appendLog(LocalDateTime time, String message) throws IOException {
        logsDir.mkdirs();
        File logFile = new File(logsDir, time.toLocalDate() + ".log");
        try (PrintWriter out = new PrintWriter(new FileWriter(logFile, StandardCharsets.UTF_8, true))) {   // true = 이어 쓰기
            // 초가 0이어도 "20:54:00"처럼 항상 시:분:초로 쓴다 (toString()은 초가 0이면 "20:54"로 줄여 씀)
            out.println("[" + time.format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " + message);
        }
    }

    // ---------------- 영업 개시·마감 ----------------

    /* 영업 중이면 그 영업 정보, 아니면(파일이 없거나 CLOSED) null */
    public BusinessDay loadBusiness() throws IOException {
        if (!businessFile.exists()) {
            return null;
        }
        try (BufferedReader in = new BufferedReader(new FileReader(businessFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (!line.startsWith("OPEN,")) {
                    continue;   // 제목 줄이나 CLOSED
                }
                String[] f = line.split(",");
                try {
                    return new BusinessDay(LocalDateTime.parse(f[1].trim()), Integer.parseInt(f[2].trim()));
                } catch (ArrayIndexOutOfBoundsException | NumberFormatException | DateTimeParseException e) {
                    warnings.add("business.csv 형식이 잘못되어 영업 전 상태로 시작합니다: " + line);
                }
            }
        }
        return null;
    }

    /* day 영업 중이면 그 정보, 마감했으면 null */
    public void saveBusiness(BusinessDay day) throws IOException {
        dir.mkdirs();
        try (PrintWriter out = new PrintWriter(new FileWriter(businessFile, StandardCharsets.UTF_8))) {
            out.println("상태,개시시각,취소건수");
            if (day == null) {
                out.println("CLOSED,-,0");
            } else {
                out.println("OPEN," + day.getOpenedAt().withNano(0) + "," + day.getCancelCount());
            }
        }
    }

    /*
     * 마감 정산서를 저장한다. daily_sales.csv와 daily_menu.csv에는 한 줄씩 이어 쓰고,
     * reports 폴더에 정산서 글을 새 파일로 만든다.
     */
    public File saveDailyReport(DailyReport r) throws IOException {
        dir.mkdirs();

        // 1) 정산서 글 파일을 먼저 만든다. 여기서 실패하면 CSV에는 아무것도 쓰지 않는다.
        //    같은 날 두 번 마감하면 2026-12-31_2.txt 처럼 번호를 붙인다
        reportsDir.mkdirs();
        File report = new File(reportsDir, r.getBusinessDate() + ".txt");
        for (int n = 2; report.exists(); n++) {
            report = new File(reportsDir, r.getBusinessDate() + "_" + n + ".txt");
        }
        try (PrintWriter out = new PrintWriter(new FileWriter(report, StandardCharsets.UTF_8))) {
            out.print(r.toText());
        }

        // 2) 영업일별 합계 한 줄
        boolean newSales = !dailySalesFile.exists();
        try (PrintWriter out = new PrintWriter(new FileWriter(dailySalesFile, StandardCharsets.UTF_8, true))) {   // true = 이어 쓰기
            if (newSales) {
                out.println("영업일,개시,마감,결제건수,매출,카드,현금,취소건수");
            }
            out.println(r.getBusinessDate() + "," + r.getOpenedAt().withNano(0) + "," + r.getClosedAt().withNano(0) + ","
                    + r.getPaidCount() + "," + r.getTotalSales() + "," + r.getCardSales() + "," + r.getCashSales() + ","
                    + r.getCancelCount());
        }

        // 3) 메뉴별 판매
        boolean newMenu = !dailyMenuFile.exists();
        try (PrintWriter out = new PrintWriter(new FileWriter(dailyMenuFile, StandardCharsets.UTF_8, true))) {
            if (newMenu) {
                out.println("영업일,메뉴,수량,금액");
            }
            for (Map.Entry<String, int[]> e : r.getMenuSales().entrySet()) {
                out.println(r.getBusinessDate() + "," + e.getKey() + "," + e.getValue()[0] + "," + e.getValue()[1]);
            }
        }
        return report;
    }

    /* 지난 영업 마감 기록 (daily_sales.csv). 파일이 없으면 빈 목록 */
    public List<DailyReport> loadDailySales() throws IOException {
        List<DailyReport> list = new ArrayList<>();
        if (!dailySalesFile.exists()) {
            return list;
        }
        try (BufferedReader in = new BufferedReader(new FileReader(dailySalesFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank() || line.startsWith("영업일,")) {
                    continue;
                }
                String[] f = line.split(",");
                try {
                    list.add(new DailyReport(LocalDate.parse(f[0]), LocalDateTime.parse(f[1]), LocalDateTime.parse(f[2]),
                            Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5]),
                            Integer.parseInt(f[6]), Integer.parseInt(f[7])));
                } catch (ArrayIndexOutOfBoundsException | NumberFormatException | DateTimeParseException e) {
                    warnings.add("daily_sales.csv 형식이 잘못된 줄을 건너뜀: " + line);
                }
            }
        }
        return list;
    }

    // ---------------- 주문 ----------------

    /* 주문 파일이 없으면 빈 목록. 형식이 잘못된 줄은 건너뛴다. */
    public List<Order> loadOrders() throws IOException {
        List<Order> list = new ArrayList<>();
        if (!ordersFile.exists()) {
            return list;
        }
        try (BufferedReader in = new BufferedReader(new FileReader(ordersFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank() || line.startsWith("번호,")) {
                    continue;   // 빈 줄, 제목 줄
                }
                try {
                    list.add(parseOrder(line));
                } catch (ArrayIndexOutOfBoundsException | IllegalArgumentException | DateTimeParseException e) {
                    // NumberFormatException도 IllegalArgumentException의 한 종류라서 함께 잡힌다
                    warnings.add("orders.csv 형식이 잘못된 줄을 건너뜀: " + line);
                }
            }
        }
        return list;
    }

    /* 
     * 저장할 주문을 한줄로
     * "3,1,김치찌개:2:9000/공기밥:1:1000,19000,PAID,2026-12-04T17:40:12,CARD,2026-12-04T18:02:30"
     */
    private Order parseOrder(String line) {
        String[] f = line.split(",");
        Map<String, Integer> items = new LinkedHashMap<>();
        Map<String, Integer> prices = new LinkedHashMap<>();
        for (String part : f[2].split("/")) {
            String[] kv = part.split(":");   // 메뉴:수량:단가
            items.put(kv[0], Integer.parseInt(kv[1]));
            prices.put(kv[0], Integer.parseInt(kv[2]));
        }
        LocalDateTime orderedAt = LocalDateTime.parse(f[5]);
        boolean kitchenOrder = f[8].trim().equals("KITCHEN");
        Order order = new Order(Integer.parseInt(f[0]), Integer.parseInt(f[1]), items, prices,
                Integer.parseInt(f[3]), OrderStatus.valueOf(f[4].trim()), orderedAt, kitchenOrder);
        if (order.getStatus() == OrderStatus.PAID) {
            order.pay(PaymentMethod.valueOf(f[6]), LocalDateTime.parse(f[7]));
        }
        return order;
    }

    /* 주문내역 저장 */
    public void saveOrders(List<Order> orders) throws IOException {
        dir.mkdirs();
        try (PrintWriter out = new PrintWriter(new FileWriter(ordersFile, StandardCharsets.UTF_8))) {
            out.println(ORDER_HEADER);
            for (Order o : orders) {
                StringBuilder items = new StringBuilder();
                for (Map.Entry<String, Integer> e : o.getItems().entrySet()) {
                    if (items.length() > 0) {
                        items.append('/');
                    }
                    items.append(e.getKey()).append(':').append(e.getValue()).append(':').append(o.getUnitPrice(e.getKey()));
                }
                String payment = (o.getPaymentMethod() == null) ? "-" : o.getPaymentMethod().name();
                String paidAt = (o.getPaidAt() == null) ? "-" : o.getPaidAt().withNano(0).toString();
                out.println(o.getId() + "," + o.getTableNo() + "," + items + "," + o.getTotal() + ","
                        + o.getStatus().name() + "," + o.getOrderedAt().withNano(0) + "," + payment + "," + paidAt + ","
                        + (o.isKitchenOrder() ? "KITCHEN" : "HALL"));
            }
        }
    }
}
