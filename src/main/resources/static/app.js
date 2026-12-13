'use strict';

/*
 * The study-rooms web UI: plain JavaScript over the JSON API (docs/API.md).
 * There are no sessions on the server: after login the user's ID number and
 * email are kept in sessionStorage (this tab only) and sent as the
 * X-User-Id / X-User-Email headers on every request.
 */

const USER_KEY = 'codeday.user';

const MESSAGES = {
	loginMismatch: 'תעודת הזהות והאימייל לא תואמים למשתמש רשום',
	loginMissing: 'צריך למלא תעודת זהות ואימייל',
	loggedOut: 'צריך להתחבר שוב',
	missingFields: 'צריך למלא את כל השדות',
	endBeforeStart: 'שעת הסיום צריכה להיות אחרי שעת ההתחלה',
	pastDate: 'התאריך כבר עבר',
	startPassed: 'שעת ההתחלה כבר עברה',
	timeIsFree: 'הזמן הזה פנוי, אפשר לשריין את החדר במקום להמתין',
	alreadyWaiting: 'כבר נרשמת לרשימת ההמתנה לזמן הזה',
	noSuchRoom: 'החדר הזה לא קיים',
	notOpen: 'החדר לא פתוח לשריון בזמן הזה',
	studentsOnly: 'רק סטודנטים יכולים להצטרף לרשימת ההמתנה',
	network: 'אין חיבור לשרת. נסו שוב בעוד רגע.',
	unexpected: 'משהו השתבש. נסו שוב בעוד רגע.',
};

class ApiError extends Error {
	constructor(code, status) {
		super(code);
		this.code = code;
		this.status = status;
	}
}

const $ = (id) => document.getElementById(id);

const state = {
	user: readStoredUser(),
};

function readStoredUser() {
	try {
		const user = JSON.parse(sessionStorage.getItem(USER_KEY));
		return user && user.idNumber && user.email ? user : null;
	} catch {
		return null;
	}
}

async function api(path, { method = 'GET', body } = {}) {
	const headers = { Accept: 'application/json' };
	if (body !== undefined) headers['Content-Type'] = 'application/json';
	if (state.user) {
		headers['X-User-Id'] = state.user.idNumber;
		headers['X-User-Email'] = state.user.email;
	}
	let response;
	try {
		response = await fetch('/api' + path, {
			method,
			headers,
			body: body === undefined ? undefined : JSON.stringify(body),
		});
	} catch {
		throw new ApiError('NETWORK', 0);
	}
	const data = response.status === 204 ? null : await response.json().catch(() => null);
	if (!response.ok) {
		throw new ApiError((data && data.error) || 'UNKNOWN', response.status);
	}
	return data;
}

/* ---------- small view helpers ---------- */

// A time range such as 10:00–12:00. In right-to-left text the dash between two
// numbers takes the Hebrew direction, so the range would show as 12:00–10:00.
const TIME_RANGE = /\d{1,2}:\d{2}\s*[–-]\s*\d{1,2}:\d{2}/g;

/** Puts text into an element, with each time range in a left-to-right isolate. */
function setText(element, text) {
	const nodes = [];
	let last = 0;
	for (const match of text.matchAll(TIME_RANGE)) {
		if (match.index > last) nodes.push(document.createTextNode(text.slice(last, match.index)));
		const range = document.createElement('bdi');
		range.dir = 'ltr';
		range.textContent = match[0];
		nodes.push(range);
		last = match.index + match[0].length;
	}
	if (last < text.length) nodes.push(document.createTextNode(text.slice(last)));
	element.replaceChildren(...nodes);
}

function showMessage(element, text) {
	setText(element.querySelector('.alert-text'), text);
	element.hidden = false;
}

function hideMessage(element) {
	element.hidden = true;
	element.querySelector('.alert-text').textContent = '';
}

/** "2027-01-10" → "10/01/2027" */
function formatDate(isoDate) {
	const [year, month, day] = isoDate.split('-');
	return `${day}/${month}/${year}`;
}

