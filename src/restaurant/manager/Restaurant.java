package restaurant.manager;

import restaurant.code.OrderStatus;
import restaurant.code.PaymentMethod;
import restaurant.file.FileManager;
import restaurant.listener.RestaurantListener;
import restaurant.model.BusinessDay;
import restaurant.model.MenuItem;
import restaurant.model.Order;
import restaurant.model.Table;

import java.io.File;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 식당 전체를 관리하는 중심 클래스.
 * 창(화면)들은 이 클래스의 메소드만 호출하고, Menu·OrderManager·FileManager를 직접 건드리지 않는다.
 * 데이터가 바뀌면 파일에 저장하고, 등록된 모든 리스너(창)에 알린다.
 *
 * 화면(이벤트 분배 스레드)과 시계 스레드가 동시에 접근하므로 데이터를 다루는 메소드는 synchronized로 동기화한다.
 */
public class Restaurant {
    public static final int DELAY_SECONDS = 900; //주문 후 15분이 지나도 안 나가면 지연 표시

    private final FileManager fileManager;
    private final Menu menu;
    private final OrderManager orderManager;
    private final TableManager tableManager;
    private final List<RestaurantListener> listeners = new ArrayList<>(); //리스너
    private final List<String> startupMessages = new ArrayList<>(); //프로그램 시작 때 화면에 보여줄 메시지
    private BusinessDay business; //영업 중이면 이번 영업 정보, 영업 전이면 null
    private final List<DailyReport> closingHistory = new ArrayList<>(); //지난 영업 마감 기록

    /* 초기 데이터 세팅 */
    public Restaurant() {
        fileManager = new FileManager("data");
        List<MenuItem> loadedMenu = null;
        List<Order> loadedOrders = null;
        List<Table> loadedTables = null;
        try {
            loadedMenu = fileManager.loadMenu();
            loadedOrders = fileManager.loadOrders();
            loadedTables = fileManager.loadTables();
            business = fileManager.loadBusiness();
            closingHistory.addAll(fileManager.loadDailySales());
        } catch (IOException e) {
            startupMessages.add("[경고] 저장 파일을 읽지 못해 기본값으로 시작합니다: " + e.getMessage());
        }
        startupMessages.addAll(fileManager.takeWarnings());
        menu = new Menu(loadedMenu);
        orderManager = new OrderManager(menu, loadedOrders);
        tableManager = new TableManager(loadedTables);

        //결제 전 주문이 남아 있는데 테이블이 없으면 테이블을 다시 만들어 결제할 수 있게 한다
        for (Order o : orderManager.getAll()) {
            if(o.getStatus() != OrderStatus.PAID && !tableManager.exists(o.getTableNo())) {
                tableManager.restore(o.getTableNo());
                startupMessages.add("[경고] 결제 전 주문 #" + o.getId() + "의 " + o.getTableNo()
                        + "번 테이블이 없어서 다시 만들었습니다.");
            }
        }
        //불러오기 결과는 화면에는 보이지 않고 로그 파일에만 남긴다
        writeLogFile(String.format("프로그램 시작: 메뉴 %d개, 테이블 %d개, 주문 %d건, 마감 기록 %d일 불러옴",
                menu.getAll().size(), tableManager.getAll().size(), orderManager.getAll().size(), closingHistory.size()));
        for (String warning : startupMessages) {
            writeLogFile(warning);
        }
        if(business != null) {
            startupMessages.add(business.getOpenedAt().format(DateTimeFormatter.ofPattern("MM/dd HH:mm"))
                    + "에 개시한 영업을 이어서 합니다.");
        } else {
            startupMessages.add("[영업 개시] 버튼을 눌러 영업을 시작하세요.");
        }
        saveMenu();     //처음 실행이면 빈 menu.csv를 만들어 둔다
        saveTables();   //처음 실행이면 빈 tables.csv를 만들어 둔다
    }

    /* 프로그램 시작 때 화면에 보여줄 경고와 안내 (POS 창이 기록 칸에 보여준다) */
    public synchronized List<String> getStartupMessages() {
        return new ArrayList<>(startupMessages);
    }

    //---------------- 리스너 ----------------

    public synchronized void addListener(RestaurantListener listener) {
        listeners.add(listener);
    }

    public synchronized void removeListener(RestaurantListener listener) {
        listeners.remove(listener);
    }

