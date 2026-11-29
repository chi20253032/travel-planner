package com.example.service.web

object ShioriWebScripts {

    fun buildScript(initialRev: Int, initialClientId: String): String {
        return """
        (function() {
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
                    navigator.clipboard.writeText(txt).then(function() { showToast('コピーしました: ' + txt); });
                } else {
                    showToast('コード: ' + txt);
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
                window.apiAction('/api/update-settings?darkMode=' + (isDark ? '1' : '0'), isDark ? 'ダークモードに切替' : 'ライトモードに切替');
            };

            window.toggleOled = function() {
                var isOled = document.documentElement.classList.toggle('oled');
                window.apiAction('/api/update-settings?oledBlack=' + (isOled ? '1' : '0'), isOled ? 'OLED完全黒を有効化' : 'OLED完全黒を解除');
            };

            window.selectThemePreset = function(themeId) {
                window.apiAction('/api/update-settings?themeId=' + encodeURIComponent(themeId), 'テーマを変更しました');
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
                        var nextStyle = doc.head ? doc.head.querySelector('style') : null;
                        var curStyle = document.head ? document.head.querySelector('style') : null;
                        if (nextStyle && curStyle && curStyle.textContent !== nextStyle.textContent) {
                            curStyle.textContent = nextStyle.textContent;
                        }
                        if (doc.documentElement) {
                            document.documentElement.classList.toggle('dark', doc.documentElement.classList.contains('dark'));
                            document.documentElement.classList.toggle('oled', doc.documentElement.classList.contains('oled'));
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
                    .catch(function() { showToast('通信エラーが発生しました'); })
                    .finally(function() {
                        setTimeout(function() {
                            activeMutations = Math.max(0, activeMutations - 1);
                        }, 180);
                    });
            };

            window.selectPlanId = function(id) {
                if (!id || parseInt(id, 10) <= 0) return;
                window.apiAction('/api/select-plan?id=' + encodeURIComponent(id), '旅行プランを切替えました');
            };

            window.createBlueprint = function(bpId) {
                window.apiAction('/api/create-blueprint?id=' + encodeURIComponent(bpId), 'ブループリントから作成しました');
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
                        window.apiAction(a.getAttribute('href'), '反映しました');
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
                        window.apiAction(act, '保存しました', obj);
                    };
                });
            }

            // Live APIs: Weather / Currency / POIs / Taxi / Wiki / Sky
            window.loadLiveWeather = function() {
                var h = (document.getElementById('weatherHomeInput') || {}).value || '';
                var d = (document.getElementById('weatherDestInput') || {}).value || '';
                var box = document.getElementById('liveWeatherBox');
                if (box) box.textContent = '気象データ取得中...';
                fetch('/api/live-weather?home=' + encodeURIComponent(h) + '&dest=' + encodeURIComponent(d))
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box || !res.ok) return;
                        function fmt(w, label) {
                            if (!w) return '<div>' + escapeHtml(label) + ': 取得できませんでした</div>';
                            return '<div class="glass-row"><span class="time-pill">' + escapeHtml(label) + '</span><div class="row-body"><div class="row-title">' + escapeHtml(w.locationName) + ' ' + Number(w.tempC || 0).toFixed(1) + '℃ (' + escapeHtml(w.description) + ')</div><div class="row-note">最高 ' + Number(w.maxTempC || 0).toFixed(0) + '℃ / 最低 ' + Number(w.minTempC || 0).toFixed(0) + '℃ / 降水確率 ' + Number(w.rainProb || 0) + '%</div></div></div>';
                        }
                        box.innerHTML = fmt(res.home, '出発地') + fmt(res.dest, '目的地');
                    });
            };

            window.loadLiveCurrency = function() {
                var box = document.getElementById('liveCurrencyBox');
                if (box) box.textContent = '最新為替取得中...';
                fetch('/api/live-currency')
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (res && res.ok) {
                            liveCurrencyData = res;
                            window.renderCurrencyRates();
                        } else if (box) {
                            box.textContent = (res && res.error) ? res.error : '取得エラー';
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
                    '</div><div class="meta" style="margin-top:6px;">基準日: ' + liveCurrencyData.date + '</div>';
            };

            window.loadNearbyPois = function() {
                var q = (document.getElementById('poiQueryInput') || {}).value || '';
                var cat = (document.getElementById('poiCatSelect') || {}).value || 'all';
                var box = document.getElementById('livePoisBox');
                if (box) box.innerHTML = '<p class="empty">OpenStreetMap Overpass 検索中...</p>';
                fetch('/api/live-pois?query=' + encodeURIComponent(q) + '&category=' + encodeURIComponent(cat))
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box) return;
                        if (!res.ok || !res.pois || res.pois.length === 0) {
                            box.innerHTML = '<p class="empty">周辺施設が見つかりませんでした。</p>';
                            return;
                        }
                        lastPois = res.pois.slice(0, 12);
                        lastPoiArea = q;
                        box.innerHTML = lastPois.map(function(p, idx) {
                            return '<div class="sub-card"><div class="row-title">' + escapeHtml(p.name) + '</div><div class="meta">' + escapeHtml(p.category) + ' ' + escapeHtml(p.note || '') + '</div><button type="button" class="chip-btn" onclick="addPoiToWish(' + idx + ')">+ 行きたいへ追加</button></div>';
                        }).join('');
                    });
            };
            window.addPoiToWish = function(idx) {
                var p = lastPois[idx];
                if (!p) return;
                window.apiAction('/api/add-wish', '追加しました', { name: p.name, category: p.category, area: lastPoiArea });
            };

            // Shinkansen Seats
            function initShinkansenSeats() {
                var grid = document.getElementById('shinkansenSeatGrid');
                if (!grid) return;
                try {
                    seatAssignments = JSON.parse(grid.getAttribute('data-seats') || '{}');
                } catch (e) { seatAssignments = {}; }
                if (!activeSeatMember) {
                    activeSeatMember = grid.getAttribute('data-first-member') || 'パパ';
                }
                renderShinkansenGrid();
            }

            window.selectShinkansenCar = function(carNum, type, note, badges, btn) {
                activeShinkansenCar = carNum;
                document.querySelectorAll('.car-btn').forEach(function(b) { b.classList.remove('active'); });
                if (btn) btn.classList.add('active');
                var box = document.getElementById('carInfoBox');
                if (box) {
                    box.innerHTML = '<strong>' + Number(carNum) + '号車 (' + escapeHtml(type) + ')</strong><br/><span class="meta">設備: ' + escapeHtml(badges) + ' — ' + escapeHtml(note) + '</span>';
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
                            html += '<div class="aisle-mark">' + r + '列</div>';
                        } else {
                            var key = activeShinkansenCar + '号車-' + r + col;
                            var occupant = seatAssignments[key] || '';
                            var cls = occupant ? 'seat-btn occupied' : 'seat-btn';
                            var label = r + col + (occupant ? ('<br/><small>' + escapeHtml(occupant) + '</small>') : '<br/><small>空席</small>');
                            html += '<button type="button" class="' + cls + '" onclick="toggleSeat(\'' + escapeHtml(key) + '\')">' + label + '</button>';
                        }
                    });
                    html += '</div>';
                }
                grid.innerHTML = html;
            }

            window.toggleSeat = function(seatKey) {
                if (!activeSeatMember || seatAssignments[seatKey] === activeSeatMember) {
                    delete seatAssignments[seatKey];
                } else {
                    seatAssignments[seatKey] = activeSeatMember;
                }
                renderShinkansenGrid();
                window.apiAction('/api/save-shinkansen-seats', '座席配置を保存しました', { seats: seatAssignments });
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
                        badge.textContent = '単独OK';
                        badge.style.color = '#10b981';
                    } else if (h >= adult) {
                        badge.textContent = '保護者同伴OK';
                        badge.style.color = '#f59e0b';
                    } else {
                        badge.textContent = 'まだ乗れません (' + adult + 'cm〜)';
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
                    if (st) st.textContent = '位置情報非対応のため基準座標で描画しました';
                    return;
                }
                navigator.geolocation.getCurrentPosition(function(pos) {
                    drawCrowdRadar({ lat: pos.coords.latitude, lon: pos.coords.longitude });
                    if (st) st.textContent = '現在地 (' + pos.coords.latitude.toFixed(4) + ', ' + pos.coords.longitude.toFixed(4) + ') を取得しました';
                }, function() {
                    drawCrowdRadar(null);
                    if (st) st.textContent = 'オフライン基準位置でレーダーを表示中';
                });
            };

            window.toggleSosWhistle = function() {
                var btn = document.getElementById('sosWhistleBtn');
                if (sosAudioCtx) {
                    clearInterval(sosTimer);
                    try { sosOsc.stop(); sosAudioCtx.close(); } catch (e) {}
                    sosAudioCtx = null; sosOsc = null;
                    if (btn) btn.textContent = 'SOS防犯ホイッスル鳴動';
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
                    if (btn) btn.textContent = 'SOSホイッスル停止';
                } catch (e) { showToast('音声出力を利用できません'); }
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
                        showToast('15分経過！水分補給と休憩をしましょう');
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
                var o = (document.getElementById('taxiOriginInput') || {}).value || '現在地';
                var d = (document.getElementById('taxiDestInput') || {}).value || '目的地';
                var km = (document.getElementById('taxiKmInput') || {}).value || '4.5';
                var cs = (document.getElementById('taxiChildSeat') || {}).checked ? '1' : '0';
                var box = document.getElementById('taxiQuotesBox');
                if (box) box.innerHTML = '<p class="empty">各社料金を比較中...</p>';
                fetch('/api/taxi-quotes?origin=' + encodeURIComponent(o) + '&dest=' + encodeURIComponent(d) + '&km=' + encodeURIComponent(km) + '&childSeat=' + cs)
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box || !res.ok) return;
                        lastTaxiQuotes = res.quotes || [];
                        box.innerHTML = lastTaxiQuotes.map(function(q, i) {
                            var safeUrl = escapeHtml(safeExternalUrl(q.webFallbackUrl));
                            return '<div class="sub-card"><div style="display:flex;justify-content:space-between;"><div class="row-title">' + escapeHtml(q.displayName) + '</div><span class="badge-count">約¥' + Number(q.estimatedFareJpy || 0).toLocaleString() + '</span></div><div class="meta">' + escapeHtml(q.vehicleType) + ' ｜ 到着目安 ' + Number(q.estimatedMinutes || 0) + '分</div><div class="row-note">' + escapeHtml(q.areaNote) + '</div><div style="display:flex;gap:6px;flex-wrap:wrap;"><a class="chip-btn" href="' + safeUrl + '" target="_blank" rel="noopener noreferrer">公式サイト</a><button type="button" class="primary-btn" onclick="recordTaxiQuote(' + i + ')">履歴に記録</button></div></div>';
                        }).join('');
                    });
            };
            window.recordTaxiQuote = function(idx) {
                var q = lastTaxiQuotes[idx];
                if (!q) return;
                var o = (document.getElementById('taxiOriginInput') || {}).value || '現在地';
                var d = (document.getElementById('taxiDestInput') || {}).value || '目的地';
                var cs = (document.getElementById('taxiChildSeat') || {}).checked;
                window.apiAction('/api/record-taxi', '配車見積もりを保存しました', {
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
                    showToast('画像ファイルを選択してください');
                    return;
                }
                compressFileToDataUrl(inp.files[0], 960, function(dataUrl) {
                    window.apiAction('/api/add-photo', 'アルバムに追加しました', { photoUri: dataUrl });
                });
            };

            // Share Code & JSON Import
            window.exportShareCode = function(allMode) {
                fetch('/api/export-sharecode?all=' + allMode)
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!res.ok) { showToast(res.error || '生成失敗'); return; }
                        var box = document.getElementById('shareCodePayloadBox');
                        if (box) box.value = res.code;
                        window.copyText(res.code);
                    });
            };
            window.importSharePayload = function() {
                var box = document.getElementById('shareCodePayloadBox');
                var payload = box ? box.value.trim() : '';
                if (!payload) { showToast('コードまたはJSONを入力してください'); return; }
                window.apiAction('/api/import-sharecode', 'インポートしました', { payload: payload });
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
                if (!prompt && !hasFile) { showToast('質問を入力してください'); return; }

                var thinkingId = 'ai-thinking-' + Date.now();
                if (feed) {
                    feed.innerHTML += '<div class="chat-bubble"><strong>あなた</strong><span>' + escapeHtml(prompt || '(画像解析)') + '</span></div>';
                    feed.innerHTML += '<div id="' + thinkingId + '" class="chat-bubble"><strong>旅ナビ AI</strong><span class="meta">プランと記憶を参照して回答を生成中...</span></div>';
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
                            if (feed) feed.innerHTML += '<div class="chat-bubble"><strong>システム</strong><span>' + escapeHtml(res.error || 'AI応答エラー') + '</span></div>';
                            return;
                        }
                        if (feed) {
                            feed.innerHTML += '<div class="chat-bubble"><strong>旅ナビ AI</strong><span style="white-space:pre-wrap;">' + escapeHtml(res.displayText) + '</span></div>';
                            feed.scrollTop = feed.scrollHeight;
                        }
                        lastAiProposals = res.proposals || [];
                        if (propsBox && lastAiProposals.length > 0) {
                            var listHtml = lastAiProposals.map(function(p) {
                                return '<span class="chip">' + escapeHtml(p.type) + ': ' + escapeHtml(p.title) + '</span>';
                            }).join('');
                            propsBox.innerHTML = '<div class="settlement-box"><div style="font-weight:800;margin-bottom:6px;">AI提案アクション (' + lastAiProposals.length + '件)</div><div class="chips" style="margin-bottom:8px;">' + listHtml + '</div><button type="button" class="primary-btn" onclick="applyAiProposals()">しおりへ一括反映</button></div>';
                        }
                    })
                    .catch(function() {
                        var th = document.getElementById(thinkingId);
                        if (th && th.parentNode) th.parentNode.removeChild(th);
                        if (feed) feed.innerHTML += '<div class="chat-bubble"><strong>システム</strong><span>AI通信に失敗しました</span></div>';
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
                window.apiAction('/api/ai-apply-proposals', 'しおりへ反映しました', { proposals: lastAiProposals }).then(function() {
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
                        renderShioriPreview(html, 'テンプレート製本プレビュー (' + html.length + '文字)');
                    })
                    .catch(function() { showToast('しおりプレビュー生成に失敗しました'); });
            };

            window.generateAiShioriWeb = function() {
                var prompt = (document.getElementById('shioriAiPrompt') || {}).value || '';
                var paper = (document.getElementById('shioriPaperSelect') || {}).value || 'a4_portrait';
                var inkSaver = (document.getElementById('shioriInkSaverCheck') || {}).checked;
                var st = document.getElementById('shioriAiStatus');
                var btn = document.getElementById('shioriAiGenBtn');
                if (btn) btn.disabled = true;
                if (st) st.textContent = 'AIがHTML5/CSS3/SVGコードを設計・生成中...';
                fetch('/api/ai-generate-shiori', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ stylePrompt: prompt, paper: paper, inkSaver: inkSaver })
                })
                .then(function(r) { return r.json(); })
                .then(function(res) {
                    if (!res || !res.ok) {
                        if (st) st.textContent = (res && res.error) ? res.error : 'AIコード生成に失敗しました';
                        return;
                    }
                    shioriState.mode = 'AI_CODED';
                    var info = res.stats ? ('AIコード生成済: ' + res.stats.lines + '行 / SVG ' + res.stats.svgs + '点') : 'AIコード生成済';
                    renderShioriPreview(res.html, info);
                    if (st) st.textContent = res.summary || 'AIコードしおりを生成しました';
                    showToast('AIコードしおりを生成しました');
                })
                .catch(function() { if (st) st.textContent = '通信エラーが発生しました'; })
                .finally(function() { if (btn) btn.disabled = false; });
            };

            window.refineAiShioriWeb = function() {
                var refine = (document.getElementById('shioriAiRefineInput') || {}).value || '';
                if (!refine.trim()) { showToast('修正指示を入力してください'); return; }
                if (!shioriState.html) { showToast('先にプレビューを生成してください'); return; }
                var st = document.getElementById('shioriAiStatus');
                var btn = document.getElementById('shioriAiRefineBtn');
                if (btn) btn.disabled = true;
                if (st) st.textContent = 'AIがしおりHTML/CSS/SVGコードを修正中...';
                fetch('/api/ai-refine-shiori', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ currentHtml: shioriState.html, refinementPrompt: refine })
                })
                .then(function(r) { return r.json(); })
                .then(function(res) {
                    if (!res || !res.ok) {
                        if (st) st.textContent = (res && res.error) ? res.error : 'AIコード修正に失敗しました';
                        return;
                    }
                    shioriState.mode = 'AI_CODED';
                    var info = res.stats ? ('AIリファイン済: ' + res.stats.lines + '行 / SVG ' + res.stats.svgs + '点') : 'AIリファイン済';
                    renderShioriPreview(res.html, info);
                    if (st) st.textContent = res.summary || 'しおりコードを修正しました';
                    showToast('AIでコードを修正しました');
                })
                .catch(function() { if (st) st.textContent = '通信エラーが発生しました'; })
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
                renderShioriPreview(ed.value, '手動編集コードを反映済 (' + ed.value.length + '文字)');
                showToast('編集コードをプレビューへ反映しました');
            };

            window.printShioriBooklet = function() {
                if (!shioriState.html) { showToast('印刷するしおりがまだありません'); return; }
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
                        showToast('印刷ダイアログを開けませんでした');
                    }
                    setTimeout(function() {
                        if (printFrame.parentNode) printFrame.parentNode.removeChild(printFrame);
                    }, 1500);
                };
                printFrame.srcdoc = shioriState.html;
            };

            window.downloadShioriHtml = function() {
                if (!shioriState.html) { showToast('保存するしおりがありません'); return; }
                var blob = new Blob([shioriState.html], { type: 'text/html;charset=utf-8' });
                var url = URL.createObjectURL(blob);
                var a = document.createElement('a');
                a.href = url;
                a.download = 'travel_shiori.html';
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                setTimeout(function() { URL.revokeObjectURL(url); }, 1000);
                showToast('HTMLファイルを保存しました');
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
                            box.innerHTML = '<p class="empty">保存済みしおりはまだありません。「保存庫へ保存」から登録できます。</p>';
                            return;
                        }
                        box.innerHTML = list.map(function(ed) {
                            var badge = ed.mode === 'AI_CODED' ? 'AIコード製本' : 'テンプレート';
                            return '<div class="glass-row"><span class="time-pill">' + escapeHtml(badge) + '</span><div class="row-body"><div class="row-title">' + escapeHtml(ed.title) + '</div><div class="row-note">' + escapeHtml(ed.stylePrompt || '印刷用HTML/CSS/SVG') + '</div></div><button type="button" class="chip-btn" onclick="openSavedShioriEdition(\'' + escapeHtml(ed.id) + '\')">開く</button><button type="button" class="del-btn" onclick="deleteSavedShiori(\'' + escapeHtml(ed.id) + '\')">削除</button></div>';
                        }).join('');
                    })
                    .catch(function() {});
            };

            window.openSavedShioriEdition = function(id) {
                var found = shioriState.savedEditions.find(function(e) { return e.id === id; });
                if (!found) return;
                shioriState.mode = found.mode || 'TEMPLATE';
                renderShioriPreview(found.htmlContent, '保存庫より読込: ' + found.title);
                showToast('「' + found.title + '」を読み込みました');
            };

            window.saveCurrentShiori = function() {
                if (!shioriState.html) { showToast('先にしおりを生成してください'); return; }
                var title = (document.getElementById('shioriCoverTitle') || {}).value || '旅のしおり';
                var prompt = (document.getElementById('shioriAiPrompt') || {}).value || '';
                window.apiAction('/api/save-shiori', 'しおりを保存庫へ保存しました', {
                    title: title,
                    mode: shioriState.mode,
                    stylePrompt: prompt,
                    html: shioriState.html
                }).then(function() { window.loadSavedShioriList(); });
            };

            window.deleteSavedShiori = function(id) {
                window.apiAction('/api/delete-shiori?id=' + encodeURIComponent(id), '保存済みしおりを削除しました')
                    .then(function() { window.loadSavedShioriList(); });
            };

            // Wikipedia & Speech Synthesis
            window.loadLiveWiki = function() {
                var q = (document.getElementById('wikiQueryInput') || {}).value || '';
                var box = document.getElementById('liveWikiBox');
                if (box) box.textContent = 'Wikipedia取得中...';
                fetch('/api/live-wiki?query=' + encodeURIComponent(q))
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box) return;
                        if (!res.ok) { box.textContent = res.error || '見つかりませんでした'; return; }
                        lastWikiExtract = (res.title || '') + '。' + (res.extract || '');
                        var safeWikiUrl = escapeHtml(safeExternalUrl(res.pageUrl));
                        box.innerHTML = '<div class="sub-card"><div class="row-title">' + escapeHtml(res.title) + '</div><p class="meta">' + escapeHtml(res.extract) + '</p><a class="chip-btn" href="' + safeWikiUrl + '" target="_blank" rel="noopener noreferrer">Wikipediaを開く</a></div>';
                    });
            };
            window.speakWikiText = function() {
                if (!lastWikiExtract) { showToast('先にWikipediaを取得してください'); return; }
                if (!window.speechSynthesis) { showToast('音声合成非対応ブラウザです'); return; }
                window.speechSynthesis.cancel();
                var u = new SpeechSynthesisUtterance(lastWikiExtract);
                u.lang = 'ja-JP';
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
                if (!navigator.geolocation) { showToast('GPS非対応です'); return; }
                if (hudWatchId !== null) navigator.geolocation.clearWatch(hudWatchId);
                hudWatchId = navigator.geolocation.watchPosition(function(pos) {
                    var spd = pos.coords.speed ? Math.round(pos.coords.speed * 3.6) : 0;
                    var elS = document.getElementById('hudSpeed');
                    var elC = document.getElementById('hudCoords');
                    if (elS) elS.textContent = String(spd);
                    if (elC) elC.textContent = '緯度 ' + pos.coords.latitude.toFixed(4) + ' / 経度 ' + pos.coords.longitude.toFixed(4);
                });
            };
            window.loadLiveSky = function() {
                var box = document.getElementById('liveSkyBox');
                if (box) box.textContent = '天文＆端末状況を取得中...';
                fetch('/api/live-sky')
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box || !res.ok) return;
                        box.innerHTML = '<div class="chips">' +
                            '<span class="chip">月齢 ' + Number(res.moonAgeDays || 0).toFixed(1) + '日 (' + escapeHtml(res.phaseName) + ')</span>' +
                            '<span class="chip">輝面率 ' + Number(res.illuminationPercent || 0) + '%</span>' +
                            '<span class="chip">星空指数 ' + Number(res.stargazingScore || 0) + '/100</span>' +
                            '<span class="chip">日の出 ' + escapeHtml(res.sunrise) + ' / 日の入 ' + escapeHtml(res.sunset) + '</span>' +
                            (res.batteryPercent !== undefined ? '<span class="chip">端末電池 ' + Number(res.batteryPercent) + '% (' + escapeHtml(res.networkLabel) + ')</span>' : '') +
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
                if (hud) hud.textContent = 'HP:' + bw.php + ' | 鉄:' + bw.irons + ' | エメラルド:' + bw.em + ' | 防壁:' + bw.shield;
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
                    if (log) log.textContent = '敵の赤いベッドを破壊しました！';
                } else if (bw.ehp > 0 && Math.abs(bw.px - bw.ex) < 0.16 && Math.abs(bw.py - bw.ey) < 0.24) {
                    bw.ehp = Math.max(0, bw.ehp - bw.atk);
                    if (log) log.textContent = '敵に ' + bw.atk + ' ダメージ！(残りHP ' + bw.ehp + ')';
                    if (!bw.ebed && bw.ehp <= 0) { bw.end = 'VICTORY! 敵のベッド破壊＆制圧完了！'; if (log) log.textContent = bw.end; }
                } else {
                    if (log) log.textContent = 'もう少し敵か赤ベッドに近づいて攻撃しよう！';
                }
                bwDraw();
            };
            window.bwBuy = function(kind) {
                var log = document.getElementById('bwLog');
                if (kind === 'sword' && bw.irons >= 6) { bw.irons -= 6; bw.atk = 30; if (log) log.textContent = '石の剣を装備しました！(攻撃力30)'; }
                else if (kind === 'shield' && bw.em >= 2) { bw.em -= 2; bw.shield += 10; if (log) log.textContent = '黒曜石で自陣ベッドを防衛強化しました！'; }
                else if (kind === 'heal' && bw.irons >= 5) { bw.irons -= 5; bw.php = Math.min(100, bw.php + 35); if (log) log.textContent = '金リンゴでHPを回復しました！'; }
                else if (log) log.textContent = '資源が不足しています';
                bwDraw();
            };
            window.bwReset = function() {
                bw.px = 0.15; bw.py = 0.5; bw.ex = 0.82; bw.ey = 0.5;
                bw.php = 100; bw.ehp = 100; bw.pbed = true; bw.ebed = true;
                bw.irons = 8; bw.em = 0; bw.shield = 6; bw.atk = 18; bw.end = null;
                bwDraw();
            };

            var quizData = [
                { q: '日本の都道府県の中で、温泉源泉数がもっとも多いのは？', opts: ['大分県', '静岡県', '群馬県'], ans: 0 },
                { q: '新幹線で多目的室（授乳・体調不良時優先）が多く配置されている号車は？', opts: ['1号車', '11号車', '16号車'], ans: 1 },
                { q: '花火大会や大規模イベントで電波が繋がらない時に使える方角確認手段は？', opts: ['端末の磁気コンパス＋オフラインGPS', 'クラウド自動同期', 'SMS連打'], ans: 0 },
                { q: '子どもの急な発熱や受診判断を夜間に相談できる日本の短縮ダイヤルは？', opts: ['#7119', '#8000', '#9110'], ans: 1 }
            ];
            var quizIdx = 0, quizScore = 0, quizFeedback = '';
            function renderQuiz() {
                var box = document.getElementById('quizBox');
                if (!box) return;
                var cur = quizData[quizIdx % quizData.length];
                var btns = cur.opts.map(function(o, i) {
                    return '<button type="button" class="chip-btn" style="width:100%;justify-content:flex-start;margin:4px 0;padding:10px;" onclick="answerQuiz(' + i + ')">' + o + '</button>';
                }).join('');
                box.innerHTML = '<div class="badge-count">問題 ' + ((quizIdx % quizData.length) + 1) + ' / ' + quizData.length + ' | スコア: ' + quizScore + '点</div><h3 style="margin:10px 0;">' + cur.q + '</h3>' + btns + (quizFeedback ? '<div class="meta" style="margin-top:8px;">' + quizFeedback + '</div>' : '');
            }
            window.answerQuiz = function(i) {
                var cur = quizData[quizIdx % quizData.length];
                if (i === cur.ans) { quizScore += 100; quizFeedback = '正解！ +100点'; }
                else { quizFeedback = '残念！正解は「' + cur.opts[cur.ans] + '」'; }
                quizIdx = (quizIdx + 1) % quizData.length;
                renderQuiz();
            };

            var puz = [1, 2, 3, 4, 5, 6, 7, 0, 8], puzMoves = 0;
            function renderPuzzle() {
                var grid = document.getElementById('puzzleGrid');
                var st = document.getElementById('puzzleStatus');
                if (!grid) return;
                var solved = puz.join(',') === '1,2,3,4,5,6,7,8,0';
                if (st) st.textContent = '手数: ' + puzMoves + (solved ? ' ・クリア！' : '');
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

            var sg = { coins: 500, rem: 30, roll: 0, msg: 'サイコロを振って観光地ゴールを目指そう！' };
            function renderSugoroku() {
                var box = document.getElementById('sugorokuStatus');
                if (!box) return;
                box.innerHTML = '<div class="badge-count">旅コイン: ' + sg.coins + ' | ゴールまで残り: ' + sg.rem + 'マス</div>' + (sg.roll > 0 ? '<p class="meta">出目: ' + sg.roll + '</p>' : '') + '<p><strong>' + sg.msg + '</strong></p>';
            }
            window.sugorokuRoll = function() {
                sg.roll = Math.floor(Math.random() * 6) + 1;
                sg.rem = Math.max(0, sg.rem - sg.roll);
                var bonus = sg.roll * 50;
                sg.coins += bonus;
                sg.msg = sg.rem === 0 ? 'ゴール到達！ご褒美ボーナス +500コイン！' : (sg.roll + 'マス進み、旅コイン +' + bonus + ' を獲得！');
                if (sg.rem === 0) sg.coins += 500;
                renderSugoroku();
            };
            window.sugorokuReset = function() {
                sg = { coins: 500, rem: 30, roll: 0, msg: 'サイコロを振って観光地ゴールを目指そう！' };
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
                            else { bw.end = '敗北… 自陣ベッド破壊後に倒されました'; }
                        }
                        bwDraw();
                    }, 450);
                }
            }

            // Command Palette (Ctrl+K / Cmd+K)
            var CMD_BUILTINS = [
                { id: 'cmd_print', title: 'しおり印刷・PDF製本スタジオを開く', sub: '6種テンプレート / A4・A5・省インク白黒', cat: 'クイック操作', kw: '印刷 pdf しおり print 製本', run: function() { window.openShioriStudio(false); } },
                { id: 'cmd_ai_shiori', title: 'AIコードしおり工房を起動', sub: 'GeminiがHTML5/CSS3/SVGでデザインを直接作成', cat: 'クイック操作', kw: 'ai コード しおり html css svg', run: function() { window.openShioriStudio(true); } },
                { id: 'cmd_sort_tl', title: 'タイムラインを時刻順に自動整列', sub: 'Dayと時刻でスケジュールを美しく並べ替え', cat: 'クイック操作', kw: '整列 ソート 並び替え sort 時刻 行程', run: function() { window.apiAction('/api/sort-timeline', '時刻順に自動整列しました'); } },
                { id: 'cmd_rainy', title: '雨天リスク回避・屋内ルート化を実行', sub: '屋外予定を周辺ミュージアム等へ一括代替', cat: 'クイック操作', kw: '雨 雨天 屋内 ルート 天気', run: function() { window.apiAction('/api/rainy-reroute', '雨天屋内ルートを確認しました'); } },
                { id: 'cmd_crowd', title: '混雑時モード（合流レーダー・SOS）', sub: '圏外レーダー・ホイッスル・ストロボ', cat: '画面移動', kw: '混雑 迷子 合流 レーダー sos 安全', run: function() { window.jumpToFeature('care', 'crowd_sub'); } },
                { id: 'cmd_wallet', title: '予算グラフ＆立替スマート精算へ移動', sub: 'カテゴリ構成バーと最小送金ルート', cat: '画面移動', kw: '予算 割勘 精算 支出 財布', run: function() { window.jumpToFeature('wallet', 'budget_sub'); } },
                { id: 'cmd_ai_nav', title: 'AI旅ナビ コンシェルジュへ移動', sub: '旅程提案・写真解析・長期メモリ', cat: '画面移動', kw: 'ai 旅ナビ gemini チャット', run: function() { window.switchTab('ai'); } },
                { id: 'cmd_new_plan', title: '新しい旅行プランを作成', sub: 'タイトル・日程・目的地を新規作成', cat: 'クイック操作', kw: '新規 作成 プラン 追加', run: function() { window.openModal('modalCreatePlan'); } },
                { id: 'cmd_theme', title: '外観テーマ・ダーク/OLED設定', sub: '7種テーマ・文字倍率・グラデーション設定', cat: 'クイック操作', kw: 'テーマ 設定 ダーク oled 外観', run: function() { window.openModal('modalThemeSettings'); } },
                { id: 'cmd_dedup', title: '重複データを自動クリーニング', sub: '重複した予定・持ち物・食事を整理', cat: 'クイック操作', kw: '重複 整理 クリーン dedup', run: function() { window.apiAction('/api/deduplicate', '重複データを整理しました'); } }
            ];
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
                                sub: nText || ('タブ: ' + tabId),
                                cat: '登録データ',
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
                    box.innerHTML = '<p class="empty">一致するコマンドや予定が見つかりませんでした。</p>';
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
                                    showToast('アプリ本体の最新変更を反映しました');
                                } else {
                                    showToast('他の端末からの更新を反映しました');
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
