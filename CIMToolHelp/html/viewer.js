/*
 * CIMToolHelp image viewer.
 *
 * Clicking an image with class "zoomable" (or pressing Enter or Space when it
 * has focus) shows it over the whole page on a dark backdrop, first scaled to
 * fit the help window or panel. Clicking the image then zooms it: an SVG image
 * steps through twice and three times its fitted size, then back to fitted,
 * staying sharp at every size; any other image (a PNG screenshot) steps to its
 * actual size and back, and only when fitting it had made it smaller, so that it
 * is never enlarged past its own pixels. The plus and minus keys step up and
 * down. When zoomed, the backdrop scrolls, the point clicked stays under the
 * pointer, and dragging the image moves it around. An image that cannot zoom
 * closes when clicked, as does the backdrop; Esc always closes.
 *
 * Links to web sites outside the help (any http or https address on another
 * host) are marked with an "external" class, which adds a small arrow, and a
 * tooltip saying they open in the web browser and need internet access. When
 * clicked, they open in the system's web browser through cimtoolOpenExternal()
 * below, so that they never load inside the help. Pages load
 * PLUGINS_ROOT/org.eclipse.help/livehelp.js before this script for that.
 *
 * Written in plain ES5 without newer browser APIs, so that it also works in the
 * Internet Explorer engine some Windows systems use for the embedded browser.
 */
