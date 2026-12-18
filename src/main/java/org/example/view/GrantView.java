package org.example.view;

import org.example.model.Grant;
import org.example.model.GrantRepository.BusinessJobs;
import org.example.model.GrantRepository.YearAverage;
import org.knowm.xchart.CategoryChart;
import org.knowm.xchart.XChartPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class GrantView extends JFrame {
    private static final Color INK = new Color(28, 46, 75);
    private static final Color BLUE = new Color(38, 79, 171);
    private final JButton csv = new JButton("Загрузить из CSV");
    private final JButton database = new JButton("Загрузить из БД");
    private final JButton results = new JButton("Показать результат");
    private final JLabel status = new JLabel("Выберите источник данных");
    private final JTabbedPane tabs = new JTabbedPane();
    private final JPanel report = new JPanel(new BorderLayout());
    private boolean hasData;

    public GrantView() {
        super("Анализ грантов");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(960, 560));
        setSize(1160, 700);
        setLocationRelativeTo(null);

        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setBorder(BorderFactory.createEmptyBorder(18, 22, 14, 22));
        content.setBackground(new Color(244, 247, 252));
        setContentPane(content);
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(label("Анализ грантов", 24, INK), BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        for (JButton button : List.of(csv, database, results)) {
            button.setFont(button.getFont().deriveFont(Font.BOLD, 14f));
            button.setBackground(Color.WHITE);
            button.setForeground(INK);
            button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(198, 208, 225)),
                    BorderFactory.createEmptyBorder(10, 14, 10, 14)));
            actions.add(button);
        }
        results.setEnabled(false);
        results.setBackground(BLUE);
        results.setForeground(Color.WHITE);
        header.add(actions, BorderLayout.EAST);
        content.add(header, BorderLayout.NORTH);

        JLabel prompt = label("Откройте grants.db или выберите CSV для импорта", 17, INK);
        prompt.setHorizontalAlignment(SwingConstants.CENTER);
        prompt.setOpaque(true);
        prompt.setBackground(Color.WHITE);
        tabs.addTab("Данные", prompt);
        tabs.addTab("Результаты", report);
        tabs.setEnabledAt(1, false);
        content.add(tabs, BorderLayout.CENTER);
        status.setForeground(INK);
        content.add(status, BorderLayout.SOUTH);
    }

    public void onCsv(Runnable action) {
        csv.addActionListener(event -> action.run());
    }

    public void onDatabase(Runnable action) {
        database.addActionListener(event -> action.run());
    }

    public void onResults(Runnable action) {
        results.addActionListener(event -> action.run());
    }

    public Optional<Path> chooseCsv(Path directory) {
        JFileChooser chooser = new JFileChooser(directory.toFile());
        chooser.setDialogTitle("Импорт CSV с заменой данных в grants.db");
        chooser.setFileFilter(new FileNameExtensionFilter("Файлы CSV", "csv"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            return Optional.of(chooser.getSelectedFile().toPath());
        }
        return Optional.empty();
    }

    public void setBusy(boolean busy, String message) {
        csv.setEnabled(!busy);
        database.setEnabled(!busy);
        results.setEnabled(hasData && !busy);
        status.setText(message);
    }

    public void showGrants(List<Grant> grants, String source) {
        JTable table = new JTable(new GrantTable(grants));
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setRowHeight(27);
        table.setIntercellSpacing(new Dimension(12, 1));
        table.setShowVerticalLines(false);
        table.setGridColor(new Color(226, 232, 241));
        table.getTableHeader().setReorderingAllowed(false);
        int[] widths = {320, 230, 120, 115, 180, 110};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        tabs.setComponentAt(0, new JScrollPane(table));
        tabs.setSelectedIndex(0);
        tabs.setEnabledAt(1, false);
        report.removeAll();
        hasData = !grants.isEmpty();
        results.setEnabled(hasData);
        status.setText(source + "     •     Загружено записей: " + grants.size());
        System.out.println("Загружено записей: " + grants.size());
    }

    public void showResults(List<YearAverage> years, Optional<Double> salon,
                            Optional<BusinessJobs> single, Optional<BusinessJobs> total, CategoryChart chart) {
        JPanel summary = new JPanel();
        summary.setLayout(new BoxLayout(summary, BoxLayout.Y_AXIS));
        summary.setBackground(Color.WHITE);
        summary.setBorder(BorderFactory.createEmptyBorder(20, 18, 20, 18));
        summary.add(label("Среднее число мест на грант", 15, INK));
        System.out.println("Среднее количество рабочих мест по фискальным годам:");
        for (YearAverage year : years) {
            String row = String.format(Locale.US, "%d: %.2f", year.year(), year.jobs());
            summary.add(Box.createVerticalStrut(5));
            summary.add(label(row, 15, BLUE));
            System.out.println("  " + row);
        }
        String amount = salon.map(value -> String.format(Locale.US, "$%,.2f", value)).orElse("Нет данных");
        addMetric(summary, "Средний грант для Salon/Barbershop", amount);
        summary.add(Box.createVerticalStrut(24));
        summary.add(label("Гранты до $55,000.00 включительно", 15, INK));
        addMetric(summary, "Максимум мест в одной записи", describe(single));
        addMetric(summary, "Максимум по сумме для типа бизнеса", describe(total));

        JScrollPane scroll = new JScrollPane(summary);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(360, 0));
        report.removeAll();
        report.add(new XChartPanel<>(chart), BorderLayout.CENTER);
        report.add(scroll, BorderLayout.EAST);
        tabs.setEnabledAt(1, true);
        tabs.setSelectedIndex(1);
        report.revalidate();
        report.repaint();
        status.setText("Диаграмма сохранена: chart.png");
        System.out.println("Средний размер гранта для Salon/Barbershop: " + amount);
        System.out.println("Максимум рабочих мест в отдельной записи при гранте до $55,000.00: " + describe(single));
        System.out.println("Максимум рабочих мест по сумме для типа бизнеса при гранте до $55,000.00: " + describe(total));
        System.out.println(status.getText());
    }

    private static void addMetric(JPanel panel, String title, String value) {
        panel.add(Box.createVerticalStrut(18));
        panel.add(label(title, 14, INK));
        panel.add(Box.createVerticalStrut(5));
        panel.add(label(value, 16, BLUE));
    }

    private static JLabel label(String text, int size, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
        label.setMaximumSize(new Dimension(Integer.MAX_VALUE, label.getPreferredSize().height));
        label.setForeground(color);
        return label;
    }

    private static String describe(Optional<BusinessJobs> jobs) {
        return jobs.map(item -> item.businessType() + " (" + item.jobs() + ")").orElse("Нет данных");
    }

    public void showError(String message) {
        status.setText("Не удалось выполнить операцию");
        JOptionPane.showMessageDialog(this, message, "Ошибка", JOptionPane.ERROR_MESSAGE);
    }

    private static final class GrantTable extends AbstractTableModel {
        private static final String[] HEADERS = {"Компания", "Улица", "Грант, $", "Фискальный год",
                "Тип бизнеса", "Рабочие места"};
        private final List<Grant> rows;

        GrantTable(List<Grant> rows) {
            this.rows = rows;
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return HEADERS.length;
        }

        @Override
        public String getColumnName(int column) {
            return HEADERS[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return switch (column) {
                case 2 -> BigDecimal.class;
                case 3, 5 -> Integer.class;
                default -> String.class;
            };
        }

        @Override
        public Object getValueAt(int row, int column) {
            Grant grant = rows.get(row);
            return switch (column) {
                case 0 -> grant.company();
                case 1 -> grant.street();
                case 2 -> BigDecimal.valueOf(grant.amountCents(), 2);
                case 3 -> grant.fiscalYear();
                case 4 -> grant.businessType();
                case 5 -> grant.jobs();
                default -> throw new IndexOutOfBoundsException(column);
            };
        }
    }
}
