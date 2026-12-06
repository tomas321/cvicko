'use strict';

const DAYS = ['Pondelok', 'Utorok', 'Streda', 'Štvrtok', 'Piatok', 'Sobota', 'Nedeľa'];
const DAYS_SHORT = ['Po', 'Ut', 'St', 'Št', 'Pi', 'So', 'Ne'];
const KIND = { strength: 'Sila', cardio: 'Kardio', fun: 'Zábava' };
const KIND_LONG = {
  strength: 'Sila – váha a opakovania',
  cardio: 'Kardio – čas, vzdialenosť, náročnosť',
  fun: 'Zábava – len čas',
};

const STATUS = { green: 'Splnené', orange: 'Čiastočne', red: 'Nesplnené' };
const ICON_PICKS = ['🏋️', '💪', '🏊', '🧗', '🚴', '⛷️', '🔁', '🦘', '🧱', '🧘', '🥾', '🏃'];
const MONTHS = ['január', 'február', 'marec', 'apríl', 'máj', 'jún', 'júl', 'august', 'september', 'október', 'november', 'december'];

let S = null; // stav zo servera
const ui = {
  trainingsTab: 'treningy', editTraining: null, editActivity: null, progresActivity: null,
  editPrinciples: false, extraActs: [], showArchived: false, clear: [], lastTab: null, reports: {},
  calMonth: null, calDay: null,
};