(function () {
	var overlay = null;
	var big = null;
	var level = 0;          // index into widths; 0 = fitted
	var widths = [];        // the image's width at each zoom step, fitted first
	var SVG_FACTORS = [1, 2, 3];
	var MIN_GAIN = 1.1;     // a raster image zooms only if actual size is this much larger than fitted
	var drag = null;        // the press that started a drag of the zoomed image
	var dragged = false;    // true when the last press moved the image, so its click is ignored
	var DRAG_THRESHOLD = 4; // pixels the pointer must move before a press counts as a drag
	var HINT_ZOOM = "Click the image to zoom; click outside it or press Esc to close";
	var HINT_PLAIN = "Click or press Esc to close";

	function close() {
		if (overlay && overlay.parentNode) {
			overlay.parentNode.removeChild(overlay);
		}
		overlay = null;
		big = null;
		level = 0;
		widths = [];
		drag = null;
		dragged = false;
	}

	// Shows the image at the given level. When x and y are given (a click
	// position in the window), the point under them stays under them.
	function show(newLevel, x, y) {
		if (!big) {
			return;
		}
		if (newLevel < 0 || newLevel >= widths.length) {
			return;
		}
		var rx = 0.5, ry = 0.5;
		if (x !== undefined && big.getBoundingClientRect) {
			var r = big.getBoundingClientRect();
			if (r.right > r.left && r.bottom > r.top) {
				rx = (x - r.left) / (r.right - r.left);
				ry = (y - r.top) / (r.bottom - r.top);
			}
		} else {
			x = overlay.clientWidth / 2;
			y = overlay.clientHeight / 2;
		}
		level = newLevel;
		if (level === 0) {
			overlay.className = "viewer-overlay";
			big.style.width = "";
			return;
		}
		overlay.className = "viewer-overlay zoomed";
		big.style.width = Math.round(widths[level]) + "px";
		var n = big.getBoundingClientRect();
		overlay.scrollLeft += (n.left + rx * (n.right - n.left)) - x;
		overlay.scrollTop += (n.top + ry * (n.bottom - n.top)) - y;
	}

	function isSvg(src) {
		return /\.svg(\?|#|$)/i.test(src || "");
	}

	// Works out the zoom steps once the image has loaded and been fitted. With
	// only the fitted step, the image cannot zoom and a click on it closes the
	// viewer, as before.
	function measure() {
		if (!big || !overlay || !big.getBoundingClientRect) {
			return;
		}
		var f = big.getBoundingClientRect();
		var fit = f.right - f.left;
		widths = [fit];
		if (fit > 0) {
			if (isSvg(big.src)) {
				for (var i = 1; i < SVG_FACTORS.length; i++) {
					widths.push(fit * SVG_FACTORS[i]);
				}
			} else if (big.naturalWidth && big.naturalWidth >= fit * MIN_GAIN) {
				widths.push(big.naturalWidth);
			}
		}
		var canZoom = widths.length > 1;
		overlay.className = canZoom ? "viewer-overlay" : "viewer-overlay no-zoom";
		hint.firstChild.nodeValue = canZoom ? HINT_ZOOM : HINT_PLAIN;
	}

	var hint = null;

	function open(img) {
		close();
		overlay = document.createElement("div");
		overlay.className = "viewer-overlay";
		overlay.setAttribute("role", "dialog");
		overlay.setAttribute("aria-label", img.getAttribute("alt") || "Enlarged image");

		big = document.createElement("img");
		big.className = "viewer-image";
		big.src = img.src;
		big.alt = img.getAttribute("alt") || "";
		big.onclick = function (e) {
			e = e || window.event;
			if (e.stopPropagation) { e.stopPropagation(); } else { e.cancelBubble = true; }
			if (dragged) {
				dragged = false;
				return;
			}
			if (widths.length < 2) {
				close();
				return;
			}
			show((level + 1) % widths.length, e.clientX, e.clientY);
		};
		big.onmousedown = function (e) {
			e = e || window.event;
			dragged = false;
			if (level === 0 || (e.button !== undefined && e.button > 1)) {
				return;
			}
			drag = { x: e.clientX, y: e.clientY, left: overlay.scrollLeft, top: overlay.scrollTop };
			if (e.preventDefault) { e.preventDefault(); } else { e.returnValue = false; }
		};
		// Stop the browser's own image drag, which would start instead of panning.
		big.ondragstart = function () { return false; };
		overlay.appendChild(big);

		hint = document.createElement("div");
		hint.className = "viewer-hint";
		hint.appendChild(document.createTextNode(HINT_PLAIN));
		overlay.appendChild(hint);

		// A drag that ends beside the image ends with a click on the backdrop; that
		// click must not close the viewer.
		overlay.onclick = function () {
			if (dragged) {
				dragged = false;
				return;
			}
			close();
		};
		document.body.appendChild(overlay);
		if (big.complete && big.naturalWidth) {
			measure();
		} else {
			big.onload = measure;
		}
	}

	function isZoomable(el) {
		return el && el.tagName && el.tagName.toLowerCase() === "img" &&
			(" " + el.className + " ").indexOf(" zoomable ") >= 0;
	}

	var EXTERNAL_TITLE = "Opens in your web browser; requires internet access";

	function isExternal(a) {
		if (!a || !a.tagName || a.tagName.toLowerCase() !== "a" || !a.href)
			return false;
		var href = a.href.toLowerCase();
		if (href.indexOf("http://") !== 0 && href.indexOf("https://") !== 0)
			return false;
		return a.host !== window.location.host;
	}

	function enclosingLink(el) {
		while (el && el.tagName && el.tagName.toLowerCase() !== "a") {
			el = el.parentNode;
		}
		return (el && el.tagName) ? el : null;
	}

	function onClick(e) {
		e = e || window.event;
		var target = e.target || e.srcElement;
		var link = enclosingLink(target);
		if (isExternal(link)) {
			if (!cimtoolOpenExternal(link)) {
				if (e.preventDefault) { e.preventDefault(); } else { e.returnValue = false; }
			}
			return;
		}
		if (isZoomable(target)) {
			open(target);
		}
	}

	function onKey(e) {
		e = e || window.event;
		var key = e.keyCode || e.which;
		if (overlay) {
			if (key === 27) {
				close();
				return;
			}
			// Plus: + = on the main keys (187, or 61 in some browsers) or the keypad (107).
			// Minus: - on the main keys (189, or 173 in some browsers) or the keypad (109).
			var step = (key === 187 || key === 61 || key === 107) ? 1 :
				(key === 189 || key === 173 || key === 109) ? -1 : 0;
			if (step && !e.ctrlKey && !e.metaKey) {
				if (e.preventDefault) { e.preventDefault(); } else { e.returnValue = false; }
				show(level + step);
			}
			return;
		}
		var target = e.target || e.srcElement;
		if (isZoomable(target) && (key === 13 || key === 32)) {
			if (e.preventDefault) { e.preventDefault(); } else { e.returnValue = false; }
			open(target);
		}
	}

	function onMouseMove(e) {
		if (!drag || !overlay) {
			return;
		}
		e = e || window.event;
		var dx = e.clientX - drag.x;
		var dy = e.clientY - drag.y;
		if (!dragged && Math.abs(dx) < DRAG_THRESHOLD && Math.abs(dy) < DRAG_THRESHOLD) {
			return;
		}
		if (!dragged) {
			dragged = true;
			overlay.className += " dragging";
		}
		overlay.scrollLeft = drag.left - dx;
		overlay.scrollTop = drag.top - dy;
	}

	function onMouseUp() {
		if (drag && overlay) {
			overlay.className = overlay.className.replace(" dragging", "");
		}
		drag = null;
	}

	function init() {
		var links = document.getElementsByTagName("a");
		for (var j = 0; j < links.length; j++) {
			if (isExternal(links[j])) {
				if (!links[j].getAttribute("title")) {
					links[j].setAttribute("title", EXTERNAL_TITLE);
				}
				// Mark text links only; a link around an image, such as the sponsor
				// logo, gets the tooltip but no arrow.
				if (links[j].getElementsByTagName("img").length === 0) {
					links[j].className = (links[j].className ? links[j].className + " " : "") + "external";
				}
			}
		}
		var imgs = document.getElementsByTagName("img");
		for (var i = 0; i < imgs.length; i++) {
			if (isZoomable(imgs[i])) {
				imgs[i].setAttribute("tabindex", "0");
				imgs[i].setAttribute("title", "Click to enlarge");
			}
		}
	}

	if (document.addEventListener) {
		document.addEventListener("click", onClick, false);
		document.addEventListener("keydown", onKey, false);
		document.addEventListener("mousemove", onMouseMove, false);
		document.addEventListener("mouseup", onMouseUp, false);
		document.addEventListener("DOMContentLoaded", init, false);
	} else if (document.attachEvent) {
		document.attachEvent("onclick", onClick);
		document.attachEvent("onkeydown", onKey);
		document.attachEvent("onmousemove", onMouseMove);
		document.attachEvent("onmouseup", onMouseUp);
		window.attachEvent("onload", init);
	}
})();

/*
 * Opens a link to a web site outside the help in the system's web browser, using
 * CIMTool's OpenInSystemBrowserAction through the Eclipse help system's live help.
 * Use it as onclick="return cimtoolOpenExternal(this);" on such a link, with the
 * page also loading PLUGINS_ROOT/org.eclipse.help/livehelp.js.
 * It returns false when it has handed the link to live help, and true otherwise,
 * so that the browser follows the link normally: for example in the CIMTool
 * Context Help panel, which opens external links in the system browser itself,
 * or wherever live help is unavailable.
 */
function cimtoolOpenExternal(link) {
	if (typeof liveAction != "function" || typeof findHelpTop != "function")
		return true;
	var top = findHelpTop();
	var inFrameset = top && top.liveActionInternal;
	var inHelpView = window.location.href.indexOf("/ntopic/") > 0;
	if (!inFrameset && !inHelpView)
		return true;
	liveAction("au.com.langdale.cimtoole", "au.com.langdale.cimtoole.views.OpenInSystemBrowserAction", link.href);
	return false;
}
