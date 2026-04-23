// ─── auth.js ─────────────────────────────────────────────────────────────────
// Shared persistent authentication module used by all pages.
//
// Security contract:
//  - Admin link is NEVER in the HTML DOM. It is created and appended only
//    after the backend /api/users/me endpoint confirms role === 'ADMIN'.
//  - admin.html performs a synchronous token check (redirects if missing)
//    AND an async backend role check (redirects if not ADMIN).
//  - auth:ready fires only AFTER role is confirmed so page scripts never
//    execute before the role is known.
// ─────────────────────────────────────────────────────────────────────────────

const TOKEN_KEY = 'livebid_token';

window.__auth = { jwt: null, profile: null, role: null };

// ─── Synchronous admin.html token guard ───────────────────────────────────────
// Runs immediately — if there is no token at all, the user cannot be admin.
(function immediateAdminGuard() {
    if (!window.location.pathname.endsWith('admin.html')) return;
    if (!localStorage.getItem(TOKEN_KEY)) {
        window.location.replace('index.html');
    }
})();

// ─── Google GSI Callback ──────────────────────────────────────────────────────
function handleGoogleSignIn(response) {
    persistSession(response.credential);
}

function persistSession(token) {
    localStorage.setItem(TOKEN_KEY, token);
    window.__auth.jwt     = token;
    window.__auth.profile = decodeJwt(token);

    renderLoggedIn(window.__auth.profile);

    // Role must be confirmed BEFORE auth:ready fires
    fetchAndApplyRole(token).then(() => {
        document.dispatchEvent(new CustomEvent('auth:ready', {
            detail: { jwt: token, payload: window.__auth.profile }
        }));
    });
}

function decodeJwt(token) {
    try {
        return JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    } catch { return {}; }
}

function renderLoggedIn(payload) {
    document.getElementById('authArea')?.classList.add('hidden');
    document.getElementById('userInfo')?.classList.remove('hidden');
    const nameEl   = document.getElementById('userName');
    const avatarEl = document.getElementById('userAvatar');
    if (nameEl)   nameEl.textContent = escapeHtml(payload.name || payload.email || 'User');
    if (avatarEl) avatarEl.src       = escapeHtml(payload.picture || '');
}

// ─── Role Fetch ────────────────────────────────────────────────────────────────
// Returns a Promise. Always resolves (never rejects) — failures default to USER.
async function fetchAndApplyRole(token) {
    try {
        const res = await fetch('/api/users/me', {
            headers: { 'Authorization': 'Bearer ' + token }
        });

        if (!res.ok) {
            handleRole(null);
            return;
        }

        const data = await res.json();
        handleRole(data.role);

    } catch (e) {
        console.warn('[auth.js] Role fetch failed:', e.message);
        handleRole(null);
    }
}

function handleRole(role) {
    window.__auth.role = role;
    const isAdmin = (role === 'ADMIN');

    // Phase 3: inject Admin link into the DOM only for ADMIN users
    injectOrRemoveAdminLink(isAdmin);

    // Hard redirect non-admins away from admin.html
    if (!isAdmin && window.location.pathname.endsWith('admin.html')) {
        alert('Access denied. Admin privileges required.');
        window.location.replace('index.html');
        return;
    }

    document.dispatchEvent(new CustomEvent('auth:role', { detail: { role } }));
}

/**
 * Phase 3: DOM injection strategy.
 * The Admin link does NOT exist in the HTML source — it is created here only
 * when the backend confirms ADMIN role. There is no hidden element to reveal;
 * there is nothing in the DOM for a regular user to unhide via DevTools.
 */
function injectOrRemoveAdminLink(isAdmin) {
    const slot = document.getElementById('adminNavSlot');
    if (!slot) return;

    // Remove any previously injected link first
    const existing = document.getElementById('adminNavLink');
    if (existing) existing.remove();

    if (isAdmin) {
        const link = document.createElement('a');
        link.id        = 'adminNavLink';
        link.href      = 'admin.html';
        link.className = 'nav-link';
        link.textContent = '⚙️ Admin';
        slot.appendChild(link);
    }
    // If not admin: slot stays empty — nothing in the DOM to inspect or manipulate
}

// ─── Sign Out ─────────────────────────────────────────────────────────────────
function signOut() {
    localStorage.removeItem(TOKEN_KEY);
    window.__auth = { jwt: null, profile: null, role: null };

    document.getElementById('authArea')?.classList.remove('hidden');
    document.getElementById('userInfo')?.classList.add('hidden');

    // Remove the admin link from the DOM on sign out
    document.getElementById('adminNavLink')?.remove();

    document.dispatchEvent(new CustomEvent('auth:signout'));

    if (window.location.pathname.endsWith('admin.html')) {
        window.location.replace('index.html');
    }
}

// ─── Auto-Restore Session on Page Load ────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
    const stored = localStorage.getItem(TOKEN_KEY);
    if (!stored) {
        // No session — make sure no admin link is in the DOM
        document.getElementById('adminNavLink')?.remove();
        return;
    }

    // Validate token expiry client-side before hitting the server
    const payload = decodeJwt(stored);
    const nowSec  = Math.floor(Date.now() / 1000);
    if (payload.exp && payload.exp < nowSec) {
        localStorage.removeItem(TOKEN_KEY);
        if (window.location.pathname.endsWith('admin.html')) {
            window.location.replace('index.html');
        }
        return;
    }

    window.__auth.jwt     = stored;
    window.__auth.profile = payload;
    renderLoggedIn(payload);

    // Role first, auth:ready second
    fetchAndApplyRole(stored).then(() => {
        document.dispatchEvent(new CustomEvent('auth:ready', {
            detail: { jwt: stored, payload }
        }));
    });
});

// ─── XSS Helper ───────────────────────────────────────────────────────────────
function escapeHtml(str) {
    return String(str || '')
        .replace(/&/g, '&amp;').replace(/</g, '&lt;')
        .replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}
