package com.example.desktop;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.ComboPopup;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Pure Custom Graphics2D Liquid Glass Swing UI Kit.
 * Zero M3E dependencies and zero default OS-gray Swing chrome.
 */
public final class GlassComponents {

    private GlassComponents() {}

    public static final class AuroraCanvas extends JPanel {
        private LiquidGlassTheme theme;

        public AuroraCanvas(LiquidGlassTheme theme, LayoutManager layout) {
            super(layout);
            this.theme = theme;
            setOpaque(true);
        }

        public void setTheme(LiquidGlassTheme theme) {
            this.theme = theme;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth();
            int h = getHeight();
            if (w <= 2 || h <= 2) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            GradientPaint gp = new GradientPaint(0, 0, theme.bgTop, w, h, theme.bgBottom);
            g2.setPaint(gp);
            g2.fillRect(0, 0, w, h);

            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, theme.dark ? 0.18f : 0.13f));
            g2.setColor(theme.primary);
            g2.fillOval(-w / 8, -h / 5, Math.max(4, w / 2), Math.max(4, h / 2));
            g2.setColor(theme.secondary);
            g2.fillOval(w * 2 / 3, h / 2, Math.max(4, w / 2), Math.max(4, h / 2));
            g2.dispose();
        }
    }

    public static final class GlassCard extends JPanel {
        private final int radius;
        private LiquidGlassTheme theme;

        public GlassCard(LiquidGlassTheme theme, LayoutManager layout, int padding, int radius) {
            super(layout);
            this.theme = theme;
            this.radius = radius;
            setOpaque(false);
            setBorder(new EmptyBorder(padding, padding, padding, padding));
        }

        public void setTheme(LiquidGlassTheme theme) {
            this.theme = theme;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w > 4 && h > 4) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D rr = new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, radius, radius);
                g2.setColor(theme.glassFill);
                g2.fill(rr);

                float endY = Math.max(2f, h / 3f);
                g2.setPaint(new GradientPaint(0, 0, theme.specularHighlight, 0, endY, new Color(255, 255, 255, 0)));
                g2.setStroke(new BasicStroke(1.25f));
                g2.draw(rr);

                g2.setColor(theme.glassBorder);
                g2.draw(rr);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    public static final class GradientButton extends JButton {
        private LiquidGlassTheme theme;
        private final boolean primary;

        public GradientButton(String text, LiquidGlassTheme theme, boolean primary) {
            super(text);
            this.theme = theme;
            this.primary = primary;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(LiquidGlassTheme.uiFont(Font.BOLD, 13));
            setBorder(new EmptyBorder(9, 16, 9, 16));
            syncForeground();
        }

        public void setTheme(LiquidGlassTheme theme) {
            this.theme = theme;
            syncForeground();
            repaint();
        }

        @Override
        public void setEnabled(boolean b) {
            super.setEnabled(b);
            if (theme != null) syncForeground();
        }

        private void syncForeground() {
            setForeground(!isEnabled()
                    ? theme.textSecondary
                    : (primary ? Color.WHITE : theme.textPrimary));
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w > 4 && h > 4) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D rr = new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, 22f, 22f);
                if (!isEnabled()) {
                    g2.setColor(new Color(148, 163, 184, 72));
                    g2.fill(rr);
                } else if (primary) {
                    Color c1 = getModel().isRollover() ? theme.primary.brighter() : theme.primary;
                    Color c2 = getModel().isRollover() ? theme.secondary.brighter() : theme.secondary;
                    g2.setPaint(new GradientPaint(0, 0, c1, w, h, c2));
                    g2.fill(rr);
                    g2.setColor(new Color(255, 255, 255, 70));
                    g2.draw(rr);
                } else {
                    g2.setColor(getModel().isRollover()
                            ? new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 42)
                            : new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 22));
                    g2.fill(rr);
                    g2.setColor(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 110));
                    g2.draw(rr);
                }
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /**
     * Compact circular-pill action button (replaces OS default JButton("x")).
     */
    public static final class GlassIconButton extends JButton {
        private final LiquidGlassTheme theme;

        public GlassIconButton(String symbol, LiquidGlassTheme theme) {
            super(symbol);
            this.theme = theme;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(LiquidGlassTheme.uiFont(Font.BOLD, 12));
            setBorder(new EmptyBorder(4, 10, 4, 10));
            setForeground(theme.textSecondary);
            getModel().addChangeListener(e -> {
                Color target = getModel().isRollover() ? theme.danger : theme.textSecondary;
                if (!target.equals(getForeground())) {
                    setForeground(target);
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w > 4 && h > 4) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D rr = new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, 14f, 14f);
                g2.setColor(getModel().isRollover()
                        ? new Color(theme.danger.getRed(), theme.danger.getGreen(), theme.danger.getBlue(), 44)
                        : new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 22));
                g2.fill(rr);
                g2.setColor(theme.glassBorder);
                g2.draw(rr);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /**
     * Custom-painted Liquid Glass rounded text input with active focus highlight.
     */
    public static final class GlassTextField extends JTextField {
        private LiquidGlassTheme theme;

        public GlassTextField(String initial, LiquidGlassTheme theme) {
            super(initial);
            this.theme = theme;
            setOpaque(false);
            setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
            setForeground(theme.textPrimary);
            setCaretColor(theme.primary);
            setSelectionColor(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 85));
            setSelectedTextColor(theme.textPrimary);
            setBorder(new EmptyBorder(7, 11, 7, 11));
        }

        public void setTheme(LiquidGlassTheme theme) {
            this.theme = theme;
            setForeground(theme.textPrimary);
            setCaretColor(theme.primary);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w > 4 && h > 4) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D rr = new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, 14f, 14f);
                g2.setColor(theme.inputBg);
                g2.fill(rr);
                g2.setStroke(new BasicStroke(isFocusOwner() ? 1.8f : 1.1f));
                g2.setColor(isFocusOwner() ? theme.primary : theme.glassBorder);
                g2.draw(rr);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /**
     * Custom-painted Liquid Glass pill toggle switch extending JCheckBox.
     */
    public static final class GlassCheckBox extends JCheckBox {
        private final LiquidGlassTheme theme;

        public GlassCheckBox(String text, boolean checked, LiquidGlassTheme theme) {
            super(text, checked);
            this.theme = theme;
            setOpaque(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
            setForeground(theme.textPrimary);
            setIconTextGap(10);
            setBorder(new EmptyBorder(4, 2, 4, 4));
            setIcon(new SwitchIcon(theme, false));
            setSelectedIcon(new SwitchIcon(theme, true));
        }

        private static final class SwitchIcon implements Icon {
            private final LiquidGlassTheme theme;
            private final boolean selected;

            SwitchIcon(LiquidGlassTheme theme, boolean selected) {
                this.theme = theme;
                this.selected = selected;
            }

            @Override public int getIconWidth() { return 40; }
            @Override public int getIconHeight() { return 22; }

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D track = new RoundRectangle2D.Float(x + 1f, y + 1f, 38f, 20f, 20f, 20f);
                if (selected) {
                    g2.setPaint(new GradientPaint(x, y, theme.primary, x + 38f, y + 20f, theme.secondary));
                    g2.fill(track);
                } else {
                    g2.setColor(theme.dark ? new Color(30, 41, 59, 220) : new Color(226, 232, 240, 220));
                    g2.fill(track);
                    g2.setColor(theme.glassBorder);
                    g2.draw(track);
                }
                int knobX = selected ? (x + 21) : (x + 4);
                g2.setColor(Color.WHITE);
                g2.fillOval(knobX, y + 4, 14, 14);
                g2.dispose();
            }
        }
    }

    /**
     * Custom-painted Liquid Glass ComboBox (eliminates OS gray arrow button & white popup box).
     */
    public static final class GlassComboBox<T> extends JComboBox<T> {
        private final LiquidGlassTheme theme;

        public GlassComboBox(LiquidGlassTheme theme) {
            super();
            this.theme = theme;
            initStyle();
        }

        public GlassComboBox(T[] items, LiquidGlassTheme theme) {
            super(items);
            this.theme = theme;
            initStyle();
        }

        private void initStyle() {
            setOpaque(false);
            setFont(LiquidGlassTheme.uiFont(Font.BOLD, 12));
            setForeground(theme.textPrimary);
            setBackground(theme.inputBg);
            setBorder(new EmptyBorder(3, 8, 3, 6));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                              boolean isSelected, boolean cellHasFocus) {
                    JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                    lbl.setFont(LiquidGlassTheme.uiFont(index < 0 || isSelected ? Font.BOLD : Font.PLAIN, 12));
                    lbl.setBorder(new EmptyBorder(6, 10, 6, 10));
                    if (index < 0) {
                        lbl.setOpaque(false);
                        lbl.setForeground(theme.textPrimary);
                    } else if (isSelected) {
                        lbl.setOpaque(true);
                        lbl.setBackground(theme.primary);
                        lbl.setForeground(Color.WHITE);
                    } else {
                        lbl.setOpaque(true);
                        lbl.setBackground(theme.inputBg);
                        lbl.setForeground(theme.textPrimary);
                    }
                    return lbl;
                }
            });
            setUI(new GlassComboUi(theme));
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w > 4 && h > 4) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D rr = new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, 14f, 14f);
                g2.setColor(theme.inputBg);
                g2.fill(rr);
                g2.setColor(isFocusOwner() ? theme.primary : theme.glassBorder);
                g2.draw(rr);
                g2.dispose();
            }
            super.paintComponent(g);
        }

        private static final class GlassComboUi extends BasicComboBoxUI {
            private final LiquidGlassTheme theme;

            GlassComboUi(LiquidGlassTheme theme) {
                this.theme = theme;
            }

            @Override
            protected JButton createArrowButton() {
                JButton btn = new JButton() {
                    @Override
                    protected void paintComponent(Graphics g) {
                        int w = getWidth();
                        int h = getHeight();
                        if (w <= 2 || h <= 2) return;
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        int cx = w / 2;
                        int cy = h / 2;
                        Path2D arrow = new Path2D.Float();
                        arrow.moveTo(cx - 4.5, cy - 2.0);
                        arrow.lineTo(cx, cy + 3.0);
                        arrow.lineTo(cx + 4.5, cy - 2.0);
                        g2.setColor(theme.primary);
                        g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g2.draw(arrow);
                        g2.dispose();
                    }
                };
                btn.setOpaque(false);
                btn.setContentAreaFilled(false);
                btn.setBorderPainted(false);
                btn.setFocusPainted(false);
                btn.setPreferredSize(new Dimension(24, 24));
                return btn;
            }

            @Override
            public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
                // Handled transparently by GlassComboBox.paintComponent
            }

            @Override
            protected ComboPopup createPopup() {
                BasicComboPopup popup = new BasicComboPopup(comboBox);
                popup.setBorder(BorderFactory.createLineBorder(theme.glassBorder, 1));
                return popup;
            }
        }
    }

    /**
     * Translucent slim floating scrollbar & GlassScrollPane wrapper.
     */
    public static final class GlassScrollPane extends JScrollPane {
        public GlassScrollPane(Component view, LiquidGlassTheme theme) {
            super(view);
            setOpaque(false);
            getViewport().setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder());
            setViewportBorder(null);
            if (getVerticalScrollBar() != null) {
                getVerticalScrollBar().setOpaque(false);
                getVerticalScrollBar().setUnitIncrement(18);
                getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
                getVerticalScrollBar().setUI(new GlassScrollBarUI(theme));
            }
            if (getHorizontalScrollBar() != null) {
                getHorizontalScrollBar().setOpaque(false);
                getHorizontalScrollBar().setPreferredSize(new Dimension(0, 10));
                getHorizontalScrollBar().setUI(new GlassScrollBarUI(theme));
            }
        }
    }

    public static GlassScrollPane glassScroll(Component view, LiquidGlassTheme theme) {
        return new GlassScrollPane(view, theme);
    }

    private static final class GlassScrollBarUI extends BasicScrollBarUI {
        private final LiquidGlassTheme theme;

        GlassScrollBarUI(LiquidGlassTheme theme) {
            this.theme = theme;
        }

        @Override
        protected void configureScrollBarColors() {
            trackColor = new Color(0, 0, 0, 0);
            thumbColor = new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 120);
        }

        @Override protected JButton createDecreaseButton(int orientation) { return zeroBtn(); }
        @Override protected JButton createIncreaseButton(int orientation) { return zeroBtn(); }

        private JButton zeroBtn() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            // Transparent track for pure floating capsule feel
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int alpha = isDragging ? 200 : (isThumbRollover() ? 165 : 105);
            g2.setColor(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), alpha));
            g2.fill(new RoundRectangle2D.Float(r.x + 2f, r.y + 2f, Math.max(4f, r.width - 4f), Math.max(4f, r.height - 4f), 8f, 8f));
            g2.dispose();
        }
    }

    public static void styleTextArea(JTextArea area, LiquidGlassTheme theme, boolean monospace) {
        area.setFont(monospace
                ? new Font(Font.MONOSPACED, Font.PLAIN, 12)
                : LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        area.setForeground(theme.textPrimary);
        area.setBackground(theme.inputBg);
        area.setCaretColor(theme.primary);
        area.setBorder(new EmptyBorder(10, 12, 10, 12));
    }

    public static <E> void styleList(JList<E> list, LiquidGlassTheme theme) {
        list.setOpaque(false);
        list.setBackground(new Color(0, 0, 0, 0));
        list.setForeground(theme.textPrimary);
        list.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(l, value, index, isSelected, cellHasFocus);
                lbl.setBorder(new EmptyBorder(7, 10, 7, 10));
                lbl.setFont(LiquidGlassTheme.uiFont(isSelected ? Font.BOLD : Font.PLAIN, 13));
                if (isSelected) {
                    lbl.setOpaque(true);
                    lbl.setBackground(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 60));
                    lbl.setForeground(theme.textPrimary);
                } else {
                    lbl.setOpaque(false);
                    lbl.setForeground(theme.textPrimary);
                }
                return lbl;
            }
        });
    }

    public static void styleTable(JTable table, LiquidGlassTheme theme) {
        table.setOpaque(false);
        table.setBackground(theme.inputBg);
        table.setForeground(theme.textPrimary);
        table.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        table.setRowHeight(32);
        table.setShowGrid(true);
        table.setGridColor(theme.glassBorder);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 65));
        table.setSelectionForeground(theme.textPrimary);

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, isSelected, hasFocus, row, col);
                lbl.setBorder(new EmptyBorder(0, 10, 0, 10));
                if (isSelected) {
                    lbl.setBackground(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 65));
                } else if (row % 2 == 1) {
                    lbl.setBackground(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), theme.dark ? 16 : 9));
                } else {
                    lbl.setBackground(theme.inputBg);
                }
                lbl.setForeground(theme.textPrimary);
                return lbl;
            }
        };
        table.setDefaultRenderer(Object.class, cellRenderer);

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setFont(LiquidGlassTheme.uiFont(Font.BOLD, 12));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, isSelected, hasFocus, row, col);
                lbl.setFont(LiquidGlassTheme.uiFont(Font.BOLD, 12));
                lbl.setForeground(theme.primary);
                lbl.setBackground(theme.dark ? new Color(24, 34, 54) : new Color(238, 244, 255));
                lbl.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, theme.glassBorder),
                        new EmptyBorder(8, 10, 8, 10)));
                lbl.setOpaque(true);
                return lbl;
            }
        });
    }

    public static final class ScoreRingWidget extends JComponent {
        private int score = 100;
        private String grade = "S";
        private LiquidGlassTheme theme;

        public ScoreRingWidget(LiquidGlassTheme theme) {
            this.theme = theme;
            setPreferredSize(new Dimension(92, 92));
            setMinimumSize(new Dimension(92, 92));
        }

        public void update(int score, String grade, LiquidGlassTheme theme) {
            this.score = Math.max(0, Math.min(100, score));
            this.grade = grade;
            this.theme = theme;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int size = Math.min(getWidth(), getHeight()) - 10;
            if (size <= 4) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;

            g2.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 42));
            g2.drawOval(x, y, size, size);

            g2.setPaint(new GradientPaint(x, y, theme.primary, x + size, y + size, theme.secondary));
            g2.draw(new Arc2D.Float(x, y, size, size, 90, -(360f * score / 100f), Arc2D.OPEN));

            g2.setColor(theme.textPrimary);
            g2.setFont(LiquidGlassTheme.uiFont(Font.BOLD, 22));
            FontMetrics fm = g2.getFontMetrics();
            int gw = fm.stringWidth(grade);
            g2.drawString(grade, (getWidth() - gw) / 2, getHeight() / 2 + 2);

            g2.setColor(theme.textSecondary);
            g2.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 11));
            String sub = score + "/100";
            int sw = g2.getFontMetrics().stringWidth(sub);
            g2.drawString(sub, (getWidth() - sw) / 2, getHeight() / 2 + 18);
            g2.dispose();
        }
    }

    public static final class BudgetBarWidget extends JComponent {
        private long[] amounts = new long[5];
        private LiquidGlassTheme theme;

        public BudgetBarWidget(LiquidGlassTheme theme) {
            this.theme = theme;
            setPreferredSize(new Dimension(240, 22));
            setMinimumSize(new Dimension(120, 22));
        }

        public void update(DesktopModels.TravelBudget b, LiquidGlassTheme theme) {
            this.theme = theme;
            if (b != null) {
                amounts = new long[]{
                        Math.max(0L, b.transportCost),
                        Math.max(0L, b.accommodationCost),
                        Math.max(0L, b.foodCost),
                        Math.max(0L, b.souvenirCost),
                        Math.max(0L, b.otherCost)
                };
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight() - 4;
            if (w <= 4 || h <= 2) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color[] colors = {
                    new Color(79, 70, 229),
                    new Color(14, 165, 233),
                    new Color(16, 185, 129),
                    new Color(245, 158, 11),
                    new Color(139, 92, 246)
            };
            g2.setColor(theme.glassBorder);
            g2.fillRoundRect(0, 2, w, h, 14, 14);

            long sum = 0L;
            for (long a : amounts) sum += a;
            if (sum > 0) {
                g2.setClip(new RoundRectangle2D.Float(0, 2, w, h, 14, 14));
                int x = 0;
                for (int i = 0; i < amounts.length; i++) {
                    int segW = (i == amounts.length - 1) ? (w - x) : (int) Math.round((amounts[i] * (double) w) / sum);
                    if (segW > 0) {
                        g2.setColor(colors[i]);
                        g2.fillRect(x, 2, segW, h);
                        x += segW;
                    }
                }
            }
            g2.dispose();
        }
    }

    public static final class LiquidProgressBar extends JComponent {
        private int percent = 0;
        private LiquidGlassTheme theme;

        public LiquidProgressBar(LiquidGlassTheme theme) {
            this.theme = theme;
            setPreferredSize(new Dimension(320, 16));
            setMinimumSize(new Dimension(120, 16));
        }

        public void setProgress(int percent, LiquidGlassTheme theme) {
            this.percent = Math.max(0, Math.min(100, percent));
            this.theme = theme;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 4 || h <= 4) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D track = new RoundRectangle2D.Float(0, 1, w, h - 2, h, h);
            g2.setColor(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 38));
            g2.fill(track);

            int fillW = (int) Math.round(w * (percent / 100.0));
            if (fillW > 2) {
                g2.setClip(track);
                g2.setPaint(new GradientPaint(0, 0, theme.primary, fillW, h, theme.secondary));
                g2.fill(new RoundRectangle2D.Float(0, 1, fillW, h - 2, h, h));
                g2.setColor(new Color(255, 255, 255, 90));
                g2.fillRect(0, 2, fillW, Math.max(2, (h - 2) / 3));
            }
            g2.setClip(null);
            g2.setColor(theme.glassBorder);
            g2.draw(track);
            g2.dispose();
        }
    }
}
