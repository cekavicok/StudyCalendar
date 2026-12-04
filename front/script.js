const monthHeading = document.querySelector("#month");
const days = document.querySelector("#days");
const selectedDateLabel = document.querySelector("#selected-date");
const descriptionForm = document.querySelector("#description-form");
const descriptionInput = document.querySelector("#description");
const saveButton = document.querySelector("#save-description");
const descriptionStatus = document.querySelector("#description-status");
const pendingSaves = new Map();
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

document.querySelector("#previous").addEventListener("click", () => moveMonth(-1));
document.querySelector("#next").addEventListener("click", () => moveMonth(1));
document.querySelector("#today").addEventListener("click", showToday);
descriptionForm.addEventListener("submit", saveDescription);
const today = localToday();
visibleMonth = new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), 1));
renderMonth();
