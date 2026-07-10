'use strict';

const $ = (id) => document.getElementById(id);
const form = $('measurementForm');
const toast = $('toast');
let points = [];
let boundary = { type: 'FeatureCollection', features: [] };
let config = {};
let firstDataLoad = true;
let optionsInitialized = false;
let searchTimer = null;

const NETWORK_LABELS = {
  NO_SERVICE: 'No service',
  EMERGENCY_ONLY: 'Emergency only',
  '2G': '2G / GSM',
  '3G': '3G / UMTS',
  '4G_LTE': '4G / LTE',
  '4G_LTE_A': '4G+ / LTE-A',
  '5G_NSA': '5G NSA',
  '5G_SA': '5G SA',
  UNKNOWN: 'Unknown',
};

function networkLabel(value) { return NETWORK_LABELS[value] || value || '—'; }
function isNoService(value) { return ['NO_SERVICE', 'EMERGENCY_ONLY'].includes(value); }
function requiresRadioMetrics(value) { return ['4G_LTE', '4G_LTE_A', '5G_NSA', '5G_SA'].includes(value); }

function showToast(message, type = '') {
  toast.textContent = message;
  toast.className = `toast ${type}`.trim();
  window.clearTimeout(showToast.timer);
  showToast.timer = window.setTimeout(() => toast.classList.add('hidden'), 4200);
}

function escapeHtml(value) {
  return String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#039;');
}

function formatNumber(value, suffix = '', digits = 1) {
  if (value === null || value === undefined || value === '') return '—';
  const number = Number(value);
  if (!Number.isFinite(number)) return '—';
  return `${number.toFixed(digits)}${suffix}`;
}

function signalClass(rsrp) {
  const value = Number(rsrp);
  if (!Number.isFinite(value)) return 'unknown';
  if (value >= -80) return 'excellent';
  if (value >= -90) return 'good';
  if (value >= -100) return 'medium';
  return 'poor';
}

function markerColor(rsrp) {
  return {
    excellent: '#15803d', good: '#65a30d', medium: '#eab308',
    poor: '#dc2626', unknown: '#64748b',
  }[signalClass(rsrp)];
}

async function api(url, options = {}) {
  const response = await fetch(url, options);
  const contentType = response.headers.get('content-type') || '';
  const records = contentType.includes('application/json') ? await response.json() : await response.text();
  if (!response.ok) throw new Error(data?.error || `Request failed (${response.status})`);
  return records;
}

function localDateTimeValue(date = new Date()) {
  const shifted = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
  return shifted.toISOString().slice(0, 16);
}

class SimpleMap {
  constructor(container) {
    this.container = container;
    this.tileLayer = $('tileLayer');
    this.overlay = $('mapOverlay');
    this.popup = $('mapPopup');
    this.center = { lat: 0, lon: 0 };
    this.zoom = 2;
    this.tileUrl = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
    this.osmEnabled = true;
    this.points = [];
    this.boundary = null;
    this.currentPosition = null;
    this.tileCache = new Map();
    this.dragState = null;
    this.initEvents();
    new ResizeObserver(() => this.render()).observe(container);
  }

  worldSize() { return 256 * (2 ** this.zoom); }

  project(lat, lon) {
    const size = this.worldSize();
    const safeLat = Math.max(-85.05112878, Math.min(85.05112878, lat));
    const sin = Math.sin((safeLat * Math.PI) / 180);
    return {
      x: ((lon + 180) / 360) * size,
      y: (0.5 - Math.log((1 + sin) / (1 - sin)) / (4 * Math.PI)) * size,
    };
  }

  unproject(x, y) {
    const size = this.worldSize();
    const lon = (x / size) * 360 - 180;
    const n = Math.PI - (2 * Math.PI * y) / size;
    const lat = (180 / Math.PI) * Math.atan(Math.sinh(n));
    return { lat, lon };
  }

  viewport() {
    const width = this.container.clientWidth;
    const height = this.container.clientHeight;
    const centerWorld = this.project(this.center.lat, this.center.lon);
    return {
      width, height, centerWorld,
      left: centerWorld.x - width / 2,
      top: centerWorld.y - height / 2,
    };
  }

