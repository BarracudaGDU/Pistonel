/* ---------- the language ---------- */
// The Romanian words stand in the code and are also the keys of the other languages, see maghiara.js and engleza.js.
// What is kept in the data (kinds of work, documents, names of facts) stays Romanian and is translated only when it is shown.
const LANGS = { ro: "Română", hu: "Magyar", en: "English" };
const WORDS = { hu: HU, en: EN };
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
  en: {
    M: ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sept", "Oct", "Nov", "Dec"],
    FULLM: ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"],
    DAYS: ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"],
  },
};
let lang, M, FULLM, DAYS;
function speak(l) {
  lang = LANGS[l] ? l : "ro";
  ({ M, FULLM, DAYS } = CALENDAR[lang]);
  document.documentElement.lang = lang;
  window.Telefon.language?.(lang); // the notifications and the phone's own messages use the same language
}
// The phone's own language, for as long as nothing else is picked in the settings; Romanian if it is none of these.
speak(
  (() => {
    try {
      return localStorage.getItem("limba");
    } catch {
      return ""; // storage is off
    }
  })() || navigator.languages.map((l) => l.slice(0, 2)).find((l) => LANGS[l]),
);
function pickLang(l) {
  try {
    localStorage.setItem("limba", l);
  } catch {
    /* kept for this visit only */
  }
  speak(l);
}
// {0}, {1} in the text are the places of the values.
const tr = (s, ...v) => (WORDS[lang]?.[s] || s).replace(/\{(\d)\}/g, (_, i) => v[i]);
// Fuel and colour, as the app writes them from the certificate; what the person wrote otherwise stays as it is.
const trFact = (v) =>
  v
    .split(", ")
    .map((x) => {
      const big = x.charAt(0).toUpperCase() + x.slice(1),
        y = tr(big);
      // 1.461 cm³ would read as one and a half in English
      if (lang === "en" && /^\d\.\d{3} cm³$/.test(x)) return x.replace(".", ",");
      return y === big ? x : x === big ? y : y.toLowerCase();
    })
    .join(", ");
