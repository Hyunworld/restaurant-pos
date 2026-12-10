package restaurant.ui;

import restaurant.listener.RestaurantAdapter;
import restaurant.listener.RestaurantListener;
import restaurant.manager.Restaurant;
import restaurant.model.MenuItem;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Vector;

/**
 * 메뉴 관리 창
 */
public class MenuFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private final Restaurant restaurant;
    private final RestaurantListener listener;

    private final JList<MenuItem> menuList = new JList<>();
    private final JTextField nameField = new JTextField(10);
    private final JTextField priceField = new JTextField(7);
    private final JCheckBox kitchenCheck = new JCheckBox("주방에서 조리", true); //해제하면 홀에서 바로 제공
    private final JLabel messageLabel = new JLabel(" ");

    public MenuFrame(Restaurant restaurant, PosFrame pos) {
        this.restaurant = restaurant;

        setTitle("메뉴 관리");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        Container c = getContentPane();
        c.setLayout(new BorderLayout(5, 5));
        c.add(new JLabel("  메뉴 목록 (선택하면 아래 칸에 채워집니다)"), BorderLayout.NORTH);
        c.add(new JScrollPane(menuList), BorderLayout.CENTER);
        c.add(createInputPanel(), BorderLayout.SOUTH);

        // 목록에서 메뉴를 고르면 입력칸에 채운다
        menuList.addListSelectionListener(e -> {
            MenuItem item = menuList.getSelectedValue();
            if (item != null) {
                nameField.setText(item.getName());
                priceField.setText(String.valueOf(item.getPrice()));
                kitchenCheck.setSelected(item.isKitchen());
            }
        });

        refresh();
        listener = new RestaurantAdapter() {
            @Override
            public void menuChanged() {
                SwingUtilities.invokeLater(() -> refresh());
            }
        };
        restaurant.addListener(listener);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                restaurant.removeListener(listener);
                pos.menuFrameClosed();
            }
        });

        setSize(520, 420);
        setLocation(400, 150);
        setVisible(true);
    }

    private JPanel createInputPanel() {
        JPanel p = new JPanel(new GridLayout(3, 1));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("이름"));
        row1.add(nameField);
        row1.add(new JLabel("가격"));
        row1.add(priceField);
        row1.add(new JLabel("원"));
        row1.add(kitchenCheck);
        p.add(row1);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        String[] names = {"추가", "수정", "삭제", "품절", "품절 해제"};
        for (String name : names) {
            JButton b = new JButton(name);
            b.addActionListener(e -> handle(name));   // 버튼 글자로 어떤 동작인지 구분
            row2.add(b);
        }
        p.add(row2);

        p.add(messageLabel);
        return p;
    }

    /*
     * 버튼 5개 [추가] [수정] [삭제] [품절] [품절 해제]
     * 처리 매서드
     */
    private void handle(String command) {
        String name = nameField.getText().trim();
        try {
            switch (command) {
                case "추가" -> {
                    restaurant.addMenu(name, readPrice(), kitchenCheck.isSelected());
                    messageLabel.setText("'" + name + "' 추가했습니다.");
                }
                case "수정" -> {   // 가격과 조리 방식(주방/홀)을 함께 바꾼다
                    restaurant.updateMenu(name, readPrice(), kitchenCheck.isSelected());
                    messageLabel.setText("'" + name + "' 수정했습니다.");
                }
                case "삭제" -> {
                    restaurant.removeMenu(name);
                    messageLabel.setText("'" + name + "' 삭제했습니다.");
                    nameField.setText("");
                    priceField.setText("");
                }
                case "품절" -> {
                    restaurant.setSoldOut(name, true);
                    messageLabel.setText("'" + name + "' 품절 처리했습니다.");
                }
                case "품절 해제" -> {
                    restaurant.setSoldOut(name, false);
                    messageLabel.setText("'" + name + "' 품절을 해제했습니다.");
                }
                default -> { }
            }
        } catch (Exception e) {
            messageLabel.setText("실패: " + e.getMessage());
        }
    }

    /* 가격 칸의 숫자를 읽는다. 숫자가 아니면 Exception. */
    private int readPrice() throws Exception {
        try {
            return Integer.parseInt(priceField.getText().trim().replace(",", ""));
        } catch (NumberFormatException e) {
            throw new Exception("가격은 숫자로 입력하세요.");
        }
    }

    private void refresh() {
        int selected = menuList.getSelectedIndex();
        menuList.setListData(new Vector<>(restaurant.getMenuItems()));
        if (selected < menuList.getModel().getSize()) {
            menuList.setSelectedIndex(selected);
        }
    }
}