// ---------- pomocné ----------
const $ = (sel, root = document) => root.querySelector(sel);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmt = (x, d = 1) => (x == null || x === '' ? '–' : String(Math.round(x * 10 ** d) / 10 ** d).replace('.', ','));
const parseNum = v => {
  v = String(v ?? '').trim().replace(',', '.');
  if (!v) return null;
  const n = Number(v);
  return Number.isFinite(n) ? n : NaN;
};
const actById = id => S.activities.find(a => a.id === Number(id));
const trById = id => S.trainings.find(t => t.id === Number(id));
const dateSk = iso => { const [y, m, d] = String(iso).slice(0, 10).split('-'); return `${+d}. ${+m}. ${y}`; };
const weekdayOf = iso => (new Date(String(iso).slice(0, 10) + 'T12:00:00').getDay() + 6) % 7;
const localIso = () => { const d = new Date(); d.setMinutes(d.getMinutes() - d.getTimezoneOffset()); return d.toISOString().slice(0, 19); };
const uid = () => (crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(16).slice(2)}`);
const tIcon = t => t?.icon || actById(t?.items?.[0]?.activity_id)?.icon || '🏋️';
const isoDate = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
const delta = d => (d > 0 ? '+' : d < 0 ? '−' : '±') + fmt(Math.abs(d));

function setTitle(t) { $('#title').textContent = t; document.title = `${t} · Tréning`; }

let toastTimer;
function toast(msg, err = false) {
  const t = $('#toast');
  t.textContent = msg;
  t.className = 'toast' + (err ? ' err' : '');
  t.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => (t.hidden = true), 2800);
}

// ---------- API a offline fronta ----------
class NetError extends Error {}

async function api(method, path, body) {
  let res;
  try {
    res = await fetch(path, {
      method,
      credentials: 'same-origin',
      headers: body ? { 'Content-Type': 'application/json' } : {},
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new NetError('Bez pripojenia');
  }
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.error || `Chyba ${res.status}`);
  return data;
}

const Q = {
  get() { try { return JSON.parse(localStorage.getItem('queue') || '[]'); } catch { return []; } },
  set(q) { localStorage.setItem('queue', JSON.stringify(q)); updateNet(); },
};

let offline = false;
function updateNet() {
  const n = $('#net');
  const q = Q.get().length;
  n.hidden = !offline && !q;
  n.textContent = offline ? (q ? `offline · ${q} čaká` : 'offline') : `${q} čaká na odoslanie`;
}
function setOffline(v) { offline = v; updateNet(); }

function saveCache() { try { localStorage.setItem('state', JSON.stringify(S)); } catch { /* plné úložisko */ } }

async function load() {
  try {
    S = await api('GET', '/api/state');
    saveCache();
    setOffline(false);
  } catch (e) {
    const cached = localStorage.getItem('state');
    if (e instanceof NetError && cached) { S = JSON.parse(cached); setOffline(true); } else throw e;
  }
}

async function refresh() { await load(); render(); }

let flushing = false;
async function flushQueue() {
  if (flushing || !Q.get().length) return;
  flushing = true;
  let sent = 0;
  try {
    for (;;) {
      const q = Q.get();
      if (!q.length) break;
      try {
        await api('POST', '/api/entries', q[0]);
        sent++;
      } catch (e) {
        if (e instanceof NetError) { setOffline(true); return; }
        toast(`Záznam sa nepodarilo uložiť: ${e.message}`, true);
      }
      Q.set(Q.get().slice(1));
    }
    if (sent) { toast(`Odoslané offline záznamy: ${sent}`); await refresh(); }
  } finally {
    flushing = false;
  }
}

async function addEntry(payload) {
  payload.client_id = uid();
  payload.created_at = localIso();
  try {
    const e = await api('POST', '/api/entries', payload);
    S.active.entries.push(e);
    setOffline(false);
  } catch (err) {
    if (!(err instanceof NetError)) { toast(err.message, true); return false; }
    Q.set([...Q.get(), payload]);
    setOffline(true);
    toast('Bez signálu, záznam sa odošle neskôr');
  }
  saveCache();
  render();
  return true;
}

// ---------- texty a návrhy ----------
function setText(e, a) {
  if (a.rep_unit === 's') return (e.weight ? `${fmt(e.weight)} kg · ` : '') + `${fmt(e.reps, 0)} s`;
  return e.weight ? `${fmt(e.weight)} kg × ${fmt(e.reps, 0)}` : `${fmt(e.reps, 0)} opak.`;
}

function cardioText(e) {
  const p = [`${fmt(e.duration_min, 0)} min`];
  if (e.distance_km) p.push(`${fmt(e.distance_km, 2)} km`);
  if (e.rpe) p.push(`náročnosť ${fmt(e.rpe, 0)}`);
  return p.join(' · ');
}

function parseTarget(t) {
  const m = String(t || '').match(/(\d+)\s*[×x]\s*(\d+)(?:\s*[–-]\s*(\d+))?/);
  return m ? { sets: +m[1], min: +m[2], max: +(m[3] || m[2]) } : null;
}

/** Návrh ďalšieho kroku podľa minulého tréningu (dvojitá progresia). */
function suggest(a, prev, target) {
  const tg = parseTarget(target);
  const sets = prev ? prev.entries.filter(e => e.reps != null) : [];
  if (!sets.length) return tg ? { text: '', weight: null, reps: tg.min } : null;
  const topW = Math.max(...sets.map(e => e.weight || 0));
  const top = sets.filter(e => (e.weight || 0) === topW);
  const bestReps = Math.max(...top.map(e => e.reps));
  if (a.rep_unit === 'reps' && topW > 0) {
    if (tg && a.increment > 0 && top.length >= tg.sets && top.every(e => e.reps >= tg.max)) {
      const w = Math.round((topW + a.increment) * 100) / 100;
      const range = tg.min === tg.max ? tg.min : `${tg.min}–${tg.max}`;
      return { text: `Návrh: pridaj váhu → ${fmt(w)} kg × ${range}`, weight: w, reps: tg.min };
    }
    const r = tg ? Math.min(bestReps + 1, tg.max) : bestReps + 1;
    return { text: `Návrh: ${fmt(topW)} kg, skús ${r} opak. v každej sérii`, weight: topW, reps: r };
  }
  const r = bestReps + (a.rep_unit === 's' ? 5 : 1);
  return { text: `Návrh: ${fmt(r, 0)} ${a.rep_unit === 's' ? 's' : 'opak.'}${topW ? ` s ${fmt(topW)} kg` : ''}`, weight: topW || null, reps: r };
}

function md(src) {
  const inline = s => esc(s)
    .replace(/\*\*(.+?)\*\*/g, '<b>$1</b>')
    .replace(/(^|[\s(])_(.+?)_(?=[\s).,]|$)/g, '$1<i>$2</i>')
    .replace(/\[([^\]]+)\]\(((?:https?:|\/|#)[^)\s]*)\)/g, '<a href="$2">$1</a>');
  let out = '';
  let inList = false;
  for (const line of String(src || '').split('\n')) {
    const h = line.match(/^(#{1,3})\s+(.*)/);
    const li = line.match(/^\s*[-*]\s+(.*)/);
    if (!li && inList) { out += '</ul>'; inList = false; }
    if (h) out += `<h${h[1].length}>${inline(h[2])}</h${h[1].length}>`;
    else if (li) { if (!inList) { out += '<ul>'; inList = true; } out += `<li>${inline(li[1])}</li>`; }
    else if (line.trim()) out += `<p>${inline(line)}</p>`;
  }
  return out + (inList ? '</ul>' : '');
}

function chart(pts, { unit = '', color = 'var(--accent)' } = {}) {
  const W = 340, H = 170, pl = 38, pr = 10, pt = 12, pb = 26;
  const ys = pts.map(p => p.y);
  let min = Math.min(...ys), max = Math.max(...ys);
  if (min === max) { min -= 1; max += 1; }
  const pad = (max - min) * 0.12; min -= pad; max += pad;
  const t0 = Date.parse(pts[0].x), t1 = Date.parse(pts[pts.length - 1].x), span = t1 - t0;
  const X = p => (span ? pl + ((Date.parse(p.x) - t0) / span) * (W - pl - pr) : pl + (W - pl - pr) / 2);
  const Y = v => pt + (1 - (v - min) / (max - min)) * (H - pt - pb);
  const grid = [0, 0.5, 1].map(f => {
    const v = max - (max - min) * f, y = pt + f * (H - pt - pb);
    return `<line class="grid" x1="${pl}" x2="${W - pr}" y1="${y}" y2="${y}"/><text class="axis" x="${pl - 6}" y="${y + 4}" text-anchor="end">${fmt(v, Math.abs(v) >= 100 ? 0 : 1)}</text>`;
  }).join('');
  const d = pts.map((p, i) => `${i ? 'L' : 'M'}${X(p).toFixed(1)},${Y(p.y).toFixed(1)}`).join('');
  const dots = pts.length <= 60 ? pts.map(p => `<circle class="dot" cx="${X(p).toFixed(1)}" cy="${Y(p.y).toFixed(1)}" r="3.5" fill="${color}"><title>${dateSk(p.x)}: ${fmt(p.y)} ${unit}</title></circle>`).join('') : '';
  const last = pts[pts.length - 1];
  return `<svg class="chart" viewBox="0 0 ${W} ${H}" role="img" aria-label="Graf vývoja">${grid}
      <path class="line" d="${d}" stroke="${color}"/>${dots}
      <text class="axis" x="${pl}" y="${H - 6}">${dateSk(pts[0].x)}</text>
      <text class="axis" x="${W - pr}" y="${H - 6}" text-anchor="end">${dateSk(last.x)}</text></svg>
    <p class="small" style="margin:2px 0 10px">Posledné: <b>${fmt(last.y)} ${unit}</b>${pts.length > 1 ? ` <span class="muted">(${delta(last.y - pts[0].y)} ${unit} od začiatku)</span>` : ''}</p>`;
}

// ---------- router ----------
function currentRoute() {
  const [tab, arg] = (location.hash.slice(1) || 'dnes').split('/');
  return { tab, arg };
}

function render() {
  const { tab, arg } = currentRoute();
  const keep = {};
  if (ui.lastTab === tab) {
    document.querySelectorAll('#view [data-keep]').forEach(el => { if (!ui.clear.includes(el.id)) keep[el.id] = el.value; });
  }
  ui.clear = [];
  ui.lastTab = tab;
  document.querySelectorAll('.tabs a').forEach(a => a.classList.toggle('on', a.dataset.tab === tab));
  const views = { dnes: viewToday, kalendar: viewCalendar, plan: viewPlan, treningy: viewTrainings, progres: viewProgress, reporty: viewReports };
  const r = (views[tab] || viewToday)(arg);
  for (const [id, v] of Object.entries(keep)) {
    const el = document.getElementById(id);
    if (el && v !== '') el.value = v;
  }
  if (r && r.catch) r.catch(e => toast(e.message, true));
}

function go(hash) {
  if (location.hash === hash) render(); else location.hash = hash;
}

// ---------- Dnes ----------
function trainingCard(t, o = {}) {
  const items = t.items.map(i => {
    const a = actById(i.activity_id);
    return `<li>${a?.icon ? a.icon + ' ' : ''}${esc(a?.name || '?')}${i.target ? ` <span class="muted">· ${esc(i.target)}</span>` : ''}${i.note ? ` <span class="muted small">(${esc(i.note)})</span>` : ''}</li>`;
  }).join('');
  const buttons = (o.start ? `<button class="primary grow" data-action="start" data-id="${t.id}">Začať tréning</button>` : '')
    + (o.edit ? `<button class="${o.start ? '' : 'grow'}" data-action="editTraining" data-id="${t.id}">Upraviť</button>` : '');
  return `<div class="card ${o.hero ? 'hero' : ''} ${t.archived ? 'dim' : ''}">
    <div class="spread"><h3><span class="ico">${tIcon(t)}</span> ${esc(t.name)}</h3>${t.venue ? `<span class="tag">${esc(t.venue)}</span>` : ''}</div>
    ${o.note ? `<p class="small" style="color:var(--accent)">${esc(o.note)}</p>` : ''}
    ${t.description ? `<p class="small muted">${esc(t.description)}</p>` : ''}
    <ul class="small" style="padding-left:18px;margin:8px 0">${items}</ul>
    ${buttons ? `<div class="row">${buttons}</div>` : ''}
  </div>`;
}

function viewToday() {
  if (S.active) return viewSession();
  setTitle('Dnes');
  const day = S.weekday;
  const p = S.plan.find(x => x.day === day);
  const t = p?.training_id ? trById(p.training_id) : null;
  let html = `<p class="muted">${DAYS[day]}, ${dateSk(S.today)}</p>`;
  html += t
    ? trainingCard(t, { hero: true, note: p.note, start: true })
    : `<div class="card hero"><h3>Voľno</h3><p class="muted">${esc(p?.note && p.note !== 'Voľno' ? p.note : 'Dnes nemáš nič naplánované. Regenerácia je tiež tréning.')}</p></div>`;
  const active = S.trainings.filter(x => !x.archived);
  html += `<h2>Iný tréning</h2><div class="card"><div class="row">
      <select id="otherTraining" class="grow">${active.map(x => `<option value="${x.id}">${esc(x.name)}</option>`).join('')}</select>
      <button class="primary" data-action="startOther">Začať</button></div></div>`;
  const tm = S.plan.find(x => x.day === (day + 1) % 7);
  const tt = tm?.training_id ? trById(tm.training_id) : null;
  html += `<p class="muted small" style="margin-left:2px">Zajtra: ${tt ? esc(tt.name) + (tt.venue ? ` · ${esc(tt.venue)}` : '') : 'voľno'}</p>`;
  $('#view').innerHTML = html;
}

function setChip(e, i, a, pending) {
  return `<span class="set ${pending ? 'pending' : ''}"><b>${i + 1}.</b> ${esc(setText(e, a))}<button data-action="${pending ? 'delPending' : 'delEntry'}" data-id="${pending ? e.client_id : e.id}" aria-label="Zmazať sériu">✕</button></span>`;
}

function sessionItem(s, it, pending) {
  const a = actById(it.activity_id);
  if (!a) return '';
  const entries = s.entries.filter(e => e.activity_id === a.id);
  const pend = pending.filter(p => p.activity_id === a.id);
  const prev = s.previous[String(a.id)];
  const target = it.target || a.default_target;
  const id = `a${a.id}`;
  let body;
  if (a.kind === 'strength') {
    const sg = suggest(a, prev, target);
    const all = [...entries, ...pend];
    const last = all[all.length - 1];
    const w = last ? last.weight : sg?.weight;
    const r = last ? last.reps : sg?.reps;
    const chips = [...entries.map((e, i) => setChip(e, i, a, false)), ...pend.map((e, i) => setChip(e, entries.length + i, a, true))].join('');
    body = `
      ${prev ? `<div class="prev">Minule (${dateSk(prev.started_at)}): ${prev.entries.map(e => esc(setText(e, a))).join(', ')}</div>` : ''}
      ${sg?.text ? `<div class="suggest">${esc(sg.text)}</div>` : ''}
      ${chips ? `<div class="sets">${chips}</div>` : ''}
      <div class="log-grid" style="margin-top:8px">
        <div><label for="${id}w">Váha</label><div class="inline-label"><input id="${id}w" data-keep class="num" inputmode="decimal" enterkeyhint="next" value="${w ?? ''}" placeholder="0"><span>kg</span></div></div>
        <div><label for="${id}r">${a.rep_unit === 's' ? 'Čas' : 'Opakovania'}</label><div class="inline-label"><input id="${id}r" data-keep class="num" inputmode="numeric" enterkeyhint="done" value="${r ?? ''}"><span>${a.rep_unit === 's' ? 's' : 'opak.'}</span></div></div>
        <button class="primary" data-action="addSet" data-id="${a.id}">+ Séria</button>
      </div>`;
  } else {
    const chips = [...entries.map(e => [e, false]), ...pend.map(e => [e, true])]
      .map(([e, p]) => `<span class="set ${p ? 'pending' : ''}">${esc(cardioText(e))}<button data-action="${p ? 'delPending' : 'delEntry'}" data-id="${p ? e.client_id : e.id}" aria-label="Zmazať záznam">✕</button></span>`).join('');
    const cardio = a.kind === 'cardio';
    body = `
      ${prev ? `<div class="prev">Minule (${dateSk(prev.started_at)}): ${prev.entries.map(e => esc(cardioText(e))).join(', ')}</div>` : ''}
      ${chips ? `<div class="sets">${chips}</div>` : ''}
      <div class="log-grid ${cardio ? 'three' : ''}" style="margin-top:8px;${cardio ? '' : 'grid-template-columns:1fr auto'}">
        <div><label for="${id}d">Čas</label><div class="inline-label"><input id="${id}d" data-keep class="num" inputmode="numeric"><span>min</span></div></div>
        ${cardio ? `
        <div><label for="${id}k">Vzdialenosť</label><div class="inline-label"><input id="${id}k" data-keep class="num" inputmode="decimal"><span>km</span></div></div>
        <div><label for="${id}e">Náročnosť</label><select id="${id}e" data-keep class="num"><option value="">–</option>${[1, 2, 3, 4, 5, 6, 7, 8, 9, 10].map(n => `<option>${n}</option>`).join('')}</select></div>`
        : `<button class="primary" data-action="addCardio" data-id="${a.id}">Uložiť</button>`}
      </div>
      ${cardio ? `<button class="primary block" style="margin-top:8px" data-action="addCardio" data-id="${a.id}">Uložiť</button>` : ''}`;
  }
  return `<div class="card">
    <div class="spread"><h3>${a.icon ? `<span class="ico">${a.icon}</span> ` : ''}${esc(a.name)}</h3><span class="tag ${a.kind}">${esc(target || KIND[a.kind])}</span></div>
    ${it.note ? `<p class="small muted">${esc(it.note)}</p>` : ''}
    ${body}
  </div>`;
}

function viewSession() {
  const s = S.active;
  setTitle(s.training_name);
  const pending = Q.get().filter(q => q.session_id === s.id);
  const items = [...s.items];
  ui.extraActs.forEach(id => { if (!items.some(i => i.activity_id === id)) items.push({ activity_id: id, target: '', note: '' }); });
  const acts = S.activities.filter(a => !a.archived);
  $('#view').innerHTML = `
    <p class="muted small" style="margin-left:2px">Prebieha od ${s.started_at.slice(11, 16)} · ${DAYS[weekdayOf(s.started_at)]} ${dateSk(s.started_at)}</p>
    ${items.map(it => sessionItem(s, it, pending)).join('')}
    <div class="card"><label for="addAct">Pridať aktivitu mimo plánu</label><div class="row">
      <select id="addAct" class="grow">${acts.map(a => `<option value="${a.id}">${esc(a.name)}</option>`).join('')}</select>
      <button data-action="addAct">Pridať</button></div></div>
    <div class="card"><label for="sessNote">Poznámka k tréningu</label>
      <textarea id="sessNote" data-keep placeholder="Ako to išlo, čo bolí, čo zmeniť…">${esc(s.note)}</textarea>
      <div class="row" style="margin-top:10px"><button class="primary grow" data-action="finish">Ukončiť tréning</button>
      <button class="danger" data-action="cancelSession">Zrušiť</button></div></div>`;
}

// ---------- Kalendár ----------
async function viewCalendar() {
  setTitle('Kalendár');
  if (!ui.calMonth) ui.calMonth = S.today.slice(0, 7);
  if (!ui.calDay) ui.calDay = S.today;
  const [y, m] = ui.calMonth.split('-').map(Number);
  const first = new Date(y, m - 1, 1, 12), last = new Date(y, m, 0, 12);
  const from = new Date(first); from.setDate(1 - ((first.getDay() + 6) % 7));
  const to = new Date(last); to.setDate(last.getDate() + (6 - ((last.getDay() + 6) % 7)));
  const head = `<div class="cal-head">
      <button class="icon" data-action="calMove" data-id="-1" aria-label="Predchádzajúci mesiac">‹</button>
      <h2>${MONTHS[m - 1]} ${y}</h2>
      <div class="row"><button class="ghost small" data-action="calToday">Dnes</button>
      <button class="icon" data-action="calMove" data-id="1" aria-label="Ďalší mesiac">›</button></div></div>`;
  $('#view').innerHTML = head + '<div class="empty">Načítavam…</div>';
  const cal = await api('GET', `/api/calendar?from=${isoDate(from)}&to=${isoDate(to)}`);
  if (currentRoute().tab !== 'kalendar') return;
  ui.cal = cal;

  const counts = { green: 0, orange: 0, red: 0, missed: 0 };
  let cells = '';
  for (const [key, d] of Object.entries(cal.days)) {
    const inMonth = key.slice(0, 7) === ui.calMonth;
    if (inMonth) {
      d.sessions.forEach(x => { if (x.finished) counts[x.status]++; });
      if (d.missed) counts.missed++;
    }
    let icons = d.sessions.map(x => `<span class="ci ${x.finished ? x.status : 'active'}" title="${esc(x.training_name)}: ${x.finished ? STATUS[x.status] : 'prebieha'}">${x.icon}</span>`).join('');
    if (!icons && d.planned) {
      icons = `<span class="ci ${d.missed ? 'missed' : 'planned'}" title="${esc(d.planned.name)}${d.missed ? ' – vynechané' : ''}">${d.planned.icon || '🏋️'}</span>`;
    }
    cells += `<button class="cal-cell ${inMonth ? '' : 'out'} ${key === cal.today ? 'today' : ''} ${key === ui.calDay ? 'sel' : ''}"
        data-action="calDay" data-id="${key}" aria-label="${dateSk(key)}"><span class="cal-num">${+key.slice(8)}</span><span class="cal-icons">${icons}</span></button>`;
  }
  $('#view').innerHTML = head
    + `<div class="cal">${DAYS_SHORT.map(d => `<div class="cal-dow">${d}</div>`).join('')}${cells}</div>`
    + `<div class="legend"><span><i class="dot green"></i>splnené</span><span><i class="dot orange"></i>čiastočne</span>
       <span><i class="dot red"></i>nesplnené</span><span><span class="ci missed" style="width:16px;height:16px;font-size:0"></span>vynechané</span>
       <span><span class="ci planned" style="width:16px;height:16px;font-size:10px">🏋️</span>plánované</span></div>`
    + `<div class="card" style="margin-top:12px"><div class="stat-row">
       <div class="green"><b>${counts.green}</b><span class="small muted">splnené</span></div>
       <div class="orange"><b>${counts.orange}</b><span class="small muted">čiastočne</span></div>
       <div class="red"><b>${counts.red}</b><span class="small muted">nesplnené</span></div>
       <div class="red"><b>${counts.missed}</b><span class="small muted">vynechané</span></div></div></div>`
    + `<div id="calDetail">${calDetail(ui.calDay)}</div>`;
}

function calDetail(key) {
  const d = ui.cal?.days[key];
  if (!d) return '';
  let html = `<h2>${DAYS[weekdayOf(key)]} ${dateSk(key)}</h2>`;
  for (const x of d.sessions) {
    html += `<div class="card"><div class="spread"><h3><span class="ico">${x.icon}</span> ${esc(x.training_name)}</h3>${x.finished ? `<span class="pill ${x.status}">${STATUS[x.status]}</span>` : '<span class="pill active">Prebieha</span>'}</div>
      ${x.items.map(i => `<div class="item-line"><span class="dot ${i.status}" title="${STATUS[i.status]}"></span><span class="ico" style="font-size:16px">${i.icon || ''}</span>
        <div><b>${esc(i.name)}</b>${i.target ? ` <span class="muted small">· ${esc(i.target)}</span>` : ''}<div class="small muted">${esc(i.detail)}</div></div></div>`).join('')}
      ${x.note ? `<p class="small muted" style="margin-top:8px">📝 ${esc(x.note)}</p>` : ''}
      ${x.finished ? '' : '<a class="btn block" style="margin-top:8px" href="#dnes">Pokračovať v zápise</a>'}</div>`;
  }
  if (!d.sessions.length) {
    if (d.planned) {
      const canStart = key === S.today && !S.active;
      html += `<div class="card"><div class="spread"><h3><span class="ico">${d.planned.icon || '🏋️'}</span> ${esc(d.planned.name)}</h3>
          ${d.missed ? '<span class="pill red">Vynechané</span>' : `<span class="tag">${key < S.today ? 'pred začiatkom' : 'plánované'}</span>`}</div>
        <p class="small muted">${esc([d.planned.venue, d.planned.note].filter(Boolean).join(' · '))}</p>
        ${canStart ? `<button class="primary block" data-action="start" data-id="${d.planned.training_id}">Začať tréning</button>` : ''}</div>`;
    } else {
      html += '<div class="card"><p class="muted">Voľno</p></div>';
    }
  }
  return html;
}

// ---------- Plán ----------
function viewPlan() {
  setTitle('Plán týždňa');
  const opts = sel => '<option value="">Voľno</option>' + S.trainings
    .filter(t => !t.archived || t.id === sel)
    .map(t => `<option value="${t.id}" ${t.id === sel ? 'selected' : ''}>${esc(t.name)}${t.venue ? ' · ' + esc(t.venue) : ''}</option>`).join('');
  let html = `<div class="card">${S.plan.map(p => `
      <div class="day ${p.day === S.weekday ? 'today' : ''}"><div class="d">${DAYS_SHORT[p.day]}</div>
        <div class="stack"><select id="pd${p.day}" aria-label="${DAYS[p.day]}">${opts(p.training_id)}</select>
        <input id="pn${p.day}" value="${esc(p.note)}" placeholder="Poznámka" aria-label="Poznámka ${DAYS[p.day]}"></div></div>`).join('')}
      <button class="primary block" style="margin-top:12px" data-action="savePlan">Uložiť plán</button></div>`;
  html += `<div class="spread"><h2>Zásady</h2><button class="ghost" data-action="togglePrinciples">${ui.editPrinciples ? 'Zavrieť' : 'Upraviť'}</button></div>`;
  html += ui.editPrinciples
    ? `<div class="card"><textarea id="principles" style="min-height:380px;font-family:ui-monospace,monospace;font-size:14px">${esc(S.principles)}</textarea>
       <p class="small muted">Markdown: ## nadpis, - odrážka, **tučné**</p>
       <button class="primary block" style="margin-top:6px" data-action="savePrinciples">Uložiť zásady</button></div>`
    : `<div class="card md">${md(S.principles)}</div>`;
  $('#view').innerHTML = html;
}

// ---------- Tréningy a aktivity ----------
function viewTrainings() {
  setTitle('Tréningy');
  const seg = `<div class="segmented">
    <button class="${ui.trainingsTab === 'treningy' ? 'on' : ''}" data-action="segTab" data-id="treningy">Tréningy</button>
    <button class="${ui.trainingsTab === 'cviky' ? 'on' : ''}" data-action="segTab" data-id="cviky">Aktivity a cviky</button></div>`;
  if (ui.editTraining) { $('#view').innerHTML = seg + trainingEditor(); return; }
  if (ui.editActivity) { $('#view').innerHTML = seg + activityEditor(); return; }
  let html = seg;
  if (ui.trainingsTab === 'treningy') {
    html += '<button class="primary block" data-action="newTraining" style="margin-bottom:12px">+ Nový tréning</button>';
    html += S.trainings.filter(t => ui.showArchived || !t.archived)
      .map(t => trainingCard(t, { start: !S.active && !t.archived, edit: true })).join('');
  } else {
    html += '<button class="primary block" data-action="newActivity" style="margin-bottom:12px">+ Nová aktivita</button>';
    for (const k of ['strength', 'cardio', 'fun']) {
      const list = S.activities.filter(a => a.kind === k && (ui.showArchived || !a.archived));
      if (!list.length) continue;
      html += `<h2>${KIND[k]}</h2><div class="card">${list.map(a => `
        <div class="list-item"><span class="ico">${a.icon || '·'}</span><div class="grow"><div><b>${esc(a.name)}</b>${a.archived ? ' <span class="tag">archív</span>' : ''}</div>
          <div class="small muted">${esc([a.default_target, a.description].filter(Boolean).join(' · '))}</div></div>
          <button class="icon" data-action="editActivity" data-id="${a.id}" aria-label="Upraviť ${esc(a.name)}">✎</button></div>`).join('')}</div>`;
    }
  }
  html += `<button class="ghost small" style="margin-top:8px" data-action="toggleArchived">${ui.showArchived ? 'Skryť archivované' : 'Zobraziť archivované'}</button>`;
  $('#view').innerHTML = html;
}

function iconField(id, value) {
  return `<div class="field"><label for="${id}">Ikona</label><input id="${id}" value="${esc(value || '')}" placeholder="emoji" style="max-width:120px;font-size:20px">
    <div class="icon-picks" data-for="${id}">${ICON_PICKS.map(i => `<button type="button" data-action="pickIcon" data-id="${i}" aria-label="Ikona ${i}">${i}</button>`).join('')}</div></div>`;
}

function trainingEditor() {
  const t = ui.editTraining;
  const actOpts = sel => S.activities.filter(a => !a.archived || a.id === sel)
    .map(a => `<option value="${a.id}" ${a.id === sel ? 'selected' : ''}>${esc(a.name)}</option>`).join('');
  return `<div class="card">
    <h3>${t.id ? 'Upraviť tréning' : 'Nový tréning'}</h3>
    <div class="field"><label for="tName">Názov</label><input id="tName" value="${esc(t.name)}" placeholder="napr. Sila C"></div>
    ${iconField('tIcon', t.icon)}
    <div class="field"><label for="tVenue">Miesto</label><input id="tVenue" value="${esc(t.venue)}" placeholder="Fitko, Plaváreň, Lezecká stena…"></div>
    <div class="field"><label for="tDesc">Popis</label><textarea id="tDesc">${esc(t.description)}</textarea></div>
    <label>Aktivity v tréningu (v poradí)</label>
    ${t.items.map((it, i) => `<div class="item-edit">
      <div class="row"><select id="ti${i}a" class="grow" aria-label="Aktivita ${i + 1}">${actOpts(it.activity_id)}</select>
        <button class="icon" data-action="itemMove" data-id="${i}:-1" aria-label="Posunúť vyššie" ${i === 0 ? 'disabled' : ''}>↑</button>
        <button class="icon" data-action="itemMove" data-id="${i}:1" aria-label="Posunúť nižšie" ${i === t.items.length - 1 ? 'disabled' : ''}>↓</button>
        <button class="icon danger" data-action="itemDel" data-id="${i}" aria-label="Odstrániť">✕</button></div>
      <div class="row" style="margin-top:8px"><input id="ti${i}t" placeholder="Cieľ, napr. 3×8–12" value="${esc(it.target)}">
        <input id="ti${i}n" placeholder="Poznámka" value="${esc(it.note)}"></div></div>`).join('')}
    ${t.items.length ? '' : '<p class="muted small">Zatiaľ prázdny. Pridaj cviky, plávanie, lezenie…</p>'}
    <button class="block" data-action="itemAdd">+ Pridať aktivitu</button>
    <div class="row" style="margin-top:14px"><button class="primary grow" data-action="saveTraining">Uložiť</button>
      <button data-action="cancelEdit">Zrušiť</button></div>
    ${t.id ? '<button class="ghost danger block" style="margin-top:8px" data-action="deleteTraining">Zmazať tréning</button>' : ''}
  </div>`;
}

function readTrainingForm() {
  const t = ui.editTraining;
  t.name = $('#tName').value;
  t.venue = $('#tVenue').value;
  t.description = $('#tDesc').value;
  t.icon = $('#tIcon').value.trim();
  t.items.forEach((it, i) => {
    it.activity_id = Number($(`#ti${i}a`).value);
    it.target = $(`#ti${i}t`).value;
    it.note = $(`#ti${i}n`).value;
  });
  return t;
}

