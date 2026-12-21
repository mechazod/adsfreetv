/*
 * AdFreeTV in-page ad blocking (layer 2). Idempotent: safe to inject many times.
 *  - strips ad fields out of player/browse JSON before YouTube's player sees them
 *  - hides ad containers via CSS
 *  - fallback: if an ad still plays, skip/mute/fast-forward it
 */
(function () {
  'use strict';
  if (window.__adFreeTvInstalled) return;
  window.__adFreeTvInstalled = true;

  var AD_KEYS = ['adPlacements', 'playerAds', 'adSlots', 'adBreakHeartbeatParams'];

  function strip(obj) {
    if (!obj || typeof obj !== 'object') return obj;
    try {
      for (var i = 0; i < AD_KEYS.length; i++) {
        if (AD_KEYS[i] in obj) delete obj[AD_KEYS[i]];
      }
      if (obj.playerResponse) strip(obj.playerResponse);
      if (obj.response) strip(obj.response);
      if (Array.isArray(obj) && obj.length < 20) {
        for (var j = 0; j < obj.length; j++) {
          if (obj[j] && typeof obj[j] === 'object') strip(obj[j]);
        }
      }
    } catch (e) { /* ignore */ }
    return obj;
  }

  // 1) JSON.parse hook (covers XHR/text -> JSON paths and inline ytInitialPlayerResponse)
  var origParse = JSON.parse;
  JSON.parse = function () {
    var result = origParse.apply(this, arguments);
    return strip(result);
  };

  // 2) fetch().json() hook
  if (window.Response && Response.prototype.json) {
    var origJson = Response.prototype.json;
    Response.prototype.json = function () {
      return origJson.apply(this, arguments).then(strip);
    };
  }

  // 3) CSS: hide ad containers
  function injectCss() {
    if (document.getElementById('adfreetv-css')) return;
    var style = document.createElement('style');
    style.id = 'adfreetv-css';
    style.textContent =
      '.ytp-ad-module,.ytp-ad-overlay-container,.video-ads,.ad-container,' +
      'ytd-ad-slot-renderer,ytd-promoted-sparkles-web-renderer,' +
      '.ytp-paid-content-overlay{display:none!important}';
    (document.head || document.documentElement).appendChild(style);
  }
  injectCss();
  document.addEventListener('DOMContentLoaded', injectCss);

  // 4) fallback ad skipper
  var mutedByUs = false;
  setInterval(function () {
    try {
      var skip = document.querySelector(
        '.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button');
      if (skip) skip.click();

      var player = document.querySelector('.html5-video-player');
      var video = document.querySelector('video.html5-main-video') ||
                  document.querySelector('video');
      var adShowing = player && player.classList.contains('ad-showing');

      if (adShowing && video) {
        if (!video.muted) { video.muted = true; mutedByUs = true; }
        if (isFinite(video.duration) && video.duration > 0) {
          video.currentTime = video.duration;
        }
        video.playbackRate = 16;
      } else if (video && mutedByUs) {
        video.muted = false;
        video.playbackRate = 1;
        mutedByUs = false;
      }
    } catch (e) { /* ignore */ }
  }, 250);

  // 5) Prevent YouTube's "Are you still watching?" / "Continue watching?" pause
  function keepWatching() {
    try {
      // Refresh YouTube's internal last-activity timestamp so the idle prompt never triggers
      window._lact = Date.now();

      // Auto-dismiss if the "Continue watching?" / "Are you still watching?" dialog appears
      var dialogs = document.querySelectorAll(
        'yt-confirm-dialog-renderer, tp-yt-paper-dialog, ytlr-confirm-dialog-renderer, [role="dialog"]'
      );
      for (var i = 0; i < dialogs.length; i++) {
        var dlg = dialogs[i];
        var style = window.getComputedStyle(dlg);
        if (style.display === 'none' || style.visibility === 'hidden') continue;
        var text = (dlg.innerText || dlg.textContent || '').toLowerCase();
        if (
          text.indexOf('continue watching') !== -1 ||
          text.indexOf('still watching') !== -1 ||
          text.indexOf('video paused') !== -1
        ) {
          var confirmBtn =
            dlg.querySelector('#confirm-button button, #confirm-button, yt-button-renderer button') ||
            dlg.querySelector('button');
          if (confirmBtn) {
            confirmBtn.click();
          }
          var video = document.querySelector('video.html5-main-video') ||
                      document.querySelector('video');
          if (video && video.paused) {
            video.play().catch(function () {});
          }
        }
      }
    } catch (e) { /* ignore */ }
  }
  keepWatching();
  setInterval(keepWatching, 5000);
})();
