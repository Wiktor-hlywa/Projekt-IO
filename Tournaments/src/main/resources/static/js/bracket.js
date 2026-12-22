// ===== rysowanie drabinki =====
//
// Drabinka dwustronna: lewa polowa rund idzie od lewej do srodka, prawa od prawej do srodka,
// a final stoi na srodku. Mecze przychodza z GET /api/tournaments/{id}/bracket
// (round od 1, position od 0; zwyciezca meczu (r, p) trafia do meczu (r + 1, p / 2)).

const SVG_NS = 'http://www.w3.org/2000/svg';

// rysuje drabinke w kontenerze, zwraca jej rozmiar { width, height }
// options.compact      - mniejsza wersja do paneli
// options.onMatchClick - funkcja wolana po kliknieciu meczu, ktory mozna rozstrzygnac
function renderBracket(container, matches, options) {
    options = options || {};
    const compact = !!options.compact;

    const W = compact ? 130 : 190;     // szerokosc meczu
    const H = compact ? 44 : 62;       // wysokosc meczu
    const GAP = compact ? 22 : 46;     // odstep miedzy kolumnami
    // wysokosc miejsca na jeden mecz pierwszej rundy (options.slot pozwala rozciagnac drabinke w pionie)
    const SLOT = Math.max(compact ? 54 : 84, options.slot || 0);

    container.innerHTML = '';
    if (!matches || matches.length === 0) return { width: 0, height: 0 };

    let rounds = 0;
    matches.forEach(m => { if (m.round > rounds) rounds = m.round; });

    const columns = 2 * rounds - 1;
    const perSide = rounds >= 2 ? Math.pow(2, rounds - 2) : 1;   // mecze 1. rundy na jedna strone
    const width = columns * W + (columns - 1) * GAP;
    const height = perSide * SLOT;

    // srodek meczu (x lewej krawedzi, y srodka) i strona drabinki
    function place(round, position) {
        if (round === rounds) {
            return { x: (rounds - 1) * (W + GAP), y: height / 2, side: 'center' };
        }
        const inRound = Math.pow(2, rounds - round);
        const half = inRound / 2;
        const left = position < half;
        const k = left ? position : position - half;
        const column = left ? round - 1 : columns - round;
        return {
            x: column * (W + GAP),
            y: (k + 0.5) * Math.pow(2, round - 1) * SLOT,
            side: left ? 'left' : 'right'
        };
    }

    const wrap = document.createElement('div');
    wrap.className = 'bracket' + (compact ? ' compact' : '');
    wrap.style.width = width + 'px';
    wrap.style.height = height + 'px';

    // linie laczace mecze
    const svg = document.createElementNS(SVG_NS, 'svg');
    svg.setAttribute('width', width);
    svg.setAttribute('height', height);
    matches.forEach(m => {
        if (m.round >= rounds) return;
        const child = place(m.round, m.position);
        const parent = place(m.round + 1, Math.floor(m.position / 2));
        let x1, x2;
        if (child.side === 'left') {
            x1 = child.x + W;
            x2 = parent.x;
        } else {
            x1 = child.x;
            x2 = parent.x + W;
        }
        const mid = (x1 + x2) / 2;
        const path = document.createElementNS(SVG_NS, 'path');
        path.setAttribute('d', `M ${x1} ${child.y} H ${mid} V ${parent.y} H ${x2}`);
        if (m.winnerId) path.setAttribute('class', 'done');
        svg.appendChild(path);
    });
    wrap.appendChild(svg);

    // mecze
    matches.forEach(m => {
        const p = place(m.round, m.position);
        const box = document.createElement('div');
        box.className = 'match' + (m.round === rounds ? ' final' : '');
        box.style.left = p.x + 'px';
        box.style.top = (p.y - H / 2) + 'px';
        box.style.width = W + 'px';
        box.style.height = H + 'px';

        // wolny los: w 1. rundzie jest tylko pierwszy uczestnik i od razu wygrywa
        const bye = m.round === 1 && m.participant1Id && !m.participant2Id;
        box.appendChild(slot(m.participant1Id, m.participant1Name, m.winnerId, 'TBD'));
        box.appendChild(slot(m.participant2Id, m.participant2Name, m.winnerId, bye ? 'bye' : 'TBD'));

        const playable = options.onMatchClick && m.participant1Id && m.participant2Id && !m.winnerId;
        if (playable) {
            box.classList.add('playable');
            box.title = 'Click to enter the result';
            box.addEventListener('click', () => options.onMatchClick(m));
        }
        wrap.appendChild(box);

        if (m.round === rounds && !compact) {
            const label = document.createElement('div');
            label.className = 'bracket-label';
            label.textContent = 'Final';
            label.style.left = p.x + 'px';
            label.style.width = W + 'px';
            label.style.top = (p.y - H / 2 - 20) + 'px';
            wrap.appendChild(label);
        }
    });

    container.appendChild(wrap);
    return { width: width, height: height };
}

function slot(participantId, name, winnerId, emptyText) {
    const el = document.createElement('div');
    const text = document.createElement('span');
    if (!participantId) {
        el.className = 'slot tbd';
        text.textContent = emptyText;
    } else {
        el.className = 'slot';
        if (winnerId) el.classList.add(winnerId === participantId ? 'winner' : 'loser');
        text.textContent = name || '?';
        text.title = name || '';
    }
    el.appendChild(text);
    return el;
}

// mala drabinka w panelu: dopasowana do szerokosci kontenera (najwyzej MINI_MAX_SCALE razy
// powiekszona), a w pionie rozciagnieta odstepami miedzy meczami tak, zeby wypelnic cala wysokosc
const MINI_MAX_SCALE = 1.6;

function renderMiniBracket(container, matches) {
    container.innerHTML = '';
    if (!matches || matches.length === 0) return;
    const availableWidth = container.clientWidth || 400;
    const availableHeight = container.clientHeight || 240;

    // wymiary drabinki w wersji compact (te same liczby co w renderBracket)
    let rounds = 0;
    matches.forEach(m => { if (m.round > rounds) rounds = m.round; });
    const columns = 2 * rounds - 1;
    const perSide = rounds >= 2 ? Math.pow(2, rounds - 2) : 1;
    const width = columns * 130 + (columns - 1) * 22;

    const scale = Math.min(MINI_MAX_SCALE, availableWidth / width);
    const slot = availableHeight / scale / perSide;

    const inner = document.createElement('div');
    container.appendChild(inner);
    const size = renderBracket(inner, matches, { compact: true, slot: slot });
    inner.style.transform = `scale(${scale})`;
    inner.style.marginLeft = Math.max(0, (availableWidth - size.width * scale) / 2) + 'px';
    inner.style.height = '0';   // przeskalowana zawartosc nie rozpycha kontenera
}
