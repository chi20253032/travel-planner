package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings

object ShioriWebScripts {

    fun buildScript(
        initialRev: Int,
        initialClientId: String,
        language: AppLanguage = AppLanguage.JA,
        strings: AppStrings = AppLocalization.stringsFor(language),
        web: WebStrings = ShioriWebI18n.forLanguage(language)
    ): String {
        val i18nJson = ShioriWebJsI18n.buildJsI18nJson(language, strings, web)
        return """
        (function() {
            var I18N = $i18nJson;
            var MY_CLIENT_ID = '';
            try { MY_CLIENT_ID = localStorage.getItem('shiori_browser_client_id') || ''; } catch (e) {}
            if (!MY_CLIENT_ID) {
                MY_CLIENT_ID = 'web_' + Math.random().toString(36).slice(2, 10) + '_' + Date.now().toString(36);
                try { localStorage.setItem('shiori_browser_client_id', MY_CLIENT_ID); } catch (e) {}
            }
            var currentRev = $initialRev;
            var activeMutations = 0;
            var mutationSeq = 0;
            var TAB_ORDER = ['home', 'itinerary', 'food', 'care', 'wallet', 'collab', 'ai', 'tools'];
            var SUBTAB_ORDER = {
                itinerary: ['tl_sub', 'shinkansen_sub', 'height_sub'],
                food: ['meals_sub', 'ekiben_sub', 'packing_sub'],
                care: ['crowd_sub', 'hydration_sub', 'onsen_sub', 'passport_sub'],
                wallet: ['budget_sub', 'photos_sub', 'stamps_sub', 'capsule_sub'],
                tools: ['games_sub', 'wiki_sub', 'vr_sub', 'hud_sub']
            };
            var currentTabId = 'home';
            var currentSubTabs = {};
            var liveCurrencyData = null;
            var lastWikiExtract = '';
            var lastAiProposals = [];
            var activeSeatMember = '';
            var activeShinkansenCar = 11;
            var seatAssignments = {};
            var excludedAllergens = {};
            var onsenInterval = null;
            var onsenRemaining = 900;
            var sosAudioCtx = null;
            var sosOsc = null;
            var sosTimer = null;
            var sosStrobeOn = false;
            var hudWatchId = null;
            var lastPois = [];
            var lastPoiArea = '';

            function fmt(tpl, map) {
                var out = String(tpl || '');
                if (!map) return out;
                Object.keys(map).forEach(function(k) {
                    out = out.split('{' + k + '}').join(String(map[k]));
                });
                return out;
            }
            function escapeHtml(str) {
                return String(str || '')
                    .replace(/&/g, '&amp;')
                    .replace(/</g, '&lt;')
                    .replace(/>/g, '&gt;')
                    .replace(/"/g, '&quot;')
                    .replace(/'/g, '&#39;');
            }
            function safeExternalUrl(raw) {
                var u = String(raw || '').trim();
                return /^https?:\/\//i.test(u) ? u : '#';
            }

            function showToast(msg) {
                if (!msg) return;
                var t = document.getElementById('toast');
                if (!t) return;
                t.textContent = msg;
                t.classList.add('show');
                clearTimeout(window.__toastTimer);
                window.__toastTimer = setTimeout(function() { t.classList.remove('show'); }, 2400);
            }
            window.showToast = showToast;

            window.copyText = function(txt) {
                if (navigator.clipboard && navigator.clipboard.writeText) {
                    navigator.clipboard.writeText(txt).then(function() { showToast(I18N.copiedPrefix + txt); });
                } else {
                    showToast(I18N.codePrefix + txt);
                }
            };

            window.openModal = function(id) {
                var el = document.getElementById(id);
                if (el) el.classList.add('open');
            };
            window.closeModal = function(id) {
                var el = document.getElementById(id);
                if (el) el.classList.remove('open');
            };
            window.openLightbox = function(src) {
                var img = document.getElementById('lightboxImg');
                if (img) img.src = src;
                window.openModal('modalPhotoLightbox');
            };

            window.toggleDynamicIsland = function() {
                var el = document.getElementById('dynamicIsland');
                if (!el) return;
                var next = el.classList.toggle('expanded');
                var trig = el.querySelector('.island-trigger');
                if (trig) trig.setAttribute('aria-expanded', next ? 'true' : 'false');
                try { localStorage.setItem('shiori_island_expanded', next ? '1' : '0'); } catch (e) {}
            };

            window.toggleNavRail = function() {
                var rail = document.getElementById('navRail');
                var shell = document.querySelector('.app-shell');
                if (!rail || !shell) return;
                var next = rail.classList.toggle('collapsed');
                shell.classList.toggle('rail-collapsed', next);
                try { localStorage.setItem('shiori_rail_collapsed', next ? '1' : '0'); } catch (e) {}
            };

            window.toggleTheme = function() {
                var isDark = document.documentElement.classList.toggle('dark');
                window.apiAction('/api/update-settings?darkMode=' + (isDark ? '1' : '0'), isDark ? I18N.darkOn : I18N.darkOff);
            };

            window.toggleOled = function() {
                var isOled = document.documentElement.classList.toggle('oled');
                window.apiAction('/api/update-settings?oledBlack=' + (isOled ? '1' : '0'), isOled ? I18N.oledOn : I18N.oledOff);
            };

            window.selectThemePreset = function(themeId) {
                window.apiAction('/api/update-settings?themeId=' + encodeURIComponent(themeId), I18N.themeChanged);
            };

            window.filterHubCatalog = function() {
                var inp = document.getElementById('hubCatalogSearch');
                var q = (inp ? inp.value : '').trim().toLowerCase();
                document.querySelectorAll('#modalFeatureCatalog .hub-tile').forEach(function(tile) {
                    var txt = (tile.textContent || '') + ' ' + (tile.getAttribute('data-keywords') || '');
                    tile.style.display = (!q || txt.toLowerCase().indexOf(q) !== -1) ? '' : 'none';
                });
            };

            window.jumpToFeature = function(tabId, subId, modalToClose) {
                if (modalToClose) window.closeModal(modalToClose);
                window.switchTab(tabId);
                if (subId) {
                    window.switchSubTab(tabId, subId, null);
                }
                window.scrollTo({ top: 0, behavior: 'smooth' });
            };

            window.switchTab = function(tabId, opts) {
                var silent = opts && opts.silent;
                var prevIdx = TAB_ORDER.indexOf(currentTabId);
                var nextIdx = TAB_ORDER.indexOf(tabId);
                var dirCls = (silent || prevIdx === -1 || nextIdx === -1 || prevIdx === nextIdx)
                    ? ''
                    : (nextIdx > prevIdx ? 'anim-right' : 'anim-left');
                currentTabId = tabId;
                try { localStorage.setItem('shiori_active_tab', tabId); } catch (e) {}
                document.querySelectorAll('.tab-pane').forEach(function(p) {
                    var match = (p.id === 'tab-' + tabId);
                    p.classList.remove('anim-right', 'anim-left');
                    p.classList.toggle('active', match);
                    if (match && dirCls) p.classList.add(dirCls);
                });
                document.querySelectorAll('[data-tab]').forEach(function(b) {
                    var active = (b.getAttribute('data-tab') === tabId);
                    b.classList.toggle('active', active);
                    if (active && !silent && b.classList.contains('dock-tab') && b.scrollIntoView) {
                        try { b.scrollIntoView({ behavior: 'smooth', inline: 'center', block: 'nearest' }); } catch (e) {}
                    }
                });
                if (tabId === 'itinerary') { initShinkansenSeats(); updateRideHeights(document.getElementById('heightSlider') ? document.getElementById('heightSlider').value : 105); }
                if (tabId === 'care') { drawCrowdRadar(null); }
                if (tabId === 'tools') { drawVrPanorama(); initGameWidgets(); }
            };

            window.switchSubTab = function(tabId, subId, btn, opts) {
                var silent = opts && opts.silent;
                var order = SUBTAB_ORDER[tabId] || [];
                var prevSub = currentSubTabs[tabId] || (order[0] || '');
                var prevIdx = order.indexOf(prevSub);
                var nextIdx = order.indexOf(subId);
                var dirCls = (silent || prevIdx === -1 || nextIdx === -1 || prevIdx === nextIdx)
                    ? ''
                    : (nextIdx > prevIdx ? 'anim-right' : 'anim-left');
                currentSubTabs[tabId] = subId;
                try { localStorage.setItem('shiori_sub_' + tabId, subId); } catch (e) {}
                var pane = document.getElementById('tab-' + tabId);
                if (!pane) return;
                pane.querySelectorAll('.subtab-panel').forEach(function(p) {
                    var match = (p.id === 'sub-' + subId);
                    p.classList.remove('anim-right', 'anim-left');
                    p.classList.toggle('active', match);
                    if (match && dirCls) p.classList.add(dirCls);
                });
                pane.querySelectorAll('.subtab-btn').forEach(function(b) {
                    b.classList.toggle('active', b.getAttribute('data-sub') === subId);
                });
                if (subId === 'shinkansen_sub') initShinkansenSeats();
                if (subId === 'height_sub') updateRideHeights(document.getElementById('heightSlider') ? document.getElementById('heightSlider').value : 105);
                if (subId === 'crowd_sub') drawCrowdRadar(null);
                if (subId === 'vr_sub') drawVrPanorama();
                if (subId === 'games_sub') initGameWidgets();
            };

            function restoreViewState(silent) {
                var savedTab = 'home';
                try { savedTab = localStorage.getItem('shiori_active_tab') || 'home'; } catch (e) {}
                if (!document.getElementById('tab-' + savedTab)) savedTab = 'home';
                window.switchTab(savedTab, { silent: !!silent });
                ['itinerary', 'food', 'care', 'wallet', 'tools'].forEach(function(tid) {
                    var sub = '';
                    try { sub = localStorage.getItem('shiori_sub_' + tid) || ''; } catch (e) {}
                    if (sub) {
                        var pane = document.getElementById('tab-' + tid);
                        if (pane && pane.querySelector('#sub-' + sub)) {
                            window.switchSubTab(tid, sub, null, { silent: !!silent });
                        }
                    }
                });
                try {
                    if (localStorage.getItem('shiori_island_expanded') === '1') {
                        var isl = document.getElementById('dynamicIsland');
                        if (isl) {
                            isl.classList.add('expanded');
                            var trig = isl.querySelector('.island-trigger');
                            if (trig) trig.setAttribute('aria-expanded', 'true');
                        }
                    }
                    if (localStorage.getItem('shiori_rail_collapsed') === '1') {
                        var rail = document.getElementById('navRail');
                        var shell = document.querySelector('.app-shell');
                        if (rail) rail.classList.add('collapsed');
                        if (shell) shell.classList.add('rail-collapsed');
                    }
                } catch (e) {}
                window.applySearchFilter();
            }

            window.applySearchFilter = function() {
                var inp = document.getElementById('liveSearch');
                var q = (inp ? inp.value : '').trim().toLowerCase();
                document.querySelectorAll('.searchable').forEach(function(el) {
                    var hay = el.getAttribute('data-search') || '';
                    el.style.display = (!q || hay.indexOf(q) !== -1) ? '' : 'none';
                });
            };

            function appendClientParams(url) {
                var sep = url.indexOf('?') === -1 ? '?' : '&';
                return url + sep + 'ajax=1&clientId=' + encodeURIComponent(MY_CLIENT_ID);
            }

            function refreshShellDom() {
                var scrollY = window.scrollY;
                var searchVal = (document.getElementById('liveSearch') || {}).value || '';
                var openModalIds = [];
                document.querySelectorAll('.modal-backdrop.open').forEach(function(m) { if (m.id) openModalIds.push(m.id); });
                var preserveIds = ['aiChatFeed', 'aiProposalsBox', 'liveWeatherBox', 'liveCurrencyBox', 'livePoisBox', 'liveWikiBox', 'liveSkyBox', 'taxiQuotesBox', 'bwLog'];
                var savedHtml = {};
                preserveIds.forEach(function(id) {
                    var el = document.getElementById(id);
                    if (el && el.dataset && el.dataset.dirty === '1') savedHtml[id] = el.innerHTML;
                    else if (el && id === 'aiChatFeed' && el.children.length > 1) savedHtml[id] = el.innerHTML;
                    else if (el && id === 'aiProposalsBox' && el.innerHTML.trim() !== '') savedHtml[id] = el.innerHTML;
                    else if (el && id === 'liveCurrencyBox' && el.querySelector('.chips')) savedHtml[id] = el.innerHTML;
                    else if (el && id === 'liveWeatherBox' && el.querySelector('.glass-row')) savedHtml[id] = el.innerHTML;
                    else if (el && id === 'livePoisBox' && el.querySelector('.sub-card')) savedHtml[id] = el.innerHTML;
                });
                var activeElId = (document.activeElement && document.activeElement.id) ? document.activeElement.id : '';

                return fetch('/?_t=' + Date.now(), { cache: 'no-store' })
                    .then(function(r) { return r.text(); })
                    .then(function(html) {
                        var doc = new DOMParser().parseFromString(html, 'text/html');
                        if (doc.documentElement) {
                            var nextLang = doc.documentElement.getAttribute('lang') || '';
                            var curLang = document.documentElement.getAttribute('lang') || '';
                            if (nextLang && curLang && nextLang !== curLang) {
                                window.location.reload();
                                return;
                            }
                            document.documentElement.classList.toggle('dark', doc.documentElement.classList.contains('dark'));
                            document.documentElement.classList.toggle('oled', doc.documentElement.classList.contains('oled'));
                        }
                        var nextStyle = doc.head ? doc.head.querySelector('style') : null;
                        var curStyle = document.head ? document.head.querySelector('style') : null;
                        if (nextStyle && curStyle && curStyle.textContent !== nextStyle.textContent) {
                            curStyle.textContent = nextStyle.textContent;
                        }
                        var nextWrap = doc.getElementById('shioriRoot');
                        var curWrap = document.getElementById('shioriRoot');
                        if (nextWrap && curWrap) {
                            curWrap.innerHTML = nextWrap.innerHTML;
                            var nextRev = parseInt(nextWrap.getAttribute('data-rev') || '0', 10);
                            if (nextRev > currentRev) currentRev = nextRev;
                            preserveIds.forEach(function(id) {
                                if (savedHtml[id] !== undefined) {
                                    var target = document.getElementById(id);
                                    if (target) target.innerHTML = savedHtml[id];
                                }
                            });
                            var nextSearch = document.getElementById('liveSearch');
                            if (nextSearch && searchVal) nextSearch.value = searchVal;
                            openModalIds.forEach(function(mid) { window.openModal(mid); });
                            bindDynamicHandlers();
                            restoreViewState(true);
                            if (activeElId) {
                                var reFocus = document.getElementById(activeElId);
                                if (reFocus && reFocus.focus) reFocus.focus({ preventScroll: true });
                            }
                            window.scrollTo(0, scrollY);
                        }
                    });
            }

            window.apiAction = function(url, toastMsg, jsonPayload) {
                activeMutations += 1;
                mutationSeq += 1;
                var opts = jsonPayload ? {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(Object.assign({ clientId: MY_CLIENT_ID, ajax: 1 }, jsonPayload)),
                    cache: 'no-store'
                } : { cache: 'no-store' };
                return fetch(appendClientParams(url), opts)
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (res && typeof res.version === 'number' && res.version > currentRev) {
                            currentRev = res.version;
                        }
                        return refreshShellDom().then(function() {
                            if (res && res.error) showToast(res.error);
                            else if (res && res.message) showToast(res.message);
                            else if (toastMsg) showToast(toastMsg);
                        });
                    })
                    .catch(function() { showToast(I18N.networkErr); })
                    .finally(function() {
                        setTimeout(function() {
                            activeMutations = Math.max(0, activeMutations - 1);
                        }, 180);
                    });
            };

            window.selectPlanId = function(id) {
                if (!id || parseInt(id, 10) <= 0) return;
                window.apiAction('/api/select-plan?id=' + encodeURIComponent(id), I18N.planSwitched);
            };

            window.createBlueprint = function(bpId) {
                window.apiAction('/api/create-blueprint?id=' + encodeURIComponent(bpId), I18N.blueprintCreated);
            };

            window.filterTimelineDay = function(day, btn) {
                document.querySelectorAll('.day-filter').forEach(function(b) { b.classList.remove('active'); });
                if (btn) btn.classList.add('active');
                document.querySelectorAll('.timeline-day-group').forEach(function(g) {
                    var gd = parseInt(g.getAttribute('data-day') || '0', 10);
                    g.style.display = (day === 0 || gd === day) ? '' : 'none';
                });
            };

            window.toggleEditTimeline = function(id) {
                var f = document.getElementById('edit-tl-' + id);
                if (!f) return;
                f.style.display = (f.style.display === 'none' || !f.style.display) ? 'flex' : 'none';
            };

            function bindDynamicHandlers() {
                document.querySelectorAll('a.ajax-action').forEach(function(a) {
                    a.onclick = function(e) {
                        e.preventDefault();
                        window.apiAction(a.getAttribute('href'), I18N.appliedToast);
                    };
                });
                document.querySelectorAll('form.ajax-form').forEach(function(form) {
                    form.onsubmit = function(e) {
                        e.preventDefault();
                        var fd = new FormData(form);
                        var obj = {};
                        fd.forEach(function(v, k) { obj[k] = v; });
                        var act = form.getAttribute('action');
                        var parentModal = form.closest ? form.closest('.modal-backdrop.open') : null;
                        if (parentModal && parentModal.id && parentModal.id !== 'modalThemeSettings') {
                            window.closeModal(parentModal.id);
                        }
                        window.apiAction(act, I18N.savedToast, obj);
                    };
                });
            }

            // Live APIs: Weather / Currency / POIs / Taxi / Wiki / Sky
            window.loadLiveWeather = function() {
                var h = (document.getElementById('weatherHomeInput') || {}).value || '';
                var d = (document.getElementById('weatherDestInput') || {}).value || '';
                var box = document.getElementById('liveWeatherBox');
                if (box) box.textContent = I18N.weatherLoading;
                fetch('/api/live-weather?home=' + encodeURIComponent(h) + '&dest=' + encodeURIComponent(d))
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box || !res.ok) return;
                        function fmtW(w, label) {
                            if (!w) return '<div>' + escapeHtml(label) + ': ' + escapeHtml(I18N.weatherEmpty) + '</div>';
                            return '<div class="glass-row"><span class="time-pill">' + escapeHtml(label) + '</span><div class="row-body"><div class="row-title">' + escapeHtml(w.locationName) + ' ' + Number(w.tempC || 0).toFixed(1) + '°C (' + escapeHtml(w.description) + ')</div><div class="row-note">' + escapeHtml(I18N.weatherHighLabel) + ' ' + Number(w.maxTempC || 0).toFixed(0) + '°C / ' + escapeHtml(I18N.weatherLowLabel) + ' ' + Number(w.minTempC || 0).toFixed(0) + '°C / ' + escapeHtml(fmt(I18N.weatherPrecipLabel, { p: Number(w.rainProb || 0) })) + '</div></div></div>';
                        }
                        box.innerHTML = fmtW(res.home, I18N.weatherHome) + fmtW(res.dest, I18N.weatherDest);
                    });
            };

            window.loadLiveCurrency = function() {
                var box = document.getElementById('liveCurrencyBox');
                if (box) box.textContent = I18N.fxLoading;
                fetch('/api/live-currency')
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (res && res.ok) {
                            liveCurrencyData = res;
                            window.renderCurrencyRates();
                        } else if (box) {
                            box.textContent = (res && res.error) ? res.error : I18N.fxErr;
                        }
                    });
            };

            window.renderCurrencyRates = function() {
                var box = document.getElementById('liveCurrencyBox');
                if (!box || !liveCurrencyData) return;
                var yen = parseFloat((document.getElementById('fxAmountYen') || {}).value || '10000') || 10000;
                box.innerHTML = '<div class="chips">' +
                    '<span class="chip">USD: $' + (yen * liveCurrencyData.usd).toFixed(2) + '</span>' +
                    '<span class="chip">EUR: EUR ' + (yen * liveCurrencyData.eur).toFixed(2) + '</span>' +
                    '<span class="chip">KRW: KRW ' + Math.round(yen * liveCurrencyData.krw).toLocaleString() + '</span>' +
                    '<span class="chip">TWD: NT$' + (yen * liveCurrencyData.twd).toFixed(1) + '</span>' +
                    '</div><div class="meta" style="margin-top:6px;">' + escapeHtml(I18N.fxDatePrefix) + escapeHtml(liveCurrencyData.date) + '</div>';
            };

            window.loadNearbyPois = function() {
                var q = (document.getElementById('poiQueryInput') || {}).value || '';
                var cat = (document.getElementById('poiCatSelect') || {}).value || 'all';
                var box = document.getElementById('livePoisBox');
                if (box) box.innerHTML = '<p class="empty">' + escapeHtml(I18N.poiLoading) + '</p>';
                fetch('/api/live-pois?query=' + encodeURIComponent(q) + '&category=' + encodeURIComponent(cat))
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box) return;
                        if (!res.ok || !res.pois || res.pois.length === 0) {
                            box.innerHTML = '<p class="empty">' + escapeHtml(I18N.poiEmpty) + '</p>';
                            return;
                        }
                        lastPois = res.pois.slice(0, 12);
                        lastPoiArea = q;
                        box.innerHTML = lastPois.map(function(p, idx) {
                            return '<div class="sub-card"><div class="row-title">' + escapeHtml(p.name) + '</div><div class="meta">' + escapeHtml(p.category) + ' ' + escapeHtml(p.note || '') + '</div><button type="button" class="chip-btn" onclick="addPoiToWish(' + idx + ')">' + escapeHtml(I18N.poiAddBtn) + '</button></div>';
                        }).join('');
                    });
            };
            window.addPoiToWish = function(idx) {
                var p = lastPois[idx];
                if (!p) return;
                window.apiAction('/api/add-wish', I18N.poiAddedToast, { name: p.name, category: p.category, area: lastPoiArea });
            };

            // Shinkansen Seats
            function initShinkansenSeats() {
                var grid = document.getElementById('shinkansenSeatGrid');
                if (!grid) return;
                try {
                    seatAssignments = JSON.parse(grid.getAttribute('data-seats') || '{}');
                } catch (e) { seatAssignments = {}; }
                if (!activeSeatMember) {
                    activeSeatMember = grid.getAttribute('data-first-member') || I18N.defaultSeatMember;
                }
                renderShinkansenGrid();
            }

            window.selectShinkansenCar = function(carNum, type, note, badges, btn) {
                activeShinkansenCar = carNum;
                document.querySelectorAll('.car-btn').forEach(function(b) { b.classList.remove('active'); });
                if (btn) btn.classList.add('active');
                var box = document.getElementById('carInfoBox');
                if (box) {
                    box.innerHTML = '<strong>' + escapeHtml(fmt(I18N.carNumFmt, { n: Number(carNum) })) + ' (' + escapeHtml(type) + ')</strong><br/><span class="meta">' + escapeHtml(I18N.carEquipPrefix) + escapeHtml(badges) + ' — ' + escapeHtml(note) + '</span>';
                }
                renderShinkansenGrid();
            };

            window.selectSeatAssignee = function(name, btn) {
                activeSeatMember = name;
                document.querySelectorAll('.seat-member-btn').forEach(function(b) { b.classList.remove('active'); });
                if (btn) btn.classList.add('active');
            };

            function renderShinkansenGrid() {
                var grid = document.getElementById('shinkansenSeatGrid');
                if (!grid) return;
                var cols = ['A', 'B', 'C', '|', 'D', 'E'];
                var html = '';
                for (var r = 1; r <= 5; r++) {
                    html += '<div class="seat-row">';
                    cols.forEach(function(col) {
                        if (col === '|') {
                            html += '<div class="aisle-mark">' + r + escapeHtml(I18N.rowLabelSuffix) + '</div>';
                        } else {
                            var key = activeShinkansenCar + I18N.carSeatKeySuffix + r + col;
                            var altKey1 = activeShinkansenCar + '_' + r + col;
                            var altKey2 = activeShinkansenCar + '\u53F7\u8ECA-' + r + col;
                            var occupant = seatAssignments[key] || seatAssignments[altKey1] || seatAssignments[altKey2] || '';
                            var cls = occupant ? 'seat-btn occupied' : 'seat-btn';
                            var label = r + col + (occupant ? ('<br/><small>' + escapeHtml(occupant) + '</small>') : '<br/><small>' + escapeHtml(I18N.emptySeatLabel) + '</small>');
                            html += '<button type="button" class="' + cls + '" onclick="toggleSeat(\'' + escapeHtml(key) + '\')">' + label + '</button>';
                        }
                    });
                    html += '</div>';
                }
                grid.innerHTML = html;
            }

            window.toggleSeat = function(seatKey) {
                var m = String(seatKey || '').match(/(\d+[A-E])$/);
                var suffix = m ? m[1] : '';
                var altKey1 = suffix ? (activeShinkansenCar + '_' + suffix) : '';
                var altKey2 = suffix ? (activeShinkansenCar + '\u53F7\u8ECA-' + suffix) : '';
                var curOcc = seatAssignments[seatKey] || (altKey1 ? seatAssignments[altKey1] : '') || (altKey2 ? seatAssignments[altKey2] : '') || '';
                if (!activeSeatMember || curOcc === activeSeatMember) {
                    delete seatAssignments[seatKey];
                    if (altKey1) delete seatAssignments[altKey1];
                    if (altKey2) delete seatAssignments[altKey2];
                } else {
                    seatAssignments[seatKey] = activeSeatMember;
                    if (altKey1 && altKey1 !== seatKey) delete seatAssignments[altKey1];
                    if (altKey2 && altKey2 !== seatKey) delete seatAssignments[altKey2];
                }
                renderShinkansenGrid();
                window.apiAction('/api/save-shinkansen-seats', I18N.seatsSaved, { seats: seatAssignments });
            };

            // Height Ride Checker
            window.updateRideHeights = function(val) {
                var h = parseInt(val || '105', 10);
                var lbl = document.getElementById('heightValueLabel');
                if (lbl) lbl.textContent = String(h);
                document.querySelectorAll('.ride-card').forEach(function(card) {
                    var solo = parseInt(card.getAttribute('data-solo') || '0', 10);
                    var adult = parseInt(card.getAttribute('data-adult') || '0', 10);
                    var badge = card.querySelector('.ride-status');
                    if (!badge) return;
                    if (h >= solo) {
                        badge.textContent = I18N.rideSoloBadge;
                        badge.style.color = '#10b981';
                    } else if (h >= adult) {
                        badge.textContent = I18N.rideAdultBadge;
                        badge.style.color = '#f59e0b';
                    } else {
                        badge.textContent = fmt(I18N.rideNoBadgeFmt, { h: adult });
                        badge.style.color = '#ef4444';
                    }
                });
            };

            // Allergen Filter
            window.toggleAllergenFilter = function(allergen, btn) {
                if (excludedAllergens[allergen]) {
                    delete excludedAllergens[allergen];
                    if (btn) btn.classList.remove('active');
                } else {
                    excludedAllergens[allergen] = true;
                    if (btn) btn.classList.add('active');
                }
                var activeList = Object.keys(excludedAllergens);
                document.querySelectorAll('.gourmet-card').forEach(function(card) {
                    var cardAllergens = (card.getAttribute('data-allergens') || '').split(',');
                    var conflict = activeList.some(function(a) { return cardAllergens.indexOf(a) !== -1; });
                    card.style.display = conflict ? 'none' : '';
                });
            };

            // Crowd Radar & SOS
            function drawCrowdRadar(userLatLon) {
                var canvas = document.getElementById('crowdRadarCanvas');
                if (!canvas) return;
                var ctx = canvas.getContext('2d');
                var w = canvas.width, h = canvas.height, cx = w / 2, cy = h / 2;
                ctx.clearRect(0, 0, w, h);
                ctx.fillStyle = '#071324';
                ctx.fillRect(0, 0, w, h);
                ctx.strokeStyle = 'rgba(16,185,129,0.35)';
                ctx.lineWidth = 1.5;
                [42, 84, 126].forEach(function(r) {
                    ctx.beginPath(); ctx.arc(cx, cy, r, 0, Math.PI * 2); ctx.stroke();
                });
                ctx.beginPath(); ctx.moveTo(cx, 12); ctx.lineTo(cx, h - 12); ctx.moveTo(12, cy); ctx.lineTo(w - 12, cy); ctx.stroke();

                var spots = [];
                try { spots = JSON.parse(canvas.getAttribute('data-spots') || '[]'); } catch (e) {}
                var fallbackLat = spots.length > 0 && typeof spots[0].lat === 'number' ? spots[0].lat : 35.6812;
                var fallbackLon = spots.length > 0 && typeof spots[0].lon === 'number' ? spots[0].lon : 139.7671;
                var myLat = userLatLon ? userLatLon.lat : fallbackLat;
                var myLon = userLatLon ? userLatLon.lon : fallbackLon;
                spots.forEach(function(sp) {
                    var dLat = (sp.lat - myLat) * 111.0;
                    var dLon = (sp.lon - myLon) * 91.0;
                    var px = cx + Math.max(-130, Math.min(130, dLon * 45));
                    var py = cy - Math.max(-130, Math.min(130, dLat * 45));
                    ctx.fillStyle = '#f59e0b';
                    ctx.beginPath(); ctx.arc(px, py, 6, 0, Math.PI * 2); ctx.fill();
                    ctx.fillStyle = '#e2e8f0';
                    ctx.font = '10px sans-serif';
                    ctx.fillText(sp.name.slice(0, 7), px + 8, py + 4);
                });
                ctx.fillStyle = '#38bdf8';
                ctx.beginPath(); ctx.arc(cx, cy, 7, 0, Math.PI * 2); ctx.fill();
            }

            window.startCrowdRadar = function() {
                var st = document.getElementById('crowdRadarStatus');
                if (!navigator.geolocation) {
                    drawCrowdRadar(null);
                    if (st) st.textContent = I18N.geoUnsupported;
                    return;
                }
                navigator.geolocation.getCurrentPosition(function(pos) {
                    drawCrowdRadar({ lat: pos.coords.latitude, lon: pos.coords.longitude });
                    if (st) st.textContent = fmt(I18N.geoOkFmt, { v: pos.coords.latitude.toFixed(4) + ', ' + pos.coords.longitude.toFixed(4) });
                }, function() {
                    drawCrowdRadar(null);
                    if (st) st.textContent = I18N.geoFallback;
                });
            };

            window.toggleSosWhistle = function() {
                var btn = document.getElementById('sosWhistleBtn');
                if (sosAudioCtx) {
                    clearInterval(sosTimer);
                    try { sosOsc.stop(); sosAudioCtx.close(); } catch (e) {}
                    sosAudioCtx = null; sosOsc = null;
                    if (btn) btn.textContent = I18N.sosStartBtn;
                    return;
                }
                try {
                    var AC = window.AudioContext || window.webkitAudioContext;
                    sosAudioCtx = new AC();
                    sosOsc = sosAudioCtx.createOscillator();
                    var gain = sosAudioCtx.createGain();
                    gain.gain.value = 0.28;
                    sosOsc.type = 'sawtooth';
                    sosOsc.frequency.value = 2900;
                    sosOsc.connect(gain);
                    gain.connect(sosAudioCtx.destination);
                    sosOsc.start();
                    var high = true;
                    sosTimer = setInterval(function() {
                        high = !high;
                        if (sosOsc) sosOsc.frequency.value = high ? 3300 : 2650;
                    }, 220);
                    if (btn) btn.textContent = I18N.sosStopBtn;
                } catch (e) { showToast(I18N.sosAudioErr); }
            };

            window.toggleSosStrobe = function() {
                sosStrobeOn = !sosStrobeOn;
                document.body.classList.toggle('strobe-flash', sosStrobeOn);
            };

            // Onsen 15m Timer
            function updateTimerText() {
                var el = document.getElementById('onsenTimerDisplay');
                if (!el) return;
                var m = String(Math.floor(onsenRemaining / 60)).padStart(2, '0');
                var s = String(onsenRemaining % 60).padStart(2, '0');
                el.textContent = m + ':' + s;
            }
            window.startOnsenTimer = function() {
                if (onsenInterval) return;
                onsenInterval = setInterval(function() {
                    if (onsenRemaining > 0) {
                        onsenRemaining -= 1;
                        updateTimerText();
                    } else {
                        window.resetOnsenTimer();
                        showToast(I18N.onsenDoneToast);
                    }
                }, 1000);
            };
            window.resetOnsenTimer = function() {
                clearInterval(onsenInterval);
                onsenInterval = null;
                onsenRemaining = 900;
                updateTimerText();
            };

            // Taxi Quotes
            var lastTaxiQuotes = [];
            window.loadTaxiQuotes = function() {
                var o = (document.getElementById('taxiOriginInput') || {}).value || I18N.defaultOrigin;
                var d = (document.getElementById('taxiDestInput') || {}).value || I18N.defaultDest;
                var km = (document.getElementById('taxiKmInput') || {}).value || '4.5';
                var cs = (document.getElementById('taxiChildSeat') || {}).checked ? '1' : '0';
                var box = document.getElementById('taxiQuotesBox');
                if (box) box.innerHTML = '<p class="empty">' + escapeHtml(I18N.taxiLoading) + '</p>';
                fetch('/api/taxi-quotes?origin=' + encodeURIComponent(o) + '&dest=' + encodeURIComponent(d) + '&km=' + encodeURIComponent(km) + '&childSeat=' + cs)
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box || !res.ok) return;
                        lastTaxiQuotes = res.quotes || [];
                        box.innerHTML = lastTaxiQuotes.map(function(q, i) {
                            var safeUrl = escapeHtml(safeExternalUrl(q.webFallbackUrl));
                            return '<div class="sub-card"><div style="display:flex;justify-content:space-between;"><div class="row-title">' + escapeHtml(q.displayName) + '</div><span class="badge-count">' + escapeHtml(I18N.taxiFarePrefix) + Number(q.estimatedFareJpy || 0).toLocaleString() + '</span></div><div class="meta">' + escapeHtml(q.vehicleType) + ' | ' + escapeHtml(fmt(I18N.taxiEtaFmt, { m: Number(q.estimatedMinutes || 0) })) + '</div><div class="row-note">' + escapeHtml(q.areaNote) + '</div><div style="display:flex;gap:6px;flex-wrap:wrap;"><a class="chip-btn" href="' + safeUrl + '" target="_blank" rel="noopener noreferrer">' + escapeHtml(I18N.taxiSiteBtn) + '</a><button type="button" class="primary-btn" onclick="recordTaxiQuote(' + i + ')">' + escapeHtml(I18N.taxiSaveBtn) + '</button></div></div>';
                        }).join('');
                    });
            };
            window.recordTaxiQuote = function(idx) {
                var q = lastTaxiQuotes[idx];
                if (!q) return;
                var o = (document.getElementById('taxiOriginInput') || {}).value || I18N.defaultOrigin;
                var d = (document.getElementById('taxiDestInput') || {}).value || I18N.defaultDest;
                var cs = (document.getElementById('taxiChildSeat') || {}).checked;
                window.apiAction('/api/record-taxi', I18N.taxiSavedToast, {
                    provider: q.providerId, origin: o, dest: d,
                    fare: q.estimatedFareJpy, minutes: q.estimatedMinutes,
                    vehicleType: q.vehicleType, childSeat: cs, webUrl: q.webFallbackUrl
                });
            };

            // Photo Upload with Canvas Resizer
            function compressFileToDataUrl(file, maxDim, cb) {
                var reader = new FileReader();
                reader.onload = function(ev) {
                    var img = new Image();
                    img.onload = function() {
                        var scale = Math.min(1, maxDim / Math.max(img.width, img.height));
                        var c = document.createElement('canvas');
                        c.width = Math.round(img.width * scale);
                        c.height = Math.round(img.height * scale);
                        c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
                        cb(c.toDataURL('image/jpeg', 0.80));
                    };
                    img.src = ev.target.result;
                };
                reader.readAsDataURL(file);
            }

            window.uploadPhotoFile = function() {
                var inp = document.getElementById('photoUploadInput');
                if (!inp || !inp.files || !inp.files[0]) {
                    showToast(I18N.photoMissing);
                    return;
                }
                compressFileToDataUrl(inp.files[0], 960, function(dataUrl) {
                    window.apiAction('/api/add-photo', I18N.photoAdded, { photoUri: dataUrl });
                });
            };

            // Share Code & JSON Import
            window.exportShareCode = function(allMode) {
                fetch('/api/export-sharecode?all=' + allMode)
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!res.ok) { showToast(res.error || I18N.genFail); return; }
                        var box = document.getElementById('shareCodePayloadBox');
                        if (box) box.value = res.code;
                        window.copyText(res.code);
                    });
            };
            window.importSharePayload = function() {
                var box = document.getElementById('shareCodePayloadBox');
                var payload = box ? box.value.trim() : '';
                if (!payload) { showToast(I18N.importEmpty); return; }
                window.apiAction('/api/import-sharecode', I18N.importedToast, { payload: payload });
            };
            window.importJsonFile = function(input) {
                if (!input.files || !input.files[0]) return;
                var r = new FileReader();
                r.onload = function(e) {
                    var box = document.getElementById('shareCodePayloadBox');
                    if (box) box.value = e.target.result;
                    window.importSharePayload();
                };
                r.readAsText(input.files[0]);
            };

            // Gemini AI Concierge
            window.sendAiPrompt = function() {
                var promptEl = document.getElementById('aiPromptInput');
                var photoEl = document.getElementById('aiPhotoInput');
                var feed = document.getElementById('aiChatFeed');
                var propsBox = document.getElementById('aiProposalsBox');
                var prompt = promptEl ? promptEl.value.trim() : '';
                var hasFile = photoEl && photoEl.files && photoEl.files[0];
                if (!prompt && !hasFile) { showToast(I18N.aiPromptMissing); return; }

                var thinkingId = 'ai-thinking-' + Date.now();
                if (feed) {
                    feed.innerHTML += '<div class="chat-bubble"><strong>' + escapeHtml(I18N.aiYou) + '</strong><span>' + escapeHtml(prompt || I18N.aiPhotoAlt) + '</span></div>';
                    feed.innerHTML += '<div id="' + thinkingId + '" class="chat-bubble"><strong>' + escapeHtml(I18N.aiGuide) + '</strong><span class="meta">' + escapeHtml(I18N.aiThinking) + '</span></div>';
                    feed.scrollTop = feed.scrollHeight;
                }
                if (promptEl) promptEl.value = '';

                function dispatch(base64Img) {
                    fetch('/api/ai-chat', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ prompt: prompt, imageBase64: base64Img || '' })
                    })
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        var th = document.getElementById(thinkingId);
                        if (th && th.parentNode) th.parentNode.removeChild(th);
                        if (!res.ok) {
                            if (feed) feed.innerHTML += '<div class="chat-bubble"><strong>' + escapeHtml(I18N.aiSystem) + '</strong><span>' + escapeHtml(res.error || I18N.aiErr) + '</span></div>';
                            return;
                        }
                        if (feed) {
                            feed.innerHTML += '<div class="chat-bubble"><strong>' + escapeHtml(I18N.aiGuide) + '</strong><span style="white-space:pre-wrap;">' + escapeHtml(res.displayText) + '</span></div>';
                            feed.scrollTop = feed.scrollHeight;
                        }
                        lastAiProposals = res.proposals || [];
                        if (propsBox && lastAiProposals.length > 0) {
                            var listHtml = lastAiProposals.map(function(p) {
                                return '<span class="chip">' + escapeHtml(p.type) + ': ' + escapeHtml(p.title) + '</span>';
                            }).join('');
                            propsBox.innerHTML = '<div class="settlement-box"><div style="font-weight:800;margin-bottom:6px;">' + escapeHtml(fmt(I18N.aiProposalHeaderFmt, { n: lastAiProposals.length })) + '</div><div class="chips" style="margin-bottom:8px;">' + listHtml + '</div><button type="button" class="primary-btn" onclick="applyAiProposals()">' + escapeHtml(I18N.aiApplyBtn) + '</button></div>';
                        }
                    })
                    .catch(function() {
                        var th = document.getElementById(thinkingId);
                        if (th && th.parentNode) th.parentNode.removeChild(th);
                        if (feed) feed.innerHTML += '<div class="chat-bubble"><strong>' + escapeHtml(I18N.aiSystem) + '</strong><span>' + escapeHtml(I18N.aiNetErr) + '</span></div>';
                    });
                }

                if (hasFile) {
                    compressFileToDataUrl(photoEl.files[0], 800, function(dataUrl) {
                        var idx = dataUrl.indexOf(',');
                        dispatch(idx >= 0 ? dataUrl.slice(idx + 1) : dataUrl);
                    });
                } else {
                    dispatch('');
                }
            };

            window.applyAiProposals = function() {
                if (!lastAiProposals || lastAiProposals.length === 0) return;
                window.apiAction('/api/ai-apply-proposals', I18N.aiAppliedToast, { proposals: lastAiProposals }).then(function() {
                    lastAiProposals = [];
                    var b = document.getElementById('aiProposalsBox');
                    if (b) b.innerHTML = '';
                });
            };

            // Shiori Print & AI Code Studio
            var shioriState = {
                template: 'magazine_a4',
                mode: 'TEMPLATE',
                html: '',
                savedEditions: []
            };

            function renderShioriPreview(html, statsLabel) {
                shioriState.html = html || '';
                var frame = document.getElementById('shioriStudioFrame');
                if (frame) frame.srcdoc = shioriState.html;
                var ed = document.getElementById('shioriCodeEditor');
                if (ed) ed.value = shioriState.html;
                var badge = document.getElementById('shioriCodeStatsBadge');
                if (badge && statsLabel) badge.textContent = statsLabel;
            }

            window.openShioriStudio = function(aiMode) {
                window.openModal('modalShioriStudio');
                window.switchShioriStudioTab(aiMode ? 'ai' : 'template');
                if (!shioriState.html) {
                    window.refreshShioriTemplatePreview();
                }
                window.loadSavedShioriList();
            };

            window.switchShioriStudioTab = function(tab) {
                document.querySelectorAll('[data-shiori-tab]').forEach(function(b) {
                    b.classList.toggle('active', b.getAttribute('data-shiori-tab') === tab);
                });
                var map = { template: 'shioriPaneTemplate', ai: 'shioriPaneAi', saved: 'shioriPaneSaved' };
                Object.keys(map).forEach(function(k) {
                    var el = document.getElementById(map[k]);
                    if (el) el.style.display = (k === tab) ? '' : 'none';
                });
                if (tab === 'saved') window.loadSavedShioriList();
            };

            window.selectShioriTemplate = function(id, accentHex, btn) {
                shioriState.template = id;
                shioriState.mode = 'TEMPLATE';
                document.querySelectorAll('.shiori-tpl-btn').forEach(function(b) { b.classList.remove('active'); });
                if (btn) btn.classList.add('active');
                var acc = document.getElementById('shioriAccentInput');
                if (acc && accentHex) acc.value = accentHex;
                window.refreshShioriTemplatePreview();
            };

            window.selectAiStylePreset = function(btn) {
                document.querySelectorAll('.shiori-ai-preset-btn').forEach(function(b) { b.classList.remove('active'); });
                if (btn) btn.classList.add('active');
                var promptVal = btn ? (btn.getAttribute('data-prompt') || '') : '';
                var ta = document.getElementById('shioriAiPrompt');
                if (ta) ta.value = promptVal;
            };

            window.refreshShioriTemplatePreview = function() {
                var title = (document.getElementById('shioriCoverTitle') || {}).value || '';
                var paper = (document.getElementById('shioriPaperSelect') || {}).value || 'a4_portrait';
                var accent = (document.getElementById('shioriAccentInput') || {}).value || '#4F46E5';
                var inkSaver = (document.getElementById('shioriInkSaverCheck') || {}).checked ? '1' : '0';
                var url = '/api/shiori-booklet?template=' + encodeURIComponent(shioriState.template) +
                    '&paper=' + encodeURIComponent(paper) +
                    '&accent=' + encodeURIComponent(accent) +
                    '&inkSaver=' + inkSaver +
                    '&title=' + encodeURIComponent(title);
                fetch(url, { cache: 'no-store' })
                    .then(function(r) { return r.text(); })
                    .then(function(html) {
                        shioriState.mode = 'TEMPLATE';
                        renderShioriPreview(html, fmt(I18N.shioriTplStatsFmt, { n: html.length }));
                    })
                    .catch(function() { showToast(I18N.shioriPreviewErr); });
            };

            window.generateAiShioriWeb = function() {
                var prompt = (document.getElementById('shioriAiPrompt') || {}).value || '';
                var paper = (document.getElementById('shioriPaperSelect') || {}).value || 'a4_portrait';
                var inkSaver = (document.getElementById('shioriInkSaverCheck') || {}).checked;
                var st = document.getElementById('shioriAiStatus');
                var btn = document.getElementById('shioriAiGenBtn');
                if (btn) btn.disabled = true;
                if (st) st.textContent = I18N.shioriGenBusy;
                fetch('/api/ai-generate-shiori', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ stylePrompt: prompt, paper: paper, inkSaver: inkSaver })
                })
                .then(function(r) { return r.json(); })
                .then(function(res) {
                    if (!res || !res.ok) {
                        if (st) st.textContent = (res && res.error) ? res.error : I18N.shioriPreviewErr;
                        return;
                    }
                    shioriState.mode = 'AI_CODED';
                    var info = res.stats ? fmt(I18N.shioriAiStatsFmt, { l: res.stats.lines, s: res.stats.svgs }) : I18N.shioriBadgeAi;
                    renderShioriPreview(res.html, info);
                    if (st) st.textContent = res.summary || I18N.shioriGenDone;
                    showToast(I18N.shioriGenDone);
                })
                .catch(function() { if (st) st.textContent = I18N.networkErr; })
                .finally(function() { if (btn) btn.disabled = false; });
            };

            window.refineAiShioriWeb = function() {
                var refine = (document.getElementById('shioriAiRefineInput') || {}).value || '';
                if (!refine.trim()) { showToast(I18N.shioriRefineMissing); return; }
                if (!shioriState.html) { showToast(I18N.shioriNoPreview); return; }
                var st = document.getElementById('shioriAiStatus');
                var btn = document.getElementById('shioriAiRefineBtn');
                if (btn) btn.disabled = true;
                if (st) st.textContent = I18N.shioriRefineBusy;
                fetch('/api/ai-refine-shiori', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ currentHtml: shioriState.html, refinementPrompt: refine })
                })
                .then(function(r) { return r.json(); })
                .then(function(res) {
                    if (!res || !res.ok) {
                        if (st) st.textContent = (res && res.error) ? res.error : I18N.shioriPreviewErr;
                        return;
                    }
                    shioriState.mode = 'AI_CODED';
                    var info = res.stats ? fmt(I18N.shioriRefineStatsFmt, { l: res.stats.lines, s: res.stats.svgs }) : I18N.shioriBadgeAi;
                    renderShioriPreview(res.html, info);
                    if (st) st.textContent = res.summary || I18N.shioriRefineDone;
                    showToast(I18N.shioriRefineDone);
                })
                .catch(function() { if (st) st.textContent = I18N.networkErr; })
                .finally(function() { if (btn) btn.disabled = false; });
            };

            window.toggleShioriCodeEditor = function() {
                var wrap = document.getElementById('shioriCodeEditorWrap');
                if (!wrap) return;
                wrap.style.display = (wrap.style.display === 'none' || !wrap.style.display) ? 'block' : 'none';
            };

            window.applyShioriCodeEdit = function() {
                var ed = document.getElementById('shioriCodeEditor');
                if (!ed) return;
                renderShioriPreview(ed.value, fmt(I18N.shioriCodeEditedFmt, { n: ed.value.length }));
                showToast(I18N.shioriCodeApplied);
            };

            window.printShioriBooklet = function() {
                if (!shioriState.html) { showToast(I18N.shioriPrintEmpty); return; }
                var printFrame = document.createElement('iframe');
                printFrame.style.position = 'fixed';
                printFrame.style.right = '0';
                printFrame.style.bottom = '0';
                printFrame.style.width = '0';
                printFrame.style.height = '0';
                printFrame.style.border = '0';
                printFrame.setAttribute('sandbox', 'allow-modals allow-same-origin');
                document.body.appendChild(printFrame);
                printFrame.onload = function() {
                    try {
                        printFrame.contentWindow.focus();
                        printFrame.contentWindow.print();
                    } catch (e) {
                        showToast(I18N.shioriPrintErr);
                    }
                    setTimeout(function() {
                        if (printFrame.parentNode) printFrame.parentNode.removeChild(printFrame);
                    }, 1500);
                };
                printFrame.srcdoc = shioriState.html;
            };

            window.downloadShioriHtml = function() {
                if (!shioriState.html) { showToast(I18N.shioriPrintEmpty); return; }
                var blob = new Blob([shioriState.html], { type: 'text/html;charset=utf-8' });
                var url = URL.createObjectURL(blob);
                var a = document.createElement('a');
                a.href = url;
                a.download = 'travel_shiori.html';
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                setTimeout(function() { URL.revokeObjectURL(url); }, 1000);
                showToast(I18N.shioriDlDone);
            };

            window.loadSavedShioriList = function() {
                var box = document.getElementById('shioriSavedList');
                fetch('/api/saved-shiori', { cache: 'no-store' })
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box) return;
                        var list = (res && res.editions) ? res.editions : [];
                        shioriState.savedEditions = list;
                        if (list.length === 0) {
                            box.innerHTML = '<p class="empty">' + escapeHtml(I18N.shioriSavedEmpty) + '</p>';
                            return;
                        }
                        box.innerHTML = list.map(function(ed) {
                            var badge = ed.mode === 'AI_CODED' ? I18N.shioriBadgeAi : I18N.shioriBadgeTpl;
                            return '<div class="glass-row"><span class="time-pill">' + escapeHtml(badge) + '</span><div class="row-body"><div class="row-title">' + escapeHtml(ed.title) + '</div><div class="row-note">' + escapeHtml(ed.stylePrompt || I18N.shioriDefaultPromptLabel) + '</div></div><button type="button" class="chip-btn" onclick="openSavedShioriEdition(\'' + escapeHtml(ed.id) + '\')">' + escapeHtml(I18N.shioriOpenBtn) + '</button><button type="button" class="del-btn" onclick="deleteSavedShiori(\'' + escapeHtml(ed.id) + '\')">' + escapeHtml(I18N.shioriDeleteBtn) + '</button></div>';
                        }).join('');
                    })
                    .catch(function() {});
            };

            window.openSavedShioriEdition = function(id) {
                var found = shioriState.savedEditions.find(function(e) { return e.id === id; });
                if (!found) return;
                shioriState.mode = found.mode || 'TEMPLATE';
                renderShioriPreview(found.htmlContent, I18N.shioriLoadedBadgePrefix + found.title);
                showToast(fmt(I18N.shioriLoadedToastFmt, { t: found.title }));
            };

            window.saveCurrentShiori = function() {
                if (!shioriState.html) { showToast(I18N.shioriSaveFirst); return; }
                var title = (document.getElementById('shioriCoverTitle') || {}).value || I18N.shioriDefaultTitle;
                var prompt = (document.getElementById('shioriAiPrompt') || {}).value || '';
                window.apiAction('/api/save-shiori', I18N.shioriSavedToast, {
                    title: title,
                    mode: shioriState.mode,
                    stylePrompt: prompt,
                    html: shioriState.html
                }).then(function() { window.loadSavedShioriList(); });
            };

            window.deleteSavedShiori = function(id) {
                window.apiAction('/api/delete-shiori?id=' + encodeURIComponent(id), I18N.shioriDeletedToast)
                    .then(function() { window.loadSavedShioriList(); });
            };

            // Wikipedia & Speech Synthesis
            window.loadLiveWiki = function() {
                var q = (document.getElementById('wikiQueryInput') || {}).value || '';
                var box = document.getElementById('liveWikiBox');
                if (box) box.textContent = I18N.wikiLoading;
                fetch('/api/live-wiki?query=' + encodeURIComponent(q))
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box) return;
                        if (!res.ok) { box.textContent = res.error || I18N.wikiMissing; return; }
                        lastWikiExtract = (res.title || '') + '. ' + (res.extract || '');
                        var safeWikiUrl = escapeHtml(safeExternalUrl(res.pageUrl));
                        box.innerHTML = '<div class="sub-card"><div class="row-title">' + escapeHtml(res.title) + '</div><p class="meta">' + escapeHtml(res.extract) + '</p><a class="chip-btn" href="' + safeWikiUrl + '" target="_blank" rel="noopener noreferrer">' + escapeHtml(I18N.wikiOpenBtn) + '</a></div>';
                    });
            };
            window.speakWikiText = function() {
                if (!lastWikiExtract) { showToast(I18N.wikiFetchFirst); return; }
                if (!window.speechSynthesis) { showToast(I18N.wikiNoSpeech); return; }
                window.speechSynthesis.cancel();
                var u = new SpeechSynthesisUtterance(lastWikiExtract);
                u.lang = I18N.langTag || 'en';
                window.speechSynthesis.speak(u);
            };
            window.stopSpeakWiki = function() {
                if (window.speechSynthesis) window.speechSynthesis.cancel();
            };

            // VR 360 Panorama
            var vrYaw = 0;
            var vrStereo = false;
            var vrDrag = false;
            var vrLastX = 0;
            window.toggleVrStereo = function() {
                vrStereo = !vrStereo;
                var b = document.getElementById('vrStereoBtn');
                if (b) b.classList.toggle('active', vrStereo);
                drawVrPanorama();
            };
            function drawVrPanorama() {
                var c = document.getElementById('vrPanoramaCanvas');
                if (!c) return;
                if (!c.dataset.bound) {
                    c.dataset.bound = '1';
                    c.addEventListener('pointerdown', function(e) { vrDrag = true; vrLastX = e.clientX; });
                    window.addEventListener('pointerup', function() { vrDrag = false; });
                    window.addEventListener('pointermove', function(e) {
                        if (!vrDrag) return;
                        vrYaw += (e.clientX - vrLastX) * 0.8;
                        vrLastX = e.clientX;
                        drawVrPanorama();
                    });
                }
                var ctx = c.getContext('2d');
                var panes = vrStereo ? 2 : 1;
                var pw = c.width / panes;
                for (var p = 0; p < panes; p++) {
                    ctx.save();
                    ctx.beginPath(); ctx.rect(p * pw, 0, pw, c.height); ctx.clip();
                    var g = ctx.createLinearGradient(0, 0, 0, c.height);
                    g.addColorStop(0, '#090d24'); g.addColorStop(0.55, '#4338ca'); g.addColorStop(1, '#f472b6');
                    ctx.fillStyle = g;
                    ctx.fillRect(p * pw, 0, pw, c.height);
                    for (var i = 0; i < 18; i++) {
                        var sx = (p * pw) + (((i * 97 + vrYaw) % (pw + 40)) + pw + 40) % (pw + 40) - 20;
                        var sy = 25 + (i * 41) % 90;
                        ctx.fillStyle = '#ffffff';
                        ctx.fillRect(sx, sy, 2.5, 2.5);
                    }
                    ctx.fillStyle = '#1e1b4b';
                    ctx.beginPath();
                    ctx.moveTo(p * pw, c.height);
                    for (var x = 0; x <= pw; x += 28) {
                        var my = c.height - 60 - Math.abs(Math.sin((x - vrYaw) * 0.014)) * 58;
                        ctx.lineTo(p * pw + x, my);
                    }
                    ctx.lineTo(p * pw + pw, c.height);
                    ctx.closePath(); ctx.fill();
                    ctx.restore();
                }
            }

            // Driver HUD & Live Sky
            window.startDriverHud = function() {
                if (!navigator.geolocation) { showToast(I18N.hudNoGps); return; }
                if (hudWatchId !== null) navigator.geolocation.clearWatch(hudWatchId);
                hudWatchId = navigator.geolocation.watchPosition(function(pos) {
                    var spd = pos.coords.speed ? Math.round(pos.coords.speed * 3.6) : 0;
                    var elS = document.getElementById('hudSpeed');
                    var elC = document.getElementById('hudCoords');
                    if (elS) elS.textContent = String(spd);
                    if (elC) elC.textContent = I18N.latLabel + ' ' + pos.coords.latitude.toFixed(4) + ' / ' + I18N.lonLabel + ' ' + pos.coords.longitude.toFixed(4);
                });
            };
            window.loadLiveSky = function() {
                var box = document.getElementById('liveSkyBox');
                if (box) box.textContent = I18N.skyLoading;
                fetch('/api/live-sky')
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box || !res.ok) return;
                        box.innerHTML = '<div class="chips">' +
                            '<span class="chip">' + escapeHtml(I18N.moonAgeLabel) + ' ' + Number(res.moonAgeDays || 0).toFixed(1) + escapeHtml(I18N.dayUnit) + ' (' + escapeHtml(res.phaseName) + ')</span>' +
                            '<span class="chip">' + escapeHtml(I18N.illumLabel) + ' ' + Number(res.illuminationPercent || 0) + '%</span>' +
                            '<span class="chip">' + escapeHtml(I18N.skyScoreLabel) + ' ' + Number(res.stargazingScore || 0) + '/100</span>' +
                            '<span class="chip">' + escapeHtml(I18N.sunriseLabel) + ' ' + escapeHtml(res.sunrise) + ' / ' + escapeHtml(I18N.sunsetLabel) + ' ' + escapeHtml(res.sunset) + '</span>' +
                            (res.batteryPercent !== undefined ? '<span class="chip">' + escapeHtml(I18N.batteryLabel) + ' ' + Number(res.batteryPercent) + '% (' + escapeHtml(res.networkLabel) + ')</span>' : '') +
                            '</div>';
                    });
            };

            // Playable Mini-Games Hub
            window.selectMiniGame = function(kind, btn) {
                document.querySelectorAll('.game-sel-btn').forEach(function(b) { b.classList.remove('active'); });
                if (btn) btn.classList.add('active');
                document.querySelectorAll('.game-panel').forEach(function(p) {
                    p.style.display = (p.id === 'game-panel-' + kind) ? '' : 'none';
                });
                initGameWidgets();
            };

            var bw = { px: 0.15, py: 0.5, ex: 0.82, ey: 0.5, php: 100, ehp: 100, pbed: true, ebed: true, irons: 8, em: 0, shield: 6, atk: 18, end: null, loop: null };
            function bwDraw() {
                var c = document.getElementById('bedwarsCanvas');
                if (!c) return;
                var ctx = c.getContext('2d');
                var W = c.width, H = c.height;
                ctx.fillStyle = '#0f172a'; ctx.fillRect(0, 0, W, H);
                ctx.fillStyle = '#334155'; ctx.fillRect(W * 0.04, H * 0.2, W * 0.22, H * 0.6);
                ctx.fillStyle = '#065f46'; ctx.fillRect(W * 0.40, H * 0.25, W * 0.20, H * 0.5);
                ctx.fillStyle = '#334155'; ctx.fillRect(W * 0.74, H * 0.2, W * 0.22, H * 0.6);
                ctx.fillStyle = 'rgba(226,232,240,0.65)'; ctx.fillRect(W * 0.26, H * 0.45, W * 0.48, H * 0.10);
                if (bw.pbed) { ctx.fillStyle = '#3b82f6'; ctx.fillRect(W * 0.07, H * 0.43, 24, 18); }
                if (bw.ebed) { ctx.fillStyle = '#ef4444'; ctx.fillRect(W * 0.89, H * 0.43, 24, 18); }
                ctx.fillStyle = '#10b981'; ctx.beginPath(); ctx.arc(W * 0.50, H * 0.50, 9, 0, Math.PI * 2); ctx.fill();
                ctx.fillStyle = '#38bdf8'; ctx.beginPath(); ctx.arc(W * bw.px, H * bw.py, 11, 0, Math.PI * 2); ctx.fill();
                if (bw.ehp > 0) { ctx.fillStyle = '#f43f5e'; ctx.beginPath(); ctx.arc(W * bw.ex, H * bw.ey, 11, 0, Math.PI * 2); ctx.fill(); }
                var hud = document.getElementById('bwHudText');
                if (hud) hud.textContent = fmt(I18N.bwHudFmt, { php: bw.php, iron: bw.irons, em: bw.em, sh: bw.shield });
            }
            window.bwMove = function(dx, dy) {
                if (bw.end) return;
                bw.px = Math.max(0.06, Math.min(0.94, bw.px + dx));
                bw.py = Math.max(0.15, Math.min(0.85, bw.py + dy));
                bwDraw();
            };
            window.bwAttack = function() {
                if (bw.end) return;
                var log = document.getElementById('bwLog');
                if (bw.ebed && Math.abs(bw.px - 0.89) < 0.12 && Math.abs(bw.py - 0.5) < 0.25) {
                    bw.ebed = false;
                    if (log) log.textContent = I18N.bwBedBroken;
                } else if (bw.ehp > 0 && Math.abs(bw.px - bw.ex) < 0.16 && Math.abs(bw.py - bw.ey) < 0.24) {
                    bw.ehp = Math.max(0, bw.ehp - bw.atk);
                    if (log) log.textContent = fmt(I18N.bwHitFmt, { atk: bw.atk, ehp: bw.ehp });
                    if (!bw.ebed && bw.ehp <= 0) { bw.end = I18N.bwVictory; if (log) log.textContent = bw.end; }
                } else {
                    if (log) log.textContent = I18N.bwMoveCloser;
                }
                bwDraw();
            };
            window.bwBuy = function(kind) {
                var log = document.getElementById('bwLog');
                if (kind === 'sword' && bw.irons >= 6) { bw.irons -= 6; bw.atk = 30; if (log) log.textContent = I18N.bwSwordOk; }
                else if (kind === 'shield' && bw.em >= 2) { bw.em -= 2; bw.shield += 10; if (log) log.textContent = I18N.bwShieldOk; }
                else if (kind === 'heal' && bw.irons >= 5) { bw.irons -= 5; bw.php = Math.min(100, bw.php + 35); if (log) log.textContent = I18N.bwHealOk; }
                else if (log) log.textContent = I18N.bwNoRes;
                bwDraw();
            };
            window.bwReset = function() {
                bw.px = 0.15; bw.py = 0.5; bw.ex = 0.82; bw.ey = 0.5;
                bw.php = 100; bw.ehp = 100; bw.pbed = true; bw.ebed = true;
                bw.irons = 8; bw.em = 0; bw.shield = 6; bw.atk = 18; bw.end = null;
                bwDraw();
            };

            var quizData = I18N.quizData || [];
            var quizIdx = 0, quizScore = 0, quizFeedback = '';
            function renderQuiz() {
                var box = document.getElementById('quizBox');
                if (!box || !quizData || quizData.length === 0) return;
                var cur = quizData[quizIdx % quizData.length];
                var btns = cur.opts.map(function(o, i) {
                    return '<button type="button" class="chip-btn" style="width:100%;justify-content:flex-start;margin:4px 0;padding:10px;" onclick="answerQuiz(' + i + ')">' + escapeHtml(o) + '</button>';
                }).join('');
                box.innerHTML = '<div class="badge-count">' + escapeHtml(I18N.quizLabel) + ' ' + ((quizIdx % quizData.length) + 1) + ' / ' + quizData.length + ' | ' + escapeHtml(I18N.quizScoreLabel) + ': ' + quizScore + escapeHtml(I18N.quizPtsUnit) + '</div><h3 style="margin:10px 0;">' + escapeHtml(cur.q) + '</h3>' + btns + (quizFeedback ? '<div class="meta" style="margin-top:8px;">' + escapeHtml(quizFeedback) + '</div>' : '');
            }
            window.answerQuiz = function(i) {
                if (!quizData || quizData.length === 0) return;
                var cur = quizData[quizIdx % quizData.length];
                if (i === cur.ans) { quizScore += 100; quizFeedback = I18N.quizCorrect; }
                else { quizFeedback = fmt(I18N.quizWrongFmt, { ans: cur.opts[cur.ans] }); }
                quizIdx = (quizIdx + 1) % quizData.length;
                renderQuiz();
            };

            var puz = [1, 2, 3, 4, 5, 6, 7, 0, 8], puzMoves = 0;
            function renderPuzzle() {
                var grid = document.getElementById('puzzleGrid');
                var st = document.getElementById('puzzleStatus');
                if (!grid) return;
                var solved = puz.join(',') === '1,2,3,4,5,6,7,8,0';
                if (st) st.textContent = fmt(I18N.puzMovesFmt, { n: puzMoves }) + (solved ? I18N.puzSolved : '');
                grid.innerHTML = puz.map(function(v, idx) {
                    var bg = v === 0 ? 'var(--row-bg)' : 'var(--accent-soft)';
                    return '<button type="button" style="height:66px;border-radius:16px;border:1px solid var(--card-border);background:' + bg + ';color:var(--text);font-size:1.25rem;font-weight:900;cursor:pointer;" onclick="tapPuzzle(' + idx + ')">' + (v === 0 ? '' : v) + '</button>';
                }).join('');
            }
            window.tapPuzzle = function(idx) {
                var e = puz.indexOf(0);
                var r1 = Math.floor(idx / 3), c1 = idx % 3, r2 = Math.floor(e / 3), c2 = e % 3;
                if (Math.abs(r1 - r2) + Math.abs(c1 - c2) === 1) {
                    puz[e] = puz[idx]; puz[idx] = 0; puzMoves++; renderPuzzle();
                }
            };
            window.puzzleShuffle = function() {
                puz = [1, 2, 3, 4, 5, 6, 7, 0, 8];
                for (var s = 0; s < 16; s++) {
                    var e = puz.indexOf(0), er = Math.floor(e / 3), ec = e % 3, nb = [];
                    if (er > 0) nb.push((er - 1) * 3 + ec);
                    if (er < 2) nb.push((er + 1) * 3 + ec);
                    if (ec > 0) nb.push(er * 3 + (ec - 1));
                    if (ec < 2) nb.push(er * 3 + (ec + 1));
                    var pick = nb[Math.floor(Math.random() * nb.length)];
                    puz[e] = puz[pick]; puz[pick] = 0;
                }
                puzMoves = 0; renderPuzzle();
            };

            var sg = { coins: 500, rem: 30, roll: 0, msg: I18N.sgInit };
            function renderSugoroku() {
                var box = document.getElementById('sugorokuStatus');
                if (!box) return;
                box.innerHTML = '<div class="badge-count">' + escapeHtml(fmt(I18N.sgHudFmt, { c: sg.coins, r: sg.rem })) + '</div>' + (sg.roll > 0 ? '<p class="meta">' + escapeHtml(fmt(I18N.sgRollFmt, { r: sg.roll })) + '</p>' : '') + '<p><strong>' + escapeHtml(sg.msg) + '</strong></p>';
            }
            window.sugorokuRoll = function() {
                sg.roll = Math.floor(Math.random() * 6) + 1;
                sg.rem = Math.max(0, sg.rem - sg.roll);
                var bonus = sg.roll * 50;
                sg.coins += bonus;
                sg.msg = sg.rem === 0 ? I18N.sgGoal : fmt(I18N.sgStepFmt, { r: sg.roll, b: bonus });
                if (sg.rem === 0) sg.coins += 500;
                renderSugoroku();
            };
            window.sugorokuReset = function() {
                sg = { coins: 500, rem: 30, roll: 0, msg: I18N.sgInit };
                renderSugoroku();
            };

            function initGameWidgets() {
                bwDraw();
                renderQuiz();
                renderPuzzle();
                renderSugoroku();
                if (!bw.loop) {
                    bw.loop = setInterval(function() {
                        if (bw.end) return;
                        var panel = document.getElementById('game-panel-bedwars');
                        if (!panel || panel.style.display === 'none') return;
                        bw.irons += 1;
                        if (Math.abs(bw.px - 0.5) < 0.12 && Math.abs(bw.py - 0.5) < 0.16) bw.em += 1;
                        if (bw.ehp > 0) {
                            var dx = bw.px - bw.ex, dy = bw.py - bw.ey;
                            if (Math.abs(dx) + Math.abs(dy) < 0.35) {
                                bw.ex += dx * 0.1; bw.ey += dy * 0.1;
                                if (Math.abs(dx) < 0.08 && Math.abs(dy) < 0.12) bw.php = Math.max(0, bw.php - 4);
                            }
                        }
                        if (bw.php <= 0) {
                            if (bw.pbed) { bw.php = 100; bw.px = 0.15; bw.py = 0.5; }
                            else { bw.end = I18N.bwDefeat; }
                        }
                        bwDraw();
                    }, 450);
                }
            }

            // Command Palette (Ctrl+K / Cmd+K)
            var CMD_RUNNERS = {
                cmd_print: function() { window.openShioriStudio(false); },
                cmd_ai_shiori: function() { window.openShioriStudio(true); },
                cmd_sort_tl: function() { window.apiAction('/api/sort-timeline', I18N.appliedToast); },
                cmd_rainy: function() { window.apiAction('/api/rainy-reroute', I18N.appliedToast); },
                cmd_crowd: function() { window.jumpToFeature('care', 'crowd_sub'); },
                cmd_wallet: function() { window.jumpToFeature('wallet', 'budget_sub'); },
                cmd_ai_nav: function() { window.switchTab('ai'); },
                cmd_new_plan: function() { window.openModal('modalCreatePlan'); },
                cmd_theme: function() { window.openModal('modalThemeSettings'); },
                cmd_dedup: function() { window.apiAction('/api/deduplicate', I18N.appliedToast); }
            };
            var CMD_BUILTINS = (I18N.cmds || []).map(function(c) {
                return {
                    id: c.id,
                    title: c.title,
                    sub: c.sub,
                    cat: c.cat,
                    kw: c.kw,
                    run: CMD_RUNNERS[c.id] || function() {}
                };
            });
            var lastCmdHits = [];

            window.openCommandPalette = function() {
                window.openModal('modalCommandPalette');
                var inp = document.getElementById('cmdPaletteInput');
                if (inp) {
                    inp.value = '';
                    setTimeout(function() { inp.focus(); }, 40);
                }
                window.renderCommandPalette();
            };

            window.renderCommandPalette = function() {
                var box = document.getElementById('cmdPaletteResults');
                if (!box) return;
                var inp = document.getElementById('cmdPaletteInput');
                var q = (inp ? inp.value : '').trim().toLowerCase();
                var hits = [];

                CMD_BUILTINS.forEach(function(c) {
                    var hay = (c.title + ' ' + c.sub + ' ' + c.kw).toLowerCase();
                    if (!q || hay.indexOf(q) !== -1) {
                        hits.push({ title: c.title, sub: c.sub, cat: c.cat, run: c.run });
                    }
                });

                if (q) {
                    document.querySelectorAll('.searchable').forEach(function(el) {
                        var hay = (el.getAttribute('data-search') || '').toLowerCase();
                        if (hay.indexOf(q) !== -1 && hits.length < 20) {
                            var titleEl = el.querySelector('.row-title');
                            var noteEl = el.querySelector('.row-note');
                            var pane = el.closest ? el.closest('.tab-pane') : null;
                            var tabId = pane && pane.id ? pane.id.replace('tab-', '') : 'home';
                            var tText = titleEl ? titleEl.textContent.trim() : hay.slice(0, 40);
                            var nText = noteEl ? noteEl.textContent.trim() : '';
                            hits.push({
                                title: tText,
                                sub: nText || (I18N.tabPrefix + tabId),
                                cat: I18N.tabCatData,
                                run: (function(tid, node) {
                                    return function() {
                                        window.switchTab(tid);
                                        setTimeout(function() {
                                            if (node && node.scrollIntoView) node.scrollIntoView({ behavior: 'smooth', block: 'center' });
                                        }, 80);
                                    };
                                })(tabId, el)
                            });
                        }
                    });
                }

                lastCmdHits = hits;
                if (hits.length === 0) {
                    box.innerHTML = '<p class="empty">' + escapeHtml(I18N.cmdNoHits) + '</p>';
                    return;
                }
                box.innerHTML = hits.map(function(h, idx) {
                    return '<button type="button" class="cmd-hit-row" onclick="runCommandPaletteItem(' + idx + ')">' +
                        '<div style="flex:1;min-width:0;">' +
                            '<div class="row-title">' + escapeHtml(h.title) + '</div>' +
                            '<div class="row-note">' + escapeHtml(h.sub) + '</div>' +
                        '</div>' +
                        '<span class="chip">' + escapeHtml(h.cat) + '</span>' +
                    '</button>';
                }).join('');
            };

            window.runCommandPaletteItem = function(idx) {
                var item = lastCmdHits[idx];
                window.closeModal('modalCommandPalette');
                if (item && typeof item.run === 'function') item.run();
            };

            // Global Ctrl+K/Cmd+K Command Palette + Escape modal closer + WASD/Arrow Bedwars keyboard controls
            window.addEventListener('keydown', function(e) {
                if ((e.ctrlKey || e.metaKey) && e.key && e.key.toLowerCase() === 'k') {
                    e.preventDefault();
                    window.openCommandPalette();
                    return;
                }
                if (e.key === 'Escape') {
                    document.querySelectorAll('.modal-backdrop.open').forEach(function(m) {
                        if (m.id) window.closeModal(m.id);
                    });
                    return;
                }
                var tag = (e.target && e.target.tagName) ? e.target.tagName.toUpperCase() : '';
                if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
                var bwPanel = document.getElementById('game-panel-bedwars');
                var toolsPane = document.getElementById('tab-tools');
                if (!toolsPane || !toolsPane.classList.contains('active') || !bwPanel || bwPanel.style.display === 'none') return;
                var k = e.key.toLowerCase();
                if (k === 'w' || e.key === 'ArrowUp') { e.preventDefault(); window.bwMove(0, -0.10); }
                else if (k === 's' || e.key === 'ArrowDown') { e.preventDefault(); window.bwMove(0, 0.10); }
                else if (k === 'a' || e.key === 'ArrowLeft') { e.preventDefault(); window.bwMove(-0.10, 0); }
                else if (k === 'd' || e.key === 'ArrowRight') { e.preventDefault(); window.bwMove(0.10, 0); }
                else if (e.key === ' ') { e.preventDefault(); window.bwAttack(); }
            });

            // Initialize handlers, view state & race-free non-self polling (server theme is authoritative)
            bindDynamicHandlers();
            restoreViewState(true);

            setInterval(function() {
                if (activeMutations > 0) return;
                var pollStartSeq = mutationSeq;
                var reqSince = currentRev;
                fetch('/api/version?sinceRev=' + encodeURIComponent(reqSince) + '&clientId=' + encodeURIComponent(MY_CLIENT_ID), { cache: 'no-store' })
                    .then(function(r) { return r.json(); })
                    .then(function(d) {
                        if (activeMutations > 0 || mutationSeq !== pollStartSeq) return;
                        if (!d || typeof d.version !== 'number' || d.version <= currentRev) return;
                        refreshShellDom().then(function() {
                            if (d.hasExternalUpdate) {
                                if (d.updateOrigin === 'android_app') {
                                    showToast(I18N.appUpdatedToast);
                                } else {
                                    showToast(I18N.remoteUpdatedToast);
                                }
                            }
                        });
                    })
                    .catch(function() {});
            }, 3500);
        })();
        """.trimIndent()
    }
}