  latLonToScreen(lat, lon) {
    const view = this.viewport();
    const point = this.project(lat, lon);
    return { x: point.x - view.left, y: point.y - view.top };
  }

  configure({ lat, lon, zoom, tileUrl, osmEnabled }) {
    if (Number.isFinite(Number(lat)) && Number.isFinite(Number(lon))) {
      this.center = { lat: Number(lat), lon: Number(lon) };
    }
    if (Number.isFinite(Number(zoom))) this.zoom = Math.max(2, Math.min(20, Number(zoom)));
    if (tileUrl) this.tileUrl = String(tileUrl);
    if (osmEnabled !== undefined) this.osmEnabled = Boolean(osmEnabled);
    this.render();
  }

  setCenter(lat, lon, zoom = this.zoom) {
    this.center = { lat: Number(lat), lon: Number(lon) };
    this.zoom = Math.max(3, Math.min(20, Number(zoom)));
    this.render();
  }

  setOsmEnabled(enabled) {
    this.osmEnabled = Boolean(enabled);
    this.tileLayer.classList.toggle('offline', !this.osmEnabled);
    this.renderTiles();
  }

  setData({ points: nextPoints, boundary: nextBoundary }) {
    if (nextPoints) this.points = nextPoints;
    if (nextBoundary) this.boundary = nextBoundary;
    this.renderOverlay();
  }

  setCurrentPosition(position) {
    this.currentPosition = position;
    this.renderOverlay();
  }

  zoomBy(delta) {
    this.zoom = Math.max(3, Math.min(20, this.zoom + delta));
    this.render();
  }

  fitBounds(coords) {
    if (!coords.length) return;
    let minLat = Infinity, maxLat = -Infinity, minLon = Infinity, maxLon = -Infinity;
    for (const [lat, lon] of coords) {
      if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;
      minLat = Math.min(minLat, lat);
      maxLat = Math.max(maxLat, lat);
      minLon = Math.min(minLon, lon);
      maxLon = Math.max(maxLon, lon);
    }
    if (!Number.isFinite(minLat)) return;
    this.center = { lat: (minLat + maxLat) / 2, lon: (minLon + maxLon) / 2 };
    for (let zoom = 19; zoom >= 3; zoom -= 1) {
      this.zoom = zoom;
      const a = this.project(maxLat, minLon);
      const b = this.project(minLat, maxLon);
      if (Math.abs(b.x - a.x) <= this.container.clientWidth * 0.78 &&
          Math.abs(b.y - a.y) <= this.container.clientHeight * 0.78) break;
    }
    this.render();
  }

  initEvents() {
    this.container.addEventListener('pointerdown', (event) => {
      if (event.target.closest('.map-controls, .legend, .map-popup')) return;
      this.container.setPointerCapture(event.pointerId);
      this.dragState = {
        x: event.clientX,
        y: event.clientY,
        centerWorld: this.project(this.center.lat, this.center.lon),
      };
      this.container.classList.add('dragging');
      this.popup.classList.add('hidden');
    });

    this.container.addEventListener('pointermove', (event) => {
      if (!this.dragState) return;
      const dx = event.clientX - this.dragState.x;
      const dy = event.clientY - this.dragState.y;
      this.center = this.unproject(
        this.dragState.centerWorld.x - dx,
        this.dragState.centerWorld.y - dy,
      );
      this.render();
    });

    const stopDrag = () => {
      this.dragState = null;
      this.container.classList.remove('dragging');
    };
    this.container.addEventListener('pointerup', stopDrag);
    this.container.addEventListener('pointercancel', stopDrag);
    this.container.addEventListener('wheel', (event) => {
      event.preventDefault();
      this.zoomBy(event.deltaY < 0 ? 1 : -1);
    }, { passive: false });
  }

  render() {
    this.renderTiles();
    this.renderOverlay();
  }

