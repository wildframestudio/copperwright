# Idea: que JEI muestre todo lo que hacen las máquinas

Propuesta del 25 de diciembre de 2026. **Ya está en el mod** (versión 1.0.0): el plugin de JEI tiene una categoría para el triturador, la prensa, la ensambladora, la mesa de planos, el compresor, la estación de armadura y el coste de los robots, y páginas de información para la cantera, las mejoras, la baliza, el Caballero y el óxido.

## El problema

Copperwright ya funciona con **JEI** (Just Enough Items): JEI enseña todos los objetos del mod y las recetas de la mesa de trabajo y del horno, porque son recetas normales de Minecraft. Lo que **no** enseña es lo que se fabrica dentro de las máquinas del mod. Esas recetas están escritas en el código del mod, así que JEI no sabe que existen. Por ejemplo, si buscas el hierro triturado, JEI no te dice que sale del triturador.

## Lo que falta en JEI

| Máquina o mecánica | Qué debería enseñar JEI |
|---|---|
| **Triturador** | Cada entrada con su salida y la probabilidad de uno extra (minerales, menas, roca, grava, hueso). |
| **Prensa de cobre** | Lingote de cobre, hierro u oro → su placa, en 3 golpes. |
| **Ensambladora** | Cada receta con sus piezas, el plano que necesita y el resultado (núcleo de robot, motor, circuito...). |
| **Mesa de planos** | Qué planos se pueden dibujar y qué piden. |
| **Compresor de aire** | Tanque vacío + giro + agua → tanque lleno. |
| **Estación de armadura** | Las piezas de la armadura mecánica y lo que cuestan. |
| **Baliza de robot** | Lo que cuesta crear cada robot (limpiador, cosechador, guardián). |
| **Mejoras de robot** | Qué hace cada mejora y a qué robot afecta. |
| **Cantera** | Que con la mejora de triturador integrado los minerales salen triturados, y qué vigas e hitos necesita. |
| **Oxidación** | Panal para encerar, hacha para quitar cera y óxido, y que el robot limpiador limpia. Como una página de información. |
| **Ritual del Caballero** | Espada rota de cobre en el pedestal de las ruinas → el reto del Caballero, y lo que deja al morir. |

## Cómo se haría

1. **Un plugin de JEI dentro del mod.** JEI tiene una forma oficial de que otros mods le añadan sus propias categorías de recetas: el mod registra un plugin, y en él una categoría por máquina con su icono, su fondo y cómo se dibuja cada receta ([guía de JEI](https://github.com/mezz/JustEnoughItems/wiki/Recipe-Categories)).
2. **Una categoría por máquina**, con el dibujo de la máquina como icono. La máquina sale como "catalizador": al pulsar el triturador en JEI, salen todas sus recetas.
3. **Páginas de información** para lo que no es una receta, como la oxidación, la cera o el ritual del Caballero.
4. **Que JEI sea opcional.** El mod tiene que seguir funcionando igual si JEI no está instalado.
5. **Pasar las recetas del triturador y la prensa a JSON** (ya está en la hoja de ruta). Así JEI las lee de los mismos datos que la máquina, y además se pueden cambiar con un datapack. La ensambladora ya guarda sus recetas en un formato de datos, así que es la más fácil.

## Orden recomendado

1. Triturador y prensa, que son las recetas que más se buscan.
2. Ensambladora y mesa de planos.
3. Compresor, estación de armadura, coste de los robots y mejoras.
4. Páginas de información (oxidación, ritual del Caballero, cantera).

## Decisiones para Miguel

1. **¿Solo JEI, o también EMI y REI?** Son otros mods parecidos. Recomiendo empezar por JEI, que es el que usas, y dejar los otros para cuando se publique el mod.
2. **¿Mostrar las recetas de cosas que aún no has desbloqueado?** Por ejemplo la armadura del Caballero, que sale del jefe. Recomiendo mostrarlas todas.
