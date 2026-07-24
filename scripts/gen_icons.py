from PIL import Image
import os

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
src_path = os.path.join(root, "Screenbuddy.png")
res = os.path.join(root, "app", "src", "main", "res")

src = Image.open(src_path).convert("RGBA")

# Standard launcher icon (legacy, square) sizes per density
legacy_sizes = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}

for folder, size in legacy_sizes.items():
    out_dir = os.path.join(res, folder)
    os.makedirs(out_dir, exist_ok=True)
    resized = src.resize((size, size), Image.LANCZOS)
    resized.save(os.path.join(out_dir, "ic_launcher.png"))
    resized.save(os.path.join(out_dir, "ic_launcher_round.png"))

# Adaptive icon foreground: source image scaled to fit within the safe zone
# (66% of the 108dp canvas) centered on a transparent 108dp canvas, per density.
adaptive_sizes = {
    "mipmap-mdpi": 108,
    "mipmap-hdpi": 162,
    "mipmap-xhdpi": 216,
    "mipmap-xxhdpi": 324,
    "mipmap-xxxhdpi": 432,
}

for folder, canvas_size in adaptive_sizes.items():
    out_dir = os.path.join(res, folder)
    os.makedirs(out_dir, exist_ok=True)
    fg_size = int(canvas_size * 0.72)
    fg = src.resize((fg_size, fg_size), Image.LANCZOS)
    canvas = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    offset = ((canvas_size - fg_size) // 2, (canvas_size - fg_size) // 2)
    canvas.paste(fg, offset, fg)
    canvas.save(os.path.join(out_dir, "ic_launcher_foreground.png"))

# Play Store / hi-res icon
hi_res = src.resize((512, 512), Image.LANCZOS)
os.makedirs(os.path.join(root, "app", "src", "main", "ic_launcher-playstore"), exist_ok=True)
hi_res.save(os.path.join(root, "app", "src", "main", "ic_launcher-playstore", "ic_launcher-playstore.png"))

print("Icon generation complete")