function activityEditor() {
  const a = ui.editActivity;
  return `<div class="card">
    <h3>${a.id ? 'Upraviť aktivitu' : 'Nová aktivita'}</h3>
    <div class="field"><label for="aName">Názov</label><input id="aName" value="${esc(a.name)}"></div>
    ${iconField('aIcon', a.icon)}
    <div class="field"><label for="aKind">Druh (určuje, čo sa zapisuje)</label><select id="aKind">${Object.entries(KIND_LONG)
      .map(([k, v]) => `<option value="${k}" ${a.kind === k ? 'selected' : ''}>${v}</option>`).join('')}</select></div>
    <div class="row">
      <div class="field grow"><label for="aUnit">Jednotka</label><select id="aUnit">
        <option value="reps" ${a.rep_unit === 'reps' ? 'selected' : ''}>Opakovania</option>
        <option value="s" ${a.rep_unit === 's' ? 'selected' : ''}>Sekundy</option></select></div>
      <div class="field grow"><label for="aInc">Prírastok váhy</label><div class="inline-label"><input id="aInc" inputmode="decimal" value="${fmt(a.increment, 2)}"><span>kg</span></div></div>
    </div>
    <div class="field"><label for="aTarget">Predvolený cieľ</label><input id="aTarget" value="${esc(a.default_target)}" placeholder="napr. 3×8–12"></div>
    <div class="field"><label for="aDesc">Technika / poznámky</label><textarea id="aDesc">${esc(a.description)}</textarea></div>
    <label class="row small"><input type="checkbox" id="aArch" style="width:auto;min-height:0" ${a.archived ? 'checked' : ''}> Archivovaná (skrytá vo výberoch)</label>
    <div class="row" style="margin-top:14px"><button class="primary grow" data-action="saveActivity">Uložiť</button>
      <button data-action="cancelEdit">Zrušiť</button></div>
    ${a.id ? '<button class="ghost danger block" style="margin-top:8px" data-action="deleteActivity">Zmazať</button>' : ''}
  </div>`;
}

