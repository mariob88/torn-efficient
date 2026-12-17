// torn-efficient: city-map item overlay (issue #108).
//
// Highlight-only enhancement for Torn's city page (city.php). It reads data
// the page itself already loaded (Torn's in-page model and its own mapData
// XHR) and draws pulsing markers + a small list for spawned city items.
// It never issues network requests, never picks items up and never modifies
// Torn's data; every step is fail-safe so a Torn markup change degrades to
// "no overlay" instead of breaking the page.
(function () {
    'use strict';
    if (window.__teMapOverlay) return;
    window.__teMapOverlay = true;

    var PIN_CLASS = 'te-map-pin';
    var PANEL_ID = 'te-map-panel';
    var items = [];
    var markers = [];
    var injected = false;

    // --- data extraction ---------------------------------------------------

    function b64ToStr(s) {
        try {
            var bin = atob(s);
            var bytes = new Uint8Array(bin.length);
            for (var i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
            return new TextDecoder('utf-8').decode(bytes);
        } catch (e) {
            return s;
        }
    }

    // Tolerant item normaliser: accepts base64 JSON, plain JSON or an array,
    // and the field-name variants Torn has used ({c:{x,y}}, {coordinates},
    // base36 or numeric ids). Returns [] for anything unrecognisable.
    function parseItems(value) {
        var arr = value;
        if (typeof arr === 'string') {
            try {
                arr = JSON.parse(b64ToStr(arr));
            } catch (e) {
                try {
                    arr = JSON.parse(arr);
                } catch (e2) {
                    return [];
                }
            }
        }
        if (!Array.isArray(arr)) return [];
        var out = [];
        for (var i = 0; i < arr.length; i++) {
            var it = arr[i];
            if (!it || typeof it !== 'object') continue;
            var c = it.c || it.coordinates || null;
            var x = null;
            var y = null;
            if (c && typeof c === 'object') {
                x = c.x;
                y = c.y;
            } else if (Array.isArray(c)) {
                x = c[0];
                y = c[1];
            } else if (it.x !== undefined && it.y !== undefined) {
                x = it.x;
                y = it.y;
            }
            if (x === null || x === undefined || y === null || y === undefined) continue;
            var d = it.d !== undefined ? it.d : it.item_id;
            out.push({
                x: typeof x === 'number' ? x : parseInt(x, 36),
                y: typeof y === 'number' ? y : parseInt(y, 36),
                title: it.title || it.name || 'Item ' + d,
            });
        }
        return out;
    }

    function readFromModel() {
        try {
            var torn = window.torn;
            if (torn && torn.model && typeof torn.model.get === 'function') {
                var value = torn.model.get('territoryUserItems');
                if (value) return parseItems(value);
            }
        } catch (e) {
            /* page shape changed: stay silent */
        }
        return [];
    }

    // Catch mapData responses torn fetches after injection (refreshes,
    // re-opens of the map). Read-only: we only observe the response body.
    function patchXhr() {
        try {
            if (window.XMLHttpRequest && window.XMLHttpRequest.prototype.__tePatched) return;
            var origOpen = XMLHttpRequest.prototype.open;
            var origSend = XMLHttpRequest.prototype.send;
            XMLHttpRequest.prototype.open = function (method, url) {
                this.__teUrl = url;
                return origOpen.apply(this, arguments);
            };
            XMLHttpRequest.prototype.send = function () {
                var xhr = this;
                if (xhr.__teUrl && String(xhr.__teUrl).indexOf('step=mapData') !== -1) {
                    xhr.addEventListener('load', function () {
                        try {
                            var data = JSON.parse(xhr.responseText);
                            var parsed = parseItems(data && data.territoryUserItems);
                            if (parsed.length) setItems(parsed);
                        } catch (e) {
                            /* ignore malformed payloads */
                        }
                    });
                }
                return origSend.apply(this, arguments);
            };
            if (window.XMLHttpRequest) XMLHttpRequest.prototype.__tePatched = true;
        } catch (e) {
            /* no XHR hook: model reads still work */
        }
    }

    // --- projection ---------------------------------------------------------

    // Torn's city runtime exposes getLPoint([x/2, y/2]) plus minZoom; Leaflet's
    // EPSG3857 turns that point into lat/lng. Any missing piece = no markers.
    function project(item) {
        try {
            var tornMap = window.torn && window.torn.map;
            var leaflet = window.L;
            if (!tornMap || typeof tornMap.getLPoint !== 'function' || !tornMap.minZoom) return null;
            if (!leaflet || !leaflet.CRS || !leaflet.CRS.EPSG3857) return null;
            var point = tornMap.getLPoint([item.x / 2, item.y / 2]);
            if (!point) return null;
            return leaflet.CRS.EPSG3857.pointToLatLng(point, tornMap.minZoom);
        } catch (e) {
            return null;
        }
    }

    function leafletMap() {
        try {
            var tornMap = window.torn && window.torn.map;
            if (tornMap && tornMap.lmap) return tornMap.lmap;
        } catch (e) {
            /* no map instance */
        }
        return null;
    }

    // --- rendering ----------------------------------------------------------

    function clearMarkers() {
        for (var i = 0; i < markers.length; i++) {
            try {
                markers[i].remove();
            } catch (e) {
                /* layer already gone */
            }
        }
        markers = [];
    }

    function renderMarkers() {
        clearMarkers();
        var map = leafletMap();
        var leaflet = window.L;
        if (!map || !leaflet || !items.length) return;
        for (var i = 0; i < items.length; i++) {
            var latLng = project(items[i]);
            if (!latLng) continue;
            try {
                var marker = leaflet
                    .marker(latLng, {
                        icon: leaflet.divIcon({
                            className: PIN_CLASS,
                            html: '<div class="' + PIN_CLASS + '-inner"></div>',
                            iconSize: [16, 16],
                            iconAnchor: [8, 8],
                        }),
                        interactive: false,
                        keyboard: false,
                    })
                    .addTo(map);
                marker.bindTooltip(items[i].title, { direction: 'top', offset: [0, -8] });
                markers.push(marker);
            } catch (e) {
                /* skip this item's marker */
            }
        }
    }

    function ensureStyle() {
        if (document.getElementById('te-map-style')) return;
        var style = document.createElement('style');
        style.id = 'te-map-style';
        style.textContent =
            '.' + PIN_CLASS + '{background:transparent;border:none;}' +
            '.' + PIN_CLASS + '-inner{width:16px;height:16px;border-radius:50%;' +
            'background:rgba(255,80,80,0.85);border:2px solid #fff;' +
            'box-shadow:0 0 6px 2px rgba(255,80,80,0.7);' +
            'animation:te-map-pulse 1.6s ease-in-out infinite;}' +
            '@keyframes te-map-pulse{0%,100%{transform:scale(1);}' +
            '50%{transform:scale(1.35);}}' +
            '#' + PANEL_ID + '{position:fixed;left:10px;bottom:70px;z-index:99999;' +
            'background:rgba(20,20,22,0.88);color:#eee;border:1px solid rgba(255,255,255,0.25);' +
            'border-radius:10px;padding:8px 10px;font:12px/1.5 sans-serif;max-width:220px;}' +
            '#' + PANEL_ID + ' b{color:#ff8a8a;}' +
            '#' + PANEL_ID + ' div{white-space:nowrap;overflow:hidden;text-overflow:ellipsis;}';
        document.head.appendChild(style);
    }

    function renderPanel() {
        var panel = document.getElementById(PANEL_ID);
        if (!items.length) {
            if (panel) panel.remove();
            return;
        }
        if (!panel) {
            panel = document.createElement('div');
            panel.id = PANEL_ID;
            document.body.appendChild(panel);
        }
        var html = '<b>' + items.length + ' find' + (items.length === 1 ? '' : 's') + '</b>';
        for (var i = 0; i < items.length && i < 8; i++) {
            html += '<div>' + items[i].title.replace(/[<>&]/g, '') + '</div>';
        }
        if (items.length > 8) html += '<div>…</div>';
        panel.innerHTML = html;
    }

    function render() {
        ensureStyle();
        renderMarkers();
        renderPanel();
    }

    function setItems(next) {
        items = next;
        render();
    }

    // --- boot ---------------------------------------------------------------

    function boot() {
        if (injected) return;
        injected = true;
        patchXhr();
        var fromModel = readFromModel();
        if (fromModel.length) setItems(fromModel);
        // The model may populate a moment after page finish; retry a few times.
        var attempts = [800, 2000, 5000];
        for (var i = 0; i < attempts.length; i++) {
            (function (delay) {
                window.setTimeout(function () {
                    var parsed = readFromModel();
                    if (parsed.length) setItems(parsed);
                }, delay);
            })(attempts[i]);
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }
})();