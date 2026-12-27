"""Copia la baliza de dos bloques y su pantalla (hechas en Blockbench) y genera estado, radar y objeto.
Uso: python3 -I tools/beacon_assets.py <carpeta incoming/baliza2>  (desde la raíz del repo)"""
import copy, json, shutil, sys

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
MODELS, TEX, GUI, BLOCK = A + 'models/block/', A + 'textures/block/', A + 'textures/gui/', 'copperworks:block/'
LAMPS = ['idle', 'work', 'dead', 'off']
OX = ['', '_ox1', '_ox2', '_ox3']

def save(path, data, **kw):
    json.dump(data, open(path, 'w'), **kw)

for suffix in OX:
    for sheet in ('robot_beacon', 'robot_beacon_2', 'robot_beacon_head'):
        shutil.copy(f'{SRC}/textures/{sheet}{suffix}.png', TEX)
    for lamp in LAMPS:
        shutil.copy(f'{SRC}/models/robot_beacon_{lamp}{suffix}.json', MODELS)
    shutil.copy(f'{SRC}/models/robot_beacon_head{suffix}.json', MODELS)
shutil.copy(f'{SRC}/gui/beacon_gui.png', GUI)
for tab in ('on', 'off', 'locked'):
    shutil.copy(f'{SRC}/gui/tab_{tab}.png', f'{GUI}beacon_tab_{tab}.png')

# El frente del modelo mira al norte.
TURNS = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
# Con el mecánico la misma baliza se dibuja como hospital (ver tools/hospital_assets.py).
save(A + 'blockstates/robot_beacon.json', {'variants': {
    f'facing={facing},hospital={hospital},lamp={index},oxidation={stage}': {'model': f'{BLOCK}{model}_{lamp}{suffix}', **({'y': y} if y else {})}
    for stage, suffix in enumerate(OX) for index, lamp in enumerate(LAMPS) for facing, y in TURNS.items()
    for hospital, model in (('false', 'robot_beacon'), ('true', 'hospital_beacon'))}}, indent=1)

# El radar gira aparte: es una pieza más del rotor.
rotor = json.load(open(A + 'blockstates/rotor.json'))
for stage, suffix in enumerate(OX):
    part = 'beacon_head' + (f'_{stage}' if stage else '')
    rotor['variants'][f'part={part}'] = {'model': f'{BLOCK}robot_beacon_head{suffix}'}
save(A + 'blockstates/rotor.json', rotor, indent=1)

# El objeto: cuerpo y radar juntos, encogidos para que quepan los dos bloques en la casilla.
body = json.load(open(f'{SRC}/models/robot_beacon_idle.json'))
head = json.load(open(f'{SRC}/models/robot_beacon_head.json'))
item = copy.deepcopy(body)
item['textures']['head'] = head['textures']['0']
for element in head['elements']:
    element = copy.deepcopy(element)
    for face in element['faces'].values():
        face['texture'] = '#head'
    item['elements'].append(element)

def view(rotation, move, scale):
    return {'rotation': rotation, 'translation': move, 'scale': [scale] * 3}

item['display'] = {
    'gui': view([30, 225, 0], [0, -3, 0], 0.36),
    'ground': view([0, 0, 0], [0, 2, 0], 0.2),
    'fixed': view([0, 0, 0], [0, -3, 0], 0.4),
    'thirdperson_righthand': view([75, 45, 0], [0, 1.5, 0], 0.22),
    'thirdperson_lefthand': view([75, 45, 0], [0, 1.5, 0], 0.22),
    'firstperson_righthand': view([0, 45, 0], [0, -1, 0], 0.25),
    'firstperson_lefthand': view([0, 225, 0], [0, -1, 0], 0.25),
}
save(MODELS + 'robot_beacon_item.json', item, separators=(',', ':'))
save(A + 'items/robot_beacon.json', {'model': {'type': 'minecraft:model', 'model': BLOCK + 'robot_beacon_item'}}, indent=1)
