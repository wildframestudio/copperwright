"""Copia la bomba flotante exportada de Blockbench y rehace su modelo de objeto.

Uso: python3 -I tools/pump_assets.py <carpeta incoming/bomba-flotante>
"""
import json, shutil, sys

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks'
BLOCK = 'copperworks:block/'
OX = ['', '_ox1', '_ox2', '_ox3']

for ox in OX:
    shutil.copy(f'{SRC}/water_pump_float{ox}.png', f'{A}/textures/block/')
    for name in ('water_pump', 'water_pump_rotor', 'water_pump_intake', 'water_pump_port'):
        shutil.copy(f'{SRC}/{name}{ox}.json', f'{A}/models/block/')

rotor = json.load(open(f'{A}/blockstates/rotor.json'))
for part in ('intake', 'port'):
    for i, ox in enumerate(OX):
        rotor['variants'][f'part=pump_{part}' + (f'_{i}' if i else '')] = {'model': f'{BLOCK}water_pump_{part}{ox}'}
json.dump(rotor, open(f'{A}/blockstates/rotor.json', 'w'), indent=1)

# El objeto lleva todas las piezas juntas, cada una con sus propios nombres de textura.
item = {'parent': 'minecraft:block/block', 'textures': {}, 'elements': [],
        'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, 1.5, 0], 'scale': [0.5, 0.5, 0.5]}}}
for n, name in enumerate(('water_pump', 'water_pump_rotor', 'water_pump_intake', 'water_pump_port', 'water_pump_needle')):
    model = json.load(open(f'{A}/models/block/{name}.json'))
    for key, texture in model['textures'].items():
        item['textures'][f'{n}_{key}'] = texture
    item['textures'].setdefault('particle', model['textures'].get('particle'))
    for element in model['elements']:
        for face in element['faces'].values():
            face['texture'] = f"#{n}_{face['texture'][1:]}"
        item['elements'].append(element)
json.dump(item, open(f'{A}/models/block/water_pump_item.json', 'w'))
