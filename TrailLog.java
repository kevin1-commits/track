import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

public class TrailLog extends JFrame {

    static final Color PAPER    = new Color(0xEF, 0xF1, 0xEC);
    static final Color CARD     = new Color(0xF7, 0xF8, 0xF5);
    static final Color RULE     = new Color(0xC9, 0xD0, 0xC5);
    static final Color CONTOUR  = new Color(0xDC, 0xE1, 0xD8);
    static final Color INK      = new Color(0x1B, 0x26, 0x21);
    static final Color GRAPHITE = new Color(0x68, 0x74, 0x62);
    static final Color BLAZE    = new Color(0x3A, 0x6E, 0x8F);
    static final Color OCHRE    = new Color(0xB5, 0x82, 0x2A);
    static final Color DANGER   = new Color(0x9B, 0x3D, 0x2E);

    static final Font  BIG   = new Font("SansSerif", Font.BOLD,  56);
    static final Font  MID   = new Font("SansSerif", Font.BOLD,  24);
    static final Font  LABEL = new Font("Monospaced", Font.PLAIN, 12);
    static final Font  TINY  = new Font("Monospaced", Font.PLAIN, 11);

    static final Path SAVE_FILE =
        Paths.get(System.getProperty("user.home"), ".trail-log.txt");

    private final TreeMap<String, Integer> days = new TreeMap<>();
    private int goal = 8000;
    private LocalDate selected = LocalDate.now();

