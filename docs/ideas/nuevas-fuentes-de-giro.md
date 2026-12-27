# Idea: nuevas formas de generar potencia (idea 25)

Propuesta del 25 de diciembre de 2026. **Ya está en el mod** (las cinco fuentes). Al programarla se ajustaron algunos números: la turbina da **768 SU** (un tanque dura 60 s), la rueda hidráulica grande da **3072 SU**, el motor de redstone da **1024 SU** (1 polvo cada 20 s), la caldera gasta 1 cubo de agua cada 10 s y el molino cambia de velocidad en y = 70. El código manda sobre este documento.

## Cómo se genera hoy

| Fuente | RPM | Fuerza | Qué necesita | Límite |
|---|---|---|---|---|
| **Rueda hidráulica** | 16 | 256 SU | Agua en movimiento en su hueco o tocándola. El agua quieta de una balsa no sirve. | Lenta, y solo donde hay corriente. |
| **Manivela** | 32 | 256 SU | Mantener clic derecho. Cansa: gasta comida, y sin comida no gira. | Hay que estar ahí; no es automática. |

Y lo que hay alrededor:
- La red gira a la velocidad de su **fuente más rápida** y las fuerzas de todas las fuentes **se suman**.
- El **multiplicador** dobla los RPM del tramo que queda detrás, y el **regulador** los baja. El máximo es 200 RPM.
- Las máquinas gastan "SU por RPM": cinta 0,5, brazo y bomba 2, taladro, estación de carga, estación de armadura, panel de la ensambladora y ascensor 4, triturador y prensa 8, compresor 12 y cantera 16.

**El problema.** Solo hay dos fuentes y las dos son flojas. Un triturador a 32 RPM ya gasta 256 SU, lo mismo que da una rueda. Para llevar una fábrica a 128 o 200 RPM hacen falta muchas ruedas en un río o pasarse el día dándole a la manivela. Además, las dos dependen de un sitio (el agua) o del jugador (la comida).

## La idea

Una **escalera de fuentes**, de la más sencilla a la más avanzada, para que cada etapa del mod tenga la suya. Cada una pide algo distinto (viento, agua, combustible, aire, redstone), así que el jugador elige según dónde vive y lo que tiene a mano. Todas son de cobre, se oxidan, se enceran y se ven en las gafas.

| Etapa | Fuente | RPM | Fuerza | Gasta |
|---|---|---|---|---|
| Inicio | Manivela (ya está) | 32 | 256 SU | Comida |
| Inicio | Rueda hidráulica (ya está) | 16 | 256 SU | Nada, pero necesita corriente |
| Inicio | **Molino de viento** | 8 a 32 | 128 SU por vela, hasta 2048 | Nada |
| Media | **Rueda hidráulica grande** | 8 | 3072 SU | Nada, pero necesita más corriente |
| Media | **Caldera y motor de vapor** | 64 | 1024 SU por caldera, hasta 4096 | Combustible y agua |
| Media | **Turbina de aire** | 96 | 512 SU | Aire comprimido |
| Final | **Motor de redstone** | 128 | 768 SU | Redstone |

El **volante de inercia** (idea 4, ya en el mod) no genera: guarda fuerza y la devuelve. Encaja con estas fuentes y se explica al final.

---

## 1. Molino de viento

Ya estaba en la hoja de ruta como "segunda fuente de giro, para no depender del agua". Aquí se desarrolla.

**Cómo se monta.** Un **buje de molino** de cobre en la punta de un eje, y alrededor, **velas de molino** (un bloque nuevo, de lona con marco de cobre) pegadas en cruz o en estrella. Cuantas más velas, más fuerza: **128 SU por vela, de 4 a 16 velas** (512 a 2048 SU). Con menos de 4 no arranca. El molino entero gira en el mundo, como las aspas de verdad.

**Cuánto gira.** Depende de dónde lo pongas, así que se resuelve la decisión abierta de la hoja de ruta ("fijo o según la altura y el clima"): **según la altura y el clima**.

