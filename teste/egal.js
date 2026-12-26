// Do two built pages style every selector the same way? node egal.js <old.html> <new.html>
const c = require('css-tree'), fs = require('fs');
const COVER = { background: 1, border: 1, padding: 1, margin: 1, inset: 1, font: 1, animation: 1 };
function load(p) {
  const h = fs.readFileSync(p, 'utf8'), css = h.slice(h.indexOf('<style>') + 7, h.indexOf('</style>')), t = c.parse(css, { parseCustomProperty: false }), day = {}, night = {}, rules = [];
  c.walk(t, { visit: 'Rule', enter(r) {
    const ctx = this.atrule ? this.atrule.name + ' ' + c.generate(this.atrule.prelude) : '';
    const sels = r.prelude.type === 'SelectorList' ? r.prelude.children.toArray().map(x => c.generate(x)) : [c.generate(r.prelude)];
    r.block.children.forEach(d => { if (d.type !== 'Declaration') return; const v = c.generate(d.value).trim() + (d.important ? '!' : ''); if (/^--z\d+$/.test(d.property)) { (sels[0] === ':root' ? day : night)[d.property] = v; return; } for (const s of sels) rules.push([ctx + '|' + s, d.property, v]); });
  } });
  const num = v => v.replace(/(\d*\.\d+)/g, x => String(+x)); const say = (v, m) => num(v.replace(/var\((--z\d+)\)/g, (_, n) => m[n])).toLowerCase(), out = new Map();
  for (const [k, prop, v] of rules) { if (!out.has(k)) out.set(k, new Map()); const m = out.get(k); if (COVER[prop]) for (const q of [...m.keys()]) if (q.startsWith(prop + '-') && !m.get(q).endsWith('!')) m.delete(q); if (m.get(prop)?.endsWith('!') && !v.endsWith('!')) continue; m.delete(prop); m.set(prop, say(v, day) + ' // ' + say(v, night)); }
  return out;
}
const a = load(process.argv[2]), b = load(process.argv[3]); let bad = 0, lost = [];
for (const [k, m] of b) { const o = a.get(k); if (!o) { bad++; console.log('NEW', k); continue; } for (const p of new Set([...m.keys(), ...o.keys()])) if (m.get(p) !== o.get(p)) { bad++; if (bad < 25) console.log(k, p, '\n   old', o.get(p), '\n   new', m.get(p)); } }
for (const k of a.keys()) if (!b.has(k)) lost.push(k);
console.log('selectors', a.size, '->', b.size, '| different', bad, '| gone', lost.length); if (process.argv[4]) console.log(lost.join('\n'));
