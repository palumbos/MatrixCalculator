"use strict";

const form = document.querySelector("#calculator");
const rowsInput = document.querySelector("#rows");
const columnsInput = document.querySelector("#columns");
const example = document.querySelector("#example");
const steppers = form.querySelectorAll("[data-step]");
const matrix = document.querySelector("#matrix");
const operation = document.querySelector("#operation");
const operationHelp = document.querySelector("#operation-help");
const error = document.querySelector("#error");
const resultStatus = document.querySelector("#result-status");
const result = document.querySelector("#result");
const decimal = /^[+-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)(?:[eE][+-]?[0-9]+)?$/;
const emptyStatus = "O resultado aparece aqui após o cálculo.";
const numberFormat = new Intl.NumberFormat("pt-BR", { maximumSignificantDigits: 15, useGrouping: false });
const scientificFormat = new Intl.NumberFormat("pt-BR", {
    notation: "scientific", maximumSignificantDigits: 15, useGrouping: false
});
const cellValues = new Map();
let renderedRows = 0;
let renderedColumns = 0;
let pendingRequest;

function createHeader(value, scope) {
    const header = document.createElement("th");
    header.scope = scope;
    header.textContent = value;
    return header;
}

function fillTable(table, rows, columns, fillCell) {
    table.replaceChildren();
    const headings = table.createTHead().insertRow();
    headings.insertCell();
    for (let column = 0; column < columns; column += 1) {
        headings.append(createHeader(column + 1, "col"));
    }
    const body = table.createTBody();
    for (let row = 0; row < rows; row += 1) {
        const line = body.insertRow();
        line.append(createHeader(row + 1, "row"));
        for (let column = 0; column < columns; column += 1) {
            fillCell(line.insertCell(), row, column);
        }
    }
}

function renderMatrix(rows, columns) {
    fillTable(matrix, rows, columns, (cell, row, column) => {
        const input = document.createElement("input");
        input.type = "text";
        input.name = "valor";
        input.inputMode = "decimal";
        input.autocomplete = "off";
        input.spellcheck = false;
        input.dataset.position = `${row},${column}`;
        input.setAttribute("aria-label", `Linha ${row + 1}, coluna ${column + 1}`);
        input.value = cellValues.get(input.dataset.position) ?? "";
        cell.append(input);
    });
    renderedRows = rows;
    renderedColumns = columns;
}

function resetFeedback() {
    if (pendingRequest) {
        pendingRequest.abort();
        pendingRequest = undefined;
    }
    form.querySelector("[aria-invalid]")?.removeAttribute("aria-invalid");
    error.textContent = "";
    if (resultStatus.textContent !== emptyStatus) {
        resultStatus.textContent = emptyStatus;
    }
    result.replaceChildren();
}

function showError(message, input) {
    error.textContent = message;
    if (input) {
        input.setAttribute("aria-invalid", "true");
        input.focus();
    }
}

function dimensionValue(input) {
    const value = input.valueAsNumber;
    return Number.isInteger(value) && input.validity.valid ? value : undefined;
}

function updateDimensions() {
    const rows = dimensionValue(rowsInput);
    const columns = dimensionValue(columnsInput);
    for (const button of steppers) {
        const input = button.dataset.dimension === "rows" ? rowsInput : columnsInput;
        const value = dimensionValue(input);
        button.disabled = value !== undefined
            && (button.dataset.step === "-1" ? value === Number(input.min) : value === Number(input.max));
    }
    if (rows === undefined || columns === undefined) {
        return;
    }
    if (rows !== renderedRows || columns !== renderedColumns) {
        renderMatrix(rows, columns);
    }
    const rectangular = rows !== columns;
    for (const option of operation.querySelectorAll("[data-square]")) {
        option.disabled = rectangular;
    }
    if (rectangular) {
        operation.value = "transpor";
    }
    operationHelp.hidden = !rectangular;
    operationHelp.textContent = rectangular ? "Inversa e determinante precisam de uma matriz quadrada." : "";
}

