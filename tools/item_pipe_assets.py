"""Copia el arte de las tuberías de objetos (hecho en Blockbench) y escribe su estado de bloque.
Uso: python3 -I tools/item_pipe_assets.py <carpeta incoming/tuberias_objetos>  (desde la raíz del repo)"""
import glob, json, shutil, sys

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
BLOCK = 'copperworks:block/'
OX = ['', '_ox1', '_ox2', '_ox3']
# Todas las piezas miran al norte y se giran hacia cada lado.
TURNS = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}, 'up': {'x': 270}, 'down': {'x': 90}}


def write(path, data):
    with open(A + path, 'w') as out:
        json.dump(data, out, indent=1)
        out.write('\n')


for folder, pattern in (('textures/block', 'item_pipe*.png'), ('models/block', 'item_pipe*.json')):
    for path in glob.glob(f'{SRC}/{folder}/{pattern}'):
        shutil.copy(path, A + folder + '/')

parts = []
for stage, suffix in enumerate(OX):
    def add(model, turn=None, **when):
        parts.append({'when': {'oxidation': str(stage), **when}, 'apply': {'model': BLOCK + model + suffix, **(turn or {})}})

    add('item_pipe_core')
    for side, turn in TURNS.items():
        add('item_pipe_cap', turn, **{side: 'none'})
        add('item_pipe_arm', turn, **{side: 'pipe'})
        # La brida ya lleva su tramo de cristal: va en lugar del brazo.
        add('item_pipe_flange', turn, **{side: 'plug'})
    add('item_pipe_outlet', down='outlet')
write('blockstates/item_pipe.json', {'multipart': parts})
write('items/item_pipe.json', {'model': {'type': 'minecraft:model', 'model': BLOCK + 'item_pipe_item'}})
