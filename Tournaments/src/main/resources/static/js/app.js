// ===== tourn_amen - panel po zalogowaniu =====
let me = null;              // zalogowany uzytkownik (GET /api/users/me)
const viewStack = [];       // historia widokow dla przycisku Back

const STATUS_LABELS = {
    DRAFT: 'Draft',
    REGISTRATION: 'Registration',
    IN_PROGRESS: 'In progress',
    FINISHED: 'Finished',
    PENDING: 'Pending',
    ACCEPTED: 'Accepted',
    REJECTED: 'Rejected'
};

const NOT_READY = 'Not available yet.';

const AVATAR_SVG = '<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.4 3.6-7 8-7s8 2.6 8 7"/></svg>';

const TROPHY_SVG = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 4h8v5a4 4 0 0 1-8 0z"/><path d="M8 6H5a3 3 0 0 0 3 4M16 6h3a3 3 0 0 1-3 4"/><path d="M12 13v4M9 20h6M10 17h4"/></svg>';

const REFRESH_MS = 5000;     // co ile odswiezac drabinke trwajacego turnieju
let bracketTimer = null;

// ================= start i nawigacja =================

async function init() {
    const r = await api('GET', '/api/users/me');
    if (!r.ok) {
        window.location.href = 'index.html';
        return;
    }
    me = r.data;
    renderUserChip();
    goHome();
}

function renderUserChip() {
    $('userName').textContent = me.nickname;
    $('userRole').textContent = ROLE_LABELS[me.role] || me.role;
}

function navigate(render) {
    viewStack.push(render);
    showCurrent(false);
}

function goBack() {
    if (viewStack.length > 1) viewStack.pop();
    showCurrent(false);
}

function goHome() {
    viewStack.length = 0;
    navigate(renderHome);
}

function refreshView() {
    showCurrent(true);
}

async function showCurrent(keepScroll) {
    stopBracketRefresh();
    $('backBar').classList.toggle('hidden', viewStack.length <= 1);
    const y = window.scrollY;
    await viewStack[viewStack.length - 1]();
    window.scrollTo(0, keepScroll ? y : 0);
}

function setTitle(text) {
    $('pageTitle').textContent = text;
    document.title = text + ' - tourn_amen';
}

// ================= pobieranie danych =================

async function getTournaments() {
    const r = await api('GET', '/api/tournaments');
    return r.ok ? r.data : [];
}

async function getMyRequests() {
    if (me.role === 'ADMIN') return [];
    const r = await api('GET', '/api/access-requests/mine');
    return r.ok ? r.data : [];
}

async function getMyRegistrationRequests() {
    if (me.role !== 'PLAYER_ORGANIZER') return [];
    const r = await api('GET', '/api/registration-requests/mine');
    return r.ok ? r.data : [];
}

// null oznacza, ze pobranie turniejow nie powiodlo sie
async function getPlaying() {
    const r = await api('GET', '/api/tournaments/playing');
    return r.ok && Array.isArray(r.data) ? r.data : null;
}

async function getBracket(tournamentId) {
    const r = await api('GET', `/api/tournaments/${tournamentId}/bracket`);
    if (r.ok) return { state: r.data.length > 0 ? 'ok' : 'empty', matches: r.data };
    if (r.status === 403) return { state: 'forbidden', matches: [] };
    return { state: 'error', matches: [] };
}

async function getUsers() {
    const r = await api('GET', '/api/users');
    return r.ok ? r.data : [];
}

async function getTeams() {
    const r = await api('GET', '/api/teams');
    return r.ok ? r.data : [];
}

function hasBracket(t) {
    return t.status === 'IN_PROGRESS' || t.status === 'FINISHED';
}

function isMine(t) {
    return t.organizer === me.nickname;
}

function followedIds(requests) {
    const ids = new Set();
    requests.forEach(r => { if (r.status === 'ACCEPTED') ids.add(r.tournamentId); });
    return ids;
}

// ================= male klocki HTML =================

function card(title, body, id, hint) {
    return `<div class="card"${id ? ` id="${id}"` : ''}>`
        + (title ? `<div class="card-title">${esc(title)}${hint ? `<span class="card-hint">${esc(hint)}</span>` : ''}</div>` : '')
        + `<div class="card-body">${body}</div></div>`;
}

function section(title, body) {
    return `<section class="section"><h2 class="section-title">${esc(title)}</h2><div class="card">${body}</div></section>`;
}

function btn(label, call, kind) {
    return `<button class="btn small ${kind || ''}" onclick="event.stopPropagation(); ${call}">${esc(label)}</button>`;
}

function badge(status, prefix) {
    const cls = 'badge badge-' + String(status).toLowerCase();
    return `<span class="${cls}">${esc((prefix || '') + (STATUS_LABELS[status] || status))}</span>`;
}

function empty(text) {
    return `<p class="empty">${esc(text)}</p>`;
}

function tournamentItem(t, actions) {
    const sub = [
        t.type === 'TEAM' ? 'Team' : 'Individual',
        t.openness === 'CLOSED' ? 'Closed registration' : 'Open registration',
        t.startDate || 'no date',
        t.location || 'no location',
        'by ' + t.organizer
    ].join(' · ');
    return `<div class="item clickable" onclick="openTournament(${t.id})">
        <div class="item-main">
            <div class="item-title">${esc(t.name)}</div>
            <div class="item-sub">${esc(sub)}</div>
        </div>
        <div class="item-side">${badge(t.status)}${actions || ''}</div>
    </div>`;
}

function tournamentList(list, emptyText) {
    if (!list || list.length === 0) return empty(emptyText);
    return '<div class="list">' + list.map(t => tournamentItem(t)).join('') + '</div>';
}

