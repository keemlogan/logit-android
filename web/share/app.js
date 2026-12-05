(function () {
  const PROJECT_ID = 'logit-mp-1109';
  const FIRESTORE_URL = `https://firestore.googleapis.com/v1/projects/${PROJECT_ID}/databases/(default)/documents/logs/`;

  const TRANSPORT_COLORS = {
    WALK: '#1E2A4A',
    BIKE: '#2E7D32',
    VEHICLE: '#F97316',
    CAR: '#F97316',
    BUS: '#F97316',
    SUBWAY: '#9333EA',
    TRAIN: '#9333EA',
    BOAT: '#2196F3',
    PLANE: '#6B7280'
  };

  function getLogId() {
    const pathname = window.location.pathname;
    const match = pathname.match(/\/l\/([^/?#]+)/);
    if (match && match[1]) {
      return decodeURIComponent(match[1]);
    }
    const params = new URLSearchParams(window.location.search);
    return params.get('id');
  }

  function parseFirestoreValue(val) {
    if (val === null || val === undefined) return null;
    if (typeof val !== 'object') return val;

    if ('stringValue' in val) return val.stringValue;
    if ('integerValue' in val) return Number(val.integerValue);
    if ('doubleValue' in val) return Number(val.doubleValue);
    if ('booleanValue' in val) return Boolean(val.booleanValue);
    if ('timestampValue' in val) return new Date(val.timestampValue).getTime();

    if ('geoPointValue' in val && val.geoPointValue) {
      return {
        lat: Number(val.geoPointValue.latitude),
        lng: Number(val.geoPointValue.longitude)
      };
    }

    if ('arrayValue' in val) {
      return (val.arrayValue.values || []).map(parseFirestoreValue);
    }

    if ('mapValue' in val) {
      return parseFirestoreFields((val.mapValue && val.mapValue.fields) || {});
    }

    if ('nullValue' in val) return null;
    return null;
  }

  function parseFirestoreFields(fields) {
    const res = {};
    if (!fields) return res;
    for (const key of Object.keys(fields)) {
      res[key] = parseFirestoreValue(fields[key]);
    }
    return res;
  }

  function normalizePoint(pt) {
    if (!pt) return null;
    const lat = pt.lat !== undefined ? pt.lat : (pt.latitude !== undefined ? pt.latitude : null);
    const lng = pt.lng !== undefined ? pt.lng : (pt.longitude !== undefined ? pt.longitude : null);
    if (lat !== null && lng !== null && !isNaN(lat) && !isNaN(lng)) {
      return { lat: Number(lat), lng: Number(lng) };
    }
    return null;
  }

  function formatDistance(meters) {
    const m = Number(meters) || 0;
    if (m < 1000) {
      return `${Math.round(m)} m`;
    }
    return `${(m / 1000).toFixed(1)} km`;
  }

  function formatDuration(millis) {
    const ms = Number(millis) || 0;
    const totalMinutes = Math.max(1, Math.floor(ms / (1000 * 60)));
    const hours = Math.floor(totalMinutes / 60);
    const minutes = totalMinutes % 60;
    if (hours > 0) {
      const minsStr = String(minutes).padStart(2, '0');
      return `${hours}h ${minsStr}m`;
    }
    return `${totalMinutes} min`;
  }

  function formatDate(timestamp) {
    if (!timestamp) return '';
    const date = new Date(Number(timestamp));
    if (isNaN(date.getTime())) return '';
    return date.toLocaleDateString('en-US', {
      month: 'short',
      day: 'numeric',
      year: 'numeric'
    });
  }

  function formatSpotTime(timestamp) {
    if (!timestamp) return '';
    const date = new Date(Number(timestamp));
    if (isNaN(date.getTime())) return '';
    return date.toLocaleTimeString('en-US', {
      hour: 'numeric',
      minute: '2-digit',
      hour12: true
    });
  }

  function formatSpotType(typeStr) {
    if (!typeStr) return null;
    const upper = String(typeStr).toUpperCase();
    switch (upper) {
      case 'EAT': return 'Eat';
      case 'CAFE': return 'Café';
      case 'DO': return 'Do';
      case 'SPOT': return 'Spot';
      default: return typeStr;
    }
  }

  function getInitials(name) {
    if (!name) return '??';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
      return (parts[0][0] + parts[1][0]).toUpperCase();
    }
    return name.substring(0, 2).toUpperCase();
  }

  function showError(msg) {
    document.getElementById('loading-state').classList.add('hidden');
    document.getElementById('log-content').classList.add('hidden');
    const errEl = document.getElementById('error-state');
    const msgEl = document.getElementById('error-state').querySelector('.error-text');
    if (msgEl && msg) msgEl.textContent = msg;
    errEl.classList.remove('hidden');
  }

  async function init() {
    const logId = getLogId();
    if (!logId) {
      showError('This log is not available.');
      return;
    }

    try {
      const resp = await fetch(`${FIRESTORE_URL}${encodeURIComponent(logId)}`);
      if (!resp.ok) {
        showError('This log is not available.');
        return;
      }

      const rawDoc = await resp.json();
      if (!rawDoc || !rawDoc.fields) {
        showError('This log is not available.');
        return;
      }

      const log = parseFirestoreFields(rawDoc.fields);

      if (!log.visibility || String(log.visibility).toUpperCase() !== 'PUBLIC') {
        showError('This log is not available.');
        return;
      }

      renderLog(log);
    } catch (e) {
      console.error('Failed to load log:', e);
      showError('This log is not available.');
    }
  }

  function renderLog(log) {
    document.getElementById('loading-state').classList.add('hidden');
    document.getElementById('error-state').classList.add('hidden');
    document.getElementById('log-content').classList.remove('hidden');

    // Author & Meta
    const authorName = log.authorName || 'Anonymous';
    document.getElementById('author-name').textContent = authorName;
    document.getElementById('author-avatar').textContent = getInitials(authorName);

    const dateStr = formatDate(log.startedAt || log.createdAt);
    const areaStr = log.area || '';
    const metaStr = areaStr ? `${areaStr} · ${dateStr}` : dateStr;
    document.getElementById('author-meta').textContent = metaStr;

    // Title & Caption
    document.getElementById('log-title').textContent = log.title || 'Untitled Log';

    const captionEl = document.getElementById('log-caption');
    if (log.caption && String(log.caption).trim()) {
      captionEl.textContent = log.caption;
      captionEl.classList.remove('hidden');
    } else {
      captionEl.classList.add('hidden');
    }

    // Tags
    const tagsContainer = document.getElementById('tags-container');
    tagsContainer.innerHTML = '';
    if (Array.isArray(log.tags) && log.tags.length > 0) {
      log.tags.forEach(tag => {
        const chip = document.createElement('span');
        chip.className = 'tag-chip';
        chip.textContent = String(tag).startsWith('#') ? tag : `#${tag}`;
        tagsContainer.appendChild(chip);
      });
      tagsContainer.classList.remove('hidden');
    } else {
      tagsContainer.classList.add('hidden');
    }

    // Stats
    const startedAt = Number(log.startedAt) || 0;
    const endedAt = Number(log.endedAt) || 0;
    const durationMs = endedAt > startedAt ? (endedAt - startedAt) : 0;
    const spotsCount = Array.isArray(log.spots) ? log.spots.length : 0;

    document.getElementById('stat-distance').textContent = formatDistance(log.distanceMeters);
    document.getElementById('stat-time').textContent = formatDuration(durationMs);
    document.getElementById('stat-spots').textContent = spotsCount;

    // Map & Spots rendering
    const rawRoute = Array.isArray(log.route) ? log.route : [];
    const routePoints = rawRoute.map(normalizePoint).filter(Boolean);

    const rawSpots = Array.isArray(log.spots) ? log.spots : [];
    const spots = rawSpots.map(s => ({
      ...s,
      location: normalizePoint(s.location)
    }));

    initMap(routePoints, log.segments || [], spots);
    renderSpotsList(spots);
  }

  function initMap(routePoints, segments, spots) {
    const map = L.map('map', {
      zoomControl: true,
      attributionControl: true
    });

    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
    }).addTo(map);

    const boundsLatLngs = [];

    if (routePoints.length >= 2) {
      routePoints.forEach(pt => boundsLatLngs.push([pt.lat, pt.lng]));

      let drawnAnySegment = false;

      if (Array.isArray(segments) && segments.length > 0) {
        segments.forEach(seg => {
          const fromIdx = Math.max(0, Math.min(Number(seg.from) || 0, routePoints.length - 1));
          const toIdx = Math.max(0, Math.min(Number(seg.to) || 0, routePoints.length - 1));

          if (fromIdx < toIdx) {
            const subList = routePoints.slice(fromIdx, toIdx + 1).map(pt => [pt.lat, pt.lng]);
            if (subList.length >= 2) {
              const mode = String(seg.mode || 'WALK').toUpperCase();
              const color = TRANSPORT_COLORS[mode] || TRANSPORT_COLORS.WALK;
              const options = {
                color: color,
                weight: 5,
                opacity: 0.9,
                lineCap: 'round',
                lineJoin: 'round'
              };

              if (mode === 'PLANE') {
                options.dashArray = '8, 8';
              }

              L.polyline(subList, options).addTo(map);
              drawnAnySegment = true;
            }
          }
        });
      }

      if (!drawnAnySegment) {
        const fullList = routePoints.map(pt => [pt.lat, pt.lng]);
        L.polyline(fullList, {
          color: TRANSPORT_COLORS.WALK,
          weight: 5,
          opacity: 0.9,
          lineCap: 'round',
          lineJoin: 'round'
        }).addTo(map);
      }
    }

    spots.forEach((spot, idx) => {
      if (spot.location) {
        const latLng = [spot.location.lat, spot.location.lng];
        boundsLatLngs.push(latLng);

        const icon = L.divIcon({
          className: 'spot-pin-container',
          html: `<div class="spot-pin-badge">${idx + 1}</div>`,
          iconSize: [28, 28],
          iconAnchor: [14, 14]
        });

        L.marker(latLng, { icon: icon }).addTo(map);
      }
    });

    if (boundsLatLngs.length > 0) {
      const bounds = L.latLngBounds(boundsLatLngs);
      map.fitBounds(bounds, { padding: [40, 40] });
    } else {
      map.setView([37.5665, 126.9780], 12);
    }
  }

  function renderSpotsList(spots) {
    const listEl = document.getElementById('spots-list');
    const noSpotsEl = document.getElementById('no-spots-text');
    listEl.innerHTML = '';

    if (!spots || spots.length === 0) {
      noSpotsEl.classList.remove('hidden');
      return;
    }

    noSpotsEl.classList.add('hidden');

    spots.forEach((spot, idx) => {
      const itemEl = document.createElement('div');
      itemEl.className = 'spot-item';

      const typeLabel = formatSpotType(spot.type);
      const timeStr = formatSpotTime(spot.time);

      let photoHtml = '';
      if (spot.photoUrl && String(spot.photoUrl).trim()) {
        photoHtml = `<img src="${escapeHtml(spot.photoUrl)}" alt="${escapeHtml(spot.title || 'Spot photo')}" class="spot-photo" loading="lazy" />`;
      }

      let noteHtml = '';
      if (spot.note && String(spot.note).trim()) {
        noteHtml = `<p class="spot-note">${escapeHtml(spot.note)}</p>`;
      }

      let typeHtml = '';
      if (typeLabel) {
        typeHtml = `<span class="spot-type-pill">${escapeHtml(typeLabel)}</span>`;
      }

      itemEl.innerHTML = `
        <div class="spot-timeline-col">
          <div class="spot-number-badge">${idx + 1}</div>
          <div class="spot-timeline-line"></div>
        </div>
        <div class="spot-content-card">
          <div class="spot-header">
            <div class="spot-title-row">
              <span class="spot-title">${escapeHtml(spot.title || `Spot ${idx + 1}`)}</span>
              ${typeHtml}
            </div>
            ${timeStr ? `<span class="spot-time">${escapeHtml(timeStr)}</span>` : ''}
          </div>
          ${photoHtml}
          ${noteHtml}
        </div>
      `;

      listEl.appendChild(itemEl);
    });
  }

  function escapeHtml(str) {
    if (!str) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
