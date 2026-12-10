package restaurant.ui;

import restaurant.code.PaymentMethod;
import restaurant.listener.RestaurantAdapter;
import restaurant.listener.RestaurantListener;
import restaurant.manager.DailyReport;
import restaurant.manager.Restaurant;
import restaurant.manager.SalesStatistics;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

/**
 * 매출 통계 창
 * POS 창의 [매출 통계] 버튼으로 연다.
 * 결제가 일어나면 자동으로 다시 계산한다.
 */
public class StatsFrame extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private final Restaurant restaurant;
    private final JLabel totalLabel = new JLabel("", JLabel.CENTER);
    private final JLabel countLabel = new JLabel("", JLabel.CENTER);
    private final JLabel averageLabel = new JLabel("", JLabel.CENTER);
    private final JLabel dailyLabel = new JLabel("", JLabel.CENTER);
    private final JTextField fromField = new JTextField(9);
    private final JTextField toField = new JTextField(9);
    private final JLabel filterMessage = new JLabel();
    private LocalDate from = null;   //조회 시작일 (null = 처음부터)
    private LocalDate to = null;     //조회 종료일 (null = 끝까지)
    private final JTextArea menuArea = new JTextArea();
    private final JTextArea dateArea = new JTextArea();
    private final JTextArea etcArea = new JTextArea();
    private final JTextArea closingArea = new JTextArea();

    public StatsFrame(Restaurant restaurant, PosFrame pos) {
        this.restaurant = restaurant;
        setTitle("매출 통계");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        Container c = getContentPane();
        c.setLayout(new BorderLayout(10, 10));

        JPanel summary = new JPanel(new GridLayout(1, 4, 10, 0));
        Font big = new Font("Dialog", Font.BOLD, 15);
        for (JLabel l : new JLabel[]{totalLabel, countLabel, averageLabel, dailyLabel}) {
            l.setFont(big);
            summary.add(l);
        }
        JPanel top = new JPanel(new BorderLayout(5, 5));
        top.add(createFilterPanel(), BorderLayout.NORTH);
        top.add(summary, BorderLayout.CENTER);
        c.add(top, BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(1, 4, 10, 0));
        center.add(createArea("영업 마감 내역", closingArea));
        center.add(createArea("메뉴별 판매 순위", menuArea));
        center.add(createArea("날짜별 매출", dateArea));
        center.add(createArea("결제 수단별 / 테이블별 매출", etcArea));
        c.add(center, BorderLayout.CENTER);

        JButton refreshBtn = new JButton("새로고침");
        refreshBtn.addActionListener(e -> refresh());
        c.add(refreshBtn, BorderLayout.SOUTH);

        //결제가 일어나면 자동으로 새로고침
        RestaurantListener listener = new RestaurantAdapter() {
            @Override
            public void paymentCompleted(int tableNo, int amount) {
                SwingUtilities.invokeLater(() -> refresh());
            }

            @Override
            public void businessChanged() {
                SwingUtilities.invokeLater(() -> refresh());   //마감하면 마감 내역에 추가
            }
        };
        restaurant.addListener(listener);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                restaurant.removeListener(listener);
                pos.statsClosed();
            }
        });

        LocalDate today = LocalDate.now();
        setRange(today, today);   //처음 열면 오늘 매출을 보여준다 (setRange 안에서 refresh)
        setSize(1200, 460);
        setLocation(120, 150);
        setVisible(true);
    }

    /* 기간 필터: 시작일 ~ 종료일 [조회] [전체] [오늘] [최근 7일] [이번 달] */
    private JPanel createFilterPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton searchBtn = new JButton("조회");
        JButton allBtn = new JButton("전체");
        JButton todayBtn = new JButton("오늘");
        JButton weekBtn = new JButton("최근 7일");
        JButton monthBtn = new JButton("이번 달");
        p.add(new JLabel("기간"));
        p.add(fromField);
        p.add(new JLabel("~"));
        p.add(toField);
        p.add(searchBtn);
        p.add(allBtn);
        p.add(todayBtn);
        p.add(weekBtn);
        p.add(monthBtn);
        p.add(filterMessage);

        LocalDate today = LocalDate.now();
        searchBtn.addActionListener(e -> applyFilter());
        fromField.addActionListener(e -> applyFilter());   //Enter로도 조회
        toField.addActionListener(e -> applyFilter());
        allBtn.addActionListener(e -> setRange(null, null));
        todayBtn.addActionListener(e -> setRange(today, today));
        weekBtn.addActionListener(e -> setRange(today.minusDays(6), today));
        monthBtn.addActionListener(e -> setRange(today.withDayOfMonth(1), today));
        return p;
    }

    /* [조회] 입력칸의 날짜로 조회한다. 빈 칸은 제한 없음 */
    private void applyFilter() {
        try {
            LocalDate f = parseDate(fromField.getText());
            LocalDate t = parseDate(toField.getText());
            if (f != null && t != null && f.isAfter(t)) {
                filterMessage.setText("시작일이 종료일보다 늦습니다.");
                return;
            }
            setRange(f, t);
        } catch (DateTimeParseException e) {
            filterMessage.setText("날짜는 2026-12-31 형식으로 입력하세요.");
        }
    }

    /* 조회 기간을 정하고 입력칸에도 표시한 뒤 다시 계산한다. */
    private void setRange(LocalDate f, LocalDate t) {
        from = f;
        to = t;
        fromField.setText(f == null ? "" : f.toString());
        toField.setText(t == null ? "" : t.toString());
        refresh();
    }

    /*
     * "2026-12-31", "2026.12.31", "2026/12/31", "20261231"를 날짜로 바꾼다. 빈 칸이면 null.
     */
    private static LocalDate parseDate(String text) {
        String s = text.trim().replace('.', '-').replace('/', '-');
        if (s.isEmpty()) {
            return null;
        }
        if (s.matches("\\d{8}")) {
            s = s.substring(0, 4) + "-" + s.substring(4, 6) + "-" + s.substring(6);
        }
        return LocalDate.parse(s);
    }

    private JPanel createArea(String title, JTextArea area) {
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JLabel(title), BorderLayout.NORTH);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        p.add(new JScrollPane(area), BorderLayout.CENTER);
        return p;
    }

    /* 통계를 다시 계산해서 보여준다. */
    public void refresh() {
        SalesStatistics s = restaurant.getStatistics(from, to);

        String range = (from == null && to == null) ? "전체 기간"
                : (from == null ? "처음" : from.toString()) + " ~ " + (to == null ? "끝" : to.toString());
        filterMessage.setText("  조회 기간: " + range);

        totalLabel.setText("총 매출 " + won(s.getTotalSales()));
        countLabel.setText("결제 " + s.getPaidCount() + "건");
        averageLabel.setText("건당 평균 " + won(s.getAverage()));
        dailyLabel.setText("하루 평균 " + won(s.getDailyAverage()) + " (" + s.getSalesDays() + "일)");

        //메뉴별 판매 순위: 많이 팔린 순서
        StringBuilder menu = new StringBuilder();
        List<Map.Entry<String, Integer>> ranking = s.getMenuRanking();
        int rank = 1;
        for (Map.Entry<String, Integer> e : ranking) {
            menu.append(rank++).append(". ").append(e.getKey()).append("  ").append(e.getValue()).append("개  ")
                .append(won(s.getMenuAmount(e.getKey()))).append('\n');
        }
        menuArea.setText(ranking.isEmpty() ? "이 기간에 결제된 주문이 없습니다." : menu.toString());

        StringBuilder date = new StringBuilder();
        for (Map.Entry<LocalDate, Integer> e : s.getSalesByDate().entrySet()) {
            date.append(e.getKey()).append("  ").append(won(e.getValue())).append('\n');
        }
        dateArea.setText(date.length() == 0 ? "이 기간에 결제된 주문이 없습니다." : date.toString());

        StringBuilder etc = new StringBuilder("[결제 수단]\n");
        for (Map.Entry<PaymentMethod, Integer> e : s.getSalesByMethod().entrySet()) {
            etc.append(e.getKey().getLabel()).append("  ").append(won(e.getValue())).append('\n');
        }
        etc.append("\n[테이블]\n");
        for (Map.Entry<Integer, Integer> e : s.getSalesByTable().entrySet()) {
            etc.append(e.getKey()).append("번 테이블  ").append(won(e.getValue())).append('\n');
        }
        etcArea.setText(etc.toString());

        //영업 마감 기록: 최근 영업일이 위로
        StringBuilder closing = new StringBuilder();
        List<DailyReport> history = restaurant.getClosingHistory();
        for (int i = history.size() - 1; i >= 0; i--) {
            DailyReport r = history.get(i);
            LocalDate d = r.getBusinessDate();
            if ((from != null && d.isBefore(from)) || (to != null && d.isAfter(to))) {
                continue;   //조회 기간 밖
            }
            closing.append(r.getBusinessDate()).append("  ").append(won(r.getTotalSales())).append('\n')
                   .append("  ").append(r.getOpenedAt().format(HHMM)).append("~").append(r.getClosedAt().format(HHMM))
                   .append("  ").append(r.getPaidCount()).append("건\n");
        }
        closingArea.setText(closing.length() == 0 ? "이 기간에 마감 기록이 없습니다." : closing.toString());

        //setText를 하면 글자 끝으로 스크롤되므로, 모든 칸을 맨 위(1위, 최근 영업일)부터 보이게 한다
        for (JTextArea area : new JTextArea[]{closingArea, menuArea, dateArea, etcArea}) {
            area.setCaretPosition(0);
        }
    }

    /* 12345 → "12,345원" */
    private static String won(int amount) {
        return String.format("%,d원", amount);
    }

}