// ---------- Progres ----------
async function viewProgress() {
  setTitle('Progres');
  const acts = S.activities.filter(a => !a.archived);
  if (!acts.some(a => a.id === ui.progresActivity)) ui.progresActivity = (acts.find(a => a.kind === 'strength') || acts[0])?.id;
  $('#view').innerHTML = `
    <h2 style="margin-top:6px">Telo</h2>
    <div class="card">
      <div class="field"><label for="bDate">Dátum</label><input id="bDate" type="date" value="${S.today}"></div>
      <div class="log-grid" style="grid-template-columns:1fr 1fr">
        <div><label for="bW">Váha</label><div class="inline-label"><input id="bW" class="num" inputmode="decimal"><span>kg</span></div></div>
        <div><label for="bWaist">Pás</label><div class="inline-label"><input id="bWaist" class="num" inputmode="decimal"><span>cm</span></div></div>
      </div>
      <button class="primary block" style="margin-top:8px" data-action="addBody">Uložiť meranie</button>
      <div id="bodyCharts"></div>
    </div>
    <h2>Aktivita</h2>
    <div class="card"><select id="pAct" aria-label="Aktivita">${acts.map(a => `<option value="${a.id}" ${a.id === ui.progresActivity ? 'selected' : ''}>${esc(a.name)}</option>`).join('')}</select>
      <div id="actChart"></div></div>
    <h2>História tréningov</h2>
    <div class="card" id="history"><div class="empty">Načítavam…</div></div>`;
  await Promise.all([loadBody(), loadActChart(), loadHistory()]);
}

