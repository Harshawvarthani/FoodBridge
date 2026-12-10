export function getCookie(name) {
    const match = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
    return match ? decodeURIComponent(match[1]) : null;
}

export async function ensureCsrfToken() {
    let token = getCookie('XSRF-TOKEN');
    if (!token) {
        await fetch('/api/auth/csrf', { credentials: 'same-origin' });
        token = getCookie('XSRF-TOKEN');
    }
    return token;
}

export async function apiFetch(url, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    const headers = new Headers(options.headers || {});

    if (!['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method)) {
        const csrfToken = await ensureCsrfToken();
        if (csrfToken) {
            headers.set('X-XSRF-TOKEN', csrfToken);
        }
    }

    if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
    }

    const res = await fetch(url, {
        ...options,
        method,
        headers,
        credentials: 'same-origin'
    });

    let data = null;
    const contentType = res.headers.get('content-type') || '';
    if (contentType.includes('application/json')) {
        data = await res.json().catch(() => null);
    } else {
        const text = await res.text().catch(() => '');
        if (text) data = { message: text };
    }

    if (!res.ok) {
        const err = new Error((data && data.message) || `Request failed (${res.status})`);
        err.status = res.status;
        err.fieldErrors = data && data.fieldErrors ? data.fieldErrors : null;
        throw err;
    }

    return data;
}

export async function getCurrentUser() {
    return apiFetch('/api/auth/me');
}

export function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function formatCategory(cat) {
    const labels = {
        COOKED_MEALS: 'Cooked Meals',
        BAKERY: 'Bakery',
        PRODUCE: 'Fresh Produce',
        DAIRY: 'Dairy',
        PACKAGED: 'Packaged',
        BEVERAGES: 'Beverages',
        OTHER: 'Other'
    };
    return labels[cat] || cat || '';
}

export function formatDateTime(iso) {
    if (!iso) return '';
    return new Date(iso).toLocaleString([], {
        month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
    });
}

export function getCountdownInfo(expiresAtIso) {
    const diffMs = new Date(expiresAtIso).getTime() - Date.now();
    if (diffMs <= 0) {
        return { expired: true, urgent: false, text: 'Expired' };
    }
    const totalMinutes = Math.floor(diffMs / 60000);
    const seconds = Math.floor((diffMs % 60000) / 1000);
    const hours = Math.floor(totalMinutes / 60);
    const minutes = totalMinutes % 60;
    const urgent = diffMs < 2 * 60 * 60 * 1000;

    let text;
    if (hours >= 24) {
        const days = Math.floor(hours / 24);
        text = `${days}d ${hours % 24}h left`;
    } else if (hours > 0) {
        text = `${hours}h ${minutes}m left`;
    } else {
        text = `${minutes}m ${seconds}s left`;
    }
    return { expired: false, urgent, text };
}

export function statusBadge(status) {
    const lower = (status || '').toLowerCase();
    return `<span class="badge badge-${escapeHtml(lower)}">${escapeHtml(status)}</span>`;
}

export function startCountdownTicker(root = document) {
    const updateAll = () => {
        root.querySelectorAll('[data-expires-at]').forEach(el => {
            const info = getCountdownInfo(el.getAttribute('data-expires-at'));
            el.textContent = info.expired ? 'Expired' : `Expires in ${info.text}`;
            el.classList.toggle('urgent-text', info.urgent);
            const card = el.closest('.listing-card');
            if (card) {
                card.classList.toggle('urgent', info.urgent && !info.expired);
            }
        });
    };
    updateAll();
    return setInterval(updateAll, 1000);
}

export function renderListingCard(item) {
    const countdown = getCountdownInfo(item.expiresAt);
    const urgentClass = countdown.urgent && !countdown.expired ? 'urgent' : '';
    const dietBadge = item.dietaryType === 'VEG'
        ? '<span class="badge badge-veg">VEG</span>'
        : '<span class="badge badge-nonveg">NON-VEG</span>';
    const urgentBadge = countdown.urgent && !countdown.expired
        ? '<span class="badge badge-urgent">Urgent &lt; 2h</span>'
        : '';

    const imgHtml = item.imagePath
        ? `<img src="${escapeHtml(item.imagePath)}" alt="${escapeHtml(item.title)}">`
        : `<span>${escapeHtml(formatCategory(item.category))}</span>`;

    return `
        <article class="listing-card ${urgentClass}">
            <div class="listing-img">${imgHtml}</div>
            <div class="listing-body">
                <div class="listing-meta-row">
                    <div>${dietBadge} ${urgentBadge}</div>
                    ${statusBadge(item.status)}
                </div>
                <h3 class="listing-title">${escapeHtml(item.title)}</h3>
                <p class="listing-desc">${escapeHtml(item.description)}</p>
                <div class="listing-meta-row" style="font-size:0.86rem; color:var(--text-700);">
                    <span><strong>${escapeHtml(item.quantity)} ${escapeHtml(item.unit)}</strong> (~${escapeHtml(item.servingsEstimate)} meals)</span>
                    <span>${escapeHtml(item.city)}</span>
                </div>
                <div style="font-size:0.83rem; color:var(--text-500);">
                    By ${escapeHtml(item.donorOrganization || item.donorName)}
                    ${item.donorVerified ? '<span class="badge badge-verified">Verified</span>' : ''}
                </div>
                <div class="listing-footer">
                    <span class="countdown ${countdown.urgent ? 'urgent-text' : ''}" data-expires-at="${escapeHtml(item.expiresAt)}">
                        ${countdown.expired ? 'Expired' : `Expires in ${countdown.text}`}
                    </span>
                    <a class="btn btn-primary btn-sm" href="/listing.html?id=${item.id}">View Details</a>
                </div>
            </div>
        </article>
    `;
}

