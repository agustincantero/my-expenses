// In-memory simulated spreadsheet with just the parts of the Apps Script API that Code.gs uses.
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const crypto = require('node:crypto');

const EMPTY = '';

function grid(rows) {
  return rows.map((row) => [...row]);
}

class FakeSheet {
  constructor(ss, name, { values = [], formulas = [], maxRows = 1000 } = {}) {
    this.ss = ss;
    this.name = name;
    this.values = grid(values);
    this.formulas = grid(formulas);
    this.backgrounds = [];
    this.maxRows = maxRows;
    this.hidden = false;
    this.id = ss.nextId++;
  }

  getName() { return this.name; }
  getSheetId() { return this.id; }
  getIndex() { return this.ss.sheets.indexOf(this) + 1; }
  getMaxRows() { return this.maxRows; }
  showSheet() { this.hidden = false; return this; }
  activate() { this.ss.active = this; return this; }

  static read(table, r, c) {
    const row = table[r - 1];
    return row && row[c - 1] !== undefined ? row[c - 1] : EMPTY;
  }

  static write(table, r, c, value) {
    while (table.length < r) table.push([]);
    const row = table[r - 1];
    while (row.length < c) row.push(EMPTY);
    row[c - 1] = value;
  }

  rawValue(r, c) { return FakeSheet.read(this.values, r, c); }
  formula(r, c) { return FakeSheet.read(this.formulas, r, c); }
  background(r, c) { return FakeSheet.read(this.backgrounds, r, c) || null; }

  setRaw(r, c, value) {
    FakeSheet.write(this.values, r, c, value);
    FakeSheet.write(this.formulas, r, c, EMPTY);
  }

  setFormulaAt(r, c, formula) {
    FakeSheet.write(this.formulas, r, c, formula);
    FakeSheet.write(this.values, r, c, EMPTY);
  }

  value(r, c) {
    const formula = this.formula(r, c);
    if (formula) return this.ss.evaluate(this, r, c, formula);
    // The Resumen years formulas live in D2 and E2 and spill downward.
    const spill = this.name === 'Resumen' && r > 2 && this.rawValue(r, c) === EMPTY ? this.formula(2, c) : EMPTY;
    return spill ? this.ss.evaluate(this, r, c, spill) : this.rawValue(r, c);
  }

  getLastRow() {
    const rows = Math.max(this.values.length, this.formulas.length);
    for (let r = rows; r > 0; r--) {
      const width = Math.max((this.values[r - 1] || []).length, (this.formulas[r - 1] || []).length);
      for (let c = 1; c <= width; c++) {
        if (this.rawValue(r, c) !== EMPTY || this.formula(r, c) !== EMPTY) return r;
      }
    }
    return 0;
  }

  getRange(a, b, c, d) {
    if (typeof a === 'string') {
      const match = /^([A-Z])(\d+)$/.exec(a);
      return new FakeRange(this, Number(match[2]), match[1].charCodeAt(0) - 64, 1, 1);
    }
    return new FakeRange(this, a, b, c === undefined ? 1 : c, d === undefined ? 1 : d);
  }

  deleteRow(r) {
    if (this.maxRows <= 1) throw new Error('No se pueden borrar todas las filas');
    this.values.splice(r - 1, 1);
    this.formulas.splice(r - 1, 1);
    this.backgrounds.splice(r - 1, 1);
    this.maxRows--;
  }
}

class FakeRange {
  constructor(sheet, row, col, numRows, numCols) {
    Object.assign(this, { sheet, row, col, numRows, numCols });
  }

  getRow() { return this.row; }
  getLastRow() { return this.row + this.numRows - 1; }
  getColumn() { return this.col; }
  getSheet() { return this.sheet; }
  activate() { this.sheet.activate(); return this; }

  cells(fn) {
    const out = [];
    for (let i = 0; i < this.numRows; i++) {
      const row = [];
      for (let j = 0; j < this.numCols; j++) row.push(fn(this.row + i, this.col + j, i, j));
      out.push(row);
    }
    return out;
  }

