"""Export launcher and store assets from the checked-in iOS artwork."""
from argparse import ArgumentParser
from pathlib import Path

from PIL import Image, ImageChops, ImageCms, ImageDraw

DESIGN = Path(__file__).resolve().parent
RES = DESIGN.parent / "app/src/main/res"
SCALE = 4
LAYER = 108 * SCALE
VIEWPORT = 72 * SCALE
ARTWORK_DP = 88
PREVIEW_SIZES_DP = (92, 90, 88, 86, 84)
LANCZOS = Image.Resampling.LANCZOS
PROFILE = ImageCms.ImageCmsProfile(ImageCms.createProfile("sRGB")).tobytes()


def color_layer(original, artwork_dp):
    edge = artwork_dp * SCALE
    inset = (LAYER - edge) // 2
    image = original.resize((edge, edge), LANCZOS)
    layer = Image.new("RGB", (LAYER, LAYER))
    # Extend edge pixels into the parallax margin. The central viewport is
    # entirely inside the source artwork, including under either preview mask.
    for box, size, position in (
        ((0, 0, 1, edge), (inset, edge), (0, inset)),
        ((edge - 1, 0, edge, edge), (inset, edge), (inset + edge, inset)),
    ):
        layer.paste(image.crop(box).resize(size), position)
    layer.paste(image, (inset, inset))
    layer.paste(layer.crop((0, inset, LAYER, inset + 1)).resize((LAYER, inset)), (0, 0))
    layer.paste(layer.crop((0, inset + edge - 1, LAYER, inset + edge)).resize((LAYER, inset)), (0, inset + edge))
    return layer


def mono_layer(color):
    # The original's minimum RGB channel separates its white mark from the
    # saturated background. Use a short alpha ramp to retain antialiased edges.
    red, green, blue = color.split()
    alpha = ImageChops.darker(ImageChops.darker(red, green), blue)
    alpha = alpha.point(lambda channel: round(max(0, min(1, (channel - 82) / 60)) * 255))
    mono = Image.new("RGBA", color.size, "white")
    mono.putalpha(alpha)
    return mono


def masked(layer, size, round_icon, padding=0):
    inset = (LAYER - VIEWPORT) // 2
    center = layer.crop((inset, inset, LAYER - inset, LAYER - inset)).convert("RGBA")
    inner = VIEWPORT - padding * 2
    tile = Image.new("RGBA", (VIEWPORT, VIEWPORT))
    tile.paste(center.resize((inner, inner), LANCZOS), (padding, padding))
    mask = Image.new("L", tile.size)
    draw = ImageDraw.Draw(mask)
    box = (padding, padding, VIEWPORT - padding - 1, VIEWPORT - padding - 1)
    if round_icon:
        draw.ellipse(box, fill=255)
    else:
        draw.rounded_rectangle(box, radius=round(inner * 0.22), fill=255)
    tile.putalpha(ImageChops.multiply(tile.getchannel("A"), mask))
    return tile.resize((size, size), LANCZOS)


def comparison(destination, title, columns, size=192):
    column_width = max(96, size + 28)
    board = Image.new("RGB", (column_width * len(columns), size + 58), "#eef2f7")
    draw = ImageDraw.Draw(board)
    for index, (label, image) in enumerate(columns):
        x = index * column_width + (column_width - size) // 2
        draw.text((x, 14), label, fill="#172134")
        image = image.convert("RGBA").resize((size, size), LANCZOS)
        board.paste(image, (x, 40), image)
    board.save(destination / title, icc_profile=PROFILE)


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--preview-dir", type=Path, help="write inspection images outside runtime resources")
    parser.add_argument("--ios-reference", type=Path, help="optional current iOS 1024px icon for comparison")
    parser.add_argument("--write-play-icon", action="store_true", help="also regenerate the separate Play listing PNG")
    args = parser.parse_args()
    original = Image.open(DESIGN / "AppIcon-original.png").convert("RGB")
    color = color_layer(original, ARTWORK_DP)
    mono = mono_layer(color)
    drawables = RES / "drawable-xxxhdpi"
    drawables.mkdir(exist_ok=True)
    color.save(drawables / "ic_launcher_background.webp", lossless=True, method=6)
    mono.save(drawables / "ic_launcher_monochrome.webp", lossless=True, method=6)

    for density, size in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        for circle, name in ((False, "ic_launcher"), (True, "ic_launcher_round")):
            masked(color, size, circle, padding=10).save(
                RES / f"mipmap-{density}" / f"{name}.webp", lossless=True, method=6
            )

    store_path = DESIGN / "google-play-icon.png"
    if args.write_play_icon:
        store = original.resize((512, 512), LANCZOS).convert("RGBA")
        store.save(store_path, icc_profile=PROFILE, optimize=True)
    if args.preview_dir:
        args.preview_dir.mkdir(parents=True, exist_ok=True)
        theme = Image.new("RGBA", mono.size, "#174b54")
        theme.putalpha(mono.getchannel("A"))
        theme_tile = Image.new("RGBA", mono.size, "#cfe8e8")
        theme_tile.alpha_composite(theme)
        columns = [("iOS original (1254)", original)]
        if args.ios_reference:
            columns.append(("iOS current (1024)", Image.open(args.ios_reference)))
        columns.extend([
            ("Android circle", masked(color, 192, True)),
            ("Android rounded square", masked(color, 192, False)),
            ("Android themed preview", masked(theme_tile, 192, True)),
            ("Google Play (512)", Image.open(store_path)),
        ])
        comparison(args.preview_dir, "comparison.png", columns)
        layers = {dp: color_layer(original, dp) for dp in PREVIEW_SIZES_DP}
        for circle, shape in ((True, "circle"), (False, "rounded-square")):
            for size in (192, 48):
                comparison(args.preview_dir, f"{shape}-{size}px.png", [
                    (f"{dp} dp", masked(layer, size, circle)) for dp, layer in layers.items()
                ], size=size)
        comparison(args.preview_dir, "before-after.png", [
            (f"{dp} dp - {shape}", masked(layers[dp], 192, circle))
            for circle, shape in ((True, "circle"), (False, "rounded square"))
            for dp in (92, ARTWORK_DP)
        ])


if __name__ == "__main__":
    main()
