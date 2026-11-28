const MONTH_NAMES = ['Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio', 'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre'];
const TEMPLATE_SHEET = 'Plantilla';
const CATEGORIES_SHEET = 'Categorias';
const SUMMARY_SHEET = 'Resumen';
const FIRST_DATA_ROW = 3;
const COLUMNS = 5;
const TYPE_TO_SHEET = { expense: 'Gasto', adjustment: 'Reajuste' };
const TYPE_FROM_SHEET = { Gasto: 'expense', Reajuste: 'adjustment' };
const WRONG_MONTH_COLOR = '#F8D7D3';
// Up to 6 integer digits and 2 decimals: $ 999.999,99, same as in the app.
const MAX_AMOUNT_CENTS = 99999999;

class ApiError extends Error {
  constructor(code, message) {
    super(message);
    this.code = code;
  }
}

// ---------- Web app ----------

function doPost(e) {
  let result;
  try {
    const body = parseBody(e);
    checkKey(body.key);
    result = { ok: true, data: handle(body.action, body.params || {}) };
  } catch (error) {
    const code = error instanceof ApiError ? error.code : 'INTERNAL';
    if (code === 'INTERNAL') console.error(error);
    result = { ok: false, error: { code, message: error.message } };
  }
  return ContentService.createTextOutput(JSON.stringify(result)).setMimeType(ContentService.MimeType.JSON);
}

function parseBody(e) {
  try {
    return JSON.parse(e.postData.contents);
  } catch (error) {
    throw new ApiError('INVALID_REQUEST', 'El pedido no es JSON válido.');
  }
}

function checkKey(key) {
  const expected = PropertiesService.getScriptProperties().getProperty('API_KEY');
  if (!expected || key !== expected) throw new ApiError('UNAUTHORIZED', 'La clave no es correcta.');
}

function handle(action, params) {
  switch (action) {
    case 'ping': return { pong: true };
    case 'getCategories': return getCategories();
    case 'getSummary': return getSummary();
    case 'getMonth': return withLock(() => getMonth(Number(params.year), Number(params.month)));
    case 'saveMovement': return withLock(() => saveMovement(params));
    case 'deleteMovement': return withLock(() => deleteMovement(String(params.id || '')));
    default: throw new ApiError('UNKNOWN_ACTION', 'Acción desconocida: ' + action);
  }
}

// Keeps two writes from the app from overlapping; it does not block manual edits.
function withLock(fn) {
  const lock = LockService.getScriptLock();
  if (!lock.tryLock(10000)) throw new ApiError('BUSY', 'La planilla está ocupada.');
  try {
    const result = fn();
    SpreadsheetApp.flush();
    return result;
  } finally {
    lock.releaseLock();
  }
}

// ---------- Actions ----------

function getCategories() {
  const sheet = getSheetOrFail(CATEGORIES_SHEET);
  const last = sheet.getLastRow();
  if (last < 2) return [];
  return sheet.getRange(2, 1, last - 1, 1).getValues()
    .map((row) => String(row[0]).trim())
    .filter(Boolean);
}

function getMonth(year, month) {
  validatePeriod(year, month);
  const sheet = SpreadsheetApp.getActive().getSheetByName(monthSheetName(year, month));
  if (!sheet) return { movements: [], totalCents: 0 };
  normalizeSheet(sheet, { year, month });
  const movements = readMovements(sheet).map((entry) => entry.movement);
  const totalCents = movements.reduce((sum, m) => sum + (m.type === 'expense' ? m.amountCents : -m.amountCents), 0);
  return { movements, totalCents };
}

// Years are added up here from the months and not read from column E: if a month ended up as #REF! (for example after deleting its tab), the whole years formula fails.
function getSummary() {
  const sheet = getSheetOrFail(SUMMARY_SHEET);
  const last = sheet.getLastRow();
  if (last < 2) return { years: [], months: [] };
  const tz = SpreadsheetApp.getActive().getSpreadsheetTimeZone();
  const months = sheet.getRange(2, 1, last - 1, 2).getValues()
    .filter((row) => row[0] instanceof Date && typeof row[1] === 'number')
    .map((row) => {
      const [year, month] = Utilities.formatDate(row[0], tz, 'yyyy-M').split('-').map(Number);
      return { year, month, totalCents: toCents(row[1]) };
    });
  const totals = new Map();
  months.forEach((m) => totals.set(m.year, (totals.get(m.year) || 0) + m.totalCents));
  const years = [...totals.keys()].sort((a, b) => a - b).map((year) => ({ year, totalCents: totals.get(year) }));
  return { years, months };
}