async function loadBody() {
  const el = $('#bodyCharts');
  if (!el) return;
  try {
    const data = await api('GET', '/api/body');
    if (!data.length) { el.innerHTML = '<p class="muted small" style="margin-top:10px">Meraj raz týždenne ráno nalačno, pás vo výške pupka.</p>'; return; }
    const w = data.filter(d => d.weight != null).map(d => ({ x: d.date, y: d.weight }));
    const p = data.filter(d => d.waist != null).map(d => ({ x: d.date, y: d.waist }));
    el.innerHTML = (w.length ? `<h3 style="margin-top:16px">Váha</h3>${chart(w, { unit: 'kg', color: 'var(--blue)' })}` : '')
      + (p.length ? `<h3 style="margin-top:6px">Obvod pása</h3>${chart(p, { unit: 'cm', color: 'var(--orange)' })}` : '')
      + `<details><summary>Merania (${data.length})</summary>${data.slice().reverse().map(d => `
        <div class="list-item small"><div class="grow">${dateSk(d.date)}</div>
        <div>${[d.weight != null && `${fmt(d.weight)} kg`, d.waist != null && `${fmt(d.waist)} cm`].filter(Boolean).join(' · ')}</div>
        <button class="icon ghost" data-action="delBody" data-id="${d.id}" aria-label="Zmazať meranie">✕</button></div>`).join('')}</details>`;
  } catch (e) {
    el.innerHTML = `<p class="muted small">${esc(e.message)}</p>`;
  }
}