    /* 알림을 보내는 도중 목록이 바뀌어도 문제가 없도록 복사본을 쓴다. */
    private synchronized List<RestaurantListener> listenersCopy() {
        return new ArrayList<>(listeners);
    }

    /* 운영 기록: 화면(리스너)에 보여주고 로그 파일에도 남긴다. */
    private void log(String message) {
        writeLogFile(message);
        for (RestaurantListener l : listenersCopy()) {
            l.log(message);
        }
    }

    /* 로그 파일에만 쓴다. 실패해도 프로그램은 계속 동작한다. (화면에 알릴 수는 없으므로 무시) */
    private void writeLogFile(String message) {
        try {
            fileManager.appendLog(LocalDateTime.now(), message);
        } catch (IOException e) {
            //로그 파일을 못 쓰는 상황(폴더 권한 등)에서 다시 log()를 부르면 무한 반복이 되므로 여기서 멈춘다
        }
    }

    private void notifyOrdersChanged() {
        for (RestaurantListener l : listenersCopy()) {
            l.ordersChanged();
        }
    }

    private void notifyMenuChanged() {
        for (RestaurantListener l : listenersCopy()) {
            l.menuChanged();
        }
    }

    private void notifyBusinessChanged() {
        for (RestaurantListener l : listenersCopy()) {
            l.businessChanged();
        }
    }

    private void notifyTablesChanged() {
        for (RestaurantListener l : listenersCopy()) {
            l.tablesChanged();
        }
    }

    /* 시계 스레드가 1초마다 호출한다. */
    void tick() {
        for (RestaurantListener l : listenersCopy()) {
            l.clockTick();
        }
    }

    //---------------- 영업 개시·마감 ----------------

    public synchronized boolean isOpen() {
        return business != null;
    }

    /* 이번 영업을 개시한 시각 (영업 전이면 null) */
    public synchronized LocalDateTime getOpenedAt() {
        return business == null ? null : business.getOpenedAt();
    }

    /* 영업을 개시한다. */
    public void openBusiness() throws Exception {
        synchronized (this) {
            if(business != null) {
                throw new Exception("이미 영업 중입니다.");
            }
            business = new BusinessDay(LocalDateTime.now(), 0);
        }
        saveBusiness();
        log("영업 개시 (" + business.getOpenedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + ")");
        notifyBusinessChanged();
    }

    /*
     * 영업을 마감하고 정산서를 만들어 저장한다.
     */
    public DailyReport closeBusiness() throws Exception {
        DailyReport report;
        File reportFile;
        synchronized (this) {
            if(business == null) {
                throw new Exception("영업 중이 아닙니다.");
            }
            // 결제 전 주문이 남은 테이블을 모은다
            Set<Integer> unpaidTables = new TreeSet<>();
            for (Order o : orderManager.getAll()) {
                if(o.getStatus() != OrderStatus.PAID) {
                    unpaidTables.add(o.getTableNo());
                }
            }
            if(!unpaidTables.isEmpty()) {
                String tables = unpaidTables.toString().replaceAll("[\\[\\]]", "");   // [2, 5] → 2, 5
                throw new Exception("결제 전 주문이 남아 있습니다: " + tables + "번 테이블");
            }
            report = new DailyReport(business, LocalDateTime.now(), orderManager.getAll());
            try {
                reportFile = fileManager.saveDailyReport(report);
            } catch (IOException e) {
                throw new Exception("정산서를 저장하지 못해 마감을 취소합니다: " + e.getMessage());
            }
            closingHistory.add(report);
            business = null;
        }
        saveBusiness();
        log(String.format("영업 마감: 매출 %,d원, 결제 %d건 → 정산서 저장 (%s)",
                report.getTotalSales(), report.getPaidCount(), reportFile.getPath()));
        notifyBusinessChanged();
        return report;
    }

    /* 이번 영업의 매출 (영업 전이면 0) */
    public synchronized int getCurrentSales() {
        if(business == null) {
            return 0;
        }
        int sum = 0;
        for (Order o : orderManager.getAll()) {
            if(o.getStatus() == OrderStatus.PAID && !o.getPaidAt().isBefore(business.getOpenedAt())) {
                sum += o.getTotal();
            }
        }
        return sum;
    }

    /* 지난 영업 마감 기록 */
    public synchronized List<DailyReport> getClosingHistory() {
        return new ArrayList<>(closingHistory);
    }

    //---------------- 테이블 배치 ----------------

    public synchronized List<Table> getTables() {
        return tableManager.getAll();
    }