// przycisk wymagajacy dwoch klikniec (zamiast okienka "czy na pewno?")
function confirmClick(button, action) {
    if (button.dataset.armed === '1') {
        action();
        return;
    }
    button.dataset.armed = '1';
    const label = button.textContent;
    button.textContent = 'Click again to confirm';
    setTimeout(() => {
        button.dataset.armed = '';
        button.textContent = label;
    }, 3000);
}

// panel z najnowsza drabinka z listy turniejow (lista jest od najnowszego)
async function fillRecentBracket(cardId, list, emptyText) {
    const box = $(cardId).querySelector('.card-body');
    const t = list.find(hasBracket);
    if (!t) {
        box.innerHTML = empty(emptyText);
        return;
    }
    const b = await getBracket(t.id);
    if (b.state !== 'ok') {
        box.innerHTML = empty('Could not load the ladderboard.');
        return;
    }
    const champion = t.status === 'FINISHED' ? championOf(b.matches) : null;
    const championHtml = champion ? `<span class="mini-champion">${TROPHY_SVG}${esc(champion)}</span>` : '';
    box.innerHTML = `<div class="mini-caption"><span>${esc(t.name)}${championHtml}</span>${badge(t.status)}</div><div class="mini-bracket-box"></div>`;
    renderMiniBracket(box.querySelector('.mini-bracket-box'), b.matches, 240);
    const cardEl = $(cardId);
    cardEl.classList.add('clickable');
    cardEl.onclick = () => openTournament(t.id);
    cardEl.querySelector('.card-title').insertAdjacentHTML('beforeend', '<span class="card-hint">click to open</span>');
}

// ================= widok glowny =================

async function renderHome() {
    setTitle(`Hi ${me.nickname}!`);
    if (me.role === 'OBSERVER') return renderObserverHome();
    if (me.role === 'ADMIN') return renderAdminHome();
    return renderPlayerHome();
}

// ----- obserwator -----

async function renderObserverHome() {
    const [tournaments, requests] = await Promise.all([getTournaments(), getMyRequests()]);
    const followed = tournaments.filter(t => followedIds(requests).has(t.id));

    $('view').innerHTML = `
        <div class="grid-2">
            ${card('Followed tournaments', tournamentList(followed, 'No followed tournaments yet. Find one below and send a request to its organizer.'))}
            ${card('Recent ladderboard', empty('Loading...'), 'recentCard')}
        </div>
        ${browseSection(tournaments, requests)}
        <div class="actions"><button class="btn secondary" onclick="openAllBrackets()">Show all ladderboards</button></div>
        ${section('My requests', requestsList(requests))}
    `;
    renderBrowseList();
    fillRecentBracket('recentCard', followed, 'The ladderboard appears here when a followed tournament starts.');
}

// ----- gracz / organizator -----

async function renderPlayerHome() {
    const [tournaments, requests, playing, registrationRequests, teams] = await Promise.all([
        getTournaments(), getMyRequests(), getPlaying(), getMyRegistrationRequests(), getTeams()
    ]);
    const organized = tournaments.filter(isMine);
    const captainTeams = teams.filter(team => team.captainId === me.id);

    $('view').innerHTML = `
        <div class="role-label">As a player</div>
        <div class="grid-2">
            ${card('My tournaments', playing === null ? empty(NOT_READY) : tournamentList(playing, 'You are not playing in any tournament yet.'))}
            ${card('My recent ladderboard', empty('Loading...'), 'recentPlayedCard')}
        </div>

        <div class="role-label">As an organizer</div>
        <div class="grid-2">
            ${card('Organized tournaments', tournamentList(organized, 'You have not created any tournament yet.'))}
            ${card('Organized recent ladderboard', empty('Loading...'), 'recentOrganizedCard')}
        </div>

        ${section('Create a tournament', createTournamentForm())}
        ${section('Access requests to my tournaments', '<div id="incomingRequests">' + empty('Loading...') + '</div>')}
        ${section('Registration requests to my tournaments', '<div id="incomingRegistrationRequests">' + empty('Loading...') + '</div>')}
        ${browseSection(tournaments, requests, registrationRequests, captainTeams, playing || [])}
        ${section('My teams', '<div id="teamsBox">' + empty('Loading...') + '</div>')}
        ${section('My requests', requestsList(requests))}
        ${section('My registration requests', registrationRequestsList(registrationRequests))}
        <div class="actions"><button class="btn secondary" onclick="openAllBrackets()">Show all ladderboards</button></div>
    `;
    renderBrowseList();
    fillRecentBracket('recentPlayedCard', playing || [], playing === null ? NOT_READY : 'The ladderboard appears here when one of your tournaments starts.');
    fillRecentBracket('recentOrganizedCard', organized, 'The ladderboard appears here when one of your tournaments starts.');
    loadIncomingRequests(organized);
    loadTeams();
}

function createTournamentForm() {
    return `
        <div class="form-grid">
            <label class="field"><span>Name</span><input id="newName"></label>
            <label class="field"><span>Start date</span><input id="newDate" type="date"></label>
            <label class="field"><span>Location</span><input id="newLocation"></label>
            <label class="field"><span>Type</span>
                <select id="newType"><option value="INDIVIDUAL">Individual</option><option value="TEAM">Team</option></select>
            </label>
            <label class="field"><span>Registration</span>
                <select id="newOpenness"><option value="OPEN">Open</option><option value="CLOSED">Closed</option></select>
            </label>
            <label class="field"><span>Max participants</span><input id="newMax" type="number" min="2" value="8"></label>
        </div>
        <button class="btn" onclick="createTournament()">Create tournament</button>`;
}

