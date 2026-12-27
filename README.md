<p align="center">
  <img src="docs/images/banner.png" alt="Copperwright, a copper machinery mod for Minecraft" width="100%">
</p>

# <img src="docs/images/logo.png" alt="" width="40" align="top"> Copperwright

**English** · [Español](#español)

A Fabric mod for Minecraft about copper machinery you can watch move. Something like Create, but simpler: every machine has animated parts that really turn, without the hard maths.

## Features

- **Rotational power from 0 to 200 RPM with stress.** Crank, water wheel and large water wheel, windmill, boiler and steam engine, air turbine, redstone motor and flywheel. Shafts, elbows, gearboxes, speed regulators and multipliers carry it to the machines.
- **Machines:** crusher, copper press, mechanical drill, air compressor and an assembler that builds parts from blueprints.
- **Logistics:** conveyor belts with slopes, splitters and smart splitters, mechanical arms, item pipes, an elevator, a quarry and big copper trains you can ride and drive, with stations and route sheets.
- **Water:** pump, pipes, tanks and taps.
- **Oxidation:** every copper part rusts in 4 stages and slows the network behind it, unless you wax it.
- **Robots** that clean rust, harvest crops, guard and repair, controlled from their charging station and beacons.
- **Mechanical armour** with an air-powered jetpack.
- **The Copper Knight:** a boss found in ruins around the world, with its own armour.
- **Guide:** a 3D in-game book (the *Copper Engineer's Manual*) and 72 achievements.
- **Painting:** paint the waxed machines in 16 colours.
- Optional **JEI** support that shows what every machine makes.
- In English and Spanish.

## Requirements

| | |
|---|---|
| Minecraft Java | 26.1.2 |
| Fabric Loader | 0.19.5 or newer |
| Fabric API | Any version for 26.1.2 (built with 0.155.5) |
| Java | 25 |
| JEI | Optional |

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.1.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.
3. Download `copper-works-<version>.jar` from [Releases](../../releases) and put it in `mods`, with only one copy of the mod.

## Build

```
./gradlew build        (Linux/macOS)
gradlew.bat build      (Windows)
```

You need Java 25. The jar ends up in `build/libs/`. `./gradlew runClient` opens the game with the mod loaded. Every push to `main` is built on GitHub Actions, and a `v*` tag publishes a release with the jar.

## License

Source-available under **MIT with the Commons Clause**: you may use, copy, modify and share it, and include it in modpacks, but you may not sell it. See [LICENSE](LICENSE). The boss music has its own license, which does not allow commercial use: see [CREDITS.md](CREDITS.md).

## Contributing

Bugs and ideas go in [Issues](../../issues). See [CONTRIBUTING.md](CONTRIBUTING.md).

---

## Español

Mod de Minecraft para Fabric con maquinaria de cobre que se ve moverse. Algo tipo Create pero más sencillo: cada máquina tiene piezas animadas que giran de verdad, sin los cálculos difíciles.

### Qué tiene

- **Giro de 0 a 200 RPM con estrés.** Manivela, rueda hidráulica y rueda grande, molino de viento, caldera y motor de vapor, turbina de aire, motor de redstone y volante de inercia. Ejes, codos, cajas de engranajes, reguladores y multiplicadores lo llevan a las máquinas.
- **Máquinas:** triturador, prensa de cobre, taladro mecánico, compresor de aire y una ensambladora que fabrica piezas a partir de planos.
- **Logística:** cintas con cuestas, divisores y divisores inteligentes, brazos mecánicos, tuberías de objetos, ascensor, cantera y trenes de cobre grandes en los que te puedes subir y que puedes pilotar, con estaciones y hojas de ruta.
- **Agua:** bomba, tuberías, tanques y grifos.
- **Oxidación:** cada pieza de cobre se oxida en 4 etapas y frena la red detrás de ella, salvo que la enceres.
- **Robots** que limpian el óxido, cosechan, vigilan y reparan, desde su estación de carga y sus balizas.
- **Armadura mecánica** con mochila propulsora de aire.
- **El Caballero de Cobre:** un jefe que se encuentra en ruinas por el mundo, con su propia armadura.
- **Guía:** un libro en 3D dentro del juego (el *Manual del ingeniero de cobre*) y 72 logros.
- **Pintura:** pinta las máquinas enceradas en 16 colores.
- Compatible con **JEI** (opcional), que enseña lo que hace cada máquina.
- En español y en inglés.

### Instalar

1. Instala [Fabric Loader](https://fabricmc.net/use/installer/) para Minecraft 26.1.2.
2. Pon [Fabric API](https://modrinth.com/mod/fabric-api) en la carpeta `mods`.
3. Descarga `copper-works-<versión>.jar` de [Releases](../../releases) y ponlo en `mods`, con una sola copia del mod.

### Compilar

Hace falta Java 25: `./gradlew build` (o `gradlew.bat build` en Windows). El jar queda en `build/libs/`.

### Documentación

- [Documentación del proyecto](docs/documentacion.md): contexto, arquitectura, contenido, modelos, cómo compilar e instalar y lista de pruebas.
- [Hoja de ruta](docs/hoja-de-ruta.md): lo hecho y lo que viene.

### Licencia

**MIT con Commons Clause**: se puede usar, copiar, modificar, compartir y meter en modpacks, pero no vender. Ver [LICENSE](LICENSE). La música del jefe tiene su propia licencia, que no permite usos comerciales: ver [CREDITS.md](CREDITS.md).