  renderTiles() {
    if (!this.osmEnabled) {
      this.tileCache.forEach((img) => img.remove());
      this.tileCache.clear();
      this.tileLayer.classList.add('offline');
      return;
    }
    this.tileLayer.classList.remove('offline');
    const view = this.viewport();
    const tileSize = 256;
    const count = 2 ** this.zoom;
    const minX = Math.floor(view.left / tileSize);
    const maxX = Math.floor((view.left + view.width) / tileSize);
    const minY = Math.floor(view.top / tileSize);
    const maxY = Math.floor((view.top + view.height) / tileSize);
    const needed = new Set();

    for (let x = minX; x <= maxX; x += 1) {
      for (let y = minY; y <= maxY; y += 1) {
        if (y < 0 || y >= count) continue;
        const wrappedX = ((x % count) + count) % count;
        const key = `${this.zoom}/${wrappedX}/${y}/${x}`;
        needed.add(key);
        let img = this.tileCache.get(key);
        if (!img) {
          img = new Image();
          img.alt = '';
          img.decoding = 'async';
          img.referrerPolicy = 'no-referrer';
          img.src = this.tileUrl.replace('{z}', this.zoom).replace('{x}', wrappedX).replace('{y}', y);
          img.onerror = () => { img.style.visibility = 'hidden'; };
          this.tileLayer.appendChild(img);
          this.tileCache.set(key, img);
        }
        img.style.left = `${x * tileSize - view.left}px`;
        img.style.top = `${y * tileSize - view.top}px`;
        img.style.visibility = 'visible';
      }
    }

    for (const [key, img] of this.tileCache.entries()) {
      if (!needed.has(key)) {
        img.remove();
        this.tileCache.delete(key);
      }
    }
  }

  renderOverlay() {
    const width = this.container.clientWidth;
    const height = this.container.clientHeight;
    this.overlay.setAttribute('viewBox', `0 0 ${width} ${height}`);
    this.overlay.replaceChildren();
    this.renderBoundary();
    this.renderPoints();
    this.renderCurrentPosition();
  }

  addSvg(tag, attrs = {}) {
    const node = document.createElementNS('http://www.w3.org/2000/svg', tag);
    for (const [key, value] of Object.entries(attrs)) node.setAttribute(key, String(value));
    this.overlay.appendChild(node);
    return node;
  }

  geometryPaths(geometry) {
    if (!geometry) return [];
    if (geometry.type === 'Polygon') return geometry.coordinates;
    if (geometry.type === 'MultiPolygon') return geometry.coordinates.flat();
    return [];
  }

  renderBoundary() {
    const source = this.boundary;
    if (!source) return;
    let geometries = [];
    if (source.type === 'FeatureCollection') geometries = source.features.map((feature) => feature.geometry);
    else if (source.type === 'Feature') geometries = [source.geometry];
    else geometries = [source];

    for (const geometry of geometries) {
      for (const ring of this.geometryPaths(geometry)) {
        const path = ring.map(([lon, lat], index) => {
          const p = this.latLonToScreen(lat, lon);
          return `${index === 0 ? 'M' : 'L'} ${p.x.toFixed(2)} ${p.y.toFixed(2)}`;
        }).join(' ') + ' Z';
        this.addSvg('path', {
          d: path,
          fill: 'rgba(15, 92, 77, 0.08)',
          stroke: '#0f5c4d',
          'stroke-width': 2,
          'stroke-dasharray': '7 5',
        });
      }
    }
  }

  renderPoints() {
    for (const point of this.points) {
      const lat = Number(point.latitude);
      const lon = Number(point.longitude);
      if (!Number.isFinite(lat) || !Number.isFinite(lon)) continue;
      const screen = this.latLonToScreen(lat, lon);
      if (screen.x < -30 || screen.y < -30 ||
          screen.x > this.container.clientWidth + 30 ||
          screen.y > this.container.clientHeight + 30) continue;
      const circle = this.addSvg('circle', {
        cx: screen.x,
        cy: screen.y,
        r: 7,
        fill: markerColor(point.rsrp),
        stroke: '#ffffff',
        'stroke-width': 2.5,
        class: 'point-marker',
      });
      circle.style.pointerEvents = 'all';
      circle.style.cursor = 'pointer';
      circle.addEventListener('click', (event) => {
        event.stopPropagation();
        this.showPointPopup(point, screen.x, screen.y);
      });
    }
  }

