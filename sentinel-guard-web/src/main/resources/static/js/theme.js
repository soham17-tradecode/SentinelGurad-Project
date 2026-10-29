(() => {
  const KEY = "sentinel-guard-theme";
  const getTheme = () => localStorage.getItem(KEY) === "dark" ? "dark" : "light";
  function applyTheme(theme) {
    const dark = theme === "dark";
    document.documentElement.setAttribute("data-theme", dark ? "dark" : "light");
    const button = document.getElementById("themeToggle");
    if (!button) return;
    const icon = button.querySelector(".theme-icon");
    const label = button.querySelector(".theme-label");
    if (icon) icon.textContent = dark ? "☀" : "☾";
    if (label) label.textContent = dark ? "Light" : "Dark";
    button.setAttribute("aria-label", dark ? "Switch to light theme" : "Switch to dark theme");
    button.setAttribute("aria-pressed", String(dark));
  }
  applyTheme(getTheme());
  document.addEventListener("DOMContentLoaded", () => {
    applyTheme(getTheme());
    const button = document.getElementById("themeToggle");
    if (button) button.addEventListener("click", () => {
      const next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
      localStorage.setItem(KEY, next);
      applyTheme(next);
    });
  });
})();
