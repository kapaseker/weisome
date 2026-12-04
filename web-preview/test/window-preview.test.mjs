import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { runInNewContext } from "node:vm";
import { test } from "node:test";

/** Provides the DOM operations used by the preview shell without browser dependencies. */
function element() {
    const target = new EventTarget();
    const classes = new Set();
    return Object.assign(target, {
        hidden: true,
        inert: false,
        disabled: false,
        attributes: {},
        properties: {},
        classList: {
            /** Sets a class to the requested state. */
            toggle(name, enabled) { if (enabled) classes.add(name); else classes.delete(name); },
            /** Reports whether a window class is present. */
            contains(name) { return classes.has(name); },
        },
        /** Records accessibility state. */
        setAttribute(name, value) { this.attributes[name] = value; },
        /** Records focus restoration. */
        focus() { this.focused = true; },
        /** Resolves the preview canvas. */
        querySelector() { return this.canvas; },
        /** Supports outside-click handling. */
        contains(node) { return node === this; },
        style: {
            /** Records selected window dimensions. */
            setProperty(name, value) { target.properties[name] = value; },
        },
    });
}

test("title-bar events control the preview and Dock restores its content", async () => {
    const ids = ["app", "window-size", "closed", "restore", "toggle-test-data", "test-data"];
    const nodes = Object.fromEntries(ids.map(id => [id, element()]));
    const document = new EventTarget();
    document.querySelector = selector => nodes[selector.slice(1)];
    nodes.app.canvas = element();
    runInNewContext(await readFile(new URL("../resources/window-preview.mjs", import.meta.url), "utf8"), {document, Event});
    let updates = 0;
    document.addEventListener("weisome-window-state-changed", () => updates++);
    document.dispatchEvent(new Event("weisome-window-toggle-maximized"));
    assert.equal(nodes.app.classList.contains("maximized"), true);
    document.dispatchEvent(new Event("weisome-window-toggle-maximized"));
    assert.equal(nodes.app.classList.contains("maximized"), false);
    document.dispatchEvent(new Event("weisome-window-toggle-maximized"));
    nodes["window-size"].value = "760x540";
    nodes["window-size"].dispatchEvent(new Event("change"));
    assert.equal(nodes.app.classList.contains("maximized"), false);
    assert.equal(nodes.app.properties["--window-width"], "760px");
    assert.equal(nodes.app.properties["--window-height"], "540px");
    assert.equal(updates, 4);
    for (const action of ["minimize", "close"]) {
        nodes["toggle-test-data"].dispatchEvent(new Event("click"));
        document.dispatchEvent(new Event("weisome-window-" + action));
        assert.equal(nodes.app.classList.contains("closed-window"), true);
        assert.equal(nodes.app.inert, true);
        assert.equal(nodes.closed.hidden, false);
        assert.equal(nodes["test-data"].hidden, true);
        assert.equal(nodes["window-size"].disabled, true);
        assert.equal(nodes.restore.focused, true);
        nodes.restore.dispatchEvent(new Event("click"));
        assert.equal(nodes.app.classList.contains("closed-window"), false);
        assert.equal(nodes.app.inert, false);
        assert.equal(nodes.closed.hidden, true);
        assert.equal(nodes["window-size"].disabled, false);
        assert.equal(nodes.app.canvas.focused, true);
    }
});
