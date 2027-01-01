from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "assets"
ASSETS.mkdir(parents=True, exist_ok=True)
SIZE = 512

# Smooth blue-to-violet app background.
base = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
pixels = base.load()
for y in range(SIZE):
    for x in range(SIZE):
        t = min(1.0, max(0.0, (x * 0.58 + y * 0.42) / (SIZE - 1)))
        pixels[x, y] = (
            int(21 + 47 * t),
            int(82 + 28 * (1 - t)),
            int(205 + 38 * t),
            255,
        )

mask = Image.new("L", (SIZE, SIZE), 0)
ImageDraw.Draw(mask).rounded_rectangle((20, 20, 492, 492), radius=118, fill=255)
shadow = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
shadow_mask = Image.new("L", (SIZE, SIZE), 0)
ImageDraw.Draw(shadow_mask).rounded_rectangle((25, 30, 487, 497), radius=120, fill=150)
shadow.putalpha(shadow_mask.filter(ImageFilter.GaussianBlur(24)))
canvas = Image.alpha_composite(shadow, Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0)))
base.putalpha(mask)
canvas = Image.alpha_composite(canvas, base)

# White chat bubble and tail.
bubble = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
draw = ImageDraw.Draw(bubble)
draw.rounded_rectangle((94, 132, 418, 358), radius=74, fill=(255, 255, 255, 248))
draw.polygon([(158, 330), (115, 417), (238, 350)], fill=(255, 255, 255, 248))
for cx in (190, 256, 322):
    draw.ellipse((cx - 15, 230 - 15, cx + 15, 230 + 15), fill=(37, 105, 228, 255))
canvas = Image.alpha_composite(canvas, bubble)
canvas = canvas.resize((256, 256), Image.Resampling.LANCZOS)
canvas.save(ASSETS / "icon.png", format="PNG", optimize=True)
canvas.save(ASSETS / "icon.ico", format="ICO", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
print("Generated assets/icon.png and assets/icon.ico")
