package com.example.desktop;

import com.example.desktop.DesktopI18n.Lang;
import com.example.desktop.DesktopModels.AppState;
import com.example.desktop.DesktopModels.Member;
import com.example.desktop.DesktopModels.TripBundle;
import com.example.desktop.GlassComponents.*;
import com.example.desktop.LiquidGlassTheme.ThemeId;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.List;

/**
 * Pure Custom Liquid Glass Windows Installer & Uninstaller.
 * Shares the exact same UI Kit (LiquidGlassTheme, GlassComponents, DesktopI18n) as FamilyTravelDesktopApp
 * and supports Pre-Install Initial Configuration written directly into %APPDATA%.
 */
public final class ModernSetupApp {

    public interface InstallProgressListener {
        void onProgress(int percent, String currentRelativePath);
    }

    public static void main(String[] args) {
        boolean smokeTest = false;
        boolean uninstallMode = false;
        Path sourceDir = null;
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if ("--smoke-test".equalsIgnoreCase(a)) {
                smokeTest = true;
            } else if ("--uninstall".equalsIgnoreCase(a)) {
                uninstallMode = true;
            } else if ("--source-dir".equalsIgnoreCase(a) && i + 1 < args.length) {
                sourceDir = Path.of(args[++i]);
            }
        }
        if (smokeTest) {
            runSmokeTest();
            return;
        }

