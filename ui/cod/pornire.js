window.pistonel = {
  top: window.cut, // the height of the camera cutout
  // The phone's back button: closes what is on top, one thing at a time.
  back() {
    if (guide.on) guide.stop();
    else if (site.c) siteEnd();
    else if (pool) shutYears();
    else if (!sh.inert) shut();
    else if (k >= 0 || setup) acts.back();
    else return false;
    return true;
  },
  resume() {
    if (example) return;
    newDay();
    shine(500);
    opened();
    bellAllowed(); // back from the phone's settings
  },
  site: siteEvent,
  fresh: freshEvent,
  night(on) {
    let s;
    try {
      s = localStorage.getItem("tema");
    } catch {
      /* storage is off */
    }
    if (!s) skinTo(on);
  },
  copied(q) {
    if (q.act === "export" && q.ok && me) {
      me.last = new Date();
      dirty = false;
      persist();
      if (setup) $(".copy9").innerHTML = copyBox();
    }
    if (q.act === "import" && q.ok) {
      try {
        readBack();
        broken = false;
      } catch (e) {
        console.error("copy", e); // it is a copy, but what is in it cannot be used: nothing is written over it
        broken = true;
        cars = [];
        driver = [];
        q.ok = false;
      }
      me = { last: new Date() };
      dirty = false;
      setup = false;
      k = -1;
      view = "";
      an = 0;
      shut();
      draw(true);
      persist();
      buzz(14);
    }
    setTimeout(
      () =>
        sheet(
          q.ok ? (q.act === "import" ? tr("Copia e pusă") : tr("Copia e salvată")) : tr("Nu a mers"),
          `<p class="hint">${q.ok ? (q.act === "import" ? tr("Ai din nou {0}, cu tot cu documente.", count2(cars.length, "mașină", "mașini")) : tr("Ține fișierul într-un loc sigur. Cu „Adu o copie” îți pui datele înapoi.")) : q.act === "import" ? tr("Fișierul ales nu e o copie făcută de Pistonel.") : tr("Fișierul nu a putut fi scris. Alege alt loc.")}</p>`,
        ),
      350,
    );
  },
};
try {
  readBack();
} catch (e) {
  console.error("data", e);
  broken = true;
  cars = [];
  driver = [];
  me = { last: null };
}
if (cars.length || driver.length) sweep();
window.Telefon.bars(night());
draw();
opened();
if (broken)
  sheet(
    tr("Nu am putut citi datele"),
    `<p class="hint">${tr("Fișierul cu datele tale e pe telefon, dar nu s-a deschis. Nu scriu nimic peste el. Închide aplicația și deschide-o din nou.")}</p>`,
  );