async function loadActChart() {
  const el = $('#actChart');
  if (!el || !ui.progresActivity) return;
  try {
    const { activity: a, points } = await api('GET', `/api/activities/${ui.progresActivity}/history`);
    if (!points.length) { el.innerHTML = '<div class="empty">Zatiaľ bez záznamov.</div>'; return; }
    let html = '';
    const recent = points.slice(-6).reverse();
    if (a.kind === 'strength') {
      const weighted = a.rep_unit === 'reps' && points.some(p => p.best.weight > 0);
      const label = weighted ? 'Odhad maxima na 1 opakovanie z najlepšej série' : a.rep_unit === 's' ? 'Najdlhšia výdrž' : 'Najviac opakovaní v sérii';
      html += `<p class="small muted" style="margin-top:12px">${label}</p>`;
      html += chart(points.map(p => ({ x: p.date, y: p.score })), { unit: weighted ? 'kg' : a.rep_unit === 's' ? 's' : 'opak.', color: 'var(--accent)' });
      html += recent.map(p => `<div class="list-item small"><div class="grow">${dateSk(p.date)}</div><div>${p.sets.map(s => esc(setText(s, a))).join(', ')}</div></div>`).join('');
    } else {
      html += `<p class="small muted" style="margin-top:12px">Čas</p>${chart(points.map(p => ({ x: p.date, y: p.duration_min })), { unit: 'min', color: 'var(--blue)' })}`;
      const dist = points.filter(p => p.distance_km);
      if (dist.length) html += `<p class="small muted">Vzdialenosť</p>${chart(dist.map(p => ({ x: p.date, y: p.distance_km })), { unit: 'km', color: 'var(--orange)' })}`;
      html += recent.map(p => `<div class="list-item small"><div class="grow">${dateSk(p.date)}</div><div>${esc(cardioText(p))}</div></div>`).join('');
    }
    el.innerHTML = html;
  } catch (e) {
    el.innerHTML = `<p class="muted small">${esc(e.message)}</p>`;
  }
}

async function loadHistory() {
  const el = $('#history');
  if (!el) return;
  try {
    const list = await api('GET', '/api/sessions?limit=40');
    el.innerHTML = list.length ? list.map(s => `
      <div class="list-item"><span class="dot ${s.finished_at ? s.status : 'active'}" title="${s.finished_at ? STATUS[s.status] : 'prebieha'}"></span><div class="grow"><b>${esc(s.training_name)}</b>
        <div class="small muted">${DAYS_SHORT[weekdayOf(s.started_at)]} ${dateSk(s.started_at)} · ${s.entry_count} záz.${s.finished_at ? '' : ' · prebieha'}${s.note ? ' · ' + esc(s.note) : ''}</div></div>
        <button class="icon ghost" data-action="delSession" data-id="${s.id}" aria-label="Zmazať tréning">✕</button></div>`).join('')
      : '<div class="empty">Zatiaľ žiadny odcvičený tréning.</div>';
  } catch (e) {
    el.innerHTML = `<p class="muted small">${esc(e.message)}</p>`;
  }
}