        final boolean isUninstall = uninstallMode;
        final Path resolvedSource = sourceDir != null ? sourceDir : detectOwnAppImageDir();
        System.setProperty("sun.java2d.dpiaware", "true");
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
            new ModernSetupApp(isUninstall, resolvedSource).showWindow();
        });
    }

    public static void runSmokeTest() {
        for (Lang l : DesktopI18n.explicitLanguages()) {
            DesktopI18n i18n = new DesktopI18n(l);
            if (i18n.setupHeroHeading().isBlank()
                    || i18n.setupStepInitialConfig().isBlank()
                    || i18n.setupInitialHeading().isBlank()
                    || i18n.setupBtnInstallNow().isBlank()
                    || i18n.setupDoneHeading().isBlank()) {
                throw new IllegalStateException("Missing installer i18n for " + l);
            }
        }
        System.out.println("MODERN_SETUP_SMOKE_OK v" + DesktopModels.APP_VERSION);
    }

    private static Path detectOwnAppImageDir() {
        try {
            Path codePath = Path.of(ModernSetupApp.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path cur = Files.isRegularFile(codePath) ? codePath.getParent() : codePath;
            if (cur != null && cur.getFileName() != null && "app".equalsIgnoreCase(cur.getFileName().toString())) {
                return cur.getParent();
            }
            return cur != null ? cur : Path.of(".");
        } catch (Exception ignored) {
            return Path.of(".");
        }
    }

    public static Path defaultInstallDir() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Path.of(localAppData, "Programs", "FamilyTravelPlanner");
        }
        return Path.of(System.getProperty("user.home", "."), "FamilyTravelPlanner");
    }

    /**
     * Persists pre-install preferences (language, theme, glass mode, owner name, Android LAN URL, starter trip)
     * before the desktop app is launched. Preserves existing trips on upgrade installs.
     */
    public static AppState writePreInstallConfig(
            Path storagePath,
            Lang lang,
            String themeId,
            boolean darkMode,
            String ownerName,
            String androidLanUrl,
            boolean includeStarterTrip
    ) throws IOException {
        Lang selectedLang = lang != null ? lang : Lang.SYSTEM;
        Lang effectiveLang = Lang.resolveEffective(selectedLang);

        AppState state = null;
        boolean freshState = false;
        if (Files.exists(storagePath)) {
            try {
                String raw = Files.readString(storagePath, StandardCharsets.UTF_8);
                state = TripEngine.appStateFromJson(raw);
            } catch (Exception ignored) {
                state = null;
            }
        }
        if (state == null) {
            state = TripEngine.createDefaultAppState(effectiveLang);
            freshState = true;
            if (!includeStarterTrip) {
                state.trips.clear();
                state.activeTripId = 0;
            }
        }

        state.languageCode = selectedLang.code;
        state.themeId = ThemeId.fromId(themeId).id;
        state.darkMode = darkMode;
        if (androidLanUrl != null && !androidLanUrl.trim().isEmpty()) {
            state.androidLanUrl = androidLanUrl.trim();
        }

        String cleanOwner = ownerName == null ? "" : ownerName.trim();
        if (!cleanOwner.isEmpty()) {
            if (state.members.isEmpty()) {
                Member m = new Member();
                m.code = "m1";
                m.name = cleanOwner;
                m.role = cleanOwner;
                m.colorHex = ThemeId.fromId(state.themeId).primaryHex;
                state.members.add(m);
            } else {
                String previousLead = state.members.get(0).name;
                state.members.get(0).name = cleanOwner;
                if (freshState && !state.trips.isEmpty()) {
                    for (TripBundle tb : state.trips) {
                        tb.expenses.forEach(exp -> {
                            if (Objects.equals(exp.paidByMember, previousLead)) {
                                exp.paidByMember = cleanOwner;
                            }
                        });
                    }
                }
            }
        }

        TripEngine.saveAppState(storagePath, state);
        return state;
    }

    public static long performDirectoryInstall(Path sourceDir, Path targetDir, InstallProgressListener listener) throws IOException {
        if (!Files.isDirectory(sourceDir)) {
            throw new IOException("Source directory does not exist: " + sourceDir);
        }
        List<Path> files = new ArrayList<>();
        final long[] totalBytes = {0L};
        Files.walkFileTree(sourceDir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                files.add(file);
                totalBytes[0] += Math.max(1L, attrs.size());
                return FileVisitResult.CONTINUE;
            }
        });

        Files.createDirectories(targetDir);
        long copiedBytes = 0L;
        int totalCount = Math.max(1, files.size());
        for (int i = 0; i < files.size(); i++) {
            Path src = files.get(i);
            Path rel = sourceDir.relativize(src);
            Path dst = targetDir.resolve(rel);
            if (dst.getParent() != null) Files.createDirectories(dst.getParent());
            Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            copiedBytes += Math.max(1L, Files.size(src));
            int pct = totalBytes[0] > 0
                    ? (int) Math.min(100L, Math.round((copiedBytes * 100.0) / totalBytes[0]))
                    : (int) Math.min(100L, Math.round(((i + 1) * 100.0) / totalCount));
            if (listener != null) listener.onProgress(pct, rel.toString());
        }
        return copiedBytes;
    }

    // --- Instance State ---
    private final boolean uninstallMode;
    private final Path sourceDir;

    private String langCode = "system";
    private String themeId = "OCEAN_TWILIGHT";
    private boolean darkMode = false;
    private String ownerName = "";
    private String androidLanUrl = "http://192.168.1.100:8080";
    private boolean includeStarterTrip = true;

    private DesktopI18n i18n;
    private LiquidGlassTheme theme;
    private JFrame frame;

    private int step = 0; // 0=Welcome, 1=InitialSetup, 2=Location & Options, 3=Installing, 4=Complete
    private Path installTarget = defaultInstallDir();
    private boolean createDesktopShortcut = true;
    private boolean createStartMenuShortcut = true;
    private boolean registerWindowsApps = true;
    private boolean launchAfterFinish = true;

    private ScoreRingWidget progressRing;
    private LiquidProgressBar progressBar;
    private JLabel progressFileLabel;
    private String lastError;

    private ModernSetupApp(boolean uninstallMode, Path sourceDir) {
        this.uninstallMode = uninstallMode;
        this.sourceDir = sourceDir;
        preloadExistingPrefs();
        refreshStyle();
        if (ownerName.isBlank()) {
            ownerName = i18n.starterMember1();
        }
    }

    private void preloadExistingPrefs() {
        try {
            Path existing = MiniJson.defaultStoragePath();
            if (Files.exists(existing)) {
                AppState s = TripEngine.appStateFromJson(Files.readString(existing, StandardCharsets.UTF_8));
                if (s != null) {
                    if (s.languageCode != null && !s.languageCode.isBlank()) langCode = s.languageCode;
                    if (s.themeId != null && !s.themeId.isBlank()) themeId = s.themeId;
                    darkMode = s.darkMode;
                    if (s.androidLanUrl != null && !s.androidLanUrl.isBlank()) androidLanUrl = s.androidLanUrl;
                    if (!s.members.isEmpty() && s.members.get(0).name != null) ownerName = s.members.get(0).name;
                }
            }
        } catch (Exception ignored) {}
    }

    private void refreshStyle() {
        this.i18n = new DesktopI18n(Lang.fromCode(langCode));
        this.theme = LiquidGlassTheme.create(themeId, darkMode);
    }

    private void showWindow() {
        frame = new JFrame(uninstallMode ? i18n.setupUninstallTitle() : i18n.setupTitle());
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setUndecorated(true);
        frame.setSize(820, 600);
        frame.setLocationRelativeTo(null);
        rebuildUi();
        frame.setVisible(true);
    }

    private void rebuildUi() {
        refreshStyle();
        frame.setTitle(uninstallMode ? i18n.setupUninstallTitle() : i18n.setupTitle());

        AuroraCanvas canvas = new AuroraCanvas(theme, new BorderLayout(12, 12));
        canvas.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(theme.glassBorder, 1),
                new EmptyBorder(14, 18, 16, 18)));

        canvas.add(buildTopChrome(), BorderLayout.NORTH);
        canvas.add(uninstallMode ? buildUninstallCard() : buildStepCard(), BorderLayout.CENTER);
        canvas.add(buildBottomBar(), BorderLayout.SOUTH);

        frame.setContentPane(canvas);
        frame.revalidate();
        frame.repaint();
    }

    private JComponent buildTopChrome() {
        GlassCard bar = new GlassCard(theme, new BorderLayout(10, 6), 10, 18);

        final Point[] dragOffset = {null};
        bar.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                dragOffset[0] = e.getPoint();
            }
        });
        bar.addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseDragged(MouseEvent e) {
                if (dragOffset[0] != null) {
                    Point loc = frame.getLocation();
                    frame.setLocation(loc.x + e.getX() - dragOffset[0].x, loc.y + e.getY() - dragOffset[0].y);
                }
            }
        });

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        left.setOpaque(false);
        JLabel title = label(uninstallMode ? i18n.setupUninstallTitle() : i18n.setupTitle(), Font.BOLD, 15, theme.textPrimary);
        JLabel ver = label("v" + DesktopModels.APP_VERSION, Font.BOLD, 11, theme.primary);
        left.add(title);
        left.add(ver);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        right.setOpaque(false);

        if (step != 3) {
            GlassComboBox<String> langBox = new GlassComboBox<>(theme);
            Lang[] langs = Lang.values();
            int sel = 0;
            for (int i = 0; i < langs.length; i++) {
                langBox.addItem(langs[i].nativeLabel);
                if (langs[i].code.equalsIgnoreCase(langCode)) sel = i;
            }
            langBox.setSelectedIndex(sel);
            langBox.addActionListener(e -> {
                int idx = langBox.getSelectedIndex();
                if (idx >= 0 && idx < langs.length) {
                    langCode = langs[idx].code;
                    SwingUtilities.invokeLater(this::rebuildUi);
                }
            });
            right.add(langBox);

            GlassComboBox<String> themeBox = new GlassComboBox<>(theme);
            ThemeId[] tids = ThemeId.values();
            int tSel = 0;
            for (int i = 0; i < tids.length; i++) {
                themeBox.addItem(tids[i].label);
                if (tids[i].id.equalsIgnoreCase(themeId)) tSel = i;
            }
            themeBox.setSelectedIndex(tSel);
            themeBox.addActionListener(e -> {
                int idx = themeBox.getSelectedIndex();
                if (idx >= 0 && idx < tids.length) {
                    themeId = tids[idx].id;
                    SwingUtilities.invokeLater(this::rebuildUi);
                }
            });
            right.add(themeBox);

            GradientButton modeBtn = new GradientButton(
                    darkMode ? i18n.setupGlassModeLight() : i18n.setupGlassModeDark(), theme, false);
            modeBtn.setBorder(new EmptyBorder(5, 10, 5, 10));
            modeBtn.addActionListener(e -> {
                darkMode = !darkMode;
                rebuildUi();
            });
            right.add(modeBtn);
        }

        GradientButton minBtn = new GradientButton("_", theme, false);
        minBtn.setBorder(new EmptyBorder(5, 10, 5, 10));
        minBtn.addActionListener(e -> frame.setState(Frame.ICONIFIED));

        GradientButton closeBtn = new GradientButton("X", theme, false);
        closeBtn.setBorder(new EmptyBorder(5, 10, 5, 10));
        closeBtn.setEnabled(step != 3);
        closeBtn.addActionListener(e -> System.exit(0));

        right.add(minBtn);
        right.add(closeBtn);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JComponent buildStepCard() {
        JPanel outer = new JPanel(new BorderLayout(0, 10));
        outer.setOpaque(false);

        if (!uninstallMode) {
            outer.add(buildStepperPills(), BorderLayout.NORTH);
        }

        JComponent main = switch (step) {
            case 0 -> buildWelcomeStep();
            case 1 -> buildInitialSetupStep();
            case 2 -> buildOptionsStep();
            case 3 -> buildInstallingStep();
            default -> buildDoneStep();
        };
        outer.add(main, BorderLayout.CENTER);
        return outer;
    }

    private JComponent buildStepperPills() {
        JPanel row = new JPanel(new GridLayout(1, 5, 6, 0));
        row.setOpaque(false);
        String[] labels = {
                "1. " + i18n.setupStepWelcome(),
                "2. " + i18n.setupStepInitialConfig(),
                "3. " + i18n.setupStepOptions(),
                "4. " + i18n.setupStepInstalling(),
                "5. " + i18n.setupStepDone()
        };
        for (int i = 0; i < 5; i++) {
            GlassCard pill = new GlassCard(theme, new FlowLayout(FlowLayout.CENTER, 4, 2), 6, 14);
            Color c = (i == step) ? theme.primary : (i < step ? theme.success : theme.textSecondary);
            pill.add(label(labels[i], i <= step ? Font.BOLD : Font.PLAIN, 11, c));
            row.add(pill);
        }
        return row;
    }

    private JComponent buildWelcomeStep() {
        GlassCard card = new GlassCard(theme, new BorderLayout(14, 14), 20, 22);

        JPanel hero = new JPanel();
        hero.setOpaque(false);
        hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));
        JLabel appTitle = label(i18n.appTitle(), Font.BOLD, 24, theme.primary);
        JLabel heading = label(i18n.setupHeroHeading(), Font.BOLD, 18, theme.textPrimary);
        JTextArea desc = new JTextArea(i18n.setupHeroDesc());
        desc.setEditable(false);
        desc.setLineWrap(true);
        desc.setWrapStyleWord(true);
        desc.setOpaque(false);
        desc.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        desc.setForeground(theme.textSecondary);
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);

        hero.add(appTitle);
        hero.add(Box.createVerticalStrut(6));
        hero.add(heading);
        hero.add(Box.createVerticalStrut(10));
        hero.add(desc);
        card.add(hero, BorderLayout.NORTH);

        JPanel highlights = new JPanel(new GridLayout(1, 3, 10, 10));
        highlights.setOpaque(false);
        highlights.add(featureTile("Pure Liquid Glass UI", "7 Curated Themes + Light/Dark Glass UI Kit"));
        highlights.add(featureTile("9 Languages + Auto", "Pre-Install Config, Calendar & Booklet i18n"));
        highlights.add(featureTile("Android LAN Sync", "Live /api/desktop-snapshot & SHIORI3 Bridge"));
        card.add(highlights, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildInitialSetupStep() {
        GlassCard card = new GlassCard(theme, new BorderLayout(12, 12), 18, 22);
        card.add(label(i18n.setupInitialHeading(), Font.BOLD, 16, theme.textPrimary), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridLayout(0, 2, 14, 12));
        form.setOpaque(false);

        // Display Language
        GlassComboBox<String> langBox = new GlassComboBox<>(theme);
        Lang[] langs = Lang.values();
        int lSel = 0;
        for (int i = 0; i < langs.length; i++) {
            langBox.addItem(langs[i].nativeLabel + " (" + langs[i].code + ")");
            if (langs[i].code.equalsIgnoreCase(langCode)) lSel = i;
        }
        langBox.setSelectedIndex(lSel);
        langBox.addActionListener(e -> {
            int idx = langBox.getSelectedIndex();
            if (idx >= 0 && idx < langs.length) {
                langCode = langs[idx].code;
                SwingUtilities.invokeLater(this::rebuildUi);
            }
        });
        form.add(fieldBlock(i18n.labelLanguage(), langBox));

        // Color Theme
        GlassComboBox<String> themeBox = new GlassComboBox<>(theme);
        ThemeId[] tids = ThemeId.values();
        int tSel = 0;
        for (int i = 0; i < tids.length; i++) {
            themeBox.addItem(tids[i].label);
            if (tids[i].id.equalsIgnoreCase(themeId)) tSel = i;
        }
        themeBox.setSelectedIndex(tSel);
        themeBox.addActionListener(e -> {
            int idx = themeBox.getSelectedIndex();
            if (idx >= 0 && idx < tids.length) {
                themeId = tids[idx].id;
                SwingUtilities.invokeLater(this::rebuildUi);
            }
        });
        form.add(fieldBlock(i18n.labelTheme(), themeBox));

        // Owner Name
        GlassTextField fOwner = new GlassTextField(ownerName, theme);
        attachDocSync(fOwner, val -> ownerName = val);
        form.add(fieldBlock(i18n.setupOwnerLabel(), fOwner));

        // Android LAN Server URL
        GlassTextField fLan = new GlassTextField(androidLanUrl, theme);
        attachDocSync(fLan, val -> androidLanUrl = val);
        form.add(fieldBlock(i18n.setupLanUrlLabel(), fLan));

        // Light vs Dark Segmented Pill
        JPanel modeRow = new JPanel(new GridLayout(1, 2, 8, 0));
        modeRow.setOpaque(false);
        GradientButton lightBtn = new GradientButton(i18n.setupGlassModeLight(), theme, !darkMode);
        lightBtn.addActionListener(e -> {
            if (darkMode) {
                darkMode = false;
                rebuildUi();
            }
        });
        GradientButton darkBtn = new GradientButton(i18n.setupGlassModeDark(), theme, darkMode);
        darkBtn.addActionListener(e -> {
            if (!darkMode) {
                darkMode = true;
                rebuildUi();
            }
        });
        modeRow.add(lightBtn);
        modeRow.add(darkBtn);
        form.add(fieldBlock(i18n.labelDarkMode(), modeRow));

        // Starter Trip Toggle
        GlassCheckBox cbStarter = new GlassCheckBox(i18n.setupStarterTripOpt(), includeStarterTrip, theme);
        cbStarter.addActionListener(e -> includeStarterTrip = cbStarter.isSelected());
        form.add(fieldBlock(i18n.btnNewTrip(), cbStarter));

        card.add(form, BorderLayout.CENTER);

        GlassCard previewCard = new GlassCard(theme, new BorderLayout(10, 4), 10, 14);
        previewCard.add(label(i18n.setupPreviewBadge(), Font.BOLD, 12, theme.primary), BorderLayout.NORTH);
        previewCard.add(label(
                ThemeId.fromId(themeId).label + "  |  " + Lang.fromCode(langCode).nativeLabel
                        + "  |  " + (ownerName.isBlank() ? i18n.starterMember1() : ownerName)
                        + "  |  " + androidLanUrl,
                Font.PLAIN, 12, theme.textSecondary), BorderLayout.CENTER);
        card.add(previewCard, BorderLayout.SOUTH);
        return card;
    }

    private JComponent fieldBlock(String title, JComponent input) {
        JPanel p = new JPanel(new BorderLayout(4, 6));
        p.setOpaque(false);
        p.add(label(title, Font.BOLD, 12, theme.textSecondary), BorderLayout.NORTH);
        p.add(input, BorderLayout.CENTER);
        return p;
    }

    private static void attachDocSync(JTextField field, java.util.function.Consumer<String> consumer) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { consumer.accept(field.getText()); }
            @Override public void removeUpdate(DocumentEvent e) { consumer.accept(field.getText()); }
            @Override public void changedUpdate(DocumentEvent e) { consumer.accept(field.getText()); }
        });
    }

    private JComponent featureTile(String title, String sub) {
        GlassCard tile = new GlassCard(theme, new BorderLayout(4, 6), 12, 16);
        tile.add(label(title, Font.BOLD, 13, theme.primary), BorderLayout.NORTH);
        JTextArea body = new JTextArea(sub);
        body.setEditable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setOpaque(false);
        body.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 12));
        body.setForeground(theme.textSecondary);
        tile.add(body, BorderLayout.CENTER);
        return tile;
    }

    private JComponent buildOptionsStep() {
        GlassCard card = new GlassCard(theme, new BorderLayout(12, 12), 18, 22);

        JPanel dirPanel = new JPanel(new BorderLayout(8, 6));
        dirPanel.setOpaque(false);
        dirPanel.add(label(i18n.setupStepOptions(), Font.BOLD, 14, theme.textPrimary), BorderLayout.NORTH);

        GlassTextField fPath = new GlassTextField(installTarget.toString(), theme);
        GradientButton browseBtn = new GradientButton(i18n.setupBtnBrowse(), theme, false);
        browseBtn.addActionListener(e -> {
            try {
                Path seed = installTarget;
                while (seed != null && !Files.isDirectory(seed)) {
                    seed = seed.getParent();
                }
                JFileChooser jc = seed != null ? new JFileChooser(seed.toFile()) : new JFileChooser();
                jc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
                if (jc.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                    installTarget = jc.getSelectedFile().toPath().resolve("FamilyTravelPlanner");
                    fPath.setText(installTarget.toString());
                }
            } catch (Exception ignored) {}
        });
        attachDocSync(fPath, txt -> {
            String trimmed = txt.trim();
            if (!trimmed.isEmpty()) {
                try {
                    installTarget = Path.of(trimmed);
                } catch (java.nio.file.InvalidPathException ignored) {}
            }
        });

        dirPanel.add(fPath, BorderLayout.CENTER);
        dirPanel.add(browseBtn, BorderLayout.EAST);

        JPanel opts = new JPanel(new GridLayout(4, 1, 6, 8));
        opts.setOpaque(false);
        GlassCheckBox cbDesk = new GlassCheckBox(i18n.setupOptDesktopIcon(), createDesktopShortcut, theme);
        cbDesk.addActionListener(e -> createDesktopShortcut = cbDesk.isSelected());

        GlassCheckBox cbStart = new GlassCheckBox(i18n.setupOptStartMenu(), createStartMenuShortcut, theme);
        cbStart.addActionListener(e -> createStartMenuShortcut = cbStart.isSelected());

        GlassCheckBox cbReg = new GlassCheckBox(i18n.setupOptRegistryUninstall(), registerWindowsApps, theme);
        cbReg.addActionListener(e -> registerWindowsApps = cbReg.isSelected());

        GlassCheckBox cbLaunch = new GlassCheckBox(i18n.setupOptLaunchAfter(), launchAfterFinish, theme);
        cbLaunch.addActionListener(e -> launchAfterFinish = cbLaunch.isSelected());

        opts.add(cbDesk);
        opts.add(cbStart);
        opts.add(cbReg);
        opts.add(cbLaunch);

        card.add(dirPanel, BorderLayout.NORTH);
        card.add(opts, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildInstallingStep() {
        GlassCard card = new GlassCard(theme, new BorderLayout(14, 14), 24, 22);
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        progressRing = new ScoreRingWidget(theme);
        progressRing.update(0, "0%", theme);
        progressRing.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel title = label(i18n.setupStepInstalling(), Font.BOLD, 18, theme.textPrimary);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        progressBar = new LiquidProgressBar(theme);
        progressBar.setProgress(0, theme);

        progressFileLabel = label(installTarget.toString(), Font.PLAIN, 12, theme.textSecondary);
        progressFileLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        center.add(Box.createVerticalGlue());
        center.add(progressRing);
        center.add(Box.createVerticalStrut(12));
        center.add(title);
        center.add(Box.createVerticalStrut(12));
        center.add(progressBar);
        center.add(Box.createVerticalStrut(8));
        center.add(progressFileLabel);
        center.add(Box.createVerticalGlue());

        card.add(center, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildDoneStep() {
        GlassCard card = new GlassCard(theme, new BorderLayout(14, 14), 24, 22);
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        ScoreRingWidget ring = new ScoreRingWidget(theme);
        ring.update(lastError == null ? 100 : 0, lastError == null ? "OK" : "!", theme);
        ring.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel heading = label(
                lastError == null ? i18n.setupDoneHeading() : ("Error: " + lastError),
                Font.BOLD, 19, lastError == null ? theme.success : theme.danger);
        heading.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel pathLbl = label(installTarget.toString(), Font.PLAIN, 13, theme.textSecondary);
        pathLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel prefsLbl = label(
                MiniJson.defaultStoragePath().toString() + " (" + Lang.fromCode(langCode).nativeLabel
                        + " / " + ThemeId.fromId(themeId).label + ")",
                Font.PLAIN, 12, theme.primary);
        prefsLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        center.add(Box.createVerticalGlue());
        center.add(ring);
        center.add(Box.createVerticalStrut(12));
        center.add(heading);
        center.add(Box.createVerticalStrut(8));
        center.add(pathLbl);
        center.add(Box.createVerticalStrut(4));
        center.add(prefsLbl);
        center.add(Box.createVerticalGlue());

        card.add(center, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildUninstallCard() {
        GlassCard card = new GlassCard(theme, new BorderLayout(14, 14), 22, 22);
        JLabel head = label(i18n.setupUninstallTitle(), Font.BOLD, 20, theme.textPrimary);
        JTextArea body = new JTextArea(i18n.setupUninstallPrompt() + "\n\n" + sourceDir.toAbsolutePath());
        body.setEditable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setOpaque(false);
        body.setFont(LiquidGlassTheme.uiFont(Font.PLAIN, 13));
        body.setForeground(theme.textSecondary);

        card.add(head, BorderLayout.NORTH);
        card.add(GlassComponents.glassScroll(body, theme), BorderLayout.CENTER);
        return card;
    }

    private JComponent buildBottomBar() {
        GlassCard bottom = new GlassCard(theme, new BorderLayout(10, 4), 10, 18);
        bottom.add(label(i18n.desktopEditionBadge(), Font.PLAIN, 12, theme.textSecondary), BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);

        if (uninstallMode) {
            GradientButton cancelBtn = new GradientButton(i18n.setupBtnClose(), theme, false);
            cancelBtn.addActionListener(e -> System.exit(0));
            GradientButton unBtn = new GradientButton(i18n.setupUninstallTitle(), theme, true);
            unBtn.addActionListener(e -> runUninstallAndExit());
            right.add(cancelBtn);
            right.add(unBtn);
        } else if (step == 0) {
            GradientButton nextBtn = new GradientButton(i18n.setupBtnNext(), theme, true);
            nextBtn.addActionListener(e -> { step = 1; rebuildUi(); });
            right.add(nextBtn);
        } else if (step == 1) {
            GradientButton backBtn = new GradientButton(i18n.setupBtnBack(), theme, false);
            backBtn.addActionListener(e -> { step = 0; rebuildUi(); });
            GradientButton nextBtn = new GradientButton(i18n.setupBtnNext(), theme, true);
            nextBtn.addActionListener(e -> { step = 2; rebuildUi(); });
            right.add(backBtn);
            right.add(nextBtn);
        } else if (step == 2) {
            GradientButton backBtn = new GradientButton(i18n.setupBtnBack(), theme, false);
            backBtn.addActionListener(e -> { step = 1; rebuildUi(); });
            GradientButton installBtn = new GradientButton(i18n.setupBtnInstallNow(), theme, true);
            installBtn.addActionListener(e -> beginInstall());
            right.add(backBtn);
            right.add(installBtn);
        } else if (step == 4) {
            GradientButton closeBtn = new GradientButton(
                    launchAfterFinish && lastError == null ? i18n.setupBtnLaunchFinish() : i18n.setupBtnClose(),
                    theme, true);
            closeBtn.addActionListener(e -> {
                if (launchAfterFinish && lastError == null) {
                    launchInstalledMainApp();
                }
                System.exit(0);
            });
            right.add(closeBtn);
        }

        bottom.add(right, BorderLayout.EAST);
        return bottom;
    }

    private void beginInstall() {
        step = 3;
        lastError = null;
        rebuildUi();

        new SwingWorker<Void, String>() {
            private int latestPct = 0;

            @Override
            protected Void doInBackground() throws Exception {
                long bytes = performDirectoryInstall(sourceDir, installTarget, (pct, rel) -> {
                    latestPct = Math.min(88, (int) Math.round(pct * 0.88));
                    publish(latestPct + "|" + rel);
                });
                publish("92|" + i18n.setupSavePrefsProgress());
                writePreInstallConfig(
                        MiniJson.defaultStoragePath(),
                        Lang.fromCode(langCode),
                        themeId,
                        darkMode,
                        ownerName,
                        androidLanUrl,
                        includeStarterTrip
                );
                publish("96|Shortcuts & Windows registration...");
                if (isWindows()) {
                    Path exePath = installTarget.resolve("FamilyTravelPlanner.exe");
                    Path setupExePath = installTarget.resolve("FamilyTravelPlannerSetup.exe");
                    if (createDesktopShortcut) {
                        Path lnk = Path.of(System.getProperty("user.home", "."), "Desktop", "Family Travel Planner.lnk");
                        createWindowsShortcut(lnk, exePath, installTarget, DesktopModels.APP_VERSION);
                    }
                    if (createStartMenuShortcut) {
                        String appData = System.getenv("APPDATA");
                        if (appData != null && !appData.isBlank()) {
                            Path smDir = Path.of(appData, "Microsoft", "Windows", "Start Menu", "Programs", "Family Travel Planner");
                            Files.createDirectories(smDir);
                            createWindowsShortcut(smDir.resolve("Family Travel Planner.lnk"), exePath, installTarget, DesktopModels.APP_VERSION);
                        }
                    }
                    if (registerWindowsApps) {
                        registerWindowsUninstallKey(installTarget, exePath, setupExePath, Math.max(1024L, bytes / 1024L));
                    }
                }
                publish("100|Done");
                return null;
            }

            @Override
            protected void process(List<String> chunks) {
                if (chunks.isEmpty()) return;
                String last = chunks.get(chunks.size() - 1);
                int barIdx = last.indexOf('|');
                int pct = latestPct;
                String msg = last;
                if (barIdx > 0) {
                    try { pct = Integer.parseInt(last.substring(0, barIdx)); } catch (NumberFormatException ignored) {}
                    msg = last.substring(barIdx + 1);
                }
                if (progressRing != null) progressRing.update(pct, pct + "%", theme);
                if (progressBar != null) progressBar.setProgress(pct, theme);
                if (progressFileLabel != null) progressFileLabel.setText(msg);
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception ex) {
                    lastError = ex.getMessage();
                }
                step = 4;
                rebuildUi();
            }
        }.execute();
    }

    private void launchInstalledMainApp() {
        try {
            Path exe = installTarget.resolve("FamilyTravelPlanner.exe");
            if (Files.exists(exe)) {
                new ProcessBuilder(exe.toAbsolutePath().toString())
                        .directory(installTarget.toFile())
                        .start();
            }
        } catch (Exception ignored) {}
    }

    private void runUninstallAndExit() {
        try {
            if (isWindows()) {
                Files.deleteIfExists(Path.of(System.getProperty("user.home", "."), "Desktop", "Family Travel Planner.lnk"));
                String appData = System.getenv("APPDATA");
                if (appData != null && !appData.isBlank()) {
                    Path smDir = Path.of(appData, "Microsoft", "Windows", "Start Menu", "Programs", "Family Travel Planner");
                    Files.deleteIfExists(smDir.resolve("Family Travel Planner.lnk"));
                    try { Files.deleteIfExists(smDir); } catch (IOException ignored) {}
                }
                new ProcessBuilder("reg", "delete",
                        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\FamilyTravelPlanner", "/f")
                        .start().waitFor();
                String dirStr = sourceDir.toAbsolutePath().toString();
                new ProcessBuilder("cmd", "/c", "timeout /t 2 /nobreak >nul & rmdir /s /q \"" + dirStr + "\"")
                        .start();
            }
        } catch (Exception ignored) {}
        System.exit(0);
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static void createWindowsShortcut(Path lnkPath, Path targetExe, Path workDir, String version) {
        try {
            String ps = "$ws = New-Object -ComObject WScript.Shell; "
                    + "$s = $ws.CreateShortcut('" + escPs(lnkPath.toAbsolutePath().toString()) + "'); "
                    + "$s.TargetPath = '" + escPs(targetExe.toAbsolutePath().toString()) + "'; "
                    + "$s.WorkingDirectory = '" + escPs(workDir.toAbsolutePath().toString()) + "'; "
                    + "$s.IconLocation = '" + escPs(targetExe.toAbsolutePath().toString()) + ",0'; "
                    + "$s.Description = 'Family Travel Planner v" + escPs(version) + "'; "
                    + "$s.Save()";
            new ProcessBuilder("powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", ps)
                    .start().waitFor();
        } catch (Exception ignored) {}
    }

    private static void registerWindowsUninstallKey(Path installDir, Path exePath, Path setupExePath, long estKb) {
        String key = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\FamilyTravelPlanner";
        try {
            regAdd(key, "DisplayName", "REG_SZ", "Family Travel Planner");
            regAdd(key, "DisplayVersion", "REG_SZ", DesktopModels.APP_VERSION);
            regAdd(key, "Publisher", "REG_SZ", "Family Travel Planner");
            regAdd(key, "DisplayIcon", "REG_SZ", exePath.toAbsolutePath().toString());
            regAdd(key, "InstallLocation", "REG_SZ", installDir.toAbsolutePath().toString());
            regAdd(key, "UninstallString", "REG_SZ", "\"" + setupExePath.toAbsolutePath() + "\" --uninstall");
            regAdd(key, "EstimatedSize", "REG_DWORD", String.valueOf(estKb));
            regAdd(key, "NoModify", "REG_DWORD", "1");
            regAdd(key, "NoRepair", "REG_DWORD", "1");
        } catch (Exception ignored) {}
    }

    private static void regAdd(String key, String name, String type, String value) throws Exception {
        new ProcessBuilder("reg", "add", key, "/v", name, "/t", type, "/d", value, "/f")
                .start().waitFor();
    }

    private static String escPs(String s) {
        return s.replace("'", "''");
    }

    private JLabel label(String text, int style, int size, Color c) {
        JLabel l = new JLabel(text);
        l.setFont(LiquidGlassTheme.uiFont(style, size));
        l.setForeground(c);
        return l;
    }
}
