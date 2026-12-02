const monthHeading = document.querySelector("#month");
const days = document.querySelector("#days");
const selectedDateLabel = document.querySelector("#selected-date");
const belgradeDate = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Europe/Belgrade",
    year: "numeric",
    month: "numeric",
    day: "numeric"
});
// Keep calendar dates in UTC so the browser's time zone cannot shift them.
const monthFormat = new Intl.DateTimeFormat("en-GB", {
    timeZone: "UTC", month: "long", year: "numeric"
});
const dayFormat = new Intl.DateTimeFormat("en-GB", {
    timeZone: "UTC", dateStyle: "full"
});

function todayInBelgrade() {
    const parts = Object.fromEntries(
        belgradeDate.formatToParts(new Date()).map(({ type, value }) => [type, value])
    );
    return new Date(Date.UTC(Number(parts.year), Number(parts.month) - 1, Number(parts.day)));
}

let selectedDate = todayInBelgrade();
let visibleMonth = new Date(Date.UTC(selectedDate.getUTCFullYear(), selectedDate.getUTCMonth(), 1));

function selectDate(date) {
    selectedDate = date;
    selectedDateLabel.textContent = "Selected date: " + dayFormat.format(date);
}

function renderMonth() {
    monthHeading.textContent = monthFormat.format(visibleMonth);
    days.replaceChildren();

    const year = visibleMonth.getUTCFullYear();
    const month = visibleMonth.getUTCMonth();
    const leadingDays = (visibleMonth.getUTCDay() + 6) % 7;
    const daysInMonth = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
    const today = todayInBelgrade().getTime();

    let week = days.insertRow();
    for (let offset = 0; offset < leadingDays; offset++) {
        week.insertCell();
    }

    for (let day = 1; day <= daysInMonth; day++) {
        if (week.cells.length === 7) {
            week = days.insertRow();
        }
        const date = new Date(Date.UTC(year, month, day));
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = day;
        button.setAttribute("aria-label", dayFormat.format(date));
        button.setAttribute("aria-pressed", String(date.getTime() === selectedDate.getTime()));
        if (date.getTime() === today) {
            button.setAttribute("aria-current", "date");
        }
        button.addEventListener("click", () => {
            days.querySelector('[aria-pressed="true"]')?.setAttribute("aria-pressed", "false");
            button.setAttribute("aria-pressed", "true");
            selectDate(date);
        });
        week.insertCell().append(button);
    }
}

function moveMonth(offset) {
    visibleMonth.setUTCMonth(visibleMonth.getUTCMonth() + offset);
    renderMonth();
}

document.querySelector("#previous").addEventListener("click", () => moveMonth(-1));
document.querySelector("#next").addEventListener("click", () => moveMonth(1));
document.querySelector("#today").addEventListener("click", () => {
    const today = todayInBelgrade();
    selectDate(today);
    visibleMonth = new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), 1));
    renderMonth();
});

selectDate(selectedDate);
renderMonth();