| Altura del buje | RPM |
|---|---|
| Por debajo de y = 64 | 8 |
| De y = 64 a y = 100 | 16 |
| Por encima de y = 100 | 24 |
| Con lluvia | +4 |
| Con tormenta | +8 |

- Necesita **aire libre**: si hay bloques sólidos delante o detrás de las velas, en un radio de 5, baja a la mitad. Así no se esconden molinos dentro de una caja.
- En el Nether no gira (no hay viento). En el End gira a 8.
- Las gafas muestran la altura, el tiempo y si algo le tapa el viento.

**Por qué gusta.** Es gratis, se ve desde lejos y premia construir alto. A cambio, cambia con el tiempo, y eso obliga a usar el regulador o el volante para que la fábrica vaya pareja.

**Receta propuesta.** Buje: lingotes de cobre, un eje de cobre y una caja de engranajes. Vela: lana blanca y palos con un lingote de cobre.

## 2. Rueda hidráulica grande

La rueda de ahora, en grande: **5×5 bloques**, montada en un eje.

- **8 RPM y 1024 SU**: muy lenta pero con mucha fuerza, como un molino de agua de verdad. Con dos multiplicadores llega a 32 RPM.
- Necesita **corriente en al menos 3 de los bloques de abajo** de su círculo. Si solo toca 1 o 2, da la mitad de fuerza.
- El agua que sale de la **bomba** y las **tuberías** del mod sirve si cae en corriente sobre la rueda, así que se puede montar una cascada artificial.
- Se fabrica con 8 ruedas hidráulicas normales alrededor de un eje: no es un objeto nuevo desde cero, es "la siguiente rueda".

**Por qué gusta.** Da un uso a los ríos grandes y a las cascadas, y es la forma "limpia" de mover una fábrica mediana sin gastar nada.

## 3. Caldera y motor de vapor

La primera fuente que **gasta combustible**, y la más fuerte de la etapa media. Encaja con el estilo del mod: cobre, tuberías, vapor y engranajes a la vista.

**Las piezas.**
- **Caldera de cobre** (2×2×2): un hueco para el combustible, un depósito de agua y una chimenea que echa humo. Se llena de agua por **tubería** desde la bomba o el tanque, igual que el compresor.
- **Motor de vapor** (1×1×2, con pistón y biela animados), pegado a la caldera. Sale un eje por su lado.
- Hasta **4 calderas** pegadas mueven el mismo motor. Cada una suma fuerza.

**Cómo funciona.**
- **64 RPM y 1024 SU por caldera** (hasta 4096 SU con 4).
- Combustible: lo mismo que el horno (carbón, carbón vegetal, madera, bloques de carbón, cubo de lava) y lo que dura en el horno es lo que dura aquí.
- Agua: 1 cubo cada 2 minutos por caldera.
- **Sin agua** la caldera se recalienta, pita y se apaga, como el compresor sin agua. **No explota**, para que no destroce la base.
- **Sin combustible** baja la presión poco a poco (unos 5 segundos) en lugar de pararse de golpe.
- El **vapor oxida más deprisa** el motor y las calderas que no estén encerados, así que la cera y el robot limpiador siguen importando.

**Lo visual.** Manómetro con aguja en la caldera, humo en la chimenea, fuego visible por una rejilla, biela que sube y baja al ritmo de los RPM, y un silbido corto al arrancar.

**Receta propuesta.** Caldera: placas de cobre, un horno y un cubo. Motor: placas de cobre, un pistón y una caja de engranajes.

## 4. Turbina de aire

El mod ya fabrica **aire comprimido**: el compresor llena **tanques de aire** con giro y agua, y los usan la mochila y los trenes. La turbina hace lo contrario: **convierte el aire en giro**.

