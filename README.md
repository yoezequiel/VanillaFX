# VanillaFX

Modo inmersivo `/inmersivo` para servidores **Paper** (Java + Geyser/Floodgate). Todo lo visual
son paquetes enviados solo a quien lo activa: el servidor no crea ninguna entidad ni mueve ningún
ítem fuera de su inventario real.

## Compatibilidad

| Paper | Java | Probado con cliente bot |
|---|---|---|
| 1.19.4 (mínima) | 17+ | sí |
| 1.21.11 | 21+ | sí |
| 26.1.2 | 25 | sí |
| 26.4.1 | 25 | sí, a través de ViaBackwards (el bot llega hasta 26.1) |

Las versiones intermedias usan el mismo jar, pero no se han probado una por una. Por debajo de
1.19.4 no existen las entidades Display y el plugin se desactiva solo.

**Requisito:** [PacketEvents](https://modrinth.com/plugin/packetevents) (plugin aparte). Para una
versión nueva de Minecraft normalmente basta con actualizarlo. Opcional: Floodgate.

> PacketEvents 2.15.1 avisa en consola de que no soporta 26.4.1 (llega a 26.4.0). En las pruebas
> funcionó igualmente; actualízalo cuando publiquen la siguiente versión.

## Instalación

1. `mvn clean verify`
2. Copia `target/VanillaFX-1.0.0.jar` y PacketEvents a `plugins/`.
3. Sube `target/VanillaFX-1.0.0-resourcepack.zip` a un enlace de descarga directa.
4. En `plugins/VanillaFX/config.yml` pon `resource-pack.url` y `resource-pack.sha1` (el SHA-1 está
   en `target/VanillaFX-1.0.0-resourcepack.zip.sha1`) y ejecuta `/inmersivo reload`.

Sin pack el plugin funciona igual: el martillo se ve como un pico de hierro y no hay asador.

## Comandos

| Comando | Efecto | Permiso |
|---|---|---|
| `/inmersivo [on\|off]` | Activa o desactiva (se guarda en `players.yml`) | `vanillafx.use` (todos) |
| `/inmersivo cofres\|items\|luces\|estaciones\|fogatas` | Apaga o enciende un efecto | `vanillafx.use` |
| `/inmersivo debug` | Entidades virtuales por jugador, tiempo del motor, MSPT, paquetes | `vanillafx.admin` (op) |
| `/inmersivo reload` | Recarga la configuración | `vanillafx.admin` |

Para medir rendimiento usa además `/spark tps` y `/spark profiler`.

Los jugadores de Bedrock (detectados con Floodgate) no pueden activarlo. Si usas Geyser **sin**
Floodgate, no hay forma de detectarlos.

## Qué hace cada efecto

- **Cofres:** mientras un cofre está abierto, los jugadores cercanos con el modo activo ven su
  contenido dentro. Con **agacharse + click derecho con la mano vacía** se abre sin GUI: un click
  sobre un ítem saca el montón. Se cierra al repetir el gesto, alejarse o pasados 30 s.
- **Ítems caídos:** cuando se posan, se ven acostados en el suelo. La recogida es la de vanilla.
- **Luces:** un bloque `LIGHT` que solo existe en el cliente sigue a quien lleva una fuente de luz.
- **Estaciones:** lo que pones en un yunque o mesa de crafteo aparece encima; al fabricar, un
  martillo golpea.
- **Fogatas:** asador sobre las fogatas encendidas con la comida girando.

## Seguridad

- Antes de sacar un ítem se comprueba distancia (4,5 bloques), línea de visión, cerradura del
  cofre y un `PlayerInteractEvent`, que WorldGuard, RedProtect y similares cancelan si no hay
  permiso. Se probó con un plugin de protección de prueba, **no** con WorldGuard ni RedProtect
  reales: compruébalo en tu servidor antes de abrirlo al público.
- El ítem se mueve del inventario real en el hilo principal; los displays son solo dibujos.
- Los cofres con loot sin generar no se muestran ni se abren sin GUI.
- **Los registros tipo CoreProtect no ven las extracciones sin GUI.** Si los necesitas, pon
  `cofres.direct-take: false`.

## Limitaciones conocidas

- El aspecto visual (posiciones, escalas, modelos y texturas) no se ha revisado con un cliente
  gráfico. Las pruebas verifican paquetes y comportamiento, no cómo se ve.
- Antes de 1.20.3 el cliente no puede descargar un pack: queda cargado, sin efecto, hasta
  reconectar.
- Barriles, cofres de Ender y shulkers no muestran contenido.
- La comida del asador se añade a la que vanilla ya dibuja sobre la fogata.
- No es compatible con Folia.

## Diseño

Cada módulo describe lo que un jugador debería ver (`Spec`) y `Scene` envía solo las diferencias:
aparecer, actualizar o destruir. Así la distancia, la descarga de chunks, los toggles y el límite
de 150 entidades salen del mismo mecanismo. Las animaciones usan la interpolación del cliente
(un paquete por fotograma clave).

Dos decisiones que se apartan de lo habitual:

- Los ítems reales se ocultan con `Player#hideEntity` (el servidor deja de enviar sus paquetes) en
  vez de interceptarlos.
- La luz dinámica corre en el hilo principal: leer bloques desde un hilo asíncrono no es seguro.