async function createTournament() {
    const body = {
        name: $('newName').value.trim(),
        startDate: $('newDate').value || null,
        location: $('newLocation').value.trim() || null,
        type: $('newType').value,
        maxParticipants: Number($('newMax').value),
        openness: $('newOpenness').value
    };
    if (!body.name) {
        toast('Enter the tournament name.', true);
        return;
    }
    if (!(body.maxParticipants >= 2)) {
        toast('A tournament needs at least 2 participants.', true);
        return;
    }
    const r = await api('POST', '/api/tournaments', body);
    if (r.ok) {
        toast('Tournament created.');
        openTournament(r.data.id);
    } else {
        toast(errorText(r, 'Could not create the tournament.'), true);
    }
}

async function loadIncomingRequests(organized) {
    const box = $('incomingRequests');
    const registrationBox = $('incomingRegistrationRequests');
    if (organized.length === 0) {
        box.innerHTML = empty('Requests appear here when you organize a tournament.');
        registrationBox.innerHTML = empty('Registration requests appear here when you organize a tournament.');
        return;
    }
    const [accessResults, registrationResults] = await Promise.all([
        Promise.all(organized.map(t => api('GET', `/api/tournaments/${t.id}/access-requests`))),
        Promise.all(organized.map(t => api('GET', `/api/tournaments/${t.id}/registration-requests`)))
    ]);
    const pendingAccess = [];
    accessResults.forEach(r => {
        if (r.ok) r.data.forEach(req => { if (req.status === 'PENDING') pendingAccess.push(req); });
    });
    box.innerHTML = pendingAccess.length === 0
        ? empty('No pending requests.')
        : '<div class="list">' + pendingAccess.map(req => decisionItem(req, true)).join('') + '</div>';
    const pendingRegistration = [];
    registrationResults.forEach(r => {
        if (r.ok) r.data.forEach(req => { if (req.status === 'PENDING') pendingRegistration.push(req); });
    });
    if (registrationResults.some(r => !r.ok)) {
        registrationBox.innerHTML = empty('Could not load registration requests.');
    } else {
        registrationBox.innerHTML = pendingRegistration.length === 0
            ? empty('No pending registration requests.')
            : '<div class="list">' + pendingRegistration.map(registrationDecisionItem).join('') + '</div>';
    }
}

// prosba widziana przez organizatora
function decisionItem(req, showTournament) {
    const sub = showTournament ? 'wants to follow ' + req.tournamentName : 'wants to follow this tournament';
    let buttons = '';
    if (req.status !== 'ACCEPTED') buttons += btn('Accept', `decideRequest(${req.id}, 'accept')`);
    if (req.status !== 'REJECTED') buttons += btn(req.status === 'ACCEPTED' ? 'Revoke' : 'Reject', `decideRequest(${req.id}, 'reject')`, 'secondary');
    return `<div class="item">
        <div class="item-main"><div class="item-title">${esc(req.nickname)}</div><div class="item-sub">${esc(sub)}</div></div>
        <div class="item-side">${badge(req.status)}${buttons}</div>
    </div>`;
}

async function decideRequest(requestId, decision) {
    const r = await api('POST', `/api/access-requests/${requestId}/${decision}`);
    if (r.ok) {
        toast(decision === 'accept' ? 'Request accepted.' : 'Access rejected.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not update the request.'), true);
    }
}

function registrationDecisionItem(req) {
    const target = req.teamName ? `team ${req.teamName}` : 'the tournament';
    const buttons = req.status === 'PENDING'
        ? btn('Accept', `decideRegistrationRequest(${req.id}, 'accept')`)
            + btn('Reject', `decideRegistrationRequest(${req.id}, 'reject')`, 'secondary')
        : '';
    return `<div class="item">
        <div class="item-main"><div class="item-title">${esc(req.nickname)}</div>
        <div class="item-sub">requests to register ${esc(target)} in ${esc(req.tournamentName)}</div></div>
        <div class="item-side">${badge(req.status)}${buttons}</div>
    </div>`;
}

async function decideRegistrationRequest(requestId, decision) {
    const r = await api('POST', `/api/registration-requests/${requestId}/${decision}`);
    if (r.ok) {
        toast(decision === 'accept' ? 'Registration request accepted.' : 'Registration request rejected.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not update the registration request.'), true);
    }
}

// ----- admin -----

async function renderAdminHome() {
    const tournaments = await getTournaments();

    $('view').innerHTML = `
        <div class="grid-2">
            ${card('All tournaments', tournamentList(tournaments.slice(0, 5), 'There are no tournaments yet.')
                + (tournaments.length > 5 ? `<p class="empty">...and ${tournaments.length - 5} more below.</p>` : ''))}
            ${card('Recent ladderboard', empty('Loading...'), 'recentCard')}
        </div>
        ${section('Users and roles', '<div id="usersBox">' + empty('Loading...') + '</div>')}
        ${browseSection(tournaments, [])}
        <div class="actions"><button class="btn secondary" onclick="openAllBrackets()">Show all ladderboards</button></div>
    `;
    renderBrowseList();
    fillRecentBracket('recentCard', tournaments, 'No tournament has started yet.');
    loadUsersAdmin();
}

