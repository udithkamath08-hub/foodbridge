const FB_CACHE_NAME = 'foodbridge-pwa-v1';
const FB_OFFLINE_URL = '/pages/offline.html';
const FB_PRECACHE_ASSETS = [
  FB_OFFLINE_URL,
  '/css/style.css',
  '/js/api.js',
  '/js/i18n.js',
  '/js/layout.js',
  '/images/logo-leaf.svg',
  '/images/food-default.svg',
  '/images/icon-192.png',
  '/manifest.json',
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(FB_CACHE_NAME)
      .then((cache) => cache.addAll(FB_PRECACHE_ASSETS))
      .then(() => self.skipWaiting())
      .catch(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== FB_CACHE_NAME).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;

  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  // Always network-only for API endpoints
  if (url.pathname.startsWith('/api/')) return;

  // Network-first for HTML navigations with offline fallback
  if (req.mode === 'navigate' || (req.headers.get('accept') || '').includes('text/html')) {
    event.respondWith(
      fetch(req)
        .then((res) => {
          const copy = res.clone();
          caches.open(FB_CACHE_NAME).then((c) => c.put(req, copy)).catch(() => {});
          return res;
        })
        .catch(() => caches.match(req).then((hit) => hit || caches.match(FB_OFFLINE_URL)))
    );
    return;
  }

  // Stale-while-revalidate for CSS, JS, and images
  event.respondWith(
    caches.match(req).then((cached) => {
      const networkFetch = fetch(req)
        .then((res) => {
          if (res && res.status === 200) {
            const copy = res.clone();
            caches.open(FB_CACHE_NAME).then((c) => c.put(req, copy)).catch(() => {});
          }
          return res;
        })
        .catch(() => cached);
      return cached || networkFetch;
    })
  );
});