// ---------- Reporty ----------
function reportCard(r) {
  ui.reports[r.id] = r.markdown;
  return `<div class="card md">${md(r.markdown)}</div>
    <div class="row" style="margin-bottom:10px">
      <a class="btn grow" href="/api/reports/${r.id}.md" download>Stiahnuť .md</a>
      <button class="grow" data-action="copyReport" data-id="${r.id}">Kopírovať</button>
      <button class="icon ghost" data-action="delReport" data-id="${r.id}" aria-label="Zmazať report">✕</button></div>`;
}

async function viewReports(arg) {
  setTitle('Reporty');
  const c = S.config;
  const channels = [c.ntfy && 'ntfy', c.email && 'e-mail'].filter(Boolean).join(' + ') || 'nenastavené';
  $('#view').innerHTML = `<div class="card">
      <div class="row"><button class="primary grow" data-action="genReport" data-id="last">Minulý týždeň</button>
        <button class="grow" data-action="genReport" data-id="this">Tento týždeň</button></div>
      <p class="small muted" style="margin:10px 0 0">${c.report_auto ? `Automaticky: ${DAYS[c.report_weekday].toLowerCase()} o ${c.report_hour}:00` : 'Automatický report je vypnutý'} · notifikácie: ${channels}</p>
      ${c.ntfy || c.email ? '<button class="ghost small" style="padding:0" data-action="testNotify">Poslať testovaciu notifikáciu</button>' : ''}
    </div><div id="reportBody"><div class="empty">Načítavam…</div></div>`;
  const list = await api('GET', '/api/reports');
  const el = $('#reportBody');
  if (!el) return;
  if (!list.length) { el.innerHTML = '<div class="empty">Zatiaľ žiadny report.</div>'; return; }
  const openId = arg ? Number(arg) : list[0].id;
  const r = await api('GET', `/api/reports/${openId}`).catch(() => null);
  const others = list.filter(x => x.id !== openId);
  el.innerHTML = (r ? reportCard(r) : '')
    + (others.length ? `<h2>Staršie</h2><div class="card">${others.map(x => `
      <a class="list-item" style="color:inherit;text-decoration:none" href="#reporty/${x.id}">
        <div class="grow">Týždeň od ${dateSk(x.week_start)}</div><span class="muted small">${x.auto ? 'auto' : ''}</span></a>`).join('')}</div>` : '');
}

async function copyText(text) {
  try { await navigator.clipboard.writeText(text); return true; } catch { /* nezabezpečený kontext */ }
  const ta = document.createElement('textarea');
  ta.value = text;
  document.body.appendChild(ta);
  ta.select();
  const ok = document.execCommand('copy');
  ta.remove();
  return ok;
}

