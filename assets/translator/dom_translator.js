(function () {
    if (window.__lightningTranslator) {
        return;
    }

    const SKIP_TAGS = new Set([
        "SCRIPT", "STYLE", "NOSCRIPT", "TEMPLATE", "LINK", "META", "BASE", "HEAD",
        "CODE", "PRE", "SVG", "CANVAS", "TEXTAREA", "INPUT", "SELECT", "OPTION",
        "MATH", "IFRAME", "AUDIO", "VIDEO"
    ]);

    const STRUCTURAL_BLOCKS = new Set([
        "P", "DIV", "UL", "OL", "LI", "H1", "H2", "H3", "H4", "H5", "H6",
        "TABLE", "THEAD", "TBODY", "TR", "SECTION", "ARTICLE", "BLOCKQUOTE",
        "HEADER", "FOOTER", "NAV", "ASIDE", "MAIN", "FIGURE", "DETAILS"
    ]);

    const originalHtmlMap = new WeakMap();
    let translatedHtmlMap = new WeakMap();
    let cachedPair = "";
    const nodeById = new Map();
    const idByNode = new WeakMap();
    const queuedIds = new Set();
    const translatedIds = new Set();
    let nextId = 1;
    let active = false;
    let currentTabId = "";
    let currentFrom = "";
    let currentTo = "";
    let mutationObserver = null;
    let pendingBatch = [];
    let batchTimer = null;

    function post(payload) {
        if (window.__lightningNativeBridge && typeof window.__lightningNativeBridge.postMessage === "function") {
            window.__lightningNativeBridge.postMessage(JSON.stringify(payload));
        }
    }

    function isSkippable(el) {
        if (!el || el.nodeType !== 1) return true;
        if (SKIP_TAGS.has(el.tagName)) return true;
        if (el.getAttribute("translate") === "no" || el.classList?.contains("notranslate")) return true;
        if (el.isContentEditable) return true;
        return false;
    }

    function collectTranslatableUnits(root) {
        const units = [];
        function walk(el) {
            if (!el || el.nodeType !== 1 || isSkippable(el)) return;

            let hasBlock = false;
            for (let i = 0; i < el.children.length; i++) {
                if (STRUCTURAL_BLOCKS.has(el.children[i].tagName)) {
                    hasBlock = true;
                    break;
                }
            }

            const text = (el.innerText || el.textContent || "").trim();
            if (!hasBlock && text.length > 0 && el !== document.body) {
                units.push(el);
                return;
            }

            for (let i = 0; i < el.childNodes.length; i++) {
                const cn = el.childNodes[i];
                if (cn.nodeType === 3 && cn.nodeValue && cn.nodeValue.trim().length > 1) {
                    try {
                        const wrapper = document.createElement("span");
                        wrapper.className = "__lt_tx";
                        el.replaceChild(wrapper, cn);
                        wrapper.appendChild(cn);
                        units.push(wrapper);
                    } catch (_) {}
                }
            }

            for (let i = 0; i < el.children.length; i++) {
                walk(el.children[i]);
            }
        }
        walk(root);
        return units;
    }

    function assignId(node) {
        let id = idByNode.get(node);
        if (!id) {
            id = nextId++;
            idByNode.set(node, id);
            nodeById.set(id, node);
        }
        if (!originalHtmlMap.has(node)) {
            originalHtmlMap.set(node, node.innerHTML);
        }
        return id;
    }

    function flushBatch() {
        batchTimer = null;
        if (!active || pendingBatch.length === 0) return;
        const items = pendingBatch.splice(0, pendingBatch.length);
        post({
            type: "batch",
            tabId: currentTabId,
            from: currentFrom,
            to: currentTo,
            items,
        });
    }

    function enqueueNode(node) {
        if (!active || !node) return;
        const id = assignId(node);
        if (translatedIds.has(id) || queuedIds.has(id)) return;
        const html = node.innerHTML;
        if (!html || !html.trim()) return;
        queuedIds.add(id);
        pendingBatch.push({ id, html });
        if (pendingBatch.length >= 16) {
            if (batchTimer) clearTimeout(batchTimer);
            flushBatch();
        } else if (!batchTimer) {
            batchTimer = setTimeout(flushBatch, 50);
        }
    }

    function start(tabId, from, to) {
        stopObservers();
        const pairKey = from + "->" + to;
        if (cachedPair !== pairKey) {
            translatedHtmlMap = new WeakMap();
            cachedPair = pairKey;
        }
        currentTabId = tabId;
        currentFrom = from;
        currentTo = to;
        active = true;
        queuedIds.clear();
        translatedIds.clear();
        pendingBatch = [];

        if (document.body) {
            const allNodes = collectTranslatableUnits(document.body);
            const vh = window.innerHeight || 900;
            const visibleNodes = [];
            const restNodes = [];
            for (let i = 0; i < allNodes.length; i++) {
                const n = allNodes[i];
                const r = n.getBoundingClientRect ? n.getBoundingClientRect() : null;
                if (r && r.width > 0 && r.height > 0 && r.bottom >= -100 && r.top <= vh * 1.5) {
                    visibleNodes.push(n);
                } else {
                    restNodes.push(n);
                }
            }
            const ordered = visibleNodes.concat(restNodes);
            const nodes = [];
            let restoredCount = 0;
            for (let i = 0; i < ordered.length; i++) {
                const n = ordered[i];
                const cached = translatedHtmlMap.get(n);
                if (cached !== undefined && originalHtmlMap.has(n)) {
                    n.innerHTML = cached;
                    translatedIds.add(assignId(n));
                    restoredCount++;
                } else {
                    nodes.push(n);
                }
            }
            if (restoredCount > 0) {
                post({ type: "restored", tabId, from, to });
            }

            const initialCount = Math.min(8, nodes.length);
            for (let i = 0; i < initialCount; i++) {
                enqueueNode(nodes[i]);
            }
            if (pendingBatch.length > 0) {
                if (batchTimer) {
                    clearTimeout(batchTimer);
                    batchTimer = null;
                }
                flushBatch();
            }

            let index = initialCount;
            function queueNextChunk() {
                if (!active || index >= nodes.length) return;
                const chunkEnd = Math.min(index + 16, nodes.length);
                for (; index < chunkEnd; index++) {
                    enqueueNode(nodes[index]);
                }
                if (pendingBatch.length > 0) {
                    if (batchTimer) {
                        clearTimeout(batchTimer);
                        batchTimer = null;
                    }
                    flushBatch();
                }
                if (index < nodes.length) {
                    setTimeout(queueNextChunk, 16);
                }
            }
            if (index < nodes.length) {
                setTimeout(queueNextChunk, 16);
            }

            if (typeof MutationObserver !== "undefined") {
                mutationObserver = new MutationObserver((mutations) => {
                    if (!active) return;
                    for (const m of mutations) {
                        for (const added of m.addedNodes) {
                            if (added.nodeType === 1 && !isSkippable(added)) {
                                const newNodes = collectTranslatableUnits(added);
                                for (const n of newNodes) {
                                    enqueueNode(n);
                                }
                            }
                        }
                    }
                });
                mutationObserver.observe(document.body, { childList: true, subtree: true });
            }
        }
    }

    function applyTranslations(items) {
        if (!active) return;
        for (const item of items) {
            const node = nodeById.get(item.id);
            if (node && item.html !== undefined) {
                if (node.isConnected && node !== document.body && node !== document.documentElement) {
                    if (!originalHtmlMap.has(node)) {
                        originalHtmlMap.set(node, node.innerHTML);
                    }
                    const origLinks = Array.from(node.querySelectorAll("a[href]")).map((a) => a.getAttribute("href"));
                    translatedHtmlMap.set(node, item.html);
                    node.innerHTML = item.html;
                    if (origLinks.length > 0) {
                        const newLinks = node.querySelectorAll("a[href]");
                        for (let i = 0; i < newLinks.length && i < origLinks.length; i++) {
                            if (origLinks[i] !== null) {
                                newLinks[i].setAttribute("href", origLinks[i]);
                            }
                        }
                    }
                }
                translatedIds.add(item.id);
                queuedIds.delete(item.id);
            }
        }
    }

    function showOriginal() {
        active = false;
        stopObservers();
        for (const [, node] of nodeById.entries()) {
            const orig = originalHtmlMap.get(node);
            if (orig !== undefined && node.isConnected) {
                node.innerHTML = orig;
            }
        }
        translatedIds.clear();
        queuedIds.clear();
    }

    function stopObservers() {
        if (batchTimer) {
            clearTimeout(batchTimer);
            batchTimer = null;
        }
        if (mutationObserver) {
            mutationObserver.disconnect();
            mutationObserver = null;
        }
    }

    window.__lightningTranslator = {
        start,
        apply: applyTranslations,
        showOriginal,
        stop() {
            active = false;
            stopObservers();
        }
    };
})();
