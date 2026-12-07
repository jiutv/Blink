/*
 * 河北台直播适配器（hebtv.com 的 index.shtml 页面）。
 * 每个 index 对应一个频道页，换台走整页 URL，不做页内点击。
 */
(function () {
  if (window.__bbHbtvInstalled) return;
  window.__bbHbtvInstalled = 1;

  var readySent = 0;
  var fitMode = "contain";
  var speed = 1;

  function callNative(fn, token) {
    try {
      TvboxWebLive[fn](token);
    } catch (e) {}
  }

  function cssOnce() {
    if (document.getElementById("bb-hbtv-css")) return;
    var parent = document.head || document.documentElement;
    if (!parent) return;
    var s = document.createElement("style");
    s.id = "bb-hbtv-css";
    s.textContent =
      "html,body{margin:0!important;padding:0!important;overflow:hidden!important;" +
      "background:#000!important;height:100%!important;width:100%!important}" +
      ".prism-controlbar,.prism-big-play-btn,.prism-detect-info,.prism-info-display," +
      ".prism-progress,.prism-fullscreen-btn,.prism-volume,.prism-cover,.prism-unmute-btn" +
      "{display:none!important;pointer-events:none!important}" +
      "video{object-fit:" + fitMode + "!important;object-position:center center!important;" +
      "background:#000!important}" +
      "video::-webkit-media-controls{display:none!important}";
    parent.appendChild(s);
  }

  function playerBox() {
    return document.getElementById("player-con") ||
      document.querySelector(".prism-player");
  }

  function videoEl() {
    var box = playerBox();
    return (box && box.querySelector("video")) || document.querySelector("video");
  }

  function hideSiblings(el) {
    if (!el || el.getAttribute("data-bb-hid")) return;
    el.setAttribute("data-bb-hid", "1");
    var n = el;
    while (n && n !== document.body && n !== document.documentElement) {
      var p = n.parentElement;
      if (!p) break;
      var kids = p.children;
      for (var i = 0; i < kids.length; i++) {
        var c = kids[i];
        if (c === n) continue;
        var tag = c.tagName;
        if (tag === "SCRIPT" || tag === "STYLE" || tag === "LINK") continue;
        c.style.setProperty("display", "none", "important");
      }
      n = p;
    }
  }

  function fillBox() {
    var el = playerBox();
    if (!el || !el.style) return false;
    if (el.getAttribute("data-bb-box") !== "1") {
      el.setAttribute("data-bb-box", "1");
      el.style.cssText =
        "position:fixed!important;left:0!important;top:0!important;right:0!important;bottom:0!important;" +
        "width:100%!important;height:100%!important;z-index:9999!important;" +
        "margin:0!important;padding:0!important;background:#000!important;overflow:hidden!important";
      hideSiblings(el);
      try { window.dispatchEvent(new Event("resize")); } catch (e) {}
    }
    window.__bbLayoutReady = 1;
    return true;
  }

  function unmute() {
    if (window.__bbMediaPaused) return;
    var v = videoEl();
    if (!v) return;
    try {
      v.controls = false;
      v.muted = false;
      v.volume = 1;
      if (v.paused) v.play();
    } catch (e) {}
  }

  function tellReady(token) {
    cssOnce();
    if (!fillBox()) return;
    unmute();
    if (readySent) return;
    var v = videoEl();
    if (!(v && v.videoWidth * v.videoHeight !== 0)) return;
    readySent = 1;
    callNative("onReady", token);
  }

  function bindVideo(token) {
    var v = videoEl();
    if (!v || v.getAttribute("data-bb-v")) return;
    v.setAttribute("data-bb-v", "1");
    v.addEventListener("loadeddata", function () { tellReady(token); });
    v.addEventListener("playing", function () { tellReady(token); });
    v.addEventListener("canplay", function () { tellReady(token); });
  }

  window.__tvboxBoot = function (token) {
    readySent = 0;
    cssOnce();
    fillBox();
    var n = 0;
    (function tick() {
      cssOnce();
      fillBox();
      unmute();
      bindVideo(token);
      tellReady(token);
      if (readySent) return;
      if (++n < 60) setTimeout(tick, 150);
    })();
  };

  window.__tvboxInPageGo = function (url, name, token) {
    /* 每个频道是独立页面，不会走到这里；保留接口以防宿主误判。 */
    callNative("onSwitchFailed", token);
  };

  window.__tvboxRelayout = function () {
    var el = playerBox();
    if (el) el.removeAttribute("data-bb-box");
    fillBox();
  };

  window.__tvboxPause = function () {
    window.__bbMediaPaused = 1;
    var list = document.querySelectorAll("video,audio");
    for (var i = 0; i < list.length; i++) {
      try { list[i].pause(); } catch (e) {}
    }
  };

  window.__tvboxPlay = function () {
    window.__bbMediaPaused = 0;
    unmute();
  };

  window.__tvboxSetScale = function (mode) {
    fitMode = mode === "cover" ? "cover" : mode === "fill" ? "fill" : "contain";
    var list = document.querySelectorAll("video");
    for (var i = 0; i < list.length; i++) {
      try { list[i].style.setProperty("object-fit", fitMode, "important"); } catch (e) {}
    }
  };

  window.__tvboxSetSpeed = function (value) {
    var parsed = parseFloat(value);
    speed = isFinite(parsed) && parsed > 0 ? parsed : 1;
    var v = videoEl();
    if (v) {
      try { v.playbackRate = speed; } catch (e) {}
    }
  };

  cssOnce();
})();
