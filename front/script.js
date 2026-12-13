const monthHeading = document.querySelector("#month");
const days = document.querySelector("#days");
const selectedDateLabel = document.querySelector("#selected-date");
const descriptionForm = document.querySelector("#description-form");
const descriptionInput = document.querySelector("#description");
const saveButton = document.querySelector("#save-description");
const descriptionStatus = document.querySelector("#description-status");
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

function localToday() {
    const now = new Date();
    // Use the local date, then represent it as UTC midnight for calendar arithmetic.
    return new Date(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()));
}

let selectedDate;
let visibleMonth;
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
