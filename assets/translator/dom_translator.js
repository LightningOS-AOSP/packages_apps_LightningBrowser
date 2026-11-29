(function () {
    if (window.__lightningTranslator) {
        return;
    }

    const SKIP_TAGS = new Set([
        "SCRIPT", "STYLE", "NOSCRIPT", "CODE", "PRE", "SVG", "CANVAS",
        "TEXTAREA", "INPUT", "SELECT", "OPTION", "MATH", "IFRAME", "AUDIO", "VIDEO"
    ]);

    const STRUCTURAL_BLOCKS = new Set([
        "P", "DIV", "UL", "OL", "LI", "H1", "H2", "H3", "H4", "H5", "H6",
        "TABLE", "THEAD", "TBODY", "TR", "SECTION", "ARTICLE", "BLOCKQUOTE",
        "HEADER", "FOOTER", "NAV", "ASIDE", "MAIN", "FIGURE", "DETAILS"
    ]);

    const originalHtmlMap = new WeakMap();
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
            if (!hasBlock && text.length > 0) {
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
        currentTabId = tabId;
        currentFrom = from;
        currentTo = to;
        active = true;
        queuedIds.clear();
        translatedIds.clear();
        pendingBatch = [];

        if (document.body) {
            const nodes = collectTranslatableUnits(document.body);
            const initialCount = Math.min(30, nodes.length);
            for (let i = 0; i < initialCount; i++) {
                enqueueNode(nodes[i]);
            }
            if (pendingBatch.length > 0) {
                flushBatch();
            }

            let index = initialCount;
            function queueNextChunk() {
                if (!active || index >= nodes.length) return;
                const chunkEnd = Math.min(index + 20, nodes.length);
                for (; index < chunkEnd; index++) {
                    enqueueNode(nodes[index]);
                }
                if (index < nodes.length) {
                    setTimeout(queueNextChunk, 60);
                }
            }
            if (index < nodes.length) {
                setTimeout(queueNextChunk, 80);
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
                if (node.isConnected) {
                    if (!originalHtmlMap.has(node)) {
                        originalHtmlMap.set(node, node.innerHTML);
                    }
                    node.innerHTML = item.html;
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
