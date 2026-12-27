/* ---------- the language ---------- */
// The Romanian words stand in the code and are also the keys of the other language, see maghiara.js.
// What is kept in the data (kinds of work, documents, names of facts) stays Romanian and is translated only when it is shown.
const LANGS = { ro: "Română", hu: "Magyar" };
const CALENDAR = {
  ro: {
    M: ["ian", "feb", "mar", "apr", "mai", "iun", "iul", "aug", "sept", "oct", "nov", "dec"],
    FULLM: ["Ianuarie", "Februarie", "Martie", "Aprilie", "Mai", "Iunie", "Iulie", "August", "Septembrie", "Octombrie", "Noiembrie", "Decembrie"],
    DAYS: ["duminică", "luni", "marți", "miercuri", "joi", "vineri", "sâmbătă"],
  },
  hu: {
    M: ["jan.", "febr.", "márc.", "ápr.", "máj.", "jún.", "júl.", "aug.", "szept.", "okt.", "nov.", "dec."],
    FULLM: ["Január", "Február", "Március", "Április", "Május", "Június", "Július", "Augusztus", "Szeptember", "Október", "November", "December"],
    DAYS: ["vasárnap", "hétfő", "kedd", "szerda", "csütörtök", "péntek", "szombat"],
  },
};
let lang, M, FULLM, DAYS;
function speak(l) {
  lang = LANGS[l] ? l : "ro";
  ({ M, FULLM, DAYS } = CALENDAR[lang]);
  document.documentElement.lang = lang;
  window.Telefon.language?.(lang); // the notifications and the phone's own messages use the same language
}
// The language is asked for once, on the first page; until then the phone's own is used.
let picked = true;
speak(
  (() => {
    try {
      const l = localStorage.getItem("limba");
      picked = !!l;
      return l;
    } catch {
      return ""; // storage is off, so an answer could not be kept
    }
  })() || navigator.language.slice(0, 2),
);
function pickLang(l) {
  picked = true;
  try {
    localStorage.setItem("limba", l);
  } catch {
    /* kept for this visit only */
  }
  speak(l);
}
// {0}, {1} in the text are the places of the values.
const tr = (s, ...v) => ((lang === "hu" && HU[s]) || s).replace(/\{(\d)\}/g, (_, i) => v[i]);
// Fuel and colour, as the app writes them from the certificate; what the person wrote otherwise stays as it is.
const trFact = (v) =>
  v
    .split(", ")
    .map((x) => {
      const big = x.charAt(0).toUpperCase() + x.slice(1),
        y = tr(big);
      return y === big ? x : x === big ? y : y.toLowerCase();
    })
    .join(", ");
