// Tests for Code.gs against a simulated spreadsheet. Run with: npm test (from apps-script/).
const test = require('node:test');
const assert = require('node:assert/strict');
const { loadScript } = require('./fakeSpreadsheet');

const MONTH_TOTAL = '=SUMAR.SI(C3:C;"Gasto";E3:E)-SUMAR.SI(C3:C;"Reajuste";E3:E)';
const HEADERS = ['ID', 'Fecha', 'Tipo', 'Categoría', 'Monto'];

function monthSheet(env, name, firstDay, rows) {
  return env.ss.addSheet(name, {
    values: [[firstDay, '', '', 'Total', ''], HEADERS, ...rows],
    formulas: [['', '', '', '', MONTH_TOTAL]],
  });
}

// Spreadsheet similar to the real one: Categorias, Plantilla, Resumen, Octubre and Noviembre 2026.
function setup() {
  const env = loadScript();
  const { ss, date } = env;
  ss.addSheet('Categorias', { values: [['Categoría'], ['Comidas y bebidas'], ['Supermercado'], ['Otros']] });
  ss.addSheet('Plantilla', {
    values: [[date(2027, 1), '', '', 'Total', ''], HEADERS],
    formulas: [['', '', '', '', MONTH_TOTAL]],
  });
  ss.addSheet('Resumen', {
    values: [['Mes', 'Total', '', 'Año', 'Total'], [date(2026, 10), ''], [date(2026, 11), '']],
    formulas: [
      [],
      ['', "='Octubre 2026'!E1", '', '=SI.ERROR(SORT(UNIQUE(FILTER(AÑO(A2:A);A2:A<>"")));"")', '=BYROW(D2:D;LAMBDA(anio;...))'],
      ['', "='Noviembre 2026'!E1"],
    ],
  });
  monthSheet(env, 'Octubre 2026', date(2026, 10), [
    ['o1', date(2026, 10, 5), 'Gasto', 'Supermercado', 100],
  ]);
  monthSheet(env, 'Noviembre 2026', date(2026, 11), [
    ['n1', date(2026, 11, 1), 'Gasto', 'Supermercado', 245.91],
    ['n2', date(2026, 11, 2), 'Reajuste', 'Otros', 50],
    ['n3', date(2026, 11, 25), 'Gasto', 'Supermercado', 60],
    ['n4', date(2026, 11, 25), 'Gasto', 'Supermercado', 190.33],
  ]);
  return env;
}

function dataRows(env, name) {
  const sheet = env.ss.getSheetByName(name);
  const last = sheet.getLastRow();
  return last < 3 ? [] : sheet.getRange(3, 1, last - 2, 5).getValues();
}

const movement = (overrides = {}) => ({
  id: 'new-1', date: '2026-11-28', type: 'expense', category: 'Otros', amountCents: 123, ...overrides,
});

test('rejects requests without the correct key', () => {
  const env = setup();
  assert.equal(env.call('ping', {}, 'otra').error.code, 'UNAUTHORIZED');
  assert.equal(env.call('ping', {}, '').error.code, 'UNAUTHORIZED');
  assert.equal(env.call('ping', {}, null).error.code, 'UNAUTHORIZED');
});

test('rejects everything if the script has no key configured', () => {
  const env = setup();
  delete env.properties.API_KEY;
  assert.equal(env.call('ping', {}, null).error.code, 'UNAUTHORIZED');
});

test('answers INVALID_REQUEST if the body is not JSON', () => {
  const env = setup();
  const output = env.context.doPost({ postData: { contents: 'no es json' } });
  assert.equal(JSON.parse(output.text).error.code, 'INVALID_REQUEST');
});

test('ping and unknown action', () => {
  const env = setup();
  assert.deepEqual(env.call('ping'), { ok: true, data: { pong: true } });
  assert.equal(env.call('borrarTodo').error.code, 'UNKNOWN_ACTION');
});

test('getCategories reads from A2', () => {
  assert.deepEqual(setup().call('getCategories').data, ['Comidas y bebidas', 'Supermercado', 'Otros']);
});

