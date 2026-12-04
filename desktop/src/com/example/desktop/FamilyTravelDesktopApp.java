package com.example.desktop;

import com.example.desktop.DesktopI18n.Lang;
import com.example.desktop.DesktopModels.*;
import com.example.desktop.GlassComponents.*;
import com.example.desktop.LiquidGlassTheme.ThemeId;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.*;
import java.util.List;

/**
 * Family Travel Planner — Windows Desktop Edition v6.1.0.
 * Zero-dependency JDK 21 application with Liquid Glass UI, 9-language i18n,
 * SHIORI3 share-code compatibility, Print Booklet export, and Android LAN Bridge.
 */
public final class FamilyTravelDesktopApp {

    public static void main(String[] args) {
        if (args != null) {
            for (String arg : args) {
                if ("--smoke-test".equalsIgnoreCase(arg)) {
                    runHeadlessSmokeTest();
                    return;
                }
            }
        }
        System.setProperty("sun.java2d.dpiaware", "true");
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
            new FamilyTravelDesktopApp().start();
        });
    }

    public static void runHeadlessSmokeTest() {
        AppState state = TripEngine.createDefaultAppState(Lang.EN);
        TripBundle bundle = state.trips.get(0);
        DesktopI18n i18n = new DesktopI18n(Lang.EN);
        HealthReport health = TripEngine.analyzeHealth(bundle, i18n);
        if (health.score < 50) throw new IllegalStateException("Unexpected smoke score: " + health.score);
        String code = TripEngine.encodeToShareString(bundle);
        List<TripBundle> decoded = TripEngine.decodeAnyFromShareString(code);
        if (decoded.size() != 1 || !bundle.plan.title.equals(decoded.get(0).plan.title)) {
            throw new IllegalStateException("SHIORI3 roundtrip mismatch");
        }
        String html = ShioriHtmlExporter.generateBookletHtml(bundle, state.members, i18n, "#4F46E5", false);
        if (!html.contains("<!DOCTYPE html>") || html.contains("<script")) {
            throw new IllegalStateException("Invalid booklet HTML output");
        }
        System.out.println("SMOKE_TEST_OK v" + DesktopModels.APP_VERSION);
    }

    private final Path storagePath = MiniJson.defaultStoragePath();
    private final LanSyncClient lanClient = new LanSyncClient();
    private final Deque<AppState> undoStack = new ArrayDeque<>();
    private final Deque<AppState> redoStack = new ArrayDeque<>();

    private AppState state;
    private DesktopI18n i18n;
    private LiquidGlassTheme theme;

    private JFrame frame;
    private AuroraCanvas rootCanvas;
    private JLabel statusLabel;
    private int activeTabIndex = 0;

    private void start() {
        this.state = TripEngine.loadAppState(storagePath, Lang.SYSTEM);
        refreshStyleObjects();
        frame = new JFrame(i18n.appTitle() + " — " + i18n.desktopEditionBadge());
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1060, 720));
        frame.setSize(1240, 820);
        frame.setLocationRelativeTo(null);
        rebuildUi();
        frame.setVisible(true);
    }

    private void refreshStyleObjects() {
        this.i18n = new DesktopI18n(Lang.fromCode(state.languageCode));
        this.theme = LiquidGlassTheme.create(state.themeId, state.darkMode);
    }

    private TripBundle activeBundle() {
        if (state.trips.isEmpty()) {
            AppState fresh = TripEngine.createDefaultAppState(i18n.language());
            state.trips.addAll(fresh.trips);
            state.activeTripId = state.trips.get(0).plan.id;
        }
        for (TripBundle b : state.trips) {
            if (b.plan.id == state.activeTripId) return b;
        }
        state.activeTripId = state.trips.get(0).plan.id;
        return state.trips.get(0);
    }

    private void snapshotForUndo() {
        try {
            AppState snap = TripEngine.appStateFromJson(TripEngine.appStateToJson(state));
            undoStack.push(snap);
            if (undoStack.size() > 30) {
                while (undoStack.size() > 30) undoStack.removeLast();
            }
            redoStack.clear();
        } catch (Exception ignored) {}
    }

    private void commitAndPersist(String message) {
        try {
            TripEngine.saveAppState(storagePath, state);
            if (statusLabel != null) statusLabel.setText(message != null ? message : i18n.statusSavedOk());
        } catch (Exception ex) {
            if (statusLabel != null) statusLabel.setText("Save failed: " + ex.getMessage());
        }
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        try {
            redoStack.push(TripEngine.appStateFromJson(TripEngine.appStateToJson(state)));
            state = undoStack.pop();
            commitAndPersist(i18n.btnUndo());
            rebuildUi();
        } catch (Exception ignored) {}
    }

    private void redo() {
        if (redoStack.isEmpty()) return;
        try {
            undoStack.push(TripEngine.appStateFromJson(TripEngine.appStateToJson(state)));
            state = redoStack.pop();
            commitAndPersist(i18n.btnRedo());
            rebuildUi();
        } catch (Exception ignored) {}
    }

    private void rebuildUi() {
        refreshStyleObjects();
        if (frame != null) {
            frame.setTitle(i18n.appTitle() + " — " + i18n.desktopEditionBadge());
        }
        rootCanvas = new AuroraCanvas(theme, new BorderLayout(12, 12));
        rootCanvas.setBorder(new EmptyBorder(12, 14, 12, 14));

        rootCanvas.add(buildHeaderBar(), BorderLayout.NORTH);
        rootCanvas.add(buildMainBody(), BorderLayout.CENTER);
        rootCanvas.add(buildFooterBar(), BorderLayout.SOUTH);

        frame.setContentPane(rootCanvas);
        frame.revalidate();
        frame.repaint();
    }

    private JComponent buildHeaderBar() {
        GlassCard header = new GlassCard(theme, new BorderLayout(12, 8), 12, 20);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        left.setOpaque(false);
        JLabel titleLbl = new JLabel(i18n.appTitle());
        titleLbl.setFont(LiquidGlassTheme.uiFont(Font.BOLD, 18));
        titleLbl.setForeground(theme.textPrimary);

        JLabel verBadge = new JLabel("  " + i18n.desktopEditionBadge() + "  ");
        verBadge.setFont(LiquidGlassTheme.uiFont(Font.BOLD, 11));
        verBadge.setForeground(theme.primary);
        left.add(titleLbl);
        left.add(verBadge);

        JComboBox<String> tripBox = new JComboBox<>();
        tripBox.setFont(LiquidGlassTheme.uiFont(Font.BOLD, 13));
        int selectedIdx = 0;
        for (int i = 0; i < state.trips.size(); i++) {
            TripBundle tb = state.trips.get(i);
            tripBox.addItem("#" + tb.plan.id + "  " + tb.plan.title);
            if (tb.plan.id == state.activeTripId) selectedIdx = i;
        }
        if (tripBox.getItemCount() > 0) tripBox.setSelectedIndex(selectedIdx);
        tripBox.addActionListener(e -> {
            int idx = tripBox.getSelectedIndex();
            if (idx >= 0 && idx < state.trips.size()) {
                state.activeTripId = state.trips.get(idx).plan.id;
                commitAndPersist(null);
                rebuildUi();
            }
        });
        left.add(tripBox);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        actions.setOpaque(false);

        GradientButton undoBtn = new GradientButton(i18n.btnUndo(), theme, false);
        undoBtn.setEnabled(!undoStack.isEmpty());
        undoBtn.addActionListener(e -> undo());

        GradientButton redoBtn = new GradientButton(i18n.btnRedo(), theme, false);
        redoBtn.setEnabled(!redoStack.isEmpty());
        redoBtn.addActionListener(e -> redo());

        GradientButton newBtn = new GradientButton("+ " + i18n.btnNewTrip(), theme, false);
        newBtn.addActionListener(e -> showNewTripDialog());

        GradientButton pullBtn = new GradientButton(i18n.btnPullAndroid(), theme, false);
        pullBtn.addActionListener(e -> performPullFromAndroid());

        GradientButton pushBtn = new GradientButton(i18n.btnPushAndroid(), theme, true);
        pushBtn.addActionListener(e -> performPushToAndroid());

        actions.add(undoBtn);
        actions.add(redoBtn);
        actions.add(newBtn);
        actions.add(pullBtn);
        actions.add(pushBtn);

        header.add(left, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JComponent buildMainBody() {
        JPanel body = new JPanel(new BorderLayout(12, 12));
        body.setOpaque(false);

        // Navigation rail on left
        GlassCard rail = new GlassCard(theme, new BoxLayout(new JPanel(), BoxLayout.Y_AXIS), 10, 20);
        rail.setLayout(new GridLayout(8, 1, 0, 8));
        rail.setPreferredSize(new Dimension(210, 0));

        String[] tabTitles = {
                i18n.tabDashboard(),
                i18n.tabTimeline(),
                i18n.tabChecklist(),
                i18n.tabBudget(),
                i18n.tabMembers(),
                i18n.tabPrint(),
                i18n.tabSync()
        };
        for (int i = 0; i < tabTitles.length; i++) {
            final int idx = i;
            GradientButton navBtn = new GradientButton(tabTitles[i], theme, activeTabIndex == idx);
            navBtn.setHorizontalAlignment(SwingConstants.LEFT);
            navBtn.addActionListener(e -> {
                activeTabIndex = idx;
                rebuildUi();
            });
            rail.add(navBtn);
        }

        JComponent content = switch (activeTabIndex) {
            case 0 -> buildDashboardPane();
            case 1 -> buildTimelinePane();
            case 2 -> buildChecklistAndSpotsPane();
            case 3 -> buildBudgetAndSettlementPane();
            case 4 -> buildMembersAndNotesPane();
            case 5 -> buildPrintBookletPane();
            default -> buildLanAndSettingsPane();
        };

        JScrollPane scroll = new JScrollPane(content);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(18);

        body.add(rail, BorderLayout.WEST);
        body.add(scroll, BorderLayout.CENTER);
        return body;
    }

    private JComponent buildFooterBar() {
        GlassCard footer = new GlassCard(theme, new BorderLayout(10, 4), 8, 14);
        statusLabel = new JLabel(storagePath.toString() + "  |  " + i18n.statusSavedOk());
        statusLabel.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 12));
        statusLabel.setForeground(theme.textSecondary);
        footer.add(statusLabel, BorderLayout.WEST);

        JLabel compat = new JLabel("Android SHIORI3 / SHIORI_MULTI3 & /api/desktop-snapshot Compatible");
        compat.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 11));
        compat.setForeground(theme.textSecondary);
        footer.add(compat, BorderLayout.EAST);
        return footer;
    }

    // --- TAB 1: DASHBOARD ---
    private JComponent buildDashboardPane() {
        TripBundle b = activeBundle();
        HealthReport health = TripEngine.analyzeHealth(b, i18n);
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // Readiness Pulse Card
        GlassCard pulse = new GlassCard(theme, new BorderLayout(16, 8), 16, 20);
        ScoreRingWidget ring = new ScoreRingWidget(theme);
        ring.update(health.score, health.grade, theme);
        pulse.add(ring, BorderLayout.WEST);

        JPanel pulseCenter = new JPanel(new GridLayout(3, 1, 4, 4));
        pulseCenter.setOpaque(false);
        JLabel pulseTitle = label(i18n.readinessPulseTitle(), Font.BOLD, 16, theme.textPrimary);
        JLabel pulseSummary = label(health.summary, Font.BOLD, 13,
                health.alerts.isEmpty() ? theme.success : theme.primary);
        JLabel pulseStats = label(
                i18n.labelPackingList() + ": " + health.packedCount + "/" + health.totalPacking + " (" + health.packingPercent + "%)   |   "
                        + i18n.labelTotalBudget() + ": " + nf.format(health.plannedBudget) + "   |   "
                        + i18n.labelTotalSpent() + ": " + nf.format(health.actualSpent),
                Font.PLAIN, 13, theme.textSecondary);
        pulseCenter.add(pulseTitle);
        pulseCenter.add(pulseSummary);
        pulseCenter.add(pulseStats);
        pulse.add(pulseCenter, BorderLayout.CENTER);
        stack.add(pulse);
        stack.add(Box.createVerticalStrut(12));

        // Editable Plan Details Card
        GlassCard formCard = new GlassCard(theme, new BorderLayout(10, 12), 16, 20);
        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 10));
        grid.setOpaque(false);

        JTextField fTitle = textField(b.plan.title);
        JTextField fDest = textField(b.plan.destinations);
        JTextField fStart = textField(b.plan.startDateString);
        JTextField fDays = textField(b.plan.days);
        JTextField fTrans = textField(b.plan.transport);
        JTextField fAccom = textField(b.plan.accommodation);
        JTextField fStatus = textField(b.plan.reservationStatus);
        JTextField fHome = textField(b.plan.homeLocation);
        JTextField fMemo = textField(b.plan.memo);

        addFieldPair(grid, "Title", fTitle);
        addFieldPair(grid, i18n.labelDestinations(), fDest);
        addFieldPair(grid, "Start Date (YYYY-MM-DD)", fStart);
        addFieldPair(grid, i18n.labelDates(), fDays);
        addFieldPair(grid, i18n.labelTransport(), fTrans);
        addFieldPair(grid, i18n.labelAccommodation(), fAccom);
        addFieldPair(grid, i18n.labelStatus(), fStatus);
        addFieldPair(grid, i18n.labelHomeOrigin(), fHome);
        addFieldPair(grid, i18n.labelMemo(), fMemo);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        btnRow.setOpaque(false);

        GradientButton saveBtn = new GradientButton(i18n.btnSaveNow(), theme, true);
        saveBtn.addActionListener(e -> {
            snapshotForUndo();
            b.plan.title = fTitle.getText().trim();
            b.plan.destinations = fDest.getText().trim();
            b.plan.startDateString = fStart.getText().trim();
            b.plan.days = fDays.getText().trim();
            b.plan.transport = fTrans.getText().trim();
            b.plan.accommodation = fAccom.getText().trim();
            b.plan.reservationStatus = fStatus.getText().trim();
            b.plan.homeLocation = fHome.getText().trim();
            b.plan.memo = fMemo.getText().trim();
            b.plan.updatedAt = System.currentTimeMillis();
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });

        GradientButton expCodeBtn = new GradientButton(i18n.btnExportShareCode(), theme, false);
        expCodeBtn.addActionListener(e -> showShareCodeDialog(b));

        GradientButton impCodeBtn = new GradientButton(i18n.btnImportShareCode(), theme, false);
        impCodeBtn.addActionListener(e -> showImportShareCodeDialog());

        GradientButton expJsonBtn = new GradientButton(i18n.btnExportJson(), theme, false);
        expJsonBtn.addActionListener(e -> exportBundleToJsonFile(b));

        GradientButton impJsonBtn = new GradientButton(i18n.btnImportJson(), theme, false);
        impJsonBtn.addActionListener(e -> importBundleFromJsonFile());

        GradientButton delTripBtn = new GradientButton(i18n.btnDeleteTrip(), theme, false);
        delTripBtn.setEnabled(state.trips.size() > 1);
        delTripBtn.addActionListener(e -> {
            if (state.trips.size() <= 1) return;
            snapshotForUndo();
            state.trips.removeIf(t -> t.plan.id == b.plan.id);
            state.activeTripId = state.trips.get(0).plan.id;
            commitAndPersist("Deleted trip #" + b.plan.id);
            rebuildUi();
        });

        btnRow.add(saveBtn);
        btnRow.add(expCodeBtn);
        btnRow.add(impCodeBtn);
        btnRow.add(expJsonBtn);
        btnRow.add(impJsonBtn);
        btnRow.add(delTripBtn);

        formCard.add(grid, BorderLayout.CENTER);
        formCard.add(btnRow, BorderLayout.SOUTH);
        stack.add(formCard);
        return stack;
    }

    // --- TAB 2: TIMELINE ---
    private JComponent buildTimelinePane() {
        TripBundle b = activeBundle();
        GlassCard card = new GlassCard(theme, new BorderLayout(10, 12), 16, 20);

        String[] cols = {i18n.labelDay(), i18n.labelTime(), i18n.labelActivity(), i18n.labelNote()};
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        for (TimelineItem t : b.timeline) {
            model.addRow(new Object[]{t.day, t.time, t.activity, t.note});
        }
        JTable table = styledTable(model);

        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        addRow.setOpaque(false);
        JTextField fDay = textField("1"); fDay.setColumns(4);
        JTextField fTime = textField("10:00"); fTime.setColumns(6);
        JTextField fAct = textField(""); fAct.setColumns(20);
        JTextField fNote = textField(""); fNote.setColumns(16);

        GradientButton addBtn = new GradientButton("+ " + i18n.btnAddItem(), theme, true);
        addBtn.addActionListener(e -> {
            String act = fAct.getText().trim();
            if (act.isEmpty()) return;
            snapshotForUndo();
            TimelineItem t = new TimelineItem();
            t.id = nextId(b.timeline.stream().mapToInt(x -> x.id));
            t.travelId = b.plan.id;
            try { t.day = Math.max(1, Integer.parseInt(fDay.getText().trim())); }
            catch (NumberFormatException ignored) { t.day = 1; }
            t.time = fTime.getText().trim().isEmpty() ? "09:00" : fTime.getText().trim();
            t.activity = act;
            t.note = fNote.getText().trim();
            b.timeline.add(t);
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });

        GradientButton sortBtn = new GradientButton(i18n.btnSortTimeline(), theme, false);
        sortBtn.addActionListener(e -> {
            snapshotForUndo();
            List<TimelineItem> sorted = TripEngine.sortTimelineChronologically(b.timeline);
            b.timeline.clear();
            b.timeline.addAll(sorted);
            commitAndPersist(i18n.btnSortTimeline());
            rebuildUi();
        });

        GradientButton delBtn = new GradientButton(i18n.btnDeleteSelected(), theme, false);
        delBtn.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0 && row < b.timeline.size()) {
                snapshotForUndo();
                b.timeline.remove(row);
                commitAndPersist(i18n.statusSavedOk());
                rebuildUi();
            }
        });

        addRow.add(label(i18n.labelDay(), Font.PLAIN, 12, theme.textSecondary));
        addRow.add(fDay);
        addRow.add(label(i18n.labelTime(), Font.PLAIN, 12, theme.textSecondary));
        addRow.add(fTime);
        addRow.add(label(i18n.labelActivity(), Font.PLAIN, 12, theme.textSecondary));
        addRow.add(fAct);
        addRow.add(label(i18n.labelNote(), Font.PLAIN, 12, theme.textSecondary));
        addRow.add(fNote);
        addRow.add(addBtn);
        addRow.add(sortBtn);
        addRow.add(delBtn);

        card.add(new JScrollPane(table), BorderLayout.CENTER);
        card.add(addRow, BorderLayout.SOUTH);
        return card;
    }

    // --- TAB 3: PACKING, DINING & WISH SPOTS ---
    private JComponent buildChecklistAndSpotsPane() {
        TripBundle b = activeBundle();
        JPanel split = new JPanel(new GridLayout(1, 2, 12, 12));
        split.setOpaque(false);

        // Packing Card
        GlassCard packCard = new GlassCard(theme, new BorderLayout(8, 8), 14, 20);
        packCard.add(label(i18n.labelPackingList(), Font.BOLD, 15, theme.textPrimary), BorderLayout.NORTH);

        JPanel listPanel = new JPanel();
        listPanel.setOpaque(false);
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        for (ChecklistItem item : b.checklist) {
            JRowPanel row = new JRowPanel();
            JCheckBox cb = new JCheckBox(item.name, item.isChecked);
            cb.setOpaque(false);
            cb.setForeground(theme.textPrimary);
            cb.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
            cb.addActionListener(e -> {
                snapshotForUndo();
                item.isChecked = cb.isSelected();
                commitAndPersist(null);
            });
            JButton rm = new JButton("x");
            rm.addActionListener(e -> {
                snapshotForUndo();
                b.checklist.remove(item);
                commitAndPersist(null);
                rebuildUi();
            });
            row.add(cb, BorderLayout.CENTER);
            row.add(rm, BorderLayout.EAST);
            listPanel.add(row);
        }
        packCard.add(new JScrollPane(listPanel), BorderLayout.CENTER);

        JPanel packAdd = new JPanel(new BorderLayout(6, 6));
        packAdd.setOpaque(false);
        JTextField fPack = textField("");
        GradientButton bPackAdd = new GradientButton("+ " + i18n.btnAddItem(), theme, true);
        bPackAdd.addActionListener(e -> {
            String nm = fPack.getText().trim();
            if (nm.isEmpty()) return;
            snapshotForUndo();
            ChecklistItem ci = new ChecklistItem();
            ci.id = nextId(b.checklist.stream().mapToInt(x -> x.id));
            ci.travelId = b.plan.id;
            ci.name = nm;
            b.checklist.add(ci);
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });
        packAdd.add(fPack, BorderLayout.CENTER);
        packAdd.add(bPackAdd, BorderLayout.EAST);
        packCard.add(packAdd, BorderLayout.SOUTH);

        // Dining & Wish Spots Card
        GlassCard spotCard = new GlassCard(theme, new BorderLayout(8, 8), 14, 20);
        spotCard.add(label(i18n.labelFoodPlans() + " / " + i18n.labelWishPlaces(), Font.BOLD, 15, theme.textPrimary), BorderLayout.NORTH);
        DefaultListModel<String> spotModel = new DefaultListModel<>();
        for (FoodPlan f : b.foodPlans) {
            spotModel.addElement("[" + i18n.labelDay() + " " + f.day + " " + f.mealType + "] " + f.restaurantName);
        }
        for (WishPlace w : b.wishPlaces) {
            spotModel.addElement("[" + w.category + "] " + w.name + (w.note.isEmpty() ? "" : " - " + w.note));
        }
        JList<String> spotList = new JList<>(spotModel);
        spotList.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        spotCard.add(new JScrollPane(spotList), BorderLayout.CENTER);

        JPanel spotForm = new JPanel(new GridLayout(2, 1, 6, 6));
        spotForm.setOpaque(false);
        JPanel r1 = new JPanel(new BorderLayout(6, 6)); r1.setOpaque(false);
        JTextField fSpotName = textField("");
        JComboBox<String> kindBox = new JComboBox<>(new String[]{i18n.labelFoodPlans(), i18n.labelWishPlaces()});
        GradientButton bSpotAdd = new GradientButton("+ " + i18n.btnAddItem(), theme, true);
        bSpotAdd.addActionListener(e -> {
            String nm = fSpotName.getText().trim();
            if (nm.isEmpty()) return;
            snapshotForUndo();
            if (kindBox.getSelectedIndex() == 0) {
                FoodPlan f = new FoodPlan();
                f.id = nextId(b.foodPlans.stream().mapToInt(x -> x.id));
                f.travelId = b.plan.id;
                f.day = 1;
                f.mealType = "Lunch";
                f.restaurantName = nm;
                b.foodPlans.add(f);
            } else {
                WishPlace w = new WishPlace();
                w.id = nextId(b.wishPlaces.stream().mapToInt(x -> x.id));
                w.travelId = b.plan.id;
                w.name = nm;
                b.wishPlaces.add(w);
            }
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });
        r1.add(kindBox, BorderLayout.WEST);
        r1.add(fSpotName, BorderLayout.CENTER);
        r1.add(bSpotAdd, BorderLayout.EAST);

        GradientButton rmSpotBtn = new GradientButton(i18n.btnDeleteSelected(), theme, false);
        rmSpotBtn.addActionListener(e -> {
            int idx = spotList.getSelectedIndex();
            if (idx < 0) return;
            snapshotForUndo();
            if (idx < b.foodPlans.size()) {
                b.foodPlans.remove(idx);
            } else {
                int wIdx = idx - b.foodPlans.size();
                if (wIdx >= 0 && wIdx < b.wishPlaces.size()) b.wishPlaces.remove(wIdx);
            }
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });
        spotForm.add(r1);
        spotForm.add(rmSpotBtn);
        spotCard.add(spotForm, BorderLayout.SOUTH);

        split.add(packCard);
        split.add(spotCard);
        return split;
    }

    // --- TAB 4: BUDGET & SPLIT SETTLEMENT ---
    private JComponent buildBudgetAndSettlementPane() {
        TripBundle b = activeBundle();
        SettlementSummary settlement = TripEngine.calculateSettlement(b.expenses, state.members);
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // Planned Budget Card
        GlassCard budgetCard = new GlassCard(theme, new BorderLayout(10, 10), 14, 20);
        budgetCard.add(label(i18n.labelBudgetBreakdown() + "  (" + i18n.labelTotalBudget() + ": " + nf.format(b.budget.total()) + ")", Font.BOLD, 15, theme.textPrimary), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.setOpaque(false);
        BudgetBarWidget bar = new BudgetBarWidget(theme);
        bar.update(b.budget, theme);
        center.add(bar, BorderLayout.NORTH);

        JPanel bGrid = new JPanel(new GridLayout(1, 6, 8, 6));
        bGrid.setOpaque(false);
        JTextField bt = textField(String.valueOf(b.budget.transportCost));
        JTextField ba = textField(String.valueOf(b.budget.accommodationCost));
        JTextField bf = textField(String.valueOf(b.budget.foodCost));
        JTextField bs = textField(String.valueOf(b.budget.souvenirCost));
        JTextField bo = textField(String.valueOf(b.budget.otherCost));
        bGrid.add(labeledBox(i18n.catTransport(), bt));
        bGrid.add(labeledBox(i18n.catAccom(), ba));
        bGrid.add(labeledBox(i18n.catFood(), bf));
        bGrid.add(labeledBox(i18n.catSouvenir(), bs));
        bGrid.add(labeledBox(i18n.catOther(), bo));

        GradientButton saveBudgetBtn = new GradientButton(i18n.btnSaveNow(), theme, true);
        saveBudgetBtn.addActionListener(e -> {
            snapshotForUndo();
            b.budget.transportCost = parseLongSafe(bt.getText());
            b.budget.accommodationCost = parseLongSafe(ba.getText());
            b.budget.foodCost = parseLongSafe(bf.getText());
            b.budget.souvenirCost = parseLongSafe(bs.getText());
            b.budget.otherCost = parseLongSafe(bo.getText());
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });
        bGrid.add(saveBudgetBtn);
        center.add(bGrid, BorderLayout.CENTER);
        budgetCard.add(center, BorderLayout.CENTER);
        stack.add(budgetCard);
        stack.add(Box.createVerticalStrut(12));

        // Expenses & Settlement
        GlassCard expCard = new GlassCard(theme, new BorderLayout(10, 10), 14, 20);
        expCard.add(label(i18n.labelExpenseLog() + "  (" + i18n.labelTotalSpent() + ": " + nf.format(settlement.totalExpense) + ")", Font.BOLD, 15, theme.textPrimary), BorderLayout.NORTH);

        String[] cols = {"Title", "Amount", "Paid By", "Split", "Category"};
        DefaultTableModel expModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (ExpenseRecord er : b.expenses) {
            expModel.addRow(new Object[]{er.title, nf.format(er.amount), er.paidByMember, er.splitForMembers, er.category});
        }
        JTable expTable = styledTable(expModel);

        StringBuilder settleText = new StringBuilder(i18n.labelSettlementSummary()).append(":  ");
        if (settlement.payments.isEmpty()) {
            settleText.append(i18n.labelSettlementBalanced());
        } else {
            for (int i = 0; i < settlement.payments.size(); i++) {
                SettlementPayment p = settlement.payments.get(i);
                if (i > 0) settleText.append("   |   ");
                settleText.append(p.fromMember).append(" -> ").append(p.toMember).append(": ").append(nf.format(p.amount));
            }
        }
        JLabel settleLbl = label(settleText.toString(), Font.BOLD, 13, theme.primary);

        JPanel expBottom = new JPanel(new BorderLayout(8, 8));
        expBottom.setOpaque(false);
        expBottom.add(settleLbl, BorderLayout.NORTH);

        JPanel expAdd = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        expAdd.setOpaque(false);
        JTextField fTitle = textField(""); fTitle.setColumns(14);
        JTextField fAmt = textField("3000"); fAmt.setColumns(8);
        JComboBox<String> fPayer = new JComboBox<>();
        for (Member m : state.members) fPayer.addItem(m.name);
        JTextField fSplit = textField(i18n.msgAllTokensPrompt()); fSplit.setColumns(10);

        GradientButton addExpBtn = new GradientButton("+ " + i18n.btnAddItem(), theme, true);
        addExpBtn.addActionListener(e -> {
            String title = fTitle.getText().trim();
            long amt = parseLongSafe(fAmt.getText());
            if (title.isEmpty() || amt <= 0) return;
            snapshotForUndo();
            ExpenseRecord er = new ExpenseRecord();
            er.id = nextId(b.expenses.stream().mapToInt(x -> x.id));
            er.travelId = b.plan.id;
            er.title = title;
            er.amount = amt;
            er.paidByMember = fPayer.getSelectedItem() != null ? fPayer.getSelectedItem().toString() : "Member";
            er.splitForMembers = fSplit.getText().trim().isEmpty() ? i18n.msgAllTokensPrompt() : fSplit.getText().trim();
            er.category = i18n.catOther();
            b.expenses.add(er);
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });

        GradientButton delExpBtn = new GradientButton(i18n.btnDeleteSelected(), theme, false);
        delExpBtn.addActionListener(e -> {
            int row = expTable.getSelectedRow();
            if (row >= 0 && row < b.expenses.size()) {
                snapshotForUndo();
                b.expenses.remove(row);
                commitAndPersist(i18n.statusSavedOk());
                rebuildUi();
            }
        });

        expAdd.add(label("Title", Font.PLAIN, 12, theme.textSecondary));
        expAdd.add(fTitle);
        expAdd.add(label("Amount", Font.PLAIN, 12, theme.textSecondary));
        expAdd.add(fAmt);
        expAdd.add(fPayer);
        expAdd.add(label("Split", Font.PLAIN, 12, theme.textSecondary));
        expAdd.add(fSplit);
        expAdd.add(addExpBtn);
        expAdd.add(delExpBtn);
        expBottom.add(expAdd, BorderLayout.SOUTH);

        expCard.add(new JScrollPane(expTable), BorderLayout.CENTER);
        expCard.add(expBottom, BorderLayout.SOUTH);
        stack.add(expCard);
        return stack;
    }

    // --- TAB 5: MEMBERS & STICKY NOTES ---
    private JComponent buildMembersAndNotesPane() {
        TripBundle b = activeBundle();
        JPanel split = new JPanel(new GridLayout(1, 2, 12, 12));
        split.setOpaque(false);

        GlassCard memCard = new GlassCard(theme, new BorderLayout(8, 8), 14, 20);
        memCard.add(label(i18n.tabMembers(), Font.BOLD, 15, theme.textPrimary), BorderLayout.NORTH);
        DefaultListModel<String> memModel = new DefaultListModel<>();
        for (Member m : state.members) memModel.addElement(m.name + " (" + m.role + ")");
        JList<String> memList = new JList<>(memModel);
        memList.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        memCard.add(new JScrollPane(memList), BorderLayout.CENTER);

        JPanel memAdd = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4)); memAdd.setOpaque(false);
        JTextField fMName = textField(""); fMName.setColumns(12);
        GradientButton bMAdd = new GradientButton("+ " + i18n.btnAddItem(), theme, true);
        bMAdd.addActionListener(e -> {
            String nm = fMName.getText().trim();
            if (nm.isEmpty()) return;
            snapshotForUndo();
            Member m = new Member();
            m.name = nm;
            m.role = "Family";
            state.members.add(m);
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });
        GradientButton bMRm = new GradientButton(i18n.btnDeleteSelected(), theme, false);
        bMRm.addActionListener(e -> {
            int idx = memList.getSelectedIndex();
            if (idx >= 0 && idx < state.members.size() && state.members.size() > 1) {
                snapshotForUndo();
                state.members.remove(idx);
                commitAndPersist(i18n.statusSavedOk());
                rebuildUi();
            }
        });
        memAdd.add(fMName); memAdd.add(bMAdd); memAdd.add(bMRm);
        memCard.add(memAdd, BorderLayout.SOUTH);

        GlassCard noteCard = new GlassCard(theme, new BorderLayout(8, 8), 14, 20);
        noteCard.add(label(i18n.labelNote(), Font.BOLD, 15, theme.textPrimary), BorderLayout.NORTH);
        DefaultListModel<String> noteModel = new DefaultListModel<>();
        for (StickyNote s : b.stickyNotes) noteModel.addElement((s.author.isEmpty() ? "Note" : s.author) + ": " + s.content);
        JList<String> noteList = new JList<>(noteModel);
        noteList.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        noteCard.add(new JScrollPane(noteList), BorderLayout.CENTER);

        JPanel noteAdd = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4)); noteAdd.setOpaque(false);
        JTextField fNoteBody = textField(""); fNoteBody.setColumns(18);
        GradientButton bNAdd = new GradientButton("+ " + i18n.btnAddItem(), theme, true);
        bNAdd.addActionListener(e -> {
            String txt = fNoteBody.getText().trim();
            if (txt.isEmpty()) return;
            snapshotForUndo();
            StickyNote n = new StickyNote();
            n.id = nextId(b.stickyNotes.stream().mapToInt(x -> x.id));
            n.travelId = b.plan.id;
            n.author = state.members.isEmpty() ? "Family" : state.members.get(0).name;
            n.content = txt;
            b.stickyNotes.add(n);
            commitAndPersist(i18n.statusSavedOk());
            rebuildUi();
        });
        GradientButton bNRm = new GradientButton(i18n.btnDeleteSelected(), theme, false);
        bNRm.addActionListener(e -> {
            int idx = noteList.getSelectedIndex();
            if (idx >= 0 && idx < b.stickyNotes.size()) {
                snapshotForUndo();
                b.stickyNotes.remove(idx);
                commitAndPersist(i18n.statusSavedOk());
                rebuildUi();
            }
        });
        noteAdd.add(fNoteBody); noteAdd.add(bNAdd); noteAdd.add(bNRm);
        noteCard.add(noteAdd, BorderLayout.SOUTH);

        split.add(memCard);
        split.add(noteCard);
        return split;
    }

    // --- TAB 6: PRINT BOOKLET ---
    private JComponent buildPrintBookletPane() {
        TripBundle b = activeBundle();
        GlassCard card = new GlassCard(theme, new BorderLayout(12, 12), 16, 20);

        JCheckBox inkSaverBox = new JCheckBox("Ink-Saver Print Mode (Clean White Paper)");
        inkSaverBox.setOpaque(false);
        inkSaverBox.setForeground(theme.textPrimary);
        inkSaverBox.setFont(LiquidGlassTheme.uiFont(Font.BOLD, 13));

        JTextArea htmlPreview = new JTextArea(ShioriHtmlExporter.generateBookletHtml(b, state.members, i18n, theme.themeId.primaryHex, false));
        htmlPreview.setEditable(false);
        htmlPreview.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        inkSaverBox.addActionListener(e ->
                htmlPreview.setText(ShioriHtmlExporter.generateBookletHtml(b, state.members, i18n, theme.themeId.primaryHex, inkSaverBox.isSelected())));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        top.setOpaque(false);
        top.add(inkSaverBox);

        GradientButton openBtn = new GradientButton(i18n.btnOpenBrowser(), theme, true);
        openBtn.addActionListener(e -> {
            try {
                Path tmp = Files.createTempFile("family_shiori_", ".html");
                Files.writeString(tmp, htmlPreview.getText(), StandardCharsets.UTF_8);
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(tmp.toUri());
                } else {
                    JOptionPane.showMessageDialog(frame, "Saved to: " + tmp);
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        GradientButton saveBtn = new GradientButton(i18n.btnSaveHtml(), theme, false);
        saveBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File("travel_booklet_" + b.plan.id + ".html"));
            if (chooser.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
                try {
                    Files.writeString(chooser.getSelectedFile().toPath(), htmlPreview.getText(), StandardCharsets.UTF_8);
                    commitAndPersist("HTML saved: " + chooser.getSelectedFile().getName());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        top.add(openBtn);
        top.add(saveBtn);

        card.add(top, BorderLayout.NORTH);
        card.add(new JScrollPane(htmlPreview), BorderLayout.CENTER);
        return card;
    }

    // --- TAB 7: ANDROID LAN BRIDGE, AI RELAY, LANGUAGE, THEME & GITHUB UPDATER ---
    private JComponent buildLanAndSettingsPane() {
        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // Android LAN Bridge Card
        GlassCard lanCard = new GlassCard(theme, new BorderLayout(10, 10), 16, 20);
        lanCard.add(label(i18n.labelAndroidServerUrl(), Font.BOLD, 15, theme.textPrimary), BorderLayout.NORTH);

        JPanel lanRow = new JPanel(new BorderLayout(8, 8));
        lanRow.setOpaque(false);
        JTextField fUrl = textField(state.androidLanUrl);
        GradientButton saveUrlBtn = new GradientButton(i18n.btnSaveNow(), theme, false);
        saveUrlBtn.addActionListener(e -> {
            state.androidLanUrl = fUrl.getText().trim();
            commitAndPersist(i18n.statusSavedOk());
        });
        GradientButton pullBtn = new GradientButton(i18n.btnPullAndroid(), theme, true);
        pullBtn.addActionListener(e -> {
            state.androidLanUrl = fUrl.getText().trim();
            performPullFromAndroid();
        });
        GradientButton pushBtn = new GradientButton(i18n.btnPushAndroid(), theme, false);
        pushBtn.addActionListener(e -> {
            state.androidLanUrl = fUrl.getText().trim();
            performPushToAndroid();
        });
        JPanel lanBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        lanBtns.setOpaque(false);
        lanBtns.add(saveUrlBtn);
        lanBtns.add(pullBtn);
        lanBtns.add(pushBtn);
        lanRow.add(fUrl, BorderLayout.CENTER);
        lanRow.add(lanBtns, BorderLayout.EAST);
        lanCard.add(lanRow, BorderLayout.CENTER);
        stack.add(lanCard);
        stack.add(Box.createVerticalStrut(12));

        // Android Gemini AI Relay Card
        GlassCard aiCard = new GlassCard(theme, new BorderLayout(8, 8), 16, 20);
        aiCard.add(label(i18n.labelAiRelayTitle(), Font.BOLD, 15, theme.textPrimary), BorderLayout.NORTH);
        JTextArea aiOutput = new JTextArea(6, 40);
        aiOutput.setEditable(false);
        aiOutput.setLineWrap(true);
        aiOutput.setWrapStyleWord(true);
        JPanel aiInputRow = new JPanel(new BorderLayout(8, 8)); aiInputRow.setOpaque(false);
        JTextField fPrompt = textField("");
        GradientButton askBtn = new GradientButton("Ask Android Gemini AI", theme, true);
        askBtn.addActionListener(e -> {
            String p = fPrompt.getText().trim();
            if (p.isEmpty()) return;
            askBtn.setEnabled(false);
            aiOutput.setText("Contacting Android LAN AI...");
            new SwingWorker<Map<String, Object>, Void>() {
                @Override protected Map<String, Object> doInBackground() throws Exception {
                    return lanClient.askAndroidAi(state.androidLanUrl, p);
                }
                @Override protected void done() {
                    askBtn.setEnabled(true);
                    try {
                        Map<String, Object> res = get();
                        aiOutput.setText(MiniJson.str(res, "displayText", MiniJson.stringify(res, true)));
                    } catch (Exception ex) {
                        aiOutput.setText("Error: " + ex.getMessage());
                    }
                }
            }.execute();
        });
        aiInputRow.add(fPrompt, BorderLayout.CENTER);
        aiInputRow.add(askBtn, BorderLayout.EAST);
        aiCard.add(aiInputRow, BorderLayout.CENTER);
        aiCard.add(new JScrollPane(aiOutput), BorderLayout.SOUTH);
        stack.add(aiCard);
        stack.add(Box.createVerticalStrut(12));

        // Appearance, Language & GitHub Updates Card
        GlassCard prefCard = new GlassCard(theme, new GridLayout(0, 2, 12, 10), 16, 20);
        JComboBox<String> langBox = new JComboBox<>();
        Lang[] langs = Lang.values();
        int lSel = 0;
        for (int i = 0; i < langs.length; i++) {
            langBox.addItem(langs[i].nativeLabel + " (" + langs[i].code + ")");
            if (langs[i].code.equalsIgnoreCase(state.languageCode)) lSel = i;
        }
        langBox.setSelectedIndex(lSel);
        langBox.addActionListener(e -> {
            int idx = langBox.getSelectedIndex();
            if (idx >= 0 && idx < langs.length) {
                state.languageCode = langs[idx].code;
                commitAndPersist(null);
                rebuildUi();
            }
        });

        JComboBox<String> themeBox = new JComboBox<>();
        ThemeId[] themes = ThemeId.values();
        int tSel = 0;
        for (int i = 0; i < themes.length; i++) {
            themeBox.addItem(themes[i].label);
            if (themes[i].id.equalsIgnoreCase(state.themeId)) tSel = i;
        }
        themeBox.setSelectedIndex(tSel);
        themeBox.addActionListener(e -> {
            int idx = themeBox.getSelectedIndex();
            if (idx >= 0 && idx < themes.length) {
                state.themeId = themes[idx].id;
                commitAndPersist(null);
                rebuildUi();
            }
        });

        JCheckBox darkBox = new JCheckBox(i18n.labelDarkMode(), state.darkMode);
        darkBox.setOpaque(false);
        darkBox.setForeground(theme.textPrimary);
        darkBox.setFont(LiquidGlassTheme.uiFont(Font.BOLD, 13));
        darkBox.addActionListener(e -> {
            state.darkMode = darkBox.isSelected();
            commitAndPersist(null);
            rebuildUi();
        });

        GradientButton updateBtn = new GradientButton(i18n.btnCheckUpdates(), theme, true);
        updateBtn.addActionListener(e -> performGitHubUpdateCheck());

        prefCard.add(label(i18n.labelLanguage(), Font.BOLD, 13, theme.textPrimary));
        prefCard.add(langBox);
        prefCard.add(label(i18n.labelTheme(), Font.BOLD, 13, theme.textPrimary));
        prefCard.add(themeBox);
        prefCard.add(label(i18n.labelDarkMode(), Font.BOLD, 13, theme.textPrimary));
        prefCard.add(darkBox);
        prefCard.add(label(i18n.labelUpdateSection(), Font.BOLD, 13, theme.textPrimary));
        prefCard.add(updateBtn);
        stack.add(prefCard);
        return stack;
    }

    // --- Asynchronous LAN / GitHub / File Dialog Actions ---

    private void performPullFromAndroid() {
        statusLabel.setText("Pulling from " + state.androidLanUrl + " ...");
        new SwingWorker<DesktopSnapshot, Void>() {
            @Override protected DesktopSnapshot doInBackground() throws Exception {
                return lanClient.fetchDesktopSnapshot(state.androidLanUrl);
            }
            @Override protected void done() {
                try {
                    DesktopSnapshot snap = get();
                    if (!snap.bundles.isEmpty()) {
                        snapshotForUndo();
                        state.trips.clear();
                        state.trips.addAll(snap.bundles);
                        if (!snap.members.isEmpty()) {
                            state.members.clear();
                            state.members.addAll(snap.members);
                        }
                        if (snap.activeTravelId > 0) state.activeTripId = snap.activeTravelId;
                        commitAndPersist("Synced " + snap.bundles.size() + " trip(s) from Android v" + snap.versionName);
                        rebuildUi();
                    } else {
                        statusLabel.setText("Connected to Android, but no trips returned.");
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, "LAN Pull Failed:\n" + ex.getMessage(),
                            i18n.btnPullAndroid(), JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void performPushToAndroid() {
        statusLabel.setText("Pushing trips to " + state.androidLanUrl + " ...");
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                return lanClient.pushShareCodeToAndroid(state.androidLanUrl, state.trips);
            }
            @Override protected void done() {
                try {
                    String msg = get();
                    statusLabel.setText("Android Push OK: " + msg);
                    JOptionPane.showMessageDialog(frame, msg, i18n.btnPushAndroid(), JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, "LAN Push Failed:\n" + ex.getMessage(),
                            i18n.btnPushAndroid(), JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void performGitHubUpdateCheck() {
        statusLabel.setText("Checking GitHub Releases...");
        new SwingWorker<GitHubReleaseInfo, Void>() {
            @Override protected GitHubReleaseInfo doInBackground() throws Exception {
                return lanClient.fetchLatestGitHubRelease();
            }
            @Override protected void done() {
                try {
                    GitHubReleaseInfo info = get();
                    int cmp = TripEngine.compareSemVer(info.versionName, DesktopModels.APP_VERSION);
                    String msg = "Installed: v" + DesktopModels.APP_VERSION
                            + "\nLatest Release: " + info.tagName
                            + (info.winInstallerName.isEmpty() ? "" : "\nWindows Installer: " + info.winInstallerName)
                            + (info.androidApkName.isEmpty() ? "" : "\nAndroid APK: " + info.androidApkName)
                            + (cmp > 0 ? "\n\nA newer version is available!" : "\n\nYou are up to date.");
                    int choice = JOptionPane.showConfirmDialog(frame, msg + "\nOpen GitHub Release page?",
                            i18n.labelUpdateSection(), JOptionPane.YES_NO_OPTION);
                    if (choice == JOptionPane.YES_OPTION && !info.htmlUrl.isEmpty()
                            && Desktop.isDesktopSupported()) {
                        Desktop.getDesktop().browse(java.net.URI.create(info.htmlUrl));
                    }
                    statusLabel.setText("GitHub latest: " + info.tagName);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, "Update check failed:\n" + ex.getMessage(),
                            i18n.labelUpdateSection(), JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void showNewTripDialog() {
        String title = JOptionPane.showInputDialog(frame, i18n.btnNewTrip() + " Title:");
        if (title == null || title.isBlank()) return;
        snapshotForUndo();
        TripBundle nb = new TripBundle();
        int maxId = 0;
        for (TripBundle tb : state.trips) maxId = Math.max(maxId, tb.plan.id);
        nb.plan.id = maxId + 1;
        nb.plan.title = title.trim();
        nb.plan.destinations = "";
        nb.plan.days = i18n.starterDays();
        nb.plan.startDateString = "2026-09-01";
        nb.budget.travelId = nb.plan.id;
        state.trips.add(nb);
        state.activeTripId = nb.plan.id;
        commitAndPersist("Created trip #" + nb.plan.id);
        rebuildUi();
    }

    private void showShareCodeDialog(TripBundle b) {
        String code = TripEngine.encodeToShareString(b);
        JTextArea area = new JTextArea(code, 7, 52);
        area.setLineWrap(true);
        area.setEditable(false);
        JOptionPane.showMessageDialog(frame, new JScrollPane(area), i18n.btnExportShareCode(), JOptionPane.PLAIN_MESSAGE);
    }

    private void showImportShareCodeDialog() {
        JTextArea area = new JTextArea(6, 52);
        area.setLineWrap(true);
        int res = JOptionPane.showConfirmDialog(frame, new JScrollPane(area),
                i18n.btnImportShareCode() + " (SHIORI3: / SHIORI_MULTI3:)", JOptionPane.OK_CANCEL_OPTION);
        if (res != JOptionPane.OK_OPTION) return;
        try {
            List<TripBundle> imported = TripEngine.decodeAnyFromShareString(area.getText());
            snapshotForUndo();
            int nextId = 1;
            for (TripBundle tb : state.trips) nextId = Math.max(nextId, tb.plan.id + 1);
            for (TripBundle nb : imported) {
                nb.plan.id = nextId++;
                nb.budget.travelId = nb.plan.id;
                state.trips.add(nb);
                state.activeTripId = nb.plan.id;
            }
            commitAndPersist("Imported " + imported.size() + " trip(s)");
            rebuildUi();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, ex.getMessage(), "Import Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportBundleToJsonFile(TripBundle b) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("family_shiori_" + b.plan.id + ".json"));
        if (chooser.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
            try {
                String json = MiniJson.stringify(TripEngine.bundleToPortableMap(b), true);
                Files.writeString(chooser.getSelectedFile().toPath(), json, StandardCharsets.UTF_8);
                commitAndPersist("Exported JSON: " + chooser.getSelectedFile().getName());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void importBundleFromJsonFile() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            try {
                String raw = Files.readString(chooser.getSelectedFile().toPath(), StandardCharsets.UTF_8);
                List<TripBundle> imported = TripEngine.decodeAnyFromShareString(raw);
                snapshotForUndo();
                int nextId = 1;
                for (TripBundle tb : state.trips) nextId = Math.max(nextId, tb.plan.id + 1);
                for (TripBundle nb : imported) {
                    nb.plan.id = nextId++;
                    nb.budget.travelId = nb.plan.id;
                    state.trips.add(nb);
                    state.activeTripId = nb.plan.id;
                }
                commitAndPersist("Imported JSON: " + imported.size() + " trip(s)");
                rebuildUi();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, ex.getMessage(), "Import Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // --- UI Helpers ---

    private JLabel label(String text, int style, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(LiquidGlassTheme.uiFont(style, size));
        l.setForeground(color);
        return l;
    }

    private JTextField textField(String initial) {
        JTextField tf = new JTextField(initial);
        tf.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        tf.setForeground(theme.textPrimary);
        tf.setBackground(theme.inputBg);
        tf.setCaretColor(theme.textPrimary);
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(theme.glassBorder, 1, true),
                new EmptyBorder(6, 8, 6, 8)));
        return tf;
    }

    private void addFieldPair(JPanel grid, String title, JTextField tf) {
        JPanel cell = new JPanel(new BorderLayout(4, 3));
        cell.setOpaque(false);
        cell.add(label(title, Font.BOLD, 12, theme.textSecondary), BorderLayout.NORTH);
        cell.add(tf, BorderLayout.CENTER);
        grid.add(cell);
    }

    private JPanel labeledBox(String title, JTextField tf) {
        JPanel p = new JPanel(new BorderLayout(3, 3));
        p.setOpaque(false);
        p.add(label(title, Font.BOLD, 11, theme.textSecondary), BorderLayout.NORTH);
        p.add(tf, BorderLayout.CENTER);
        return p;
    }

    private JTable styledTable(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        t.setRowHeight(28);
        t.getTableHeader().setFont(LiquidGlassTheme.uiFont(Font.BOLD, 12));
        return t;
    }

    private static int nextId(java.util.stream.IntStream ids) {
        return ids.max().orElse(0) + 1;
    }

    private static long parseLongSafe(String raw) {
        if (raw == null) return 0L;
        String clean = raw.replaceAll("[^0-9]", "");
        if (clean.isEmpty()) return 0L;
        try { return Long.parseLong(clean); } catch (NumberFormatException ignored) { return 0L; }
    }

    private static final class JRowPanel extends JPanel {
        JRowPanel() {
            super(new BorderLayout(8, 4));
            setOpaque(false);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        }
    }
}
