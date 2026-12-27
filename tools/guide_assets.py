#!/usr/bin/env python3
"""Genera la guía del mod en forma de logros (idea 9): los JSON de advancement/guide y sus textos.

Cada entrada es: (id, padre, icono, cómo se consigue, marco, título y texto en español, título y texto en inglés).
Cómo se consigue: has(...) tener alguno de esos objetos, placed(bloque) colocarlo, CODE lo da el juego desde
Guide.award y TICK nada más entrar (las raíces, para que las pestañas salgan desde el principio).

Uso: python3 tools/guide_assets.py  (desde la raíz del repositorio)
"""
import json
import os

RES = "src/main/resources"
OUT = f"{RES}/data/copperworks/advancement/guide"
LANGS = f"{RES}/assets/copperworks/lang"


def cw(name):
    return name if ":" in name else "copperworks:" + name


def has(*items):
    return {f"has_{i}": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": cw(i)}]}} for i in items}


def has_any(*items):
    """Un solo criterio que se cumple con cualquiera de ellos."""
    return {f"has_{items[0]}": {"trigger": "minecraft:inventory_changed",
                                "conditions": {"items": [{"items": [cw(i) for i in items]}]}}}


def placed(block):
    return {"placed": {"trigger": "minecraft:placed_block", "conditions": {
        "location": [{"condition": "minecraft:block_state_property", "block": cw(block)}]}}}


CODE = {"code": {"trigger": "minecraft:impossible"}}
TICK = {"tick": {"trigger": "minecraft:tick"}}

# id, padre, icono, criterios, marco, es (título, texto), en (título, texto)
ENTRIES = [
    # ---------------------------------------------------------------- Pestaña 1: primeros pasos y energía
    ("root", None, "copper_wrench", TICK, "task",
     ("Copperwright", "La guía del mod. Cada logro te dice qué hacer y cómo: pasa el ratón por encima y sigue las ramas. Con la tecla I ves montarse cada máquina."),
     ("Copperwright", "The mod's guide. Every advancement tells you what to do and how: hover over it and follow the branches. Press I to watch each machine being built.")),
    ("goggles", "root", "copper_goggles", has("copper_goggles"), "task",
     ("Ver por dentro", "Fabrica las gafas de cobre. Con ellas ves la fuerza, el óxido y lo que hay dentro de cada máquina."),
     ("See inside", "Craft the copper goggles. They show the force, rust and contents of every machine.")),
    ("wrench", "goggles", "copper_wrench", has("copper_wrench"), "task",
     ("La llave inglesa", "Marca los contornos, ajusta codos y cintas, repara robots y recoge tuberías y ejes de un golpe."),
     ("The wrench", "Shows outlines, adjusts elbows and belts, repairs robots and picks up pipes and shafts in one hit.")),
    ("linker", "wrench", "copper_linker", has("copper_linker"), "task",
     ("Emparejar", "Con el emparejador haz clic en un bloque o robot, elige en la rueda y haz clic en el otro extremo."),
     ("Linking", "With the linker, click a block or robot, pick from the wheel and click the other end.")),
    ("wax", "root", "minecraft:honeycomb", CODE, "task",
     ("Protegido", "El cobre se oxida y rinde menos. Usa un panal sobre una máquina para encerarla."),
     ("Protected", "Copper rusts and works worse. Use a honeycomb on a machine to wax it.")),
    ("scrape", "wax", "minecraft:iron_axe", CODE, "task",
     ("Como nuevo", "Quita una fase de óxido con un hacha. Las piezas oxidadas van más lentas."),
     ("Good as new", "Scrape a rust stage off with an axe. Rusty parts run slower.")),
    ("paint", "wax", "paint_brush", CODE, "goal",
     ("Manos de pintor", "Brocha en una mano y bote de pintura en la otra: solo se pintan las piezas enceradas."),
     ("Painter's hands", "Brush in one hand, paint can in the other: only waxed parts take paint.")),

    ("shaft", "root", "copper_shaft", has("copper_shaft"), "task",
     ("El primer eje", "Fabrica ejes con lingotes de cobre. Llevan el giro desde una fuente hasta la entrada de una máquina."),
     ("The first shaft", "Craft shafts from copper ingots. They carry rotation from a source into a machine's inlet.")),
    ("crank", "shaft", "copper_crank", CODE, "task",
     ("A mano", "Pon la manivela en la entrada de eje de una máquina y mantén el clic derecho. Da hambre."),
     ("By hand", "Put the crank on a machine's shaft inlet and hold right click. It makes you hungry.")),
    ("water_wheel", "crank", "water_wheel", CODE, "goal",
     ("Agua en movimiento", "Pon la rueda hidráulica donde le pase agua que corre y une un eje a su centro."),
     ("Running water", "Place the water wheel where flowing water passes through it and join a shaft to its hub.")),
    ("large_wheel", "water_wheel", "large_water_wheel", CODE, "task",
     ("La gran rueda", "La rueda de 5×5 necesita corriente en 3 bloques de debajo y da 3072 SU."),
     ("The great wheel", "The 5×5 wheel needs a current under 3 of its blocks and gives 3072 SU.")),
    ("windmill", "water_wheel", "windmill", CODE, "goal",
     ("Viento a favor", "Pon el molino en alto y haz clic derecho con 4 velas o más. Con altura, lluvia o tormenta gira más."),
     ("Fair wind", "Place the windmill up high and right click it with 4 or more sails. Height, rain and storms speed it up.")),
    ("steam_engine", "water_wheel", "steam_engine", CODE, "goal",
     ("A todo vapor", "Pega calderas a un motor de vapor, dales agua por detrás y carbón con clic derecho."),
     ("Full steam", "Put boilers against a steam engine, feed them water from the back and coal with right click.")),
    ("air_turbine", "steam_engine", "air_turbine", CODE, "task",
     ("Aire a presión", "La turbina gira con el aire de un tanque (clic derecho) o de un compresor pegado."),
     ("Pressurised", "The turbine spins on air from a tank (right click) or from an adjacent compressor.")),
    ("redstone_engine", "steam_engine", "redstone_engine", CODE, "task",
     ("Energía roja", "El motor de redstone gasta polvo de redstone. Una señal de redstone lo para."),
     ("Red power", "The redstone engine burns redstone dust. A redstone signal stops it.")),

    ("elbow", "shaft", "copper_elbow", has("copper_elbow"), "task",
     ("Doblar la esquina", "El codo une hasta seis ejes. Con la llave activas o desactivas cada salida."),
     ("Round the corner", "The elbow joins up to six shafts. The wrench opens or closes each end.")),
    ("gearbox", "elbow", "copper_gearbox", has("copper_gearbox"), "task",
     ("A repartir", "La caja de engranajes reparte el giro por sus seis caras. La piden muchas máquinas."),
     ("Share it out", "The gearbox sends rotation out of all six faces. Many machines are built with one.")),
    ("regulator", "gearbox", "copper_regulator", has("copper_regulator"), "task",
     ("A tu ritmo", "El regulador limita la velocidad que deja pasar, de 0 a 200 RPM."),
     ("Your own pace", "The regulator limits the speed it lets through, from 0 to 200 RPM.")),
    ("remote", "regulator", "regulator_remote", has("regulator_remote"), "task",
     ("Sin moverte", "Enlaza el mando a un regulador con el emparejador y cambia su velocidad a distancia."),
     ("From afar", "Link the remote to a regulator with the linker and change its speed from a distance.")),
    ("multiplier", "gearbox", "copper_multiplier", has("copper_multiplier"), "task",
     ("El doble de rápido", "El multiplicador dobla los RPM de lo que va detrás, y eso gasta el doble."),
     ("Twice as fast", "The multiplier doubles the RPM of everything behind it, which also costs double.")),
    ("flywheel", "gearbox", "flywheel", has("flywheel"), "goal",
     ("Guardar fuerza", "El volante de inercia guarda la fuerza que sobra y la devuelve en los picos. Necesita un hueco de 3×3."),
     ("Stored force", "The flywheel saves spare force and gives it back on peaks. It needs a 3×3 space.")),
    ("fast", "shaft", "copper_multiplier", CODE, "goal",
     ("A toda máquina", "Consigue una red girando a 128 RPM o más."),
     ("Full speed", "Get a network turning at 128 RPM or more.")),
    ("overload", "shaft", "minecraft:anvil", CODE, "task",
     ("Demasiado peso", "Si las máquinas piden más SU de los que dan las fuentes, todo se para. Añade fuentes o quita máquinas."),
     ("Too heavy", "If machines ask for more SU than the sources give, everything stops. Add sources or remove machines.")),

    # ---------------------------------------------------------------- Pestaña 2: fábrica
    ("factory", None, "crusher", TICK, "task",
     ("Fábrica", "Máquinas, planos, cintas y agua. Casi todo necesita giro por su entrada de eje."),
     ("Factory", "Machines, blueprints, belts and water. Almost all of them need rotation on their shaft inlet.")),
    ("press", "factory", "copper_press", placed("copper_press"), "task",
     ("La prensa", "Ocupa dos bloques de alto. Dale giro y echa un lingote de cobre, hierro u oro."),
     ("The press", "Two blocks tall. Give it rotation and feed it a copper, iron or gold ingot.")),
    ("plates", "press", "copper_plate", has("copper_plate"), "goal",
     ("Placas", "Tres golpes de prensa dan una placa. Se usan en casi todo lo que viene después."),
     ("Plates", "Three hits of the press make a plate. Almost everything that follows uses them.")),
    ("crusher", "plates", "crusher", placed("crusher"), "task",
     ("Trituradora", "Echa por arriba mineral en bruto, menas, roca, grava o huesos."),
     ("Crusher", "Drop raw ore, ores, stone, gravel or bones into the top.")),
    ("crushed", "crusher", "crushed_copper", has("crushed_copper", "crushed_iron", "crushed_gold"), "task",
     ("Más metal", "Funde los minerales triturados: a veces sale uno de más."),
     ("More metal", "Smelt the crushed ore: sometimes you get an extra one.")),
    ("drill", "plates", "copper_drill", placed("copper_drill"), "task",
     ("Taladro", "Pica el bloque que tiene justo delante."),
     ("Drill", "Mines the block right in front of it.")),
    ("quarry", "drill", "copper_quarry", placed("copper_quarry"), "goal",
     ("La cantera", "Pon 3 hitos y únelos con el emparejador; la cantera va pegada por fuera. Mete vigas y dale giro."),
     ("The quarry", "Place 3 markers and join them with the linker; the quarry goes just outside. Add beams and power.")),
    ("quarry_upgrade", "quarry", "upgrade_diamond_bit", has("upgrade_diamond_bit", "upgrade_silk_touch", "upgrade_crusher"), "task",
     ("Cantera mejorada", "Broca de diamante, toque de seda o triturador integrado: ponlas en el panel de la cantera."),
     ("Better quarry", "Diamond bit, silk touch or built-in crusher: fit them in the quarry's panel.")),
    ("compressor", "crusher", "compressor", placed("compressor"), "task",
     ("Aire comprimido", "Dale agua por arriba y giro por detrás, y abre su panel para meter un tanque de aire."),
     ("Compressed air", "Water on top, rotation at the back, then open its panel and put in an air tank.")),
    ("air_tank", "compressor", "air_tank", has("air_tank"), "task",
     ("Tanque de aire", "Lleno en el compresor, mueve turbinas, la mochila propulsora y los trenes."),
     ("Air tank", "Filled in the compressor, it drives turbines, the jetpack and trains.")),

    ("blueprint_table", "plates", "blueprint_table", placed("blueprint_table"), "goal",
     ("Mesa de planos", "Dibuja en ella los planos en blanco. Cada plano se desbloquea al tener la pieza o la máquina que pide."),
     ("Drafting table", "Draw blank blueprints on it. Each design unlocks once you have the part or machine it asks for.")),
    ("assembler", "blueprint_table", "assembler_panel", placed("assembler_panel"), "goal",
     ("La ensambladora", "Terminal junto a 3 cintas planas en línea y un brazo ensamblador a cada lado de la del medio."),
     ("The assembler", "A terminal beside 3 flat belts in a row and an assembler arm on each side of the middle one.")),
    ("motor", "assembler", "motor", has("motor"), "task",
     ("Un motor", "Mete el plano del motor en la terminal, pon los materiales en la cinta y los brazos lo montan."),
     ("A motor", "Put the motor blueprint in the terminal, feed the belt and the arms build it.")),
    ("circuit", "motor", "circuit", has("circuit"), "task",
     ("Circuito", "Placas de oro y cobre con redstone. Lo piden las bases y las balizas de los robots."),
     ("Circuit", "Gold and copper plates with redstone. Robot stations and beacons need it.")),
    ("robot_core", "circuit", "robot_core", has("robot_core"), "goal",
     ("Núcleo de robot", "Dos circuitos, un motor y placas. Con él se fabrica la estación de armadura."),
     ("Robot core", "Two circuits, a motor and plates. The armor station is built with it.")),

    ("conveyor", "factory", "copper_conveyor", placed("copper_conveyor"), "task",
     ("La cinta", "Lleva objetos, sube y baja cuestas. Con más fuerza los lanza más lejos al final."),
     ("The belt", "Carries items up and down slopes. More speed throws them further at the end.")),
    ("arm", "conveyor", "copper_arm", placed("copper_arm"), "goal",
     ("Un brazo amigo", "Con el emparejador marca de dónde coge y dónde deja: cofres, cintas o máquinas."),
     ("A helping arm", "With the linker, set where it takes from and where it puts: chests, belts or machines.")),
    ("splitter", "conveyor", "belt_splitter", has("belt_splitter", "belt_merger"), "task",
     ("Repartir y juntar", "El divisor reparte una cinta en varias y el unificador las junta."),
     ("Split and merge", "The splitter shares one belt into several and the merger joins them.")),
    ("smart_splitter", "splitter", "smart_splitter", has("belt_filter"), "task",
     ("Cada cosa a su sitio", "Mete hasta 9 objetos en un filtro y ponlo en el divisor inteligente."),
     ("Everything in its place", "Put up to 9 items in a filter and place it in the smart splitter.")),
    ("item_pipe", "conveyor", "item_pipe", placed("item_pipe"), "task",
     ("Por el tubo", "Las tuberías de cristal llevan objetos, por ejemplo de la cantera a un cofre o a una cinta."),
     ("Through the tube", "Glass tubes carry items, for instance from the quarry to a chest or a belt.")),
    ("elevator", "conveyor", "elevator_motor", CODE, "goal",
     ("Arriba y abajo", "Columna de raíles, motor arriba con giro y un hueco de 3×3 delante. Usa el panel ▲▼ o los botones."),
     ("Up and down", "A column of rails, a powered motor on top and a 3×3 gap in front. Use the ▲▼ panel or the buttons.")),

    ("pump", "factory", "water_pump", placed("water_pump"), "task",
     ("Sacar agua", "La bomba flota sobre el agua como un nenúfar. Dale giro."),
     ("Draw water", "The pump floats on water like a lily pad. Give it rotation.")),
    ("water_pipe", "pump", "water_pipe", placed("water_pipe"), "task",
     ("Fontanería", "Las tuberías se conectan solas y llevan el agua hasta las máquinas."),
     ("Plumbing", "Pipes connect by themselves and carry water to your machines.")),
    ("water_tank", "water_pipe", "water_tank", placed("water_tank"), "task",
     ("Reserva", "El tanque guarda agua y enseña el nivel."),
     ("Reserve", "The tank stores water and shows its level.")),
    ("water_tap", "water_tank", "water_tap", placed("water_tap"), "task",
     ("Abre el grifo", "Un grifo de cobre para sacar el agua cuando quieras."),
     ("Open the tap", "A copper tap to pour water whenever you like.")),

    # ---------------------------------------------------------------- Pestaña 3: robots y armadura
    ("robots", None, "robot_beacon", TICK, "task",
     ("Robots y armadura", "Ayudantes que trabajan solos y una armadura mecánica que vuela."),
     ("Robots and armor", "Helpers that work on their own and a mechanical suit that flies.")),
    ("charger", "robots", "copper_charger", placed("copper_charger"), "task",
     ("La base", "La estación de carga recarga a tus robots. Necesita giro."),
     ("Home base", "The charging station recharges your robots. It needs rotation.")),
    ("beacon", "charger", "robot_beacon", placed("robot_beacon"), "task",
     ("La baliza", "Ponla donde quieras que trabaje, emparéjala con la base y ábrela para crear un robot."),
     ("The beacon", "Place it where you want work done, link it to a base and open it to build a robot.")),
    ("cleaner", "beacon", "minecraft:brush", CODE, "goal",
     ("Limpiador", "Crea el robot limpiador: busca piezas oxidadas y las deja como nuevas."),
     ("Cleaner", "Build the cleaner robot: it finds rusty parts and makes them shine.")),
    ("harvester", "beacon", "minecraft:wheat", CODE, "goal",
     ("Cosechador", "Cosecha y replanta. Con el emparejador elige el cofre donde vacía la bolsa."),
     ("Harvester", "Harvests and replants. Use the linker to choose the chest it empties into.")),
    ("guardian", "beacon", "minecraft:iron_sword", CODE, "goal",
     ("Guardián", "Patrulla y defiende a los demás robots de los monstruos."),
     ("Guardian", "Patrols and defends the other robots from monsters.")),
    ("mechanic", "beacon", "minecraft:iron_pickaxe", CODE, "goal",
     ("Mecánico", "Levanta a los robots caídos. Cada reparación gasta placas de cobre."),
     ("Mechanic", "Revives fallen robots. Every repair uses up copper plates.")),
    ("upgrade", "charger", "upgrade_speed", has("upgrade_range", "upgrade_speed", "upgrade_battery", "upgrade_autonomy"), "task",
     ("Mejoras", "Pon mejoras en la base: hay 4 para todos los robots y 2 propias de cada tipo."),
     ("Upgrades", "Fit upgrades in the station: 4 for every robot and 2 for each type.")),

    ("armor_station", "robots", "armor_station", placed("armor_station"), "goal",
     ("El maniquí", "La estación de armadura hace el traje mecánico con placas, redstone y la mochila. Dale giro por detrás."),
     ("The mannequin", "The armor station builds the suit from plates, redstone and the jetpack. Give it rotation at the back.")),
    ("mech", "armor_station", "mech_chestplate", has("mech_chestplate"), "goal",
     ("Armadura puesta", "Clic derecho en el maniquí para ponértela. Con la tecla H te la quitas."),
     ("Suited up", "Right click the mannequin to wear it. Press H to step out.")),
    ("jetpack", "mech", "jetpack", CODE, "challenge",
     ("Despegue", "Pon un tanque lleno (Mayús + clic derecho en la armadura vacía) y mantén el salto en el aire."),
     ("Lift off", "Fit a full tank (sneak + right click the empty suit) and hold jump in mid air.")),

    # ---------------------------------------------------------------- Pestaña 4: trenes y aventura
    ("adventure", None, "copper_locomotive", TICK, "task",
     ("Trenes y aventura", "Trenes de cobre, estaciones y un caballero que espera en unas ruinas."),
     ("Trains and adventure", "Copper trains, stations and a knight waiting in some ruins.")),
    ("rail", "adventure", "copper_rail", placed("copper_rail"), "task",
     ("Vías de cobre", "Coloca vías propias del mod. Hay aguja, vía detectora y vía de freno."),
     ("Copper rails", "Lay the mod's own track. There are switches, detector rails and brake rails.")),
    ("station", "rail", "station_core", placed("station_core"), "task",
     ("La estación", "Ponla junto a la vía y dale nombre. Carga y descarga con los cofres que tenga pegados."),
     ("The station", "Place it by the track and name it. It loads and unloads using the chests next to it.")),
    ("station_deco", "station", "station_floor", placed("station_floor"), "task",
     ("Tu propia estación", "Amplía el suelo y decora con columnas, techo, bancos, faroles y carteles."),
     ("Your own station", "Extend the floor and decorate with columns, roof, benches, lamps and signs.")),
    ("locomotive", "rail", "copper_locomotive", has("copper_locomotive"), "goal",
     ("La locomotora", "Necesita 6 bloques de vía seguida. Funciona con aire comprimido."),
     ("The locomotive", "It needs 6 blocks of straight track. It runs on compressed air.")),
    ("train_ride", "locomotive", "minecraft:saddle", CODE, "task",
     ("Al tren", "Clic derecho en un asiento. En la cabina conduces: W acelera y S frena."),
     ("All aboard", "Right click a seat. In the cab you drive: W speeds up and S brakes.")),
    ("wagons", "locomotive", "cargo_wagon", has("cargo_wagon", "passenger_wagon", "tank_wagon"), "task",
     ("Vagones", "Engancha hasta 4: de carga, de pasajeros o cisterna."),
     ("Wagons", "Couple up to 4: cargo, passenger or tank.")),
    ("route", "locomotive", "route_sheet", has("route_sheet"), "goal",
     ("Con horario", "Apunta las paradas en la hoja de ruta y métela en la locomotora: el tren irá solo."),
     ("On schedule", "Write the stops on a route sheet and put it in the locomotive: the train runs itself.")),

    ("broken_sword", "adventure", "broken_sword", has("broken_sword"), "task",
     ("La espada rota", "Es un botín raro de cofre, sobre todo en las ruinas. Úsala en su pedestal."),
     ("The broken sword", "Rare chest loot, mostly in the ruins. Use it on their pedestal.")),
    ("challenge", "broken_sword", "knight_portal", CODE, "goal",
     ("El reto", "Clic derecho en la espada clavada y acepta. Entra uno solo, y si pierdes adiós a la espada y las gotas."),
     ("The challenge", "Right click the planted sword and accept. One player only, and losing costs the sword and your drops.")),
    ("knight", "challenge", "knight_sword", CODE, "challenge",
     ("El Caballero de Cobre", "Véncelo en sus tres fases. Cúrate cuando hinque la rodilla."),
     ("The Copper Knight", "Beat all three of his phases. Heal while he takes a knee.")),
    ("essence", "knight", "knight_essence",
     has_any("knight_essence", "knight_essence_2", "knight_essence_3", "knight_essence_4"), "goal",
     ("Su esencia", "Cada victoria deja una esencia (de la I a la IV) y lo hace más fuerte. Cada pieza pide la suya."),
     ("His essence", "Each win drops an essence (I to IV) and makes him stronger. Each armor piece needs its own.")),
    ("knight_armor", "essence", "knight_chestplate",
     {f"has_{p}": has(p)[f"has_{p}"] for p in ("knight_helmet", "knight_chestplate", "knight_leggings", "knight_boots")}, "challenge",
     ("Caballero", "Consigue las cuatro piezas de su armadura en la ensambladora."),
     ("Knighted", "Get all four pieces of his armor from the assembler.")),
]

# Las raíces tienen fondo propio; los logros que piden todos sus criterios (y no uno cualquiera).
BACKGROUNDS = {"root": "copperworks:gui/guide/bg_inicio", "factory": "copperworks:gui/guide/bg_fabrica",
               "robots": "copperworks:gui/guide/bg_robots", "adventure": "copperworks:gui/guide/bg_trenes"}
ALL_OF = {"knight_armor"}


def build(entry):
    name, parent, icon, criteria, frame, es, en = entry
    display = {"icon": {"id": cw(icon)},
               "title": {"translate": f"advancements.copperworks.guide.{name}.title"},
               "description": {"translate": f"advancements.copperworks.guide.{name}.description"},
               "frame": frame, "announce_to_chat": False, "show_toast": name not in ("factory", "robots", "adventure")}
    data = {}
    if parent:
        data["parent"] = f"copperworks:guide/{parent}"
    else:
        display["background"] = BACKGROUNDS[name]
    data["criteria"] = criteria
    if len(criteria) > 1 and name not in ALL_OF:
        data["requirements"] = [list(criteria)]
    data["display"] = display
    return data


def main():
    ids = [e[0] for e in ENTRIES]
    assert len(ids) == len(set(ids)), "ids repetidos"
    for name, parent, icon, *_ in ENTRIES:
        assert parent is None or parent in ids[:ids.index(name)], f"{name}: padre {parent}"
        if ":" not in icon:
            assert os.path.exists(f"{RES}/assets/copperworks/items/{icon}.json"), f"{name}: no existe el objeto {icon}"
    for name, _, _, criteria, *_ in ENTRIES:
        for c in criteria.values():
            found = [i["items"] for i in c.get("conditions", {}).get("items", [])] \
                    + [l["block"] for l in c.get("conditions", {}).get("location", [])]
            for item in [x for f in found for x in (f if isinstance(f, list) else [f])]:
                short = item.split(":")[1]
                assert os.path.exists(f"{RES}/assets/copperworks/items/{short}.json"), f"{name}: no existe {item}"
    for background in BACKGROUNDS.values():
        assert os.path.exists(f"{RES}/assets/copperworks/textures/{background.split(':')[1]}.png"), background
    os.makedirs(OUT, exist_ok=True)
    for entry in ENTRIES:
        with open(f"{OUT}/{entry[0]}.json", "w", encoding="utf-8") as f:
            f.write(json.dumps(build(entry), indent=2, ensure_ascii=False) + "\n")
    for code, pick in (("es_es", 5), ("en_us", 6)):
        path = f"{LANGS}/{code}.json"
        raw = open(path, encoding="utf-8").read()
        lang = json.loads(raw)
        for entry in ENTRIES:
            title, text = entry[pick]
            lang[f"advancements.copperworks.guide.{entry[0]}.title"] = title
            lang[f"advancements.copperworks.guide.{entry[0]}.description"] = text
        indent = raw.split("\n")[1][:len(raw.split("\n")[1]) - len(raw.split("\n")[1].lstrip())]
        with open(path, "w", encoding="utf-8") as f:
            f.write(json.dumps(lang, indent=indent, ensure_ascii=False) + ("\n" if raw.endswith("\n") else ""))
    print(len(ENTRIES), "logros")


if __name__ == "__main__":
    main()
