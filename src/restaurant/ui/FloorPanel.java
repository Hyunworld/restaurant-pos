package restaurant.ui;

import restaurant.manager.Restaurant;
import restaurant.manager.TableManager;
import restaurant.model.Table;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 매장 배치도. 배치관리자 없이(setLayout(null)) 테이블 버튼을 저장된 좌표에 놓는다.
 * 배치 편집 모드에서는 테이블 버튼을 마우스로 끌어서 위치를 옮길 수 있다.
 */
public class FloorPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int GRID = 5; //끌어서 놓을 때 5픽셀 단위로 맞춘다
    private static final Color NORMAL_FLOOR = new Color(245, 240, 230); //테이블 평소 색
    private static final Color EDIT_FLOOR = new Color(255, 250, 200); //테이블 편집중일 때 색

    private final Restaurant restaurant;
    private final PosFrame owner;
    private final Map<Integer, JButton> buttons = new HashMap<>(); //테이블 번호 -> 버튼
    private boolean editMode = false;
    private JButton dragging = null; //지금 끌고 있는 버튼

    public FloorPanel(Restaurant restaurant, PosFrame owner) {
        this.restaurant = restaurant;
        this.owner = owner;
        setLayout(null); //좌표로 직접 배치
        setPreferredSize(new Dimension(TableManager.FLOOR_WIDTH, TableManager.FLOOR_HEIGHT));
        setBackground(NORMAL_FLOOR);
        setBorder(BorderFactory.createLineBorder(Color.GRAY));
    }

    public void setEditMode(boolean on) {
        editMode = on;
        setBackground(on ? EDIT_FLOOR : NORMAL_FLOOR); //편집 중에는 바닥색으로 구분
    }

    /* 테이블 목록에 맞춰 버튼을 만들거나 지우고, 위치를 맞춘다. */
    public void syncTables(List<Table> tables) {
        Set<Integer> current = new HashSet<>();
        for (Table t : tables) {
            current.add(t.getNo());
            JButton b = buttons.get(t.getNo());
            if (b == null) {
                b = createButton(t.getNo());
                buttons.put(t.getNo(), b);
                add(b);
            }
            if (b != dragging) {   //끌고 있는 버튼은 마우스를 따라가야 하므로 건드리지 않는다
                b.setBounds(t.getX(), t.getY(), TableManager.TABLE_WIDTH, TableManager.TABLE_HEIGHT);
            }
        }
        //삭제된 테이블의 버튼을 지운다
        buttons.entrySet().removeIf(entry -> {
            if (!current.contains(entry.getKey())) {
                remove(entry.getValue());
                return true;
            }
            return false;
        });
        revalidate();
        repaint();
    }

    /* 테이블 번호의 버튼 */
    public JButton getButton(int no) {
        return buttons.get(no);
    }

    /* 테이블 버튼 생성 */
    private JButton createButton(int no) {
        JButton b = new JButton();
        b.setFocusPainted(false);
        b.setMargin(new Insets(2, 2, 2, 2));
        b.addActionListener(e -> owner.selectTable(no));

        //편집 모드일 때만 끌어서 옮긴다
        MouseAdapter drag = new MouseAdapter() {
            private int offsetX;
            private int offsetY;
            private boolean moved;

            @Override
            public void mousePressed(MouseEvent e) {
                if (!editMode) {
                    return;
                }
                dragging = b;
                offsetX = e.getX(); //버튼 안에서 잡은 위치를 기억
                offsetY = e.getY();
                moved = false;
                setComponentZOrder(b, 0); //끄는 동안 다른 테이블보다 위에 보이게
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (dragging != b) {
                    return;
                }
                //e.getX()는 버튼 기준 좌표이므로 버튼 위치를 더해 배치도 기준으로 바꾼다
                int x = b.getX() + e.getX() - offsetX;
                int y = b.getY() + e.getY() - offsetY;
                x = Math.max(0, Math.min(x, getWidth() - b.getWidth()));   //배치도 밖으로 못 나가게
                y = Math.max(0, Math.min(y, getHeight() - b.getHeight()));
                b.setLocation(x / GRID * GRID, y / GRID * GRID);
                moved = true;
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (dragging != b) {
                    return;
                }
                dragging = null;
                if (moved) {
                    try {
                        restaurant.moveTable(no, b.getX(), b.getY()); //새 위치를 저장
                    } catch (Exception ex) {
                        owner.log(ex.getMessage());
                        syncTables(restaurant.getTables()); //저장된 원래 자리로 되돌린다
                    }
                }
            }
        };
        b.addMouseListener(drag);
        b.addMouseMotionListener(drag);
        return b;
    }
}