  checkSize(values) {
    if (values.length !== this.numRows || values.some((row) => row.length !== this.numCols)) {
      throw new Error(`Tamaño incorrecto: se esperaban ${this.numRows}x${this.numCols}`);
    }
  }

  getValues() { return this.cells((r, c) => this.sheet.value(r, c)); }

  setValues(values) {
    this.checkSize(values);
    this.cells((r, c, i, j) => this.sheet.setRaw(r, c, values[i][j]));
    return this;
  }

  setValue(value) { this.sheet.setRaw(this.row, this.col, value); return this; }
  setFormula(formula) { this.sheet.setFormulaAt(this.row, this.col, formula); return this; }
  clearContent() { this.cells((r, c) => this.sheet.setRaw(r, c, EMPTY)); return this; }

  setBackground(color) {
    this.cells((r, c) => FakeSheet.write(this.sheet.backgrounds, r, c, color || EMPTY));
    return this;
  }

  setBackgrounds(colors) {
    this.checkSize(colors);
    this.cells((r, c, i, j) => FakeSheet.write(this.sheet.backgrounds, r, c, colors[i][j] || EMPTY));
    return this;
  }

  // Same as Sheets: stable sort with empty rows at the end.
  sort({ column, ascending }) {
    const index = column - this.col;
    const key = (v) => (v instanceof this.sheet.ss.DateCtor ? v.getTime() : v);
    const rows = this.getValues().map((values, i) => ({ values, i }));
    rows.sort((a, b) => {
      const x = a.values[index];
      const y = b.values[index];
      if (x === EMPTY && y === EMPTY) return a.i - b.i;
      if (x === EMPTY) return 1;
      if (y === EMPTY) return -1;
      const diff = key(x) < key(y) ? -1 : key(x) > key(y) ? 1 : 0;
      return (ascending ? diff : -diff) || a.i - b.i;
    });
    this.setValues(rows.map((row) => row.values));
    return this;
  }

  // Shifts down only the columns of the range, like Insert cells > Shift down.
  insertCells() {
    const last = this.sheet.getLastRow();
    for (let c = this.col; c < this.col + this.numCols; c++) {
      for (let r = last; r >= this.row; r--) {
        const formula = this.sheet.formula(r, c);
        if (formula) this.sheet.setFormulaAt(r + this.numRows, c, formula);
        else this.sheet.setRaw(r + this.numRows, c, this.sheet.rawValue(r, c));
      }
      for (let r = this.row; r < this.row + this.numRows; r++) this.sheet.setRaw(r, c, EMPTY);
    }
    return this;
  }

  copyFormatToRange() { return this; }
}

class FakeSpreadsheet {
  constructor(DateCtor) {
    this.DateCtor = DateCtor;
    this.sheets = [];
    this.nextId = 1;
    this.active = null;
  }

  addSheet(name, options) {
    const sheet = new FakeSheet(this, name, options);
    this.sheets.push(sheet);
    return sheet;
  }

  getSheetByName(name) { return this.sheets.find((s) => s.name === name) || null; }
  getSheets() { return [...this.sheets]; }
  getSpreadsheetTimeZone() { return 'America/Montevideo'; }

  insertSheet(name, index, { template }) {
    const sheet = new FakeSheet(this, name, { values: template.values, formulas: template.formulas, maxRows: template.maxRows });
    sheet.hidden = template.hidden;
    this.sheets.splice(index, 0, sheet);
    return sheet;
  }

  createTextFinder(text) {
    const ss = this;
    return {
      matchEntireCell() { return this; },
      findNext() {
        for (const sheet of ss.sheets) {
          for (let r = 1; r <= sheet.getLastRow(); r++) {
            for (let c = 1; c <= (sheet.values[r - 1] || []).length; c++) {
              if (String(sheet.rawValue(r, c)) === text) return new FakeRange(sheet, r, c, 1, 1);
            }
          }
        }
        return null;
      },
    };
  }