    private JLabel countLabel, subLabel, viewingLabel, errLabel, saveNote;
    private JLabel streakVal, avgVal, bestVal;
    private JTextField goalField, exactField;
    private TrailPanel trailPanel;
    private WeekPanel weekPanel;
    private JButton backButton, clearButton;
    private javax.swing.Timer saveTimer;
    private boolean clearArmed = false;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TrailLog().setVisible(true));
    }

    public TrailLog() {
        super("Trail log");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(720, 700);
        setMinimumSize(new Dimension(560, 620));
        setLocationRelativeTo(null);

        load();
        buildUI();
        refresh();

        saveTimer = new javax.swing.Timer(400, e -> save());
        saveTimer.setRepeats(false);
    }

    private void buildUI() {
        JPanel root = new JPanel();
        root.setBackground(PAPER);
        root.setBorder(new EmptyBorder(22, 24, 20, 24));
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));

        JPanel top = row();
        JLabel title = small("TRAIL LOG");
        JLabel date = small(LocalDate.now()
                .format(DateTimeFormatter.ofPattern("EEE d MMM")).toLowerCase());
        top.add(title);
        top.add(Box.createHorizontalGlue());
        top.add(date);
        root.add(top);
        root.add(Box.createVerticalStrut(18));

        JPanel card = new JPanel();
        card.setBackground(CARD);
        card.setBorder(new CompoundBorder(new LineBorder(RULE, 1, true),
                                          new EmptyBorder(18, 20, 16, 20)));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JPanel head = row();
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        countLabel = new JLabel("0");
        countLabel.setFont(BIG);
        countLabel.setForeground(INK);
        countLabel.setAlignmentX(LEFT_ALIGNMENT);
        subLabel = small("steps");
        subLabel.setAlignmentX(LEFT_ALIGNMENT);
        left.add(countLabel);
        left.add(Box.createVerticalStrut(4));
        left.add(subLabel);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        JLabel goalCap = small("DAILY GOAL");
        goalCap.setAlignmentX(RIGHT_ALIGNMENT);
        goalField = new JTextField(String.valueOf(goal), 6);
        goalField.setFont(MID);
        goalField.setForeground(INK);
        goalField.setHorizontalAlignment(JTextField.RIGHT);
        goalField.setOpaque(false);
        goalField.setBorder(new MatteBorder(0, 0, 1, 0, RULE));
        goalField.setMaximumSize(new Dimension(130, 34));
        goalField.setAlignmentX(RIGHT_ALIGNMENT);
        goalField.addActionListener(e -> commitGoal());
        goalField.addFocusListener(new FocusAdapter() {
            public void focusLost(FocusEvent e) { commitGoal(); }
        });
        right.add(goalCap);
        right.add(Box.createVerticalStrut(4));
        right.add(goalField);

        head.add(left);
        head.add(Box.createHorizontalGlue());
        head.add(right);
        card.add(head);
        card.add(Box.createVerticalStrut(16));

        trailPanel = new TrailPanel();
        trailPanel.setAlignmentX(LEFT_ALIGNMENT);
        card.add(trailPanel);
        card.add(Box.createVerticalStrut(14));

        JPanel adds = row();
        for (int amount : new int[]{250, 500, 1000, 2500}) {
            JButton b = flatButton("+" + comma(amount));
            b.addActionListener(e -> {
                errLabel.setText(" ");
                setSteps(stepsOn(selected) + amount);
            });
            adds.add(b);
            adds.add(Box.createHorizontalStrut(8));
        }
        adds.add(Box.createHorizontalGlue());
        exactField = new JTextField(7);
        exactField.setFont(LABEL);
        exactField.setMaximumSize(new Dimension(90, 30));
        exactField.setBorder(new CompoundBorder(new LineBorder(RULE, 1, true),
                                                new EmptyBorder(4, 6, 4, 6)));
        exactField.addActionListener(e -> commitExact());
        JButton setBtn = flatButton("Set");
        setBtn.addActionListener(e -> commitExact());
        adds.add(exactField);
        adds.add(Box.createHorizontalStrut(8));
        adds.add(setBtn);
        card.add(adds);

        errLabel = small(" ");
        errLabel.setForeground(DANGER);
        errLabel.setAlignmentX(LEFT_ALIGNMENT);
        card.add(Box.createVerticalStrut(6));
        card.add(errLabel);

        JPanel viewingRow = row();
        viewingLabel = small(" ");
        backButton = flatButton("Back to today");
        backButton.setVisible(false);
        backButton.addActionListener(e -> { selected = LocalDate.now(); refresh(); });
        viewingRow.add(viewingLabel);
        viewingRow.add(Box.createHorizontalStrut(8));
        viewingRow.add(backButton);
        viewingRow.add(Box.createHorizontalGlue());
        card.add(Box.createVerticalStrut(4));
        card.add(viewingRow);

        root.add(card);
        root.add(Box.createVerticalStrut(24));

        JPanel weekHead = row();
        weekHead.add(small("LAST 7 DAYS"));
        weekHead.add(Box.createHorizontalGlue());
        root.add(weekHead);
        root.add(Box.createVerticalStrut(10));

        weekPanel = new WeekPanel();
        weekPanel.setAlignmentX(LEFT_ALIGNMENT);
        root.add(weekPanel);
        root.add(Box.createVerticalStrut(20));

        JPanel stats = row();
        streakVal = statValue();
        avgVal = statValue();
        bestVal = statValue();
        stats.add(stat("STREAK", streakVal));
        stats.add(Box.createHorizontalStrut(16));
        stats.add(stat("7-DAY AVERAGE", avgVal));
        stats.add(Box.createHorizontalStrut(16));
        stats.add(stat("BEST DAY", bestVal));
        root.add(stats);
        root.add(Box.createVerticalGlue());

        JPanel foot = row();
        foot.setBorder(new CompoundBorder(new MatteBorder(1, 0, 0, 0, RULE),
                                          new EmptyBorder(12, 0, 0, 0)));
        saveNote = small("Saved to ~/.trail-log.txt");
        clearButton = flatButton("Clear all data");
        clearButton.addActionListener(e -> clearAll());
        foot.add(saveNote);
        foot.add(Box.createHorizontalGlue());
        foot.add(clearButton);
        root.add(Box.createVerticalStrut(16));
        root.add(foot);

        setContentPane(root);
    }

    private void commitGoal() {
        try {
            int v = Integer.parseInt(goalField.getText().trim().replace(",", ""));
            goal = Math.max(500, Math.min(60000, v));
        } catch (NumberFormatException ignored) { }
        queueSave();
        refresh();
    }

    private void commitExact() {
        String raw = exactField.getText().trim().replace(",", "");
        if (!raw.matches("\\d+")) {
            errLabel.setText("Enter a whole number of steps, like 7500.");
            return;
        }
        errLabel.setText(" ");
        setSteps(Integer.parseInt(raw));
        exactField.setText("");
    }

    private void setSteps(int value) {
        days.put(selected.toString(), Math.max(0, value));
        queueSave();
        refresh();
    }

    private int stepsOn(LocalDate d) {
        return days.getOrDefault(d.toString(), 0);
    }

    private void refresh() {
        int steps = stepsOn(selected);
        double pct = goal > 0 ? (double) steps / goal : 0;

        countLabel.setText(comma(steps));
        subLabel.setText("steps \u00b7 " + Math.round(pct * 100) + "% of goal");
        if (!goalField.isFocusOwner()) goalField.setText(String.valueOf(goal));

        boolean today = selected.equals(LocalDate.now());
        viewingLabel.setText(today ? " " : "Viewing "
                + selected.format(DateTimeFormatter.ofPattern("EEEE d MMM")).toLowerCase());
        backButton.setVisible(!today);

        streakVal.setText(streak() + (streak() == 1 ? " day" : " days"));
        int sum = 0;
        for (int i = 0; i < 7; i++) sum += stepsOn(LocalDate.now().minusDays(i));
        avgVal.setText(comma(Math.round(sum / 7f)));
        int best = 0;
        for (int v : days.values()) best = Math.max(best, v);
        bestVal.setText(comma(best));

        trailPanel.repaint();
        weekPanel.repaint();
    }

    private int streak() {
        int n = 0;
        int start = stepsOn(LocalDate.now()) >= goal ? 0 : 1;
        for (int i = start; i < 400; i++) {
            if (stepsOn(LocalDate.now().minusDays(i)) >= goal) n++;
            else break;
        }
        return n;
    }

    private void queueSave() {
        saveNote.setText("Saving\u2026");
        saveTimer.restart();
    }

    private void save() {
        StringBuilder sb = new StringBuilder("goal=").append(goal).append("\n");
        for (Map.Entry<String, Integer> e : days.entrySet())
            sb.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        try {
            Files.writeString(SAVE_FILE, sb.toString());
            saveNote.setText("Saved to " + SAVE_FILE);
        } catch (IOException ex) {
            saveNote.setText("Couldn\u2019t save: " + ex.getMessage());
        }
    }

    private void load() {
        if (!Files.exists(SAVE_FILE)) return;
        try {
            for (String line : Files.readAllLines(SAVE_FILE)) {
                int eq = line.indexOf('=');
                if (eq < 1) continue;
                String key = line.substring(0, eq);
                String val = line.substring(eq + 1).trim();
                if (key.equals("goal")) goal = Integer.parseInt(val);
                else days.put(key, Integer.parseInt(val));
            }
        } catch (IOException | NumberFormatException ignored) { }
    }

    private void clearAll() {
        if (!clearArmed) {
            clearArmed = true;
            clearButton.setText("Click again to erase everything");
            javax.swing.Timer t = new javax.swing.Timer(4000, e -> {
                clearArmed = false;
                clearButton.setText("Clear all data");
            });
            t.setRepeats(false);
            t.start();
            return;
        }
        clearArmed = false;
        clearButton.setText("Clear all data");
        days.clear();
        goal = 8000;
        selected = LocalDate.now();
        try { Files.deleteIfExists(SAVE_FILE); } catch (IOException ignored) { }
        saveNote.setText("Cleared");
        refresh();
    }

    class TrailPanel extends JPanel {
        private final double[] xs, ys, cum;
        private final double total;

        TrailPanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(600, 150));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));

            double[][] segs = {
                { 20,  94, 110, 94, 150, 46, 240, 52},
                {240,  52, 330, 58, 360,100, 450, 82},
                {450,  82, 540, 64, 600, 26, 700, 44},
                {700,  44, 800, 62, 850, 88, 968, 34}
            };
            int per = 120;
            int n = segs.length * per + 1;
            xs = new double[n]; ys = new double[n]; cum = new double[n];
            int k = 0;
            for (int s = 0; s < segs.length; s++) {
                double[] c = segs[s];
                int startAt = (s == 0) ? 0 : 1;
                for (int i = startAt; i <= per; i++) {
                    double t = (double) i / per, u = 1 - t;
                    xs[k] = u*u*u*c[0] + 3*u*u*t*c[2] + 3*u*t*t*c[4] + t*t*t*c[6];
                    ys[k] = u*u*u*c[1] + 3*u*u*t*c[3] + 3*u*t*t*c[5] + t*t*t*c[7];
                    k++;
                }
            }
            for (int i = 1; i < k; i++)
                cum[i] = cum[i-1] + Math.hypot(xs[i]-xs[i-1], ys[i]-ys[i-1]);
            total = cum[k-1];
        }

        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
            double sx = getWidth() / 1000.0, sy = getHeight() / 150.0;

            g2.setColor(CONTOUR);
            g2.setStroke(new BasicStroke(1f));
            for (int gy : new int[]{30, 62, 94})
                g2.drawLine(0, (int)(gy*sy), getWidth(), (int)(gy*sy));

            int steps = stepsOn(selected);
            double f = goal > 0 ? Math.max(0, Math.min(1, (double) steps / goal)) : 0;
            double walkTo = total * f;

            g2.setColor(GRAPHITE);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                         1f, new float[]{1f, 6f}, 0f));
            g2.draw(polyline(0, total, sx, sy));

            if (walkTo > 0) {
                g2.setColor(BLAZE);
                g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(polyline(0, walkTo, sx, sy));
            }

            g2.setColor(RULE);
            g2.setStroke(new BasicStroke(1f));
            g2.setFont(TINY);
            for (double frac : new double[]{0.25, 0.5, 0.75}) {
                Point2D p = pointAt(total * frac);
                int px = (int)(p.getX() * sx);
                g2.setColor(RULE);
                g2.drawLine(px, (int)(110*sy), px, (int)(120*sy));
                g2.setColor(GRAPHITE);
                String txt = comma((int) Math.round(goal * frac));
                int w = g2.getFontMetrics().stringWidth(txt);
                g2.drawString(txt, px - w/2, (int)(138*sy));
            }

            boolean met = steps >= goal && goal > 0;
            int tx = (int)(968*sx), ty = (int)(34*sy);
            Polygon summit = new Polygon(
                new int[]{tx, tx + (int)(11*sx), tx - (int)(11*sx)},
                new int[]{ty - (int)(18*sy), ty + (int)(2*sy), ty + (int)(2*sy)}, 3);
            g2.setStroke(new BasicStroke(2f));
            if (met) { g2.setColor(OCHRE); g2.fill(summit); }
            else { g2.setColor(GRAPHITE); g2.draw(summit); }

            Point2D m = pointAt(walkTo);
            int mx = (int)(m.getX() * sx), my = (int)(m.getY() * sy);
            g2.setColor(CARD);
            g2.fillOval(mx - 9, my - 9, 18, 18);
            g2.setColor(BLAZE);
            g2.setStroke(new BasicStroke(3f));
            g2.drawOval(mx - 9, my - 9, 18, 18);
            g2.fillOval(mx - 3, my - 3, 6, 6);

            g2.dispose();
        }

        private Path2D polyline(double from, double to, double sx, double sy) {
            Path2D.Double p = new Path2D.Double();
            boolean started = false;
            for (int i = 0; i < cum.length; i++) {
                if (cum[i] < from) continue;
                if (cum[i] > to) break;
                if (!started) { p.moveTo(xs[i]*sx, ys[i]*sy); started = true; }
                else p.lineTo(xs[i]*sx, ys[i]*sy);
            }
            if (!started) p.moveTo(xs[0]*sx, ys[0]*sy);
            return p;
        }

        private Point2D pointAt(double len) {
            for (int i = 0; i < cum.length; i++)
                if (cum[i] >= len) return new Point2D.Double(xs[i], ys[i]);
            return new Point2D.Double(xs[cum.length-1], ys[cum.length-1]);
        }
    }

    class WeekPanel extends JPanel {
        WeekPanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(600, 110));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
            addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) {
                    int idx = e.getX() * 7 / Math.max(1, getWidth());
                    if (idx >= 0 && idx < 7) {
                        selected = LocalDate.now().minusDays(6 - idx);
                        refresh();
                    }
                }
            });
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
            int n = 7, gap = 6;
            int cellW = (getWidth() - gap * (n - 1)) / n;
            int barH = getHeight() - 24;

            int max = goal;
            for (int i = 0; i < n; i++)
                max = Math.max(max, stepsOn(LocalDate.now().minusDays(6 - i)));
            double scale = max * 1.08;

            g2.setFont(TINY);
            for (int i = 0; i < n; i++) {
                LocalDate d = LocalDate.now().minusDays(6 - i);
                int val = stepsOn(d);
                int x = i * (cellW + gap);

                g2.setColor(CARD);
                g2.fillRoundRect(x, 0, cellW, barH, 4, 4);

                int fillH = (int) Math.min(barH, val / scale * barH);
                g2.setColor(val >= goal ? OCHRE : BLAZE);
                g2.fillRoundRect(x, barH - fillH, cellW, fillH, 4, 4);

                int goalY = barH - (int)(goal / scale * barH);
                g2.setColor(GRAPHITE);
                g2.drawLine(x, goalY, x + cellW, goalY);

                g2.setColor(d.equals(selected) ? INK : RULE);
                g2.setStroke(new BasicStroke(d.equals(selected) ? 2f : 1f));
                g2.drawRoundRect(x, 0, cellW, barH, 4, 4);

                String letter = d.getDayOfWeek().toString().substring(0, 1);
                g2.setColor(d.equals(LocalDate.now()) ? INK : GRAPHITE);
                int w = g2.getFontMetrics().stringWidth(letter);
                g2.drawString(letter, x + cellW/2 - w/2, getHeight() - 6);
            }
            g2.dispose();
        }
    }

    private static String comma(long n) {
        return String.format("%,d", n);
    }

    private static JPanel row() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        p.setAlignmentX(LEFT_ALIGNMENT);
        return p;
    }

    private static JLabel small(String text) {
        JLabel l = new JLabel(text);
        l.setFont(LABEL);
        l.setForeground(GRAPHITE);
        return l;
    }

    private static JLabel statValue() {
        JLabel l = new JLabel("0");
        l.setFont(MID);
        l.setForeground(INK);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private static JPanel stat(String caption, JLabel value) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel c = small(caption);
        c.setAlignmentX(LEFT_ALIGNMENT);
        p.add(c);
        p.add(value);
        return p;
    }

    private static JButton flatButton(String text) {
        JButton b = new JButton(text);
        b.setFont(LABEL);
        b.setForeground(INK);
        b.setFocusPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setBorder(new CompoundBorder(new LineBorder(RULE, 1, true),
                                       new EmptyBorder(6, 11, 6, 11)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
