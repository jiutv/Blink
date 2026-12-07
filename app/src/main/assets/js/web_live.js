/*
 * 通用网页直播适配器。
 *
 * 适用场景：一个网址里包含很多频道（换台不跳转页面），例如
 *   - 芒果 TV   https://www.mgtv.com/live/
 *   - 内蒙古台  https://www.nmtv.cn/liveTv
 *   - 南国郴州  https://www.ngcz.tv/folder83/folder86
 *
 * 做三件事：
 *   1. 把页面里的 <video> 接管成铺满 WebView 的固定层；
 *   2. 隐藏页面自带的导航、侧栏、推荐等框架元素（保留频道 DOM 便于点击）；
 *   3. 按频道名在页面里找到对应频道项并触发点击，实现页内换台。
 *
 * 站点差异通过 host 配置和少量选择器处理，未识别的站点走通用兜底。
 */
(function () {
  if (window.__bbWebLiveInstalled) return;
  window.__bbWebLiveInstalled = 1;
  window.__bbFit = window.__bbFit || "contain";
  window.__bbSpeed = window.__bbSpeed || 1;

  var CSS_ID = "bb-web-live-css";
  var fitMode = window.__bbFit;
  var speed = window.__bbSpeed;
  var readyTimer = 0;
  var host = (window.location.hostname || "").toLowerCase();

  function isMgtvHost() {
    return /(^|\.)mgtv\.com$/.test(host) || /(^|\.)hitv\.com$/.test(host);
  }

  function isNmtvHost() {
    return /(^|\.)nmtv\.cn$/.test(host);
  }

  function isNgczHost() {
    return /(^|\.)ngcz\.tv$/.test(host);
  }

  function callNative(fn, token) {
    try {
      TvboxWebLive[fn](token);
    } catch (e) {}
  }

  // 站点专属样式：把播放器容器接管成铺满视口。
  function siteCss() {
    if (isNmtvHost()) {
      return (
        ".live-tv{position:fixed!important;left:0!important;top:0!important;" +
        "width:100vw!important;height:100vh!important;margin:0!important;" +
        "background:#000!important;z-index:2147483645!important;}" +
        ".live-tv .inner{width:100%!important;height:100%!important;display:block!important;}" +
        ".live-tv .video-box{width:100%!important;height:100%!important;}" +
        ".live-tv .video-player{position:fixed!important;left:0!important;top:0!important;" +
        "width:100vw!important;height:100vh!important;background:#000!important;" +
        "z-index:2147483646!important;}" +
        ".live-tv .video-player .video-inner,.live-tv .video-player video{" +
        "width:100%!important;height:100%!important;}" +
        ".live-tv .live-bar,.live-tv .tv-list{visibility:hidden!important;" +
        "pointer-events:none!important;}"
      );
    }
    if (isNgczHost()) {
      return (
        ".videoDiv{position:fixed!important;left:0!important;top:0!important;" +
        "width:100vw!important;height:100vh!important;background:#000!important;" +
        "z-index:2147483645!important;}" +
        "#playercontainer{width:100%!important;height:100%!important;}" +
        "#playercontainer video,#playercontainer .cyberplayer{" +
        "width:100%!important;height:100%!important;}" +
        ".header,.footer,.support_div_big,.support_second_div,.nav_div," +
        ".program_div,.channel_div,.video_info,.share_div{visibility:hidden!important;" +
        "pointer-events:none!important;}"
      );
    }
    if (isMgtvHost()) {
      return (
        ".live-channel,.live-channel .content,.live-channel .content .player-container," +
        ".live-channel .content .player-container .player," +
        ".live-channel .content .player-container .player .client-only," +
        ".live-channel .content .player-container .player .mgtv-live-player{" +
        "position:fixed!important;left:0!important;top:0!important;" +
        "width:100vw!important;height:100vh!important;max-width:none!important;" +
        "max-height:none!important;min-height:0!important;margin:0!important;" +
        "padding:0!important;border-radius:0!important;overflow:visible!important;" +
        "display:block!important;background:#000!important;z-index:2147483645!important;}" +
        ".channel-left-list,.channel-left-list__header,.m-topheader," +
        ".live-channel .content .player-container .channels," +
        ".live-channel .content .bg-layer,.live-channel .content .bg-decorator," +
        ".live-channel .content .player-container .player .jump-btn," +
        ".mgtv-player-aside,.side-floatbtn,.hitv_footer,.mango-control-bar{" +
        "visibility:hidden!important;pointer-events:none!important;}"
      );
    }
    // 通用站点：只保留常见的播放器容器铺满。
    return (
      ".player,.video-player,.video-area,.live-player,.mg-player,.videoDiv," +
      "#playercontainer{position:fixed!important;left:0!important;top:0!important;" +
      "width:100vw!important;height:100vh!important;max-width:none!important;" +
      "max-height:none!important;min-height:0!important;margin:0!important;" +
      "padding:0!important;border-radius:0!important;overflow:visible!important;" +
      "background:#000!important;z-index:2147483645!important;}"
    );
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
      "video::-webkit-media-controls{display:none!important}" +
      ".vjs-control-bar,.vjs-big-play-button,.vjs-loading-spinner{" +
      "display:none!important;}" +
      "header,.top-header,.m-topheader," +
      "[class*='top-header'],[class*='header-v2'],[class*='site-header']," +
      "[class*='footer'],[class*='download'],[class*='recommend']," +
      "[class*='sidebar'],[class*='side-bar']{" +
      "visibility:hidden!important;pointer-events:none!important;}" +
      siteCss();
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
    if (!el || el === el.ownerDocument.documentElement) return;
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

  // 隐藏视频祖先链之外的所有页面节点，保留频道 DOM 的布局和可点击性。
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
      try { cssOnce(docs[i]); } catch (e) {}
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
      /channel|item|tab|nav|list|label/i.test(cls) ||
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

  function insidePlayer(el) {
    try {
      return !!el.closest(
        ".mgtv-live-player,.player-container,.video-player,.videoDiv," +
        "#playercontainer,[class*='player-'],[class*='livePlayer']"
      );
    } catch (e) {
      return false;
    }
  }

  // 站点频道项选择器：这些元素的文本就是频道名。
  function siteChannelNodes() {
    if (isNmtvHost()) {
      return document.querySelectorAll(
        ".tv-list .collapse-item .c-label, .collapse-box .collapse-item .c-label"
      );
    }
    if (isNgczHost()) {
      return document.querySelectorAll("#channelList > li, #channelList > li .channel_name");
    }
    if (isMgtvHost()) {
      return document.querySelectorAll("a.channel");
    }
    return null;
  }

  function clickChannel(name) {
    var target = normalize(name);
    if (!target) return false;

    // 1. 站点已知结构，优先精确匹配。
    var nodes = siteChannelNodes();
    if (nodes) {
      for (var i = 0; i < nodes.length; i++) {
        var node = nodes[i];
        var label = node.querySelector ? node.querySelector(".name,.channel_name") : null;
        var text = normalize(label ? label.textContent : node.textContent);
        if (text !== target) continue;
        if (node.tagName === "A") return fireClick(node);
        // li / div / span：直接点它，事件会冒泡到 Vue/jQuery 监听。
        if (fireClick(node)) return true;
      }
    }

    // 2. 通用兜底：在频道类容器里按文本精确匹配。
    var selectors = [
      "[class*='channel'] li",
      "[class*='channel'] a",
      "[class*='channel'] div",
      "[class*='channel'] span",
      "[class*='list'] li",
      "[class*='list'] a",
      "[class*='tab'] li",
      "[class*='tab'] a",
      "a",
      "li"
    ];
    var best = null;
    for (var s = 0; s < selectors.length && !best; s++) {
      var list = document.querySelectorAll(selectors[s]);
      for (var j = 0; j < list.length; j++) {
        var el = list[j];
        if (insidePlayer(el)) continue;
        var raw = normalize(el.textContent);
        // 只接受和频道名长度接近的节点，避免点到整个大容器。
        if (raw !== target || raw.length > target.length + 6) continue;
        best = el;
        break;
      }
    }
    if (!best) return false;

    var clickable = best;
    for (var depth = 0; depth < 5 && clickable; depth++) {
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
      if (window.__bbSwitchAt && Date.now() - window.__bbSwitchAt < 1800) {
        return;
      }
      var v = videoEl();
      if (v) {
        layout();
        if (v.readyState >= 2) {
          clearInterval(readyTimer);
          readyTimer = 0;
          window.__bbSwitchAt = 0;
          callNative("onReady", token);
          return;
        }
      }
      if (++tries > 160) {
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
      // 频道列表通常是异步渲染的，最多重试 12 秒。
      var tries = 0;
      var clickTimer = setInterval(function () {
        var ok = false;
        try { ok = clickChannel(name); } catch (e) {}
        if (ok || ++tries >= 40) {
          clearInterval(clickTimer);
        }
      }, 300);
    }
  };

  window.__tvboxInPageGo = function (url, name, seq) {
    window.__bbSeq = seq;
    window.__bbSwitchAt = Date.now();
    if (clickChannel(name)) {
      callNative("onSwitchAccepted", seq);
      waitReady(seq);
    } else {
      window.__bbSwitchAt = 0;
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
