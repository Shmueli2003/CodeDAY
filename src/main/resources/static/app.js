'use strict';

/*
 * The study-rooms web UI: plain JavaScript over the JSON API (docs/API.md).
 * There are no sessions on the server: after login the user's ID number and
 * email are kept in sessionStorage (this tab only) and sent as the
 * X-User-Id / X-User-Email headers on every request.
 *
 * A student searches for a free room and books it, sees and cancels their
 * bookings, joins a waitlist and reads notifications. An administrator adds
 * rooms, opens them for booking and reads notifications.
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
	participantsMin: 'צריך לפחות משתתף אחד',
	participantsWhole: 'מספר המשתתפים צריך להיות מספר שלם, 1 או יותר',
	searchInvalid: 'הפרטים לא תקינים. בדקו את התאריך, השעות ומספר המשתתפים',
	studentsBook: 'רק סטודנטים יכולים לחפש ולשריין חדרים',
	takenMeanwhile: 'מישהו שריין את החדר הזה בינתיים. אפשר לבחור חדר אחר או להצטרף לרשימת ההמתנה',
	tooSmall: 'החדר קטן מדי למספר המשתתפים',
	cancelled: 'השריון בוטל',
	alreadyCancelled: 'השריון הזה כבר בוטל',
	noSuchBooking: 'השריון הזה לא נמצא',
	notYourBooking: 'אפשר לבטל רק שריון שלך',
	timeIsFree: 'הזמן הזה פנוי, אפשר לשריין את החדר במקום להמתין',
	waitlistInvalid: 'הפרטים לא תקינים. בדקו את החדר, התאריך והשעות',
	waitlistNumbers: 'בניין ומספר חדר צריכים להיות מספרים שלמים וחיוביים',
	alreadyWaiting: 'כבר נרשמת לרשימת ההמתנה לזמן הזה',
	studentsOnly: 'רק סטודנטים יכולים להצטרף לרשימת ההמתנה',
	noSuchRoom: 'החדר הזה לא קיים',
	notOpen: 'החדר לא פתוח לשריון בזמן הזה',
	roomExists: 'החדר הזה כבר קיים',
	roomNumbers: 'בניין, מספר חדר וקיבולת צריכים להיות מספרים שלמים וחיוביים',
	windowInvalid: 'הזמנים לא תקינים. בדקו את התאריך והשעות',
	adminsOnly: 'רק מנהלים יכולים לנהל חדרים',
	noRoomsYet: 'עוד אין חדרים. אפשר להוסיף חדר בטופס למעלה.',
	noWindowsYet: 'אין זמינות לחדר הזה עדיין',
	network: 'אין חיבור לשרת. נסו שוב בעוד רגע.',
	unexpected: 'משהו השתבש. נסו שוב בעוד רגע.',
};

/** The tabs each role sees; the first one opens after login. */
const TABS_BY_ROLE = {
	STUDENT: ['tab-search', 'tab-mine', 'tab-waitlist', 'tab-notifications'],
	ADMIN: ['tab-rooms', 'tab-notifications'],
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

/**
 * Moves on at every logout. An answer to a request sent before it belongs to
 * the user who left, so it is dropped (see `handledElsewhere`).
 */
let session = 0;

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
	const sentIn = session;
	let response;
	try {
		response = await fetch('/api' + path, {
			method,
			headers,
			body: body === undefined ? undefined : JSON.stringify(body),
		});
	} catch {
		throw new ApiError(sentIn === session ? 'NETWORK' : 'STALE', 0);
	}
	const data = response.status === 204 ? null : await response.json().catch(() => null);
	if (sentIn !== session) throw new ApiError('STALE', response.status);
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

/** Counts the writes to each message, so a late write never covers a newer one. */
const messageWrites = new WeakMap();

function nextWrite(element) {
	const write = (messageWrites.get(element) ?? 0) + 1;
	messageWrites.set(element, write);
	return write;
}

function showMessage(element, text) {
	const write = nextWrite(element);
	const target = element.querySelector('.alert-text');
	target.textContent = '';
	element.hidden = false;
	// The text goes in a frame later: a screen reader then announces it even when it is the same text again.
	requestAnimationFrame(() => {
		if (messageWrites.get(element) === write) setText(target, text);
	});
}

function hideMessage(element) {
	nextWrite(element);
	element.hidden = true;
	element.querySelector('.alert-text').textContent = '';
}

function hideMessages(...ids) {
	for (const id of ids) hideMessage($(id));
}

function makeButton(label, className) {
	const button = document.createElement('button');
	button.type = 'button';
	button.className = className;
	button.textContent = label;
	return button;
}

function makeElement(tag, className, text) {
	const element = document.createElement(tag);
	if (className) element.className = className;
	if (text !== undefined) setText(element, text);
	return element;
}

/** A list row's text: a title and a muted line under it. */
function rowText(title, meta) {
	const text = makeElement('div', 'row-text');
	text.append(makeElement('p', 'row-title', title), makeElement('p', 'row-meta', meta));
	return text;
}

function rowActions(...children) {
	const actions = makeElement('div', 'row-actions');
	actions.append(...children);
	return actions;
}

/** "2027-01-10" → "10/01/2027" */
function formatDate(isoDate) {
	const [year, month, day] = isoDate.split('-');
	return `${day}/${month}/${year}`;
}

/** A booking, a waitlist entry or a window → "10/01/2027, 10:00–12:00" */
function formatWhen(item) {
	return `${formatDate(item.date)}, ${item.from}–${item.to}`;
}

/** A room, a booking or a window → "72-101" */
function roomName(item) {
	return `${item.building}-${item.number}`;
}

function participantsText(count) {
	return count === 1 ? 'משתתף אחד' : `${count} משתתפים`;
}

function capacityText(capacity) {
	return capacity === 1 ? 'עד משתתף אחד' : `עד ${capacity} משתתפים`;
}

function israelParts(date) {
	return Object.fromEntries(
		new Intl.DateTimeFormat('en-GB', {
			timeZone: 'Asia/Jerusalem',
			day: '2-digit',
			month: '2-digit',
			year: 'numeric',
			hour: '2-digit',
			minute: '2-digit',
			second: '2-digit',
			hourCycle: 'h23',
		})
			.formatToParts(date)
			.map((part) => [part.type, part.value]),
	);
}

/** An instant from the API → "14/12/2026 08:00" in Israel time. */
function formatInstant(instant) {
	const parts = israelParts(new Date(instant));
	return `${parts.day}/${parts.month}/${parts.year} ${parts.hour}:${parts.minute}`;
}

/** Now in Israel: { date: "YYYY-MM-DD", time: "HH:MM:SS" }. */
function nowInIsrael() {
	const parts = israelParts(new Date());
	return { date: `${parts.year}-${parts.month}-${parts.day}`, time: `${parts.hour}:${parts.minute}:${parts.second}` };
}

/**
 * Whether a time from a form ("HH:MM" on that date) has already begun. The
 * server counts seconds too, so 08:00 has begun at 08:00:30.
 */
function hasBegun(date, from) {
	const now = nowInIsrael();
	return date < now.date || (date === now.date && `${from}:00` < now.time);
}

function messageFor(error, specific = {}) {
	if (specific[error.code]) return specific[error.code];
	if (error.code === 'NETWORK') return MESSAGES.network;
	return MESSAGES.unexpected;
}

/**
 * Errors with nothing to show where they happened: an answer that belongs to an
 * earlier login, or a 401, which means the stored user is no longer valid (back to login).
 */
function handledElsewhere(error) {
	if (error.code === 'STALE') return true;
	if (error.code !== 'UNAUTHENTICATED') return false;
	logOut();
	showMessage($('login-error'), MESSAGES.loggedOut);
	return true;
}

/** Disables the button while the work runs, so a double click sends one request. */
async function whileBusy(button, work) {
	button.disabled = true;
	try {
		return await work();
	} finally {
		button.disabled = false;
	}
}

function submitButton(form) {
	return form.querySelector('button[type="submit"]');
}

/* ---------- checks in the forms (the server checks again) ---------- */

function clearMarks(form) {
	for (const element of form.elements) {
		element.removeAttribute('aria-invalid');
		element.removeAttribute('aria-describedby');
	}
}

/** Marks a field as wrong, with the message that says why. */
function mark(field, error) {
	field.setAttribute('aria-invalid', 'true');
	field.setAttribute('aria-describedby', error.id);
}

/** Marks a field as wrong, says why and moves the focus to it. Returns false. */
function reject(form, name, error, message) {
	mark(form[name], error);
	showMessage(error, message);
	form[name].focus();
	return false;
}

/** Every value is filled in; the empty fields are marked. */
function allFilled(form, values, error) {
	const missing = Object.keys(values).filter((name) => !values[name]);
	if (!missing.length) return true;
	for (const name of missing) mark(form[name], error);
	showMessage(error, MESSAGES.missingFields);
	form[missing[0]].focus();
	return false;
}

/**
 * The end is after the start and the date has not passed. Unless the start may
 * already have passed (an availability window today), a start earlier today is wrong too.
 */
function validTimes(form, values, error, { startMayHavePassed = false } = {}) {
	if (values.to <= values.from) return reject(form, 'to', error, MESSAGES.endBeforeStart);
	if (values.date < nowInIsrael().date) return reject(form, 'date', error, MESSAGES.pastDate);
	if (!startMayHavePassed && hasBegun(values.date, values.from)) {
		return reject(form, 'from', error, MESSAGES.startPassed);
	}
	return true;
}

function isPositiveWhole(value) {
	const number = Number(value);
	return Number.isInteger(number) && number >= 1;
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
	await whileBusy(submitButton(form), async () => {
		try {
			const user = await api('/login', { method: 'POST', body: { idNumber, email } });
			state.user = user;
			sessionStorage.setItem(USER_KEY, JSON.stringify(user));
			form.reset();
			render();
			tabs()[0]?.focus();
		} catch (e) {
			showMessage(error, messageFor(e, { UNAUTHENTICATED: MESSAGES.loginMismatch, INVALID: MESSAGES.loginMismatch }));
		}
	});
}

function logOut() {
	session++;
	state.user = null;
	sessionStorage.removeItem(USER_KEY);
	resetApp();
	render();
}

/* ---------- tabs ---------- */

/** What opening a tab loads; the forms need nothing. */
const ON_OPEN = {
	'tab-notifications': () => openNotifications(),
	'tab-mine': () => openMyBookings(),
	'tab-rooms': () => loadRooms(),
};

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
	ON_OPEN[tab.id]?.();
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

/* ---------- stories 1 and 2: search and book ---------- */

let searchRequest = 0;

async function onSearch(event) {
	event.preventDefault();
	const form = event.currentTarget;
	const error = $('search-error');
	clearMarks(form);
	hideMessages('search-error', 'search-success');
	// The rows on screen always belong to the times in the form: a new search starts from none,
	// and the answer to an earlier one is dropped.
	searchRequest++;
	clearResults();

	const values = {
		date: form.date.value,
		from: form.from.value,
		to: form.to.value,
		participants: form.participants.value.trim(),
	};
	if (!allFilled(form, values, error)) return;
	if (!isPositiveWhole(values.participants)) {
		const whole = Number.isInteger(Number(values.participants));
		reject(form, 'participants', error, whole ? MESSAGES.participantsMin : MESSAGES.participantsWhole);
		return;
	}
	if (!validTimes(form, values, error)) return;

	const search = { ...values, participants: Number(values.participants) };
	await whileBusy(submitButton(form), () => runSearch(search));
}

/**
 * Shows the rooms that are free for a search. Each row books with the search it
 * came from. After a failed booking the booking's message stays (`keepMessage`).
 */
async function runSearch(search, { keepMessage = false } = {}) {
	const request = ++searchRequest;
	const { date, from, to, participants } = search;
	const query = new URLSearchParams({ date, from, to, participants: String(participants) });
	try {
		const rooms = await api(`/rooms/available?${query}`);
		if (request !== searchRequest) return;
		$('search-results').replaceChildren(...rooms.map((room) => roomResult(room, search)));
		updateResults();
		if (rooms.length === 0) await showNoFreeRoom(search, request);
	} catch (e) {
		if (request !== searchRequest || handledElsewhere(e)) return;
		clearResults();
		if (!keepMessage) {
			showMessage($('search-error'), messageFor(e, { INVALID: MESSAGES.searchInvalid, FORBIDDEN: MESSAGES.studentsBook }));
		}
	}
}

/**
 * No room is free. The rooms that fit and are open at that time are taken then,
 * and each one can be waited for. With none, waiting would not help.
 */
async function showNoFreeRoom(search, request) {
	let taken = null;
	try {
		const fit = (await api('/rooms')).filter((room) => room.capacity >= search.participants);
		const open = await Promise.all(fit.map(async (room) => {
			const windows = await api(`/rooms/${room.building}/${room.number}/availability`);
			return windows.some((w) => w.date === search.date && w.from <= search.from && w.to >= search.to);
		}));
		taken = fit.filter((room, index) => open[index]);
	} catch (e) {
		if (handledElsewhere(e)) return;
		// Without the rooms the student still learns that nothing is free.
	}
	if (request !== searchRequest) return;
	let text = 'אין חדר פנוי בזמן הזה.';
	if (taken?.length) {
		text += ' החדרים האלה מתאימים אבל תפוסים. אפשר להירשם לרשימת ההמתנה של חדר, ונודיע לכם כאן כשהוא מתפנה.';
	} else if (taken) {
		text += ` אין חדר שמתאים ${forParticipants(search.participants)} ופתוח לשריון בזמן הזה. אפשר לנסות זמן אחר או פחות משתתפים.`;
	}
	$('search-empty-text').textContent = text;
	const list = $('taken-rooms');
	list.replaceChildren(...(taken ?? []).map((room) => takenRoom(room, search)));
	list.hidden = !taken?.length;
	$('search-empty').hidden = false;
}

/** 11 → "ל-11 משתתפים" */
function forParticipants(count) {
	return count === 1 ? 'למשתתף אחד' : `ל-${count} משתתפים`;
}

function takenRoom(room, search) {
	const item = document.createElement('li');
	const wait = makeButton('רשימת המתנה', 'btn btn-secondary');
	wait.setAttribute('aria-label', `רשימת המתנה לחדר ${roomName(room)}`);
	wait.addEventListener('click', () => waitFor(room, search));
	item.append(rowText(`חדר ${roomName(room)}`, `תפוס בזמן הזה · ${capacityText(room.capacity)}`), rowActions(wait));
	return item;
}

/** Opens the waitlist form with the room and the search's date and times already in it. */
function waitFor(room, search) {
	const form = $('waitlist-form');
	clearMarks(form);
	hideMessages('waitlist-error', 'waitlist-success');
	form.building.value = room.building;
	form.number.value = room.number;
	form.date.value = search.date;
	form.from.value = search.from;
	form.to.value = search.to;
	selectTab($('tab-waitlist'));
	submitButton(form).focus();
}

/** The count above the results, and the list itself, follow how many rows are left. */
function updateResults() {
	const list = $('search-results');
	const count = list.children.length;
	// A live region that stays on the page, so its new text is announced; emptied rather than hidden.
	const summary = $('search-summary');
	summary.textContent = count === 0 ? '' : count === 1 ? 'חדר אחד פנוי' : `${count} חדרים פנויים`;
	list.hidden = count === 0;
}

function clearResults() {
	$('search-results').replaceChildren();
	$('search-results').hidden = true;
	$('search-summary').textContent = '';
	$('search-empty').hidden = true;
	$('search-empty-text').textContent = '';
	$('taken-rooms').replaceChildren();
}

function roomResult(room, search) {
	const item = document.createElement('li');
	const book = makeButton('שריון', 'btn btn-primary');
	book.setAttribute('aria-label', `שריון חדר ${roomName(room)}`);
	book.addEventListener('click', () => onBook(room, search, item, book));
	item.append(rowText(`חדר ${roomName(room)}`, capacityText(room.capacity)), rowActions(book));
	return item;
}

async function onBook(room, search, item, button) {
	hideMessages('search-error', 'search-success');
	// The page may have stayed open past the start; the server would turn it down.
	if (hasBegun(search.date, search.from)) {
		clearResults();
		showMessage($('search-error'), MESSAGES.startPassed);
		return;
	}
	const { date, from, to, participants } = search;
	button.disabled = true;
	try {
		const booking = await api('/bookings', {
			method: 'POST',
			body: { building: room.building, number: room.number, date, from, to, participants },
		});
		showMessage($('search-success'), `החדר ${roomName(booking)} שוריין ל-${formatWhen(booking)}`);
		// The room is no longer free at that time. The focus goes to the next room, or to the confirmation.
		const next = item.nextElementSibling ?? item.previousElementSibling;
		item.remove();
		updateResults();
		(next ? next.querySelector('button') : $('search-success')).focus();
	} catch (e) {
		if (handledElsewhere(e)) return;
		showMessage($('search-error'), messageFor(e, {
			OVERLAP: MESSAGES.takenMeanwhile,
			NOT_AVAILABLE: MESSAGES.notOpen,
			CAPACITY: MESSAGES.tooSmall,
			NOT_FOUND: MESSAGES.noSuchRoom,
			INVALID: MESSAGES.searchInvalid,
			FORBIDDEN: MESSAGES.studentsBook,
		}));
		// Something changed since the search: show what is free now.
		await runSearch(search, { keepMessage: true });
	}
}

/* ---------- story 3: my bookings and cancelling ---------- */

let bookingsRequest = 0;

function openMyBookings() {
	hideMessages('mine-error', 'mine-success');
	return loadMyBookings();
}

async function loadMyBookings() {
	const request = ++bookingsRequest;
	const list = $('my-bookings');
	const empty = $('my-bookings-empty');
	try {
		const bookings = await api('/bookings/mine');
		if (request !== bookingsRequest) return;
		list.replaceChildren(...bookings.map(bookingItem));
		list.hidden = bookings.length === 0;
		empty.hidden = bookings.length !== 0;
	} catch (e) {
		if (request !== bookingsRequest || handledElsewhere(e)) return;
		list.hidden = true;
		empty.hidden = true;
		showMessage($('mine-error'), messageFor(e, { FORBIDDEN: MESSAGES.studentsBook }));
	}
}

function bookingItem(booking) {
	const item = document.createElement('li');
	const active = booking.status === 'ACTIVE';
	const badge = makeElement('span', active ? 'badge badge-active' : 'badge badge-cancelled', active ? 'פעיל' : 'בוטל');
	const actions = rowActions(badge);
	if (active) {
		const cancel = makeButton('ביטול השריון', 'btn btn-secondary');
		cancel.setAttribute('aria-label', `ביטול השריון לחדר ${roomName(booking)} ב-${formatWhen(booking)}`);
		cancel.addEventListener('click', () => askToCancel(booking, actions, cancel));
		actions.append(cancel);
	}
	item.append(rowText(`חדר ${roomName(booking)}`, `${formatWhen(booking)} · ${participantsText(booking.participants)}`), actions);
	return item;
}

/** Cancelling cannot be undone, so the row asks first. */
function askToCancel(booking, actions, cancel) {
	hideMessages('mine-error', 'mine-success');
	const before = [...actions.childNodes];
	const question = makeElement('span', 'confirm-text', 'לבטל את השריון?');
	question.id = `confirm-${booking.id}`;
	const yes = makeButton('כן, לבטל', 'btn btn-danger');
	const no = makeButton('לא, להשאיר', 'btn btn-secondary');
	yes.setAttribute('aria-describedby', question.id);
	no.setAttribute('aria-describedby', question.id);
	no.addEventListener('click', () => {
		actions.replaceChildren(...before);
		cancel.focus();
	});
	yes.addEventListener('click', () => cancelBooking(booking, yes, no));
	actions.replaceChildren(question, yes, no);
	no.focus();
}

async function cancelBooking(booking, yes, no) {
	yes.disabled = true;
	no.disabled = true;
	try {
		await api(`/bookings/${encodeURIComponent(booking.id)}`, { method: 'DELETE' });
		showMessage($('mine-success'), MESSAGES.cancelled);
	} catch (e) {
		if (handledElsewhere(e)) return;
		showMessage($('mine-error'), messageFor(e, {
			ALREADY_CANCELLED: MESSAGES.alreadyCancelled,
			NOT_FOUND: MESSAGES.noSuchBooking,
			FORBIDDEN: MESSAGES.notYourBooking,
		}));
	}
	// The list shows the booking's status as the server now has it.
	await loadMyBookings();
	$('mine-heading').focus();
}

/* ---------- story 4: waitlist ---------- */

async function onJoinWaitlist(event) {
	event.preventDefault();
	const form = event.currentTarget;
	const error = $('waitlist-error');
	clearMarks(form);
	hideMessages('waitlist-error', 'waitlist-success');

	const values = {
		building: form.building.value.trim(),
		number: form.number.value.trim(),
		date: form.date.value,
		from: form.from.value,
		to: form.to.value,
	};
	if (!allFilled(form, values, error)) return;
	const wrong = ['building', 'number'].find((name) => !isPositiveWhole(values[name]));
	if (wrong) {
		reject(form, wrong, error, MESSAGES.waitlistNumbers);
		return;
	}
	if (!validTimes(form, values, error)) return;

	await whileBusy(submitButton(form), async () => {
		try {
			const entry = await api('/waitlist', {
				method: 'POST',
				body: { ...values, building: Number(values.building), number: Number(values.number) },
			});
			showMessage($('waitlist-success'), `נוספת לרשימת ההמתנה לחדר ${roomName(entry)} ב-${formatWhen(entry)}`);
		} catch (e) {
			if (handledElsewhere(e)) return;
			let message = messageFor(e, {
				INVALID: MESSAGES.waitlistInvalid,
				DUPLICATE: MESSAGES.alreadyWaiting,
				NOT_FOUND: MESSAGES.noSuchRoom,
				NOT_AVAILABLE: MESSAGES.notOpen,
				FORBIDDEN: MESSAGES.studentsOnly,
			});
			// The server turns a free time down as INVALID: then the student can book instead.
			if (e.code === 'INVALID') {
				try {
					if (await isFreeThen(values)) message = MESSAGES.timeIsFree;
				} catch (lookup) {
					if (handledElsewhere(lookup)) return;
				}
			}
			showMessage(error, message);
		}
	});
}

async function isFreeThen({ building, number, date, from, to }) {
	const free = await api(`/rooms/available?${new URLSearchParams({ date, from, to, participants: '1' })}`);
	return free.some((room) => room.building === Number(building) && room.number === Number(number));
}

/* ---------- story 4: notifications ---------- */

let notificationsRequest = 0;

/** How often the notifications are fetched again while the page is open. */
const NOTIFICATIONS_REFRESH_MS = 30_000;
let notificationsTimer = 0;

/** The notifications the user has had on screen since login; the tab counts the others as new. */
const seenNotifications = new Set();

function openNotifications() {
	hideMessage($('notifications-error'));
	return loadNotifications();
}

/** Fetches the notifications: the list when its tab is open, and the count of new ones on the tab. */
async function loadNotifications() {
	const request = ++notificationsRequest;
	const panel = $('panel-notifications');
	const list = $('notifications');
	const empty = $('notifications-empty');
	try {
		const items = await api('/notifications');
		if (request !== notificationsRequest) return;
		if (!panel.hidden) {
			hideMessage($('notifications-error'));
			list.replaceChildren(...items.map(notificationItem));
			list.hidden = items.length === 0;
			empty.hidden = items.length !== 0;
			for (const item of items) seenNotifications.add(item.id);
		}
		showNewCount(items);
	} catch (e) {
		if (request !== notificationsRequest || handledElsewhere(e)) return;
		// A refresh in the background stays quiet; the open tab says what went wrong.
		if (panel.hidden) return;
		list.hidden = true;
		empty.hidden = true;
		showMessage($('notifications-error'), messageFor(e));
	}
}

function showNewCount(items) {
	const count = items.filter((item) => !item.read && !seenNotifications.has(item.id)).length;
	const badge = $('notifications-badge');
	badge.replaceChildren();
	badge.hidden = count === 0;
	if (count === 0) return;
	const number = makeElement('span', '', String(count));
	number.setAttribute('aria-hidden', 'true');
	badge.append(number, makeElement('span', 'visually-hidden', count === 1 ? ', חדשה אחת' : `, ${count} חדשות`));
}

function startNotificationsRefresh() {
	clearInterval(notificationsTimer);
	notificationsTimer = setInterval(loadNotifications, NOTIFICATIONS_REFRESH_MS);
	// The tab already shows how many are new, whichever tab opens first.
	if ($('panel-notifications').hidden) loadNotifications();
}

function notificationItem(notification) {
	const item = document.createElement('li');
	const dot = makeElement('span', notification.read ? 'dot read' : 'dot');
	dot.setAttribute('aria-hidden', 'true');
	const body = makeElement('div', 'body');
	const time = document.createElement('time');
	time.dateTime = notification.createdAt;
	time.textContent = formatInstant(notification.createdAt);
	// The dot is only seen; a screen reader hears "חדש" instead.
	if (!notification.read) body.append(makeElement('span', 'visually-hidden', 'חדש. '));
	body.append(makeElement('p', '', notification.message), time);
	item.append(dot, body);
	return item;
}

/* ---------- stories 5 and 6: rooms and their availability (administrator) ---------- */

let roomsRequest = 0;
let windowsRequest = 0;

/** Fills the room picker and shows the chosen room's windows; `choose` picks a room by name. */
async function loadRooms(choose) {
	const request = ++roomsRequest;
	const picker = $('window-room');
	try {
		const rooms = await api('/rooms');
		if (request !== roomsRequest) return;
		const wanted = choose ?? picker.value;
		picker.replaceChildren(...rooms.map((room) =>
			new Option(`${roomName(room)} (${capacityText(room.capacity)})`, roomName(room))));
		if (rooms.some((room) => roomName(room) === wanted)) picker.value = wanted;
		picker.disabled = rooms.length === 0;
		submitButton($('window-form')).disabled = rooms.length === 0;
		await loadWindows();
	} catch (e) {
		if (request !== roomsRequest || handledElsewhere(e)) return;
		showMessage($('window-error'), messageFor(e, { FORBIDDEN: MESSAGES.adminsOnly }));
	}
}

async function loadWindows() {
	const request = ++windowsRequest;
	const list = $('windows');
	const empty = $('windows-empty');
	const chosen = $('window-room').value;
	if (!chosen) {
		list.replaceChildren();
		list.hidden = true;
		empty.textContent = MESSAGES.noRoomsYet;
		empty.hidden = false;
		return;
	}
	const [building, number] = chosen.split('-');
	try {
		const windows = await api(`/rooms/${building}/${number}/availability`);
		if (request !== windowsRequest) return;
		// One span per row: the row is a flex box, and the date and the time range must stay one text.
		list.replaceChildren(...windows.map((window_) => {
			const item = document.createElement('li');
			item.append(makeElement('span', '', formatWhen(window_)));
			return item;
		}));
		list.hidden = windows.length === 0;
		empty.textContent = MESSAGES.noWindowsYet;
		empty.hidden = windows.length !== 0;
	} catch (e) {
		if (request !== windowsRequest || handledElsewhere(e)) return;
		list.hidden = true;
		empty.hidden = true;
		showMessage($('window-error'), messageFor(e, { NOT_FOUND: MESSAGES.noSuchRoom }));
	}
}

async function onAddRoom(event) {
	event.preventDefault();
	const form = event.currentTarget;
	const error = $('room-error');
	clearMarks(form);
	hideMessages('room-error', 'room-success', 'window-error', 'window-success');

	const values = {
		building: form.building.value.trim(),
		number: form.number.value.trim(),
		capacity: form.capacity.value.trim(),
	};
	if (!allFilled(form, values, error)) return;
	const wrong = Object.keys(values).find((name) => !isPositiveWhole(values[name]));
	if (wrong) {
		reject(form, wrong, error, MESSAGES.roomNumbers);
		return;
	}

	await whileBusy(submitButton(form), async () => {
		try {
			const room = await api('/admin/rooms', {
				method: 'POST',
				body: { building: Number(values.building), number: Number(values.number), capacity: Number(values.capacity) },
			});
			showMessage($('room-success'), `החדר ${roomName(room)} נוסף, ${capacityText(room.capacity)}`);
			form.reset();
			// The new room is the one to open for booking next.
			await loadRooms(roomName(room));
		} catch (e) {
			if (handledElsewhere(e)) return;
			showMessage(error, messageFor(e, {
				DUPLICATE: MESSAGES.roomExists,
				INVALID: MESSAGES.roomNumbers,
				FORBIDDEN: MESSAGES.adminsOnly,
			}));
		}
	});
}

async function onAddWindow(event) {
	event.preventDefault();
	const form = event.currentTarget;
	const error = $('window-error');
	clearMarks(form);
	hideMessages('room-error', 'room-success', 'window-error', 'window-success');

	const values = { room: form.room.value, date: form.date.value, from: form.from.value, to: form.to.value };
	// Today can be opened even after its start has passed (docs/API.md, story 6).
	if (!allFilled(form, values, error) || !validTimes(form, values, error, { startMayHavePassed: true })) return;

	const [building, number] = values.room.split('-');
	await whileBusy(submitButton(form), async () => {
		try {
			// The answer is the stored window, after merging with the windows it overlaps or touches.
			const window_ = await api(`/admin/rooms/${building}/${number}/availability`, {
				method: 'POST',
				body: { date: values.date, from: values.from, to: values.to },
			});
			showMessage($('window-success'), `החדר ${roomName(window_)} פתוח לשריון ב-${formatWhen(window_)}`);
			await loadWindows();
		} catch (e) {
			if (handledElsewhere(e)) return;
			showMessage(error, messageFor(e, {
				NOT_FOUND: MESSAGES.noSuchRoom,
				INVALID: MESSAGES.windowInvalid,
				FORBIDDEN: MESSAGES.adminsOnly,
			}));
		}
	});
}

function onPickRoom() {
	hideMessages('window-error', 'window-success');
	loadWindows();
}

/* ---------- screens ---------- */

function resetApp() {
	clearInterval(notificationsTimer);
	seenNotifications.clear();
	$('notifications-badge').replaceChildren();
	$('notifications-badge').hidden = true;
	searchRequest++;
	$('greeting').textContent = '';
	for (const form of document.querySelectorAll('#app-screen form')) {
		form.reset();
		clearMarks(form);
	}
	clearResults();
	for (const id of ['notifications', 'my-bookings', 'windows', 'window-room']) $(id).replaceChildren();
	for (const id of ['notifications', 'notifications-empty', 'my-bookings', 'my-bookings-empty', 'windows', 'windows-empty']) {
		$(id).hidden = true;
	}
	for (const alert of document.querySelectorAll('#app-screen .alert')) hideMessage(alert);
	submitButton($('window-form')).disabled = true;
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
	const visible = TABS_BY_ROLE[user.role] ?? ['tab-notifications'];
	for (const tab of document.querySelectorAll('[role="tab"]')) tab.hidden = !visible.includes(tab.id);
	const today = nowInIsrael().date;
	for (const id of ['search-date', 'wl-date', 'window-date']) $(id).min = today;
	selectTab($(visible[0]));
	startNotificationsRefresh();
}

document.addEventListener('DOMContentLoaded', () => {
	$('login-form').addEventListener('submit', onLogin);
	$('logout').addEventListener('click', logOut);
	$('search-form').addEventListener('submit', onSearch);
	$('waitlist-form').addEventListener('submit', onJoinWaitlist);
	$('room-form').addEventListener('submit', onAddRoom);
	$('window-form').addEventListener('submit', onAddWindow);
	$('window-room').addEventListener('change', onPickRoom);
	for (const tab of document.querySelectorAll('[role="tab"]')) {
		tab.addEventListener('click', () => selectTab(tab));
		tab.addEventListener('keydown', onTabKey);
	}
	// Back to the page after a while: a waitlist notification may have come meanwhile.
	document.addEventListener('visibilitychange', () => {
		if (document.visibilityState === 'visible' && state.user) loadNotifications();
	});
	render();
});
