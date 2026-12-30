package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings

object ShioriWebScripts {

    fun buildScript(
        initialRev: Int = 1,
        @Suppress("UNUSED_PARAMETER") lastRevisionClientId: String = "init",
        language: AppLanguage = AppLanguage.JA,
        strings: AppStrings = AppLocalization.stringsFor(language),
        web: WebStrings = ShioriWebI18n.forLanguage(language)
    ): String {
        val i18nJson = ShioriWebJsI18n.buildJsI18nJson(language, strings, web)
        return buildString {
            appendLine(ShioriWebScriptsPart1.build(initialRev = initialRev, i18nJson = i18nJson))
            appendLine(ShioriWebScriptsPart2.build())
            appendLine(buildTail())
        }
    }

    private fun buildTail(): String = """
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
                }, function() { showToast(I18N.hudNoGps); }, { enableHighAccuracy: true });
            };
            window.loadLiveSky = function() {
                var box = document.getElementById('liveSkyBox');
                if (box) box.textContent = I18N.skyLoading;
                fetch('/api/live-sky')
                    .then(function(r) { return r.json(); })
                    .then(function(res) {
                        if (!box) return;
                        if (!res.ok) { box.textContent = res.error || I18N.weatherEmpty; return; }
                        box.innerHTML = '<div class="chips">' +
                            '<span class="chip">' + escapeHtml(I18N.moonAgeLabel) + ' ' + Number(res.moonAgeDays || 0).toFixed(1) + escapeHtml(I18N.dayUnit) + ' (' + escapeHtml(res.phaseName) + ')</span>' +
                            '<span class="chip">' + escapeHtml(I18N.illumLabel) + ' ' + Number(res.illuminationPercent || 0) + '%</span>' +
                            '<span class="chip">' + escapeHtml(I18N.skyScoreLabel) + ' ' + Number(res.stargazingScore || 0) + '/100</span>' +
                            '<span class="chip">' + escapeHtml(I18N.sunriseLabel) + ' ' + escapeHtml(res.sunrise) + ' / ' + escapeHtml(I18N.sunsetLabel) + ' ' + escapeHtml(res.sunset) + '</span>' +
                            (res.batteryPercent !== undefined ? '<span class="chip">' + escapeHtml(I18N.batteryLabel) + ' ' + Number(res.batteryPercent) + '% (' + escapeHtml(res.networkLabel) + ')</span>' : '') +
                            '</div>';
                    })
                    .catch(function() { if (box) box.textContent = I18N.aiNetErr; });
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
