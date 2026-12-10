package restaurant.ui;

import restaurant.code.OrderStatus;
import restaurant.listener.RestaurantAdapter;
import restaurant.listener.RestaurantListener;
import restaurant.manager.Restaurant;
import restaurant.model.Order;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

/**
 * 주방 화면
 * 시계 스레드가 1초마다 알려주면 주문별 경과 시간을 갱신
 */
public class KitchenFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private final Restaurant restaurant;
    private final RestaurantListener listener;

    //화면 목록(JList<String>)의 n번째 줄 = 이 리스트의 n번째 주문
    private List<Order> waitingOrders = new ArrayList<>();
    private List<Order> cookingOrders = new ArrayList<>();
    private final JList<String> waitingList = new JList<>();
    private final JList<String> cookingList = new JList<>();
    private final JLabel messageLabel = new JLabel(" ");

    public KitchenFrame(Restaurant restaurant, PosFrame pos) {
        this.restaurant = restaurant;

        setTitle("주방 화면");
        setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE); //X를 눌러도 없애지 않고 숨기기만

        Container c = getContentPane();
        c.setLayout(new BorderLayout(10, 10));

        JPanel center = new JPanel(new GridLayout(1, 2, 10, 0));
        center.add(createListPanel("대기 주문 (더블클릭하면 조리 시작)", waitingList, "조리 시작", true));
        center.add(createListPanel("조리 중 (더블클릭하면 조리 완료)", cookingList, "조리 완료", false));
        c.add(center, BorderLayout.CENTER);
        c.add(messageLabel, BorderLayout.SOUTH);

        refresh();

        //주문이 바뀌거나 1초가 지날 때마다 목록을 다시 그린다.
        listener = new RestaurantAdapter() {
            @Override
            public void ordersChanged() {
                SwingUtilities.invokeLater(() -> refresh());
            }

            @Override
            public void clockTick() {
                SwingUtilities.invokeLater(() -> refresh());
            }
        };
        restaurant.addListener(listener);

        //창이 보이거나 숨겨지면 POS의 [주방 화면] 버튼 글자를 바꾼다
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                pos.kitchenVisibilityChanged(true);
            }

            @Override
            public void componentHidden(ComponentEvent e) {
                pos.kitchenVisibilityChanged(false);
            }
        });

        setSize(900, 420);
        setLocation(330, 260);
        setVisible(true);
    }

    /* 패널생성 */
    private JPanel createListPanel(String title, JList<String> list, String buttonText, boolean isStart) {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        JLabel label = new JLabel(title);
        label.setFont(new Font("Dialog", Font.BOLD, 15));
        p.add(label, BorderLayout.NORTH);
        list.setFont(new Font("Dialog", Font.PLAIN, 14));
        p.add(new JScrollPane(list), BorderLayout.CENTER);
        JButton button = new JButton(buttonText);
        button.addActionListener(e -> doAction(isStart));
        p.add(button, BorderLayout.SOUTH);

        //주문을 더블클릭하면 버튼을 누른 것과 같다. 목록 아래 빈 곳을 더블클릭한 경우는 무시한다.
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int index = list.locationToIndex(e.getPoint());
                if (e.getClickCount() == 2 && index >= 0
                        && list.getCellBounds(index, index).contains(e.getPoint())) {
                    doAction(isStart);
                }
            }
        });
        return p;
    }

    /* 왼쪽 목록이면 조리 시작, 오른쪽 목록이면 조리 완료 */
    private void doAction(boolean isStart) {
        if (isStart) {
            startCooking();
        } else {
            finishCooking();
        }
    }

    /* 조리 시작 */
    private void startCooking() {
        int index = waitingList.getSelectedIndex();
        if (index < 0) {
            messageLabel.setText("조리할 주문을 먼저 선택하세요.");
            return;
        }
        try {
            restaurant.startCooking(waitingOrders.get(index));
            messageLabel.setText("#" + waitingOrders.get(index).getId() + " 조리 시작");
        } catch (Exception e) {
            messageLabel.setText(e.getMessage());
        }
    }

    /* 조리 완료 */
    private void finishCooking() {
        int index = cookingList.getSelectedIndex();
        if (index < 0) {
            messageLabel.setText("완료한 주문을 먼저 선택하세요.");
            return;
        }
        try {
            restaurant.finishCooking(cookingOrders.get(index));
            messageLabel.setText("#" + cookingOrders.get(index).getId() + " 조리 완료 → 홀에 알림");
        } catch (Exception e) {
            messageLabel.setText(e.getMessage());
        }
    }

    /* 대기주문, 조리중 목록 새로고침 */
    private void refresh() {
        Order selWaiting = selected(waitingList, waitingOrders);
        Order selCooking = selected(cookingList, cookingOrders);

        waitingOrders = restaurant.getOrders(OrderStatus.RECEIVED);
        cookingOrders = restaurant.getOrders(OrderStatus.COOKING);
        waitingList.setListData(toLines(waitingOrders));
        cookingList.setListData(toLines(cookingOrders));

        waitingList.setSelectedIndex(waitingOrders.indexOf(selWaiting));
        cookingList.setSelectedIndex(cookingOrders.indexOf(selCooking));
    }

    /* 현재 선택 된 줄 찾아주는 매서드 */
    private Order selected(JList<String> list, List<Order> orders) {
        int i = list.getSelectedIndex();
        return (i >= 0 && i < orders.size()) ? orders.get(i) : null;
    }

    /*
     * 화면 목록에 보여줄 글자 생성
     * ex) "#3  [3번]  김치찌개 x2, 공기밥 x1   경과 02:15  [지연]"
     */
    private Vector<String> toLines(List<Order> orders) {
        Vector<String> lines = new Vector<>();
        for (Order o : orders) {
            String line = "#" + o.getId() + "  [" + o.getTableNo() + "번]  " + o.getItemsText()
                    + "    경과 " + o.getElapsedText();
            if (o.getElapsedSeconds() >= Restaurant.DELAY_SECONDS) {
                line += "  [지연]";
            }
            lines.add(line);
        }
        return lines;
    }
}
