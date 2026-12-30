package com.example.service.web

internal object ShioriWebScriptsPart2 {
    fun build(): String = """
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
                // The farthest place that can be walked to lies at the edge; what is farther stands on the edge.
                var places = spots.map(function(sp) {
                    return { sp: sp, x: (sp.lon - myLon) * 111.0 * Math.cos(myLat * Math.PI / 180), y: (sp.lat - myLat) * 111.0 };
                });
                var reach = 0.2;
                places.forEach(function(p) { var d = Math.hypot(p.x, p.y); if (d <= 5) reach = Math.max(reach, d); });
                places.forEach(function(p) {
                    var sp = p.sp, d = Math.hypot(p.x, p.y), k = 126 / Math.max(reach, d);
                    var px = cx + p.x * k;
                    var py = cy - p.y * k;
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
                    var hereLat = document.getElementById('crowdSpotLat'), hereLon = document.getElementById('crowdSpotLon');
                    if (hereLat && hereLon) { hereLat.value = pos.coords.latitude; hereLon.value = pos.coords.longitude; }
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
                    })
                    .catch(function() {
                        if (box) box.textContent = I18N.aiNetErr;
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
            function compressFileToDataUrl(file, maxDim, cb, onErr) {
                if (!file || file.size > 12 * 1024 * 1024) {
                    if (onErr) onErr(I18N.aiErr);
                    else showToast(I18N.aiErr);
                    return;
                }
                var reader = new FileReader();
                reader.onerror = function() {
                    if (onErr) onErr(I18N.aiErr);
                    else showToast(I18N.aiErr);
                };
                reader.onload = function(ev) {
                    var img = new Image();
                    img.onerror = function() {
                        if (onErr) onErr(I18N.aiErr);
                        else showToast(I18N.aiErr);
                    };
                    img.onload = function() {
                        var maxSide = Math.max(img.width, img.height) || 1;
                        var scale = Math.min(1, maxDim / maxSide);
                        var c = document.createElement('canvas');
                        c.width = Math.max(1, Math.round(img.width * scale));
                        c.height = Math.max(1, Math.round(img.height * scale));
                        var ctx = c.getContext('2d');
                        if (!ctx) {
                            if (onErr) onErr(I18N.aiErr);
                            return;
                        }
                        ctx.drawImage(img, 0, 0, c.width, c.height);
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
                var pickedFile = inp.files[0];
                inp.value = '';
                compressFileToDataUrl(pickedFile, 960, function(dataUrl) {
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
                    })
                    .catch(function() {
                        showToast(I18N.aiNetErr);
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
                    var pickedAiFile = photoEl.files[0];
                    photoEl.value = '';
                    compressFileToDataUrl(pickedAiFile, 800, function(dataUrl) {
                        var idx = dataUrl.indexOf(',');
                        dispatch(idx >= 0 ? dataUrl.slice(idx + 1) : dataUrl);
                    }, function(errText) {
                        var th = document.getElementById(thinkingId);
                        if (th && th.parentNode) th.parentNode.removeChild(th);
                        showToast(errText || I18N.aiErr);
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
    """.trimIndent()
}
