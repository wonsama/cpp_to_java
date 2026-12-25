/* Unified interactive helpers for state/*.html and history/*.html (offline, zero CDN)
 * Features:
 *   1. Light / Dark theme toggle (default: dark, shared localStorage key)
 *   2. Per-table live search + chip filtering (data-filter-value matching row text)
 *   3. Safe Mermaid initialization + theme-aware re-render on toggle
 */
(function () {
  "use strict";

  var THEME_KEY = "cpp_to_java_theme";
  var mermaidSources = [];

  function getSavedTheme() {
    try {
      var saved = window.localStorage.getItem(THEME_KEY);
      if (saved === "light" || saved === "dark") return saved;
    } catch (e) {}
    return "dark";
  }

  function saveTheme(theme) {
    try {
      window.localStorage.setItem(THEME_KEY, theme);
    } catch (e) {}
  }

  function updateToggleLabel(btn, theme) {
    if (!btn) return;
    btn.textContent = theme === "dark" ? "☀ Light" : "☾ Dark";
    btn.setAttribute("aria-label", theme === "dark" ? "Switch to light theme" : "Switch to dark theme");
  }

  function renderMermaid(theme) {
    if (!window.mermaid || !mermaidSources.length) return;
    var nodes = mermaidSources.map(function (entry) {
      entry.el.removeAttribute("data-processed");
      entry.el.textContent = entry.src;
      return entry.el;
    });
    window.mermaid.initialize({
      startOnLoad: false,
      securityLevel: "strict",
      theme: theme === "dark" ? "dark" : "default",
    });
    if (typeof window.mermaid.run === "function") {
      try {
        window.mermaid.run({ nodes: nodes });
      } catch (e) {}
    }
  }

  function applyTheme(theme, rerender) {
    document.documentElement.setAttribute("data-theme", theme);
    saveTheme(theme);
    updateToggleLabel(document.getElementById("theme-toggle"), theme);
    if (rerender) renderMermaid(theme);
  }

  function initThemeToggle() {
    var current = getSavedTheme();
    var btn = document.getElementById("theme-toggle");
    if (!btn) {
      var bar = document.querySelector(".topbar-inner");
      if (bar) {
        btn = document.createElement("button");
        btn.type = "button";
        btn.id = "theme-toggle";
        btn.className = "theme-toggle";
        bar.appendChild(btn);
      }
    }
    applyTheme(current, false);
    if (btn) {
      btn.addEventListener("click", function () {
        var next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
        applyTheme(next, true);
      });
    }
  }

  function initMermaid() {
    var els = Array.from(document.querySelectorAll("pre.mermaid, .mermaid"));
    if (!els.length) return;
    mermaidSources = els.map(function (el) {
      return { el: el, src: el.textContent };
    });
    renderMermaid(getSavedTheme());
  }

  function initTableControls() {
    document.querySelectorAll(".table-controls").forEach(function (controls) {
      var wrap = controls.nextElementSibling;
      var tbody = wrap ? wrap.querySelector("tbody") : null;
      if (!tbody) return;
      var rows = Array.from(tbody.querySelectorAll("tr"));
      var input = controls.querySelector(".table-filter-input");
      var chips = Array.from(controls.querySelectorAll(".chip"));
      var countEl = controls.querySelector(".row-count");
      var activeChip = "ALL";

      function apply() {
        var q = input ? input.value.trim().toLowerCase() : "";
        var shown = 0;
        rows.forEach(function (tr) {
          var txt = tr.textContent.toLowerCase();
          var chipOk = true;
          if (activeChip !== "ALL") {
            var keywords = activeChip.toLowerCase().split("|");
            chipOk = keywords.some(function (kw) { return txt.includes(kw); });
          }
          var searchOk = !q || txt.includes(q);
          var visible = chipOk && searchOk;
          tr.style.display = visible ? "" : "none";
          if (visible) shown++;
        });
        if (countEl) {
          countEl.textContent = shown + " / " + rows.length + " 표시";
        }
      }

      if (input) {
        input.addEventListener("input", apply);
      }
      chips.forEach(function (chip) {
        chip.addEventListener("click", function () {
          chips.forEach(function (c) { c.classList.remove("active"); });
          chip.classList.add("active");
          activeChip = chip.getAttribute("data-filter") || "ALL";
          apply();
        });
      });
    });
  }

  function init() {
    initThemeToggle();
    initTableControls();
    initMermaid();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
