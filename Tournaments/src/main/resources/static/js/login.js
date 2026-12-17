// ===== ekran logowania i rejestracji =====

function toggleRegister() {
    const open = $('registerBox').classList.toggle('open');
    $('registerToggle').textContent = open ? 'Hide registration' : 'Register!';
    if (open) setTimeout(() => $('regNick').focus(), 250);
}

function showMsg(id, text, isError) {
    const el = $(id);
    el.textContent = text;
    el.className = 'form-msg ' + (isError ? 'error' : 'ok');
}

async function login() {
    const nickname = $('loginNick').value.trim();
    const password = $('loginPass').value;
    if (!nickname || !password) {
        showMsg('loginMsg', 'Enter your nickname and password.', true);
        return;
    }
    const r = await api('POST', '/api/auth/login', { nickname: nickname, password: password });
    if (r.ok) {
        window.location.href = 'app.html';
        return;
    }
    showMsg('loginMsg', r.status === 401 ? 'Wrong nickname or password.' : errorText(r, 'Login failed.'), true);
}

async function register() {
    const body = {
        nickname: $('regNick').value.trim(),
        firstName: $('regFirst').value.trim() || null,
        lastName: $('regLast').value.trim() || null,
        password: $('regPass').value,
        observer: $('regObserver').checked
    };
    if (!body.nickname) {
        showMsg('registerMsg', 'Nickname is required.', true);
        return;
    }
    if (body.password.length < 4) {
        showMsg('registerMsg', 'Password needs at least 4 characters.', true);
        return;
    }
    if (body.password !== $('regPass2').value) {
        showMsg('registerMsg', 'Passwords do not match.', true);
        return;
    }

    const r = await api('POST', '/api/users', body);
    if (r.ok) {
        ['regNick', 'regFirst', 'regLast', 'regPass', 'regPass2'].forEach(id => { $(id).value = ''; });
        $('regObserver').checked = false;
        showMsg('registerMsg', '', false);
        toggleRegister();
        $('loginNick').value = body.nickname;
        $('loginPass').value = '';
        $('loginPass').focus();
        showMsg('loginMsg', 'Account created. You can log in now.', false);
    } else if (r.status === 409) {
        showMsg('registerMsg', 'This nickname is already taken.', true);
    } else {
        showMsg('registerMsg', 'Check your data: nickname up to 50 characters, password 4-30 characters.', true);
    }
}

// Enter zatwierdza formularz
$('loginNick').addEventListener('keydown', e => { if (e.key === 'Enter') login(); });
$('loginPass').addEventListener('keydown', e => { if (e.key === 'Enter') login(); });
$('regPass2').addEventListener('keydown', e => { if (e.key === 'Enter') register(); });

// jesli sesja juz istnieje - od razu do panelu
api('GET', '/api/users/me').then(r => { if (r.ok) window.location.href = 'app.html'; });
