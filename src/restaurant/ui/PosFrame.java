package restaurant.ui;

import restaurant.code.OrderStatus;
import restaurant.code.PaymentMethod;
import restaurant.listener.RestaurantListener;
import restaurant.manager.DailyReport;
import restaurant.manager.Restaurant;
import restaurant.model.Cart;
import restaurant.model.MenuItem;
import restaurant.model.Order;
import restaurant.model.Table;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;

/**
 * 카운터 POS 창. 프로그램의 메인 창이다.
 */
public class PosFrame extends JFrame implements RestaurantListener {
    private static final long serialVersionUID = 1L;

    private static final Color EMPTY = new Color(220, 220, 220);
    private static final Color COOKING = new Color(170, 220, 170);
    private static final Color READY = new Color(255, 190, 110);
    private static final Color EATING = new Color(170, 205, 240);

    private final Restaurant restaurant;
    private final Map<Integer, Cart> carts = new HashMap<>(); //테이블 번호 -> 장바구니 (테이블마다 따로)
    private int selectedTable = 1;

    private final FloorPanel floor;
    private final Border normalBorder = new JButton().getBorder(); //선택하지 않은 테이블의 테두리
    private final JCheckBox editCheck = new JCheckBox("배치 편집");
    private final JButton addTableBtn = new JButton("테이블 추가");
    private final JButton removeTableBtn = new JButton("테이블 삭제");
    private final JLabel todayLabel = new JLabel();
    private final JLabel businessLabel = new JLabel();
    private final JButton businessBtn = new JButton(); //[영업 개시] 또는 [영업 마감]
    private final JButton orderBtn = new JButton("주문");
    private final JLabel selectedLabel = new JLabel();
    private final JList<MenuItem> menuList = new JList<>();
    private final JComboBox<Integer> qtyCombo = new JComboBox<>(new Integer[]{1, 2, 3, 4, 5, 6, 7, 8, 9});
    private final JList<String> cartList = new JList<>();
    private final JLabel cartTotalLabel = new JLabel("합계: 0원");
    private final JList<Order> tableOrderList = new JList<>();
    //서빙 대기 목록: 화면(JList<String>)의 n번째 줄 = readyOrders의 n번째 주문
    private List<Order> readyOrders = new ArrayList<>();
    private final JList<String> readyList = new JList<>();
    private final JLabel payLabel = new JLabel("결제 금액: 0원");
    private final JComboBox<PaymentMethod> payCombo = new JComboBox<>(PaymentMethod.values());
    private final JTextArea logArea = new JTextArea(5, 60);

    private KitchenFrame kitchenFrame; //아직 만들지 않았으면 null (만든 뒤에는 보이기/숨기기만 한다)
    private final JButton kitchenBtn = new JButton("주방 화면 보기");
    private MenuFrame menuFrame;
    private StatsFrame statsFrame;

    public PosFrame(Restaurant restaurant) {
        this.restaurant = restaurant;
        this.floor = new FloorPanel(restaurant, this);

        setTitle("식당 POS - 카운터");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); //POS 창을 닫으면 프로그램 종료

        Container c = getContentPane();
        c.setLayout(new BorderLayout(10, 10));
        c.add(createTopPanel(), BorderLayout.NORTH);
        c.add(createTablePanel(), BorderLayout.WEST);
        c.add(createOrderPanel(), BorderLayout.CENTER);
        logArea.setEditable(false);
        c.add(new JScrollPane(logArea), BorderLayout.SOUTH);

        refreshAll();
        restaurant.addListener(this); //화면을 다 만든 뒤에 알림을 받기 시작
        for (String message : restaurant.getStartupMessages()) {
            log(message); //파일 오류 경고, 이어서 하는 영업 안내 (지난 기록은 data/logs 파일에 있음)
        }

