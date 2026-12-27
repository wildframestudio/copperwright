"""Copia el arte de la armadura del Caballero (hecho en Blockbench), genera los modelos de sus objetos y la malla Java.
Uso: python3 -I tools/knight_armor_assets.py <carpeta_con_los_archivos>  (desde la raíz del repo)"""
import json, os, re, shutil, sys

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
MESH = 'src/client/java/dev/copperworks/client/KnightArmorMesh.java'
SUFFIX = ['', '_ox1', '_ox2', '_ox3']
PIECES = ['helmet', 'chestplate', 'leggings', 'boots']

def save(path, data):
    os.makedirs(os.path.dirname(A + path), exist_ok=True)
    json.dump(data, open(A + path, 'w'), separators=(',', ':'))

def copy(source, target):
    os.makedirs(os.path.dirname(A + target), exist_ok=True)
    shutil.copyfile(f'{SRC}/{source}', A + target)

for suffix in SUFFIX:
    copy(f'armor{suffix}.png', f'textures/armor/knight{suffix}.png')
copy('armor_glow.png', 'textures/armor/knight_glow.png')
for name in ('abilities', 'ability_slot'):
    copy(f'gui/{name}.png', f'textures/gui/{name}.png')
copy('item/knight_essence.png', 'textures/item/knight_essence.png')
copy('item/knight_essence.png.mcmeta', 'textures/item/knight_essence.png.mcmeta')

for piece in PIECES:
    models = []
    for suffix in SUFFIX:
        name = f'knight_{piece}{suffix}'
        copy(f'item/{name}.png', f'textures/item/{name}.png')
        save(f'models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'copperworks:item/{name}'}})
        models.append({'type': 'minecraft:model', 'model': f'copperworks:item/{name}'})
    save(f'items/knight_{piece}.json', {'model': {'type': 'minecraft:select', 'property': 'minecraft:component',
        'component': 'copperworks:oxidation', 'cases': [{'when': i, 'model': models[i]} for i in (1, 2, 3)], 'fallback': models[0]}})

# La malla: el método que exporta Blockbench, tal cual, salvo las cajas que envuelven el cuerpo. En brazos y piernas
# se centran sobre la piel y se ensanchan para que la manga y el pantalón de fuera no asomen por dentro; y todas se
# hinchan una pizca, cada una distinta, para que no coincidan con la piel ni entre ellas y no parpadeen.
# (caja de Blockbench) -> (x nueva, hinchado en x, y, z)
SHELLS = {
    '-4.5F, -8.5F, -4.5F, 9.0F, 8.75F, 9.0F': ('-4.5F', 0.02, 0.02, 0.02),      # cabeza
    '-4.25F, -0.25F, -2.25F, 8.5F, 12.0F, 4.5F': ('-4.25F', 0.015, 0.015, 0.015),  # torso
    '-3.3F, -2.25F, -2.375F, 4.0F, 12.0F, 4.75F': ('-3.0F', 0.28, 0.03, 0.03),  # brazos
    '-0.7F, -2.25F, -2.375F, 4.0F, 12.0F, 4.75F': ('-1.0F', 0.28, 0.03, 0.03),
    '-2.475F, 1.4F, -2.25F, 4.25F, 4.25F, 4.5F': ('-2.25F', 0.26, 0.02, 0.02),   # muslos
    '-1.775F, 1.4F, -2.25F, 4.25F, 4.25F, 4.5F': ('-2.0F', 0.26, 0.025, 0.045),
    '-2.35F, 5.7F, -2.3F, 4.25F, 2.0F, 4.5F': ('-2.25F', 0.275, 0.035, 0.085),  # rodillas
    '-1.9F, 5.7F, -2.3F, 4.25F, 2.0F, 4.5F': ('-2.0F', 0.275, 0.04, 0.11),
    '-2.35F, 7.75F, -2.5F, 4.25F, 4.0F, 5.0F': ('-2.25F', 0.26, 0.0, 0.01),     # botas
    '-1.9F, 7.75F, -2.5F, 4.25F, 4.0F, 5.0F': ('-2.0F', 0.26, 0.005, 0.035),
}
java = open(f'{SRC}/KnightArmorModel.java', encoding='utf-8').read()
body = java[java.index('public static LayerDefinition createBodyLayer()'):]
body = body[:body.index('return LayerDefinition.create(meshdefinition, 128, 128);') + len('return LayerDefinition.create(meshdefinition, 128, 128);')]
for box, (x, grow_x, grow_y, grow_z) in SHELLS.items():
    # La caja puede traer ya su propio hinchado de Blockbench: aquí manda el de la tabla.
    old = re.compile(re.escape(f'addBox({box}, ') + r'new CubeDeformation\([^)]*\)\)')
    rest = box.split(', ', 1)[1]
    body, found = old.subn(f'addBox({x}, {rest}, new CubeDeformation({grow_x}F, {grow_y}F, {grow_z}F))', body)
    if found != 1:
        sys.exit('No encuentro la caja ' + box)
# Solo se admite lo que Blockbench escribe en una malla.
allowed = re.compile(r'^[\sA-Za-z0-9_\-.,;()"=+*{}]*$')
if not allowed.match(body) or re.search(r'\b(Runtime|System|Process|Class|forName|File|import|new (?!CubeDeformation|CubeListBuilder|MeshDefinition))', body):
    sys.exit('La malla trae algo que no es una malla')
open(MESH, 'w', encoding='utf-8').write('''package dev.copperworks.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Generado por tools/knight_armor_assets.py a partir del modelo de Blockbench. No editar a mano. */
final class KnightArmorMesh {
	''' + body + '''
	}
}
''')
