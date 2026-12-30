package com.example.service.web

internal object ShioriWebCssPart2 {
    val LAYOUT_AND_CARDS_CSS: String = """
        .bento-grid { display: flex; flex-direction: column; gap: 14px; }
        @media (min-width: 780px) {
            body { padding: 14px 20px 32px 20px; }
            .app-shell {
                display: grid;
                grid-template-columns: 226px minmax(0, 1fr);
                gap: 18px;
                align-items: start;
                transition: grid-template-columns .28s cubic-bezier(.22,1,.36,1);
            }
            .app-shell.rail-collapsed {
                grid-template-columns: 76px minmax(0, 1fr);
            }
            .bottom-dock { display: none; }
            .nav-rail {
                display: flex; flex-direction: column; gap: 6px;
                position: sticky; top: 96px;
                background: var(--card-strong);
                backdrop-filter: blur(22px);
                border: 1.5px solid var(--card-border);
                border-radius: 28px;
                padding: 10px;
                box-shadow: var(--shadow), inset 0 1px 0 var(--specular-top);
                overflow: hidden;
            }
            .rail-toggle-btn {
                display: flex; align-items: center; justify-content: flex-start; gap: 10px;
                padding: 10px 12px; min-height: 44px; border-radius: 18px; border: none;
                background: transparent; color: var(--text); cursor: pointer; font-weight: 800; font-size: 0.84rem;
            }
            .rail-toggle-btn:hover { background: var(--accent-soft); }
            .rail-tab {
                display: flex; align-items: center; gap: 10px;
                padding: 11px 14px; min-height: 46px; border-radius: 20px; border: none;
                background: transparent; color: var(--text); font-weight: 800; font-size: 0.88rem;
                cursor: pointer; text-align: left; width: 100%; white-space: nowrap;
                transition: transform .18s cubic-bezier(0.34, 1.56, 0.64, 1), background .2s ease;
            }
            .rail-tab:hover { background: var(--accent-soft); }
            .rail-tab:active { transform: scale(0.96); }
            .rail-tab.active {
                background: linear-gradient(135deg, var(--accent), var(--accent-2));
                color: #fff; box-shadow: 0 6px 16px rgba(79,70,229,0.28);
            }
            .nav-rail.collapsed .rail-tab span, .nav-rail.collapsed .rail-toggle-btn span { display: none; }
            .nav-rail.collapsed .rail-tab, .nav-rail.collapsed .rail-toggle-btn { justify-content: center; padding: 11px 8px; }
            .bento-grid {
                display: grid;
                grid-template-columns: repeat(2, minmax(0, 1fr));
                gap: 16px;
                align-items: start;
            }
            .bento-full { grid-column: 1 / -1; }
        }
        /* Liquid Glass Cards + Top Specular Sheen */
        .hero, .glass-card {
            position: relative;
            background: var(--card-bg);
            backdrop-filter: blur(22px); -webkit-backdrop-filter: blur(22px);
            border: 1.5px solid var(--card-border);
            border-radius: 28px;
            padding: 18px 20px;
            box-shadow: var(--shadow), inset 0 1.5px 0 var(--specular-top);
            transition: transform .22s cubic-bezier(.22,1,.36,1), box-shadow .24s ease;
        }
        .glass-card::before {
            content: "";
            position: absolute;
            top: 0; left: 22px; right: 22px; height: 1.5px;
            border-radius: 999px;
            background: linear-gradient(90deg, transparent, var(--specular-top), transparent);
            pointer-events: none;
        }
        @media (hover: hover) {
            .glass-card:hover { transform: translateY(-2px); }
        }
        button:focus-visible, input:focus-visible, select:focus-visible, a:focus-visible, textarea:focus-visible {
            outline: 2.5px solid var(--accent);
            outline-offset: 2px;
        }
        .hero { border-radius: 34px; padding: 0; overflow: hidden; }
        .hero-cover {
            position: relative; min-height: 170px; padding: 20px;
            display: flex; flex-direction: column; justify-content: flex-end; gap: 8px;
            background: linear-gradient(160deg, rgba(15,23,42,0.22) 0%, rgba(15,23,42,0.82) 100%),
                        linear-gradient(125deg, var(--accent) 0%, var(--accent-2) 52%, var(--accent-3) 100%);
            color: #fff;
            overflow: hidden;
        }
        .hero-cover-art {
            position: absolute; inset: 0; pointer-events: none; opacity: 0.35;
        }
        .hero-cover-content { position: relative; z-index: 1; }
        .hero-cover h1 { margin: 6px 0 4px 0; font-size: 1.48rem; letter-spacing: -0.02em; color: #fff; display:flex; align-items:center; gap:8px; flex-wrap:wrap; }
        .hero-cover .hero-sub { font-size: 0.86rem; color: rgba(255,255,255,0.88); }
        .hero-cover .chip { background: rgba(255,255,255,0.18); color: #fff; border: 1px solid rgba(255,255,255,0.28); }
        .hero-body { padding: 16px 20px 18px 20px; }
        .meta { color: var(--muted); font-size: 0.9rem; line-height: 1.6; }
        .plan-switcher { display:flex; flex-wrap:wrap; align-items:center; gap:7px; margin-top:10px; padding-top:10px; border-top:1px solid var(--card-border); }
        .sec-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; gap: 8px; flex-wrap: wrap; }
        .sec-head h2, .sec-head h3 { margin: 0; font-size: 1.06rem; display:flex; align-items:center; gap:8px; }
        .medallion-badge {
            position: relative; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0;
        }
        .medallion-bg { position: absolute; inset: 0; }
        .medallion-fg { position: relative; z-index: 1; display: inline-flex; align-items: center; justify-content: center; }
        /* Expressive Wavy Progress + Ring */
        .wave-progress-wrap {
            position: relative; width: 100%; border-radius: 999px; overflow: hidden; margin: 8px 0;
        }
        .wave-progress-track {
            position: absolute; inset: 0; background: var(--accent-soft); border-radius: 999px;
        }
        .wave-progress-fill {
            position: relative; height: 100%; border-radius: 999px; overflow: hidden;
            background: linear-gradient(90deg, var(--accent), var(--accent-2), var(--accent-3));
            transition: width .45s cubic-bezier(.22,1,.36,1);
        }
        .wave-svg {
            position: absolute; top: 0; left: 0; width: 150px; height: 100%;
            animation: waveSlide 2.2s linear infinite;
        }
        .wave-ring-box {
            position: relative; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0;
        }
        .wave-ring-label {
            position: absolute; font-size: 0.72rem; font-weight: 800; color: var(--text);
        }
        .weather-tile {
            flex: 1; min-width: 140px; padding: 11px 13px; border-radius: 18px;
            background: var(--row-bg); border: 1px solid var(--card-border);
        }
        .theme-swatch-card {
            display: flex; align-items: center; justify-content: space-between; gap: 10px;
            padding: 10px 14px; border-radius: 20px; border: 1.5px solid var(--card-border);
            background: var(--row-bg); cursor: pointer; text-align: left; width: 100%;
            transition: transform .15s ease, border-color .2s ease;
        }
        .theme-swatch-card.active {
            border-color: var(--accent); background: var(--accent-soft);
        }
        .theme-swatch-card:active { transform: scale(0.97); }
        .theme-dots { display: inline-flex; gap: 4px; }
        .theme-dot { width: 14px; height: 14px; border-radius: 50%; display: inline-block; border: 1px solid rgba(255,255,255,0.7); }
        .hub-grid {
            display: grid; grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); gap: 10px;
        }
        .hub-tile {
            display: flex; flex-direction: column; align-items: flex-start; gap: 6px;
            padding: 13px; border-radius: 22px; border: 1px solid var(--card-border);
            background: var(--row-bg); color: var(--text); cursor: pointer; text-align: left;
            transition: transform .16s cubic-bezier(.22,1,.36,1), background .2s ease;
        }
        .hub-tile:hover { background: var(--accent-soft); }
        .hub-tile:active { transform: scale(0.95); }
        .modal-header-band {
            display: flex; align-items: center; justify-content: space-between; gap: 10px;
            padding: 14px 18px; margin: -20px -20px 14px -20px;
            background: linear-gradient(125deg, var(--accent-soft), rgba(236,72,153,0.12));
            border-bottom: 1px solid var(--card-border);
        }
        .badge-count { background: var(--accent-soft); color: var(--accent); padding: 4px 10px; border-radius: 999px; font-size: 0.78rem; font-weight: 800; white-space:nowrap; }
        .chips { display: flex; flex-wrap: wrap; gap: 7px; margin-top: 8px; }
        .chip { display: inline-flex; align-items: center; gap: 5px; background: var(--accent-soft); color: var(--text); padding: 5px 11px; border-radius: 999px; font-size: 0.82rem; font-weight: 700; }
        .glass-row { display: flex; align-items: center; gap: 10px; background: var(--row-bg); padding: 10px 13px; border-radius: 18px; margin-bottom: 8px; border: 1px solid var(--card-border); flex-wrap: wrap; }
        .time-pill { background: linear-gradient(135deg, var(--accent), var(--accent-2)); color: #fff; padding: 4px 10px; border-radius: 999px; font-size: 0.78rem; font-weight: 800; white-space: nowrap; }
        .row-body { flex: 1; min-width: 140px; }
        .row-title { font-weight: 700; word-break: break-word; display:flex; align-items:center; gap:6px; }
        .row-title > svg { flex-shrink: 0; }
        .row-title small { white-space: nowrap; }
        .health-alert-row .chip { white-space: nowrap; flex-shrink: 0; }
        .row-title.done { text-decoration: line-through; opacity: 0.55; }
        .row-note { font-size: 0.82rem; color: var(--muted); margin-top: 2px; word-break: break-word; }
        .del-btn { color: #ef4444; text-decoration: none; font-size: 0.78rem; font-weight: 800; padding: 5px 9px; border-radius: 10px; background: rgba(239,68,68,0.12); white-space: nowrap; border:none; cursor:pointer; }
        .toggle-btn { text-decoration: none; display: inline-flex; align-items: center; }
        .add-form { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; align-items: center; }
        .field { display: inline-flex; flex-direction: column; gap: 3px; font-size: 0.74rem; font-weight: 700; color: var(--muted); }
        .add-form input[type="checkbox"] { flex: 0 0 auto; min-width: 0; width: 18px; height: 18px; padding: 0; }
        @media (max-width: 779px) {
            /* Below 16px an iPhone zooms into the page with every field that is touched. */
            .add-form input, .add-form textarea, .add-form select, .select-input, .text-input, .search-input { font-size: 16px; }
            .wide-only, .health-grade-pill.in-bar { display: none !important; }
            .topbar.dynamic-island:not(.expanded) .phone-later { display: none; }
            .island-icon-act { width: 40px; }
            .subtab-bar { display: flex; flex-wrap: nowrap; overflow-x: auto; scrollbar-width: none; }
            .subtab-bar::-webkit-scrollbar { display: none; }
            .subtab-btn { flex: 0 0 auto; }
            /* All eight at once: what lies beyond the edge is not found. */
            .bottom-dock { gap: 1px; justify-content: space-between; padding: 6px; }
            .dock-tab { min-width: 34px; padding: 8px 8px; background: transparent; }
            .dock-tab.active { padding: 8px 12px; }
            .dock-tab.active .dock-label { max-width: 76px; margin-left: 4px; }
        }
        .inline-edit { background: var(--row-bg); padding: 10px; border-radius: 16px; border: 1px solid var(--card-border); margin-top: 6px; }
        .add-form input, .add-form textarea, .add-form select, .select-input, .text-input {
            flex: 1; min-width: 110px; padding: 9px 12px; border-radius: 14px;
            border: 1px solid var(--input-border); background: var(--input-bg); color: var(--text); font-size: 0.88rem; font-family: inherit;
        }
        .select-input { flex: 0 0 auto; min-width: 96px; }
        .add-form button[type="submit"] {
            padding: 9px 16px; border-radius: 14px; border: none;
            background: linear-gradient(135deg, var(--accent), var(--accent-2));
            color: #fff; font-weight: 800; cursor: pointer;
        }
        .bath-grid { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 6px; }
        .bath-pill { display: inline-flex; align-items: center; gap: 6px; background: var(--accent-soft); padding: 5px 10px; border-radius: 999px; font-size: 0.82rem; }
        .step-btn { text-decoration: none; font-weight: 800; font-size: 0.8rem; padding: 3px 9px; border-radius: 999px; background: rgba(239,68,68,0.14); color: #ef4444; border:none; cursor:pointer; }
        .step-plus { background: rgba(16,185,129,0.16); color: #059669; }
        .progress-track { height: 10px; border-radius: 999px; background: var(--accent-soft); overflow: hidden; margin: 8px 0; }
        .progress-fill { height: 100%; border-radius: 999px; background: linear-gradient(90deg, var(--accent), var(--accent-2)); transition: width .35s ease; }
        .sticky-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); gap: 10px; margin-top: 10px; }
        .sticky-card { padding: 12px; border-radius: 18px; color: #0f172a; box-shadow: 0 6px 14px rgba(0,0,0,0.08); }
        .sticky-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
        .chat-feed { max-height: 300px; overflow-y: auto; display: flex; flex-direction: column; gap: 8px; }
        .chat-bubble { background: var(--row-bg); padding: 10px 13px; border-radius: 16px; display: flex; flex-direction: column; gap: 3px; border: 1px solid var(--card-border); }
        .chat-bubble strong { font-size: 0.8rem; color: var(--accent); }
        .seat-grid { display: flex; flex-direction: column; gap: 8px; margin-top: 10px; }
        .seat-row { display: grid; grid-template-columns: repeat(3, 1fr) 28px repeat(2, 1fr); gap: 6px; align-items: center; }
        .seat-btn {
            padding: 8px 4px; border-radius: 12px; border: 1px solid var(--card-border);
            background: var(--row-bg); color: var(--text); font-weight: 800; font-size: 0.78rem;
            cursor: pointer; text-align: center; min-height: 44px; display:flex; flex-direction:column; align-items:center; justify-content:center;
        }
        .seat-btn.occupied {
            background: linear-gradient(135deg, var(--accent), var(--accent-2));
            color: #fff; border-color: transparent;
        }
        .aisle-mark { text-align: center; font-size: 0.72rem; color: var(--muted); font-weight: 800; }
        .bingo-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 10px; }
        .bingo-cell {
            padding: 12px 8px; border-radius: 18px; border: 1.5px solid var(--card-border);
            background: var(--row-bg); color: var(--text); text-align: center; cursor: pointer;
            display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 5px;
            min-height: 92px; text-decoration: none;
        }
        .bingo-cell.done {
            background: linear-gradient(135deg, rgba(16,185,129,0.22), rgba(79,70,229,0.22));
            border-color: #10b981;
        }
        .photo-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(140px, 1fr)); gap: 10px; margin-top: 10px; }
        .photo-card { position: relative; border-radius: 18px; overflow: hidden; border: 1px solid var(--card-border); background: var(--row-bg); }
        .photo-card img { width: 100%; height: 130px; object-fit: cover; display: block; cursor: pointer; }
        .photo-card .photo-del { position: absolute; top: 6px; right: 6px; background: rgba(15,23,42,0.72); color:#fff; border:none; border-radius:999px; padding:4px 8px; font-size:0.72rem; cursor:pointer; }
        .blueprint-grid, .cards-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 12px; margin-top: 10px; }
        .sub-card { background: var(--row-bg); border: 1px solid var(--card-border); border-radius: 20px; padding: 14px; display: flex; flex-direction: column; gap: 8px; }
        .canvas-box { width: 100%; border-radius: 20px; overflow: hidden; background: #0b1120; border: 1px solid var(--card-border); }
        canvas.interactive-canvas { width: 100%; height: auto; display: block; touch-action: none; }
        .dpad { display: grid; grid-template-columns: repeat(3, 52px); gap: 6px; justify-content: center; margin: 10px auto; }
        .dpad button { height: 46px; border-radius: 14px; border: 1px solid var(--card-border); background: var(--accent-soft); color: var(--text); font-weight: 800; cursor: pointer; }
        .modal-backdrop {
            display: none; position: fixed; inset: 0; z-index: 80;
            background: rgba(2, 6, 23, 0.65); backdrop-filter: blur(8px);
            align-items: center; justify-content: center; padding: 16px;
        }
        .modal-backdrop.open { display: flex; }
        .modal-card {
            width: 100%; max-width: 580px; max-height: 90vh; overflow-y: auto; overflow-x: hidden;
            background: var(--card-strong); border: 1.5px solid var(--card-border);
            border-radius: 32px; padding: 20px; box-shadow: var(--shadow), inset 0 1px 0 var(--specular-top);
            animation: dialogPopIn .24s cubic-bezier(.22,1,.36,1);
        }
        .settlement-box { margin-top: 10px; padding: 12px; border-radius: 18px; background: var(--row-bg); border: 1px solid var(--card-border); }
        .settle-table { width: 100%; border-collapse: collapse; font-size: 0.88rem; }
        .settle-table td { padding: 5px 6px; }
        .settle-table .amt { text-align: right; font-weight: 800; color: #10b981; }
        .day-heading { margin: 12px 0 6px 0; color: var(--accent); font-size: 0.96rem; display:flex; align-items:center; gap:6px; }
        .empty { color: var(--muted); font-size: 0.88rem; }
        .no-place .with-place, html:not(.no-place) .without-place { display: none !important; }
        .urgent-red { border-left: 5px solid #ef4444; }
        .urgent-amber { border-left: 5px solid #f59e0b; }
        .urgent-green { border-left: 5px solid #10b981; }
        #toast {
            position: fixed; bottom: 76px; left: 50%; transform: translateX(-50%) translateY(16px);
            background: #0f172a; color: #fff; padding: 10px 18px; border-radius: 999px;
            font-size: 0.84rem; font-weight: 700; opacity: 0; pointer-events: none;
            transition: opacity .22s ease, transform .22s ease; z-index: 100;
            box-shadow: 0 10px 25px rgba(0,0,0,0.3);
        }
        #toast.show { opacity: 1; transform: translateX(-50%) translateY(0); }
        .shiori-studio-modal { max-width: 960px !important; }
        .shiori-studio-frame {
            width: 100%; height: 420px; border: 1.5px solid var(--card-border);
            border-radius: 18px; background: #ffffff; display: block;
            box-shadow: 0 8px 24px rgba(15, 23, 42, 0.10);
        }
        .shiori-code-area {
            width: 100%; min-height: 220px; padding: 12px; border-radius: 16px;
            border: 1px solid var(--input-border); background: #0f172a; color: #e2e8f0;
            font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
            font-size: 0.78rem; line-height: 1.5; resize: vertical;
        }
        .shiori-preset-grid {
            display: grid; grid-template-columns: repeat(auto-fill, minmax(170px, 1fr)); gap: 8px;
        }
        .health-grade-pill {
            display: inline-flex; align-items: center; gap: 4px;
            padding: 3px 9px; border-radius: 999px; font-size: 0.72rem; font-weight: 900;
            background: linear-gradient(135deg, var(--accent), var(--accent-2)); color: #fff;
            white-space: nowrap; flex-shrink: 0;
        }
        .health-alert-list { display: flex; flex-direction: column; gap: 7px; margin-top: 10px; }
        .health-alert-row {
            display: flex; align-items: center; justify-content: space-between; gap: 10px;
            width: 100%; text-align: left; cursor: pointer;
            padding: 9px 12px; border-radius: 16px;
            border: 1px solid var(--card-border); background: var(--row-bg); color: var(--text);
            transition: transform .16s ease, background .18s ease;
        }
        .health-alert-row:hover { background: var(--accent-soft); }
        .health-alert-row:active { transform: scale(0.985); }
        .health-alert-row.sev-action { border-left: 4px solid var(--danger); }
        .health-alert-row.sev-warn { border-left: 4px solid var(--warning); }
        .health-alert-row.sev-info { border-left: 4px solid var(--accent); }
        .budget-stack-bar {
            display: flex; width: 100%; height: 14px; border-radius: 999px;
            overflow: hidden; background: var(--accent-soft); gap: 2px; margin: 10px 0 8px 0;
            border: 1px solid var(--card-border);
        }
        .budget-seg { height: 100%; transition: width .35s ease; min-width: 4px; }
        .budget-legend { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 10px; }
        .budget-legend-item {
            display: inline-flex; align-items: center; gap: 5px;
            font-size: 0.78rem; font-weight: 700; color: var(--text);
        }
        .budget-swatch { width: 9px; height: 9px; border-radius: 50%; display: inline-block; flex-shrink: 0; }
        .tl-spine-wrap { display: flex; align-items: stretch; gap: 10px; margin-bottom: 8px; }
        .tl-spine-col {
            width: 18px; display: flex; flex-direction: column; align-items: center; flex-shrink: 0; padding-top: 14px;
        }
        .tl-spine-node {
            width: 12px; height: 12px; border-radius: 50%;
            background: linear-gradient(135deg, var(--accent), var(--accent-2));
            border: 2px solid var(--card-strong); box-shadow: 0 0 0 2px var(--accent-soft); flex-shrink: 0;
        }
        .tl-spine-node.conflict {
            background: var(--danger); box-shadow: 0 0 0 3px rgba(239, 68, 68, 0.28);
        }
        .tl-spine-line {
            width: 2px; flex: 1; margin-top: 4px; border-radius: 999px;
            background: linear-gradient(180deg, var(--accent-soft), transparent);
        }
        .tl-spine-card { flex: 1; min-width: 0; }
        .conflict-pill {
            display: inline-flex; align-items: center; gap: 4px;
            padding: 3px 8px; border-radius: 999px; font-size: 0.72rem; font-weight: 800;
            background: rgba(239, 68, 68, 0.14); color: var(--danger);
        }
        .cmd-palette-list {
            display: flex; flex-direction: column; gap: 6px; max-height: 52vh; overflow-y: auto; margin-top: 10px;
        }
        .cmd-hit-row {
            display: flex; align-items: center; gap: 10px; width: 100%; text-align: left;
            padding: 10px 12px; border-radius: 16px; border: 1px solid var(--card-border);
            background: var(--row-bg); color: var(--text); cursor: pointer;
            transition: background .16s ease, transform .14s ease;
        }
        .cmd-hit-row:hover { background: var(--accent-soft); }
        .cmd-hit-row:active { transform: scale(0.985); }
        @media print {
            body { background: #fff !important; animation: none !important; color: #000 !important; padding: 0; }
            .topbar, .nav-rail, .bottom-dock, .subtab-bar, .add-form, .del-btn, .tools-row, .plan-switcher, .step-btn { display: none !important; }
            .tab-pane, .subtab-panel { display: block !important; margin-bottom: 16px; }
            .hero, .glass-card { box-shadow: none !important; border: 1px solid #cbd5e1 !important; backdrop-filter: none !important; break-inside: avoid; }
        }
    """.trimIndent()
}