        setSize(1380, 720);
        setLocation(10, 10);
        setVisible(true);
    }

    //---------------- 화면 구성 ----------------

    private JPanel createTopPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 5));
        JLabel title = new JLabel("POS");
        title.setFont(new Font("Dialog", Font.BOLD, 18));
        JButton menuBtn = new JButton("메뉴 관리");
        JButton statsBtn = new JButton("매출 통계");
        businessLabel.setFont(new Font("Dialog", Font.BOLD, 14));
        p.add(title);
        p.add(businessLabel);
        p.add(businessBtn);
        p.add(todayLabel);
        p.add(kitchenBtn);
        p.add(menuBtn);
        p.add(statsBtn);

        businessBtn.addActionListener(e -> toggleBusiness());
        kitchenBtn.addActionListener(e -> toggleKitchen());
        menuBtn.addActionListener(e -> openMenuFrame());
        statsBtn.addActionListener(e -> openStatsFrame());
        return p;
    }

    /* 왼쪽: 매장 배치도 + 배치 편집 버튼 */
    private JPanel createTablePanel() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("매장 배치도"));
        top.add(editCheck);
        top.add(addTableBtn);
        top.add(removeTableBtn);
        p.add(top, BorderLayout.NORTH);
        p.add(floor, BorderLayout.CENTER);

        //배치도 아래: 선택한 테이블 결제
        JPanel payPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton payBtn = new JButton("결제");
        payBtn.setFont(new Font("Dialog", Font.BOLD, 14));
        payLabel.setFont(new Font("Dialog", Font.BOLD, 14));
        payPanel.add(payLabel);
        payPanel.add(payCombo);
        payPanel.add(payBtn);
        p.add(payPanel, BorderLayout.SOUTH);
        payBtn.addActionListener(e -> pay());

        editCheck.setToolTipText("체크하면 테이블을 끌어서 옮기거나 추가·삭제할 수 있습니다. 위치는 자동 저장됩니다.");
        addTableBtn.setEnabled(false);    //배치 편집을 켰을 때만 사용
        removeTableBtn.setEnabled(false);
        editCheck.addItemListener(e -> {
            boolean on = editCheck.isSelected();
            floor.setEditMode(on);
            addTableBtn.setEnabled(on);
            removeTableBtn.setEnabled(on);
        });
        addTableBtn.addActionListener(e -> addTable());
        removeTableBtn.addActionListener(e -> removeTable());

        p.setPreferredSize(new Dimension(450, 0));
        return p;
    }

    /* 오른쪽: 선택한 테이블의 주문 입력·주문 내역·결제 */
    private JPanel createOrderPanel() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        selectedLabel.setFont(new Font("Dialog", Font.BOLD, 16));
        p.add(selectedLabel, BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(1, 3, 10, 0));

        //1. 메뉴판
        JPanel menuPanel = new JPanel(new BorderLayout());
        menuPanel.add(new JLabel("메뉴판 (더블클릭하면 담기)"), BorderLayout.NORTH);
        menuPanel.add(new JScrollPane(menuList), BorderLayout.CENTER);
        JPanel menuButtons = new JPanel(new FlowLayout());
        JButton addBtn = new JButton("담기");
        menuButtons.add(new JLabel("수량"));
        menuButtons.add(qtyCombo);
        menuButtons.add(addBtn);
        menuPanel.add(menuButtons, BorderLayout.SOUTH);
        center.add(menuPanel);

        //2. 장바구니
        JPanel cartPanel = new JPanel(new BorderLayout());
        cartPanel.add(new JLabel("장바구니"), BorderLayout.NORTH);
        cartPanel.add(new JScrollPane(cartList), BorderLayout.CENTER);
        JPanel cartButtons = new JPanel(new FlowLayout());
        JButton removeBtn = new JButton("빼기");
        cartButtons.add(cartTotalLabel);
        cartButtons.add(removeBtn);
        cartButtons.add(orderBtn);
        cartPanel.add(cartButtons, BorderLayout.SOUTH);
        center.add(cartPanel);

        //3. 오른쪽 칸을 위아래로 나눈다 (결제는 왼쪽 배치도 아래)
        JPanel rightPanel = new JPanel(new GridLayout(2, 1, 0, 8));

        //위: 선택한 테이블의 주문 내역 (확인용 + 취소)
        JPanel orderPanel = new JPanel(new BorderLayout());
        orderPanel.add(new JLabel("테이블 주문 내역 (결제 전)"), BorderLayout.NORTH);
        orderPanel.add(new JScrollPane(tableOrderList), BorderLayout.CENTER);
        JPanel orderButtons = new JPanel(new FlowLayout());
        JButton cancelBtn = new JButton("주문 취소");
        orderButtons.add(cancelBtn);
        orderPanel.add(orderButtons, BorderLayout.SOUTH);
        rightPanel.add(orderPanel);

        //아래: 모든 테이블의 서빙 대기 주문 (오래된 순)
        JPanel readyPanel = new JPanel(new BorderLayout());
        JLabel readyTitle = new JLabel("서빙 대기 (전체 테이블, 더블클릭하면 서빙 완료)");
        readyTitle.setFont(new Font("Dialog", Font.BOLD, 13));
        readyPanel.add(readyTitle, BorderLayout.NORTH);
        readyPanel.add(new JScrollPane(readyList), BorderLayout.CENTER);
        JPanel readyButtons = new JPanel(new FlowLayout());
        JButton serveBtn = new JButton("서빙 완료");
        readyButtons.add(serveBtn);
        readyPanel.add(readyButtons, BorderLayout.SOUTH);
        rightPanel.add(readyPanel);

        center.add(rightPanel);

        p.add(center, BorderLayout.CENTER);

        addBtn.addActionListener(e -> addToCart());
        //서빙 대기 주문을 더블클릭하면 [서빙 완료]와 같다.
        readyList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int index = readyList.locationToIndex(e.getPoint());
                if (e.getClickCount() == 2 && index >= 0
                        && readyList.getCellBounds(index, index).contains(e.getPoint())) {
                    serveOrder();
                }
            }
        });
        //메뉴를 더블클릭하면 [담기]와 같다. 목록 아래 빈 곳을 더블클릭한 경우는 무시한다.
        menuList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int index = menuList.locationToIndex(e.getPoint());
                if (e.getClickCount() == 2 && index >= 0
                        && menuList.getCellBounds(index, index).contains(e.getPoint())) {
                    addToCart();
                }
            }
        });
        removeBtn.addActionListener(e -> removeFromCart());
        orderBtn.addActionListener(e -> placeOrder());
        serveBtn.addActionListener(e -> serveOrder());
        cancelBtn.addActionListener(e -> cancelOrder());
        return p;
    }

    //---------------- 버튼 동작 ----------------

    /* 테이블을 선택한다. (FloorPanel의 테이블 버튼을 누르면 호출됨) */
    void selectTable(int tableNo) {
        selectedTable = tableNo;
        refreshTables();
        refreshCart();
        refreshTableOrders();
    }

    /* 선택한 테이블의 장바구니. 없으면 새로 만든다. */
    private Cart currentCart() {
        return carts.computeIfAbsent(selectedTable, no -> new Cart());
    }

    /* [담기] */
    private void addToCart() {
        MenuItem item = menuList.getSelectedValue();
        if (item == null) {
            log("메뉴판에서 메뉴를 먼저 선택하세요.");
            return;
        }
        if (item.isSoldOut()) {
            log(item.getName() + "은(는) 품절입니다.");
            return;
        }
        currentCart().add(item, (Integer) qtyCombo.getSelectedItem());
        refreshCart();
    }

    /* [빼기] */
    private void removeFromCart() {
        int index = cartList.getSelectedIndex();
        if (index < 0) {
            log("장바구니에서 뺄 메뉴를 선택하세요.");
            return;
        }
        Cart cart = currentCart();
        cart.remove(cart.getMenuItems().get(index));
        refreshCart();
    }

    /* [주문] */
    private void placeOrder() {
        if (!restaurant.isOpen()) {
            //영업 전에는 경고창을 띄운다
            JOptionPane.showMessageDialog(this, "영업 개시 후에 주문할 수 있습니다.\n위쪽의 [영업 개시] 버튼을 먼저 눌러 주세요.",
                    "영업 전", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Cart cart = currentCart();
        if (cart.isEmpty()) {
            log("장바구니가 비어 있습니다.");
            return;
        }
        try {
            restaurant.placeOrder(selectedTable, cart.toOrderItems());
            cart.clear();
            refreshCart();
        } catch (Exception e) {
            log("주문 실패: " + e.getMessage());
        }
    }

    /* [서빙 완료] 서빙 대기 목록에서 고른 주문 */
    private void serveOrder() {
        int index = readyList.getSelectedIndex();
        if (index < 0 || index >= readyOrders.size()) {
            log("서빙 대기 목록에서 서빙한 주문을 먼저 선택하세요.");
            return;
        }
        Order order = readyOrders.get(index);
        try {
            restaurant.serve(order);
            log(order.getTableNo() + "번 테이블 주문 #" + order.getId() + " 서빙 완료");
        } catch (Exception e) {
            log("서빙 처리 실패: " + e.getMessage());
        }
    }

    /* [주문 취소] */
    private void cancelOrder() {
        Order order = tableOrderList.getSelectedValue();
        if (order == null) {
            log("취소할 주문을 먼저 선택하세요.");
            return;
        }
        try {
            restaurant.cancelOrder(order);
        } catch (Exception e) {
            log("취소 실패: " + e.getMessage());
        }
    }

    /* [결제] */
    private void pay() {
        try {
            restaurant.pay(selectedTable, (PaymentMethod) payCombo.getSelectedItem());
            carts.remove(selectedTable); //손님이 떠났으므로 장바구니도 비운다
            refreshCart();
        } catch (Exception e) {
            log("결제 실패: " + e.getMessage());
        }
    }

    /* [영업 개시] / [영업 마감] */
    private void toggleBusiness() {
        boolean closing = restaurant.isOpen();
        try {
            if (closing) {
                DailyReport report = restaurant.closeBusiness();
                new ReportFrame(report); //정산서 창을 띄운다
            } else {
                restaurant.openBusiness();
            }
        } catch (Exception e) {
            log((closing ? "영업 마감 실패: " : "영업 개시 실패: ") + e.getMessage());
        }
    }

    /* [테이블 추가] */
    private void addTable() {
        try {
            int no = restaurant.addTable();
            selectTable(no);
        } catch (Exception e) {
            log("테이블 추가 실패: " + e.getMessage());
        }
    }

    /* [테이블 삭제] 선택한 테이블을 삭제한다. */
    private void removeTable() {
        if (!restaurant.tableExists(selectedTable)) {
            log("삭제할 테이블을 먼저 선택하세요.");
            return;
        }
        try {
            restaurant.removeTable(selectedTable);
            carts.remove(selectedTable);
        } catch (Exception e) {
            log("테이블 삭제 실패: " + e.getMessage());
        }
    }

    /* [주방 화면 보기/숨기기] 주방 화면이 보이면 숨기고, 숨겨져 있으면 다시 보여준다. */
    private void toggleKitchen() {
        if (kitchenFrame == null) {
            kitchenFrame = new KitchenFrame(restaurant, this); //처음 한 번만 만든다
        } else if (kitchenFrame.isVisible()) {
            kitchenFrame.setVisible(false);
        } else {
            kitchenFrame.setVisible(true);
            kitchenFrame.toFront();
        }
    }

    /* 주방 화면이 보이거나 숨겨질 때 KitchenFrame이 호출한다. 버튼 글자를 바꾼다. */
    void kitchenVisibilityChanged(boolean visible) {
        kitchenBtn.setText(visible ? "주방 화면 숨기기" : "주방 화면 보기");
    }

    private void openMenuFrame() {
        if (menuFrame == null) {
            menuFrame = new MenuFrame(restaurant, this);
        } else {
            menuFrame.toFront();
        }
    }

    private void openStatsFrame() {
        if (statsFrame == null) {
            statsFrame = new StatsFrame(restaurant, this);
        } else {
            statsFrame.refresh();
            statsFrame.toFront();
        }
    }

    /* 다른 창이 닫힐 때 호출해서, 다음에 다시 열 수 있게 한다. */
    void menuFrameClosed() { menuFrame = null; }
    void statsClosed() { statsFrame = null; }

    /* 프로그램 시작 시 주방 화면을 함께 띄운다. */
    public void showKitchen() {
        toggleKitchen();
    }

    //---------------- 화면 갱신 ----------------

    private void refreshAll() {
        refreshTables();
        refreshMenu();
        refreshCart();
        refreshTableOrders();
        refreshToday();
        refreshBusiness();
        refreshReady();
    }

    /* 테이블 버튼의 위치·글자·색을 현재 상태에 맞게 바꾼다. */
    private void refreshTables() {
        List<Table> tables = restaurant.getTables();
        floor.syncTables(tables);

        //선택한 테이블이 삭제되었으면 첫 번째 테이블을 선택한다 (테이블이 없으면 0)
        if (!restaurant.tableExists(selectedTable)) {
            selectedTable = tables.isEmpty() ? 0 : tables.get(0).getNo();
        }

        for (Table t : tables) {
            int no = t.getNo();
            List<Order> orders = restaurant.getUnpaidOrders(no);
            int total = 0;
            int ready = 0;
            int cooking = 0;
            for (Order o : orders) {
                total += o.getTotal();
                if (o.getStatus() == OrderStatus.READY) {
                    ready++;
                } else if (o.getStatus() == OrderStatus.RECEIVED || o.getStatus() == OrderStatus.COOKING) {
                    cooking++;
                }
            }

            String state;
            Color color;
            if (orders.isEmpty()) {
                state = "빈 테이블";
                color = EMPTY;
            } else if (ready > 0) {
                state = "서빙 대기 " + ready + "건";
                color = READY;
            } else if (cooking > 0) {
                state = "조리 " + cooking + "건";
                color = COOKING;
            } else {
                state = "식사 중";
                color = EATING;
            }
            JButton b = floor.getButton(no);
            b.setText(String.format("<html><center><b>%d번</b><br>%s<br>%s</center></html>",
                    no, state, orders.isEmpty() ? "" : String.format("%,d원", total)));
            b.setBackground(color);
            b.setBorder(no == selectedTable ? BorderFactory.createLineBorder(Color.BLUE, 3) : normalBorder);
        }
        selectedLabel.setText(selectedTable == 0 ? "  테이블을 추가하세요" : "  ▶ " + selectedTable + "번 테이블");
    }

    private void refreshMenu() {
        int selected = menuList.getSelectedIndex();
        menuList.setListData(new Vector<>(restaurant.getMenuItems()));
        menuList.setSelectedIndex(selected);
    }

    private void refreshCart() {
        Cart cart = currentCart();
        cartList.setListData(cart.toDisplayArray());
        cartTotalLabel.setText(String.format("합계: %,d원", cart.getTotal()));
    }

    private void refreshTableOrders() {
        Order selected = tableOrderList.getSelectedValue();
        tableOrderList.setListData(new Vector<>(restaurant.getUnpaidOrders(selectedTable)));
        if (selected != null) {
            tableOrderList.setSelectedValue(selected, false); //선택 유지
        }
        payLabel.setText(String.format("결제 금액: %,d원", restaurant.getUnpaidTotal(selectedTable)));
    }

    /* 모든 테이블의 서빙 대기 주문: "#9  [3번]  김치찌개 x2   주문 후 05:12" */
    private void refreshReady() {
        int i = readyList.getSelectedIndex();
        Order selected = (i >= 0 && i < readyOrders.size()) ? readyOrders.get(i) : null;

        readyOrders = restaurant.getOrders(OrderStatus.READY);
        Vector<String> lines = new Vector<>();
        for (Order o : readyOrders) {
            lines.add("#" + o.getId() + "  [" + o.getTableNo() + "번]  " + (o.isKitchenOrder() ? "" : "(홀) ")
                    + o.getItemsText() + "    주문 후 " + o.getElapsedText());
        }
        readyList.setListData(lines);
        readyList.setSelectedIndex(readyOrders.indexOf(selected)); //선택 유지 (없으면 -1 = 선택 없음)
    }

    private void refreshToday() {
        todayLabel.setText(restaurant.isOpen()
                ? String.format("   이번 영업 매출 %,d원   ", restaurant.getCurrentSales())
                : "   ");
    }

    /* 영업 상태 표시와 버튼 글자를 바꾼다. */
    private void refreshBusiness() {
        if (restaurant.isOpen()) {
            businessLabel.setText("● 영업 중 (" + restaurant.getOpenedAt().format(DateTimeFormatter.ofPattern("MM/dd HH:mm")) + " 개시)");
            businessLabel.setForeground(new Color(0, 130, 0));
            businessBtn.setText("영업 마감");
        } else {
            businessLabel.setText("○ 영업 전");
            businessLabel.setForeground(Color.GRAY);
            businessBtn.setText("영업 개시");
        }
        refreshToday();
    }

    //---------------- RestaurantListener 구현 ----------------
    //다른 스레드에서 호출될 수 있으므로 화면 변경은 SwingUtilities.invokeLater로 맡긴다.

    /* 아래 기록 칸에 메시지를 추가한다. (FloorPanel에서도 사용) */
    @Override
    public void log(String message) {
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        SwingUtilities.invokeLater(() -> {
            logArea.append("[" + time + "] " + message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength()); //맨 아래로 스크롤
        });
    }

    @Override
    public void ordersChanged() {
        SwingUtilities.invokeLater(() -> {
            refreshTables();
            refreshTableOrders();
            refreshReady();
        });
    }

    @Override
    public void tablesChanged() {
        SwingUtilities.invokeLater(() -> {
            refreshTables();
            refreshCart();
            refreshTableOrders();
        });
    }

    @Override
    public void menuChanged() {
        SwingUtilities.invokeLater(this::refreshMenu);
    }

    @Override
    public void businessChanged() {
        SwingUtilities.invokeLater(this::refreshBusiness);
    }

    @Override
    public void paymentCompleted(int tableNo, int amount) {
        SwingUtilities.invokeLater(this::refreshToday);
    }

    @Override
    public void clockTick() {
        SwingUtilities.invokeLater(this::refreshReady); //서빙 대기 주문의 경과 시간 갱신
    }
}
