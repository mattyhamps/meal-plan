// Checks the JavaScript build of the planner against the same golden files the Java tests use,
// so the app plans exactly the weeks the tests expect.
// Usage, after building it with ./mvnw package: node planner/src/test/js/check-planner.js
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '../../../..');
const built = path.join(root, 'app/src/planner/generated');
const text = file => fs.readFileSync(file, 'utf8');
const planner = require(path.join(built, 'planner.js'));
planner.load(text(path.join(built, 'meals.json')), text(path.join(built, 'prices.json')));

// Same rules as PlannerMatchesGoldenTest: numbers match within rounding; a missing field equals null.
function firstDifference(at, want, got) {
  if (want == null || got == null) return want == null && got == null ? null : `${at}: expected ${JSON.stringify(want)} but got ${JSON.stringify(got)}`;
  if (typeof want === 'number' && typeof got === 'number' && Math.abs(want - got) <= 1e-9 * Math.max(1, Math.abs(want))) return null;
  if (Array.isArray(want) !== Array.isArray(got)) return `${at}: one is a list and the other isn't`;
  if (Array.isArray(want) && want.length !== got.length) return `${at}: expected ${want.length} items but got ${got.length}`;
  if (typeof want === 'object' && typeof got === 'object') {
    for (const k of new Set([...Object.keys(want), ...Object.keys(got)])) {
      const d = firstDifference(`${at}.${k}`, want[k], got[k]);
      if (d) return d;
    }
    return null;
  }
  return want === got ? null : `${at}: expected ${JSON.stringify(want)} but got ${JSON.stringify(got)}`;
}

let failed = 0;
const files = { derive: 'derive', generate: 'generate', swaps: 'swaps', 'apply-swap': 'swap', move: 'move' };
for (const [file, method] of Object.entries(files)) {
  const cases = JSON.parse(text(path.join(root, `planner/src/test/resources/golden/${file}.json`)));
  const start = Date.now();
  const diffs = [];
  cases.forEach((c, i) => {
    const { expected, ...request } = c;
    const d = firstDifference('', expected, JSON.parse(planner[method](JSON.stringify(request))));
    if (d) diffs.push(`  case ${i}: ${d}`);
  });
  failed += diffs.length;
  console.log(`${file}: ${cases.length - diffs.length} of ${cases.length} match (${((Date.now() - start) / cases.length).toFixed(1)} ms each)`);
  if (diffs.length) console.log(diffs.slice(0, 5).join('\n'));
}
process.exit(failed ? 1 : 0);
