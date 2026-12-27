"""Copia el arte del libro guía (hecho en Blockbench) y genera las tapas oxidadas y el objeto en la mano.
Uso: python3 -I tools/manual_assets.py <carpeta incoming/libro> [<carpeta incoming/libro2> ...]  (desde la raíz del repo)
Las entregas posteriores mandan sobre las anteriores, así que solo tienen que traer lo que cambia."""
import copy, json, os, shutil, sys
from PIL import Image

SOURCES = sys.argv[1:]
A = 'src/main/resources/assets/copperworks/'
BLOCK = 'copperworks:block/'
PARTS = ['tapa_trasera', 'hojas_derecha', 'broche_1', 'broche_2', 'lomo', 'tapa_delantera', 'hojas_izquierda', 'engranaje',
         'hoja_1', 'hoja_2', 'hoja_3', 'hoja_4']


def delivered(path):
    """El archivo en la última entrega que lo trae, o None si ninguna lo trae."""
    for folder in reversed(SOURCES):
        if os.path.exists(f'{folder}/{path}'):
            return f'{folder}/{path}'
    return None


os.makedirs(A + 'textures/gui/manual', exist_ok=True)
for name in ('spread', 'ribbons', 'icons', 'recipe', 'hoja_pasa', 'esquina', 'notas'):
    shutil.copy(delivered(f'textures/gui/manual/{name}.png'), A + f'textures/gui/manual/{name}.png')
shutil.copy(delivered('animations/libro.animation.json'), A + 'animations/libro.animation.json')

# Lo cobrizo (la textura #0 de cada pieza); el latón, el hierro y el papel no se oxidan.
copper = []
for part in PARTS:
    shutil.copy(delivered(f'models/block/manual_{part}.json'), A + f'models/block/manual_{part}.json')
    for suffix in ('', '_metal'):
        name = f'manual_{part}{suffix}'
        found = delivered(f'textures/block/{name}.png')
        if found:
            shutil.copy(found, A + f'textures/block/{name}.png')
            if not suffix:
                copper.append(name)


# El papel de las hojas en 3D, del mismo tono que la doble página, para que al abrirse no se note el cambio.
PARCHMENT = {(232, 226, 206): (225, 211, 175), (220, 212, 190): (214, 198, 161), (214, 206, 184): (208, 191, 154)}
for part in PARTS:
    path = A + f'textures/block/manual_{part}_metal.png'
    if part.startswith('hoja') and os.path.exists(path):
        im = Image.open(path).convert('RGBA')
        for x in range(im.width):
            for y in range(im.height):
                r, g, b, a = im.getpixel((x, y))
                if (r, g, b) in PARCHMENT:
                    im.putpixel((x, y), PARCHMENT[(r, g, b)] + (a,))
        im.save(path)


def is_copper(c):
    r, g, b = c[:3]
    return r > 40 and r > g * 1.25 and g >= b * 0.85 and not (g < r * 0.3)


# Óxido: cada color cobrizo toma el color que tiene el más parecido en la caja de engranajes oxidada.
TEX = A + 'textures/block/'
for stage in (1, 2, 3):
    table = {}
    for sheet in ('copper_gearbox', 'copper_shaft'):
        base = Image.open(TEX + sheet + '.png').convert('RGBA')
        ox = Image.open(TEX + f'{sheet}_ox{stage}.png').convert('RGBA')
        for x in range(base.width):
            for y in range(base.height):
                c = base.getpixel((x, y))
                if is_copper(c):
                    table[c] = ox.getpixel((x, y))
    for png in copper:
        im = Image.open(TEX + png + '.png').convert('RGBA')
        for x in range(im.width):
            for y in range(im.height):
                c = im.getpixel((x, y))
                if is_copper(c):
                    near = min(table, key=lambda k: sum((k[i] - c[i]) ** 2 for i in range(3)))
                    im.putpixel((x, y), tuple(max(0, min(255, table[near][i] + c[i] - near[i])) for i in range(3)) + (c[3],))
        im.save(TEX + f'{png}_ox{stage}.png')

# En la mano, cerrado: un modelo por fase de óxido.
closed = json.load(open(delivered('models/item/manual_cerrado.json')))
os.makedirs(A + 'models/item', exist_ok=True)
models = []
for stage in range(4):
    model = copy.deepcopy(closed)
    name = 'manual_cerrado' + (f'_ox{stage}' if stage else '')
    for key, value in model['textures'].items():
        if stage and value.removeprefix(BLOCK) in copper:
            model['textures'][key] = f'{value}_ox{stage}'
    json.dump(model, open(A + f'models/item/{name}.json', 'w'), separators=(',', ':'))
    models.append({'type': 'minecraft:model', 'model': f'copperworks:item/{name}'})
json.dump({'model': {'type': 'minecraft:select', 'property': 'minecraft:component', 'component': 'copperworks:oxidation',
                     'cases': [{'when': i, 'model': models[i]} for i in (1, 2, 3)], 'fallback': models[0]}},
          open(A + 'items/copper_manual.json', 'w'), indent=2)
