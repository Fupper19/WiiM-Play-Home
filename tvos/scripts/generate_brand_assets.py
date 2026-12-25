#!/usr/bin/env python3
"""Build a tvOS layered brand catalog from the existing Home Audio Player logo."""
from pathlib import Path
import json
from PIL import Image, ImageOps

root = Path(__file__).resolve().parents[1]
logo = Image.open(root.parent / "linux/home/wiim_logo.png").convert("RGBA")
# Trim transparent padding, keeping the original brand artwork.
bbox = logo.getbbox()
if bbox:
    logo = logo.crop(bbox)
catalog = root / "Assets.xcassets"
brand = catalog / "AppIcon.brandassets"
info = {"author": "xcode", "version": 1}

def contents(path, **data):
    path.mkdir(parents=True, exist_ok=True)
    (path / "Contents.json").write_text(json.dumps({"info": info, **data}, indent=2) + "\n")

def background(w, h):
    return Image.new("RGB", (w, h), "#102b2b")

def foreground(w, h):
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    mark = ImageOps.contain(logo, (int(w * .77), int(h * .78)), Image.Resampling.LANCZOS)
    im.alpha_composite(mark, ((w-mark.width)//2, (h-mark.height)//2))
    return im

def stack(name, w, h, scales):
    path = brand / (name + ".imagestack")
    layers = ["Front", "Back"]
    contents(path, layers=[{"filename": layer+".imagestacklayer"} for layer in layers])
    for layer in layers:
        folder = path / (layer+".imagestacklayer")
        contents(folder)
        images = folder / "Content.imageset"
        entries = [{"idiom":"tv", "filename":f"image-{scale}x.png", "scale":f"{scale}x"} for scale in scales]
        contents(images, images=entries)
        for scale in scales:
            factory = foreground if layer == "Front" else background
            factory(w*scale, h*scale).save(images / f"image-{scale}x.png")

def shelf(name, w, h):
    path = brand / (name + ".imageset")
    contents(path, images=[{"idiom":"tv","scale":f"{s}x","filename":f"image-{s}x.png"} for s in (1,2)])
    for scale in (1,2):
        im = background(w*scale, h*scale).convert("RGBA")
        im.alpha_composite(foreground(w*scale,h*scale))
        im.convert("RGB").save(path / f"image-{scale}x.png")

contents(catalog)
contents(brand, assets=[
    {"filename":"App Icon - App Store.imagestack","idiom":"tv","role":"primary-app-icon","size":"1280x768"},
    {"filename":"App Icon.imagestack","idiom":"tv","role":"primary-app-icon","size":"400x240"},
    {"filename":"Top Shelf Image Wide.imageset","idiom":"tv","role":"top-shelf-image-wide","size":"2320x720"},
    {"filename":"Top Shelf Image.imageset","idiom":"tv","role":"top-shelf-image","size":"1920x720"},
])
stack("App Icon",400,240,(1,2))
stack("App Icon - App Store",1280,768,(1,))
shelf("Top Shelf Image",1920,720)
shelf("Top Shelf Image Wide",2320,720)
print("Created tvOS layered AppIcon and Top Shelf assets")