test('getMonth returns movements and the total in cents', () => {
  const { data } = setup().call('getMonth', { year: 2026, month: 11 });
  assert.equal(data.movements.length, 4);
  assert.deepEqual(data.movements[0], {
    id: 'n1', date: '2026-11-01', type: 'expense', category: 'Supermercado', amountCents: 24591,
  });
  assert.equal(data.movements[1].type, 'adjustment');
  assert.equal(data.totalCents, 24591 - 5000 + 6000 + 19033);
});

test('getMonth for a month without a sheet returns empty and does not create the sheet', () => {
  const env = setup();
  assert.deepEqual(env.call('getMonth', { year: 2030, month: 1 }).data, { movements: [], totalCents: 0 });
  assert.equal(env.ss.getSheetByName('Enero 2030'), null);
});

test('getMonth validates the month', () => {
  const env = setup();
  assert.equal(env.call('getMonth', { year: 2026, month: 13 }).error.code, 'INVALID_PARAMS');
  assert.equal(env.call('getMonth', { year: 'x', month: 1 }).error.code, 'INVALID_PARAMS');
});

test('getMonth fills in IDs, moves rows from another month and sorts by date', () => {
  const env = setup();
  const sheet = env.ss.getSheetByName('Noviembre 2026');
  sheet.getRange(7, 1, 1, 5).setValues([['', env.date(2026, 11, 3), 'Gasto', 'Otros', 10]]);
  sheet.getRange(8, 1, 1, 5).setValues([['x9', env.date(2026, 10, 20), 'Gasto', 'Otros', 7]]);

  const { data } = env.call('getMonth', { year: 2026, month: 11 });

  assert.equal(data.movements.length, 5);
  const added = data.movements.find((m) => m.date === '2026-11-03');
  assert.match(added.id, /^[0-9a-f-]{36}$/);
  assert.deepEqual(data.movements.map((m) => m.date), ['2026-11-01', '2026-11-02', '2026-11-03', '2026-11-25', '2026-11-25']);
  assert.deepEqual(data.movements.slice(3).map((m) => m.id), ['n3', 'n4'], 'los del mismo día conservan el orden de carga');
  assert.deepEqual(dataRows(env, 'Octubre 2026').map((r) => r[0]), ['o1', 'x9']);
});

test('saveMovement inserts in date order', () => {
  const env = setup();
  const result = env.call('saveMovement', movement({ id: 'a', date: '2026-11-10', amountCents: 5000 }));

  assert.equal(result.ok, true);
  const rows = dataRows(env, 'Noviembre 2026');
  assert.deepEqual(rows.map((r) => r[0]), ['n1', 'n2', 'a', 'n3', 'n4']);
  assert.deepEqual(rows[2].slice(2), ['Gasto', 'Otros', 50]);
});

test('retrying saveMovement with the same id does not duplicate', () => {
  const env = setup();
  env.call('saveMovement', movement({ amountCents: 100 }));
  env.call('saveMovement', movement({ amountCents: 100 }));
  env.call('saveMovement', movement({ amountCents: 250, type: 'adjustment' }));

  const rows = dataRows(env, 'Noviembre 2026').filter((r) => r[0] === 'new-1');
  assert.equal(rows.length, 1);
  assert.deepEqual(rows[0].slice(2), ['Reajuste', 'Otros', 2.5]);
});

test('editing the date to another month moves the movement and keeps the id', () => {
  const env = setup();
  env.call('saveMovement', movement({ id: 'n3', date: '2026-10-01', category: 'Supermercado', amountCents: 6000 }));

  assert.equal(dataRows(env, 'Noviembre 2026').some((r) => r[0] === 'n3'), false);
  assert.deepEqual(dataRows(env, 'Octubre 2026').map((r) => r[0]), ['n3', 'o1']);
});

