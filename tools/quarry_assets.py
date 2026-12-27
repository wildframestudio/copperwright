"""Copia el arte de la cantera (hecho en Blockbench) y escribe sus estados de bloque, modelos de objeto
y las piezas móviles del rotor.
Uso: python3 -I tools/quarry_assets.py <carpeta incoming/cantera>  (desde la raíz del repo)"""
import glob, json, os, shutil, sys

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
BLOCK = 'copperworks:block/'
OX = ['', '_ox1', '_ox2', '_ox3']
LAMPS = ['off', 'build', 'work', 'stop']
TURNS = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
# Las vigas del marco: el brazo mira al norte y se gira hacia cada lado.
ARMS = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}, 'up': {'x': 270}, 'down': {'x': 90}}
# Piezas que mueve el renderizador; True si tienen las tres versiones oxidadas.
PARTS = {'quarry_needle': False, 'quarry_frame_gear': True, 'quarry_bridge': True, 'quarry_bridge_end': True,
         'quarry_head': True, 'quarry_pulley': False, 'quarry_tube': True, 'quarry_bit': False, 'quarry_bit_diamond': False,
         'quarry_bridge_joint': True, 'quarry_cannon_base': True, 'quarry_cannon_barrel': True, 'quarry_end_gear': True}
# El carro acaba 3 px antes que su bloque: hasta ahí llega un trozo de raíl para que el puente no quede suelto.
JOINT = 13


def write(path, data, indent=1):
    with open(A + path, 'w') as out:
        json.dump(data, out, indent=indent)
        out.write('\n')


def joint(model):
    """Recorta los raíles del puente al último trozo de un bloque, con la textura cortada por el mismo sitio."""
    cut = JOINT / 16
    elements = []
    for element in model['elements']:
        if not element['name'].startswith(('rail', 'rack')):
            continue
        faces = {}
        for side, face in element['faces'].items():
            u1, v1, u2, v2 = face['uv']
            # En la cara norte la textura va de este a oeste; en las demás, de oeste a este.
            uv = [u1, v1, u1 + (1 - cut) * (u2 - u1), v2] if side == 'north' else [u1 + cut * (u2 - u1), v1, u2, v2]
            faces[side] = {**face, 'uv': uv}
        low, high = element['from'], element['to']
        side = element['faces']['north']
        end = [side['uv'][0], side['uv'][1], side['uv'][0] + (high[2] - low[2]) / 2, side['uv'][3]]
        faces['west'] = {**side, 'uv': end}
        elements.append({**element, 'from': [JOINT, low[1], low[2]], 'faces': faces})
    return {**model, 'elements': elements}


def apply(model, turn=None):
    return {'model': BLOCK + model, **(turn or {})}


for folder, pattern in (('textures/block', '*quarry*.png'), ('models/block', '*quarry*.json')):
    for path in glob.glob(f'{SRC}/{folder}/{pattern}'):
        shutil.copy(path, A + folder + '/')
shutil.copy(f'{SRC}/textures/gui/quarry_gui.png', A + 'textures/gui/')
for suffix in OX:
    with open(A + f'models/block/quarry_bridge{suffix}.json') as source:
        write(f'models/block/quarry_bridge_joint{suffix}.json', joint(json.load(source)))
ICONS = ['quarry_beam', 'upgrade_diamond_bit', 'upgrade_crusher', 'upgrade_silk_touch']
for name in ICONS:
    shutil.copy(f'{SRC}/textures/item/{name}.png', A + 'textures/item/')

variants = {}
for stage, suffix in enumerate(OX):
    for index, lamp in enumerate(LAMPS):
        for facing, y in TURNS.items():
            variants[f'facing={facing},lamp={index},oxidation={stage}'] = apply(f'copper_quarry_{lamp}{suffix}', {'y': y} if y else None)
write('blockstates/copper_quarry.json', {'variants': variants})
write('blockstates/quarry_marker.json', {'variants': {'lit=false': apply('quarry_marker'), 'lit=true': apply('quarry_marker_on')}})

parts = []
for stage, suffix in enumerate(OX):
    parts.append({'when': {'oxidation': str(stage)}, 'apply': apply(f'quarry_frame_core{suffix}')})
    for side, turn in ARMS.items():
        parts.append({'when': {'oxidation': str(stage), side: 'true'}, 'apply': apply(f'quarry_frame_arm{suffix}', turn)})
write('blockstates/quarry_frame.json', {'multipart': parts})

with open(A + 'blockstates/rotor.json') as source:
    rotor = json.load(source)
for part, oxidizes in PARTS.items():
    for stage, suffix in enumerate(OX if oxidizes else ['']):
        rotor['variants'][f'part={part}' + (f'_{stage}' if stage else '')] = apply(part + suffix)
write('blockstates/rotor.json', rotor, indent=2)

write('items/copper_quarry.json', {'model': {'type': 'minecraft:model', 'model': BLOCK + 'copper_quarry_item'}})
write('items/quarry_marker.json', {'model': {'type': 'minecraft:model', 'model': BLOCK + 'quarry_marker'}})
for name in ICONS:
    write(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': 'copperworks:item/' + name}})
    write(f'models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'copperworks:item/' + name}})