async function loadUsersAdmin() {
    const users = await getUsers();
    const rows = users.map(u => {
        const options = Object.keys(ROLE_LABELS)
            .map(role => `<option value="${role}"${role === u.role ? ' selected' : ''}>${esc(ROLE_LABELS[role])}</option>`)
            .join('');
        const name = [u.firstName, u.lastName].filter(Boolean).join(' ');
        const controls = u.id === me.id
            ? '<span class="muted small">you</span>'
            : `<select id="role-${u.id}" style="width:auto">${options}</select>${btn('Save', `saveRole(${u.id})`)}`
              + `<input id="pass-${u.id}" type="password" placeholder="New password" autocomplete="new-password" style="width:160px">`
              + btn('Reset password', `resetPassword(${u.id})`, 'secondary')
              + `<button class="btn small danger" onclick="event.stopPropagation(); confirmClick(this, () => deleteUser(${u.id}))">Delete</button>`;
        return `<div class="item">
            <div class="item-main"><div class="item-title">${esc(u.nickname)}</div><div class="item-sub">${esc(name || 'no name')}</div></div>
            <div class="item-side">${controls}</div>
        </div>`;
    });
    $('usersBox').innerHTML = rows.length ? '<div class="list">' + rows.join('') + '</div>' : empty('No users.');
}

async function resetPassword(userId) {
    const input = $('pass-' + userId);
    const newPassword = input.value;
    if (newPassword.length < 4 || newPassword.length > 30) {
        toast('The new password needs 4-30 characters.', true);
        return;
    }
    const r = await api('PUT', `/api/users/${userId}/password`, { newPassword: newPassword });
    if (r.ok) {
        input.value = '';
        toast('Password reset. Pass the new password to the user.');
    } else {
        toast(errorText(r, 'Could not reset the password.'), true);
    }
}

async function deleteUser(userId) {
    const r = await api('DELETE', `/api/users/${userId}`);
    if (r.ok) {
        toast('User deleted.');
        loadUsersAdmin();
    } else {
        toast(errorText(r, 'Could not delete the user.'), true);
    }
}

async function saveRole(userId) {
    const r = await api('PATCH', `/api/users/${userId}/role`, { role: $('role-' + userId).value });
    if (r.ok) {
        toast('Role saved. The user will see the change after logging in again.');
    } else {
        toast(errorText(r, 'Could not change the role.'), true);
    }
}

// ================= przegladanie turniejow =================

let browseData = { tournaments: [], requests: [], registrationRequests: [], captainTeams: [], playing: [] };

function browseSection(tournaments, requests, registrationRequests, captainTeams, playing) {
    browseData = {
        tournaments: tournaments,
        requests: requests,
        registrationRequests: registrationRequests || [],
        captainTeams: captainTeams || [],
        playing: playing || []
    };
    const statuses = ['DRAFT', 'REGISTRATION', 'IN_PROGRESS', 'FINISHED']
        .map(s => `<option value="${s}">${STATUS_LABELS[s]}</option>`).join('');
    return section('Browse for tournaments', `
        <div class="search-row">
            <input id="browseSearch" placeholder="Search by name, organizer or location" oninput="renderBrowseList()">
            <select id="browseStatus" onchange="renderBrowseList()"><option value="">All statuses</option>${statuses}</select>
        </div>
        <div id="browseList"></div>`);
}

function renderBrowseList() {
    const query = $('browseSearch').value.trim().toLowerCase();
    const status = $('browseStatus').value;
    const requestByTournament = {};
    browseData.requests.forEach(r => { requestByTournament[r.tournamentId] = r; });

    const list = browseData.tournaments.filter(t =>
        (!status || t.status === status)
        && (!query || [t.name, t.organizer, t.location].some(v => (v || '').toLowerCase().includes(query))));

    $('browseList').innerHTML = list.length === 0
        ? empty('No tournaments match your search.')
        : '<div class="list">' + list.map(t => tournamentItem(t, browseActions(
            t, requestByTournament[t.id], browseData.registrationRequests, browseData.captainTeams, browseData.playing
        ))).join('') + '</div>';
}

function browseActions(t, request, registrationRequests, captainTeams, playing) {
    let html = '';
    if (me.role === 'PLAYER_ORGANIZER' && !isMine(t) && t.status === 'REGISTRATION' && t.type === 'INDIVIDUAL') {
        const registrationRequest = registrationRequests.find(r => r.tournamentId === t.id && r.userId === me.id);
        const isPlaying = playing.some(played => played.id === t.id);
        if (isPlaying || (registrationRequest && registrationRequest.status === 'ACCEPTED')) {
            html += badge('ACCEPTED', 'Registration: ');
        } else if (registrationRequest && registrationRequest.status === 'PENDING') {
            html += badge('PENDING', 'Registration: ');
        } else {
            html += btn(t.openness === 'CLOSED' ? 'Request to join' : 'Join',
                `joinOrRequestTournament(${t.id}, '${t.openness}', null)`);
        }
    } else if (me.role === 'PLAYER_ORGANIZER' && !isMine(t) && t.status === 'REGISTRATION' && t.type === 'TEAM') {
        if (captainTeams.length === 0) {
            html += '<span class="muted small">Only a team captain can register or request a team.</span>';
        } else {
            html += captainTeams.map(team => {
                const request = registrationRequests.find(r => r.tournamentId === t.id && r.teamId === team.id);
                if (request && request.status !== 'REJECTED') {
                    return badge(request.status, `${team.name}: `);
                }
                const action = t.openness === 'CLOSED' ? 'Request' : 'Register';
                return btn(`${action} ${team.name}`,
                    `joinOrRequestTournament(${t.id}, '${t.openness}', ${team.id})`);
            }).join('');
        }
    }
    if (me.role !== 'ADMIN' && !isMine(t)) {
        if (request && request.status !== 'REJECTED') {
            html += badge(request.status, 'Access: ');
        } else {
            html += btn(request ? 'Request again' : 'Request access', `requestAccess(${t.id})`, 'secondary');
        }
    }
    return html;
}