function saveMovement(params) {
  const movement = validateMovement(params);
  const [year, month, day] = movement.date.split('-').map(Number);
  const target = ensureMonthSheet(year, month);
  const values = [movement.id, new Date(year, month - 1, day), TYPE_TO_SHEET[movement.type], movement.category, movement.amountCents / 100];
  const found = findMovement(movement.id);

  if (found && found.sheet.getSheetId() === target.getSheetId()) {
    found.sheet.getRange(found.row, 1, 1, COLUMNS).setValues([values]).setBackground(null);
  } else {
    if (found) removeRow(found.sheet, found.row);
    appendRow(target, values);
  }
  sortSheet(target);
  return null;
}

// If the movement no longer exists it still answers successfully, so a retry does not fail.
function deleteMovement(id) {
  if (!id) throw new ApiError('INVALID_PARAMS', 'Falta el id.');
  const found = findMovement(id);
  if (found) removeRow(found.sheet, found.row);
  return null;
}

// ---------- Month sheets ----------

function monthSheetName(year, month) {
  return MONTH_NAMES[month - 1] + ' ' + year;
}

function parseMonthSheetName(name) {
  const match = /^(\S+) (\d{4})$/.exec(name);
  if (!match) return null;
  const index = MONTH_NAMES.indexOf(match[1]);
  return index < 0 ? null : { year: Number(match[2]), month: index + 1 };
}

function comparePeriods(a, b) {
  return a.year !== b.year ? a.year - b.year : a.month - b.month;
}

function ensureMonthSheet(year, month) {
  const ss = SpreadsheetApp.getActive();
  const name = monthSheetName(year, month);
  const existing = ss.getSheetByName(name);
  if (existing) return existing;

  const period = { year, month };
  const earlier = ss.getSheets().filter((sheet) => {
    const other = parseMonthSheetName(sheet.getName());
    return other && comparePeriods(other, period) < 0;
  });
  const after = earlier.length ? earlier[earlier.length - 1] : getSheetOrFail(SUMMARY_SHEET);
  const sheet = ss.insertSheet(name, after.getIndex(), { template: getSheetOrFail(TEMPLATE_SHEET) });
  sheet.showSheet();
  sheet.getRange('A1').setValue(new Date(year, month - 1, 1));
  addMonthToSummary(name, year, month);
  return sheet;
}

// Inserts only in columns A:B so the years formulas in D and E do not move.
function addMonthToSummary(name, year, month) {
  const summary = getSheetOrFail(SUMMARY_SHEET);
  const tz = SpreadsheetApp.getActive().getSpreadsheetTimeZone();
  const key = year + '-' + month;
  const last = Math.max(summary.getLastRow(), 1);
  const dates = last >= 2 ? summary.getRange(2, 1, last - 1, 1).getValues().map((row) => row[0]) : [];
  const keys = dates.map((d) => (d instanceof Date ? Utilities.formatDate(d, tz, 'yyyy-M') : null));
  const existing = keys.indexOf(key);
  // If the row was already there (for example with #REF! because the tab had been deleted), the formula is set again.
  if (existing >= 0) {
    summary.getRange(existing + 2, 2).setFormula("='" + name + "'!E1");
    return;
  }

  const target = { year, month };
  const laterIndex = keys.findIndex((k) => {
    if (!k) return false;
    const [y, m] = k.split('-').map(Number);
    return comparePeriods({ year: y, month: m }, target) > 0;
  });
  const filled = keys.filter(Boolean).length;
  const row = laterIndex >= 0 ? laterIndex + 2 : filled + 2;
  const cells = summary.getRange(row, 1, 1, 2);
  if (laterIndex >= 0) cells.insertCells(SpreadsheetApp.Dimension.ROWS);

  const formatSource = laterIndex >= 0 ? row + 1 : row - 1;
  if (formatSource >= 2) summary.getRange(formatSource, 1, 1, 2).copyFormatToRange(summary, 1, 2, row, row);
  summary.getRange(row, 1).setValue(new Date(year, month - 1, 1));
  summary.getRange(row, 2).setFormula("='" + name + "'!E1");
}

