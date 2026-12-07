// Applies the theme preference before the first paint, so the page never flashes the wrong palette.
// Keep in sync with src/features/preferences/theme.ts (themeBootstrap.test.ts runs this file).
(function () {
  var preference = null;
  try {
    preference = window.localStorage.getItem('rem-home.theme');
  } catch {
    // Storage can be disabled by the browser: follow the system theme then.
  }
  var dark =
    preference === 'dark' ||
    (preference !== 'light' && window.matchMedia('(prefers-color-scheme: dark)').matches);
  document.documentElement.classList.toggle('dark', dark);
  document.documentElement.classList.toggle('light', !dark);
})();
