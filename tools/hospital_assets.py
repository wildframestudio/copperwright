"""Copia el arte del robot mecánico y de su baliza hospital (hecho en Blockbench) y añade sus estados a la baliza.
La geometría del robot va aparte, en MechanicRobotModel.java.
Uso: python3 -I tools/hospital_assets.py <carpeta incoming/robot_mecanico>  (desde la raíz del repo)"""
import glob, json, shutil, sys

SRC = sys.argv[1]
A = 'src/main/resources/assets/copperworks/'
BLOCK = 'copperworks:block/'
LAMPS = ['idle', 'work', 'dead', 'off']
OX = ['', '_ox1', '_ox2', '_ox3']
TURNS = {'north': 0, 'east': 90, 'south': 180, 'west': 270}

for path in glob.glob(f'{SRC}/hospital/textures/block/hospital_*'):
    shutil.copy(path, A + 'textures/block/')
for suffix in OX:
    for lamp in LAMPS:
        shutil.copy(f'{SRC}/hospital/models/block/hospital_beacon_{lamp}{suffix}.json', A + 'models/block/')
for suffix in OX + ['_glow']:
    shutil.copy(f'{SRC}/robot/mechanic_robot{suffix}.png', A + 'textures/entity/')
shutil.copy(f'{SRC}/robot/mechanic.animation.json', A + 'animations/')
for name in ('hospital_gui', 'robot_icon_mechanic'):
    shutil.copy(f'{SRC}/gui/{name}.png', A + 'textures/gui/')
for name in ('upgrade_fast_repair', 'upgrade_savings'):
    shutil.copy(f'{SRC}/item/{name}.png', A + 'textures/item/')

# La baliza es la misma pieza: con mecánico se dibuja como hospital.
variants = {}
for stage, suffix in enumerate(OX):
    for index, lamp in enumerate(LAMPS):
        for facing, y in TURNS.items():
            for hospital, model in (('false', 'robot_beacon'), ('true', 'hospital_beacon')):
                variants[f'facing={facing},hospital={hospital},lamp={index},oxidation={stage}'] = {
                    'model': f'{BLOCK}{model}_{lamp}{suffix}', **({'y': y} if y else {})}
json.dump({'variants': variants}, open(A + 'blockstates/robot_beacon.json', 'w'), indent=1)
