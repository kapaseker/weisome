const app = document.querySelector("#app");
const size = document.querySelector("#window-size");
const maximize = document.querySelector("#maximize");
const closed = document.querySelector("#closed");
const restore = document.querySelector("#restore");
const dataToggle = document.querySelector("#toggle-test-data");
const dataPanel = document.querySelector("#test-data");

function setWindowHidden(hidden, message = "") {
    app.classList.toggle("closed-window", hidden);
    app.inert = hidden;
    closed.textContent = message;
    closed.hidden = !hidden;
    size.disabled = hidden;
    maximize.disabled = hidden;
    document.querySelector("#minimize").disabled = hidden;
    document.querySelector("#close").disabled = hidden;
    if (hidden) {
        setDataPanelOpen(false);
        restore.focus();
    }
}

function setMaximized(maximized) {
    app.classList.toggle("maximized", maximized);
    maximize.textContent = maximized ? "还原" : "最大化";
    maximize.setAttribute("aria-pressed", String(maximized));
}

function setDataPanelOpen(open) {
    dataPanel.hidden = !open;
    dataToggle.setAttribute("aria-expanded", String(open));
}

size.addEventListener("change", () => {
    const [width, height] = size.value.split("x");
    app.style.setProperty("--window-width", `${width}px`);
    app.style.setProperty("--window-height", `${height}px`);
    setMaximized(false);
});

maximize.addEventListener("click", () => setMaximized(!app.classList.contains("maximized")));
document.querySelector("#minimize").addEventListener("click", () => setWindowHidden(true, "应用窗口已最小化"));
document.querySelector("#close").addEventListener("click", () => setWindowHidden(true, "应用窗口已关闭"));
restore.addEventListener("click", () => {
    setWindowHidden(false);
    app.querySelector("canvas[tabindex]")?.focus();
});

dataToggle.addEventListener("click", () => setDataPanelOpen(dataPanel.hidden));
document.addEventListener("click", event => {
    if (!dataPanel.hidden && !dataPanel.contains(event.target) && !dataToggle.contains(event.target)) {
        setDataPanelOpen(false);
    }
});
document.addEventListener("keydown", event => {
    if (event.key === "Escape" && !dataPanel.hidden) {
        setDataPanelOpen(false);
        dataToggle.focus();
    }
});
