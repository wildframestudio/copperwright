"""Copia la manivela (hecha en Blockbench) y genera su estado, el mango como pieza del rotor y el objeto.
Uso: python3 -I tools/crank_assets.py <carpeta incoming/manivela>  (desde la raíz del repo)"""
import copy, json, shutil, sys

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
MODELS, TEX, BLOCK = A + 'models/block/', A + 'textures/block/', 'copperworks:block/'
OX = ['', '_ox1', '_ox2', '_ox3']
# El modelo tiene la cara de montaje abajo: se tumba o se da la vuelta hasta apoyarlo en la entrada de eje.
TURNS = {'up': {}, 'down': {'x': 180}, 'north': {'x': 90}, 'east': {'x': 90, 'y': 90}, 'south': {'x': 90, 'y': 180},
         'west': {'x': 90, 'y': 270}}

def save(path, data, **kw):
    json.dump(data, open(path, 'w'), **kw)

for suffix in OX:
    for part in ('base', 'handle'):
        shutil.copy(f'{SRC}/copper_crank_{part}{suffix}.png', TEX)
        shutil.copy(f'{SRC}/copper_crank_{part}{suffix}.json', MODELS)

save(A + 'blockstates/copper_crank.json', {'variants': {
    f'facing={facing},oxidation={stage}': {'model': f'{BLOCK}copper_crank_base{suffix}', **turn}
    for stage, suffix in enumerate(OX) for facing, turn in TURNS.items()}}, indent=1)

rotor = json.load(open(A + 'blockstates/rotor.json'))
for stage, suffix in enumerate(OX):
    part = 'crank_handle' + (f'_{stage}' if stage else '')
    rotor['variants'][f'part={part}'] = {'model': f'{BLOCK}copper_crank_handle{suffix}'}
save(A + 'blockstates/rotor.json', rotor, indent=1)

item = json.load(open(f'{SRC}/copper_crank_base.json'))
handle = json.load(open(f'{SRC}/copper_crank_handle.json'))
item['textures']['handle'] = handle['textures']['0']
for element in handle['elements']:
    element = copy.deepcopy(element)
    for face in element['faces'].values():
        face['texture'] = '#handle'
    item['elements'].append(element)

def view(rotation, move, scale):
    return {'rotation': rotation, 'translation': move, 'scale': [scale] * 3}

item['display'] = {
    'gui': view([30, 135, 0], [0, 3, 0], 1.3),
    'ground': view([0, 0, 0], [0, 3, 0], 0.35),
    'fixed': view([0, 0, 0], [0, 2, 0], 0.7),
    'thirdperson_righthand': view([75, 45, 0], [0, 3, 0], 0.4),
    'thirdperson_lefthand': view([75, 45, 0], [0, 3, 0], 0.4),
    'firstperson_righthand': view([0, 135, 0], [0, 2, 0], 0.45),
    'firstperson_lefthand': view([0, 225, 0], [0, 2, 0], 0.45),
}
save(MODELS + 'copper_crank_item.json', item, separators=(',', ':'))
save(A + 'items/copper_crank.json', {'model': {'type': 'minecraft:model', 'model': BLOCK + 'copper_crank_item'}}, indent=1)
