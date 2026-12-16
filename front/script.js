const monthHeading = document.querySelector("#month");
const monthTotal = document.querySelector("#month-total");
const days = document.querySelector("#days");
const selectedDateLabel = document.querySelector("#selected-date");
const descriptionForm = document.querySelector("#description-form");
const descriptionInput = document.querySelector("#description");
const saveButton = document.querySelector("#save-description");
const descriptionStatus = document.querySelector("#description-status");
const studyJournal = document.querySelector("#study-journal");
const journalTotal = document.querySelector("#journal-total");
const journalSessions = document.querySelector("#journal-sessions");
const journalStatus = document.querySelector("#journal-status");
const pendingSaves = new Map();
const focusForm = document.querySelector("#focus-form");
const focusDuration = document.querySelector("#focus-duration");
const startFocusButton = document.querySelector("#start-focus");
const stopFocusButton = document.querySelector("#stop-focus");
const focusCountdown = document.querySelector("#focus-countdown");
const focusStatus = document.querySelector("#focus-status");
const dayFormat = new Intl.DateTimeFormat("en-GB", {
    timeZone: "UTC", dateStyle: "full"
});
const serverTimeZone = document.querySelector('meta[name="server-time-zone"]').content;
// Java sends fixed zones as offsets, which we can apply before reading the UTC date.
const fixedOffset = /^([+-])(\d{2}):(\d{2})(?::(\d{2}))?$/.exec(serverTimeZone);
const offsetMilliseconds = fixedOffset
    ? (fixedOffset[1] === "-" ? -1 : 1)
        * (Number(fixedOffset[2]) * 3600 + Number(fixedOffset[3]) * 60 + Number(fixedOffset[4] ?? 0)) * 1000
    : 0;
const displayTimeZone = fixedOffset || serverTimeZone === "Z" ? "UTC" : serverTimeZone;
const serverDateFormat = new Intl.DateTimeFormat("en-GB", {
    timeZone: displayTimeZone,
    year: "numeric", month: "numeric", day: "numeric"
});
const sessionStartFormat = new Intl.DateTimeFormat("en-GB", {
    timeZone: displayTimeZone, day: "numeric", month: "short", hour: "2-digit", minute: "2-digit"
});

function localToday(now = Date.now()) {
    const parts = serverDateFormat.formatToParts(now + offsetMilliseconds);
    const year = Number(parts.find(part => part.type === "year").value);
    const month = Number(parts.find(part => part.type === "month").value);
    const day = Number(parts.find(part => part.type === "day").value);
    // Represent the server's local date as UTC midnight for calendar arithmetic.
    return new Date(Date.UTC(year, month - 1, day));
}

let selectedDate;
let visibleMonth;
let totalsRequest = 0;
let activeFocusSession;
let focusTimeout;

function selectDate(date) {
    selectedDate = new Date(date);
    selectedDateLabel.textContent = "Selected date: " + dayFormat.format(date);
    descriptionForm.hidden = false;
    descriptionInput.value = "";
    setEditorDisabled(true);
    descriptionStatus.textContent = "Loading description…";
    loadStudyDay(selectedDate);
    loadStudyJournal(selectedDate);
}

function setEditorDisabled(disabled) {
    descriptionInput.disabled = disabled;
    saveButton.disabled = disabled;
}

async function loadStudyDay(date) {
    const dateKey = date.toISOString().split("T")[0];
    try {
        const pendingSave = pendingSaves.get(dateKey);
        if (pendingSave) await pendingSave.catch(() => {});
        const response = await fetch("/api/studyday?date=" + dateKey);
        if (!response.ok) throw new Error("HTTP " + response.status);
        const { description } = await response.json();
        if (date === selectedDate) {
            descriptionInput.value = description ?? "";
            descriptionStatus.textContent = "";
            setEditorDisabled(false);
        }
    } catch {
        if (date === selectedDate) {
            descriptionStatus.textContent = "Could not load the description. Select the date to try again.";
        }
    }
}

