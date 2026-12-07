(function () {
  if (window.__bbMgtvLiveInstalled) return;
  window.__bbMgtvLiveInstalled = 1;
  window.__bbFit = window.__bbFit || "contain";
  window.__bbSpeed = window.__bbSpeed || 1;

  var CSS_ID = "bb-mgtv-live-css";
  var fitMode = window.__bbFit;
  var speed = window.__bbSpeed;
  var readyTimer = 0;

  function callNative(fn, token) {
    try {
      TvboxWebLive[fn](token);
    } catch (e) {}
  }

  function cssOnce(doc) {
    doc = doc || document;
    if (doc.getElementById(CSS_ID)) return;
    var style = doc.createElement("style");
    style.id = CSS_ID;
    style.textContent =
      "html,body{background:#000!important;overflow:hidden!important;" +
      "transform:none!important;filter:none!important;perspective:none!important;" +
      "contain:none!important;clip:auto!important;clip-path:none!important;}" +
      "video{position:fixed!important;left:0!important;top:0!important;" +
      "width:100vw!important;height:100vh!important;max-width:none!important;" +
      "max-height:none!important;min-width:0!important;min-height:0!important;" +
      "margin:0!important;padding:0!important;border:none!important;" +
      "object-fit:contain!important;object-position:center center!important;" +
      "transform:none!important;zoom:1!important;background:#000!important;" +
      "z-index:2147483647!important;}" +
      // PC 版直播页：播放器/频道栏是 flex 两列，频道栏固定 320px，
      // 播放器高度 calc(56.25vw - 320px) 在窄屏会变成负数并回落到 400px。
      // 这里直接把播放器接管成铺满视口的一层。
      ".live-channel,.live-channel .content,.live-channel .content .player-container," +
      ".live-channel .content .player-container .player," +
      ".live-channel .content .player-container .player .client-only," +
      ".live-channel .content .player-container .player .mgtv-live-player," +
      ".video-area,.live-player,.mg-player," +
      ".video-area .video-wrap,.live-player .video-wrap,.mg-player .mg-player-display{" +
      "position:fixed!important;left:0!important;top:0!important;" +
      "width:100vw!important;height:100vh!important;max-width:none!important;" +
      "max-height:none!important;min-height:0!important;margin:0!important;" +
      "padding:0!important;border-radius:0!important;overflow:visible!important;" +
      "display:block!important;background:#000!important;z-index:2147483645!important;}" +
      // 隐藏页面框架和右侧频道栏；用 visibility 而不是 display，
      // 保留 a.channel 的布局和可点击性，页内换台仍可用。
      ".channel-left-list,.channel-left-list__header,.m-topheader,.mgtv-header," +
      ".live-channel .content .player-container .channels," +
      ".live-channel .content .bg-layer,.live-channel .content .bg-decorator," +
      ".live-channel .content .player-container .player .jump-btn," +
      ".live-channel .content .events,.live-channel .content .review," +
      ".mgtv-player-aside,.side-floatbtn,.hitv_footer,.mango-control-bar," +
      "[class*='top-header'],[class*='header-v2'],[class*='footer']," +
      "[class*='download'],[class*='recommend'],[class*='sidebar']" +
      "{visibility:hidden!important;pointer-events:none!important;}" +
      "mango-centerstatelayer,mango-kernel-layer,mango-vip-layer," +
      "mango-centerStateLayer,mango-kerne-layer," +
      ".mgtv-live-player .player-layer,.mgtv-live-player .player-mask," +
      ".mgtv-live-player .player-loading,[class*='video-ad'],[class*='ad-player']," +
      ".ad-container,.mgtv-ad,.mgad{display:none!important;visibility:hidden!important;}" +
      "video::-webkit-media-controls{display:none!important}";
    (doc.head || doc.documentElement).appendChild(style);
  }

  // 收集主文档和同源 iframe 文档，兼容播放器放在内嵌框架里的站点。
  function sameOriginDocs() {
    var docs = [document];
    try {
      var frames = document.querySelectorAll("iframe");
      for (var i = 0; i < frames.length && docs.length < 6; i++) {
        try {
          var d = frames[i].contentDocument;
          if (d && d.documentElement && docs.indexOf(d) < 0) docs.push(d);
        } catch (e) {}
      }
    } catch (e) {}
    return docs;
  }

  function visibleArea(el) {
    if (!el) return 0;
    var w = el.clientWidth || 0;
    var h = el.clientHeight || 0;
    return w * h;
  }

  function videoEl() {
    var docs = sameOriginDocs();
    var best = null;
    var first = null;
    var area = 0;
    for (var d = 0; d < docs.length; d++) {
      var list = docs[d].querySelectorAll("video");
      for (var i = 0; i < list.length; i++) {
        if (!first) first = list[i];
        var a = visibleArea(list[i]);
        if (a > area) {
          area = a;
          best = list[i];
        }
      }
    }
    return best || first;
  }

  function neutralize(el) {
    if (!el || el === document.documentElement) return;
    var s = el.style;
    s.setProperty("transform", "none", "important");
    s.setProperty("-webkit-transform", "none", "important");
    s.setProperty("filter", "none", "important");
    s.setProperty("-webkit-filter", "none", "important");
    s.setProperty("perspective", "none", "important");
    s.setProperty("contain", "none", "important");
    s.setProperty("content-visibility", "visible", "important");
    s.setProperty("overflow", "visible", "important");
    s.setProperty("clip", "auto", "important");
    s.setProperty("clip-path", "none", "important");
    s.setProperty("backdrop-filter", "none", "important");
    s.setProperty("-webkit-backdrop-filter", "none", "important");
    s.setProperty("will-change", "auto", "important");
    s.setProperty("mix-blend-mode", "normal", "important");
    s.setProperty("isolation", "auto", "important");
    s.setProperty("opacity", "1", "important");
    s.setProperty("visibility", "visible", "important");
    if (getComputedStyle(el).position === "static") {
      s.setProperty("position", "relative", "important");
    }
    s.setProperty("z-index", "2147483645", "important");
  }

  function neutralizeAncestors(v) {
    var body = (v.ownerDocument || document).body;
    var node = v ? v.parentElement : null;
    var guard = 0;
    while (node && node !== body && guard++ < 40) {
      neutralize(node);
      node = node.parentElement;
    }
  }

  // 隐藏视频祖先链之外的所有页面节点（顶栏、侧边栏、推荐、广告等）。
  // 用 visibility 而不是 display，保留 DOM 布局，频道项仍可被程序点击。
  function hidePageChrome(v) {
    var body = (v.ownerDocument || document).body;
    var node = v;
    var guard = 0;
    while (node && node !== body && node.parentElement && guard++ < 40) {
      var parent = node.parentElement;
      var kids = parent.children;
      for (var i = 0; i < kids.length; i++) {
        var k = kids[i];
        if (k === node || k.contains(v)) continue;
        var tag = k.tagName;
        if (tag === "SCRIPT" || tag === "STYLE" || tag === "LINK" || tag === "META") {
          continue;
        }
        try {
          k.style.setProperty("visibility", "hidden", "important");
          k.style.setProperty("pointer-events", "none", "important");
        } catch (e) {}
      }
      node = parent;
    }
  }

  function fitVideo(v) {
    if (!v) return;
    try {
      v.removeAttribute("width");
      v.removeAttribute("height");
      v.controls = false;
      v.setAttribute("playsinline", "");
      v.setAttribute("webkit-playsinline", "true");
    } catch (e) {}
    neutralizeAncestors(v);
    v.style.setProperty("object-fit", fitMode || "contain", "important");
    v.style.setProperty("position", "fixed", "important");
    v.style.setProperty("left", "0", "important");
    v.style.setProperty("top", "0", "important");
    v.style.setProperty("width", "100vw", "important");
    v.style.setProperty("height", "100vh", "important");
    v.style.setProperty("max-width", "none", "important");
    v.style.setProperty("max-height", "none", "important");
    v.style.setProperty("min-width", "0", "important");
    v.style.setProperty("min-height", "0", "important");
    v.style.setProperty("transform", "none", "important");
    v.style.setProperty("visibility", "visible", "important");
    v.style.setProperty("z-index", "2147483647", "important");
    v.style.setProperty("background", "#000", "important");
    hidePageChrome(v);
  }

  function applyPlayback(v) {
    if (!v) return;
    try {
      v.playbackRate = speed || 1;
    } catch (e) {}
  }

  function layout() {
    var docs = sameOriginDocs();
    for (var i = 0; i < docs.length; i++) {
      cssOnce(docs[i]);
    }
    var v = videoEl();
    if (!v) return false;
    fitVideo(v);
    applyPlayback(v);
    return true;
  }

  function normalize(text) {
    return (text || "").replace(/\s+/g, "").trim();
  }

  function looksClickable(el) {
    if (!el || !el.tagName) return false;
    var cls = String(el.className || "");
    if (/player/i.test(cls)) return false;
    return el.tagName === "A" ||
      /channel|item|tab|nav|list/i.test(cls) ||
      el.getAttribute("role") === "button";
  }

  function fireClick(el) {
    try {
      var event = new MouseEvent("click", {
        bubbles: true,
        cancelable: true,
        view: window
      });
      el.dispatchEvent(event);
      return true;
    } catch (e) {
      try {
        el.click();
        return true;
      } catch (ignored) {
        return false;
      }
    }
  }

  function clickChannel(name) {
    var target = normalize(name);
    if (!target) return false;

    // 芒果直播频道项结构固定：a.channel > .right-side > .name
    var anchors = document.querySelectorAll("a.channel");
    for (var a = 0; a < anchors.length; a++) {
      var anchor = anchors[a];
      var nameNode = anchor.querySelector(".name");
      if (normalize(nameNode ? nameNode.textContent : anchor.textContent) === target) {
        return fireClick(anchor);
      }
    }

    var selectors = [
      "[class*='channel'] a",
      "[class*='channel'] li",
      "[class*='channel'] div",
      "[class*='channel'] span",
      "[class*='list'] a",
      "[class*='list'] li",
      "a",
      "div",
      "span",
      "li"
    ];
    var best = null;
    for (var s = 0; s < selectors.length && !best; s++) {
      var nodes = document.querySelectorAll(selectors[s]);
      for (var i = 0; i < nodes.length; i++) {
        var node = nodes[i];
        if (normalize(node.textContent) !== target) continue;
        try {
          if (node.closest(".mgtv-live-player,.player-container,[class*='player-'],[class*='livePlayer']")) continue;
        } catch (e) {}
        best = node;
        break;
      }
    }
    if (!best) return false;

    var clickable = best;
    for (var depth = 0; depth < 6 && clickable; depth++) {
      if (looksClickable(clickable)) {
        if (fireClick(clickable)) return true;
      }
      clickable = clickable.parentElement;
    }
    return fireClick(best);
  }

  function waitReady(token) {
    if (readyTimer) clearInterval(readyTimer);
    var tries = 0;
    readyTimer = setInterval(function () {
      if (window.__bbMgtvSwitchAt &&
          Date.now() - window.__bbMgtvSwitchAt < 1800) {
        return;
      }
      var v = videoEl();
      if (v) {
        layout();
        if (v.readyState >= 2) {
          clearInterval(readyTimer);
          readyTimer = 0;
          window.__bbMgtvSwitchAt = 0;
          callNative("onReady", token);
          return;
        }
      }
      if (++tries > 120) {
        clearInterval(readyTimer);
        readyTimer = 0;
      }
    }, 250);
  }

  window.__tvboxBoot = function (seq, name) {
    window.__bbSeq = seq;
    try { cssOnce(); } catch (e) {}
    try { layout(); } catch (e) {}
    try { waitReady(seq); } catch (e) {}
    if (!window.__bbLayoutTimer) {
      window.__bbLayoutTimer = setInterval(function () {
        try { layout(); } catch (e) {}
      }, 1000);
    }
    if (name) {
      // 频道列表可能比页面 onPageFinished 晚一点渲染，最多重试 3 秒
      var tries = 0;
      var clickTimer = setInterval(function () {
        var ok = false;
        try { ok = clickChannel(name); } catch (e) {}
        if (ok || ++tries >= 10) {
          clearInterval(clickTimer);
        }
      }, 300);
    }
  };

  window.__tvboxInPageGo = function (url, name, seq) {
    window.__bbSeq = seq;
    window.__bbMgtvSwitchAt = Date.now();
    if (clickChannel(name)) {
      callNative("onSwitchAccepted", seq);
      waitReady(seq);
    } else {
      window.__bbMgtvSwitchAt = 0;
      callNative("onSwitchFailed", seq);
    }
  };

  window.__tvboxPause = function () {
    window.__bbMediaPaused = 1;
    var docs = sameOriginDocs();
    for (var d = 0; d < docs.length; d++) {
      var list = docs[d].querySelectorAll("video");
      for (var i = 0; i < list.length; i++) {
        try {
          list[i].pause();
        } catch (e) {}
      }
    }
  };

  window.__tvboxPlay = function () {
    window.__bbMediaPaused = 0;
    var v = videoEl();
    if (v) {
      try {
        v.play();
      } catch (e) {}
    }
  };

  window.__tvboxSetScale = function (mode) {
    fitMode = mode === "cover" ? "cover" : mode === "fill" ? "fill" : "contain";
    window.__bbFit = fitMode;
    layout();
  };

  window.__tvboxSetSpeed = function (value) {
    var parsed = parseFloat(value);
    speed = isFinite(parsed) && parsed > 0 ? parsed : 1;
    window.__bbSpeed = speed;
    applyPlayback(videoEl());
  };

  window.__tvboxRelayout = function () {
    layout();
  };

  cssOnce();
})();
