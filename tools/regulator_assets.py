"""Copia el diseño del regulador (hecho en Blockbench) y genera sus variantes oxidadas, estado y objeto.
Uso: python3 -I tools/regulator_assets.py <carpeta_con_los_archivos>  (desde la raíz del repo)"""
import copy, json, shutil, sys
from PIL import Image

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
MODELS, TEX, BLOCK = A + 'models/block/', A + 'textures/block/', 'copperworks:block/'
COPPER = ['regulator', 'regulator_2', 'regulator_3', 'regulator_4', 'regulator_5']

def save(name, model):
    json.dump(model, open(MODELS + name + '.json', 'w'), separators=(',', ':'))

for png in COPPER + ['regulator_needle']:
    shutil.copy(f'{SRC}/{png}.png', TEX + png + '.png')
shutil.copy(f'{SRC}/regulator_gui.png', A + 'textures/gui/regulator_gui.png')

def is_copper(c):
    r, g, b = c[:3]
    return r > 40 and r > g * 1.25 and g >= b * 0.85 and not (g < r * 0.3)  # los rojos del dial no se oxidan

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
    for png in COPPER:
        im = Image.open(TEX + png + '.png').convert('RGBA')
        for x in range(im.width):
            for y in range(im.height):
                c = im.getpixel((x, y))
                if is_copper(c):
                    near = min(table, key=lambda k: sum((k[i] - c[i]) ** 2 for i in range(3)))
                    im.putpixel((x, y), tuple(max(0, min(255, table[near][i] + c[i] - near[i])) for i in range(3)) + (c[3],))
        im.save(TEX + f'{png}_ox{stage}.png')

body = json.load(open(f'{SRC}/regulator.json'))
needle = json.load(open(f'{SRC}/regulator_needle.json'))
save('copper_regulator', body)
save('regulator_needle', needle)
for stage in (1, 2, 3):
    out = copy.deepcopy(body)
    for key, value in out['textures'].items():
        if value.removeprefix(BLOCK) in COPPER:
            out['textures'][key] = f'{value}_ox{stage}'
    save(f'copper_regulator_ox{stage}', out)

item = copy.deepcopy(body)
item['textures']['needle'] = needle['textures']['0']
for element in needle['elements']:
    element = copy.deepcopy(element)
    for face in element['faces'].values():
        face['texture'] = '#needle'
    item['elements'].append(element)
save('copper_regulator_item', item)

variants = {}
turn = {'z': {}, 'x': {'y': 90}, 'y': {'x': 90}}
suffix = ['', '_ox1', '_ox2', '_ox3']
json.dump({'multipart': [{'when': {'oxidation': str(s), 'axis': axis}, 'apply': {'model': f'{BLOCK}copper_regulator{o}', **rot}}
                         for s, o in enumerate(suffix) for axis, rot in turn.items()]},
          open(A + 'blockstates/copper_regulator.json', 'w'), indent=1)
json.dump({'model': {'type': 'minecraft:model', 'model': BLOCK + 'copper_regulator_item'}}, open(A + 'items/copper_regulator.json', 'w'), indent=1)
path = A + 'blockstates/rotor.json'
rotor = json.load(open(path))
rotor['variants']['part=regulator_needle'] = {'model': BLOCK + 'regulator_needle'}
json.dump(rotor, open(path, 'w'), indent=1)
