package restaurant.ui;

import restaurant.manager.DailyReport;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Font;

/**
 * 영업 마감 정산서를 보여주는 창. (같은 내용이 data/reports/날짜.txt 파일에도 저장된다)
 */
public class ReportFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    public ReportFrame(DailyReport report) {
        setTitle("영업 마감 정산서 - " + report.getBusinessDate());
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        JTextArea area = new JTextArea(report.toText());
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));

        JButton closeBtn = new JButton("닫기");
        closeBtn.addActionListener(e -> dispose());

        Container c = getContentPane();
        c.setLayout(new BorderLayout());
        c.add(new JScrollPane(area), BorderLayout.CENTER);
        c.add(closeBtn, BorderLayout.SOUTH);

        setSize(420, 520);
        setLocation(450, 100);
        setVisible(true);
    }
}
