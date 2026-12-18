# QoL & Skills

Mod para **NeoForge 1.21.1** que combina un árbol de habilidades completo con un amplio conjunto de mejoras de calidad de vida, interfaz, equipo, supervivencia y juego en grupo. Anteriormente conocido como **SecondaryArmor** (mod id `qolskills`).

No tiene dependencias obligatorias. Se integra con **Curios, JEI, Sodium y Chat Heads** cuando están instalados.

## Características

### Árbol de habilidades
- Cinco ramas principales: **Ataque, Fuerza, Defensa, Agilidad y Magia**, desbloqueadas con niveles de experiencia (tecla **K**).
- Progresión por tiers (madera → piedra → hierro → diamante → netherita) para armas, herramientas y armaduras. Los objetos de otros mods se clasifican automáticamente según su daño o defensa.
- Ramas adicionales: arcos, armas de fuego, tridente, escudo, domesticación, vida máxima, oxígeno, minería profunda, multiplicador de experiencia, encantamiento, perlas y pociones.
- Movilidad avanzada: **stamina**, **walljump** (agarre, escalada, deslizamiento y salto entre paredes) y **dash**.
- Pasivas: menor coste de experiencia por encima del nivel 30 y yunque sin límite de coste.

### Interfaz
- HUD rediseñado en modo **Modern** o **Vanilla**, con capas de vida, valores numéricos opcionales y renderizado a FPS limitados.
- Inventarios en estilo Modern (incluidos los de otros mods), con colores personalizables por elemento y presets.
- El mundo no se oscurece con el inventario abierto y se puede seguir caminando.
- Pantalla de controles con buscador, filtro por mod y presets.
- **Editor de sonidos** con volumen individual por sonido.
- Bordes por rareza, información nutricional, ping en milisegundos, vida en la lista de jugadores, botones de ordenar en contenedores, capturas copiadas al portapapeles y página propia en el menú de vídeo de Sodium.

### Equipo y objetos
- **Armadura secundaria** con visibilidad y efectos configurables por pieza.
- **Calidades** aleatorias para armas, armaduras, escudos, arcos y herramientas.
- **Luz dinámica** para objetos en mano, objetos en el suelo y entidades en llamas; **linterna** recargable y faroles de cinturón (Curios).
- **Cuadros** con imágenes o GIF desde el portapapeles, de 1 a 32 bloques, con filtro pixel art y marco de color.
- **Cristal corazón** que vincula a dos jugadores y muestra su ubicación.
- Apilado a 64 de objetos que antes no se apilaban, nuevas recetas y personalización del yunque y la mesa de encantamientos.

### Almacenamiento en red
- **Terminal de almacenamiento** con vista unificada de inventarios conectados, búsqueda por nombre o `@mod` y estilos Vanilla, Modern y Create.
- **Conectores** direccionales y omnidireccionales.
- **Estación de señal** para transmitir inventarios a terminales en un radio de 10 chunks.

### Supervivencia y mundo
- **Sistema de derribo:** al caer, otro jugador dispone de 100 segundos para reanimarte; después queda un **cadáver** con todo el inventario.
- **Altitud:** oxígeno limitado fuera de la zona segura (Y 0 a Y 200), con respirador.
- **Tala de árboles** completa con hacha y sueño con aceleración del ciclo día/noche.
- **Fauna dinámica:** los animales se agotan en zonas de caza intensiva y se recuperan con el tiempo.
- **Mascotas:** cualquier animal se puede domesticar con su comida, con menú propio, hambre y órdenes.

### Social y chat
- **Emojis de Discord** con autocompletado y `/emojis`.
- **Imágenes y GIF en el chat**, almacenados en el servidor para su moderación.
- Sin reportes de chat ni telemetría; comandos `/tpa`, `/skin` y `/capa`; paquetes de red ampliados para objetos con muchos datos.
- Editor de recetas para operadores.

## Configuración

- `config/qolskills-server.toml`: árbol de habilidades, requisitos y altitud.
- `config/qolskills-client.toml`: HUD, colores y luz dinámica.
- `config/qolskills-common.toml`: efectos de la armadura secundaria.

## Compilación

Requiere JDK 21.

```
./gradlew build        # el .jar se genera en build/libs/
./gradlew runClient    # cliente de prueba
```

Para portar el mod a otra versión o modloader, consulta [PORTING.md](PORTING.md).

## Créditos

- Emojis: [Twemoji](https://github.com/jdecked/twemoji) (CC-BY 4.0).
- Respirador (textura, modelo y receta) basado en [Thin Air - Relived](https://modrinth.com/mod/thinair-relived) (Marie, port de Thin Air de Fuzs), licencia MIT.

## Licencia

Distribuido bajo la [Apache License 2.0](LICENSE). El software se proporciona «tal cual», sin garantías de ningún tipo. Los recursos de terceros indicados en Créditos conservan sus licencias originales.