    public synchronized boolean tableExists(int no) {
        return tableManager.exists(no);
    }

    /* 테이블 하나 추가 */
    public int addTable() throws Exception {
        Table t;
        synchronized (this) {
            t = tableManager.add();
        }
        saveTables();
        notifyTablesChanged();
        return t.getNo();
    }

    /* 테이블 삭제 */
    public void removeTable(int no) throws Exception {
        synchronized (this) {
            if(!getUnpaidOrders(no).isEmpty()) {
                throw new Exception(no + "번 테이블에 결제 전 주문이 있어 삭제할 수 없습니다.");
            }
            tableManager.remove(no);
        }
        saveTables();
        notifyTablesChanged();
    }

    /* 배치도에서 테이블 위치를 옮긴다. */
    public void moveTable(int no, int x, int y) throws Exception {
        synchronized (this) {
            tableManager.move(no, x, y);
        }
        saveTables();
        notifyTablesChanged();
    }

    //---------------- 메뉴 관리 ----------------

    public synchronized List<MenuItem> getMenuItems() {
        return menu.getAll();
    }

    /* 메뉴 추가 */
    public void addMenu(String name, int price, boolean kitchen) throws Exception {
        MenuItem item;
        synchronized (this) {
            item = menu.add(name, price, kitchen);
        }
        saveMenu();
        log(String.format("메뉴 추가: %s %,d원 (%s)", item.getName(), price, kitchen ? "주방 조리" : "홀 제공"));
        notifyMenuChanged();
    }

    /* 메뉴 수정 */
    public void updateMenu(String name, int price, boolean kitchen) throws Exception {
        synchronized (this) {
            menu.update(name, price, kitchen);
        }
        saveMenu();
        log(String.format("메뉴 수정: %s %,d원 (%s)", name, price, kitchen ? "주방 조리" : "홀 제공"));
        notifyMenuChanged();
    }

    /* 메뉴 삭제 */
    public void removeMenu(String name) throws Exception {
        synchronized (this) {
            menu.remove(name);
        }
        saveMenu();
        log("메뉴 삭제: " + name);
        notifyMenuChanged();
    }

    /* 품절 여부 수정 */
    public void setSoldOut(String name, boolean soldOut) throws Exception {
        synchronized (this) {
            menu.setSoldOut(name, soldOut);
        }
        saveMenu();
        log(name + (soldOut ? " 품절 처리" : " 품절 해제"));
        notifyMenuChanged();
    }

    //---------------- 주문 ----------------

    /*
     * 주문을 받는다.
     * 주방 메뉴와 홀 제공 메뉴가 섞여 있으면 주문이 두 개로 나뉜다.
     */
    public List<Order> placeOrder(int tableNo, Map<String, Integer> items) throws Exception {
        if(!isOpen()) {
            throw new Exception("영업 개시 후 주문을 받을 수 있습니다.");
        }
        if(!tableExists(tableNo)) {
            throw new Exception("테이블을 먼저 선택하세요.");
        }
        List<Order> created;
        synchronized (this) {
            created = orderManager.placeOrder(tableNo, items);
        }
        saveOrders();
        for (Order o : created) {
            log(String.format("%d번 테이블 주문 #%d 접수: %s (%,d원) → %s", tableNo, o.getId(), o.getItemsText(),
                    o.getTotal(), o.isKitchenOrder() ? "주방" : "홀에서 바로 제공 (서빙 대기)"));
        }
        notifyOrdersChanged();
        return created;
    }

    /* 주문 취소 (주방 주문은 접수 상태, 홀 주문은 서빙 대기 상태에서만) */
    public void cancelOrder(Order order) throws Exception {
        synchronized (this) {
            orderManager.cancel(order);
            if(business != null) {
                business.addCancel();   // 정산서의 취소 건수
            }
        }
        saveOrders();
        saveBusiness();
        log(order.getTableNo() + "번 테이블 주문 #" + order.getId() + " 취소");
        notifyOrdersChanged();
    }

    /* 주방: 조리 시작 (접수 → 조리 중) */
    public void startCooking(Order order) throws Exception {
        changeStatus(order, OrderStatus.RECEIVED, OrderStatus.COOKING);
    }

    /* 주방: 조리 완료 (조리 중 → 서빙 대기) */
    public void finishCooking(Order order) throws Exception {
        changeStatus(order, OrderStatus.COOKING, OrderStatus.READY);
        log(order.getTableNo() + "번 테이블 주문 #" + order.getId() + " 조리 완료 → 서빙해 주세요");
    }

