(function () {
  "use strict";
  var BAD_ID = /(^|[-_])(ad|ads|advert|advertisement|banner|sponsor|sponsored|tracker)([-_]|$)/i;
  var BAD_SRC = /doubleclick|googlesyndication|googleadservices|adservice|adnxs|taboola|outbrain|scorecardresearch|quantserve|facebook\.net\/tr|analytics/i;

  function remove() {
    var nodes = document.querySelectorAll("iframe, div, aside, ins, embed, object");
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      var id = (el.id || "") + " " + (el.className && typeof el.className === "string" ? el.className : "");
      var src = el.getAttribute("src") || "";
      if (BAD_ID.test(id) || BAD_SRC.test(src)) {
        try { el.remove(); } catch (e) { el.style.display = "none"; }
      }
    }
  }

  remove();
  var observer = new MutationObserver(function () { remove(); });
  observer.observe(document.documentElement || document, { childList: true, subtree: true });
})();
