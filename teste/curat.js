// Takes out of the stylesheets what cannot have any effect: classes nothing writes, declarations beaten by a later rule
// with the same selector, keyframes nobody plays. node curat.js [write]
const c = require('css-tree'), fs = require('fs'), U = '/home/claude/ap/ui/', F = ['baza', 'istoric', 'acte', 'aplicatie', 'noapte', 'lumini', 'zi', 'ghid'];
const js = fs.readdirSync(U + 'cod').map(f => fs.readFileSync(U + 'cod/' + f, 'utf8')).join('\n') + fs.readFileSync(U + 'sursa.html', 'utf8');
const words = new Set(js.match(/[\w-]+/g)); for (const w of 'busy calm clip clock code9 dive fuel key last nb-text one one9 r rest run sum sync tile until when'.split(' ')) words.delete(w); const LOST = /^\.slab( section| header \+)? \.(work|row|later|split|more)|^\.slab\.acte/;
const KEEP = new Set(['n1', 'c-cheie', 'c-aparat']);
const T = {}; const trees = F.map(f => c.parse(T[f] = fs.readFileSync(U + 'stil/' + f + '.css', 'utf8'), { parseCustomProperty: false, positions: true }));
const kill = F.map(() => []), hit = (i, n) => kill[i].push([n.loc.start.offset, n.loc.end.offset]);
var norm = s => c.generate(s);
const touched = new Set(); const stats = { selectors: 0, rules: 0, decls: 0, frames: 0 }, gone = new Set();
// 1. selectors that ask for a class nothing writes. Inside :not() a class that never exists is only noise, so the selector stays.
const dead = sel => { let d = LOST.test(norm(sel)), inNot = 0; c.walk(sel, { enter(n) { if (n.type === 'PseudoClassSelector' && /^(not|is|where|has)$/.test(n.name)) inNot++; if (!inNot && n.type === 'ClassSelector' && !words.has(n.name) && !KEEP.has(n.name)) { d = true; gone.add(n.name); } }, leave(n) { if (n.type === 'PseudoClassSelector' && /^(not|is|where|has)$/.test(n.name)) inNot--; } }); return d; };
for (const t of trees) c.walk(t, { visit: 'Rule', enter(r, item, list) { const f = trees.indexOf(t); if (r.prelude.type !== 'SelectorList' || this.atrule?.name === 'keyframes') return; r.prelude.children.forEach((s, i, l) => { if (dead(s)) { l.remove(i); stats.selectors++; touched.add(r); } }); if (r.prelude.children.isEmpty) { list.remove(item); stats.rules++; hit(f, r); touched.delete(r); } } });
// 2. declarations beaten later. A shorthand also beats its longhands.
const COVER = { background: ['background-color', 'background-image', 'background-position', 'background-size', 'background-repeat'], border: ['border-color', 'border-width', 'border-style', 'border-top', 'border-bottom', 'border-left', 'border-right'], padding: ['padding-top', 'padding-right', 'padding-bottom', 'padding-left'], margin: ['margin-top', 'margin-right', 'margin-bottom', 'margin-left'], inset: ['top', 'left', 'right', 'bottom'], font: ['font-size', 'font-weight', 'line-height'], transition: [], animation: ['animation-delay', 'animation-name', 'animation-duration'] };
const list = []; // every declaration in order, with its context and selectors
trees.forEach((t, f) => c.walk(t, { visit: 'Rule', enter(r) { if (r.prelude.type !== 'SelectorList' || this.atrule?.name === 'keyframes') return; const ctx = this.atrule ? this.atrule.name + ' ' + norm(this.atrule.prelude) : '', sels = r.prelude.children.toArray().map(norm); r.block.children.forEach((d, item, l) => { if (d.type === 'Declaration') list.push({ ctx, sels, d, item, l, f }); }); } }));
const later = new Map(); // "ctx|selector|prop" -> important?
for (let i = list.length - 1; i >= 0; i--) {
  const { ctx, sels, d, item, l, f } = list[i], v = norm(d.value), special = /round\(|dvh|env\(|-webkit-/.test(v);
  const beaten = sels.every(s => { const k = later.get(`${ctx}|${s}|${d.property}`); return k !== undefined && (k || !d.important); });
  if (beaten) { l.remove(item); hit(f, d); stats.decls++; continue; }
  if (special) continue;
  for (const s of sels) for (const p of [d.property, ...(COVER[d.property] || [])]) { const k = `${ctx}|${s}|${p}`; later.set(k, !!d.important || !!later.get(k)); }
}
// 3. empty rules and unused keyframes
const all = () => trees.map(norm).join('\n');
trees.forEach((t, f) => c.walk(t, { visit: 'Rule', leave(r, item, l) { if (r.block.children.isEmpty) { l.remove(item); hit(f, r); touched.delete(r); stats.rules++; } } }));
const text = all().replace(/@keyframes [\w-]+/g, '') + js;
trees.forEach((t, f) => c.walk(t, { visit: 'Atrule', enter(a, item, l) { if (a.name === 'keyframes' && !new RegExp('\\b' + norm(a.prelude) + '\\b').test(text)) { l.remove(item); stats.frames++; hit(f, a); } else if (a.name === 'media' && a.block.children.isEmpty) { l.remove(item); hit(f, a); } } }));
console.log(stats, [...gone].sort().join(' '));
// The text keeps its comments: only the found places are cut out of it.
if (process.argv[2] === 'write') F.forEach((f, i) => {
  const jobs = kill[i].map(([a, b]) => [a, b, '']); trees[i] && touched.forEach(r => { if (!c.find(trees[i], n => n === r)) return; jobs.push([r.prelude.loc.start.offset, r.prelude.loc.end.offset, r.prelude.children.toArray().map(norm).join(', ')]); });
  jobs.sort((x, y) => x[0] - y[0] || y[1] - x[1]); let out = '', at = 0; for (const [a, b, t] of jobs) { if (a < at) continue; out += T[f].slice(at, a) + t; at = b; if (!t && T[f][at] === ';') at++; } out += T[f].slice(at);
  fs.writeFileSync(U + 'stil/' + f + '.css', out);
});