function displayNumber(value) {
    const number = Number(value);
    const absolute = Math.abs(number);
    const formatter = absolute >= 1e12 || (absolute !== 0 && absolute < 1e-6)
        ? scientificFormat : numberFormat;
    return formatter.format(number === 0 ? 0 : number);
}

function displayResult(body, selectedOperation, selectedLabel) {
    if (selectedOperation === "determinante") {
        const value = document.createElement("p");
        value.className = "result-number";
        value.textContent = displayNumber(body);
        result.append(value);
        resultStatus.textContent = `${selectedLabel} calculado. Resultado ${value.textContent}.`;
        return;
    }
    const values = body.split("\n").map(line => line.split("\t"));
    const scroll = document.createElement("div");
    scroll.className = "table-scroll";
    scroll.tabIndex = 0;
    scroll.setAttribute("role", "region");
    scroll.setAttribute("aria-label", "Células da matriz resultante");
    const table = document.createElement("table");
    table.className = "matrix result-matrix";
    fillTable(table, values.length, values[0].length, (cell, row, column) => {
        cell.textContent = displayNumber(values[row][column]);
    });
    scroll.append(table);
    result.append(scroll);
    resultStatus.textContent = `${selectedLabel} calculada. Matriz ${values.length} × ${values[0].length}.`;
}

form.addEventListener("input", event => {
    resetFeedback();
    if (event.target === rowsInput || event.target === columnsInput) {
        updateDimensions();
    } else if (event.target.name === "valor") {
        cellValues.set(event.target.dataset.position, event.target.value);
    }
});

for (const button of steppers) {
    button.addEventListener("click", () => {
        const input = button.dataset.dimension === "rows" ? rowsInput : columnsInput;
        const previous = input === rowsInput ? renderedRows : renderedColumns;
        const next = (dimensionValue(input) ?? previous) + Number(button.dataset.step);
        input.value = Math.min(Number(input.max), Math.max(Number(input.min), next));
        resetFeedback();
        updateDimensions();
        if (button.disabled) {
            input.focus();
        }
    });
}

example.addEventListener("click", () => {
    rowsInput.value = 2;
    columnsInput.value = 2;
    cellValues.clear();
    resetFeedback();
    updateDimensions();
    const values = [4, 1, 2, 3];
    matrix.querySelectorAll("input").forEach((input, index) => {
        input.value = values[index];
        cellValues.set(input.dataset.position, input.value);
    });
});

form.addEventListener("submit", async event => {
    event.preventDefault();
    resetFeedback();
    updateDimensions();
    for (const input of [rowsInput, columnsInput]) {
        if (dimensionValue(input) === undefined) {
            showError(`Informe um número inteiro de ${input.labels[0].textContent.toLowerCase()} entre 1 e 10.`, input);
            return;
        }
    }
    for (const input of matrix.querySelectorAll("input")) {
        const value = input.value.trim();
        const position = input.getAttribute("aria-label").toLowerCase();
        if (!value) {
            showError(`Preencha a célula na ${position}.`, input);
            return;
        }
        if (!decimal.test(value) || !Number.isFinite(Number(value.replace(",", ".")))) {
            showError(`Informe um número finito na ${position}.`, input);
            return;
        }
    }

    const controller = new AbortController();
    pendingRequest = controller;
    const selectedOperation = operation.value;
    const selectedLabel = operation.selectedOptions[0].textContent;
    const parameters = new URLSearchParams(new FormData(form));
    parameters.set("linhas", renderedRows);
    parameters.set("colunas", renderedColumns);
    resultStatus.textContent = "Calculando…";
    try {
        const response = await fetch(form.action, {
            method: "POST",
            body: parameters,
            signal: controller.signal
        });
        const body = await response.text();
        if (pendingRequest !== controller) {
            return;
        }
        if (response.ok) {
            displayResult(body, selectedOperation, selectedLabel);
        } else {
            resultStatus.textContent = emptyStatus;
            showError(body);
        }
    } catch {
        if (pendingRequest === controller) {
            resultStatus.textContent = emptyStatus;
            showError("Não foi possível conectar à calculadora. Verifique se o servidor está em execução.");
        }
    } finally {
        if (pendingRequest === controller) {
            pendingRequest = undefined;
        }
    }
});

updateDimensions();