- **96 RPM y 512 SU** mientras le quede aire. Un tanque lleno dura 2 minutos.
- Se le meten tanques de aire en un hueco (hasta 4), o se pega a un **compresor** para que tome el aire de su depósito.
- Con una señal de redstone se enciende y se apaga.

**Para qué sirve.** Es una **batería**: cuando sobra fuerza (de día con mucho viento, o un río que no se usa), el compresor la guarda en tanques, y cuando hace falta, la turbina la devuelve más rápida. Pierde por el camino: el aire que da la turbina mueve menos de lo que costó comprimirlo. También sirve para llevar fuerza a sitios sin agua ni viento, cargando los tanques en otro lado o con el **tren**.

**Receta propuesta.** Placas de cobre, una caja de engranajes, un tanque de aire vacío y una rejilla.

## 5. Motor de redstone

La fuente del final: rápida, compacta y controlable, para las fábricas grandes que quieren llegar a 200 RPM.

- **128 RPM y 768 SU**. Con un multiplicador pasa de 200 (se queda en 200, el máximo de la red).
- Gasta **redstone**: 1 polvo cada 30 segundos, o un bloque de redstone cada 4 minutos y medio. Se carga por un hueco o con un brazo o una cinta.
- **Se controla con redstone**: con señal se para, y un comparador lee cuánta redstone le queda.
- Necesita un **circuito** de la **ensambladora**, así que no se puede hacer al principio.
- Por dentro se ve una bobina de cobre que brilla en rojo y chispas al girar.

**Receta propuesta.** En la ensambladora: placas de cobre, un circuito, un bloque de redstone y una caja de engranajes.

---

## El volante de inercia (idea 4, ya en el mod) con estas fuentes

El volante no genera giro: **guarda la fuerza que sobra** y la devuelve en los picos. Con estas fuentes tiene más sentido:
- Con el **molino**, tapa los ratos en que baja el viento.
- Con la **caldera**, sigue girando unos segundos mientras se recarga combustible.
- Con la **manivela**, guarda unos segundos de giro para no tener que estar dándole sin parar.

El volante ya está en el mod: guarda hasta 20.000 SU·segundo (algo más de un minuto con 256 SU de gasto) y da hasta 1024 SU de golpe, pero en el sitio donde está. La turbina de aire guarda en **tanques que se llevan**, así que sirve para mover fuerza de un sitio a otro, y se pueden apilar muchos tanques para guardar más.

## Reglas comunes

- Todas siguen la regla de hoy: la red gira a la velocidad de la **fuente más rápida** y las **fuerzas se suman**.
- Todas se **oxidan** (pierden fuerza con el óxido, como el resto) y se pueden **encerar** y **pintar**.
- Las **gafas** muestran en cada una sus RPM, su fuerza, lo que gasta y lo que le falta ("sin viento", "sin agua", "sin combustible", "sin aire", "sin redstone").
- Los engranajes de todas se modelan **en 3D**, con dientes de verdad, nunca como un plano.
- Ninguna rompe bloques ni explota.
- JEI mostrará cada fuente con lo que da y lo que gasta (ver [Idea: que JEI muestre todo lo que hacen las máquinas](compatibilidad-jei.md)).

## Orden recomendado

1. **Molino de viento**, que ya estaba en la hoja de ruta y es el que más falta hace (no depende del agua ni de la comida).
2. **Caldera y motor de vapor**, la fuente fuerte de la etapa media.
3. **Rueda hidráulica grande**, que reutiliza casi todo de la rueda de ahora.
4. **Turbina de aire**, que completa al volante (ya hecho) para guardar fuerza.
5. **Motor de redstone**, cuando la ensambladora tenga el circuito.

## Decisiones tomadas

1. **Se pueden mezclar velocidades**, como hasta ahora: la red va a la fuente más rápida y suma las fuerzas.
2. **La caldera no explota.**
3. **El motor de redstone** se dejó en 128 RPM y 1024 SU, gastando 1 polvo cada 20 s (al principio era cada 5 s).