function requestsList(requests) {
    if (requests.length === 0) return empty('You have not sent any requests yet.');
    return '<div class="list">' + requests.map(r => `
        <div class="item clickable" onclick="openTournament(${r.tournamentId})">
            <div class="item-main"><div class="item-title">${esc(r.tournamentName)}</div><div class="item-sub">request for access to details</div></div>
            <div class="item-side">${badge(r.status)}</div>
        </div>`).join('') + '</div>';
}

function registrationRequestsList(requests) {
    if (requests.length === 0) return empty('You have not sent any registration requests yet.');
    return '<div class="list">' + requests.map(r => `
        <div class="item clickable" onclick="openTournament(${r.tournamentId})">
            <div class="item-main"><div class="item-title">${esc(r.tournamentName)}</div>
            <div class="item-sub">${r.teamName ? `team ${esc(r.teamName)}` : 'individual registration request'}</div></div>
            <div class="item-side">${badge(r.status)}</div>
        </div>`).join('') + '</div>';
}

async function requestAccess(tournamentId) {
    const r = await api('POST', `/api/tournaments/${tournamentId}/access-requests`);
    if (r.ok) {
        toast('Request sent to the organizer.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not send the request.'), true);
    }
}

async function joinTournament(tournamentId) {
    const r = await api('POST', `/api/tournaments/${tournamentId}/participants/me`);
    if (r.ok) {
        toast('You joined the tournament.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not join the tournament.'), true);
    }
}

async function joinOrRequestTournament(tournamentId, openness, teamId) {
    let r;
    if (openness === 'CLOSED') {
        r = await api('POST', `/api/tournaments/${tournamentId}/registration-requests`, {
            teamId: teamId || null
        });
    } else if (teamId) {
        r = await api('POST', `/api/tournaments/${tournamentId}/participants/teams?teamId=${teamId}`);
    } else {
        r = await api('POST', `/api/tournaments/${tournamentId}/participants/me`);
    }

    if (r.ok) {
        toast(openness === 'CLOSED' ? 'Registration request sent.' : 'You joined the tournament.');
        refreshView();
    } else {
        toast(errorText(r, openness === 'CLOSED'
            ? 'Could not send the registration request.'
            : 'Could not join the tournament.'), true);
    }
}

async function leaveTournament(tournamentId) {
    const r = await api('DELETE', `/api/tournaments/${tournamentId}/participants/me`);
    if (r.ok) {
        toast('You left the tournament.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not leave the tournament.'), true);
    }
}

// ================= druzyny =================

async function loadTeams() {
    const [teams, users] = await Promise.all([getTeams(), getUsers()]);
    const idByNick = {};
    users.forEach(u => { idByNick[u.nickname] = u.id; });
    const players = users.filter(u => u.role === 'PLAYER_ORGANIZER');
    const myTeams = teams.filter(t => t.members.includes(me.nickname));

    const teamCards = myTeams.map(t => {
        const isCaptain = t.captainId === me.id;
        const chips = t.members.map(nick => {
            const captain = nick === t.captainNickname;
            const remove = isCaptain && !captain
                ? `<button title="Remove" onclick="removeMember(${t.id}, ${idByNick[nick]})">&times;</button>` : '';
            return `<span class="chip${captain ? ' captain' : ''}">${esc(nick)}${captain ? ' <span class="muted small">captain</span>' : ''}${remove}</span>`;
        }).join('');
        let addRow = '';
        if (isCaptain) {
            const options = players.filter(u => !t.members.includes(u.nickname))
                .map(u => `<option value="${u.id}">${esc(u.nickname)}</option>`).join('');
            addRow = options
                ? `<div class="actions"><select id="addMember-${t.id}">${options}</select>${btn('Add member', `addMember(${t.id})`)}</div>`
                : '';
        }
        return `<div class="item" style="display:block">
            <div class="item-title">${esc(t.name)}</div>
            <div class="chips">${chips}</div>
            ${addRow}
        </div>`;
    }).join('');

    $('teamsBox').innerHTML = `
        ${myTeams.length ? '<div class="list">' + teamCards + '</div>' : empty('You are not in any team yet.')}
        <div class="actions">
            <input id="newTeamName" placeholder="New team name" style="max-width:280px">
            <button class="btn small" onclick="createTeam()">Create team</button>
        </div>`;
}

async function createTeam() {
    const name = $('newTeamName').value.trim();
    if (name.length < 2) {
        toast('Team name needs at least 2 characters.', true);
        return;
    }
    const r = await api('POST', '/api/teams', { name: name });
    if (r.ok) {
        toast('Team created. You are its captain.');
        loadTeams();
    } else {
        toast(r.status === 409 ? 'A team with this name already exists.' : 'Could not create the team.', true);
    }
}

async function addMember(teamId) {
    const userId = Number($('addMember-' + teamId).value);
    const r = await api('POST', `/api/teams/${teamId}/members`, { userId: userId });
    if (r.ok) {
        toast('Member added.');
        loadTeams();
    } else {
        toast(r.status === 403 ? 'Only the captain can add members.' : 'Could not add the member.', true);
    }
}

async function removeMember(teamId, userId) {
    const r = await api('DELETE', `/api/teams/${teamId}/members/${userId}`);
    if (r.ok) {
        toast('Member removed.');
        loadTeams();
    } else {
        toast(r.status === 403 ? 'Only the captain can remove members.' : 'Could not remove the member.', true);
    }
}

// ================= wszystkie drabinki =================