async function loadStudyJournal(date) {
    studyJournal.hidden = false;
    journalTotal.textContent = "";
    journalSessions.replaceChildren();
    journalSessions.hidden = true;
    journalStatus.textContent = "Loading study journal…";

    const dateKey = date.toISOString().split("T")[0];
    try {
        const response = await fetch("/api/journal/day?date=" + dateKey);
        if (!response.ok) throw new Error("HTTP " + response.status);
        const { totalSeconds, sessions } = await response.json();
        if (date !== selectedDate) return;

        journalTotal.textContent = "Total study time: " + formatStudyTime(totalSeconds);
        for (const session of sessions) {
            const item = document.createElement("li");
            const started = sessionStartFormat.format(session.startedAt * 1000 + offsetMilliseconds);
            item.textContent = "Started " + started + " · " + formatStudyTime(session.secondsOnDate) + " on this date";
            addNoteEditor(item, session);
            journalSessions.append(item);
        }
        journalSessions.hidden = sessions.length === 0;
        journalStatus.textContent = sessions.length === 0 ? "No completed sessions for this date." : "";
    } catch {
        if (date === selectedDate) {
            journalStatus.textContent = "Could not load the study journal. Select the date to try again.";
        }
    }
}

function addNoteEditor(item, session) {
    let savedNote = session.note ?? "";
    const note = document.createElement("p");
    note.style.whiteSpace = "pre-wrap";
    note.style.overflowWrap = "anywhere";
    const editButton = document.createElement("button");
    editButton.type = "button";
    const form = document.createElement("form");
    form.hidden = true;
    const label = document.createElement("label");
    label.textContent = "Session note";
    const input = document.createElement("textarea");
    input.rows = 4;
    input.cols = 20;
    label.append(document.createElement("br"), input);

    const actions = document.createElement("p");
    const saveButton = document.createElement("button");
    saveButton.type = "submit";
    saveButton.textContent = "Save note";
    const cancelButton = document.createElement("button");
    cancelButton.type = "button";
    cancelButton.textContent = "Cancel";
    actions.append(saveButton, " ", cancelButton);

    const status = document.createElement("p");
    status.setAttribute("role", "status");
    form.append(label, actions);
    item.append(note, editButton, form, status);

    function showSavedNote() {
        note.textContent = savedNote;
        note.hidden = savedNote === "";
        editButton.textContent = savedNote === "" ? "Add note" : "Edit note";
    }

    function closeEditor(message) {
        form.hidden = true;
        editButton.hidden = false;
        status.textContent = message;
        editButton.focus();
    }

    editButton.addEventListener("click", () => {
        input.value = savedNote;
        status.textContent = "";
        form.hidden = false;
        editButton.hidden = true;
        input.focus();
    });
    cancelButton.addEventListener("click", () => closeEditor(""));
    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (saveButton.disabled) return;

        const draft = input.value;
        if (Array.from(draft).length > 499) {
            status.textContent = "Use 499 characters or fewer.";
            input.focus();
            return;
        }

        input.disabled = saveButton.disabled = cancelButton.disabled = true;
        status.textContent = "Saving note…";
        try {
            const response = await fetch(`/api/journal/note?sessionId=${session.id}`, {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ note: draft })
            });
            if (!response.ok) throw new Error("HTTP " + response.status);
            savedNote = draft;
            showSavedNote();
            closeEditor(savedNote === "" ? "Note cleared." : "Note saved.");
        } catch {
            status.textContent = "Could not save the note. Try again.";
        } finally {
            input.disabled = saveButton.disabled = cancelButton.disabled = false;
        }
    });

    showSavedNote();
}

function formatStudyTime(seconds) {
    const hours = Math.floor(seconds / 3600);
    const minutes = Math.floor(seconds / 60) % 60;
    const remainingSeconds = seconds % 60;
    const parts = [];
    if (hours > 0) parts.push(hours + " h");
    if (minutes > 0) parts.push(minutes + " min");
    if (remainingSeconds > 0 || parts.length === 0) parts.push(remainingSeconds + " sec");
    return parts.join(" ");
}