  renderCurrentPosition() {
    if (!this.currentPosition) return;
    const p = this.latLonToScreen(this.currentPosition.lat, this.currentPosition.lon);
    const radius = Math.max(8, Math.min(60, (Number(this.currentPosition.accuracy) || 10) / 2));
    this.addSvg('circle', {
      cx: p.x, cy: p.y, r: radius,
      fill: 'rgba(37, 99, 235, .10)',
      stroke: 'rgba(37, 99, 235, .35)',
      'stroke-width': 1.5,
    });
    this.addSvg('circle', {
      cx: p.x, cy: p.y, r: 7,
      fill: '#2563eb', stroke: '#ffffff', 'stroke-width': 3,
    });
  }

  showPointPopup(point, x, y) {
    const routePoint = `${point.route_code || '—'}-${point.point_code || '—'}`;
    this.popup.innerHTML = `
      <strong>${escapeHtml(point.project_code || 'DEFAULT')} · ${escapeHtml(routePoint)}</strong>
      ${escapeHtml(point.area_name || '')}<br>
      ${escapeHtml(point.operator)} · ${escapeHtml(networkLabel(point.network_type))}<br>
      Band: ${escapeHtml(point.band || '—')} · CI: ${escapeHtml(point.ci || '—')} · PCI: ${escapeHtml(point.pci ?? '—')}<br>
      RSRP: ${escapeHtml(formatNumber(point.rsrp, ' dBm'))}<br>
      RSRQ: ${escapeHtml(formatNumber(point.rsrq, ' dB'))}<br>
      SINR: ${escapeHtml(formatNumber(point.sinr, ' dB'))}<br>
      Accuracy: ${escapeHtml(formatNumber(point.accuracy, ' m'))}<br>
      Surveyor: ${escapeHtml(point.surveyor)}
    `;
    this.popup.classList.remove('hidden');
    const popupWidth = 300;
    const left = Math.min(this.container.clientWidth - popupWidth - 8, Math.max(8, x + 12));
    const top = Math.min(this.container.clientHeight - 185, Math.max(8, y - 25));
    this.popup.style.left = `${left}px`;
    this.popup.style.top = `${top}px`;
  }
}


const map = new SimpleMap($('map'));

function geoJsonCoordinates(source) {
  const result = [];
  function visitGeometry(geometry) {
    if (!geometry) return;
    if (geometry.type === 'Polygon') geometry.coordinates.flat().forEach(([lon, lat]) => result.push([lat, lon]));
    else if (geometry.type === 'MultiPolygon') geometry.coordinates.flat(2).forEach(([lon, lat]) => result.push([lat, lon]));
  }
  if (!source) return result;
  if (source.type === 'FeatureCollection') source.features.forEach((feature) => visitGeometry(feature.geometry));
  else if (source.type === 'Feature') visitGeometry(source.geometry);
  else visitGeometry(source);
  return result;
}

function activeProjectCode() {
  return $('projectFilter').value || $('project_code').value.trim().toUpperCase() || config.default_project_code || 'DEFAULT';
}

function fitAllData({ silent = false } = {}) {
  const coords = points.map((point) => [Number(point.latitude), Number(point.longitude)]);
  coords.push(...geoJsonCoordinates(boundary));
  if ($('latitude').value && $('longitude').value) coords.push([Number($('latitude').value), Number($('longitude').value)]);
  const valid = coords.filter(([lat, lon]) => Number.isFinite(lat) && Number.isFinite(lon));
  if (!valid.length) {
    map.setCenter(config.default_latitude || 0, config.default_longitude || 0, config.default_zoom || 2);
    if (!silent) showToast('No boundary or survey points are available.', 'error');
    return;
  }
  map.fitBounds(valid);
}

