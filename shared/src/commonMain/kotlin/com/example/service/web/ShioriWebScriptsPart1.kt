package com.example.service.web

internal object ShioriWebScriptsPart1 {
    fun build(initialRev: Int, i18nJson: String): String = """
        (function() {
            var I18N = $i18nJson;
            // Over the Wi-Fi the page comes without encryption, and browsers then tell no page where the phone is.
            if (!window.isSecureContext) document.documentElement.classList.add('no-place');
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
                    // The only way to copy on a page that comes over the Wi-Fi.
                    var held = document.createElement('textarea');
                    held.value = txt;
                    held.setAttribute('readonly', '');
                    held.style.cssText = 'position:fixed;top:0;opacity:0';
                    document.body.appendChild(held);
                    held.select();
                    held.setSelectionRange(0, txt.length);
                    var done = false;
                    try { done = document.execCommand('copy'); } catch (e) {}
                    document.body.removeChild(held);
                    showToast((done ? I18N.copiedPrefix : I18N.codePrefix) + txt);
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
                    })
                    .catch(function() {
                        if (box) box.textContent = I18N.aiNetErr;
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
                    })
                    .catch(function() {
                        if (box) box.textContent = I18N.fxErr;
                    });
            };

            window.renderCurrencyRates = function() {
                var box = document.getElementById('liveCurrencyBox');
                if (!box || !liveCurrencyData) return;
                var yen = parseFloat((document.getElementById('fxAmountYen') || {}).value || '10000') || 10000;
                box.innerHTML = '<div class="chips">' +
                    '<span class="chip">USD: ${'$'}' + (yen * liveCurrencyData.usd).toFixed(2) + '</span>' +
                    '<span class="chip">EUR: EUR ' + (yen * liveCurrencyData.eur).toFixed(2) + '</span>' +
                    '<span class="chip">KRW: KRW ' + Math.round(yen * liveCurrencyData.krw).toLocaleString() + '</span>' +
                    '<span class="chip">TWD: NT${'$'}' + (yen * liveCurrencyData.twd).toFixed(1) + '</span>' +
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
                    })
                    .catch(function() {
                        if (box) box.innerHTML = '<p class="empty">' + escapeHtml(I18N.aiNetErr) + '</p>';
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
                var green = activeShinkansenCar >= 8 && activeShinkansenCar <= 10;
                var cols = green ? ['A', 'B', '|', 'C', 'D'] : ['A', 'B', 'C', '|', 'D', 'E'];
                var html = '';
                for (var r = 1; r <= 20; r++) {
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
                            html += '<button type="button" class="' + cls + '" data-seat-key="' + escapeHtml(key) + '" onclick="toggleSeat(this.getAttribute(\'data-seat-key\'))">' + label + '</button>';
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
"""
}