test('the first movement of a new month creates its sheet and adds it to Resumen', () => {
  const env = setup();
  env.call('saveMovement', movement({ date: '2026-12-05' }));

  const names = env.ss.getSheets().map((s) => s.getName());
  assert.deepEqual(names.slice(-3), ['Octubre 2026', 'Noviembre 2026', 'Diciembre 2026']);
  const december = env.ss.getSheetByName('Diciembre 2026');
  assert.equal(december.value(1, 1).getMonth(), 11);
  assert.equal(december.value(1, 5), 1.23);
  const summary = env.ss.getSheetByName('Resumen');
  assert.equal(summary.formula(4, 2), "='Diciembre 2026'!E1");
  assert.equal(summary.value(4, 1).getMonth(), 11);
  assert.ok(summary.formula(2, 4).startsWith('=SI.ERROR'), 'la fórmula de años sigue en D2');
});

test('a month earlier than all others is inserted on top without moving the years formulas', () => {
  const env = setup();
  env.call('saveMovement', movement({ date: '2025-02-10' }));

  const names = env.ss.getSheets().map((s) => s.getName());
  assert.equal(names.indexOf('Febrero 2025'), names.indexOf('Resumen') + 1);
  const summary = env.ss.getSheetByName('Resumen');
  assert.equal(summary.formula(2, 2), "='Febrero 2025'!E1");
  assert.equal(summary.formula(3, 2), "='Octubre 2026'!E1");
  assert.equal(summary.formula(4, 2), "='Noviembre 2026'!E1");
  assert.ok(summary.formula(2, 4).startsWith('=SI.ERROR'));
  assert.ok(summary.formula(2, 5).startsWith('=BYROW'));
});

test('getSummary builds months and years from Resumen', () => {
  const env = setup();
  env.call('saveMovement', movement({ date: '2025-02-10', amountCents: 1000 }));
  const { data } = env.call('getSummary');

  assert.deepEqual(data.months.map((m) => [m.year, m.month]), [[2025, 2], [2026, 10], [2026, 11]]);
  assert.equal(data.months[1].totalCents, 10000);
  assert.deepEqual(data.years, [
    { year: 2025, totalCents: 1000 },
    { year: 2026, totalCents: 10000 + 24591 - 5000 + 6000 + 19033 },
  ]);
});

// Reproduces what happened with Diciembre 2026: the tab was deleted and its Resumen row ended up as #REF!.
function withBrokenDecember(env) {
  const summary = env.ss.getSheetByName('Resumen');
  summary.getRange(4, 1).setValue(env.date(2026, 12));
  summary.getRange(4, 2).setFormula("='Diciembre 2026'!E1");
  assert.equal(summary.value(4, 2), '#REF!');
}

test('getSummary ignores months with #REF! and the year total does not break', () => {
  const env = setup();
  withBrokenDecember(env);

  const { data } = env.call('getSummary');

  assert.deepEqual(data.months.map((m) => m.month), [10, 11]);
  assert.deepEqual(data.years, [{ year: 2026, totalCents: 10000 + 24591 - 5000 + 6000 + 19033 }]);
});

test('recreating a month with a broken row fixes its formula without duplicating the row', () => {
  const env = setup();
  withBrokenDecember(env);

  env.call('saveMovement', movement({ date: '2026-12-03', amountCents: 700 }));

  const summary = env.ss.getSheetByName('Resumen');
  assert.equal(summary.formula(4, 2), "='Diciembre 2026'!E1");
  assert.equal(summary.value(4, 2), 7);
  assert.equal(summary.rawValue(5, 1), '', 'no agrega otra fila para diciembre');
  const { data } = env.call('getSummary');
  assert.deepEqual(data.months.map((m) => [m.month, m.totalCents]), [[10, 10000], [11, 44624], [12, 700]]);
});