function readMovements(sheet) {
  const last = sheet.getLastRow();
  if (last < FIRST_DATA_ROW) return [];
  const tz = SpreadsheetApp.getActive().getSpreadsheetTimeZone();
  return sheet.getRange(FIRST_DATA_ROW, 1, last - FIRST_DATA_ROW + 1, COLUMNS).getValues()
    .map((values, i) => ({ row: FIRST_DATA_ROW + i, values }))
    .filter((entry) => entry.values.some((v) => v !== ''))
    .map(({ row, values }) => ({
      row,
      movement: {
        id: String(values[0]),
        date: values[1] instanceof Date ? Utilities.formatDate(values[1], tz, 'yyyy-MM-dd') : '',
        type: TYPE_FROM_SHEET[values[2]] || 'expense',
        category: String(values[3]),
        amountCents: toCents(values[4]),
      },
    }));
}

// Fills in IDs for rows entered by hand, moves rows from another month to their sheet and sorts by date.
function normalizeSheet(sheet, period) {
  const last = sheet.getLastRow();
  if (last < FIRST_DATA_ROW) return;
  const tz = SpreadsheetApp.getActive().getSpreadsheetTimeZone();
  const values = sheet.getRange(FIRST_DATA_ROW, 1, last - FIRST_DATA_ROW + 1, COLUMNS).getValues();

  let idsChanged = false;
  values.forEach((row) => {
    if (row[0] === '' && row.slice(1).some((v) => v !== '')) {
      row[0] = Utilities.getUuid();
      idsChanged = true;
    }
  });
  if (idsChanged) sheet.getRange(FIRST_DATA_ROW, 1, values.length, 1).setValues(values.map((row) => [row[0]]));

  const moves = [];
  values.forEach((row, i) => {
    if (!(row[1] instanceof Date)) return;
    const [year, month] = Utilities.formatDate(row[1], tz, 'yyyy-M').split('-').map(Number);
    if (year !== period.year || month !== period.month) moves.push({ row: FIRST_DATA_ROW + i, values: row, year, month });
  });
  moves.forEach((move) => {
    const target = ensureMonthSheet(move.year, move.month);
    appendRow(target, move.values);
    sortSheet(target);
  });
  moves.reverse().forEach((move) => removeRow(sheet, move.row));

  sortSheet(sheet);
  highlightWrongMonths(sheet, period);
}

function sortSheet(sheet) {
  const last = sheet.getLastRow();
  if (last > FIRST_DATA_ROW) sheet.getRange(FIRST_DATA_ROW, 1, last - FIRST_DATA_ROW + 1, COLUMNS).sort({ column: 2, ascending: true });
}

function appendRow(sheet, values) {
  const row = Math.max(sheet.getLastRow(), FIRST_DATA_ROW - 1) + 1;
  sheet.getRange(row, 1, 1, COLUMNS).setValues([values]).setBackground(null);
}

// Sheets does not allow deleting every non-frozen row; in that case the row is cleared instead.
function removeRow(sheet, row) {
  if (sheet.getMaxRows() > FIRST_DATA_ROW) sheet.deleteRow(row);
  else sheet.getRange(row, 1, 1, COLUMNS).clearContent().setBackground(null);
}

function findMovement(id) {
  const match = SpreadsheetApp.getActive().createTextFinder(id).matchEntireCell(true).findNext();
  if (!match || match.getColumn() !== 1 || match.getRow() < FIRST_DATA_ROW) return null;
  const sheet = match.getSheet();
  return parseMonthSheetName(sheet.getName()) ? { sheet, row: match.getRow() } : null;
}

function highlightWrongMonths(sheet, period) {
  const last = sheet.getLastRow();
  if (last < FIRST_DATA_ROW) return;
  const tz = SpreadsheetApp.getActive().getSpreadsheetTimeZone();
  const dates = sheet.getRange(FIRST_DATA_ROW, 2, last - FIRST_DATA_ROW + 1, 1).getValues();
  const colors = dates.map(([date]) => {
    if (!(date instanceof Date)) return Array(COLUMNS).fill(null);
    const [year, month] = Utilities.formatDate(date, tz, 'yyyy-M').split('-').map(Number);
    const wrong = year !== period.year || month !== period.month;
    return Array(COLUMNS).fill(wrong ? WRONG_MONTH_COLOR : null);
  });
  sheet.getRange(FIRST_DATA_ROW, 1, colors.length, COLUMNS).setBackgrounds(colors);
}