/** An instant from the API → "14/12/2026 08:00" in Israel time. */
function formatInstant(instant) {
	const parts = Object.fromEntries(
		new Intl.DateTimeFormat('en-GB', {
			timeZone: 'Asia/Jerusalem',
			day: '2-digit',
			month: '2-digit',
			year: 'numeric',
			hour: '2-digit',
			minute: '2-digit',
			hourCycle: 'h23',
		})
			.formatToParts(new Date(instant))
			.map((part) => [part.type, part.value]),
	);
	return `${parts.day}/${parts.month}/${parts.year} ${parts.hour}:${parts.minute}`;
}

/** Now in Israel: { date: "YYYY-MM-DD", time: "HH:MM" }, the formats of the date and time inputs. */
function nowInIsrael() {
	const parts = Object.fromEntries(
		new Intl.DateTimeFormat('en-GB', {
			timeZone: 'Asia/Jerusalem',
			day: '2-digit',
			month: '2-digit',
			year: 'numeric',
			hour: '2-digit',
			minute: '2-digit',
			hourCycle: 'h23',
		})
			.formatToParts(new Date())
			.map((part) => [part.type, part.value]),
	);
	return { date: `${parts.year}-${parts.month}-${parts.day}`, time: `${parts.hour}:${parts.minute}` };
}

function messageFor(error, specific = {}) {
	if (specific[error.code]) return specific[error.code];
	if (error.code === 'NETWORK') return MESSAGES.network;
	return MESSAGES.unexpected;
}

/** A 401 in the app means the stored user is no longer valid: back to login. */
function handleLoggedOut(error) {
	if (error.code !== 'UNAUTHENTICATED') return false;
	logOut();
	showMessage($('login-error'), MESSAGES.loggedOut);
	return true;
}

/* ---------- login ---------- */

async function onLogin(event) {
	event.preventDefault();
	const form = event.currentTarget;
	const error = $('login-error');
	const idNumber = form.idNumber.value.trim();
	const email = form.email.value.trim();
	hideMessage(error);
	if (!idNumber || !email) {
		showMessage(error, MESSAGES.loginMissing);
		return;
	}
	const button = form.querySelector('button[type="submit"]');
	button.disabled = true;
	try {
		const user = await api('/login', { method: 'POST', body: { idNumber, email } });
		state.user = user;
		sessionStorage.setItem(USER_KEY, JSON.stringify(user));
		form.reset();
		render();
	} catch (e) {
		showMessage(error, messageFor(e, { UNAUTHENTICATED: MESSAGES.loginMismatch, INVALID: MESSAGES.loginMismatch }));
	} finally {
		button.disabled = false;
	}
}

function logOut() {
	state.user = null;
	sessionStorage.removeItem(USER_KEY);
	resetApp();
	render();
}

/* ---------- tabs ---------- */

function tabs() {
	return [...document.querySelectorAll('[role="tab"]')].filter((tab) => !tab.hidden);
}

function selectTab(tab, { focus = false } = {}) {
	for (const other of document.querySelectorAll('[role="tab"]')) {
		const selected = other === tab;
		other.setAttribute('aria-selected', String(selected));
		other.tabIndex = selected ? 0 : -1;
		$(other.getAttribute('aria-controls')).hidden = !selected;
	}
	if (focus) tab.focus();
	if (tab.id === 'tab-notifications') loadNotifications();
}

function onTabKey(event) {
	const list = tabs();
	const index = list.indexOf(event.target);
	if (index < 0) return;
	// Right to left: ArrowLeft moves to the next tab, ArrowRight to the previous one.
	const moves = { ArrowLeft: 1, ArrowRight: -1, Home: -index, End: list.length - 1 - index };
	if (!(event.key in moves)) return;
	event.preventDefault();
	const next = list[(index + moves[event.key] + list.length) % list.length];
	selectTab(next, { focus: true });
}

/* ---------- notifications ---------- */

let notificationsRequest = 0;

async function loadNotifications() {
	const request = ++notificationsRequest;
	const list = $('notifications');
	const empty = $('notifications-empty');
	const error = $('notifications-error');
	hideMessage(error);
	try {
		const items = await api('/notifications');
		if (request !== notificationsRequest) return;
		list.replaceChildren(...items.map(notificationItem));
		list.hidden = items.length === 0;
		empty.hidden = items.length !== 0;
	} catch (e) {
		if (request !== notificationsRequest || handleLoggedOut(e)) return;
		list.hidden = true;
		empty.hidden = true;
		showMessage(error, messageFor(e));
	}
}