function openAllBrackets() {
    navigate(renderAllBrackets);
}

async function renderAllBrackets() {
    setTitle('All ladderboards');
    const tournaments = await getTournaments();
    let list;
    if (me.role === 'ADMIN') {
        list = tournaments;
    } else {
        const [requests, playing] = await Promise.all([getMyRequests(), me.role === 'PLAYER_ORGANIZER' ? getPlaying() : null]);
        const visible = followedIds(requests);
        (playing || []).forEach(t => visible.add(t.id));
        list = tournaments.filter(t => visible.has(t.id) || isMine(t));
    }
    list = list.filter(hasBracket);

    if (list.length === 0) {
        $('view').innerHTML = card('', empty('No ladderboards to show yet.'));
        return;
    }
    $('view').innerHTML = '<div class="grid-auto">'
        + list.map(t => card(t.name, empty('Loading...'), 'allBr-' + t.id)).join('')
        + '</div>';
    list.forEach(t => fillRecentBracket('allBr-' + t.id, [t], ''));
}

// ================= szczegoly turnieju =================

function openTournament(tournamentId) {
    navigate(() => renderTournament(tournamentId));
}

async function renderTournament(tournamentId) {
    const tournaments = await getTournaments();
    const t = tournaments.find(x => x.id === tournamentId);
    if (!t) {
        setTitle('Tournament');
        $('view').innerHTML = card('', empty('This tournament no longer exists.'));
        return;
    }
    setTitle(t.name);

    const isOrganizer = isMine(t);
    const isAdmin = me.role === 'ADMIN';
    const canManage = isOrganizer || isAdmin;
    const isPlayer = me.role === 'PLAYER_ORGANIZER';

    const [bracket, participantsR, requestsR, registrationRequestsR, myRequests, myRegistrationRequests, users, teams] = await Promise.all([
        getBracket(t.id),
        api('GET', `/api/tournaments/${t.id}/participants`),
        isOrganizer ? api('GET', `/api/tournaments/${t.id}/access-requests`) : null,
        isOrganizer ? api('GET', `/api/tournaments/${t.id}/registration-requests`) : null,
        getMyRequests(),
        getMyRegistrationRequests(),
        canManage ? getUsers() : [],
        isPlayer && t.type === 'TEAM' ? getTeams() : []
    ]);
    const myRequest = myRequests.find(r => r.tournamentId === t.id);
    const myRegistrationRequest = myRegistrationRequests.filter(r => r.tournamentId === t.id
        && (r.userId === me.id || r.teamId != null));

    // --- informacje ogolne i akcje ---
    const info = `
        <div class="info-grid">
            <div><div class="info-label">Status</div><div class="info-value">${badge(t.status)}</div></div>
            <div><div class="info-label">Type</div><div class="info-value">${t.type === 'TEAM' ? 'Team' : 'Individual'}</div></div>
            <div><div class="info-label">Registration</div><div class="info-value">${t.openness === 'CLOSED' ? 'Closed' : 'Open'}</div></div>
            <div><div class="info-label">Start date</div><div class="info-value">${esc(t.startDate || '-')}</div></div>
            <div><div class="info-label">Location</div><div class="info-value">${esc(t.location || '-')}</div></div>
            <div><div class="info-label">Organizer</div><div class="info-value">${esc(t.organizer)}</div></div>
            <div><div class="info-label">Max participants</div><div class="info-value">${t.maxParticipants}</div></div>
        </div>
        <div class="actions">${tournamentActions(t, canManage, isPlayer, bracket, myRequest, teams, myRegistrationRequest)}</div>`;

    // --- uczestnicy ---
    let participants;
    if (participantsR.ok && Array.isArray(participantsR.data)) {
        participants = participantsR.data.length === 0
            ? empty('Nobody has joined yet.')
            : '<div class="chips">' + participantsR.data.map(p => {
                const name = p.nickname || p.teamName || '?';
                const remove = canManage && p.userId && t.status === 'REGISTRATION'
                    ? `<button title="Remove" onclick="removeParticipant(${t.id}, ${p.userId})">&times;</button>` : '';
                return `<span class="chip">${esc(name)}${remove}</span>`;
            }).join('') + '</div>';
    } else if (participantsR.status === 403) {
        participants = empty('You can see participants after the organizer accepts your request.');
    } else {
        participants = empty('Participant list: ' + NOT_READY);
    }
    if (canManage && t.status === 'REGISTRATION' && t.type === 'INDIVIDUAL') {
        const options = users.filter(u => u.role === 'PLAYER_ORGANIZER')
            .map(u => `<option value="${u.id}">${esc(u.nickname)}</option>`).join('');
        if (options) {
            participants += `<div class="actions"><select id="addPlayer">${options}</select>${btn('Add player', `addPlayer(${t.id})`)}</div>`;
        }
    }

    // --- drabinka ---
    let bracketHtml;
    if (bracket.state === 'ok') {
        bracketHtml = '';
        const champion = t.status === 'FINISHED' ? championOf(bracket.matches) : null;
        if (champion) {
            bracketHtml += `<div class="champion"><span class="trophy">${TROPHY_SVG}</span>`
                + `<div><div class="champion-label">Champion</div><div class="champion-name">${esc(champion)}</div></div></div>`;
        }
        if (t.status === 'IN_PROGRESS') {
            bracketHtml += '<p class="live-hint"><span class="live-dot"></span>Live - updates every few seconds</p>';
        }
        bracketHtml += '<div class="bracket-scroll"><div id="bracketFull"></div></div><div id="resultPicker"></div>';
    } else if (bracket.state === 'forbidden') {
        bracketHtml = empty('You can see the ladderboard after the organizer accepts your request.');
    } else if (bracket.state === 'empty') {
        bracketHtml = empty('The ladderboard appears when the tournament starts.');
    } else {
        bracketHtml = empty('Could not load the ladderboard.');
    }

    // --- prosby (tylko organizator) ---
    let requestsHtml = '';
    if (requestsR) {
        const list = requestsR.ok ? requestsR.data : [];
        requestsHtml = section('Access requests', list.length === 0
            ? empty('Nobody has asked for access yet.')
            : '<div class="list">' + list.map(req => decisionItem(req, false)).join('') + '</div>');
    }
    if (registrationRequestsR) {
        const list = registrationRequestsR.ok ? registrationRequestsR.data : [];
        requestsHtml += section('Registration requests', list.length === 0
            ? empty('Nobody has asked to join yet.')
            : '<div class="list">' + list.map(registrationDecisionItem).join('') + '</div>');
    }

    $('view').innerHTML = `
        ${card('', info)}
        ${section('Ladderboard', bracketHtml)}
        ${section('Participants', participants)}
        ${requestsHtml}`;

    if (bracket.state === 'ok') {
        const canReport = canManage && t.status === 'IN_PROGRESS';
        renderBracket($('bracketFull'), bracket.matches, { onMatchClick: canReport ? showResultPicker : null });
        if (canReport) {
            $('resultPicker').innerHTML = '<p class="empty">Click a highlighted match to enter its result.</p>';
        }
        if (t.status === 'IN_PROGRESS') {
            startBracketRefresh(t.id, bracket.matches, canReport);
        }
    }
}

