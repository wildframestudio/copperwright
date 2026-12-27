"""Copia la estación de armadura y los paneles (hechos en Blockbench) y genera variantes oxidadas,
estado del bloque, piezas móviles y el modelo del objeto.
Uso: python3 -I tools/station_assets.py <carpeta_incoming/estacion>  (desde la raíz del repo)"""
import copy, json, shutil, sys
from PIL import Image

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
MODELS, TEX, BLOCK = A + 'models/block/', A + 'textures/block/', 'copperworks:block/'
COPPER = ['armor_station', 'armor_station_2', 'station_arm_left', 'station_arm_right', 'station_clamp', 'station_gear',
          'station_head_arm']
MOVING = {'station_arm_left': 'station_arm_left', 'station_arm_right': 'station_arm_right',
          'station_head_arm': 'station_head_arm', 'station_clamp': 'station_clamp', 'station_gear': 'station_gear'}
SUFFIX = ['', '_ox1', '_ox2', '_ox3']

def load(name):
    return json.load(open(f'{SRC}/{name}.json'))

def save(path, data, **kw):
    json.dump(data, open(A + path, 'w'), separators=(',', ':'), **kw)

for png in COPPER + ['station_gear_face']:
    shutil.copy(f'{SRC}/{png}.png', TEX + png + '.png')
for gui in ('compressor_gui', 'station_gui'):
    shutil.copy(f'{SRC}/{gui}.png', A + f'textures/gui/{gui}.png')
shutil.copy(f'{SRC}/estacion.animation.json', A + 'animations/estacion.animation.json')

def is_copper(c):
    r, g, b = c[:3]
    return r > 40 and r > g * 1.25 and g >= b * 0.85 and not (g < r * 0.3)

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

def oxidized(model, stage):
    out = copy.deepcopy(model)
    for key, value in out['textures'].items():
        if value.removeprefix(BLOCK) in COPPER:
            out['textures'][key] = f'{value}_ox{stage}'
    return out

body = load('armor_station')
for name in ['armor_station', *MOVING]:
    model = load(name)
    for stage, suffix in enumerate(SUFFIX):
        save(f'models/block/{name}{suffix}.json', model if not stage else oxidized(model, stage))

# El objeto: la estación con sus piezas en reposo.
item = copy.deepcopy(body)
for index, name in enumerate(MOVING):
    part = load(name)
    renamed = {key: f'{index}_{key}' for key in part['textures'] if key != 'particle'}
    for key, new in renamed.items():
        item['textures'][new] = part['textures'][key]
    for element in part['elements']:
        element = copy.deepcopy(element)
        for face in element['faces'].values():
            face['texture'] = '#' + renamed[face['texture'][1:]]
        item['elements'].append(element)
save('models/block/armor_station_item.json', item)
save('items/armor_station.json', {'model': {'type': 'minecraft:model', 'model': BLOCK + 'armor_station_item'}})

turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
save('blockstates/armor_station.json', {'variants': {
    f'facing={facing},oxidation={s}': {'model': f'{BLOCK}armor_station{suffix}', **({'y': y} if y else {})}
    for s, suffix in enumerate(SUFFIX) for facing, y in turn.items()}}, indent=1)
path = A + 'blockstates/rotor.json'
rotor = json.load(open(path))
for name in MOVING:
    for stage, suffix in enumerate(SUFFIX):
        rotor['variants'][f'part={name}' + (f'_{stage}' if stage else '')] = {'model': f'{BLOCK}{name}{suffix}'}
json.dump(rotor, open(path, 'w'), indent=1)
