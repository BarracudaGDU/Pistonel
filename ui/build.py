"""Puts the page together: index.html is one file, with the fonts, the pictures, the styles and the code inside."""
import base64, json, pathlib, sys

HERE = pathlib.Path(__file__).parent
sys.path.insert(0, str(HERE))
from noapte import pair

# All the code runs in one scope, in this order.
CODE = [
    "maghiara", "engleza", "limba", "date-si-iconite", "miscare", "film", "calcule", "calendar",
    "ecrane", "istoric", "telefon", "notificari", "acte", "pagini",
    "panou", "versiune", "site", "formulare", "actiuni", "ghid", "pornire",
]
STYLES_PAIRED = ["baza", "istoric", "acte", "aplicatie"]  # each colour gets a night twin, see noapte.py
STYLES = ["noapte", "lumini", "zi", "ghid", "verde", "pastel", "donare", "setari", "versiune"]
FONTS = {"latin": "", "latin-ext": "unicode-range:U+0100-02BA,U+1E00-1E9F,U+2020-20CF;"}
MIME = {".jpg": "image/jpeg", ".webp": "image/webp", ".woff2": "font/woff2"}


def data(path):
    return f"data:{MIME[path.suffix]};base64," + base64.b64encode(path.read_bytes()).decode()


def pictures(folder, pattern="*.*"):
    return {p.stem: data(p) for p in sorted((HERE / folder).glob(pattern)) if p.suffix in MIME}


def read(folder, names, kind):
    return "".join((HERE / folder / f"{n}.{kind}").read_text() for n in names)


def fonts():
    return "".join(
        "@font-face{font-family:Geist;font-weight:200 800;"
        f"src:url({data(HERE / 'f' / f'geist-{name}-wght-normal.woff2')}) format('woff2');{rng}}}\n"
        for name, rng in FONTS.items())


images = {
    "parts": pictures("picto"),
    "films": {n: list(pictures("filme", f"{n}-*").values()) for n in ("cheie", "aparat")},
    "bench": {"layers": pictures("straturi"), "spots": json.loads((HERE / "straturi/loc.json").read_text()),
              "notebook": json.loads((HERE / "straturi/caiet.json").read_text())},
}
css = fonts() + pair(read("stil", STYLES_PAIRED, "css")) + read("stil", STYLES, "css")
code = '"use strict";\n{\nconst IMAGES = ' + json.dumps(images) + ";\n" + read("cod", CODE, "js") + "}"
page = (HERE / "sursa.html").read_text().replace("/*STYLES*/", css).replace("/*SCRIPT*/", code)
(HERE / "index.html").write_text(page)
