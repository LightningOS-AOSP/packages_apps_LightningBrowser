(function () {
    if (window.__lightningTranslator) {
        return;
    }

    const SKIP_TAGS = new Set([
        "SCRIPT", "STYLE", "NOSCRIPT", "CODE", "PRE", "SVG", "CANVAS",
        "TEXTAREA", "INPUT", "SELECT", "OPTION", "MATH", "IFRAME"
    ]);
    const BLOCK_TAGS = new Set([
        "P", "H1", "H2", "H3", "H4", "H5", "H6", "LI", "TD", "TH",
        "BLOCKQUOTE", "FIGCAPTION", "CAPTION", "DT", "DD", "LABEL",
        "SUMMARY", "BUTTON", "A", "SPAN", "DIV", "ARTICLE", "SECTION"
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
    let intersectionObserver = null;
    let mutationObserver = null;
    let pendingBatch = [];
    let batchTimer = null;

    function post(payload) {
        if (window.__lightningBridge) {
            window.__lightningBridge.postMessage(JSON.stringify(payload));
        }
    }

    function isSkippable(el) {
        if (!el || el.nodeType !== 1) return true;
        if (SKIP_TAGS.has(el.tagName)) return true;
        if (el.getAttribute("translate") === "no" || el.classList?.contains("notranslate")) return true;
        if (el.isContentEditable) return true;
        return false;
    }

    function hasDirectText(el) {
        for (let i = 0; i < el.childNodes.length; i++) {
            const c = el.childNodes[i];
            if (c.nodeType === 3 && c.nodeValue && c.nodeValue.trim().length > 1) {
                return true;
            }
        }
        return false;
    }

    function hasBlockChild(el) {
        for (let i = 0; i < el.children.length; i++) {
            const ch = el.children[i];
            if (["P", "DIV", "UL", "OL", "LI", "H1", "H2", "H3", "H4", "H5", "H6", "TABLE", "SECTION", "ARTICLE", "BLOCKQUOTE"].includes(ch.tagName)) {
                return true;
            }
        }
        return false;
    }

    function collectTranslatableNodes(root) {
        const result = [];
        const walker = document.createTreeWalker(root, NodeFilter.SHOW_ELEMENT, {
            acceptNode(node) {
                if (isSkippable(node)) return NodeFilter.FILTER_REJECT;
                if (!BLOCK_TAGS.has(node.tagName)) return NodeFilter.FILTER_SKIP;
                if (hasDirectText(node) && !hasBlockChild(node)) {
                    return NodeFilter.FILTER_ACCEPT;
                }
                return NodeFilter.FILTER_SKIP;
            }
        });
        let cur = walker.nextNode();
        while (cur) {
            result.push(cur);
            cur = walker.nextNode();
        }
        return result;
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
        if (!active) return;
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
            batchTimer = setTimeout(flushBatch, 60);
        }
    }

    function observeNodes(nodes) {
        for (const n of nodes) {
            const id = assignId(n);
            if (translatedIds.has(id) || queuedIds.has(id)) continue;
            if (intersectionObserver) {
                intersectionObserver.observe(n);
            } else {
                enqueueNode(n);
            }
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

        if (typeof IntersectionObserver !== "undefined") {
            intersectionObserver = new IntersectionObserver((entries) => {
                for (const entry of entries) {
                    if (entry.isIntersecting) {
                        intersectionObserver.unobserve(entry.target);
                        enqueueNode(entry.target);
                    }
                }
            }, { rootMargin: "250px 0px" });
        }

        if (document.body) {
            observeNodes(collectTranslatableNodes(document.body));
            if (typeof MutationObserver !== "undefined") {
                mutationObserver = new MutationObserver((mutations) => {
                    if (!active) return;
                    for (const m of mutations) {
                        for (const added of m.addedNodes) {
                            if (added.nodeType === 1 && !isSkippable(added)) {
                                if (BLOCK_TAGS.has(added.tagName) && hasDirectText(added) && !hasBlockChild(added)) {
                                    observeNodes([added]);
                                } else {
                                    observeNodes(collectTranslatableNodes(added));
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
        for (const item of items) {
            const node = nodeById.get(item.id);
            if (node && item.html !== undefined) {
                if (!originalHtmlMap.has(node)) {
                    originalHtmlMap.set(node, node.innerHTML);
                }
                node.innerHTML = item.html;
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
            if (orig !== undefined) {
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
        if (intersectionObserver) {
            intersectionObserver.disconnect();
            intersectionObserver = null;
        }
        if (mutationObserver) {
            mutationObserver.disconnect();
            mutationObserver = null;
        }
    }

    function detectPageLanguage(tabId) {
        const docLang = (document.documentElement?.lang || "").trim();
        const sample = (document.body?.innerText || "").replace(/\s+/g, " ").trim().slice(0, 500);
        post({
            type: "detect",
            tabId,
            docLang,
            sample,
        });
    }

    if (window.__lightningBridge) {
        window.__lightningBridge.onmessage = (event) => {
            let msg;
            try {
                msg = JSON.parse(event.data);
            } catch (_) {
                return;
            }
            if (msg.type === "detect") {
                detectPageLanguage(msg.tabId);
            } else if (msg.type === "start") {
                start(msg.tabId, msg.from, msg.to);
            } else if (msg.type === "apply") {
                applyTranslations(msg.items || []);
            } else if (msg.type === "restore") {
                showOriginal();
            } else if (msg.type === "stop") {
                active = false;
                stopObservers();
            }
        };
    }

    window.__lightningTranslator = {
        detect: detectPageLanguage,
        start,
        showOriginal,
        stop() {
            active = false;
            stopObservers();
        }
    };
})();
