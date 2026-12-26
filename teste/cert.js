// The certificate's number and the last day of a vignette, taken out of read text: node cert.js <ui folder>
const fs = require("fs"),
  ui = process.argv[2],
  talon = fs.readFileSync(ui + "/cod/telefon.js", "utf8"),
  site = fs.readFileSync(ui + "/cod/site.js", "utf8"),
  cut = (s, a, b) => s.slice(s.indexOf(a), b ? s.indexOf(b) : undefined);
const { certIn, endIn } = new Function(
  `const today = new Date(2026, 11, 26, 12), nr = String;
   ${cut(talon, "const dayOf", "const newId")}
   ${cut(talon, "const COUNTY", "let reader")}
   ${cut(site, "const MONTHS", "const siteBox")}
   return { certIn: typeof certIn === "function" ? certIn : () => "(missing)", endIn };`,
)();
let bad = 0;
const ck = (n, got, want) => {
  if (got !== want) bad++;
  console.log(got === want ? "ok  " : "FAIL", n, JSON.stringify(got), got === want ? "" : "wanted " + JSON.stringify(want));
};
// Invented numbers; the mistakes are those the reader makes on a real certificate.
ck("clean", certIn("Numărul certificatului: C00412378M"), "C00412378M");
ck("spaces, O for 0", certIn("C.3.3\nNumărul certificatului: CO 04 1 2 37 8M. „mc"), "C00412378M");
ck("T for 7, trailing line", certIn("C00412 3T8M_\n\nNumărul certificatului T C004123T8M__)"), "C00412378M");
ck("label misread, number whole", certIn("Români cois 800412378M___)—"), "B00412378M");
ck("a sign lost: not guessed", certIn("Numărul certificatului: C 0412378M_"), "");
ck("5 or 9, 1 or 0: not guessed", certIn("Numărul certificatului: C0 04 1 S37 8M\nNumărul certificatului CL0412378M"), "");
ck("chassis, type, approval, CIV are not it", certIn("E WVWZZZ1KZAW000001\nD.2 1K ABCDEFX0\nK E1*2001/116*0000*00\nX K123456\nA B 123 ABC"), "");
const none = new Set();
ck("one row: from and to", endIn("Data început Data sfârșit\n10.03.2026 00:00\t09.03.2027 23:59\tactivă", none), "2027-03-09");
ck("cells one under another", endIn("Data expirării\n10.03.2026\n00:00\n09.03.2027\n23:59\nB1AAA", none), "2027-03-09");
ck("headers, then words between the dates", endIn("Valabil de la\nPână la\n10.03.2026\nAutoturism\n09.03.2027\nactivă", none), "2027-03-09");
ck("bought ahead", endIn("Început valabilitate Sfârșit valabilitate\n10.01.2027 - 09.01.2028", none), "2028-01-09");
ck("all periods, newest first", endIn("Perioada de valabilitate\n10.03.2026 - 09.03.2027\n10.03.2025 - 09.03.2026", none), "2027-03-09");
ck("only an old one", endIn("Valabilă până la 09.03.2026", none), "2026-03-09");
ck("ITP: the next one, not the last", endIn("Ultima inspecție efectuată la 18.05.2025. Următoarea inspecție până la 18.05.2027", none), "2027-05-18");
process.exit(bad ? 1 : 0);
