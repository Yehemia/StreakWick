(function () {
  if (window.__streakWick && window.__streakWick.initialized) {
    return;
  }

  const state = {
    initialized: true,
    activeRunToken: null,
  };
  window.__streakWick = state;

  function bridgeLog(level, message) {
    try {
      if (window.StreakBridge && typeof window.StreakBridge.log === 'function') {
        window.StreakBridge.log(String(level || 'INFO'), String(message || ''));
      }
    } catch (_) {
      // Ignore bridge logging failures.
    }
  }

  function reportPageState(runToken, pageState, detail) {
    try {
      if (window.StreakBridge && typeof window.StreakBridge.onPageState === 'function') {
        window.StreakBridge.onPageState(
          JSON.stringify({
            runToken: runToken,
            state: pageState,
            detail: detail || '',
          })
        );
      }
    } catch (_) {
      // Ignore bridge callback errors.
    }
  }

  function isCancelled(config) {
    return !config || !config.runToken || state.activeRunToken !== config.runToken;
  }

  function reportResult(config, status, errorCode, detail, attempt) {
    if (isCancelled(config)) {
      return;
    }
    try {
      if (window.StreakBridge && typeof window.StreakBridge.onTargetResult === 'function') {
        window.StreakBridge.onTargetResult(
          JSON.stringify({
            runToken: config.runToken,
            targetId: config.targetId,
            status: status,
            errorCode: errorCode || null,
            detail: detail || '',
            attempt: attempt || 1,
          })
        );
      }
    } catch (_) {
      // Ignore bridge callback errors.
    }
  }

  function sleep(ms) {
    return new Promise(function (resolve) {
      setTimeout(resolve, ms);
    });
  }

  function randomInt(minMs, maxMs) {
    return Math.floor(Math.random() * (maxMs - minMs + 1)) + minMs;
  }

  function normalizeText(value) {
    return String(value || '')
      .trim()
      .toLowerCase()
      .replace(/\s+/g, ' ');
  }

  function isVisible(el) {
    if (!el) return false;
    try {
      const style = window.getComputedStyle(el);
      if (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') {
        return false;
      }
      return el.offsetWidth > 0 && el.offsetHeight > 0;
    } catch (_) {
      return false;
    }
  }

  function queryFirst(selectorList, root) {
    const scope = root || document;
    if (!Array.isArray(selectorList)) return null;
    for (let i = 0; i < selectorList.length; i++) {
      try {
        const el = scope.querySelector(selectorList[i]);
        if (el) return { element: el, selector: selectorList[i] };
      } catch (_) {
        // Skip invalid selector syntax.
      }
    }
    return null;
  }

  function queryAllFirstMatch(selectorList, root) {
    const scope = root || document;
    if (!Array.isArray(selectorList)) return { elements: [], selector: null };
    for (let i = 0; i < selectorList.length; i++) {
      try {
        const list = Array.from(scope.querySelectorAll(selectorList[i]));
        if (list.length > 0) {
          return { elements: list, selector: selectorList[i] };
        }
      } catch (_) {
        // Skip invalid selector syntax.
      }
    }
    return { elements: [], selector: null };
  }

  function extractHandleFromHref(href) {
    if (!href) return null;
    const match = String(href).match(/\/@([^\/?#]+)/);
    return match && match[1] ? match[1].toLowerCase() : null;
  }

  function checkPageHealth(selectors, runToken) {
    const path = (window.location && window.location.pathname ? window.location.pathname : '').toLowerCase();
    if (path.indexOf('/login') !== -1) {
      reportPageState(runToken, 'LOGIN_REQUIRED', 'URL berada di halaman login');
      return 'LOGIN_REQUIRED';
    }

    const captchaSelectors = (selectors && selectors.captchaIndicators) || [];
    for (let i = 0; i < captchaSelectors.length; i++) {
      try {
        const nodes = document.querySelectorAll(captchaSelectors[i]);
        for (let j = 0; j < nodes.length; j++) {
          if (isVisible(nodes[j])) {
            reportPageState(runToken, 'CAPTCHA_DETECTED', 'Indikator CAPTCHA terlihat: ' + captchaSelectors[i]);
            return 'CAPTCHA_DETECTED';
          }
        }
      } catch (_) {
        // Ignore invalid selector.
      }
    }

    const bodyText = normalizeText(document.body ? document.body.innerText : '');
    if (bodyText.length > 0 && bodyText.length < 200) {
      const keywords = ['verify', 'verifikasi', 'captcha', 'puzzle', 'slide'];
      for (let k = 0; k < keywords.length; k++) {
        if (bodyText.indexOf(keywords[k]) !== -1) {
          reportPageState(runToken, 'CAPTCHA_DETECTED', 'Teks halaman singkat memuat kata verifikasi');
          return 'CAPTCHA_DETECTED';
        }
      }
    }

    return 'READY';
  }

  function getHeaderElement(selectors) {
    const match = queryFirst(selectors.chatHeader, document);
    return match ? match.element : null;
  }

  function getHeaderHandle(headerEl) {
    if (!headerEl) return null;
    const links = headerEl.querySelectorAll("a[href*='/@']");
    for (let i = 0; i < links.length; i++) {
      const link = links[i];
      if (link.closest('nav')) continue;
      const handle = extractHandleFromHref(link.getAttribute('href'));
      if (handle) return handle;
    }
    const uidEl = headerEl.querySelector("[data-e2e='chat-uniqueid']");
    if (uidEl) {
      const raw = normalizeText(uidEl.textContent).replace(/^@+/, '');
      if (raw.length > 0) return raw;
    }
    return null;
  }

  function getHeaderNickname(headerEl) {
    if (!headerEl) return '';
    const nickEl = headerEl.querySelector("[data-e2e='dm-new-chat-nickname']");
    return nickEl ? normalizeText(nickEl.textContent) : normalizeText(headerEl.textContent);
  }

  function isHeaderPlaceholder(headerEl) {
    if (!headerEl) return true;
    const uidEl = headerEl.querySelector("[data-e2e='chat-uniqueid']");
    if (uidEl) {
      const rawUid = String(uidEl.textContent || '').trim();
      if (rawUid === '@') return true;
    }
    const text = normalizeText(headerEl.textContent);
    return text === '' || text === '@';
  }

  function getHeaderFingerprint(headerEl) {
    if (!headerEl) return '';
    const handle = getHeaderHandle(headerEl) || '';
    const nick = getHeaderNickname(headerEl) || '';
    return handle + '|' + nick;
  }

  function isTargetOpenInHeader(config, selectors) {
    const headerEl = getHeaderElement(selectors);
    if (!headerEl || isHeaderPlaceholder(headerEl)) return false;
    if (config.type === 'DM') {
      const handle = getHeaderHandle(headerEl);
      return Boolean(handle && handle === normalizeText(config.username));
    }
    // GROUP: header must not contain a DM profile link/uniqueid and normalized text must include groupName.
    if (getHeaderHandle(headerEl)) return false;
    const headerText = getHeaderNickname(headerEl);
    const targetGroup = normalizeText(config.groupName);
    return Boolean(targetGroup && headerText.indexOf(targetGroup) !== -1);
  }

  async function waitForHeaderUpdate(config, selectors, prevFingerprint) {
    const startMs = Date.now();
    const maxWaitMs = 2200;
    const minSettleMs = 600;
    await sleep(350);
    while (Date.now() - startMs < maxWaitMs) {
      if (isCancelled(config)) return false;
      const headerEl = getHeaderElement(selectors);
      const placeholder = isHeaderPlaceholder(headerEl);
      const currentFp = getHeaderFingerprint(headerEl);
      if (!placeholder) {
        if (isTargetOpenInHeader(config, selectors)) {
          return true;
        }
        if (currentFp && currentFp !== prevFingerprint && Date.now() - startMs >= minSettleMs) {
          return true;
        }
      }
      await sleep(150);
    }
    return true;
  }

  function findScrollContainer(itemEl) {
    let parent = itemEl ? itemEl.parentElement : null;
    while (parent && parent !== document.body && parent !== document.documentElement) {
      let overflowY = '';
      try {
        overflowY = (window.getComputedStyle(parent).overflowY || '').toLowerCase();
      } catch (_) {
        overflowY = '';
      }
      const isScrollableStyle = overflowY === 'auto' || overflowY === 'scroll' || overflowY === 'overlay';
      if (parent.scrollHeight > parent.clientHeight + 2 && (isScrollableStyle || parent.scrollHeight > parent.clientHeight + 10)) {
        return parent;
      }
      parent = parent.parentElement;
    }

    // Fallback: look for any scrollable pane in the left conversation column.
    const candidates = document.querySelectorAll('div, ul, section, main');
    let best = null;
    let bestOverflow = 0;
    for (let i = 0; i < candidates.length; i++) {
      const el = candidates[i];
      if (itemEl && !el.contains(itemEl)) continue;
      const diff = el.scrollHeight - el.clientHeight;
      if (diff <= 10) continue;
      let overflowY = '';
      try {
        overflowY = (window.getComputedStyle(el).overflowY || '').toLowerCase();
      } catch (_) {
        overflowY = '';
      }
      if ((overflowY === 'auto' || overflowY === 'scroll' || overflowY === 'overlay') && diff > bestOverflow) {
        best = el;
        bestOverflow = diff;
      }
    }
    if (best) return best;

    const se = document.scrollingElement || document.documentElement;
    if (se && se.scrollHeight > se.clientHeight + 10) {
      return se;
    }
    return null;
  }

  async function waitForChatItems(selectors) {
    let found = queryAllFirstMatch(selectors.chatItems, document);
    if (found.elements.length > 0) return found;

    await sleep(4000);
    found = queryAllFirstMatch(selectors.chatItems, document);
    if (found.elements.length > 0) return found;

    await sleep(6000);
    return queryAllFirstMatch(selectors.chatItems, document);
  }

  function clickElement(el) {
    el.scrollIntoView({ block: 'nearest' });
    el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true }));
    el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true }));
    el.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }));
  }

  async function openTargetChat(config, selectors) {
    if (isCancelled(config)) {
      return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
    }
    if (isTargetOpenInHeader(config, selectors)) {
      bridgeLog('INFO', 'Chat target sudah terbuka di header');
      return { ok: true };
    }

    const initial = await waitForChatItems(selectors);
    if (isCancelled(config)) {
      return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
    }
    if (initial.elements.length === 0) {
      reportPageState(config.runToken, 'NO_CHAT_LIST', 'Daftar percakapan tidak ditemukan setelah 10 detik');
      return { ok: false, errorCode: 'CHAT_LIST_EMPTY', detail: 'Daftar percakapan tidak muncul dalam 10 detik' };
    }
    bridgeLog('INFO', 'chatItems ditemukan via: ' + initial.selector + ' (' + initial.elements.length + ' item)');

    const scrollContainer = findScrollContainer(initial.elements[0]);
    if (scrollContainer) {
      bridgeLog(
        'INFO',
        'scrollContainer=' + scrollContainer.tagName +
          ' h=' + scrollContainer.clientHeight +
          ' sh=' + scrollContainer.scrollHeight +
          ' top=' + scrollContainer.scrollTop
      );
      if (scrollContainer.scrollTop > 2) {
        scrollContainer.scrollTop = 0;
        await sleep(350);
        if (isCancelled(config)) {
          return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
        }
      }
    } else {
      bridgeLog('WARN', 'scrollContainer tidak ditemukan (item=' + initial.elements.length + ')');
    }

    const checkedHandles = new Set();
    const checkedGroupKeys = new Set();
    const checkedConvIds = new Set();
    const targetUsername = normalizeText(config.username);
    let scrollSteps = 0;
    const maxScrollSteps = 50;
    let loggedMissingHeader = false;

    while (true) {
      if (isCancelled(config)) {
        return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
      }
      const health = checkPageHealth(selectors, config.runToken);
      if (health !== 'READY') {
        return { ok: false, errorCode: health, detail: 'Pemeriksaan halaman menghentikan pencarian' };
      }

      const currentMatch = queryAllFirstMatch(selectors.chatItems, document);
      const items = currentMatch.elements;

      // Fast pass for DM: match pre-click profile link or exact nickname handle if present.
      if (config.type === 'DM') {
        for (let i = 0; i < items.length; i++) {
          if (isCancelled(config)) {
            return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
          }
          const link = items[i].querySelector("a[href*='/@']");
          const preHandle = link ? extractHandleFromHref(link.getAttribute('href')) : null;
          const nickEl = items[i].querySelector("[data-e2e='dm-new-conversation-nickname']");
          const preNick = nickEl ? normalizeText(nickEl.textContent).replace(/^@+/, '') : '';
          if ((preHandle && preHandle === targetUsername) || (preNick && preNick === targetUsername)) {
            const prevFp = getHeaderFingerprint(getHeaderElement(selectors));
            clickElement(items[i]);
            await waitForHeaderUpdate(config, selectors, prevFp);
            if (isCancelled(config)) {
              return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
            }
            const postHealth = checkPageHealth(selectors, config.runToken);
            if (postHealth !== 'READY') {
              return { ok: false, errorCode: postHealth, detail: 'Verifikasi muncul setelah membuka chat' };
            }
            if (isTargetOpenInHeader(config, selectors)) {
              return { ok: true };
            }
          }
        }
      }

      // Click-to-inspect pass for items without pre-click match or for GROUP targets.
      for (let i = 0; i < items.length; i++) {
        if (isCancelled(config)) {
          return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
        }
        const item = items[i];
        const convId = item.getAttribute ? (item.getAttribute('data-conv-id') || '') : '';
        if (convId && checkedConvIds.has(convId)) {
          continue;
        }

        const link = item.querySelector("a[href*='/@']");
        const preHandle = link ? extractHandleFromHref(link.getAttribute('href')) : null;

        if (config.type === 'GROUP' && preHandle) {
          // Item has a /@ profile link, so it is a DM rather than a group.
          if (convId) checkedConvIds.add(convId);
          continue;
        }
        if (config.type === 'DM' && preHandle) {
          // Non-matching DM handle already checked above.
          checkedHandles.add(preHandle);
          if (convId) checkedConvIds.add(convId);
          continue;
        }

        const itemFingerprint = normalizeText(item.textContent).slice(0, 80);
        if (config.type === 'GROUP' && itemFingerprint && checkedGroupKeys.has(itemFingerprint)) {
          continue;
        }

        const prevFp = getHeaderFingerprint(getHeaderElement(selectors));
        clickElement(item);
        await waitForHeaderUpdate(config, selectors, prevFp);
        if (isCancelled(config)) {
          return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
        }

        const postHealth = checkPageHealth(selectors, config.runToken);
        if (postHealth !== 'READY') {
          return { ok: false, errorCode: postHealth, detail: 'Verifikasi muncul setelah klik item chat' };
        }

        if (convId) {
          checkedConvIds.add(convId);
        }

        if (isTargetOpenInHeader(config, selectors)) {
          return { ok: true };
        }

        const headerEl = getHeaderElement(selectors);
        if (!headerEl && !loggedMissingHeader) {
          loggedMissingHeader = true;
          bridgeLog('WARN', 'chatHeader tidak ditemukan setelah klik item');
        }
        const headerHandle = getHeaderHandle(headerEl);
        if (headerHandle) {
          checkedHandles.add(headerHandle);
        } else if (itemFingerprint) {
          checkedGroupKeys.add(itemFingerprint);
        }
      }

      if (!scrollContainer || scrollSteps >= maxScrollSteps) {
        const scannedList = Array.from(checkedHandles).slice(0, 12).join(',');
        bridgeLog('WARN', 'Scan selesai tanpa scroll (steps=' + scrollSteps + ' handles=[' + scannedList + '])');
        return { ok: false, errorCode: 'USER_NOT_FOUND', detail: 'Target tidak ditemukan setelah memindai daftar chat' };
      }

      const previousTop = scrollContainer.scrollTop;
      const beforeConvCount = checkedConvIds.size;
      const beforeCount = queryAllFirstMatch(selectors.chatItems, document).elements.length;
      scrollContainer.scrollTop = previousTop + Math.max(scrollContainer.clientHeight, 300);
      scrollSteps++;
      await sleep(randomInt(900, 1400));
      if (isCancelled(config)) {
        return { ok: false, errorCode: 'CANCELLED', detail: 'Dibatalkan' };
      }

      const afterItems = queryAllFirstMatch(selectors.chatItems, document).elements;
      if (
        scrollContainer.scrollTop <= previousTop + 2 &&
        afterItems.length <= beforeCount &&
        checkedConvIds.size <= beforeConvCount
      ) {
        const scannedList = Array.from(checkedHandles).slice(0, 12).join(',');
        bridgeLog('INFO', 'Ujung daftar chat (steps=' + scrollSteps + ' handles=[' + scannedList + '])');
        return { ok: false, errorCode: 'USER_NOT_FOUND', detail: 'Ujung daftar chat tercapai tanpa menemukan target' };
      }
    }
  }

  function findDraftJsEditorNode(editorEl) {
    const keys = Object.keys(editorEl);
    let fiberKey = null;
    for (let i = 0; i < keys.length; i++) {
      if (keys[i].indexOf('__reactFiber$') === 0 || keys[i].indexOf('__reactInternalInstance$') === 0) {
        fiberKey = keys[i];
        break;
      }
    }
    if (!fiberKey) return null;
    let fiber = editorEl[fiberKey];
    let guard = 0;
    while (fiber && guard < 40) {
      if (fiber.stateNode && fiber.stateNode.editor && typeof fiber.stateNode._onPaste === 'function') {
        return fiber.stateNode;
      }
      fiber = fiber.return;
      guard++;
    }
    return null;
  }

  function focusEndOfEditor(editorEl) {
    editorEl.focus();
    try {
      const range = document.createRange();
      range.selectNodeContents(editorEl);
      range.collapse(false);
      const sel = window.getSelection();
      if (sel) {
        sel.removeAllRanges();
        sel.addRange(range);
      }
    } catch (_) {
      // Ignore selection API issues.
    }
  }

  async function typeMessageIntoDraftJs(editorEl, message) {
    const expected = message.trim();

    // Strategy 1: Synthetic paste into Draft.js React instance.
    try {
      const draftNode = findDraftJsEditorNode(editorEl);
      if (draftNode && typeof DataTransfer === 'function' && typeof ClipboardEvent === 'function') {
        focusEndOfEditor(editorEl);
        if (typeof draftNode.focus === 'function') {
          draftNode.focus();
        }
        const dt = new DataTransfer();
        dt.setData('text/plain', message);
        const pasteEvent = new ClipboardEvent('paste', {
          clipboardData: dt,
          bubbles: true,
          cancelable: true,
        });
        draftNode._onPaste(pasteEvent);
        await sleep(300);
        if (normalizeText(editorEl.textContent).indexOf(normalizeText(expected)) !== -1) {
          bridgeLog('INFO', 'Ketik berhasil via Draft.js _onPaste');
          return true;
        }
      }
    } catch (e) {
      bridgeLog('WARN', 'Strategi 1 gagal: ' + (e && e.message ? e.message : e));
    }

    // Strategy 2: document.execCommand('insertText').
    try {
      focusEndOfEditor(editorEl);
      document.execCommand('insertText', false, message);
      await sleep(300);
      if (normalizeText(editorEl.textContent).indexOf(normalizeText(expected)) !== -1) {
        bridgeLog('INFO', 'Ketik berhasil via execCommand insertText');
        return true;
      }
    } catch (e) {
      bridgeLog('WARN', 'Strategi 2 gagal: ' + (e && e.message ? e.message : e));
    }

    // Strategy 3: InputEvent('beforeinput').
    try {
      focusEndOfEditor(editorEl);
      const beforeInput = new InputEvent('beforeinput', {
        inputType: 'insertText',
        data: message,
        bubbles: true,
        cancelable: true,
      });
      editorEl.dispatchEvent(beforeInput);
      await sleep(300);
      if (normalizeText(editorEl.textContent).indexOf(normalizeText(expected)) !== -1) {
        bridgeLog('INFO', 'Ketik berhasil via InputEvent beforeinput');
        return true;
      }
    } catch (e) {
      bridgeLog('WARN', 'Strategi 3 gagal: ' + (e && e.message ? e.message : e));
    }

    return false;
  }

  function triggerSend(editorEl, selectors) {
    const chatBottom = document.querySelector("[data-e2e='dm-new-chat-bottom']") || document;
    const sendMatch = queryFirst(selectors.sendButton, chatBottom) || queryFirst(selectors.sendButton, document);
    if (sendMatch && sendMatch.element && !sendMatch.element.disabled) {
      const e2eAttr = sendMatch.element.getAttribute ? sendMatch.element.getAttribute('data-e2e') : '';
      const tag = sendMatch.element.tagName || '';
      bridgeLog('INFO', 'Memicu kirim lewat tombol: ' + sendMatch.selector + ' tag=' + tag + ' data-e2e=' + e2eAttr);
      sendMatch.element.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }));
      return;
    }

    bridgeLog('INFO', 'Tombol kirim tidak aktif, memicu tombol Enter di editor');
    editorEl.dispatchEvent(
      new KeyboardEvent('keydown', {
        key: 'Enter',
        code: 'Enter',
        keyCode: 13,
        which: 13,
        bubbles: true,
        cancelable: true,
      })
    );
    editorEl.dispatchEvent(
      new KeyboardEvent('keyup', {
        key: 'Enter',
        code: 'Enter',
        keyCode: 13,
        which: 13,
        bubbles: true,
        cancelable: true,
      })
    );
  }

  function hasVisibleSendFailure(lastBubble, selectors) {
    if (!lastBubble) return false;
    const failedSelectors = selectors.sendFailedIndicator || [];
    for (let i = 0; i < failedSelectors.length; i++) {
      try {
        const indicator = lastBubble.querySelector(failedSelectors[i]);
        if (indicator && isVisible(indicator)) {
          return true;
        }
      } catch (_) {
        // Ignore invalid selector.
      }
    }
    return false;
  }

  async function verifySend(editorEl, message, beforeCount, selectors) {
    const expected = normalizeText(message);
    const startMs = Date.now();
    const maxWaitMs = 6000;
    let sawEditorEmpty = false;
    let sawBubblesUnreadable = false;
    let confirmedOnceAtMs = null;

    while (
      Date.now() - startMs <= maxWaitMs ||
      (confirmedOnceAtMs !== null && Date.now() - confirmedOnceAtMs <= 3500)
    ) {
      await sleep(400);

      const editorEmpty = (editorEl.textContent || '').trim() === '';
      const bubbleMatch = queryAllFirstMatch(selectors.messageBubbles, document);
      const bubbles = bubbleMatch.elements;
      const afterCount = bubbles.length;
      const lastBubble = afterCount > 0 ? bubbles[afterCount - 1] : null;
      const lastBubbleFailed = hasVisibleSendFailure(lastBubble, selectors);

      if (lastBubbleFailed) {
        return { ok: false, detail: 'Indikator gagal kirim muncul di percakapan' };
      }

      const lastBubbleMatches =
        lastBubble && normalizeText(lastBubble.textContent).indexOf(expected) !== -1;
      const bubbleConfirmed = afterCount > beforeCount || Boolean(lastBubbleMatches);

      if (editorEmpty && bubbleConfirmed) {
        if (confirmedOnceAtMs === null) {
          confirmedOnceAtMs = Date.now();
          bridgeLog(
            'INFO',
            'Konfirmasi awal: editor kosong, bubble ' + beforeCount + '->' + afterCount +
              ' via=' + (bubbleMatch.selector || 'none') +
              ' match=' + Boolean(lastBubbleMatches)
          );
          // Wait for server/WebSocket send ACK before returning so WebView is not destroyed mid-flight.
          await sleep(2500);
          continue;
        }
        return {
          ok: true,
          detail: 'Terkirim dan terverifikasi setelah ' + (Date.now() - startMs) + ' ms (bubble ' + beforeCount + '->' + afterCount + ')',
        };
      }

      if (editorEmpty) {
        sawEditorEmpty = true;
        if (beforeCount === 0 && afterCount === 0) {
          sawBubblesUnreadable = true;
        }
      }
    }

    // Playbook section 6.2: weak verification when editor emptied and bubble selector matched zero nodes.
    if (sawEditorEmpty && sawBubblesUnreadable) {
      return {
        ok: true,
        detail: 'verifikasi lemah: editor kosong, bubble tak terbaca',
      };
    }

    return { ok: false, detail: 'Verifikasi kirim tidak terpenuhi dalam 6 detik' };
  }

  window.__streakWickCancel = function () {
    state.activeRunToken = null;
  };

  window.__streakWickRun = async function (config) {
    state.activeRunToken = config && config.runToken ? config.runToken : null;
    try {
      const selectors = (config && config.selectors) || {};
      const health = checkPageHealth(selectors, config.runToken);
      if (health !== 'READY') {
        reportResult(config, 'FAILED', health, 'Halaman tidak siap: ' + health, 1);
        return;
      }

      const openResult = await openTargetChat(config, selectors);
      if (isCancelled(config) || openResult.errorCode === 'CANCELLED') {
        return;
      }
      if (!openResult.ok) {
        reportResult(config, 'FAILED', openResult.errorCode, openResult.detail, 1);
        return;
      }

      const headerEl = getHeaderElement(selectors);
      bridgeLog('INFO', 'Header aktif: handle=' + (getHeaderHandle(headerEl) || '-') + ' target=' + (config.username || config.groupName));

      const inputMatch = queryFirst(selectors.messageInput, document);
      if (!inputMatch || !inputMatch.element) {
        reportResult(config, 'FAILED', 'INPUT_NOT_FOUND', 'Kolom editor pesan tidak ditemukan', 1);
        return;
      }
      bridgeLog('INFO', 'Editor pesan ditemukan via: ' + inputMatch.selector);

      const typed = await typeMessageIntoDraftJs(inputMatch.element, config.message);
      if (isCancelled(config)) {
        return;
      }
      if (!typed) {
        reportResult(config, 'FAILED', 'TYPE_FAILED', 'Semua strategi pengetikan Draft.js gagal', 1);
        return;
      }

      const beforeBubbles = queryAllFirstMatch(selectors.messageBubbles, document).elements.length;
      triggerSend(inputMatch.element, selectors);

      const verification = await verifySend(inputMatch.element, config.message, beforeBubbles, selectors);
      if (isCancelled(config)) {
        return;
      }
      if (verification.ok) {
        reportResult(config, 'SUCCESS', null, verification.detail, 1);
      } else {
        reportResult(config, 'FAILED', 'SEND_UNVERIFIED', verification.detail, 1);
      }
    } catch (err) {
      if (isCancelled(config)) {
        return;
      }
      const msg = err && err.message ? err.message : String(err);
      bridgeLog('ERROR', 'SCRIPT_ERROR: ' + msg);
      reportResult(config, 'FAILED', 'SCRIPT_ERROR', msg, 1);
    }
  };
})();
