#!/usr/bin/env python3
"""Genera las máscaras de pintura a partir de las texturas de las máquinas.

Para cada textura de cobre escribe en textures/block/paint/ (y textures/entity/paint/ para las entidades)
una versión en grises con solo los píxeles de cobre; el juego la tiñe con el color de la pintura.
El hierro, la madera, el latón y las luces se quedan transparentes.

Al añadir una máquina nueva basta con volver a ejecutarlo: python3 tools/paint_masks.py
"""
import colorsys
import re
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/copperworks/textures"

# Se pinta todo el cobre, también engranajes y piezas que giran. Fuera quedan las flechas de la cinta,
# las agujas de los relojes, las luces, las pantallas, el agua y el caballero.
SKIP = re.compile(
    r"^(belt|knight|beacon_lamp|hospital_light|hospital_screen|tank_water|tap_stream"
    r"|quarry_needle|pump_needle|compressor_needle|regulator_needle)"
)

# Robots y plataforma del ascensor: se dibujan como entidades, con su propia textura.
ENTITIES = ["cleaner_robot", "guardian_robot", "harvester_robot", "mechanic_robot", "elevator_platform"]


def is_copper(r, g, b):
    # Del cobre oscuro de las juntas al brillo de los remaches; la madera (tono > 24) y el latón quedan fuera.
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    return 10 <= h * 360 <= 23.5 and v >= 0.2 and (s >= 0.4 or (s >= 0.28 and v >= 0.85))


def mask(source, target):
    image = Image.open(source).convert("RGBA")
    if source.with_suffix(".png.mcmeta").exists():
        # Textura animada: basta el primer fotograma, el cobre no cambia de sitio.
        image = image.crop((0, 0, image.width, image.width))
    out = Image.new("RGBA", image.size, (0, 0, 0, 0))
    src, dst = image.load(), out.load()
    painted = 0
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = src[x, y]
            if a == 0 or not is_copper(r, g, b):
                continue
            # Acabado mate: menos contraste que el cobre y el tono base casi blanco.
            light = 0.299 * r + 0.587 * g + 0.114 * b
            grey = max(120, min(255, round(224 + (light - 142) * 0.8)))
            dst[x, y] = (grey, grey, grey, a)
            painted += 1
    if painted:
        out.save(target)
    return painted


def main():
    blocks = ASSETS / "block"
    out = blocks / "paint"
    out.mkdir(exist_ok=True)
    for old in out.glob("*.png"):
        old.unlink()
    made = []
    for texture in sorted(blocks.glob("*.png")):
        name = texture.stem
        if re.search(r"_ox[1-3]$", name) or SKIP.match(name):
            continue
        if mask(texture, out / texture.name):
            made.append(name)
    print(len(made), "máscaras de bloque")
    entity = ASSETS / "entity" / "paint"
    entity.mkdir(exist_ok=True)
    for name in ENTITIES:
        print(name, mask(ASSETS / "entity" / f"{name}.png", entity / f"{name}.png"), "píxeles")


if __name__ == "__main__":
    main()
