"""Copia el arte de la armadura, la mochila y el compresor (hecho en Blockbench) y genera las variantes oxidadas,
el estado del bloque, los modelos de los objetos y la malla Java de la armadura.
Uso: python3 -I tools/jetpack_assets.py <carpeta_con_los_archivos>  (desde la raíz del repo)"""
import copy, json, os, re, shutil, sys
from PIL import Image

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
MODELS, TEX, BLOCK = A + 'models/block/', A + 'textures/block/', 'copperworks:block/'
COPPER = ['compressor', 'compressor_2', 'compressor_3', 'compressor_4', 'compressor_piston']
SUFFIX = ['', '_ox1', '_ox2', '_ox3']

def load(name):
    return json.load(open(f'{SRC}/{name}.json'))

def save(path, data, **kw):
    os.makedirs(os.path.dirname(A + path), exist_ok=True)
    json.dump(data, open(A + path, 'w'), separators=(',', ':'), **kw)

for png in COPPER + ['compressor_needle', 'air_tank']:
    shutil.copy(f'{SRC}/{png}.png', TEX + png + '.png')
os.makedirs(A + 'textures/armor', exist_ok=True)
os.makedirs(A + 'textures/item', exist_ok=True)
for suffix in SUFFIX:
    shutil.copy(f'{SRC}/copper_mech3d{suffix}.png', A + f'textures/armor/copper_mech{suffix}.png')
    for piece in ('helmet', 'chestplate', 'leggings', 'boots'):
        name = f'mech_{piece}{suffix}'
        shutil.copy(f'{SRC}/{name}.png', A + f'textures/item/{name}.png')
        save(f'models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'copperworks:item/{name}'}})
        save(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'copperworks:item/{name}'}})
os.makedirs(A + 'animations', exist_ok=True)
shutil.copy(f'{SRC}/armadura.animation.json', A + 'animations/armadura.animation.json')

# Óxido: cada color cobrizo toma el color que tiene el más parecido en la caja de engranajes oxidada.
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

body, piston, needle, tank = (load(n) for n in ('compressor', 'compressor_piston', 'compressor_needle', 'air_tank'))
for stage, suffix in enumerate(SUFFIX):
    for name, model in (('compressor', body), ('compressor_piston', piston)):
        save(f'models/block/{name}{suffix}.json', model if not stage else oxidized(model, stage))
save('models/block/compressor_needle.json', needle)
save('models/block/air_tank.json', tank)

item = copy.deepcopy(body)
for index, part in enumerate((piston, needle)):
    item['textures'][f'extra{index}'] = part['textures']['0']
    for element in part['elements']:
        element = copy.deepcopy(element)
        for face in element['faces'].values():
            face['texture'] = f'#extra{index}'
        item['elements'].append(element)
save('models/block/compressor_item.json', item)
save('items/compressor.json', {'model': {'type': 'minecraft:model', 'model': BLOCK + 'compressor_item'}})
save('items/air_tank.json', {'model': {'type': 'minecraft:model', 'model': BLOCK + 'air_tank'}})

turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
# Si ya tiene las tomas de agua (multipart), no se pisa.
if not os.path.exists(A + 'blockstates/compressor.json') or 'multipart' not in open(A + 'blockstates/compressor.json').read():
    save('blockstates/compressor.json', {'variants': {
        f'facing={facing},oxidation={s}': {'model': f'{BLOCK}compressor{suffix}', **({'y': y} if y else {})}
        for s, suffix in enumerate(SUFFIX) for facing, y in turn.items()}}, indent=1)
path = A + 'blockstates/rotor.json'
rotor = json.load(open(path))
for stage, suffix in enumerate(SUFFIX):
    part = 'compressor_piston' + (f'_{stage}' if stage else '')
    rotor['variants'][f'part={part}'] = {'model': f'{BLOCK}compressor_piston{suffix}'}
rotor['variants']['part=compressor_needle'] = {'model': BLOCK + 'compressor_needle'}
rotor['variants']['part=compressor_tank'] = {'model': BLOCK + 'air_tank'}
json.dump(rotor, open(path, 'w'), indent=1)

# Malla de la armadura: sale tal cual del exportador de Blockbench.
export = open(f'{SRC}/copper_mech3d_model.java').read()
mesh = export[export.index('MeshDefinition meshdefinition'):export.index('return LayerDefinition.create')]
if not re.fullmatch(r'[\w\s.,;()=+\-"/]*', mesh):
    sys.exit('La malla exportada tiene algo inesperado')
java = f'''package dev.copperworks.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Generado por tools/jetpack_assets.py a partir del modelo de Blockbench. No editar a mano. */
final class MechArmorMesh {{
	static LayerDefinition create() {{
		{mesh.rstrip()}
		return LayerDefinition.create(meshdefinition, 128, 128);
	}}
}}
'''
open('src/client/java/dev/copperworks/client/MechArmorMesh.java', 'w').write(java)
