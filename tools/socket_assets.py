"""Copia las entradas de eje o las tomas de agua (dibujadas en Blockbench) sobre los modelos de las máquinas
y actualiza los modelos de objeto que juntan varias piezas.
Uso: python3 -I tools/socket_assets.py <carpeta_con_los_archivos>  (desde la raíz del repo)"""
import copy, glob, json, os, re, shutil, sys

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
MODELS, TEX = A + 'models/block/', A + 'textures/block/'
ITEMS = {'water_pump_item': 'water_pump', 'compressor_item': 'compressor', 'copper_drill_item': 'copper_drill',
         'copper_press_item': 'copper_press_lower', 'arm_item': 'arm_base'}

def where(element):
    return (tuple(element['from']), tuple(element['to']))

before = {base: json.load(open(MODELS + base + '.json')) for base in ITEMS.values()}

for png in glob.glob(SRC + '/*.png'):
    shutil.copy(png, TEX)
for path in glob.glob(SRC + '/*.json'):
    name = os.path.basename(path)
    if not re.fullmatch(r'[a-z0-9_]+\.json', name):
        sys.exit('Nombre de modelo inesperado: ' + name)
    json.dump(json.load(open(path)), open(MODELS + name, 'w'), separators=(',', ':'))

for item_name, base in ITEMS.items():
    if not os.path.exists(f'{SRC}/{base}.json') or not os.path.exists(MODELS + item_name + '.json'):
        continue
    new = json.load(open(MODELS + base + '.json'))
    item = json.load(open(MODELS + item_name + '.json'))
    old_places = {where(e) for e in before[base]['elements']}
    new_places = {where(e) for e in new['elements']}
    item['elements'] = [e for e in item['elements'] if where(e) not in old_places - new_places]
    for element in new['elements']:
        if where(element) in old_places:
            continue
        element = copy.deepcopy(element)
        for face in element['faces'].values():
            key = face['texture'][1:]
            item['textures']['added_' + key] = new['textures'][key]
            face['texture'] = '#added_' + key
        item['elements'].append(element)
    json.dump(item, open(MODELS + item_name + '.json', 'w'), separators=(',', ':'))

# La entrada de la cinta es una pieza aparte, solo en la primera de cada línea.
if os.path.exists(f'{SRC}/belt_shaft_socket.json'):
    path = A + 'blockstates/copper_conveyor.json'
    state = json.load(open(path))
    if 'variants' in state:
        parts = [{'when': dict(pair.split('=') for pair in key.split(',')), 'apply': apply}
                 for key, apply in state['variants'].items()]
        for stage, suffix in enumerate(['', '_ox1', '_ox2', '_ox3']):
            for y, facing in enumerate(['north', 'east', 'south', 'west']):
                apply = {'model': f'copperworks:block/belt_shaft_socket{suffix}'}
                if y:
                    apply['y'] = y * 90
                parts.append({'when': {'lead': 'true', 'facing': facing, 'oxidation': str(stage)}, 'apply': apply})
        json.dump({'multipart': parts}, open(path, 'w'), indent=1)
