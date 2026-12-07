package com.example.service.web

import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId

object ShioriWebCss {

    fun buildCss(prefs: AppPreferencesState, templateId: Int, customColor: String): String {
        val escCustom = ShioriWebUiHelpers.esc(customColor.ifBlank { "#FFF8E1" })

        val (lightBg, darkBg, accent1, accent2, accent3) = when (prefs.themeId) {
            ExpressiveThemeId.TAISHO_ROMAN -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #FDE68A 0%, #FECDD3 34%, #CCFBF1 68%, #FEF3C7 100%)",
                darkMesh = "linear-gradient(130deg, #451A03 0%, #7F1D1D 36%, #134E4A 68%, #1C1917 100%)",
                accent1 = "#D97706",
                accent2 = "#E11D48",
                accent3 = "#0D9488"
            )
            ExpressiveThemeId.CYBER_NEON -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #A5F3FC 0%, #DDD6FE 34%, #BAE6FD 68%, #A7F3D0 100%)",
                darkMesh = "linear-gradient(130deg, #083344 0%, #3B0764 36%, #064E3B 68%, #090D16 100%)",
                accent1 = "#06B6D4",
                accent2 = "#7C3AED",
                accent3 = "#2563EB"
            )
            ExpressiveThemeId.FOREST_PICNIC -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #A7F3D0 0%, #FEF08A 34%, #BAE6FD 68%, #DCFCE7 100%)",
                darkMesh = "linear-gradient(130deg, #064E3B 0%, #14532D 36%, #713F12 68%, #0A1612 100%)",
                accent1 = "#059669",
                accent2 = "#0D9488",
                accent3 = "#D97706"
            )
            ExpressiveThemeId.COSMIC_SPACE -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #C7D2FE 0%, #BAE6FD 34%, #E0E7FF 68%, #F3E8FF 100%)",
                darkMesh = "linear-gradient(130deg, #0F172A 0%, #1E1B4B 36%, #0C4A6E 68%, #020617 100%)",
                accent1 = "#3730A3",
                accent2 = "#6366F1",
                accent3 = "#0284C7"
            )
            ExpressiveThemeId.SUNSET_RESORT -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #FFEDD5 0%, #FECDD3 34%, #FEF3C7 68%, #CFFAFE 100%)",
                darkMesh = "linear-gradient(130deg, #431407 0%, #881337 36%, #164E63 68%, #0F172A 100%)",
                accent1 = "#EA580C",
                accent2 = "#F43F5E",
                accent3 = "#0891B2"
            )
            ExpressiveThemeId.KYOTO_MATCHA -> ThemePaletteCss(
                lightMesh = "linear-gradient(130deg, #ECFCCB 0%, #FEF3C7 34%, #D1FAE5 68%, #F5F5F4 100%)",
                darkMesh = "linear-gradient(130deg, #1A2E05 0%, #3F6212 36%, #78350F 68%, #111827 100%)",
                accent1 = "#3F6212",
                accent2 = "#B45309",
                accent3 = "#15803D"
            )
            ExpressiveThemeId.SAKURA_INDIGO -> ThemePaletteCss(
                lightMesh = when (templateId) {
                    1 -> "linear-gradient(130deg, #FFE4E6 0%, #FDE68A 35%, #FCE7F3 70%, #FFE4E6 100%)"
                    2 -> "linear-gradient(130deg, #CFFAFE 0%, #E0E7FF 35%, #F3E8FF 70%, #CCFBF1 100%)"
                    3 -> "linear-gradient(130deg, #D1FAE5 0%, #FEF3C7 35%, #E0F2FE 70%, #DCFCE7 100%)"
                    else -> "linear-gradient(130deg, $escCustom 0%, #DCE4FF 34%, #FCE0F3 68%, #CFFAFE 100%)"
                },
                darkMesh = "linear-gradient(130deg, #1E1B4B 0%, #4C1D95 36%, #831843 68%, #0F172A 100%)",
                accent1 = "#4F46E5",
                accent2 = "#9333EA",
                accent3 = "#EC4899"
            )
        }

        val speedSec = (16f / prefs.gradientFlowSpeed.coerceIn(0.4f, 2.5f)).coerceIn(5f, 36f)
        val orbSpeedSec = (speedSec * 1.15f).coerceIn(6f, 40f)
        val flowAnimation = if (prefs.flowingGradientsEnabled) "auroraFlow ${speedSec}s ease-in-out infinite" else "none"
        val orbAnim1 = if (prefs.flowingGradientsEnabled) "orbFloat1 ${orbSpeedSec}s ease-in-out infinite alternate" else "none"
        val orbAnim2 = if (prefs.flowingGradientsEnabled) "orbFloat2 ${(orbSpeedSec * 1.22f)}s ease-in-out infinite alternate" else "none"
        val orbAnim3 = if (prefs.flowingGradientsEnabled) "orbFloat3 ${(orbSpeedSec * 0.88f)}s ease-in-out infinite alternate" else "none"
        val baseFontPx = (15f * prefs.fontScale.coerceIn(0.85f, 1.30f))

        return """
        :root {
            --bg-mesh: $lightBg;
            --text: #0f172a;
            --muted: #475569;
            --card-bg: rgba(255, 255, 255, 0.74);
            --card-strong: rgba(255, 255, 255, 0.90);
            --card-border: rgba(255, 255, 255, 0.94);
            --specular-top: rgba(255, 255, 255, 0.86);
            --row-bg: rgba(255, 255, 255, 0.76);
            --accent: $accent1;
            --accent-2: $accent2;
            --accent-3: $accent3;
            --accent-soft: rgba(79, 70, 229, 0.13);
            --input-bg: rgba(255, 255, 255, 0.94);
            --input-border: rgba(148, 163, 184, 0.48);
            --shadow: 0 14px 36px rgba(15, 23, 42, 0.10);
            --orb-alpha: 0.34;
            --success: #10b981;
            --warning: #f59e0b;
            --danger: #ef4444;
            font-size: ${baseFontPx}px;
            font-family: -apple-system, BlinkMacSystemFont, "M PLUS Rounded 1c", "Hiragino Maru Gothic ProN", "Yu Gothic", sans-serif;
        }
        html.dark {
            --bg-mesh: $darkBg;
            --text: #f8fafc;
            --muted: #cbd5e1;
            --card-bg: rgba(23, 32, 56, 0.74);
            --card-strong: rgba(30, 41, 70, 0.90);
            --card-border: rgba(165, 180, 252, 0.32);
            --specular-top: rgba(165, 180, 252, 0.28);
            --row-bg: rgba(30, 41, 59, 0.82);
            --accent: $accent1;
            --accent-2: $accent2;
            --accent-3: $accent3;
            --accent-soft: rgba(129, 140, 248, 0.22);
            --input-bg: rgba(15, 23, 42, 0.90);
            --input-border: rgba(148, 163, 184, 0.34);
            --shadow: 0 18px 42px rgba(0, 0, 0, 0.45);
            --orb-alpha: 0.36;
        }
        html.oled {
            --bg-mesh: linear-gradient(135deg, #000000 0%, #050811 50%, #000000 100%);
            --card-bg: rgba(8, 10, 18, 0.90);
            --card-strong: rgba(14, 18, 28, 0.96);
            --row-bg: rgba(15, 20, 32, 0.92);
            --orb-alpha: 0.22;
        }
        * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
        .ic { vertical-align: -0.18em; display: inline-block; flex-shrink: 0; }
        @keyframes auroraFlow {
            0% { background-position: 0% 50%; }
            50% { background-position: 100% 50%; }
            100% { background-position: 0% 50%; }
        }
        @keyframes orbFloat1 {
            0% { transform: translate(0, 0) scale(1); }
            100% { transform: translate(12vw, 10vh) scale(1.16); }
        }
        @keyframes orbFloat2 {
            0% { transform: translate(0, 0) scale(1.06); }
            100% { transform: translate(-14vw, -8vh) scale(0.92); }
        }
        @keyframes orbFloat3 {
            0% { transform: translate(0, 0) scale(0.94); }
            100% { transform: translate(-8vw, 12vh) scale(1.12); }
        }
        @keyframes islandPulse {
            0%, 100% { transform: scale(0.85); opacity: 0.85; }
            50% { transform: scale(1.28); opacity: 1; }
        }
        @keyframes slideInRight {
            from { opacity: 0; transform: translateX(28px) scale(0.968); }
            to { opacity: 1; transform: translateX(0) scale(1); }
        }
        @keyframes slideInLeft {
            from { opacity: 0; transform: translateX(-28px) scale(0.968); }
            to { opacity: 1; transform: translateX(0) scale(1); }
        }
        @keyframes dialogPopIn {
            from { opacity: 0; transform: scale(0.91) translateY(12px); }
            to { opacity: 1; transform: scale(1) translateY(0); }
        }
        @keyframes waveSlide {
            0% { transform: translateX(0); }
            100% { transform: translateX(-30px); }
        }
        body {
            margin: 0;
            padding: 10px 12px 92px 12px;
            min-height: 100vh;
            color: var(--text);
            background: var(--bg-mesh);
            background-size: 240% 240%;
            animation: $flowAnimation;
            transition: color .24s ease;
            overflow-x: hidden;
        }
        .aurora-orbs {
            position: fixed;
            inset: 0;
            pointer-events: none;
            z-index: 0;
            overflow: hidden;
        }
        .aurora-orbs .orb {
            position: absolute;
            border-radius: 50%;
            filter: blur(42px);
            opacity: var(--orb-alpha);
            will-change: transform;
        }
        .aurora-orbs .orb-1 {
            width: 58vw; height: 58vw; max-width: 520px; max-height: 520px;
            top: -12vh; left: -10vw;
            background: radial-gradient(circle, var(--accent) 0%, transparent 72%);
            animation: $orbAnim1;
        }
        .aurora-orbs .orb-2 {
            width: 62vw; height: 62vw; max-width: 560px; max-height: 560px;
            top: 28vh; right: -16vw;
            background: radial-gradient(circle, var(--accent-2) 0%, transparent 72%);
            animation: $orbAnim2;
        }
        .aurora-orbs .orb-3 {
            width: 54vw; height: 54vw; max-width: 480px; max-height: 480px;
            bottom: -14vh; left: 18vw;
            background: radial-gradient(circle, var(--accent-3) 0%, transparent 72%);
            animation: $orbAnim3;
        }
        #shioriRoot { position: relative; z-index: 1; }
        body.strobe-flash {
            animation: sosStrobe 0.25s infinite !important;
        }
        @keyframes sosStrobe {
            0%, 49% { background: #ffffff !important; color: #000000 !important; }
            50%, 100% { background: #ef4444 !important; color: #ffffff !important; }
        }
        .topbar.dynamic-island {
            position: sticky; top: 8px; z-index: 45;
            max-width: 1260px; margin: 0 auto 14px auto;
            background: var(--card-strong);
            backdrop-filter: blur(26px); -webkit-backdrop-filter: blur(26px);
            border: 1.5px solid var(--card-border);
            border-radius: 32px;
            padding: 8px 14px;
            box-shadow: 0 10px 30px rgba(15, 23, 42, 0.12), inset 0 1.5px 0 var(--specular-top);
            display: flex; flex-direction: column; gap: 6px;
            transition: border-radius .36s cubic-bezier(0.34, 1.56, 0.64, 1), box-shadow .34s ease, transform .24s cubic-bezier(.22,1,.36,1);
        }
        .topbar.dynamic-island.expanded {
            border-radius: 28px;
            box-shadow: 0 18px 44px rgba(79, 70, 229, 0.16), inset 0 1.5px 0 var(--specular-top);
        }
        .island-top-row { display: flex; flex-wrap: nowrap; gap: 8px; align-items: center; justify-content: space-between; }
        .island-trigger {
            flex: 1; min-width: 0; display: flex; align-items: center; gap: 9px;
            padding: 4px 8px; border-radius: 18px; border: none; background: transparent;
            color: var(--text); text-align: left; cursor: pointer;
            transition: background .2s ease, transform .18s cubic-bezier(0.34, 1.56, 0.64, 1);
        }
        .island-trigger:hover { background: var(--accent-soft); }
        .island-trigger:active { transform: scale(0.975); }
        .island-title-stack { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
        .island-title-line { display: flex; align-items: center; gap: 6px; min-width: 0; }
        .island-title-text {
            font-weight: 800; font-size: 0.96rem; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
        }
        .island-days-pill {
            background: linear-gradient(135deg, var(--accent), var(--accent-2)); color: #fff; border-radius: 10px;
            padding: 2px 7px; font-size: 0.68rem; font-weight: 800; white-space: nowrap; flex-shrink: 0;
        }
        .island-subline {
            display: flex; align-items: center; gap: 6px; font-size: 0.76rem; color: var(--accent);
            white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
        }
        .island-chevron { transition: transform .34s cubic-bezier(0.34, 1.56, 0.64, 1); flex-shrink: 0; color: var(--muted); }
        .topbar.dynamic-island.expanded .island-chevron { transform: rotate(180deg); }
        .island-quick-actions { display: flex; align-items: center; gap: 2px; flex-shrink: 0; }
        .island-icon-act {
            width: 44px; height: 44px; border-radius: 14px; border: none; background: transparent;
            color: var(--text); display: inline-flex; align-items: center; justify-content: center; cursor: pointer;
            transition: background .18s ease, transform .18s cubic-bezier(0.34, 1.56, 0.64, 1), border-radius .18s ease;
        }
        .island-icon-act:hover { background: var(--accent-soft); }
        .island-icon-act:active { transform: scale(0.88); border-radius: 11px; }
        .island-icon-act:disabled { opacity: 0.35; cursor: not-allowed; }
        .island-body {
            display: grid; grid-template-rows: 0fr; opacity: 0;
            transition: grid-template-rows .38s cubic-bezier(.22,1,.36,1), opacity .28s ease;
        }
        .topbar.dynamic-island.expanded .island-body {
            grid-template-rows: 1fr; opacity: 1;
        }
        .island-body-inner { overflow: hidden; display: flex; flex-direction: column; gap: 10px; padding-top: 6px; }
        .island-divider { height: 1px; background: var(--card-border); opacity: 0.75; }
        .topbar-row { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; justify-content: space-between; }
        .live-dot {
            width: 9px; height: 9px; border-radius: 99px; background: #10b981;
            box-shadow: 0 0 10px #10b981; display: inline-block; flex-shrink: 0;
            animation: islandPulse 1.8s ease-in-out infinite;
        }
        .search-input {
            flex: 1; min-width: 180px; padding: 8px 14px;
            border-radius: 999px; border: 1px solid var(--input-border);
            background: var(--input-bg); color: var(--text); font-size: 0.9rem;
        }
        .icon-btn, .fam-pill, .chip-btn {
            display: inline-flex; align-items: center; gap: 5px;
            padding: 7px 12px; min-height: 36px;
            border-radius: 999px; border: 1px solid var(--card-border);
            background: var(--accent-soft); color: var(--text); font-weight: 700;
            font-size: 0.8rem; cursor: pointer; text-decoration: none; white-space: nowrap;
            transition: transform .16s cubic-bezier(.22,1,.36,1), border-radius .18s ease, background .2s ease;
        }
        .icon-btn:active, .fam-pill:active, .chip-btn:active, .primary-btn:active, .subtab-btn:active {
            transform: scale(0.95);
            border-radius: 14px;
        }
        .chip-btn.active, .chip-btn.active-plan, .subtab-btn.active {
            background: linear-gradient(135deg, var(--accent), var(--accent-2)) !important;
            color: #fff !important;
            border-color: transparent !important;
            box-shadow: 0 4px 14px rgba(79, 70, 229, 0.25);
        }
        .icon-btn:disabled, .chip-btn:disabled { opacity: 0.45; cursor: not-allowed; }
        .primary-btn {
            display: inline-flex; align-items: center; justify-content: center; gap: 6px;
            padding: 10px 18px; min-height: 42px;
            border-radius: 22px; border: none;
            background: linear-gradient(135deg, var(--accent), var(--accent-2), var(--accent-3));
            background-size: 180% 180%;
            color: #fff; font-weight: 800; font-size: 0.88rem; cursor: pointer; text-decoration: none;
            box-shadow: 0 6px 18px rgba(79, 70, 229, 0.28);
            transition: transform .16s cubic-bezier(.22,1,.36,1), border-radius .18s ease, box-shadow .2s ease;
        }
        .danger-btn {
            display: inline-flex; align-items: center; gap: 5px;
            padding: 7px 12px; min-height: 36px; border-radius: 14px; border: 1px solid rgba(239,68,68,0.4);
            background: rgba(239,68,68,0.14); color: #ef4444; font-weight: 800;
            font-size: 0.8rem; cursor: pointer; text-decoration: none; white-space: nowrap;
            transition: transform .15s ease;
        }
        .danger-btn:active { transform: scale(0.95); }
        .app-shell {
            max-width: 1260px;
            margin: 0 auto;
            display: flex;
            flex-direction: column;
            gap: 14px;
        }
        .nav-rail { display: none; }
        .bottom-dock {
            position: fixed; bottom: 10px; left: 10px; right: 10px; z-index: 50;
            background: var(--card-strong);
            backdrop-filter: blur(24px); -webkit-backdrop-filter: blur(24px);
            border: 1.5px solid var(--card-border);
            border-radius: 34px;
            padding: 6px 8px;
            box-shadow: 0 12px 32px rgba(79, 70, 229, 0.22), inset 0 1px 0 var(--specular-top);
            display: flex; gap: 4px; overflow-x: auto; scrollbar-width: none;
            align-items: center; justify-content: flex-start;
        }
        .bottom-dock::-webkit-scrollbar { display: none; }
        .dock-tab {
            flex: 0 0 auto;
            min-height: 48px; min-width: 48px;
            display: inline-flex; flex-direction: row; align-items: center; justify-content: center;
            padding: 8px 13px; border-radius: 18px; border: none;
            background: rgba(148, 163, 184, 0.08); color: var(--muted);
            font-size: 0.8rem; font-weight: 800; cursor: pointer;
            transition: transform .2s cubic-bezier(0.34, 1.56, 0.64, 1), border-radius .28s cubic-bezier(0.34, 1.56, 0.64, 1), background .24s ease, color .2s ease;
        }
        .dock-tab:active { transform: scale(0.90); border-radius: 12px; }
        .dock-tab .dock-label {
            display: inline-block; max-width: 0; opacity: 0; overflow: hidden; white-space: nowrap;
            transition: max-width .32s cubic-bezier(0.34, 1.56, 0.64, 1), opacity .22s ease, margin .24s ease;
        }
        .dock-tab.active {
            border-radius: 26px;
            background: linear-gradient(135deg, var(--accent), var(--accent-2), var(--accent-3));
            background-size: 160% 160%;
            color: #fff;
            box-shadow: 0 6px 18px rgba(79, 70, 229, 0.34);
        }
        .dock-tab.active .dock-label {
            max-width: 110px; opacity: 1; margin-left: 6px;
        }
        .main-content { flex: 1; min-width: 0; }
        .tab-pane { display: none; }
        .tab-pane.active { display: block; }
        .tab-pane.active.anim-right, .subtab-panel.active.anim-right { animation: slideInRight .28s cubic-bezier(0.22, 1, 0.36, 1); }
        .tab-pane.active.anim-left, .subtab-panel.active.anim-left { animation: slideInLeft .28s cubic-bezier(0.22, 1, 0.36, 1); }
        .subtab-bar {
            display: inline-flex; flex-wrap: wrap; gap: 6px; margin-bottom: 14px;
            padding: 5px; border-radius: 24px;
            background: var(--card-bg); border: 1px solid var(--card-border);
            backdrop-filter: blur(18px);
        }
        .subtab-btn {
            display: inline-flex; align-items: center; gap: 6px;
            padding: 8px 14px; min-height: 40px; border-radius: 18px; border: 1px solid transparent;
            background: transparent; color: var(--text); font-size: 0.82rem; font-weight: 800; cursor: pointer;
            transition: all .24s cubic-bezier(0.34, 1.56, 0.64, 1);
        }
        .subtab-btn:hover { background: var(--accent-soft); }
        .subtab-panel { display: none; }
        .subtab-panel.active { display: block; }
        """.trimIndent() + "\n" + ShioriWebCssPart2.LAYOUT_AND_CARDS_CSS
    }

    private data class ThemePaletteCss(
        val lightMesh: String,
        val darkMesh: String,
        val accent1: String,
        val accent2: String,
        val accent3: String
    )
}
