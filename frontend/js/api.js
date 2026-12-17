/**
 * FoodBridge Centralized API & Auth Utility (frontend/js/api.js)
 * - Automatically attaches Authorization: Bearer <token> header
 * - Displays top loading indicator during active API requests
 * - Handles 401/403 redirects to /pages/login.html
 * - Displays Bootstrap 5 toast alerts for errors and success messages
 */

const FB_TOKEN_KEY = 'fb_jwt_token';
const FB_USER_KEY = 'fb_current_user';
const FB_USER_SYNC_KEY = 'fb_user_synced_at';
const FB_USER_CACHE_TTL_MS = 60 * 1000;

(() => {
  if (typeof document !== 'undefined') {
    document.documentElement.setAttribute('data-bs-theme', 'dark');
    if (document.head && !document.querySelector('meta[name="color-scheme"]')) {
      const m = document.createElement('meta');
      m.name = 'color-scheme';
      m.content = 'dark';
      document.head.appendChild(m);
    }
  }
})();

const FoodBridgeAPI = (() => {
  let inflightCount = 0;

  function getToken() { return localStorage.getItem(FB_TOKEN_KEY); }

  function getUser() {
    try {
      const raw = localStorage.getItem(FB_USER_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch { return null; }
  }

  function saveSession(token, user) {
    if (token) localStorage.setItem(FB_TOKEN_KEY, token);
    if (user) {
      localStorage.setItem(FB_USER_KEY, JSON.stringify(user));
      localStorage.setItem(FB_USER_SYNC_KEY, String(Date.now()));
    }
  }

  const FB_GET_CACHE_PREFIX = 'fb_get_cache:';
  const FB_GET_CACHE_TTL_MS = 20 * 1000;

  function clearGetCache() {
    try {
      const keys = [];
      for (let i = 0; i < sessionStorage.length; i++) {
        const k = sessionStorage.key(i);
        if (k && k.startsWith(FB_GET_CACHE_PREFIX)) keys.push(k);
      }
      keys.forEach((k) => sessionStorage.removeItem(k));
    } catch {}
  }

  function isCacheableGet(path) {
    return path.startsWith('/admin/')
      || path.startsWith('/dashboard/')
      || path === '/analytics/demand-forecast'
      || path === '/ngos'
      || path === '/deliveries/leaderboard'
      || path === '/public/stats';
  }

  function clearSession() {
    localStorage.removeItem(FB_TOKEN_KEY);
    localStorage.removeItem(FB_USER_KEY);
    localStorage.removeItem(FB_USER_SYNC_KEY);
    clearGetCache();
  }

  function roleDashboardUrl(role) {
    switch (role) {
      case 'DONOR': return '/pages/donor-dashboard.html';
      case 'NGO': return '/pages/ngo-dashboard.html';
      case 'VOLUNTEER': return '/pages/volunteer-dashboard.html';
      case 'ADMIN': return '/pages/admin-dashboard.html';
      default: return '/pages/marketplace.html';
    }
  }

  function setLoadingBar(active) {
    let bar = document.getElementById('fb-top-loader');
    if (!bar && document.body) {
      bar = document.createElement('div');
      bar.id = 'fb-top-loader';
      bar.style.cssText = 'position:fixed;top:0;left:0;right:0;height:3px;z-index:2000;background:linear-gradient(90deg,#15803d,#f97316,#16a34a);transition:opacity 0.2s ease;opacity:0;pointer-events:none;';
      document.body.appendChild(bar);
    }
    if (bar) bar.style.opacity = active ? '1' : '0';
  }

  function ensureToastContainer() {
    let container = document.getElementById('fb-toast-container');
    if (!container) {
      container = document.createElement('div');
      container.id = 'fb-toast-container';
      container.className = 'toast-container position-fixed bottom-0 end-0 p-3';
      container.style.zIndex = '1090';
      document.body.appendChild(container);
    }
    return container;
  }

  function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function showToast(message, variant = 'success') {
    const container = ensureToastContainer();
    const bgMap = { success: 'text-bg-success', danger: 'text-bg-danger', warning: 'text-bg-warning', info: 'text-bg-primary' };
    const iconMap = { success: 'bi-check-circle-fill', danger: 'bi-exclamation-triangle-fill', warning: 'bi-exclamation-circle-fill', info: 'bi-info-circle-fill' };

    const el = document.createElement('div');
    el.className = `toast align-items-center ${bgMap[variant] || 'text-bg-dark'} border-0 shadow`;
    el.setAttribute('role', 'alert');
    el.innerHTML = `
      <div class="d-flex">
        <div class="toast-body d-flex align-items-center gap-2 small fw-semibold">
          <i class="bi ${iconMap[variant] || 'bi-info-circle'}"></i>
          <span>${escapeHtml(message)}</span>
        </div>
        <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast"></button>
      </div>`;
    container.appendChild(el);
    if (window.bootstrap?.Toast) {
      const toast = new window.bootstrap.Toast(el, { delay: 4200 });
      toast.show();
      el.addEventListener('hidden.bs.toast', () => el.remove());
    } else {
      setTimeout(() => el.remove(), 4200);
    }
  }

  async function request(path, { method = 'GET', body = null, isFormData = false, silentError = false, skipAuthRedirect = false, noCache = false } = {}) {
    const upperMethod = (method || 'GET').toUpperCase();
    const canCache = upperMethod === 'GET' && !noCache && isCacheableGet(path);
    const cacheKey = FB_GET_CACHE_PREFIX + path;
    if (canCache) {
      try {
        const raw = sessionStorage.getItem(cacheKey);
        if (raw) {
          const parsed = JSON.parse(raw);
          if (parsed && (Date.now() - parsed.ts) < FB_GET_CACHE_TTL_MS) {
            return parsed.data;
          }
        }
      } catch {}
    }

    const headers = {};
    const token = getToken();
    if (token) headers['Authorization'] = `Bearer ${token}`;
    if (body && !isFormData) headers['Content-Type'] = 'application/json';

    inflightCount++;
    setLoadingBar(true);

    let response;
    try {
      response = await fetch(`/api${path}`, {
        method: upperMethod,
        headers,
        body: body ? (isFormData ? body : JSON.stringify(body)) : undefined,
      });
    } catch (networkErr) {
      inflightCount = Math.max(0, inflightCount - 1);
      if (inflightCount === 0) setLoadingBar(false);
      if (!silentError) showToast('Network error: Unable to reach FoodBridge server.', 'danger');
      throw networkErr;
    }

    inflightCount = Math.max(0, inflightCount - 1);
    if (inflightCount === 0) setLoadingBar(false);

    const rawText = await response.text();
    let data = null;
    try { data = rawText ? JSON.parse(rawText) : null; } catch { data = { message: rawText }; }

    if (!response.ok) {
      const msg = data?.message || `Request failed (${response.status})`;
      if ((response.status === 401 || response.status === 403) && !skipAuthRedirect) {
        const isAuthPage = ['/login.html', '/register.html'].some((p) => window.location.pathname.endsWith(p));
        if (response.status === 401 && !isAuthPage) {
          clearSession();
          showToast('Session expired. Redirecting to sign in...', 'warning');
          setTimeout(() => { window.location.href = '/pages/login.html'; }, 800);
        } else if (response.status === 403) {
          showToast(msg || 'Access denied for your account role.', 'danger');
          if (!getToken() && !isAuthPage) setTimeout(() => { window.location.href = '/pages/login.html'; }, 900);
        } else if (!silentError) {
          showToast(msg, 'danger');
        }
      } else if (!silentError) {
        showToast(msg, 'danger');
      }
      const err = new Error(msg);
      err.status = response.status;
      err.data = data;
      throw err;
    }
    if (upperMethod !== 'GET' && !path.startsWith('/ai/') && !path.startsWith('/public/datasets/')) {
      clearGetCache();
    } else if (canCache) {
      try { sessionStorage.setItem(cacheKey, JSON.stringify({ ts: Date.now(), data })); } catch {}
    }
    return data;
  }

  async function refreshUser(force = false) {
    if (!getToken()) return null;
    const cached = getUser();
    const lastSync = Number(localStorage.getItem(FB_USER_SYNC_KEY) || 0);
    if (!force && cached && (Date.now() - lastSync) < FB_USER_CACHE_TTL_MS) {
      return cached;
    }
    try {
      const profile = await request('/auth/me', { silentError: true, skipAuthRedirect: true });
      saveSession(getToken(), profile);
      return profile;
    } catch {
      clearSession();
      return null;
    }
  }

  async function requireRole(allowedRoles) {
    if (!getToken()) { window.location.href = '/pages/login.html'; return null; }
    const user = await refreshUser();
    if (!user) { window.location.href = '/pages/login.html'; return null; }
    if (allowedRoles && !allowedRoles.includes(user.role)) {
      showToast('Redirecting to your authorized workspace...', 'warning');
      window.location.href = roleDashboardUrl(user.role);
      return null;
    }
    return user;
  }

  async function downloadProtectedFile(url, filename) {
    const token = getToken();
    if (!token) {
      window.location.href = '/pages/login.html';
      return;
    }
    inflightCount++;
    setLoadingBar(true);
    try {
      const res = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
      if (!res.ok) {
        if (res.status === 401) {
          clearSession();
          window.location.href = '/pages/login.html';
          return;
        }
        throw new Error(`Download failed (${res.status})`);
      }
      const blob = await res.blob();
      const objUrl = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = objUrl;
      a.download = filename;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(objUrl), 5000);
      showToast(`Downloaded ${filename}`, 'success');
    } catch (err) {
      showToast(err.message || 'Unable to download file', 'danger');
    } finally {
      inflightCount = Math.max(0, inflightCount - 1);
      if (inflightCount === 0) setLoadingBar(false);
    }
  }

  return {
    getToken, getUser, saveSession, clearSession, roleDashboardUrl, showToast, escapeHtml, request, refreshUser, requireRole, downloadProtectedFile,

    // Auth & Profile
    login: (email, password) => request('/auth/login', { method: 'POST', body: { email, password }, skipAuthRedirect: true }),
    register: (payload) => request('/auth/register', { method: 'POST', body: payload, skipAuthRedirect: true }),
    updateProfile: (payload) => request('/profile', { method: 'PUT', body: payload }),
    verificationStatus: () => request('/auth/verification/status'),
    sendVerificationOtp: (channel) => request('/auth/verification/send', { method: 'POST', body: { channel } }),
    verifyOtpCode: (channel, code) => request('/auth/verification/verify', { method: 'POST', body: { channel, code } }),

    // Public & Food Science Datasets
    publicStats: () => request('/public/stats', { silentError: true, skipAuthRedirect: true }),
    publicDemoAccounts: () => request('/public/demo-accounts', { silentError: true, skipAuthRedirect: true }),
    foodSafetyDatasets: () => request('/public/datasets/food-safety', { silentError: true, skipAuthRedirect: true }),
    analyzeFood: (payload) => request('/public/datasets/analyze', { method: 'POST', body: payload, silentError: true, skipAuthRedirect: true }),
    submitContact: (payload) => request('/public/contact', { method: 'POST', body: payload, skipAuthRedirect: true }),

    // AI Assistant (Gemini) & Demand Prediction
    aiChat: (message, previousInteractionId = null, language = null) => {
      const lang = language || (typeof localStorage !== 'undefined' ? localStorage.getItem('fb_lang') || 'en' : 'en');
      return request('/ai/chat', { method: 'POST', body: { message, previousInteractionId, language: lang }, silentError: true, skipAuthRedirect: true });
    },
    demandForecast: (refresh = false) =>
      request(`/analytics/demand-forecast${refresh ? '?refresh=true' : ''}`, { noCache: refresh }),

    // Reports & Certificates
    downloadDonorCertificate: () => downloadProtectedFile('/api/reports/donor/certificate.pdf', 'foodbridge-impact-certificate.pdf'),
    exportDonationsCsv: () => downloadProtectedFile('/api/reports/export/donations.csv', 'foodbridge-donations.csv'),
    exportUsersCsv: () => downloadProtectedFile('/api/reports/export/users.csv', 'foodbridge-users.csv'),
    exportDeliveriesCsv: () => downloadProtectedFile('/api/reports/export/deliveries.csv', 'foodbridge-deliveries.csv'),

    // Donations (canonical /api/donations)
    browseListings: (params = {}) => {
      const qs = new URLSearchParams();
      Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') qs.set(k, v); });
      return request(`/donations${qs.toString() ? `?${qs}` : ''}`, { skipAuthRedirect: true });
    },
    listingById: (id) => request(`/donations/${id}`, { skipAuthRedirect: true }),
    listingMatches: (id) => request(`/donations/${id}/matches`, { skipAuthRedirect: true }),
    listingDistribution: (id) => request(`/donations/${id}/requests`, { skipAuthRedirect: true }),
    myListings: () => request('/donations/my'),
    createListing: (payload) => request('/donations', { method: 'POST', body: payload }),
    updateListing: (id, payload) => request(`/donations/${id}`, { method: 'PUT', body: payload }),
    cancelListing: (id) => request(`/donations/${id}`, { method: 'DELETE' }),
    uploadImage: (file) => {
      const fd = new FormData();
      fd.append('file', file);
      return request('/uploads', { method: 'POST', body: fd, isFormData: true });
    },

    // NGOs
    listNgos: () => request('/ngos', { skipAuthRedirect: true }),
    ngoById: (id) => request(`/ngos/${id}`, { skipAuthRedirect: true }),
    verifyNgo: (id, status) => request(`/ngos/${id}/verify`, { method: 'PUT', body: { status } }),

    // Requests
    createRequest: (payload) => request('/requests', { method: 'POST', body: payload }),
    myRequests: () => request('/requests/my'),
    incomingRequests: () => request('/requests/incoming'),
    approveRequest: (id) => request(`/requests/${id}/accept`, { method: 'PUT' }),
    rejectRequest: (id) => request(`/requests/${id}/reject`, { method: 'PUT' }),
    cancelRequest: (id) => request(`/requests/${id}/cancel`, { method: 'POST' }),
    confirmReceipt: (id) => request(`/requests/${id}/confirm-receipt`, { method: 'POST' }),
    submitRating: (id, payload) => request(`/requests/${id}/feedback`, { method: 'POST', body: payload }),

    // Volunteer Assignments & Deliveries
    createAssignment: (payload) => request('/assignments', { method: 'POST', body: payload }),
    openDeliveries: (city) => request(`/assignments${city ? `?city=${encodeURIComponent(city)}` : ''}`),
    myDeliveries: () => request('/deliveries/my'),
    myOptimizedRoute: (lat = null, lng = null) => {
      const qs = new URLSearchParams();
      if (lat !== null && lat !== undefined) qs.set('lat', lat);
      if (lng !== null && lng !== undefined) qs.set('lng', lng);
      return request(`/deliveries/my/optimized-route${qs.toString() ? `?${qs}` : ''}`, { noCache: true });
    },
    deliveryById: (id, noCache = false) => request(`/deliveries/${id}`, { noCache }),
    deliveryByRequest: (requestId) => request(`/deliveries/by-request/${requestId}`, { silentError: true }),
    updateDeliveryLocation: (id, latitude, longitude) =>
      request(`/deliveries/${id}/location`, { method: 'PUT', body: { latitude, longitude }, silentError: true }),
    claimDelivery: (id) => request(`/assignments/${id}/accept`, { method: 'PUT' }),
    pickupDelivery: (id, payload) => request(`/deliveries/${id}/pickup`, { method: 'PUT', body: payload }),
    confirmDelivery: (id, payload) => request(`/deliveries/${id}/confirm`, { method: 'PUT', body: payload }),
    autoAssignDelivery: (id) => request(`/deliveries/${id}/auto-assign`, { method: 'POST' }),
    updateDeliveryStatus: (id, payload) => {
      if (payload?.status === 'PICKED_UP') return request(`/deliveries/${id}/pickup`, { method: 'PUT', body: payload });
      if (payload?.status === 'DELIVERED') return request(`/deliveries/${id}/confirm`, { method: 'PUT', body: payload });
      return request(`/deliveries/${id}/status`, { method: 'PATCH', body: payload });
    },
    leaderboard: () => request('/deliveries/leaderboard'),

    // Role Dashboards
    donorDashboard: () => request('/dashboard/donor'),
    ngoDashboard: () => request('/dashboard/ngo'),
    volunteerDashboard: () => request('/dashboard/volunteer'),
    adminDashboard: () => request('/dashboard/admin'),

    // Complaints & Feedback
    submitComplaint: (payload) => request('/complaints', { method: 'POST', body: payload }),
    myComplaints: () => request('/complaints/my'),

    // Notifications
    notifications: () => request('/notifications', { silentError: true }),
    markAllNotificationsRead: () => request('/notifications/mark-all-read', { method: 'POST', silentError: true }),

    // Admin
    adminStats: () => request('/admin/stats'),
    adminUsers: () => request('/admin/users'),
    adminSetVerification: (id, status) => request(`/admin/users/${id}/verification`, { method: 'PATCH', body: { status } }),
    adminToggleActive: (id) => request(`/admin/users/${id}/status`, { method: 'PATCH' }),
    adminListings: () => request('/admin/listings'),
    adminRequests: () => request('/admin/requests'),
    adminDeliveries: () => request('/admin/deliveries'),
    adminAssignVolunteer: (taskId, volunteerId) => request(`/admin/deliveries/${taskId}/assign`, { method: 'POST', body: { volunteerId: volunteerId || null } }),
    adminComplaints: () => request('/admin/complaints'),
    adminResolveComplaint: (id, payload) => request(`/admin/complaints/${id}`, { method: 'PATCH', body: payload }),
    adminActivity: () => request('/admin/activity'),
  };
})();