function notificationItem(notification) {
	const item = document.createElement('li');
	const dot = document.createElement('span');
	dot.className = notification.read ? 'dot read' : 'dot';
	dot.setAttribute('aria-hidden', 'true');
	const body = document.createElement('div');
	body.className = 'body';
	const message = document.createElement('p');
	setText(message, notification.message);
	const time = document.createElement('time');
	time.dateTime = notification.createdAt;
	time.textContent = formatInstant(notification.createdAt);
	body.append(message, time);
	item.append(dot, body);
	return item;
}

/* ---------- waitlist ---------- */

async function onJoinWaitlist(event) {
	event.preventDefault();
	const form = event.currentTarget;
	const error = $('waitlist-error');
	const success = $('waitlist-success');
	hideMessage(error);
	hideMessage(success);
	for (const input of form.querySelectorAll('input')) input.removeAttribute('aria-invalid');

	const values = {
		building: form.building.value.trim(),
		number: form.number.value.trim(),
		date: form.date.value,
		from: form.from.value,
		to: form.to.value,
	};
	const missing = Object.keys(values).filter((name) => !values[name]);
	if (missing.length) {
		for (const name of missing) form[name].setAttribute('aria-invalid', 'true');
		showMessage(error, MESSAGES.missingFields);
		form[missing[0]].focus();
		return;
	}
	if (values.to <= values.from) {
		form.to.setAttribute('aria-invalid', 'true');
		showMessage(error, MESSAGES.endBeforeStart);
		return;
	}
	const now = nowInIsrael();
	if (values.date < now.date) {
		form.date.setAttribute('aria-invalid', 'true');
		showMessage(error, MESSAGES.pastDate);
		return;
	}
	if (values.date === now.date && values.from < now.time) {
		form.from.setAttribute('aria-invalid', 'true');
		showMessage(error, MESSAGES.startPassed);
		return;
	}

	const button = form.querySelector('button[type="submit"]');
	button.disabled = true;
	try {
		const entry = await api('/waitlist', {
			method: 'POST',
			body: { ...values, building: Number(values.building), number: Number(values.number) },
		});
		showMessage(success,
			`נוספת לרשימת ההמתנה לחדר ${entry.building}-${entry.number} ב-${formatDate(entry.date)}, ${entry.from}–${entry.to}`);
	} catch (e) {
		if (handleLoggedOut(e)) return;
		// The form already checked every other INVALID case, so here it means the time is free.
		showMessage(error, messageFor(e, {
			INVALID: MESSAGES.timeIsFree,
			DUPLICATE: MESSAGES.alreadyWaiting,
			NOT_FOUND: MESSAGES.noSuchRoom,
			NOT_AVAILABLE: MESSAGES.notOpen,
			FORBIDDEN: MESSAGES.studentsOnly,
		}));
	} finally {
		button.disabled = false;
	}
}

/* ---------- screens ---------- */

function resetApp() {
	$('greeting').textContent = '';
	$('notifications').replaceChildren();
	$('notifications').hidden = true;
	$('notifications-empty').hidden = true;
	$('waitlist-form').reset();
	for (const id of ['notifications-error', 'waitlist-error', 'waitlist-success']) hideMessage($(id));
}

function render() {
	const user = state.user;
	$('login-screen').hidden = Boolean(user);
	$('app-screen').hidden = !user;
	if (!user) {
		$('login-id').focus();
		return;
	}
	hideMessage($('login-error'));
	$('greeting').textContent = `שלום, ${user.firstName} ${user.lastName}`;
	const isStudent = user.role === 'STUDENT';
	$('tab-waitlist').hidden = !isStudent;
	$('wl-date').min = nowInIsrael().date;
	selectTab($('tab-notifications'));
}

document.addEventListener('DOMContentLoaded', () => {
	$('login-form').addEventListener('submit', onLogin);
	$('logout').addEventListener('click', logOut);
	$('waitlist-form').addEventListener('submit', onJoinWaitlist);
	for (const tab of document.querySelectorAll('[role="tab"]')) {
		tab.addEventListener('click', () => selectTab(tab));
		tab.addEventListener('keydown', onTabKey);
	}
	render();
});