// zwyciezca finalu (mecz z najwyzsza runda)
function championOf(matches) {
    let final = null;
    matches.forEach(m => { if (!final || m.round > final.round) final = m; });
    return final && final.winnerName ? final.winnerName : null;
}

// co kilka sekund pobiera drabinke i przerysowuje ja, gdy cos sie zmienilo
function startBracketRefresh(tournamentId, matches, canReport) {
    let last = JSON.stringify(matches);
    bracketTimer = setInterval(async () => {
        if (!$('bracketFull')) {
            stopBracketRefresh();
            return;
        }
        const b = await getBracket(tournamentId);
        if (b.state !== 'ok') return;
        const current = JSON.stringify(b.matches);
        if (current === last) return;
        last = current;
        if (championOf(b.matches)) {
            refreshView();          // final rozstrzygniety -> pelne odswiezenie (baner mistrza)
            return;
        }
        renderBracket($('bracketFull'), b.matches, { onMatchClick: canReport ? showResultPicker : null });
    }, REFRESH_MS);
}

function stopBracketRefresh() {
    clearInterval(bracketTimer);
    bracketTimer = null;
}

function tournamentActions(t, canManage, isPlayer, bracket, myRequest, teams, myRegistrationRequests) {
    let html = '';
    if (canManage && t.status === 'DRAFT') {
        html += btn('Open registration', `tournamentAction(${t.id}, 'open-registration')`);
    }
    if (canManage && t.status === 'REGISTRATION') {
        html += btn('Start tournament', `tournamentAction(${t.id}, 'start')`);
    }
    if (isPlayer && !isMine(t) && t.status === 'REGISTRATION') {
        if (t.type === 'INDIVIDUAL') {
            const registrationRequest = myRegistrationRequests.find(r => r.userId === me.id);
            if (t.openness === 'CLOSED' && registrationRequest
                    && registrationRequest.status !== 'REJECTED') {
                html += badge(registrationRequest.status, 'Registration: ');
            } else {
                html += btn(t.openness === 'CLOSED' ? 'Request to join' : 'Join',
                    `joinOrRequestTournament(${t.id}, '${t.openness}', null)`);
            }
            if (t.openness === 'OPEN' || (registrationRequest && registrationRequest.status === 'ACCEPTED')) {
                html += btn('Leave', `leaveTournament(${t.id})`, 'secondary');
            }
        } else {
            const myCaptainTeams = teams.filter(team => team.captainId === me.id);
            if (myCaptainTeams.length) {
                html += myCaptainTeams.map(team => {
                    const request = myRegistrationRequests.find(r => r.teamId === team.id);
                    if (request && request.status !== 'REJECTED') {
                        return badge(request.status, `${team.name}: `);
                    }
                    const action = t.openness === 'CLOSED' ? 'Request' : 'Register';
                    return btn(`${action} ${team.name}`,
                        `joinOrRequestTournament(${t.id}, '${t.openness}', ${team.id})`);
                }).join('');
            } else {
                html += '<span class="muted small">Only a team captain can register a team.</span>';
            }
        }
    }
    if (!canManage && bracket.state === 'forbidden') {
        if (myRequest && myRequest.status === 'PENDING') {
            html += badge('PENDING', 'Access: ');
        } else {
            html += btn(myRequest ? 'Request access again' : 'Request access', `requestAccess(${t.id})`, 'secondary');
        }
    }
    if (canManage) {
        html += `<button class="btn small danger" onclick="confirmClick(this, () => deleteTournament(${t.id}))">Delete tournament</button>`;
    }
    return html;
}

async function tournamentAction(tournamentId, action) {
    const r = await api('POST', `/api/tournaments/${tournamentId}/${action}`);
    if (r.ok) {
        toast(action === 'start' ? 'Tournament started. The ladderboard is ready.' : 'Registration is open.');
        refreshView();
    } else {
        toast(errorText(r, 'Operation failed.'), true);
    }
}

