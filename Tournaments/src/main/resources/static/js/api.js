// ===== wspolne funkcje dla index.html i app.html =====

const $ = id => document.getElementById(id);

const ROLE_LABELS = {
    ADMIN: 'Admin',
    PLAYER_ORGANIZER: 'Player / Organizer',
    OBSERVER: 'Observer'
};

// zabezpiecza tekst wstawiany do HTML
function esc(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

// token CSRF z ciasteczka XSRF-TOKEN (ustawia je Spring Security)
function csrfToken() {
    const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
    return match ? decodeURIComponent(match[1]) : null;
}

// zapytanie do backendu -> { ok, status, data }
async function api(method, url, body) {
    const options = { method: method, headers: {} };
    if (body !== undefined) {
        options.headers['Content-Type'] = 'application/json';
        options.body = JSON.stringify(body);
    }
    if (method !== 'GET') {
        const token = csrfToken();
        if (token) options.headers['X-XSRF-TOKEN'] = token;
    }
    const res = await fetch(url, options);

    // sesja wygasla w trakcie pracy w panelu -> na ekran logowania
    if (res.status === 401 && document.body.dataset.page === 'app') {
        window.location.href = 'index.html';
    }

    const text = await res.text();
    let data = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch (e) {
            data = text;
        }
    }
    return { ok: res.ok, status: res.status, data: data };
}

function errorText(result, fallback) {
    if (result.data && result.data.message) return result.data.message;
    if (result.status === 401) return 'Your session has expired. Please log in again.';
    if (result.status === 403) return 'You are not allowed to do this.';
    return fallback;
}

let toastTimer = null;

function toast(message, isError) {
    const el = $('toast');
    el.textContent = message;
    el.className = 'toast show' + (isError ? ' error' : '');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { el.className = 'toast'; }, 3200);
}
