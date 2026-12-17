/**
 * FoodBridge Shared Modular Layout (frontend/js/layout.js)
 * Renders shared Navbar, Role-specific Multi-Page Sidebars (desktop + mobile offcanvas),
 * Shared Footer with Contact Info, Real-Time Tracking Lifecycle Stepper, and ZXing QR Code Modal.
 */

const FoodBridgeUI = (() => {
  let deferredInstallPrompt = null;
  let lastRenderedUser = null;
  let lastHasSidebar = false;
  let lastRenderedRole = null;

  function tr(key, fallback) {
    if (typeof FoodBridgeI18n !== 'undefined' && FoodBridgeI18n.t) {
      return FoodBridgeI18n.t(key, fallback);
    }
    return fallback || key;
  }

  function initPwa() {
    if (typeof document === 'undefined' || typeof window === 'undefined') return;
    if (document.head) {
      if (!document.querySelector('link[rel="manifest"]')) {
        const l = document.createElement('link');
        l.rel = 'manifest';
        l.href = '/manifest.json';
        document.head.appendChild(l);
      }
      if (!document.querySelector('meta[name="theme-color"]')) {
        const m = document.createElement('meta');
        m.name = 'theme-color';
        m.content = '#070b14';
        document.head.appendChild(m);
      }
      if (!document.querySelector('link[rel="apple-touch-icon"]')) {
        const a = document.createElement('link');
        a.rel = 'apple-touch-icon';
        a.href = '/images/icon-192.png';
        document.head.appendChild(a);
      }
    }
    if ('serviceWorker' in navigator && (window.location.protocol === 'https:' || window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1')) {
      navigator.serviceWorker.register('/sw.js').catch(() => {});
    }
    window.addEventListener('beforeinstallprompt', (e) => {
      e.preventDefault();
      deferredInstallPrompt = e;
      const btn = document.getElementById('fbInstallAppBtn');
      if (btn) btn.classList.remove('d-none');
    });
    window.addEventListener('appinstalled', () => {
      deferredInstallPrompt = null;
      const btn = document.getElementById('fbInstallAppBtn');
      if (btn) btn.classList.add('d-none');
      if (typeof FoodBridgeAPI !== 'undefined') {
        FoodBridgeAPI.showToast('FoodBridge installed on your device!', 'success');
      }
    });
  }
  initPwa();

  function showInstallGuideModal() {
    let modalEl = document.getElementById('fbInstallModal');
    if (!modalEl) {
      modalEl = document.createElement('div');
      modalEl.id = 'fbInstallModal';
      modalEl.className = 'modal fade';
      modalEl.tabIndex = -1;
      modalEl.innerHTML = `
        <div class="modal-dialog modal-dialog-centered">
          <div class="modal-content rounded-4 border shadow">
            <div class="modal-header border-bottom bg-cream">
              <h6 class="modal-title fw-bold"><i class="bi bi-phone text-forest me-1"></i> Install FoodBridge Mobile App</h6>
              <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
            </div>
            <div class="modal-body p-4 small">
              <p class="text-secondary mb-3">FoodBridge is a Progressive Web App (PWA). Install it directly to your phone or desktop home screen for full-screen access, camera QR scanning, and live GPS tracking:</p>
              <div class="p-3 rounded-3 bg-light border mb-2">
                <strong class="text-forest d-block mb-1"><i class="bi bi-android2 me-1"></i> Android (Chrome / Edge)</strong>
                Tap the browser menu <strong>⋮</strong> → <strong>Install app</strong> or <strong>Add to Home screen</strong>.
              </div>
              <div class="p-3 rounded-3 bg-light border mb-2">
                <strong class="text-warning-emphasis d-block mb-1"><i class="bi bi-apple me-1"></i> iPhone / iPad (Safari)</strong>
                Tap the <strong>Share</strong> icon <i class="bi bi-box-arrow-up"></i> → scroll down and tap <strong>Add to Home Screen</strong>.
              </div>
              <div class="p-3 rounded-3 bg-light border mb-0">
                <strong class="text-info d-block mb-1"><i class="bi bi-laptop me-1"></i> Desktop (Chrome / Edge)</strong>
                Click the install icon <i class="bi bi-plus-square"></i> inside the browser address bar.
              </div>
            </div>
          </div>
        </div>`;
      document.body.appendChild(modalEl);
    }
    new window.bootstrap.Modal(modalEl).show();
  }

  async function triggerInstallApp() {
    if (deferredInstallPrompt) {
      deferredInstallPrompt.prompt();
      try { await deferredInstallPrompt.userChoice; } catch {}
      deferredInstallPrompt = null;
    } else {
      showInstallGuideModal();
    }
  }
  const CATEGORY_LABELS = {
    COOKED_MEALS: 'Cooked Meals',
    BAKERY: 'Bakery & Breads',
    PRODUCE: 'Fresh Produce',
    DAIRY: 'Dairy & Chilled',
    PACKAGED: 'Packaged Goods',
    BEVERAGES: 'Beverages',
  };

  const DIETARY_LABELS = {
    VEGETARIAN: 'Vegetarian',
    VEGAN: 'Vegan',
    NON_VEG: 'Non-Veg',
    HALAL: 'Halal',
    GLUTEN_FREE: 'Gluten-Free',
  };

  const FALLBACK_FOOD_IMG = '/images/food-default.svg';

  const TRACKING_STAGES = [
    { key: 'AVAILABLE', label: 'Available' },
    { key: 'REQUESTED', label: 'Requested' },
    { key: 'ACCEPTED', label: 'Accepted' },
    { key: 'PICKUP_PENDING', label: 'Pickup Pending' },
    { key: 'PICKED_UP', label: 'Picked Up' },
    { key: 'DELIVERED', label: 'Delivered' },
    { key: 'COMPLETED', label: 'Completed' },
  ];

  const ROLE_MENUS = {
    DONOR: {
      titleKey: 'sb_donor_title',
      title: 'Donor Portal',
      icon: 'bi-egg-fried',
      badge: 'bg-warning-subtle text-warning-emphasis',
      links: [
        { href: '/pages/donor-dashboard.html', labelKey: 'sb_donor_dash', label: 'Donor Dashboard', icon: 'bi-speedometer2' },
        { href: '/pages/donor-add-donation.html', labelKey: 'sb_donor_add', label: 'Add Food Donation', icon: 'bi-plus-circle' },
        { href: '/pages/donor-donations.html', labelKey: 'sb_donor_my', label: 'My Donations', icon: 'bi-box-seam' },
        { href: '/pages/donor-profile.html', labelKey: 'sb_donor_profile', label: 'Profile & Feedback', icon: 'bi-person-gear' },
      ],
    },
    NGO: {
      titleKey: 'sb_ngo_title',
      title: 'NGO Portal',
      icon: 'bi-heart-pulse',
      badge: 'bg-success-subtle text-success-emphasis',
      links: [
        { href: '/pages/ngo-dashboard.html', labelKey: 'sb_ngo_dash', label: 'NGO Dashboard', icon: 'bi-speedometer2' },
        { href: '/pages/marketplace.html', labelKey: 'nav_food', label: 'Available Food', icon: 'bi-shop' },
        { href: '/pages/ngo-request-food.html', labelKey: 'sb_ngo_req', label: 'Request Food', icon: 'bi-bag-plus' },
        { href: '/pages/ngo-requests.html', labelKey: 'sb_ngo_my_req', label: 'My Requests', icon: 'bi-list-check' },
        { href: '/pages/ngo-tracking.html', labelKey: 'sb_ngo_track', label: 'Donation Tracking', icon: 'bi-geo-alt' },
        { href: '/pages/ngo-profile.html', labelKey: 'sb_ngo_profile', label: 'Profile & Verification', icon: 'bi-patch-check' },
      ],
    },
    VOLUNTEER: {
      titleKey: 'sb_vol_title',
      title: 'Volunteer Portal',
      icon: 'bi-bicycle',
      badge: 'bg-info-subtle text-info-emphasis',
      links: [
        { href: '/pages/volunteer-dashboard.html', labelKey: 'sb_vol_dash', label: 'Volunteer Dashboard', icon: 'bi-speedometer2' },
        { href: '/pages/volunteer-assignments.html', labelKey: 'sb_vol_avail', label: 'Available Assignments', icon: 'bi-truck' },
        { href: '/pages/volunteer-my-assignments.html', labelKey: 'sb_vol_my', label: 'My Assignments', icon: 'bi-clipboard-check' },
        { href: '/pages/volunteer-profile.html', labelKey: 'sb_vol_profile', label: 'Profile & Availability', icon: 'bi-person-gear' },
      ],
    },
    ADMIN: {
      titleKey: 'sb_admin_title',
      title: 'Admin Console',
      icon: 'bi-shield-lock',
      badge: 'bg-primary-subtle text-primary-emphasis',
      links: [
        { href: '/pages/admin-dashboard.html', labelKey: 'sb_admin_dash', label: 'Admin Dashboard', icon: 'bi-speedometer2' },
        { href: '/pages/admin-users.html', labelKey: 'sb_admin_users', label: 'User Management', icon: 'bi-people' },
        { href: '/pages/admin-ngo-verification.html', labelKey: 'sb_admin_ngo', label: 'NGO Verification', icon: 'bi-patch-check' },
        { href: '/pages/admin-donations.html', labelKey: 'sb_admin_don', label: 'Donation Management', icon: 'bi-box-seam' },
        { href: '/pages/admin-requests.html', labelKey: 'sb_admin_req', label: 'Request Management', icon: 'bi-inbox' },
        { href: '/pages/admin-volunteers.html', labelKey: 'sb_admin_vol', label: 'Volunteer Management', icon: 'bi-bicycle' },
        { href: '/pages/admin-deliveries.html', labelKey: 'sb_admin_del', label: 'Delivery Management', icon: 'bi-truck' },
        { href: '/pages/admin-reports.html', labelKey: 'sb_admin_rep', label: 'Reports & Analytics', icon: 'bi-bar-chart-line' },
      ],
    },
  };

  function statusBadge(status) {
    const map = {
      AVAILABLE: 'badge-soft-success',
      PARTIALLY_CLAIMED: 'badge-soft-warning',
      CLAIMED: 'badge-soft-info',
      REQUESTED: 'badge-soft-warning',
      PENDING: 'badge-soft-warning',
      ACCEPTED: 'badge-soft-info',
      APPROVED: 'badge-soft-info',
      PICKUP_PENDING: 'badge-soft-primary',
      VOLUNTEER_ASSIGNED: 'badge-soft-primary',
      OPEN: 'badge-soft-warning',
      ASSIGNED: 'badge-soft-primary',
      EN_ROUTE_PICKUP: 'badge-soft-primary',
      PICKED_UP: 'badge-soft-info',
      DELIVERED: 'badge-soft-success',
      COMPLETED: 'badge-soft-success',
      EXPIRED: 'badge-soft-secondary',
      CANCELLED: 'badge-soft-danger',
      REJECTED: 'badge-soft-danger',
      VERIFIED: 'badge-soft-success',
      IN_REVIEW: 'badge-soft-info',
      RESOLVED: 'badge-soft-success',
      DISMISSED: 'badge-soft-secondary',
      BUSY: 'badge-soft-warning',
      OFFLINE: 'badge-soft-secondary',
    };
    const cls = map[status] || 'badge-soft-secondary';
    return `<span class="badge rounded-pill ${cls} px-2.5 py-1 fw-semibold">${(status || '').replace(/_/g, ' ')}</span>`;
  }

  function expiryBadge(expiresAt) {
    if (!expiresAt) return '';
    const diffMs = new Date(expiresAt).getTime() - Date.now();
    if (diffMs <= 0) return `<span class="badge rounded-pill text-bg-secondary">EXPIRED</span>`;
    const mins = Math.floor(diffMs / 60000);
    const hrs = Math.floor(mins / 60);
    const remMins = mins % 60;
    const label = hrs >= 24 ? `${Math.floor(hrs / 24)}d ${hrs % 24}h left` : hrs > 0 ? `${hrs}h ${remMins}m left` : `${remMins}m left`;
    const cls = mins <= 180 ? 'text-bg-danger' : 'text-bg-warning';
    return `<span class="badge rounded-pill ${cls}" title="Advisory timer only — inspect food physically before serving"><i class="bi bi-clock me-1"></i>${label}</span>`;
  }

  function renderTrackingStepper(trackingStatus) {
    if (trackingStatus === 'CANCELLED' || trackingStatus === 'EXPIRED') {
      return `<div class="alert alert-secondary py-2 px-3 small mb-0">${statusBadge(trackingStatus)} This donation lifecycle has ended.</div>`;
    }
    const idx = Math.max(0, TRACKING_STAGES.findIndex((s) => s.key === trackingStatus));
    return `
      <div class="row g-1 text-center">
        ${TRACKING_STAGES.map((st, i) => `
          <div class="col">
            <div class="fb-step-bar ${i <= idx ? 'done' : ''}"></div>
            <div class="mt-1 ${i <= idx ? 'text-forest fw-bold' : 'text-muted'}" style="font-size:0.66rem;">${st.label}</div>
          </div>
        `).join('')}
      </div>`;
  }

  function formatDateTime(iso) {
    if (!iso) return '—';
    return new Date(iso).toLocaleString(undefined, { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' });
  }

  function timeAgo(iso) {
    if (!iso) return '';
    const mins = Math.max(0, Math.floor((Date.now() - new Date(iso).getTime()) / 60000));
    if (mins < 1) return 'Just now';
    if (mins < 60) return `${mins}m ago`;
    const hrs = Math.floor(mins / 60);
    if (hrs < 24) return `${hrs}h ago`;
    return `${Math.floor(hrs / 24)}d ago`;
  }

  function googleMapsUrl(address, city) {
    return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${address || ''}, ${city || ''}`.trim())}`;
  }

  function googleMapsDirectionsUrl(origin, destination) {
    return `https://www.google.com/maps/dir/?api=1&origin=${encodeURIComponent(origin || '')}&destination=${encodeURIComponent(destination || '')}`;
  }

  function matchesPath(href) {
    const path = window.location.pathname;
    const base = href.split('/').pop();
    return path.endsWith(base) || (base === 'index.html' && (path === '/' || path === ''));
  }

  function renderNavbar(user, hasSidebar = false) {
    lastRenderedUser = user;
    lastHasSidebar = hasSidebar;
    const mount = document.getElementById('fb-navbar-mount');
    if (!mount) return;
    const e = FoodBridgeAPI.escapeHtml;
    const dashUrl = user ? FoodBridgeAPI.roleDashboardUrl(user.role) : '/pages/login.html';
    const langs = (typeof FoodBridgeI18n !== 'undefined' && FoodBridgeI18n.LANGUAGES) || [{ code: 'en', short: 'EN', label: 'English' }];
    const currentLang = (typeof FoodBridgeI18n !== 'undefined' && FoodBridgeI18n.getLang()) || 'en';
    const currentLangObj = langs.find((l) => l.code === currentLang) || langs[0];
    const isStandalone = window.matchMedia && window.matchMedia('(display-mode: standalone)').matches;

    const navItem = (href, label) => {
      const active = matchesPath(href);
      return `<li class="nav-item"><a class="nav-link fw-semibold px-2.5 rounded-3 ${active ? 'text-forest bg-forest-soft' : ''}" href="${href}">${label}</a></li>`;
    };

    mount.innerHTML = `
      <nav class="navbar navbar-expand-lg fb-navbar sticky-top">
        <div class="container-fluid px-3 px-lg-4">
          <div class="d-flex align-items-center gap-2">
            ${hasSidebar ? `
              <button class="btn btn-outline-secondary btn-sm d-lg-none" type="button" data-bs-toggle="offcanvas" data-bs-target="#fbMobileSidebar" aria-label="Menu">
                <i class="bi bi-list fs-5"></i>
              </button>` : ''}
            <a class="navbar-brand d-flex align-items-center gap-2 m-0" href="/pages/index.html">
              <img src="/images/logo-leaf.svg" alt="FoodBridge" width="36" height="36" class="rounded-3" />
              <span class="lh-1">
                <span class="font-display fw-bold fs-5 text-white d-block">FoodBridge</span>
                <span class="text-forest fw-bold" style="font-size:0.62rem;letter-spacing:0.12em;">ZERO-WASTE NETWORK</span>
              </span>
            </a>
          </div>

          <button class="navbar-toggler border-0" type="button" data-bs-toggle="collapse" data-bs-target="#fbTopNav">
            <span class="navbar-toggler-icon"></span>
          </button>

          <div class="collapse navbar-collapse" id="fbTopNav">
            <ul class="navbar-nav mx-auto mb-2 mb-lg-0 gap-lg-1 small">
              ${navItem('/pages/index.html', tr('nav_home', 'Home'))}
              ${navItem('/pages/marketplace.html', tr('nav_food', 'Available Food'))}
              ${navItem('/pages/how-it-works.html', tr('nav_how', 'How It Works'))}
              ${navItem('/pages/food-safety.html', tr('nav_safety', 'Food Safety'))}
              ${navItem('/pages/about.html', tr('nav_about', 'About Us'))}
              ${navItem('/pages/contact.html', tr('nav_contact', 'Contact'))}
              ${user ? `<li class="nav-item"><a class="nav-link fw-bold px-2.5 rounded-3 text-forest" href="${dashUrl}"><i class="bi bi-speedometer2 me-1"></i>${tr('nav_portal', 'My Portal')}</a></li>` : ''}
            </ul>

            <div class="d-flex flex-wrap align-items-center gap-2">
              <!-- Multilingual Switcher -->
              <div class="dropdown">
                <button class="btn btn-outline-secondary btn-sm rounded-3 py-1.5 px-2" type="button" data-bs-toggle="dropdown" aria-label="Language" title="Switch Language">
                  <i class="bi bi-translate me-1"></i><span class="small fw-semibold">${e(currentLangObj.short)}</span>
                </button>
                <ul class="dropdown-menu dropdown-menu-end shadow border small rounded-3">
                  ${langs.map((l) => `
                    <li><button type="button" class="dropdown-item fb-lang-opt ${l.code === currentLang ? 'active fw-bold' : ''}" data-lang="${l.code}">${e(l.label)}</button></li>
                  `).join('')}
                </ul>
              </div>

              ${!isStandalone ? `
                <button type="button" id="fbInstallAppBtn" class="btn btn-outline-success btn-sm rounded-3 py-1.5 px-2.5 d-none d-md-inline-flex align-items-center gap-1" title="Install Mobile App">
                  <i class="bi bi-phone"></i><span class="small fw-semibold">${tr('nav_install', 'Install App')}</span>
                </button>` : ''}

              ${user ? `
                <button type="button" id="fbVerifyOtpBtn" class="btn ${user.emailVerified && user.phoneVerified ? 'btn-outline-success' : 'btn-outline-warning'} btn-sm rounded-3 py-1.5 px-2" title="Email &amp; SMS OTP Verification">
                  <i class="bi ${user.emailVerified && user.phoneVerified ? 'bi-shield-check' : 'bi-shield-exclamation'}"></i>
                  <span class="d-none d-xxl-inline ms-1 small">${user.emailVerified && user.phoneVerified ? 'Verified' : tr('nav_verify', 'Verify OTP')}</span>
                </button>
                <div class="dropdown">
                  <button class="btn btn-outline-secondary position-relative rounded-3 btn-sm py-1.5 px-2.5" type="button" data-bs-toggle="dropdown" aria-label="Notifications">
                    <i class="bi bi-bell"></i>
                    <span id="fbNotifBadge" class="position-absolute top-0 start-100 translate-middle badge rounded-pill bg-warning text-dark d-none">0</span>
                  </button>
                  <div class="dropdown-menu dropdown-menu-end shadow border fb-notif-menu p-0 rounded-4 overflow-hidden">
                    <div class="d-flex justify-content-between align-items-center px-3 py-2 border-bottom bg-cream">
                      <strong class="small">${tr('nav_notifications', 'Notifications')}</strong>
                      <button type="button" class="btn btn-link btn-sm p-0 text-decoration-none text-forest fw-semibold" id="fbMarkAllRead">${tr('nav_mark_read', 'Mark all read')}</button>
                    </div>
                    <div id="fbNotifList" class="list-group list-group-flush small">
                      <div class="p-3 text-center text-muted">Loading...</div>
                    </div>
                  </div>
                </div>
                <div class="d-none d-xl-flex align-items-center gap-2 bg-cream border rounded-3 px-2.5 py-1">
                  <i class="bi bi-person-circle text-forest"></i>
                  <div class="lh-1">
                    <div class="small fw-bold text-truncate" style="max-width:135px;">
                      ${e(user.organizationName || user.fullName)}
                      ${user.verified ? '<i class="bi bi-patch-check-fill text-success ms-1"></i>' : ''}
                    </div>
                    <span class="text-muted" style="font-size:0.65rem;">${e(user.role)}</span>
                  </div>
                </div>
                <button type="button" id="fbLogoutBtn" class="btn btn-outline-danger btn-sm rounded-3 fw-semibold" title="Sign out">
                  <i class="bi bi-box-arrow-right"></i>
                </button>
              ` : `
                <a href="/pages/login.html" class="btn btn-outline-secondary btn-sm px-3 rounded-3 fw-semibold">${tr('nav_signin', 'Sign in')}</a>
                <a href="/pages/register.html" class="btn btn-forest btn-sm px-3 rounded-3">${tr('nav_register', 'Register')}</a>
              `}
            </div>
          </div>
        </div>
      </nav>`;

    document.getElementById('fbInstallAppBtn')?.addEventListener('click', triggerInstallApp);
    document.getElementById('fbVerifyOtpBtn')?.addEventListener('click', showVerificationModal);
    mount.querySelectorAll('.fb-lang-opt').forEach((btn) => {
      btn.addEventListener('click', () => {
        if (typeof FoodBridgeI18n !== 'undefined') {
          FoodBridgeI18n.setLang(btn.dataset.lang);
          renderNavbar(lastRenderedUser, lastHasSidebar);
          if (lastRenderedRole) renderRoleSidebar(lastRenderedRole);
          renderFooter();
          const aiInput = document.getElementById('fbAiInput');
          if (aiInput) aiInput.placeholder = tr('ai_placeholder', 'Ask BridgeBot anything...');
          FoodBridgeAPI.showToast(`Language switched to ${btn.textContent.trim()}`, 'info');
        }
      });
    });

    if (user) {
      document.getElementById('fbLogoutBtn')?.addEventListener('click', () => {
        sessionStorage.removeItem('fb_notif_cache');
        FoodBridgeAPI.clearSession();
        window.location.href = '/pages/index.html';
      });
      loadNotifications(false);
      document.querySelector('[aria-label="Notifications"]')?.addEventListener('click', () => loadNotifications(true));
      document.getElementById('fbMarkAllRead')?.addEventListener('click', async () => {
        await FoodBridgeAPI.markAllNotificationsRead();
        sessionStorage.removeItem('fb_notif_cache');
        loadNotifications(true);
      });
    }
  }

  function renderNotificationsDom(data) {
    const badge = document.getElementById('fbNotifBadge');
    const list = document.getElementById('fbNotifList');
    if (!badge || !list) return;
    const count = data.unreadCount || 0;
    badge.textContent = count > 9 ? '9+' : count;
    badge.classList.toggle('d-none', count <= 0);
    const items = data.items || [];
    const e = FoodBridgeAPI.escapeHtml;
    list.innerHTML = items.length ? items.map((n) => `
      <div class="list-group-item ${!n.read ? 'bg-forest-soft' : ''}">
        <div class="d-flex justify-content-between">
          <strong style="font-size:0.78rem;">${e(n.title)}</strong>
          <span class="text-muted" style="font-size:0.68rem;">${timeAgo(n.createdAt)}</span>
        </div>
        <p class="mb-0 text-secondary mt-1" style="font-size:0.74rem;">${e(n.message)}</p>
      </div>`).join('') : `<div class="p-3 text-center text-muted">No notifications yet.</div>`;
  }

  async function loadNotifications(force = false) {
    try {
      if (!force) {
        const raw = sessionStorage.getItem('fb_notif_cache');
        if (raw) {
          const parsed = JSON.parse(raw);
          if (parsed && (Date.now() - parsed.ts) < 25000) {
            renderNotificationsDom(parsed.data);
            return;
          }
        }
      }
      const data = await FoodBridgeAPI.notifications();
      sessionStorage.setItem('fb_notif_cache', JSON.stringify({ ts: Date.now(), data }));
      renderNotificationsDom(data);
    } catch {}
  }

  function renderRoleSidebar(role) {
    lastRenderedRole = role;
    const config = ROLE_MENUS[role];
    if (!config) return;
    const portalTitle = tr(config.titleKey, config.title);
    const html = `
      <div class="px-2 pb-3 mb-3 border-bottom">
        <span class="badge ${config.badge} rounded-pill mb-2">
          <i class="bi ${config.icon} me-1"></i>${role}
        </span>
        <h6 class="fw-bold mb-0">${portalTitle}</h6>
      </div>
      <nav class="nav flex-column">
        ${config.links.map((lk) => `
          <a href="${lk.href}" class="nav-link ${matchesPath(lk.href) ? 'active' : ''}">
            <i class="bi ${lk.icon}"></i>
            <span>${tr(lk.labelKey, lk.label)}</span>
          </a>`).join('')}
        <hr class="my-3">
        <a href="/pages/food-safety.html" class="nav-link ${matchesPath('/pages/food-safety.html') ? 'active' : ''}">
          <i class="bi bi-shield-check"></i> ${tr('sb_safety', 'Food Safety Guidelines')}
        </a>
        <a href="/pages/index.html" class="nav-link">
          <i class="bi bi-house"></i> ${tr('sb_public_home', 'Public Home')}
        </a>
      </nav>`;

    const desktop = document.getElementById('fb-sidebar-mount');
    const mobile = document.getElementById('fb-mobile-sidebar-mount');
    if (desktop) desktop.innerHTML = html;
    if (mobile) {
      mobile.innerHTML = `
        <div class="offcanvas offcanvas-start" tabindex="-1" id="fbMobileSidebar">
          <div class="offcanvas-header border-bottom">
            <h6 class="offcanvas-title font-display fw-bold">FoodBridge ${portalTitle}</h6>
            <button type="button" class="btn-close" data-bs-dismiss="offcanvas"></button>
          </div>
          <div class="offcanvas-body">${html}</div>
        </div>`;
    }
  }

  function renderFooter() {
    const mount = document.getElementById('fb-footer-mount');
    if (!mount) return;
    mount.innerHTML = `
      <footer class="py-5 border-top bg-cream mt-auto">
        <div class="container">
          <div class="row g-4 small">
            <div class="col-lg-4">
              <div class="d-flex align-items-center gap-2 mb-2">
                <img src="/images/logo-leaf.svg" alt="FoodBridge" width="30" height="30" class="rounded-3" />
                <strong class="font-display fs-5 text-white">FoodBridge</strong>
              </div>
              <p class="text-secondary mb-0">${tr('ft_desc', 'Connecting food donors, verified NGOs, and volunteer couriers to eliminate preventable food waste safely and transparently.')}</p>
            </div>
            <div class="col-6 col-lg-2">
              <h6 class="fw-bold text-white mb-2">${tr('ft_platform', 'Platform')}</h6>
              <ul class="list-unstyled d-flex flex-column gap-1.5 mb-0">
                <li><a href="/pages/index.html" class="text-secondary text-decoration-none">${tr('nav_home', 'Home')}</a></li>
                <li><a href="/pages/marketplace.html" class="text-secondary text-decoration-none">${tr('nav_food', 'Available Food')}</a></li>
                <li><a href="/pages/how-it-works.html" class="text-secondary text-decoration-none">${tr('nav_how', 'How It Works')}</a></li>
                <li><a href="/pages/food-safety.html" class="text-secondary text-decoration-none">${tr('sb_safety', 'Food Safety Guidelines')}</a></li>
              </ul>
            </div>
            <div class="col-6 col-lg-2">
              <h6 class="fw-bold text-white mb-2">${tr('ft_org', 'Organization')}</h6>
              <ul class="list-unstyled d-flex flex-column gap-1.5 mb-0">
                <li><a href="/pages/about.html" class="text-secondary text-decoration-none">${tr('nav_about', 'About Us')}</a></li>
                <li><a href="/pages/contact.html" class="text-secondary text-decoration-none">${tr('nav_contact', 'Contact Us')}</a></li>
                <li><a href="/pages/login.html" class="text-secondary text-decoration-none">${tr('nav_signin', 'Sign In')}</a></li>
                <li><a href="/pages/register.html" class="text-secondary text-decoration-none">${tr('nav_register', 'Register')}</a></li>
              </ul>
            </div>
            <div class="col-lg-4">
              <h6 class="fw-bold text-white mb-2">${tr('ft_contact', 'Contact Information')}</h6>
              <p class="text-secondary mb-1"><i class="bi bi-geo-alt text-forest me-1"></i>100 Residency Road, Indiranagar, Bengaluru 560038</p>
              <p class="text-secondary mb-1"><i class="bi bi-telephone text-forest me-1"></i>+91-98000-00001 (24×7 Dispatch Desk)</p>
              <p class="text-secondary mb-2"><i class="bi bi-envelope text-forest me-1"></i>support@foodbridge.org</p>
              <span class="badge bg-forest-soft text-forest border">Green Sustainability · Zero Edible Waste</span>
            </div>
          </div>
        </div>
      </footer>`;
  }

  async function showVerificationModal() {
    let modalEl = document.getElementById('fbOtpModal');
    if (!modalEl) {
      modalEl = document.createElement('div');
      modalEl.id = 'fbOtpModal';
      modalEl.className = 'modal fade';
      modalEl.tabIndex = -1;
      modalEl.innerHTML = `
        <div class="modal-dialog modal-dialog-centered">
          <div class="modal-content rounded-4 border shadow">
            <div class="modal-header border-bottom bg-cream">
              <h6 class="modal-title fw-bold"><i class="bi bi-shield-check text-forest me-1"></i> Email &amp; SMS OTP Verification</h6>
              <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
            </div>
            <div class="modal-body p-4 small" id="fbOtpBody">Loading status...</div>
          </div>
        </div>`;
      document.body.appendChild(modalEl);
    }
    const modal = new window.bootstrap.Modal(modalEl);
    modal.show();

    const body = document.getElementById('fbOtpBody');
    const e = FoodBridgeAPI.escapeHtml;

    async function refreshStatus() {
      try {
        const st = await FoodBridgeAPI.verificationStatus();
        body.innerHTML = `
          <div class="d-flex flex-column gap-3">
            <div class="p-3 rounded-3 bg-light border">
              <div class="d-flex justify-content-between align-items-center mb-2">
                <div>
                  <strong><i class="bi bi-envelope text-forest me-1"></i> Email Verification</strong>
                  <div class="text-muted">${e(st.email || 'Not set')}</div>
                </div>
                ${st.emailVerified
                  ? '<span class="badge badge-soft-success rounded-pill px-2.5 py-1"><i class="bi bi-check-circle me-1"></i>Verified</span>'
                  : '<button type="button" class="btn btn-forest btn-sm rounded-3 fb-send-otp" data-ch="EMAIL">Send Email OTP</button>'}
              </div>
              <div class="text-muted" style="font-size:0.72rem;">Alert Email Provider: <code>${e(st.emailProvider)}</code></div>
            </div>

            <div class="p-3 rounded-3 bg-light border">
              <div class="d-flex justify-content-between align-items-center mb-2">
                <div>
                  <strong><i class="bi bi-phone text-warning-emphasis me-1"></i> SMS Phone Verification</strong>
                  <div class="text-muted">${e(st.phone || 'Add phone in Profile first')}</div>
                </div>
                ${st.phoneVerified
                  ? '<span class="badge badge-soft-success rounded-pill px-2.5 py-1"><i class="bi bi-check-circle me-1"></i>Verified</span>'
                  : `<button type="button" class="btn btn-harvest btn-sm rounded-3 fb-send-otp" data-ch="SMS" ${!st.phone ? 'disabled' : ''}>Send SMS OTP</button>`}
              </div>
              <div class="text-muted" style="font-size:0.72rem;">Alert SMS Provider: <code>${e(st.smsProvider)}</code></div>
            </div>

            <div id="fbOtpEntryBox" class="d-none p-3 rounded-3 bg-cream border">
              <div id="fbOtpFeedback" class="mb-2"></div>
              <form id="fbOtpVerifyForm" class="d-flex gap-2">
                <input type="hidden" id="fbOtpChannel" value="EMAIL" />
                <input type="text" id="fbOtpInput" class="form-control form-control-sm font-monospace text-center fs-6" maxlength="6" pattern="\\d{6}" placeholder="Enter 6-digit OTP" required />
                <button type="submit" class="btn btn-forest btn-sm rounded-3 px-3">Verify</button>
              </form>
            </div>
          </div>`;

        body.querySelectorAll('.fb-send-otp').forEach((btn) => {
          btn.addEventListener('click', async () => {
            btn.disabled = true;
            try {
              const res = await FoodBridgeAPI.sendVerificationOtp(btn.dataset.ch);
              const entry = document.getElementById('fbOtpEntryBox');
              const fb = document.getElementById('fbOtpFeedback');
              document.getElementById('fbOtpChannel').value = res.channel;
              entry.classList.remove('d-none');
              fb.innerHTML = `<div class="alert alert-info py-2 px-3 mb-0 small">${e(res.message)}${res.demoPreviewCode ? `<div class="mt-1"><strong>One-Time Preview Code:</strong> <code class="fs-6 text-warning">${e(res.demoPreviewCode)}</code></div>` : ''}</div>`;
              document.getElementById('fbOtpInput').focus();
            } finally {
              btn.disabled = false;
            }
          });
        });

        document.getElementById('fbOtpVerifyForm')?.addEventListener('submit', async (ev) => {
          ev.preventDefault();
          const ch = document.getElementById('fbOtpChannel').value;
          const code = document.getElementById('fbOtpInput').value.trim();
          const updatedUser = await FoodBridgeAPI.verifyOtpCode(ch, code);
          FoodBridgeAPI.saveSession(FoodBridgeAPI.getToken(), updatedUser);
          FoodBridgeAPI.showToast(`${ch} verified successfully!`, 'success');
          renderNavbar(updatedUser, lastHasSidebar);
          refreshStatus();
        });
      } catch (err) {
        body.innerHTML = `<div class="alert alert-danger mb-0">${e(err.message || 'Unable to load verification status')}</div>`;
      }
    }
    refreshStatus();
  }

  async function loadAuthenticatedQr(imgEl, qrUrl) {
    if (!imgEl || !qrUrl) return;
    if (imgEl.dataset.blobUrl) {
      URL.revokeObjectURL(imgEl.dataset.blobUrl);
      delete imgEl.dataset.blobUrl;
    }
    const token = FoodBridgeAPI.getToken();
    if (qrUrl.startsWith('/api/qr/request/') && token) {
      try {
        const res = await fetch(`${qrUrl}?t=${Date.now()}`, {
          headers: { Authorization: `Bearer ${token}` },
        });
        if (!res.ok) throw new Error('Unable to load protected QR code');
        const blob = await res.blob();
        const objectUrl = URL.createObjectURL(blob);
        imgEl.dataset.blobUrl = objectUrl;
        imgEl.src = objectUrl;
        return;
      } catch {
        imgEl.removeAttribute('src');
        imgEl.alt = 'QR code unavailable for this role';
        return;
      }
    }
    imgEl.src = `${qrUrl}?t=${Date.now()}`;
  }

  function showQrModal(title, qrUrl, subtitle = '') {
    let modalEl = document.getElementById('fbQrModal');
    if (!modalEl) {
      modalEl = document.createElement('div');
      modalEl.id = 'fbQrModal';
      modalEl.className = 'modal fade';
      modalEl.tabIndex = -1;
      modalEl.innerHTML = `
        <div class="modal-dialog modal-dialog-centered modal-sm">
          <div class="modal-content rounded-4 border-0 shadow">
            <div class="modal-header border-bottom bg-cream">
              <h6 class="modal-title fw-bold" id="fbQrTitle">Verification QR</h6>
              <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
            </div>
            <div class="modal-body text-center p-4">
              <img id="fbQrImg" src="" alt="QR Code" class="img-fluid rounded-3 border p-2 fb-qr-frame shadow-sm" style="max-width:220px;">
              <p id="fbQrSub" class="small text-muted mt-3 mb-0"></p>
            </div>
          </div>
        </div>`;
      document.body.appendChild(modalEl);
    }
    document.getElementById('fbQrTitle').textContent = title;
    loadAuthenticatedQr(document.getElementById('fbQrImg'), qrUrl);
    document.getElementById('fbQrSub').textContent = subtitle;
    new window.bootstrap.Modal(modalEl).show();
  }

  function mountAiChatWidget() {
    if (typeof document === 'undefined' || !document.body || document.getElementById('fbAiFab')) return;
    let previousInteractionId = null;

    const fab = document.createElement('button');
    fab.id = 'fbAiFab';
    fab.type = 'button';
    fab.className = 'fb-ai-fab';
    fab.setAttribute('aria-label', 'Open BridgeBot AI Assistant');
    fab.title = 'Ask BridgeBot AI';
    fab.innerHTML = '<i class="bi bi-stars"></i>';

    const panel = document.createElement('section');
    panel.id = 'fbAiPanel';
    panel.className = 'fb-ai-panel d-none';
    panel.setAttribute('aria-label', 'BridgeBot AI Chat');
    panel.innerHTML = `
      <div class="fb-ai-header">
        <div class="d-flex align-items-center gap-2">
          <span class="fb-brand-icon" style="width:32px;height:32px;font-size:0.95rem;"><i class="bi bi-stars"></i></span>
          <div class="lh-1">
            <div class="fw-bold small text-white">BridgeBot AI</div>
            <span id="fbAiBadge" class="text-forest" style="font-size:0.65rem;">Powered by Gemini · Live Platform Context</span>
          </div>
        </div>
        <button type="button" id="fbAiClose" class="btn btn-sm btn-outline-secondary border-0 rounded-circle" aria-label="Close AI Chat">
          <i class="bi bi-x-lg"></i>
        </button>
      </div>
      <div id="fbAiMessages" class="fb-ai-messages">
        <div class="fb-ai-msg bot">${tr('ai_greeting', "Hi! I'm BridgeBot, your FoodBridge AI assistant. Ask me about posting surplus food, USDA FoodKeeper safety tips, live GPS routes, QR verification, or demand forecasts!")}</div>
      </div>
      <div id="fbAiChips" class="fb-ai-chips">
        <button type="button" class="fb-ai-chip" data-q="What is FoodBridge's live environmental impact right now?">Live impact</button>
        <button type="button" class="fb-ai-chip" data-q="What are safe storage temperatures and shelf-life tips for cooked meals and dairy?">Food safety tips</button>
        <button type="button" class="fb-ai-chip" data-q="How does QR code and PIN verification work for volunteers?">QR verification</button>
        <button type="button" class="fb-ai-chip" data-q="How do I download a Donor Sustainability Impact Certificate?">Impact PDF</button>
      </div>
      <form id="fbAiForm" class="fb-ai-form">
        <input type="text" id="fbAiInput" class="form-control form-control-sm rounded-3" placeholder="${tr('ai_placeholder', 'Ask BridgeBot anything...')}" maxlength="1000" autocomplete="off" required />
        <button type="submit" id="fbAiSend" class="btn btn-forest btn-sm rounded-3 px-3" aria-label="Send message">
          <i class="bi bi-send-fill"></i>
        </button>
      </form>`;

    document.body.appendChild(panel);
    document.body.appendChild(fab);

    const msgs = panel.querySelector('#fbAiMessages');
    const input = panel.querySelector('#fbAiInput');
    const sendBtn = panel.querySelector('#fbAiSend');
    const chips = panel.querySelector('#fbAiChips');

    const appendMsg = (text, role) => {
      const div = document.createElement('div');
      div.className = `fb-ai-msg ${role}`;
      div.textContent = text;
      msgs.appendChild(div);
      msgs.scrollTop = msgs.scrollHeight;
      return div;
    };

    const sendQuestion = async (question) => {
      const clean = question.trim();
      if (!clean) return;
      if (chips) chips.classList.add('d-none');
      appendMsg(clean, 'user');
      input.value = '';
      sendBtn.disabled = true;
      const typing = appendMsg('Thinking...', 'bot');
      try {
        const res = await FoodBridgeAPI.aiChat(clean, previousInteractionId);
        typing.textContent = res.reply || 'Sorry, I could not generate a reply right now.';
        if (res.interactionId) previousInteractionId = res.interactionId;
        const badge = panel.querySelector('#fbAiBadge');
        if (badge && res.provider === 'gemini') {
          badge.textContent = `Gemini (${res.model}) · Live Platform Context`;
        }
      } catch (err) {
        typing.textContent = err.message || 'Unable to reach BridgeBot right now. Please try again shortly.';
      } finally {
        sendBtn.disabled = false;
        msgs.scrollTop = msgs.scrollHeight;
        input.focus();
      }
    };

    fab.addEventListener('click', () => {
      const hidden = panel.classList.toggle('d-none');
      if (!hidden) input.focus();
    });
    panel.querySelector('#fbAiClose').addEventListener('click', () => panel.classList.add('d-none'));
    panel.querySelector('#fbAiForm').addEventListener('submit', (e) => {
      e.preventDefault();
      sendQuestion(input.value);
    });
    panel.querySelectorAll('.fb-ai-chip').forEach((c) => {
      c.addEventListener('click', () => sendQuestion(c.dataset.q || c.textContent));
    });
  }

  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', mountAiChatWidget);
    } else {
      mountAiChatWidget();
    }
  }

  return {
    CATEGORY_LABELS, DIETARY_LABELS, FALLBACK_FOOD_IMG, TRACKING_STAGES,
    statusBadge, expiryBadge, renderTrackingStepper, formatDateTime, timeAgo,
    googleMapsUrl, googleMapsDirectionsUrl, renderNavbar, renderRoleSidebar, renderFooter,
    loadNotifications, showQrModal, loadAuthenticatedQr, mountAiChatWidget,
    showVerificationModal, triggerInstallApp, showInstallGuideModal,
  };
})();