function queryParams() {
  const params = new URLSearchParams();
  const entries = [
    ['project', $('projectFilter').value],
    ['operator', $('operatorFilter').value],
    ['route', $('routeFilter').value],
    ['surveyor', $('surveyorFilter').value],
    ['network', $('networkFilter').value],
    ['q', $('searchFilter').value.trim()],
  ];
  for (const [key, value] of entries) if (value) params.set(key, value);
  return params;
}

function querySuffix() {
  const params = queryParams();
  return params.toString() ? `?${params.toString()}` : '';
}

async function loadConfig() {
  const records = await api('/api/v3/config');
  config = records.config || {};
  document.title = config.dashboard_title || 'Open Connectivity Audit';
  $('dashboardTitle').textContent = config.dashboard_title || 'Open Connectivity Audit';
  $('dashboardSubtitle').textContent = config.dashboard_subtitle || '';
  $('activeProjectName').textContent = config.default_project_name || 'Connectivity Survey';
  $('activeAreaName').textContent = [config.default_area_name, config.default_country].filter(Boolean).join(' · ') || 'Survey Area';
  $('mapAttribution').textContent = config.tile_attribution || '© OpenStreetMap contributors';
  $('osmToggle').checked = Boolean(config.enable_online_basemap);
  map.configure({
    lat: config.default_latitude, lon: config.default_longitude,
    zoom: config.default_zoom, tileUrl: config.tile_url,
    osmEnabled: config.enable_online_basemap,
  });
  const fields = [
    'dashboard_title', 'dashboard_subtitle', 'organization', 'default_project_code',
    'default_project_name', 'default_area_name', 'default_country',
    'default_latitude', 'default_longitude', 'default_zoom',
  ];
  fields.forEach((field) => { const element = $(`cfg_${field}`); if (element) element.value = config[field] ?? ''; });
  $('cfg_enable_online_basemap').checked = Boolean(config.enable_online_basemap);

  if (!$('project_code').value) $('project_code').value = config.default_project_code || 'DEFAULT';
  if (!$('project_name').value) $('project_name').value = config.default_project_name || '';
  if (!$('area_name').value) $('area_name').value = config.default_area_name || '';
  if (!$('country').value) $('country').value = config.default_country || '';
}

async function loadPoints() {
  const records = await api(`/api/v3/points${querySuffix()}`);
  points = records.measurements || [];
  renderTable();
  map.setData({ points });
  $('filterCount').textContent = `${points.length} records tampil`;
}

async function loadBoundary() {
  const project = activeProjectCode();
  boundary = await api(`/api/v3/boundary?project=${encodeURIComponent(project)}`);
  map.setData({ boundary });
}

async function loadSummary() {
  const records = await api(`/api/v3/summary${querySuffix()}`);
  $('sumTotal').textContent = records.total;
  $('sumPoor').textContent = records.poor;
  $('sumNoService').textContent = records.no_service;
  $('sumOperator').textContent = records.operator_count;
  $('lastUpdated').textContent = records.latest
    ? `Latest record: ${new Date(data.latest).toLocaleString()}`
    : 'No records yet';
}

function replaceOptions(select, values, firstLabel, labelFn = (value) => value) {
  const current = select.value;
  select.innerHTML = `<option value="">${escapeHtml(firstLabel)}</option>` +
    values.map((value) => `<option value="${escapeHtml(value)}">${escapeHtml(labelFn(value))}</option>`).join('');
  if ([...select.options].some((option) => option.value === current)) select.value = current;
}

async function loadOptions() {
  const records = await api('/api/v3/options');
  replaceOptions($('projectFilter'), records.projects || [], 'All projects');
  replaceOptions($('operatorFilter'), records.operators || [], 'All operators');
  replaceOptions($('routeFilter'), records.routes || [], 'All routes');
  replaceOptions($('surveyorFilter'), records.surveyors || [], 'All surveyors');
  replaceOptions($('networkFilter'), records.networks || [], 'All networks', networkLabel);
  if (!optionsInitialized && !$('projectFilter').value && config.default_project_code && (data.projects || []).includes(config.default_project_code)) {
    $('projectFilter').value = config.default_project_code;
  }
  optionsInitialized = true;
}

