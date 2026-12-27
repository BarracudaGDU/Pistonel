"""The two cards among the pictures of papers, permis.webp and buletin.webp. No real document is copied, only the kind of card."""
import pathlib
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = pathlib.Path(__file__).parent / "picto"
W, H, S = 1000, 630, 1300  # the card, and the square it lies in
FONT = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"
GREY, INK = (124, 128, 142), (58, 62, 76)


def ground(a, b):
    ramp = Image.linear_gradient("L").rotate(90).resize((W, H))
    return Image.composite(Image.new("RGB", (W, H), b), Image.new("RGB", (W, H), a), ramp)


def line(d, x, y, w, c=GREY, h=16):
    d.rounded_rectangle((x, y, x + w, y + h), h // 2, fill=c)


def face(im, x, y, w, h, back, front):
    p = Image.new("RGB", (w, h), back)
    d = ImageDraw.Draw(p)
    d.ellipse((w * .28, h * .16, w * .72, h * .6), fill=front)
    d.ellipse((w * .08, h * .66, w * .92, h * 1.5), fill=front)
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, w - 1, h - 1), 18, fill=255)
    im.paste(p, (x, y), m)


def permis():
    im = ground((250, 222, 228), (243, 196, 208))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((44, 40, 164, 124), 12, fill=(46, 84, 172))
    d.text((104, 82), "RO", "white", ImageFont.truetype(FONT, 50), anchor="mm")
    d.text((196, 82), "PERMIS", (112, 34, 62), ImageFont.truetype(FONT, 66), anchor="lm")
    face(im, 44, 170, 270, 340, (232, 226, 232), (138, 130, 146))
    for i, w in enumerate((400, 310, 470, 350, 260)):
        y = 178 + i * 72
        d.text((360, y + 14), f"{i + 1}.", (150, 62, 92), ImageFont.truetype(FONT, 36), anchor="lm")
        line(d, 420, y + 2, w, INK, 24)
    d.line((60, 570, 110, 540, 145, 585, 190, 545, 270, 572), fill=(40, 56, 120), width=8, joint="curve")
    line(d, 420, 556, 200, (176, 92, 120), 26)
    return im


def buletin():
    im = ground((226, 238, 246), (196, 218, 236))
    d = ImageDraw.Draw(im)
    d.text((44, 76), "BULETIN", (28, 62, 108), ImageFont.truetype(FONT, 66), anchor="lm")
    for i, c in enumerate(((44, 82, 168), (240, 202, 74), (198, 54, 62))):
        d.rectangle((838 + i * 40, 48, 878 + i * 40, 106), fill=c)
    face(im, 44, 140, 260, 320, (236, 240, 244), (122, 138, 156))
    for i, w in enumerate((330, 440, 280, 380)):
        y = 146 + i * 80
        line(d, 350, y, 130)
        line(d, 350, y + 28, w, INK, 24)
    d.rectangle((0, 494, W, H), fill=(246, 249, 251))
    for y in (524, 574):
        for x in range(44, 950, 38):
            line(d, x, y, 24, (92, 100, 114), 22)
    return im


for name, make in (("permis", permis), ("buletin", buletin)):
    mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, W - 1, H - 1), 48, fill=255)
    x, y = (S - W) // 2 + 20, (S - H) // 2 - 10
    shade = Image.new("L", (S, S), 0)
    shade.paste(150, (x - 26, y + 22), mask)  # the light comes from the right, as on the other papers
    shade = shade.filter(ImageFilter.GaussianBlur(20))
    out = Image.new("RGBA", (S, S), (24, 30, 40, 0))
    out.putalpha(shade)
    card = make().convert("RGBA")
    card.putalpha(mask)
    out.alpha_composite(card, (x, y))
    out = out.crop((110, 110, S - 110, S - 110)).resize((260, 260), Image.LANCZOS)
    out.save(OUT / f"{name}.webp", quality=88, method=6, alpha_quality=90)
