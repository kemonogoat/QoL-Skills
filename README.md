# QoL & Skills (NeoForge 1.21.1)

Antes **SecondaryArmor**. Mod id `qolskills`.

## Habilidades (estilo Reskillable)
Ataque, Defensa, Minería, Recolección, Agricultura, Construcción, Agilidad y Magia. Se suben con niveles de XP desde el botón
de la flecha (debajo del casquito, en el inventario) o con la tecla **K**. Armas, herramientas y armaduras piden niveles
(escritos en la config o automáticos por material: hierro ~5, diamante ~15, netherita ~25). Cada nivel da un pequeño bonus.
Config: `config/qolskills-server.toml`. Comandos: `/skills set <jugador> <habilidad> <nivel>`, `/skills reset <jugador>`.

## Stamina
Barrita amarilla encima de la de experiencia: correr la gasta; a 0 no puedes correr hasta el 40 %; llena del todo parpadea
en blanco y se gasta un poco más lento. Se rellena más rápido quieto. La Agilidad reduce el gasto.

## Armadura secundaria
Segunda armadura junto a la vanilla. Botón casquito dentro de la caja del jugador (gris oscuro = cerrado, gris = abierto).
En cada slot, estilo Curios: puntito arriba a la derecha = visibilidad (también en la armadura vanilla); abajo a la derecha = check (efecto activo) / X (efecto negado) / candado (el servidor desactiva los efectos).

## Compilar
```
./gradlew build        # el .jar queda en build/libs/
./gradlew runClient    # probar
```
Requiere JDK 21. Si `neo_version` (gradle.properties) o la versión de `net.neoforged.moddev` (build.gradle) no resuelven, pon las últimas de https://projects.neoforged.net/neoforged/neoforge y https://projects.neoforged.net/neoforged/moddevgradle

## Config
`config/qolskills-common.toml` → `secondaryArmorGivesEffects = false|true` (false = candado "Server disables secondary effect")

## Portar a otra versión o modloader
Ver [PORTING.md](PORTING.md).

## Créditos
El respirador (textura, modelo de armadura y receta) es un placeholder copiado de
[Thin Air - Relived](https://modrinth.com/mod/thinair-relived) (Marie, port de Thin Air de Fuzs), licencia MIT.
