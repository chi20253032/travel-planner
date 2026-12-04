package com.example.desktop;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Custom Graphics2D Liquid Glass & Material 3 Expressive Swing widgets.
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
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            GradientPaint gp = new GradientPaint(0, 0, theme.bgTop, w, h, theme.bgBottom);
            g2.setPaint(gp);
            g2.fillRect(0, 0, w, h);

            // Soft translucent aurora glows in top corners
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, theme.dark ? 0.18f : 0.13f));
            g2.setColor(theme.primary);
            g2.fillOval(-w / 8, -h / 5, w / 2, h / 2);
            g2.setColor(theme.secondary);
            g2.fillOval(w * 2 / 3, h / 2, w / 2, h / 2);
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
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D rr = new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, radius, radius);
            g2.setColor(theme.glassFill);
            g2.fill(rr);

            // Specular highlight along top edge
            g2.setPaint(new GradientPaint(0, 0, theme.specularHighlight, 0, h / 3f, new Color(255, 255, 255, 0)));
            g2.setStroke(new BasicStroke(1.25f));
            g2.draw(rr);

            g2.setColor(theme.glassBorder);
            g2.draw(rr);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static final class GradientButton extends JButton {
        private LiquidGlassTheme theme;
        private boolean primary;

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
        }

        public void setTheme(LiquidGlassTheme theme) {
            this.theme = theme;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D rr = new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, 22f, 22f);
            if (!isEnabled()) {
                g2.setColor(new Color(148, 163, 184, 90));
                g2.fill(rr);
            } else if (primary) {
                Color c1 = getModel().isRollover() ? theme.primary.brighter() : theme.primary;
                Color c2 = getModel().isRollover() ? theme.secondary.brighter() : theme.secondary;
                g2.setPaint(new GradientPaint(0, 0, c1, w, h, c2));
                g2.fill(rr);
            } else {
                g2.setColor(getModel().isRollover()
                        ? new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 42)
                        : new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 22));
                g2.fill(rr);
                g2.setColor(new Color(theme.primary.getRed(), theme.primary.getGreen(), theme.primary.getBlue(), 110));
                g2.draw(rr);
            }
            setForeground(primary ? Color.WHITE : theme.textPrimary);
            g2.dispose();
            super.paintComponent(g);
        }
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
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int size = Math.min(getWidth(), getHeight()) - 10;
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
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight() - 4;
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
}