test('saveMovement validates the data', () => {
  const env = setup();
  const code = (overrides) => env.call('saveMovement', movement(overrides)).error?.code;

  assert.equal(code({ category: 'Inventada' }), 'UNKNOWN_CATEGORY');
  assert.equal(code({ id: '' }), 'INVALID_PARAMS');
  assert.equal(code({ type: 'gasto' }), 'INVALID_PARAMS');
  assert.equal(code({ amountCents: 0 }), 'INVALID_PARAMS');
  assert.equal(code({ amountCents: -5 }), 'INVALID_PARAMS');
  assert.equal(code({ amountCents: 1.5 }), 'INVALID_PARAMS');
  assert.equal(code({ amountCents: 100000000 }), 'INVALID_PARAMS');
  assert.equal(code({ amountCents: 99999999 }), undefined, '999.999,99 es el máximo permitido');
  assert.equal(code({ date: '28/11/2026' }), 'INVALID_PARAMS');
  assert.equal(code({ date: '2026-02-30' }), 'INVALID_PARAMS');
  assert.equal(code({ date: '2026-13-01' }), 'INVALID_PARAMS');
});

test('a rejection leaves no partial rows', () => {
  const env = setup();
  env.call('saveMovement', movement({ date: '2027-03-01', category: 'Inventada' }));
  assert.equal(env.ss.getSheetByName('Marzo 2027'), null);
  assert.equal(dataRows(env, 'Noviembre 2026').length, 4);
});

test('deleteMovement deletes by id and is idempotent', () => {
  const env = setup();
  assert.equal(env.call('deleteMovement', { id: 'n2' }).ok, true);
  assert.deepEqual(dataRows(env, 'Noviembre 2026').map((r) => r[0]), ['n1', 'n3', 'n4']);
  assert.equal(env.call('deleteMovement', { id: 'n2' }).ok, true);
  assert.equal(env.call('deleteMovement', { id: '' }).error.code, 'INVALID_PARAMS');
});

test('deleteMovement ignores matches outside the ID column or in sheets that are not months', () => {
  const env = setup();
  env.ss.getSheetByName('Categorias').getRange(5, 1).setValue('n1');
  env.ss.getSheetByName('Noviembre 2026').getRange(10, 4).setValue('n4');
  env.call('deleteMovement', { id: 'n1' });
  assert.equal(env.ss.getSheetByName('Categorias').value(5, 1), 'n1');
});

test('deleting the last row of a sheet with no spare rows clears it instead of failing', () => {
  const env = setup();
  const tiny = env.ss.addSheet('Enero 2027', {
    values: [[env.date(2027, 1), '', '', 'Total', ''], HEADERS, ['t1', env.date(2027, 1, 2), 'Gasto', 'Otros', 5]],
    maxRows: 3,
  });
  assert.equal(env.call('deleteMovement', { id: 't1' }).ok, true);
  assert.deepEqual(tiny.getRange(3, 1, 1, 5).getValues()[0], ['', '', '', '', '']);
});

test('onEdit highlights rows dated in another month and clears them once fixed', () => {
  const env = setup();
  const sheet = env.ss.getSheetByName('Noviembre 2026');
  sheet.getRange(4, 2).setValue(env.date(2026, 12, 1));
  env.context.onEdit({ range: sheet.getRange(4, 2) });
  assert.equal(sheet.background(4, 1), '#F8D7D3');
  assert.equal(sheet.background(3, 1), null);

  sheet.getRange(4, 2).setValue(env.date(2026, 11, 2));
  env.context.onEdit({ range: sheet.getRange(4, 2) });
  assert.equal(sheet.background(4, 1), null);
});

test('onEdit does not touch sheets that are not months', () => {
  const env = setup();
  const categories = env.ss.getSheetByName('Categorias');
  env.context.onEdit({ range: categories.getRange(3, 1) });
  assert.equal(categories.background(3, 1), null);
});

test('generateApiKey saves a long key and shows it', () => {
  const env = setup();
  env.context.generateApiKey();
  assert.match(env.properties.API_KEY, /^[0-9a-f]{64}$/);
  assert.ok(env.ui.alerts[0].includes(env.properties.API_KEY));
  assert.equal(env.call('ping', {}, env.properties.API_KEY).ok, true);
});