async function saveDescription(event) {
    event.preventDefault();
    if (!selectedDate || saveButton.disabled) return;

    const date = selectedDate;
    const dateKey = date.toISOString().split("T")[0];
    const body = JSON.stringify({ description: descriptionInput.value });
    setEditorDisabled(true);
    descriptionStatus.textContent = "Saving…";

    const request = fetch("/api/studyday?date=" + dateKey, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body
    });
    pendingSaves.set(dateKey, request);
    try {
        const response = await request;
        if (!response.ok) throw new Error("HTTP " + response.status);
        if (date === selectedDate) descriptionStatus.textContent = "Description saved.";
    } catch {
        if (date === selectedDate) descriptionStatus.textContent = "Could not save the description. Try again.";
    } finally {
        pendingSaves.delete(dateKey);
        if (date === selectedDate) setEditorDisabled(false);
    }
}

function renderMonth() {
    monthHeading.textContent = visibleMonth.toLocaleDateString("en-GB", {
        timeZone: "UTC", month: "long", year: "numeric"
    });
    days.replaceChildren();

    const year = visibleMonth.getUTCFullYear();
    const month = visibleMonth.getUTCMonth();
    const leadingDays = (visibleMonth.getUTCDay() + 6) % 7;
    const daysInMonth = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
    const today = localToday().getTime();

    for (let index = 0; index < leadingDays + daysInMonth; index++) {
        const week = index % 7 === 0 ? days.insertRow() : days.rows[days.rows.length - 1];
        const cell = week.insertCell();
        const day = index - leadingDays + 1;
        if (day < 1) continue;

        const date = new Date(Date.UTC(year, month, day));
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = day;
        button.dataset.date = date.toISOString().slice(0, 10);
        button.setAttribute("aria-label", dayFormat.format(date));
        button.setAttribute("aria-pressed", String(date.getTime() === selectedDate?.getTime()));
        if (date.getTime() === today) button.setAttribute("aria-current", "date");
        button.addEventListener("click", () => {
            days.querySelector('[aria-pressed="true"]')?.setAttribute("aria-pressed", "false");
            button.setAttribute("aria-pressed", "true");
            selectDate(date);
        });
        cell.append(button);
    }
    loadMonthTotals();
}

async function loadMonthTotals() {
    const request = ++totalsRequest;
    const nextMonth = new Date(visibleMonth);
    nextMonth.setUTCMonth(nextMonth.getUTCMonth() + 1);
    const start = visibleMonth.toISOString().slice(0, 10);
    const end = nextMonth.toISOString().slice(0, 10);
    monthTotal.textContent = "Loading monthly study time…";

    try {
        const response = await fetch(`/api/journal/totals?start=${start}&end=${end}`);
        if (!response.ok) throw new Error("HTTP " + response.status);
        const totals = await response.json();
        if (request !== totalsRequest) return;

        const byDate = new Map(totals.map(day => [day.date, day.totalSeconds]));
        let total = 0;
        for (const button of days.querySelectorAll("button")) {
            const date = button.dataset.date;
            const seconds = byDate.get(date);
            total += seconds;
            button.dataset.totalSeconds = String(seconds);
            button.title = "Study time: " + formatStudyTime(seconds);
            button.setAttribute("aria-label", dayFormat.format(new Date(date)) + ", " + button.title);
        }
        monthTotal.textContent = "Total study time this month: " + formatStudyTime(total);
    } catch {
        if (request === totalsRequest) {
            monthTotal.textContent = "Could not load study times. Reload to try again.";
        }
    }
}

function moveMonth(offset) {
    visibleMonth.setUTCMonth(visibleMonth.getUTCMonth() + offset);
    renderMonth();
}

function showToday() {
    const today = localToday();
    selectDate(today);
    visibleMonth = new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), 1));
    renderMonth();
}

