# QoL & Skills (NeoForge 1.21.1)

Antes **SecondaryArmor**. Mod id `qolskills`. Mejoras de calidad de vida, árbol de habilidades y un montón de pequeños
añadidos, sin dependencias obligatorias (Curios, JEI, Sodium y Chat Heads se aprovechan si están).

## Qué hace

### Árbol de habilidades (tecla K)
- 5 ramas alrededor del jugador: **Ataque, Fuerza, Defensa, Agilidad y Magia**; los nodos se compran con niveles de XP.
- Armas, herramientas y armaduras piden su tier (madera → piedra → hierro → diamante → netherita); los objetos de mods se
  clasifican solos por su daño o defensa. Tier definitivo para armas, armaduras y herramientas de mods más fuertes que la netherita.
- Ramas extra: arcos, armas de fuego, tridente, escudo, domesticar, vida máxima (+10 corazones por tier), oxígeno, minería
  profunda, multiplicador de XP, libros (encantar libros, opciones de nivel 30), perlas, mesa de encantamientos y pociones.
- Agilidad: **stamina**, **walljump** (agarrarse, trepar, deslizarse y saltar entre paredes) y **dash** (el IV te hace inmune,
  con estelas arcoíris e imágenes residuales).
- Pasivos: menos XP por nivel pasado el 30 y yunque sin "¡Demasiado caro!".

### HUD e interfaz
- HUD nueva en modo **Modern** o **Vanilla**, con capas de color al pasar de 20 de vida, números opcionales, subdivisiones y
  a FPS limitados para que no cueste rendimiento. En Modern la barra rápida mide lo mismo que la vanilla y todo va compacto.
- Modo **Modern** también para los inventarios (cofres, creativo, Curios, armadura secundaria y los de otros mods): fondos
  planos con el color que elijas; los títulos y el botón de ordenar se vuelven claros sobre fondos oscuros.
- Fondos con color por separado: inventario, Curios y armadura secundaria.
- Con el inventario abierto el mundo no se oscurece ni se desenfoca, y puedes seguir andando.
- Engranaje del inventario: color de cada parte (vida, comida, XP, stamina, slots, fondo del inventario, hotbar...) sobre
  una réplica del inventario vanilla, con presets de colores.
- Pantalla de controles nueva: buscador, desplegable por mod, presets y "funciones apagadas"; las teclas de otros mods
  vienen sin asignar.
- Opciones de Minecraft con estilo moderno; los paquetes de recursos solo se recargan al pulsar **Aplicar**.
- **Editor de sonidos** (en Música y sonidos): volumen de cada sonido de 0 a 100 %, con los últimos 60 que sonaron y buscador.
- Bordes de color por calidad o rareza, info de comida como AppleSkin, ping en milisegundos, vida en el tab.
- Sin libro de recetas ni avisos de recetas nuevas (para eso está JEI); JEI solo muestra la lista al buscar.
- Botones de ordenar (tres rayitas) en tu inventario, cofres, cofre de ender, barriles y shulkers.
- Escudo y fuego más bajos en pantalla, capturas (F2) copiadas al portapapeles.
- Página propia en el menú de vídeo de Sodium.

### Equipo y objetos
- **Armadura secundaria**: otra armadura junto a la vanilla, con visibilidad y efectos por pieza.
- **Calidades** (como Tiered): armas, armaduras, escudos, arcos y herramientas salen buenas, normales o malas.
- **Linterna** con batería recargable (luz real en el haz) y farol o linterna colgados del cinturón de Curios.
- **Luz dinámica**: lo que llevas en la mano, el farol del cinturón, objetos tirados y entidades en llamas iluminan.
- **Cristal corazón**: se vincula a otro jugador y muestra dónde está; color a elegir.
- **Cuadros**: imágenes o GIF del portapapeles (o arrastrados) en paredes, techos y suelos, de 1 a 32 bloques, con
  ajustes, filtro pixel art, marco de color e irrompibles. Guardan la imagen al romperlos y se pueden llevar en la cara.
- Mesa de encantamientos: color del brillo del encantamiento. Yunque: nombre con color y renombrar sin gastarlo.
- Objetos que no se apilaban (pociones, perlas, camas, sillas...) se apilan a 64.
- Recetas nuevas de armaduras de caballo y sillas de montar; escudos sin retraso.

### Almacenamiento en red
- **Terminal de almacenamiento**: lista vertical de todo lo que hay en los inventarios conectados (icono, nombre y cantidad),
  buscador por nombre o `@mod`, y estilos Vanilla, Modern y Create (claro y oscuro). Clic: un stack · clic derecho: medio ·
  shift: al inventario · con algo en la mano: lo guarda.
- **Conector direccional** (flechas): lee el inventario de detrás y lo pasa hacia delante; si otro le entra de lado hace una L.
  Sus lados no tocan nada más. **Conector omnidireccional**: une sus 6 caras.
- **Estación de señal**: transmite por un canal los inventarios conectados a terminales a 10 chunks o menos, con vista
  previa de qué bloques o entidades (vagonetas, botes con cofre) transmite e interruptor para apagarla.

### Supervivencia y mundo
- **Derribo**: al morir quedas tirado 100 s y otro jugador te puede revivir; botón para rendirse. Luego queda un
  **cadáver** con todos tus objetos en su sitio.
- **Altura**: oxígeno que baja fuera de la zona segura (Y 0 a Y 200), con respirador; minería profunda más lenta.
- **Tala de árboles** naturales con hacha.
- **Dormir**: el cielo corre hasta que amanece, en tercera persona y con abrazo; camas juntas se ven como cama doble.
- **Animales**: vuelven poco a poco y se agotan en las zonas donde se cazan mucho.
- **Mascotas**: cualquier animal se domestica con su comida; menú propio, nombre con color, hambre y quedarse quieto.
- Dos jinetes por caballo, dar de comer a otro jugador con clic derecho en su cara, trueque directo con aldeanos.

### Social y chat
- **Emojis de Discord** (:fire:, :skull:...) con autocompletado y `/emojis`; también en susurros.
- **Imágenes y GIF en el chat** (Ctrl+V, ruta copiada o arrastrar); se guardan en la carpeta `images/` del servidor,
  donde el admin puede revisarlas y borrarlas.
- Sin reportes de chat ni telemetría; compatible con Chat Heads.
- `/tpa` (con on/off), `/skin`, `/capa`.
- Paquetes de red más grandes (los objetos muy cargados de mods ya no echan del servidor).
- Editor de recetas para operadores: quitar o crear recetas desde el juego.

## Compilar
```
./gradlew build        # el .jar queda en build/libs/
./gradlew runClient    # probar
```
Requiere JDK 21.

## Config
- `config/qolskills-server.toml`: árbol, requisitos y altura.
- `config/qolskills-client.toml`: HUD, colores y luz dinámica.
- `config/qolskills-common.toml`: `secondaryArmorGivesEffects`.

## Portar a otra versión o modloader
Ver [PORTING.md](PORTING.md).

## Créditos
- Emojis: [Twemoji](https://github.com/jdecked/twemoji) (CC-BY 4.0).
- El respirador (textura, modelo de armadura y receta) es un placeholder copiado de
  [Thin Air - Relived](https://modrinth.com/mod/thinair-relived) (Marie, port de Thin Air de Fuzs), licencia MIT.
