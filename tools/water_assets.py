"""Copia los modelos y texturas del sistema de agua (hechos en Blockbench) y genera las variantes
oxidadas, los niveles de agua del tanque y los modelos de los objetos.
Uso: python3 -I tools/water_assets.py <carpeta_con_los_archivos>  (desde la raíz del repo)"""
import copy, json, shutil, sys
from PIL import Image

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
MODELS, TEX, BLOCK = A + 'models/block/', A + 'textures/block/', 'copperworks:block/'
NAMES = {'pipe_core': 'water_pipe_core', 'pipe_arm': 'water_pipe_arm', 'tank_frame': 'water_tank',
         'tank_top': 'water_tank_top', 'tank_bottom': 'water_tank_bottom', 'pump': 'water_pump',
         'pump_rotor': 'water_pump_rotor', 'pump_needle': 'water_pump_needle', 'tap': 'water_tap',
         'tap_valve': 'water_tap_valve', 'tap_stream': 'water_tap_stream'}
# Texturas que se oxidan (la aguja y el agua no).
COPPER = ['water_pipe', 'water_tank', 'water_tank_2', 'water_pump', 'water_pump_2', 'water_pump_3', 'water_tap', 'water_tap_2']

def load(name):
    return json.load(open(f'{SRC}/{name}.json'))

def save(name, model):
    json.dump(model, open(MODELS + name + '.json', 'w'), separators=(',', ':'))

for png in COPPER + ['pump_needle', 'tank_water', 'tap_stream']:
    shutil.copy(f'{SRC}/{png}.png', TEX + png + '.png')
for meta in ['tank_water', 'tap_stream']:
    shutil.copy(f'{SRC}/{meta}.png.mcmeta', TEX + meta + '.png.mcmeta')

# Óxido: cada color cobrizo toma el color que tiene el más parecido en la caja de engranajes oxidada.
def is_copper(c):
    r, g, b = c[:3]
    return r > 40 and r > g * 1.25 and g >= b * 0.85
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

for source, target in NAMES.items():
    model = load(source)
    save(target, model)
    if source not in ('pump_needle', 'tap_stream'):
        for stage in (1, 2, 3):
            save(f'{target}_ox{stage}', oxidized(model, stage))

# Agua del tanque: 8 alturas, y que llegue hasta el borde por donde hay otro tanque apilado.
water = load('tank_water')
for level in range(1, 9):
    for up in (False, True):
        for down in (False, True):
            model = copy.deepcopy(water)
            element = model['elements'][0]
            low = 0 if down else 1
            full = 16 if up else 15
            high = full if level == 8 else low + (full - low) * level / 8
            element['from'][1], element['to'][1] = low, high
            for face, data in element['faces'].items():
                if face not in ('up', 'down'):
                    data['uv'] = [data['uv'][0], 16 - high, data['uv'][2], 16 - low]
            save(f'water_tank_water_{level}_{int(up)}{int(down)}', model)

def merged(*parts):
    out = {'parent': 'minecraft:block/block', 'textures': {}, 'elements': []}
    for index, part in enumerate(parts):
        model = load(part)
        renamed = {key: f'{index}_{key}' for key in model['textures'] if key != 'particle'}
        for key, new in renamed.items():
            out['textures'][new] = model['textures'][key]
        out['textures'].setdefault('particle', model['textures']['particle'])
        for element in model['elements']:
            element = copy.deepcopy(element)
            for data in element['faces'].values():
                data['texture'] = '#' + renamed[data['texture'][1:]]
            out['elements'].append(element)
    return out

pipe = merged('pipe_core', 'pipe_arm', 'pipe_arm')
arm = len(load('pipe_arm')['elements'])
for element in pipe['elements'][-arm:]:  # el segundo brazo, girado hacia el sur
    f, t = element['from'], element['to']
    element['from'], element['to'] = [16 - t[0], f[1], 16 - t[2]], [16 - f[0], t[1], 16 - f[2]]
    faces = element['faces']
    swap = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
    element['faces'] = {swap.get(k, k): v for k, v in faces.items()}
save('water_pipe_item', pipe)
save('water_tank_item', merged('tank_frame', 'tank_top', 'tank_bottom'))
save('water_pump_item', merged('pump', 'pump_rotor', 'pump_needle'))
save('water_tap_item', merged('tap', 'tap_valve'))