async function refreshAll({ quiet = false, fit = false } = {}) {
  try {
    const health = await api('/api/v3/health');
    if (health.api_version !== 3) throw new Error('Dashboard API version mismatch.');
    await loadOptions();
    await Promise.all([loadPoints(), loadSummary(), loadBoundary()]);
    $('serverStatus').textContent = `Server connected · ${health.total} records`;
    $('serverStatus').className = 'status-pill online';
    $('exportCsvLink').href = `/export.csv${querySuffix()}`;
    if (fit || firstDataLoad) {
      fitAllData({ silent: true });
      firstDataLoad = false;
    }
    if (!quiet) showToast('Data refreshed.', 'success');
  } catch (error) {
    $('serverStatus').textContent = 'Server unavailable';
    $('serverStatus').className = 'status-pill offline';
    if (!quiet) showToast(error.message, 'error');
  }
}

function renderTable() {
  const body = $('dataBody');
  if (!points.length) {
    body.innerHTML = '<tr><td colspan="13">No records yet yang sesuai dengan filter.</td></tr>';
    return;
  }
  body.innerHTML = points.slice(0, 500).map((point) => {
    const category = signalClass(point.rsrp);
    const routePoint = `${point.route_code || '—'}-${point.point_code || '—'}`;
    return `
      <tr>
        <td><strong>${escapeHtml(point.project_code || 'DEFAULT')}</strong><span class="data-subtext">${escapeHtml(point.area_name || point.project_name || '')}</span></td>
        <td>${escapeHtml(new Date(point.measured_at).toLocaleString())}</td>
        <td><span class="route-chip">${escapeHtml(routePoint)}</span><span class="data-subtext">${escapeHtml(point.device_name || 'Device not recorded')}</span></td>
        <td>${escapeHtml(point.operator)}</td>
        <td>${escapeHtml(networkLabel(point.network_type))}</td>
        <td>${escapeHtml(point.band || '—')}</td>
        <td>${escapeHtml(point.ci || '—')}<span class="data-subtext">PCI ${escapeHtml(point.pci ?? '—')}</span></td>
        <td><span class="signal-chip ${category}">${escapeHtml(formatNumber(point.rsrp))}</span></td>
        <td>${escapeHtml(formatNumber(point.rsrq))}</td>
        <td>${escapeHtml(formatNumber(point.sinr))}</td>
        <td>${escapeHtml(formatNumber(point.accuracy, ' m'))}</td>
        <td>${escapeHtml(point.surveyor)}</td>
        <td><button class="icon-button" type="button" records-delete-id="${point.id}" title="Delete">Delete</button></td>
      </tr>`;
  }).join('');
}

function updateGpsFields(position, centerMap = true) {
  const { latitude, longitude, accuracy } = position.coords;
  $('latitude').value = latitude.toFixed(7);
  $('longitude').value = longitude.toFixed(7);
  $('accuracy').value = Number.isFinite(accuracy) ? accuracy.toFixed(1) : '';
  $('gpsBadge').textContent = Number.isFinite(accuracy) ? `Accuracy ±${accuracy.toFixed(0)} m` : 'GPS found';
  $('gpsBadge').className = `badge ${accuracy <= 30 ? 'good' : 'warn'}`;
  map.setCurrentPosition({ lat: latitude, lon: longitude, accuracy });
  if (centerMap) map.setCenter(latitude, longitude, Math.max(map.zoom, 17));
}

function geolocationError(error) {
  const messages = {
    1: 'Location permission was denied. Enable browser location permission.',
    2: 'Location is unavailable. Make sure GPS is enabled.',
    3: 'Location timed out. Try again in an open area.',
  };
  showToast(messages[error.code] || error.message || 'Unable to capture GPS.', 'error');
}

