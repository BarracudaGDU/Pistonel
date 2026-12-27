// node site.js [--script file.js] chrome [chrome ...]: the script of the official sites, on imitated pages, in the browser engines given.
// Old engines, such as an Android 8 or 10 phone may still have, are in npm: chrome-aws-lambda 64.0.3264 to 8.0.2 (Chromium 64 to 90).
const { spawn } = require("child_process"), fs = require("fs"), http = require("http"), os = require("os"), path = require("path");
const args = process.argv.slice(2);
const script = args[0] === "--script" ? args.splice(0, 2)[1] : path.join(__dirname, "../android/assets/site/completare.js");
const probe = fs.readFileSync(script, "utf8"), wait = (ms) => new Promise((r) => setTimeout(r, ms));
const CAR = { plate: "B123XYZ", vin: "WVWZZZ1KZAW000001", civ: "A-123456", cert: "Z00123456X" };
const data = (...k) => k.map((x) => [x, CAR[x]]);
const CASES = [
  { page: "etoll", ask: { data: data("plate", "vin", "cert") }, ok: (a) => a.form && a.filled === 3 && a.cert === CAR.cert, then: "go.click()", text: /19\.08\.2027/ },
  { page: "home", ask: { data: data("plate", "vin"), go: "polite-rca" }, ok: (a) => a.went, first: true, at: /polite-rca/ },
  { page: "rca", ask: { data: data("plate", "vin"), one: false }, ok: (a) => a.filled >= 1, then: "go.click()", text: /30\.12\.2027/, value: ["SerieNumar.value", CAR.plate] },
  { page: "rar", ask: { data: data("vin", "civ"), one: true }, ok: (a) => a.form && a.filled === 1, then: "window[0].go.click()", text: /18\.05\.2027/ },
  { page: "nu", ask: { data: data("plate") }, ok: (a) => !a.form && /Acces nepermis/.test(a.text) },
  { page: "straniu", ask: { put: "ABC" }, ok: (a) => a.put, value: ["u1.value", "ABC"] },
];

const server = http.createServer((q, r) => {
  const name = q.url.slice(1).replace("polite-rca", "rca");
  const file = path.join(__dirname, "site", path.basename(name) + ".html");
  r.writeHead(fs.existsSync(file) ? 200 : 404, { "content-type": "text/html; charset=utf-8" });
  r.end(fs.existsSync(file) ? fs.readFileSync(file) : "");
});

async function engine(chrome, port) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "site-"));
  const run = spawn(chrome, ["--headless", "--no-sandbox", "--disable-gpu", "--single-process", "--no-zygote", "--no-proxy-server", "--user-data-dir=" + dir, "--remote-debugging-port=0", "about:blank"], { env: { ...process.env, LD_LIBRARY_PATH: path.join(path.dirname(chrome), "aws/lib") } });
  let bad = 0, version = "?";
  try {
    const at = await new Promise((ok, no) => {
      let log = "";
      run.stderr.on("data", (d) => { log += d; const m = log.match(/127\.0\.0\.1:\d+/); if (m) ok(m[0]); });
      run.on("exit", () => no(new Error("nu pornește")));
      setTimeout(() => no(new Error("nu răspunde")), 15000);
    });
    const get = (u) => new Promise((ok) => http.get(`http://${at}${u}`, (r) => { let s = ""; r.on("data", (d) => (s += d)); r.on("end", () => ok(JSON.parse(s))); }));
    version = (await get("/json/version")).Browser;
    const ws = new WebSocket((await get("/json")).find((x) => x.type === "page").webSocketDebuggerUrl), open = new Map();
    await new Promise((ok) => (ws.onopen = ok));
    let n = 0;
    ws.onmessage = (m) => { const o = JSON.parse(m.data); if (open.has(o.id)) open.get(o.id)(o.result); };
    const say = (method, params) => new Promise((ok) => { open.set(++n, ok); ws.send(JSON.stringify({ id: n, method, params })); });
    const run1 = async (expression) => { const r = await say("Runtime.evaluate", { expression, returnByValue: true }); return r.exceptionDetails ? new Error((r.exceptionDetails.exception || {}).description || "eroare") : r.result.value; };
    for (const c of CASES) {
      await say("Page.navigate", { url: `http://127.0.0.1:${port}/${c.page}` });
      await wait(300);
      let answer, why = "";
      for (let i = 0; i < (c.first ? 1 : 5); i++) {
        answer = await run1(`(${probe})(${JSON.stringify({ data: [], one: false, go: "", ...c.ask })})`);
        if (answer instanceof Error || c.ask.put) break;
        if (!c.first) await wait(400);
      }
      if (answer instanceof Error || !answer) why = String(answer).split("\n")[0];
      else if (!c.ok(JSON.parse(answer))) why = "răspuns: " + answer.slice(0, 160);
      if (!why && c.value) { const v = await run1(c.value[0]); if (v !== c.value[1]) why = "în câmp: " + v; }
      if (!why && c.at) { await wait(400); const u = await run1("location.href"); if (!c.at.test(u)) why = "a rămas la " + u; }
      if (!why && c.then) {
        await run1(c.then);
        await wait(100);
        const t = JSON.parse(await run1(`(${probe})(${JSON.stringify({ data: [], one: false, go: "" })})`)).text;
        if (!c.text.test(t)) why = "după căutare: " + t.slice(0, 120);
      }
      if (why) { bad++; console.log(`  ${version} ${c.page}: ${why}`); }
    }
    ws.close();
  } finally {
    run.kill("SIGKILL");
  }
  console.log(`${bad ? "GREȘIT" : "OK"} ${version}: ${CASES.length - bad} din ${CASES.length}`);
  return bad;
}

server.listen(0, "127.0.0.1", async () => {
  const bad = await Promise.all(args.map((c) => engine(c, server.address().port).catch((e) => (console.log(`GREȘIT ${c}: ${e.message}`), 1))));
  process.exit(bad.some(Boolean) ? 1 : 0);
});