export async function initNavbar(activePage = '') {
    const navEl = document.getElementById('navbar');
    if (!navEl) return null;

    let session = { authenticated: false };
    try {
        session = await getCurrentUser();
    } catch {
        session = { authenticated: false };
    }

    const links = [
        `<a class="nav-link ${activePage === 'home' ? 'active' : ''}" href="/index.html">Home</a>`,
        `<a class="nav-link ${activePage === 'browse' ? 'active' : ''}" href="/browse.html">Browse Food</a>`
    ];

    if (session.authenticated) {
        if (session.role === 'DONOR') {
            links.push(`<a class="nav-link ${activePage === 'donor' ? 'active' : ''}" href="/donor-dashboard.html">Donor Dashboard</a>`);
            links.push(`<a class="nav-link ${activePage === 'listing-form' ? 'active' : ''}" href="/listing-form.html">+ Post Food</a>`);
        } else if (session.role === 'NGO') {
            links.push(`<a class="nav-link ${activePage === 'requests' ? 'active' : ''}" href="/my-requests.html">My Requests</a>`);
        } else if (session.role === 'ADMIN') {
            links.push(`<a class="nav-link ${activePage === 'admin' ? 'active' : ''}" href="/admin-dashboard.html">Admin Dashboard</a>`);
        }
    }

    const rightHtml = session.authenticated
        ? `
            <div class="nav-user">
                <div class="notif-wrapper">
                    <button type="button" class="btn btn-outline btn-sm" id="notifToggleBtn">
                        Alerts <span id="notifBadge" class="badge badge-urgent" style="display:none;">0</span>
                    </button>
                    <div class="notif-dropdown" id="notifDropdown"></div>
                </div>
                <span class="user-pill">
                    ${escapeHtml(session.organizationName || session.fullName)} (${escapeHtml(session.role)})
                    ${session.verified ? '<span class="badge badge-verified">Verified</span>' : ''}
                </span>
                <button type="button" class="btn btn-outline btn-sm" id="logoutBtn">Log Out</button>
            </div>
        `
        : `
            <div class="nav-user">
                <a class="btn btn-outline btn-sm" href="/login.html">Log In</a>
                <a class="btn btn-accent btn-sm" href="/register.html">Register</a>
            </div>
        `;

    navEl.innerHTML = `
        <div class="navbar-inner">
            <a class="brand" href="/index.html">
                <span class="brand-mark">FB</span>
                <span>FoodBridge</span>
            </a>
            <nav class="nav-links">${links.join('')}</nav>
            ${rightHtml}
        </div>
    `;

    if (session.authenticated) {
        document.getElementById('logoutBtn')?.addEventListener('click', async () => {
            await apiFetch('/api/auth/logout', { method: 'POST' });
            window.location.href = '/index.html';
        });
        setupNotifications();
    }

    return session;
}

async function setupNotifications() {
    const toggleBtn = document.getElementById('notifToggleBtn');
    const dropdown = document.getElementById('notifDropdown');
    const badge = document.getElementById('notifBadge');
    if (!toggleBtn || !dropdown) return;

    const load = async () => {
        try {
            const data = await apiFetch('/api/notifications');
            if (data.unreadCount > 0) {
                badge.style.display = 'inline-flex';
                badge.textContent = data.unreadCount;
            } else {
                badge.style.display = 'none';
            }
            if (!data.items || data.items.length === 0) {
                dropdown.innerHTML = '<p style="margin:0.5rem; color:var(--text-500); font-size:0.88rem;">No notifications yet.</p>';
                return;
            }
            dropdown.innerHTML = `
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:0.5rem;">
                    <strong>Notifications</strong>
                    <button type="button" class="btn btn-outline btn-sm" id="markAllReadBtn">Mark all read</button>
                </div>
                ${data.items.map(n => `
                    <div class="notif-item ${n.read ? '' : 'unread'}">
                        <div style="font-weight:700;">${escapeHtml(n.title)}</div>
                        <div style="color:var(--text-700);">${escapeHtml(n.message)}</div>
                        <div style="color:var(--text-500); font-size:0.78rem; margin-top:0.2rem;">${formatDateTime(n.createdAt)}</div>
                    </div>
                `).join('')}
            `;
            document.getElementById('markAllReadBtn')?.addEventListener('click', async () => {
                await apiFetch('/api/notifications/read-all', { method: 'POST' });
                await load();
            });
        } catch {
            // ignore background errors
        }
    };

    await load();
    toggleBtn.addEventListener('click', (e) => {
        e.stopPropagation();
        dropdown.classList.toggle('open');
    });
    document.addEventListener('click', (e) => {
        if (!dropdown.contains(e.target) && e.target !== toggleBtn) {
            dropdown.classList.remove('open');
        }
    });
}

