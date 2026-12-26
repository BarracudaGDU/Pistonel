"""Gives every colour written in the stylesheets a night twin, chosen by what the colour does (surface, text, line, shadow).
The page keeps one set of rules; only the values behind them change when <html> has the class "night"."""
import colorsys, re
COLOR = re.compile(r"#[0-9a-fA-F]{3,6}\b|rgba?\(\s*\d+[^()]*\)")
PAGE = {(236, 238, 242), (234, 237, 241), (231, 234, 238)}                       # the page itself
DAY = "#d9dee7"                                                                 # the page by day, a step darker than it was drawn
WARM = {(26, 10, 2), (28, 10, 2), (31, 12, 2)}                                    # ink on orange, stays
SURF = [(1.0, (52, 67, 63)), (.95, (62, 78, 74)), (.90, (72, 89, 84)), (.80, (85, 102, 98)), (.60, (110, 127, 123))]
EDGE = [(1.0, (104, 122, 117)), (.94, (68, 84, 80)), (.86, (76, 93, 89)), (.70, (96, 114, 109)), (.50, (120, 137, 132))]
STEEL = {"#7f8896 0%, #dfe4eb 22%, #ffffff 34%, #a4adba 58%, #e6eaf0 78%, #6f7887 100%": "#849a93 0%, #4a5d58 22%, #8fa59e 34%, #526660 58%, #455752 78%, #71867f 100%",
         "#aab2be, #eef1f5 40%, #b4bcc8 70%, #8c95a3": "#71867f, #485a55 40%, #647871 70%, #526660"}
STEEL["#7f8896 0%, #dfe4eb 22%, #fff 34%, #a4adba 58%, #e6eaf0 78%, #6f7887 100%"] = next(iter(STEEL.values()))

def parse(t):
    if t[0] == "#":
        h = t[1:]; h = "".join(c * 2 for c in h) if len(h) == 3 else h
        return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)), 1.0
    v = [float(x) for x in re.findall(r"[\d.]+", t)]
    return tuple(int(x) for x in v[:3]), v[3] if len(v) > 3 else 1.0
def out(c, a): return "#%02x%02x%02x" % tuple(round(x) for x in c) if a >= 1 else f"rgba({', '.join(str(round(x)) for x in c)}, {round(a, 3)})"
def ramp(r, l):
    for (l1, c1), (l0, c0) in zip(r, r[1:]):
        if l >= l0: k = (l - l0) / (l1 - l0); return tuple(a * k + b * (1 - k) for a, b in zip(c1, c0))
    return r[-1][1]
def hsl(c): h, l, s = colorsys.rgb_to_hls(*[x / 255 for x in c]); return h, s, l
def rgb(h, s, l): return tuple(x * 255 for x in colorsys.hls_to_rgb(h, l, s))

def twin(t, role, body):
    c, a = parse(t); h, s, l = hsl(c); chroma = (max(c) - min(c)) / 255; white = "color: #fff" in body
    if c in WARM: return t
    if role == "shadow":
        if min(c) > 235: return out((255, 255, 255), .07 if a > .6 else a * .22)
        if a == 1: return out(ramp(EDGE, l), 1)
        if c == (190, 74, 14): return t
        return out((0, 0, 0), min(.5, a * 2.2))
    if role == "surface":
        if c in PAGE: return out((43, 57, 54), a)
        if a < 1: return out((255, 255, 255), a) if max(c) < 90 else t
        if chroma < .13 and l > .55: return out(ramp(SURF, l), a)
        if chroma < .13: return out(tuple(x + 26 for x in c), a) if white or l > .3 else "#cfe3d6"   # a button is raised, a filled bar turns light
        if l > .82: return out(rgb(h, min(s, .30), .20 + (1 - l) * .6), a)
        return t
    if role == "line":
        if a < 1: return t
        return out(ramp(EDGE, l), a) if chroma < .13 else out(rgb(h, min(s, .32), .36), a) if l > .7 else t
    # text and drawn lines
    if min(c) > 215: return t
    if chroma < .16: return out(ramp([(1.0, (126, 141, 136)), (.62, (150, 164, 159)), (.36, (196, 207, 202)), (.22, (212, 221, 216)), (.0, (232, 238, 233))], l), a)
    if .02 < h < .12: return "#ff9c66"
    return out(rgb(h, min(s, .62), .76), a) if l < .5 else t

def role(prop):
    if prop in ("box-shadow", "text-shadow", "filter"): return "shadow"
    if prop.startswith("background"): return "surface"
    if prop.startswith(("border", "outline")): return "line"
    if prop in ("color", "fill", "stroke"): return "text"

def pair(css):
    css = re.sub(r"\s+", " ", re.sub(r"/\*.*?\*/", "", css, flags=re.S)).replace("( ", "(").replace(" )", ")")   # however the files are laid out
    names = {}
    def var(day, night):
        if day == night: return day
        return f"var({names.setdefault((day, night), f'--z{len(names)}')})"
    def rule(m):
        body = m[2]
        def decl(d):
            prop, val = d[1], d[2]
            r = "line" if prop == "--steel" else role(prop)
            if not r or ".nb-" in m[1] or ".finder" in m[1] or ".rings" in m[1]: return d[0]
            for a, b in STEEL.items():
                if a in val:
                    if (a, b) not in names: names[(a, b)] = f"--z{len(names)}"
                    val = val.replace(a, f"var({names[(a, b)]})")
            return f"{prop}: " + COLOR.sub(lambda x: var(x[0], twin(x[0], r, body)), val)
        return m[1] + "{" + re.sub(r"([\w-]+):\s*([^;{}]+)", decl, body) + "}"
    css = re.sub(r"([^{};]*)\{([^{}]*)\}", rule, css)
    pairs = [((DAY if e == "#2b3936" else re.sub(r"^rgba\([\d, ]+, ([\d.]+)\)$", r"rgba(217, 222, 231, \1)", dd) if e.startswith("rgba(43, 57, 54,") else dd, e), n) for (dd, e), n in names.items()]
    return css + "\n:root { " + " ".join(f"{n}: {d};" for (d, _), n in pairs) + " }\n:root.night { " + " ".join(f"{n}: {e};" for (_, e), n in pairs) + " }\n"