  monthTotal(sheet) {
    let total = 0;
    for (let r = 3; r <= sheet.getLastRow(); r++) {
      const amount = Number(sheet.rawValue(r, 5)) || 0;
      if (sheet.rawValue(r, 3) === 'Gasto') total += amount;
      if (sheet.rawValue(r, 3) === 'Reajuste') total -= amount;
    }
    return Math.round(total * 100) / 100;
  }

  // Computes only the formulas the real spreadsheet uses: each month total, the Resumen reference and the years.
  evaluate(sheet, r, c, formula) {
    if (formula.startsWith('=SUMAR.SI')) return this.monthTotal(sheet);
    const ref = /^='(.+)'!E1$/.exec(formula);
    if (ref) {
      const target = this.getSheetByName(ref[1]);
      return target ? this.monthTotal(target) : '#REF!';
    }
    if (sheet.name === 'Resumen' && (formula.startsWith('=SI.ERROR') || formula.startsWith('=BYROW'))) {
      return this.summaryYears()[r - 2]?.[c === 4 ? 'year' : 'total'] ?? EMPTY;
    }
    throw new Error('Fórmula no simulada: ' + formula);
  }

  summaryYears() {
    const summary = this.getSheetByName('Resumen');
    const totals = new Map();
    for (let r = 2; r <= summary.getLastRow(); r++) {
      const month = summary.rawValue(r, 1);
      if (!(month instanceof this.DateCtor)) continue;
      const year = month.getFullYear();
      totals.set(year, Math.round(((totals.get(year) || 0) + Number(summary.value(r, 2))) * 100) / 100);
    }
    return [...totals.keys()].sort().map((year) => ({ year, total: totals.get(year) }));
  }
}

function pad(n) {
  return String(n).padStart(2, '0');
}

// Dates are read in the process time zone, which the tests set to America/Montevideo.
function formatDate(date, tz, pattern) {
  if (pattern === 'yyyy-M') return `${date.getFullYear()}-${date.getMonth() + 1}`;
  if (pattern === 'yyyy-MM-dd') return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
  throw new Error('Formato no simulado: ' + pattern);
}

// Loads Code.gs in an isolated context with simulated Google services; dates are created with that context Date.
function loadScript({ apiKey = 'test-key' } = {}) {
  const ui = { alerts: [] };
  const properties = { API_KEY: apiKey };
  const context = {
    console: { error() {}, log() {} },
    LockService: { getScriptLock: () => ({ tryLock: () => true, releaseLock() {} }) },
    PropertiesService: {
      getScriptProperties: () => ({
        getProperty: (k) => properties[k] ?? null,
        setProperty: (k, v) => { properties[k] = v; },
      }),
    },
    Utilities: { formatDate, getUuid: () => crypto.randomUUID() },
    ContentService: {
      MimeType: { JSON: 'application/json' },
      createTextOutput: (text) => ({ text, setMimeType() { return this; } }),
    },
  };
  vm.createContext(context);
  const DateCtor = vm.runInContext('Date', context);
  const ss = new FakeSpreadsheet(DateCtor);
  context.SpreadsheetApp = {
    getActive: () => ss,
    getActiveSheet: () => ss.active,
    flush() {},
    Dimension: { ROWS: 'ROWS' },
    getUi: () => ({
      alert: (msg) => ui.alerts.push(msg),
      createMenu: () => ({ addItem() { return this; }, addSeparator() { return this; }, addToUi() {} }),
    }),
  };
  vm.runInContext(fs.readFileSync(path.join(__dirname, '..', 'Code.gs'), 'utf8'), context);

  const date = (y, m, d = 1) => new DateCtor(y, m - 1, d);
  const call = (action, params = {}, key = apiKey) => {
    const output = context.doPost({ postData: { contents: JSON.stringify({ key, action, params }) } });
    return JSON.parse(output.text);
  };
  return { ss, context, date, call, properties, ui };
}

module.exports = { loadScript };
