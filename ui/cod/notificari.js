/* ---------- notifications: each document, and the periodic service, has its own ---------- */
const HOUR = 9; // when the phone looks at the list, see Reminders.java
// The ready-made choices: name, what it means, how the row says it, and the days before the end.
const BELLS = {
  timp: ["Din timp", "Cu 30, 7 și 1 zi înainte, plus ultima zi", "Te anunț din timp", [30, 7, 1, 0]],
  scurt: ["Din scurt", "Cu 7 și 1 zi înainte, plus ultima zi", "Te anunț din scurt", [7, 1, 0]],
  una: ["O singură dată", "Cu 7 zile înainte", "Te anunț o singură dată", [7]],
  fara: ["Fără notificări", "Vezi zilele rămase doar în aplicație", "Fără notificări", []],
};
// "Din timp" until the person chooses otherwise. Version 1.7 kept an object with a first day and a count.
const bellOf = ({ bell: b }) =>
  BELLS[b] ? b : !b ? "timp" : !b.on ? "fara" : b.times === 1 && !b.day ? "una" : b.before >= 14 ? "timp" : "scurt";
const bellDays = (x) => BELLS[bellOf(x)][3];
// Messages whose day has passed are not sent late after a date or a choice is saved.
const bellFrom = () => isoOf(at(new Date().getHours() < HOUR ? 0 : 1));
const bellRow = (x, id) =>
  `<button type="button" class="bell9 press" data-bell="${id}">${ic("bell")}<span>${tr(BELLS[bellOf(x)][2])}</span>${ic("next")}</button>`;
// What a row of the list or the Service page points to: the thing that carries the choice, its name and the days left.
const bellAt = (id) => {
  const c = cars[k];
  return id === "rev" ? { x: c, name: tr("revizie"), left: due(c).left } : { x: c.docs[id], name: tr(DOCS[id]), left: c.docs[id].left };
};
function bellSheet(id) {
  const { x, name, left } = bellAt(id),
    late = left - 7 < daysTo(bellFrom()); // the only message of "una" would have come already
  sheet(
    tr("Notificări {0}", name),
    `<div class="set9 ${id === "rev" ? "rev" : ""}" role="radiogroup" aria-labelledby="st">${Object.entries(BELLS)
      .map(
        ([n, [title, what]]) =>
          `<button type="button" role="radio" aria-checked="${n === bellOf(x)}" data-ring="${n}" data-of="${id}"><span>${tr(title)}<em>${tr(what)}${n === "una" && late ? tr(id === "rev" ? ", de la următoarea revizie" : ", de la următoarea reînnoire") : ""}</em></span><i>${ic("check")}</i></button>`,
      )
      .join(
        "",
      )}</div><div class="allow9" hidden><p>${tr("Notificările Pistonel sunt oprite în telefon.")}</p><button type="button" class="press" data-allow>${tr("Pornește-le")}</button></div>`,
  );
  bellAllowed();
}
// Also called when the person comes back from the phone's settings.
function bellAllowed() {
  const line = $(".allow9", sh);
  if (line) line.hidden = tel.canNotify?.() ?? true;
}
// One tap chooses and closes.
function ring(name, b) {
  const { x } = bellAt(b.dataset.of);
  for (const o of b.parentNode.children) o.setAttribute("aria-checked", o === b);
  x.bell = name;
  x.from = bellFrom();
  buzz(10);
  if (bellDays(x).length) tel.askNotify();
  setTimeout(() => {
    if (b.isConnected) shut();
    refresh();
  }, 320);
}