// ---------- akcie ----------
const actions = {
  async start(id) {
    S.active = await api('POST', '/api/sessions', { training_id: Number(id) });
    ui.extraActs = [];
    saveCache();
    go('#dnes');
  },
  startOther() { return actions.start($('#otherTraining').value); },

  async addSet(id) {
    const w = parseNum($(`#a${id}w`).value), r = parseNum($(`#a${id}r`).value);
    if (r == null || Number.isNaN(r) || r <= 0) return toast('Zadaj počet opakovaní', true);
    if (Number.isNaN(w)) return toast('Neplatná váha', true);
    ui.clear = [`a${id}w`, `a${id}r`];
    await addEntry({ session_id: S.active.id, activity_id: Number(id), weight: w, reps: r });
  },

  async addCardio(id) {
    const d = parseNum($(`#a${id}d`).value);
    const k = $(`#a${id}k`) ? parseNum($(`#a${id}k`).value) : null;
    const e = $(`#a${id}e`) ? parseNum($(`#a${id}e`).value) : null;
    if (d == null || Number.isNaN(d) || d <= 0) return toast('Zadaj čas v minútach', true);
    if (Number.isNaN(k)) return toast('Neplatná vzdialenosť', true);
    ui.clear = [`a${id}d`, `a${id}k`, `a${id}e`];
    await addEntry({ session_id: S.active.id, activity_id: Number(id), duration_min: d, distance_km: k, rpe: e });
  },

  async delEntry(id) {
    await api('DELETE', `/api/entries/${id}`);
    S.active.entries = S.active.entries.filter(e => e.id !== Number(id));
    saveCache();
    render();
  },
  delPending(cid) { Q.set(Q.get().filter(q => q.client_id !== cid)); render(); },

  addAct() {
    const id = Number($('#addAct').value);
    if (!ui.extraActs.includes(id)) ui.extraActs.push(id);
    render();
  },

  async finish() {
    await flushQueue();
    if (Q.get().some(q => q.session_id === S.active.id)) return toast('Bez pripojenia. Najprv sa musia odoslať uložené série.', true);
    await api('POST', `/api/sessions/${S.active.id}/finish`, { note: $('#sessNote').value });
    S.active = null;
    ui.extraActs = [];
    toast('Tréning uložený 💪');
    await refresh();
  },

  async cancelSession() {
    if (!confirm('Zrušiť tréning a zmazať všetky jeho záznamy?')) return;
    await api('DELETE', `/api/sessions/${S.active.id}`);
    Q.set(Q.get().filter(q => q.session_id !== S.active.id));
    S.active = null;
    await refresh();
  },

  async savePlan() {
    const days = S.plan.map(p => ({ day: p.day, training_id: Number($(`#pd${p.day}`).value) || null, note: $(`#pn${p.day}`).value }));
    S.plan = await api('PUT', '/api/plan', { days });
    saveCache();
    toast('Plán uložený');
    render();
  },
  togglePrinciples() { ui.editPrinciples = !ui.editPrinciples; render(); },
  async savePrinciples() {
    const markdown = $('#principles').value;
    await api('PUT', '/api/principles', { markdown });
    S.principles = markdown;
    ui.editPrinciples = false;
    saveCache();
    toast('Zásady uložené');
    render();
  },

  pickIcon(icon, el) {
    const input = document.getElementById(el.closest('[data-for]').dataset.for);
    if (input) input.value = icon;
  },
  calMove(dir) {
    const [y, m] = ui.calMonth.split('-').map(Number);
    const d = new Date(y, m - 1 + Number(dir), 1);
    ui.calMonth = isoDate(d).slice(0, 7);
    render();
  },
  calToday() { ui.calMonth = S.today.slice(0, 7); ui.calDay = S.today; render(); },
  calDay(key) {
    ui.calDay = key;
    document.querySelectorAll('.cal-cell.sel').forEach(c => c.classList.remove('sel'));
    document.querySelector(`.cal-cell[data-id="${key}"]`)?.classList.add('sel');
    $('#calDetail').innerHTML = calDetail(key);
    $('#calDetail').scrollIntoView({ behavior: 'smooth', block: 'start' });
  },

  segTab(tab) { ui.trainingsTab = tab; ui.editTraining = null; ui.editActivity = null; render(); },
  toggleArchived() { ui.showArchived = !ui.showArchived; render(); },
  cancelEdit() { ui.editTraining = null; ui.editActivity = null; render(); },

  newTraining() { ui.editTraining = { name: '', icon: '', venue: '', description: '', items: [] }; render(); },
  editTraining(id) {
    const t = trById(id);
    ui.trainingsTab = 'treningy';
    ui.editActivity = null;
    ui.editTraining = { ...t, items: t.items.map(i => ({ activity_id: i.activity_id, target: i.target, note: i.note })) };
    go('#treningy');
  },
  itemAdd() {
    const t = readTrainingForm();
    const a = S.activities.find(x => !x.archived);
    if (!a) return toast('Najprv vytvor aktivitu', true);
    t.items.push({ activity_id: a.id, target: a.default_target, note: '' });
    render();
  },
  itemMove(arg) {
    const t = readTrainingForm();
    const [i, dir] = arg.split(':').map(Number);
    const j = i + dir;
    if (j < 0 || j >= t.items.length) return;
    [t.items[i], t.items[j]] = [t.items[j], t.items[i]];
    render();
  },
  itemDel(i) { readTrainingForm().items.splice(Number(i), 1); render(); },
  async saveTraining() {
    const t = readTrainingForm();
    if (!t.name.trim()) return toast('Zadaj názov tréningu', true);
    const body = { name: t.name, icon: t.icon, venue: t.venue, description: t.description, archived: t.archived, items: t.items };
    await api(t.id ? 'PUT' : 'POST', t.id ? `/api/trainings/${t.id}` : '/api/trainings', body);
    ui.editTraining = null;
    toast('Tréning uložený');
    await refresh();
  },
  async deleteTraining() {
    if (!confirm('Zmazať tréning?')) return;
    const r = await api('DELETE', `/api/trainings/${ui.editTraining.id}`);
    ui.editTraining = null;
    toast(r.archived ? 'Tréning má históriu, bol archivovaný' : 'Tréning zmazaný');
    await refresh();
  },

  newActivity() {
    ui.editActivity = { name: '', icon: '', kind: 'strength', rep_unit: 'reps', increment: 2.5, default_target: '', description: '', archived: 0 };
    render();
  },
  editActivity(id) { ui.editActivity = { ...actById(id) }; render(); },
  async saveActivity() {
    const a = ui.editActivity;
    const body = {
      name: $('#aName').value, kind: $('#aKind').value, rep_unit: $('#aUnit').value,
      increment: parseNum($('#aInc').value) || 0, default_target: $('#aTarget').value,
      description: $('#aDesc').value, archived: $('#aArch').checked, icon: $('#aIcon').value.trim(),
    };
    if (!body.name.trim()) return toast('Zadaj názov', true);
    await api(a.id ? 'PUT' : 'POST', a.id ? `/api/activities/${a.id}` : '/api/activities', body);
    ui.editActivity = null;
    toast('Aktivita uložená');
    await refresh();
  },
  async deleteActivity() {
    if (!confirm('Zmazať aktivitu?')) return;
    const r = await api('DELETE', `/api/activities/${ui.editActivity.id}`);
    ui.editActivity = null;
    toast(r.archived ? 'Aktivita sa používa, bola archivovaná' : 'Aktivita zmazaná');
    await refresh();
  },

  async addBody() {
    const weight = parseNum($('#bW').value), waist = parseNum($('#bWaist').value);
    if (Number.isNaN(weight) || Number.isNaN(waist)) return toast('Neplatné číslo', true);
    if (weight == null && waist == null) return toast('Zadaj váhu alebo pás', true);
    await api('POST', '/api/body', { date: $('#bDate').value, weight, waist });
    $('#bW').value = '';
    $('#bWaist').value = '';
    toast('Meranie uložené');
    await loadBody();
  },
  async delBody(id) {
    if (!confirm('Zmazať meranie?')) return;
    await api('DELETE', `/api/body/${id}`);
    await loadBody();
  },
  async delSession(id) {
    if (!confirm('Zmazať tréning aj so všetkými zápismi?')) return;
    await api('DELETE', `/api/sessions/${id}`);
    if (S.active?.id === Number(id)) S.active = null;
    await refresh();
  },

  async genReport(which) {
    const body = which === 'this' ? { week_start: S.today } : {};
    const r = await api('POST', '/api/reports', body);
    toast('Report vygenerovaný');
    go(`#reporty/${r.id}`);
  },
  async copyReport(id) {
    const ok = await copyText(ui.reports[id]);
    toast(ok ? 'Skopírované' : 'Kopírovanie zlyhalo', !ok);
  },
  async delReport(id) {
    if (!confirm('Zmazať report?')) return;
    await api('DELETE', `/api/reports/${id}`);
    go('#reporty');
  },
  async testNotify() {
    const r = await api('POST', '/api/notify/test');
    toast(`ntfy: ${r.ntfy ? 'OK' : '—'} · e-mail: ${r.email ? 'OK' : '—'}`);
  },
};

// ---------- udalosti ----------
const view = $('#view');

view.addEventListener('click', async ev => {
  const el = ev.target.closest('[data-action]');
  if (!el || !actions[el.dataset.action]) return;
  ev.preventDefault();
  if (el.disabled) return;
  el.disabled = true;
  try {
    await actions[el.dataset.action](el.dataset.id, el);
  } catch (e) {
    toast(e instanceof NetError ? 'Bez pripojenia' : e.message, true);
  } finally {
    el.disabled = false;
  }
});

view.addEventListener('change', ev => {
  const t = ev.target;
  if (t.id === 'pAct') { ui.progresActivity = Number(t.value); loadActChart(); return; }
  const m = t.id.match(/^ti(\d+)a$/);
  if (m) {
    const target = $(`#ti${m[1]}t`);
    if (target) target.value = actById(t.value)?.default_target || '';
  }
});

view.addEventListener('keydown', ev => {
  if (ev.key !== 'Enter') return;
  const m = ev.target.id?.match(/^a(\d+)([wrdk])$/);
  if (!m) return;
  ev.preventDefault();
  if (m[2] === 'w') { $(`#a${m[1]}r`)?.focus(); return; }
  view.querySelector(`[data-action="${m[2] === 'r' ? 'addSet' : 'addCardio'}"][data-id="${m[1]}"]`)?.click();
});

window.addEventListener('hashchange', render);
window.addEventListener('online', () => { setOffline(false); flushQueue(); });
window.addEventListener('offline', () => setOffline(true));
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState !== 'visible' || ui.editTraining || ui.editActivity || ui.editPrinciples) return;
  flushQueue();
  refresh().catch(() => {});
});
setInterval(flushQueue, 20000);

(async function init() {
  try {
    await load();
  } catch (e) {
    view.innerHTML = `<div class="empty">Nepodarilo sa načítať dáta: ${esc(e.message)}</div>`;
    return;
  }
  render();
  flushQueue();
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('/sw.js').catch(() => {});
})();