// ---------- Validation and helpers ----------

function validatePeriod(year, month) {
  if (!Number.isInteger(year) || !Number.isInteger(month) || month < 1 || month > 12) {
    throw new ApiError('INVALID_PARAMS', 'El mes no es válido.');
  }
}

function validateMovement(params) {
  const id = String(params.id || '').trim();
  const date = String(params.date || '');
  const amountCents = Number(params.amountCents);
  const category = String(params.category || '').trim();
  if (!id) throw new ApiError('INVALID_PARAMS', 'Falta el id.');
  if (!isValidIsoDate(date)) throw new ApiError('INVALID_PARAMS', 'La fecha no es válida.');
  if (!TYPE_TO_SHEET[params.type]) throw new ApiError('INVALID_PARAMS', 'El tipo no es válido.');
  if (!Number.isInteger(amountCents) || amountCents <= 0 || amountCents > MAX_AMOUNT_CENTS) throw new ApiError('INVALID_PARAMS', 'El monto no es válido.');
  if (!getCategories().includes(category)) throw new ApiError('UNKNOWN_CATEGORY', 'La categoría no existe.');
  return { id, date, type: params.type, category, amountCents };
}

// new Date silently fixes impossible dates (2026-02-30 becomes March 2), so the result is compared back.
function isValidIsoDate(text) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(text)) return false;
  const [year, month, day] = text.split('-').map(Number);
  const date = new Date(year, month - 1, day);
  return date.getFullYear() === year && date.getMonth() === month - 1 && date.getDate() === day;
}

function toCents(value) {
  return Math.round(Number(value) * 100) || 0;
}

function getSheetOrFail(name) {
  const sheet = SpreadsheetApp.getActive().getSheetByName(name);
  if (!sheet) throw new ApiError('INTERNAL', 'Falta la hoja ' + name + '.');
  return sheet;
}

// ---------- Menu and manual editing ----------

function onOpen() {
  SpreadsheetApp.getUi().createMenu('Mis Gastos')
    .addItem('Crear mes…', 'createMonthFromMenu')
    .addItem('Ordenar esta hoja', 'normalizeActiveSheet')
    .addSeparator()
    .addItem('Generar clave nueva', 'generateApiKey')
    .addToUi();
}

function onEdit(e) {
  const sheet = e.range.getSheet();
  const period = parseMonthSheetName(sheet.getName());
  if (period && e.range.getLastRow() >= FIRST_DATA_ROW) highlightWrongMonths(sheet, period);
}

function createMonthFromMenu() {
  const ui = SpreadsheetApp.getUi();
  const answer = ui.prompt('Crear mes', 'Mes y año (por ejemplo 01/2027):', ui.ButtonSet.OK_CANCEL);
  if (answer.getSelectedButton() !== ui.Button.OK) return;
  const match = /^(\d{1,2})\/(\d{4})$/.exec(answer.getResponseText().trim());
  if (!match || Number(match[1]) < 1 || Number(match[1]) > 12) {
    ui.alert('Escribilo como MM/AAAA, por ejemplo 01/2027.');
    return;
  }
  withLock(() => ensureMonthSheet(Number(match[2]), Number(match[1]))).activate();
}

function normalizeActiveSheet() {
  const sheet = SpreadsheetApp.getActiveSheet();
  const period = parseMonthSheetName(sheet.getName());
  if (!period) {
    SpreadsheetApp.getUi().alert('Abrí una hoja de mes primero.');
    return;
  }
  withLock(() => normalizeSheet(sheet, period));
}

function generateApiKey() {
  const key = (Utilities.getUuid() + Utilities.getUuid()).replace(/-/g, '');
  PropertiesService.getScriptProperties().setProperty('API_KEY', key);
  SpreadsheetApp.getUi().alert('Clave nueva. Copiala en Ajustes de la app:\n\n' + key);
}