    /* 홀: 서빙 완료 (서빙 대기 → 서빙 완료) */
    public void serve(Order order) throws Exception {
        changeStatus(order, OrderStatus.READY, OrderStatus.SERVED);
    }

    /* 주문 상태를 from에서 to로 바꾼다. 현재 상태가 from이 아니면 예외. */
    private void changeStatus(Order order, OrderStatus from, OrderStatus to) throws Exception {
        synchronized (this) {
            if(order.getStatus() != from) {
                throw new Exception("#" + order.getId() + " 주문은 지금 " + order.getStatus().getLabel()
                        + " 상태입니다. (" + from.getLabel() + " 상태에서만 가능)");
            }
            order.setStatus(to);
        }
        saveOrders();
        notifyOrdersChanged();
    }

    public synchronized List<Order> getOrders() {
        return orderManager.getAll();
    }

    /* 주어진 상태들 중 하나인 주문만 */
    public synchronized List<Order> getOrders(OrderStatus... statuses) {
        List<Order> result = new ArrayList<>();
        for (Order o : orderManager.getAll()) {
            for (OrderStatus s : statuses) {
                if(o.getStatus() == s) {
                    result.add(o);
                    break;
                }
            }
        }
        return result;
    }

    /* 테이블의 결제 전 주문 */
    public synchronized List<Order> getUnpaidOrders(int tableNo) {
        List<Order> result = new ArrayList<>();
        for (Order o : orderManager.getAll()) {
            if(o.getTableNo() == tableNo && o.getStatus() != OrderStatus.PAID) {
                result.add(o);
            }
        }
        return result;
    }

    /* 테이블의 결제 전 금액 합계 */
    public synchronized int getUnpaidTotal(int tableNo) {
        int sum = 0;
        for (Order o : getUnpaidOrders(tableNo)) {
            sum += o.getTotal();
        }
        return sum;
    }

    //---------------- 결제 ----------------

    /*
     * 테이블의 주문을 한꺼번에 결제.
     */
    public int pay(int tableNo, PaymentMethod method) throws Exception {
        int amount = 0;
        synchronized (this) {
            List<Order> unpaid = getUnpaidOrders(tableNo);
            if(unpaid.isEmpty()) {
                throw new Exception(tableNo + "번 테이블은 결제할 주문이 없습니다.");
            }
            for (Order o : unpaid) {
                if(o.getStatus() != OrderStatus.SERVED) {
                    throw new Exception("아직 서빙하지 않은 주문이 있습니다. (#" + o.getId() + " "
                            + o.getStatus().getLabel() + ")");
                }
            }
            LocalDateTime now = LocalDateTime.now();
            for (Order o : unpaid) {
                o.pay(method, now);
                amount += o.getTotal();
            }
        }
        saveOrders();
        log(String.format("%d번 테이블 %s 결제 %,d원", tableNo, method.getLabel(), amount));
        notifyOrdersChanged();
        for (RestaurantListener l : listenersCopy()) {
            l.paymentCompleted(tableNo, amount);
        }
        return amount;
    }

    /* 결제가 끝난 주문으로 계산한 매출 통계 (전체 기간) */
    public synchronized SalesStatistics getStatistics() {
        return new SalesStatistics(orderManager.getAll());
    }

    /* 결제일이 from ~ to인 주문만으로 계산한 매출 통계 (null이면 그쪽 끝 제한 없음) */
    public synchronized SalesStatistics getStatistics(LocalDate from, LocalDate to) {
        return new SalesStatistics(orderManager.getAll(), from, to);
    }

    //---------------- 파일 저장 ----------------

    private void saveMenu() {
        try {
            fileManager.saveMenu(getMenuItems());
        } catch (IOException e) {
            log("메뉴 저장 실패: " + e.getMessage());
        }
    }

    private void saveBusiness() {
        try {
            fileManager.saveBusiness(business);
        } catch (IOException e) {
            log("영업 상태 저장 실패: " + e.getMessage());
        }
    }

    private void saveTables() {
        try {
            fileManager.saveTables(getTables());
        } catch (IOException e) {
            log("테이블 배치 저장 실패: " + e.getMessage());
        }
    }

    private void saveOrders() {
        try {
            fileManager.saveOrders(getOrders());
        } catch (IOException e) {
            log("주문 저장 실패: " + e.getMessage());
        }
    }
}