$('getLocationBtn').addEventListener('click', () => {
  if (!navigator.geolocation) return showToast('This browser does not support geolocation.', 'error');
  $('getLocationBtn').disabled = true;
  navigator.geolocation.getCurrentPosition(
    (position) => { updateGpsFields(position); $('getLocationBtn').disabled = false; showToast('GPS coordinates captured.', 'success'); },
    (error) => { $('getLocationBtn').disabled = false; geolocationError(error); },
    { enableHighAccuracy: true, timeout: 20000, maximumAge: 0 },
  );
});

$('useMapCenterBtn').addEventListener('click', () => {
  $('latitude').value = map.center.lat.toFixed(7);
  $('longitude').value = map.center.lon.toFixed(7);
  if (!$('accuracy').value) $('accuracy').value = '10';
  $('gpsBadge').textContent = 'Coordinates from map centre';
  $('gpsBadge').className = 'badge warn';
  map.setCurrentPosition({ lat: map.center.lat, lon: map.center.lon, accuracy: Number($('accuracy').value) });
});

function toggleRadioFields() {
  const network = $('network_type').value;
  const disabled = isNoService(network);
  const required = requiresRadioMetrics(network);
  $('radioFields').classList.toggle('disabled-fields', disabled);
  ['band', 'ci', 'pci', 'rsrp', 'rsrq', 'sinr'].forEach((id) => {
    const input = $(id);
    input.disabled = disabled;
    input.required = required;
    if (disabled) input.value = '';
  });
  $('radioHint').textContent = disabled
    ? 'Blindspot mode: radio metrics are cleared.'
    : required
      ? 'Band, CI/NCI, PCI, RSRP, RSRQ, and SINR/SNR are required for 4G/5G.'
      : 'For 2G/3G or unknown networks, enter only the metrics available.';
}
$('network_type').addEventListener('change', toggleRadioFields);

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const saveBtn = $('saveBtn');
  const payload = {
    project_code: $('project_code').value.trim().toUpperCase(),
    project_name: $('project_name').value.trim(),
    area_name: $('area_name').value.trim(),
    country: $('country').value.trim(),
    measured_at: new Date($('measured_at').value).toISOString(),
    surveyor: $('surveyor').value.trim(),
    route_code: $('route_code').value.trim().toUpperCase(),
    point_code: $('point_code').value.trim().toUpperCase(),
    latitude: $('latitude').value,
    longitude: $('longitude').value,
    accuracy: $('accuracy').value,
    operator: $('operator').value.trim(),
    network_type: $('network_type').value,
    band: $('band').value.trim(), ci: $('ci').value.trim(), pci: $('pci').value,
    rsrp: $('rsrp').value, rsrq: $('rsrq').value, sinr: $('sinr').value,
    device_name: 'Dashboard manual entry',
  };
  ['project_code', 'project_name', 'area_name', 'country', 'surveyor', 'operator', 'route_code']
    .forEach((id) => localStorage.setItem(`oca-${id}`, payload[id] || ''));
  saveBtn.disabled = true;
  saveBtn.textContent = 'Saving...';
  try {
    await api('/api/v3/manual', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
    ['point_code', 'latitude', 'longitude', 'accuracy', 'band', 'ci', 'pci', 'rsrp', 'rsrq', 'sinr']
      .forEach((id) => { $(id).value = ''; });
    $('measured_at').value = localDateTimeValue();
    $('gpsBadge').textContent = 'GPS not captured';
    $('gpsBadge').className = 'badge neutral';
    map.setCurrentPosition(null);
    await refreshAll({ quiet: true });
    showToast('Manual record saved.', 'success');
  } catch (error) { showToast(error.message, 'error'); }
  finally { saveBtn.disabled = false; saveBtn.textContent = 'Save Manual Record'; }
});

$('dataBody').addEventListener('click', async (event) => {
  const button = event.target.closest('[data-delete-id]');
  if (!button || !window.confirm('Delete records pengukuran ini?')) return;
  try {
    await api(`/api/v3/points/${button.dataset.deleteId}`, { method: 'DELETE' });
    await refreshAll({ quiet: true });
    showToast('Record deleted.', 'success');
  } catch (error) { showToast(error.message, 'error'); }
});