async function deleteTournament(tournamentId) {
    const r = await api('DELETE', `/api/tournaments/${tournamentId}`);
    if (r.ok) {
        toast('Tournament deleted.');
        goBack();
    } else {
        toast(errorText(r, 'Could not delete the tournament.'), true);
    }
}

async function registerTeam(tournamentId) {
    const teamId = $('teamSelect').value;
    const r = await api('POST', `/api/tournaments/${tournamentId}/participants/teams?teamId=${teamId}`);
    if (r.ok) {
        toast('Your team is registered.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not register the team.'), true);
    }
}

async function addPlayer(tournamentId) {
    const userId = $('addPlayer').value;
    const r = await api('POST', `/api/tournaments/${tournamentId}/participants/players?userId=${userId}`);
    if (r.ok) {
        toast('Player added.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not add the player.'), true);
    }
}

async function removeParticipant(tournamentId, userId) {
    const r = await api('DELETE', `/api/tournaments/${tournamentId}/participants/${userId}`);
    if (r.ok) {
        toast('Participant removed.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not remove the participant.'), true);
    }
}

// wybor zwyciezcy po kliknieciu meczu w drabince
function showResultPicker(match) {
    $('resultPicker').innerHTML = `
        <div class="picker">
            <div>Who won the match <b>${esc(match.participant1Name)}</b> vs <b>${esc(match.participant2Name)}</b> (round ${match.round})?</div>
            <div class="actions">
                ${btn(match.participant1Name || '?', `reportResult(${match.id}, ${match.participant1Id})`)}
                ${btn(match.participant2Name || '?', `reportResult(${match.id}, ${match.participant2Id})`)}
                ${btn('Cancel', 'hideResultPicker()', 'secondary')}
            </div>
        </div>`;
    $('resultPicker').scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

function hideResultPicker() {
    $('resultPicker').innerHTML = '<p class="empty">Click a highlighted match to enter its result.</p>';
}

async function reportResult(matchId, winnerId) {
    const r = await api('POST', `/api/matches/${matchId}/result`, { winnerId: winnerId });
    if (r.ok) {
        toast('Result saved.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not save the result.'), true);
    }
}

// ================= konto =================

function openAccount() {
    if (viewStack[viewStack.length - 1] === renderAccount) return;
    navigate(renderAccount);
}

async function renderAccount() {
    setTitle('My account');
    const r = await api('GET', '/api/users/me');
    if (r.ok) {
        me = r.data;
        renderUserChip();
    }
    const fullName = [me.firstName, me.lastName].filter(Boolean).join(' ');

    $('view').innerHTML = `
        <div class="grid-2">
            ${card('Profile', `
                <div class="profile">
                    <div class="avatar big">${AVATAR_SVG}</div>
                    <div>
                        <div class="profile-name">${esc(me.nickname)}</div>
                        <div class="muted">${esc(fullName || 'No name set')}</div>
                        <div style="margin-top:6px"><span class="badge">${esc(ROLE_LABELS[me.role] || me.role)}</span></div>
                    </div>
                </div>
                <div class="actions"><button class="btn secondary" onclick="logout()">Log out</button></div>`)}

            ${card('Edit profile', `
                <label class="field"><span>First name</span><input id="accFirst" value="${esc(me.firstName || '')}"></label>
                <label class="field"><span>Last name</span><input id="accLast" value="${esc(me.lastName || '')}"></label>
                <button class="btn" onclick="saveProfile()">Save</button>`)}

            ${card('Change password', `
                <label class="field"><span>Current password</span><input id="accOldPass" type="password" autocomplete="current-password"></label>
                <label class="field"><span>New password</span><input id="accNewPass" type="password" autocomplete="new-password"></label>
                <label class="field"><span>Repeat new password</span><input id="accNewPass2" type="password" autocomplete="new-password"></label>
                <button class="btn" onclick="changePassword()">Change password</button>`)}

            ${card('Delete account', `
                <p class="muted" style="margin-top:0">Deleting your account is permanent. It is not possible while you organize
                a tournament, captain a team or are registered in a tournament.</p>
                <button class="btn danger" onclick="confirmClick(this, deleteAccount)">Delete my account</button>`)}
        </div>`;
}

async function saveProfile() {
    const r = await api('PATCH', '/api/users/me', {
        firstName: $('accFirst').value.trim() || null,
        lastName: $('accLast').value.trim() || null
    });
    if (r.ok) {
        me = r.data;
        toast('Profile saved.');
        refreshView();
    } else {
        toast(errorText(r, 'Could not save the profile.'), true);
    }
}

async function changePassword() {
    const currentPassword = $('accOldPass').value;
    const newPassword = $('accNewPass').value;
    if (!currentPassword) {
        toast('Enter your current password.', true);
        return;
    }
    if (newPassword.length < 4 || newPassword.length > 30) {
        toast('The new password needs 4-30 characters.', true);
        return;
    }
    if (newPassword !== $('accNewPass2').value) {
        toast('New passwords do not match.', true);
        return;
    }
    const r = await api('PUT', '/api/users/me/password', { currentPassword: currentPassword, newPassword: newPassword });
    if (r.ok) {
        ['accOldPass', 'accNewPass', 'accNewPass2'].forEach(id => { $(id).value = ''; });
        toast('Password changed.');
    } else {
        toast(errorText(r, 'Could not change the password.'), true);
    }
}

async function deleteAccount() {
    const r = await api('DELETE', '/api/users/me');
    if (r.ok) {
        window.location.href = 'index.html';
    } else {
        toast(errorText(r, 'Could not delete the account.'), true);
    }
}

async function logout() {
    await api('POST', '/api/auth/logout');
    window.location.href = 'index.html';
}

init();