async function startFocusSession(event) {
    event.preventDefault();
    if (startFocusButton.disabled) return;

    const durationMinutes = focusDuration.valueAsNumber;
    startFocusButton.disabled = true;
    focusDuration.disabled = true;
    focusCountdown.hidden = true;
    focusStatus.textContent = "Starting focus session…";

    try {
        const response = await fetch("/api/session/start", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ durationMinutes })
        });
        if (response.status === 409) {
            await loadActiveFocusSession();
            return;
        } else if (!response.ok) {
            focusStatus.textContent = response.status === 401
                ? "Sign in again to start a focus session."
                : "Could not start a focus session. Try again.";
        } else {
            showFocusCountdown(await response.json(), "Focus session started.");
            return;
        }
    } catch {
        focusStatus.textContent = "Could not start a focus session. Try again.";
    }

    startFocusButton.disabled = false;
    focusDuration.disabled = false;
}

async function loadActiveFocusSession(inactiveMessage = "") {
    clearTimeout(focusTimeout);
    startFocusButton.disabled = true;
    focusDuration.disabled = true;
    stopFocusButton.hidden = true;
    focusStatus.textContent = "Checking for an active focus session…";

    try {
        const response = await fetch("/api/session/active");
        if (response.status === 204) {
            showInactiveFocus(inactiveMessage);
            if (inactiveMessage) loadMonthTotals();
        } else if (response.ok) {
            showFocusCountdown(await response.json(), "Focus session in progress.");
        } else {
            showInactiveFocus(response.status === 401
                ? "Sign in again to view your focus session."
                : "Could not check for an active focus session. Reload to try again.");
        }
    } catch {
        showInactiveFocus("Could not check for an active focus session. Reload to try again.");
    }
}

async function stopFocusSession() {
    if (!activeFocusSession || stopFocusButton.disabled) return;

    const session = activeFocusSession;
    clearTimeout(focusTimeout);
    stopFocusButton.disabled = true;
    focusStatus.textContent = "Stopping focus session…";

    try {
        const response = await fetch(`/api/session/stop?sessionId=${session.id}`, { method: "POST" });
        if (response.ok) {
            showInactiveFocus("Focus session stopped.");
            loadMonthTotals();
            return;
        }
        if (response.status === 404) {
            await loadActiveFocusSession("This focus session has already ended.");
            return;
        }
        if (response.status === 401) {
            showInactiveFocus("Sign in again to stop your focus session.");
            return;
        }
    } catch {
        // The request can be retried with the same session ID.
    }
    showFocusCountdown(session, "Could not stop the focus session. Try again.");
}

function showInactiveFocus(message) {
    clearTimeout(focusTimeout);
    activeFocusSession = undefined;
    focusCountdown.hidden = true;
    stopFocusButton.hidden = true;
    startFocusButton.disabled = false;
    focusDuration.disabled = false;
    focusStatus.textContent = message;
}

function showFocusCountdown(session, message) {
    activeFocusSession = session;
    stopFocusButton.hidden = false;
    stopFocusButton.disabled = false;
    focusCountdown.hidden = false;
    focusStatus.textContent = message;
    const deadline = session.plannedEndAt * 1000;

    function updateCountdown() {
        const seconds = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
        const minutes = Math.floor(seconds / 60);
        focusCountdown.textContent = `${minutes}:${String(seconds % 60).padStart(2, "0")}`;
        if (seconds > 0) {
            focusTimeout = setTimeout(updateCountdown, 250);
        } else {
            // Let the server decide whether the deadline has actually passed.
            focusTimeout = setTimeout(() => loadActiveFocusSession("Time is up."), 1000);
        }
    }

    updateCountdown();
}

document.querySelector("#previous").addEventListener("click", () => moveMonth(-1));
document.querySelector("#next").addEventListener("click", () => moveMonth(1));
document.querySelector("#today").addEventListener("click", showToday);
descriptionForm.addEventListener("submit", saveDescription);
focusForm.addEventListener("submit", startFocusSession);
stopFocusButton.addEventListener("click", stopFocusSession);
loadActiveFocusSession();
const today = localToday();
visibleMonth = new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), 1));
renderMonth();