$('boundaryForm').addEventListener('submit', async (event) => {
  event.preventDefault();
  const file = $('boundaryFile').files[0];
  if (!file) return showToast('Select a GeoJSON boundary file.', 'error');
  const project = activeProjectCode();
  const records = new FormData();
  records.append('file', file);
  records.append('project', project);
  try {
    await api('/api/v3/boundary', { method: 'POST', body: records });
    await loadBoundary();
    fitAllData();
    showToast(`Boundary for project ${project} uploaded.`, 'success');
  } catch (error) { showToast(error.message, 'error'); }
});

$('deleteBoundaryBtn').addEventListener('click', async () => {
  const project = activeProjectCode();
  if (!window.confirm(`Delete batas GeoJSON untuk proyek ${project}?`)) return;
  try {
    await api(`/api/v3/boundary?project=${encodeURIComponent(project)}`, { method: 'DELETE' });
    boundary = { type: 'FeatureCollection', features: [] };
    map.setData({ boundary });
    showToast('Boundary deleted.', 'success');
  } catch (error) { showToast(error.message, 'error'); }
});

$('settingsForm').addEventListener('submit', async (event) => {
  event.preventDefault();
  const payload = {
    dashboard_title: $('cfg_dashboard_title').value.trim(),
    dashboard_subtitle: $('cfg_dashboard_subtitle').value.trim(),
    organization: $('cfg_organization').value.trim(),
    default_project_code: $('cfg_default_project_code').value.trim().toUpperCase(),
    default_project_name: $('cfg_default_project_name').value.trim(),
    default_area_name: $('cfg_default_area_name').value.trim(),
    default_country: $('cfg_default_country').value.trim(),
    default_latitude: $('cfg_default_latitude').value,
    default_longitude: $('cfg_default_longitude').value,
    default_zoom: $('cfg_default_zoom').value,
    enable_online_basemap: $('cfg_enable_online_basemap').checked,
  };
  try {
    await api('/api/v3/config', { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
    await loadConfig();
    await refreshAll({ quiet: true, fit: true });
    showToast('Dashboard settings saved.', 'success');
  } catch (error) { showToast(error.message, 'error'); }
});

function triggerFilterReload() {
  Promise.all([loadPoints(), loadSummary(), loadBoundary()])
    .then(() => { $('exportCsvLink').href = `/export.csv${querySuffix()}`; })
    .catch((error) => showToast(error.message, 'error'));
}

['projectFilter', 'operatorFilter', 'routeFilter', 'surveyorFilter', 'networkFilter']
  .forEach((id) => $(id).addEventListener('change', triggerFilterReload));
$('searchFilter').addEventListener('input', () => {
  window.clearTimeout(searchTimer);
  searchTimer = window.setTimeout(triggerFilterReload, 300);
});
$('osmToggle').addEventListener('change', (event) => map.setOsmEnabled(event.target.checked));
$('fitDataBtn').addEventListener('click', () => fitAllData());
$('refreshBtn').addEventListener('click', () => refreshAll());
$('zoomIn').addEventListener('click', () => map.zoomBy(1));
$('zoomOut').addEventListener('click', () => map.zoomBy(-1));

function restorePreferences() {
  const ids = ['project_code', 'project_name', 'area_name', 'country', 'surveyor', 'operator', 'route_code'];
  ids.forEach((id) => { const value = localStorage.getItem(`oca-${id}`); if (value) $(id).value = value; });
  $('measured_at').value = localDateTimeValue();
}

async function start() {
  restorePreferences();
  toggleRadioFields();
  if (!window.isSecureContext && location.hostname !== 'localhost' && location.hostname !== '127.0.0.1') {
    $('gpsHint').textContent = 'Browser GPS may be blocked over local HTTP. Use the Android app for primary field surveys.';
  }
  try {
    await loadConfig();
    await refreshAll({ quiet: true, fit: true });
  } catch (error) { showToast(error.message, 'error'); }
  map.render();
  window.setInterval(() => refreshAll({ quiet: true }), 20000);
}

start();
