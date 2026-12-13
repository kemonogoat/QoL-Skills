# QoL & Skills (antes SecondaryArmor): guía para portar

Base actual: **NeoForge 1.21.1**, Java 21, ModDevGradle. Sin dependencias.
Unas 800 líneas en total: la lógica es pequeña y casi todo lo que cambia entre versiones está aislado en `mixin/`, `Net` y `client/ClientUI`.

## Mapa del código
| Archivo | Qué hace | ¿Depende de versión/loader? |
|---|---|---|
| `QolSkills` | Entrada del mod, registra el attachment de datos, config, red y UI | **Sí** (loader) |
| `CosmeticData` | 4 piezas + bits de visibilidad/efecto, guardado en NBT | Poco (`HolderLookup.Provider` en 1.20.5+) |
| `CosmeticContainer` / `CosmeticSlot` | Contenedor y slots del menú (solo admiten la pieza de su hueco) | Poco |
| `ServerEvents` | Atributos de la armadura secundaria, sincronización al entrar/morir/cambiar de dimensión | **Sí** (nombres de eventos) |
| `Net` / `client/ClientNet` | Paquetes: sync (S→C), toggle y set creativo (C→S) | **Sí** (API de red) |
| `Config` | `secondaryArmorGivesEffects` | **Sí** (sistema de config) |
| `mixin/InventoryMenuMixin` | Añade los 4 slots al inventario del jugador | Firma del constructor de `InventoryMenu` |
| `mixin/*LayerMixin` | Dibuja la pieza secundaria en lugar de la vanilla (si es visible) | Nombres/firmas de render |
| `mixin/SlotWrapperAccessor` | Desenvuelve los slots del inventario creativo | Clase interna del creativo |
| `client/ClientUI` | Botón casquito, panel, puntitos, check/X, candado | `GuiGraphics`, sprites (`blitSprite` 1.20.2+) |

## Otra versión de NeoForge (1.20.5 → 1.21.x)
1. `gradle.properties`: `minecraft_version`, `neo_version`; `build.gradle`: versión de `net.neoforged.moddev`.
2. Compilar y arreglar los mixins que fallen (Mixin avisa con el nombre del método que no encuentra).
3. 1.21.2+: `HumanoidArmorLayer` usa `RenderState` en vez de la entidad → reescribir los 3 mixins de capas.

## NeoForge/Forge 1.20.1 – 1.20.4
- Ítems con NBT en vez de componentes: `CosmeticData` guarda con `ItemStack.save(tag)` / `ItemStack.of(tag)`.
- Forge 1.20.1 no tiene attachments: usar una **Capability** (`AttachCapabilitiesEvent<Entity>` + `ICapabilitySerializable`), copiarla en `PlayerEvent.Clone`.
- Red: `SimpleChannel` (Forge) en lugar de `CustomPacketPayload` + `PayloadRegistrar`.
- `blitSprite` no existe antes de 1.20.2: usar una textura única y `blit(tex, x, y, u, v, w, h)`.
- `ResourceLocation.fromNamespaceAndPath` → `new ResourceLocation(ns, path)`.
- Config: `ForgeConfigSpec` en vez de `ModConfigSpec` (misma forma).

## Fabric (cualquier versión)
- Entrada: `ModInitializer` + `ClientModInitializer`, `fabric.mod.json` en vez de `neoforge.mods.toml`.
- Datos del jugador: **Cardinal Components** o, en 1.21+, `AttachmentRegistry` de Fabric API (`copyOnDeath()` existe igual).
- Red: `PayloadTypeRegistry` + `ServerPlayNetworking` / `ClientPlayNetworking` (los records `CustomPacketPayload` se reutilizan tal cual en 1.20.5+).
- Eventos: `ServerPlayerEvents.AFTER_RESPAWN`, `ServerEntityEvents`, `ServerPlayConnectionEvents.JOIN`.
- UI: los eventos de pantalla de NeoForge (`ContainerScreenEvent`, `ScreenEvent`) → `ScreenEvents.afterRender` / `ScreenMouseEvents.allowMouseClick` de Fabric API, o un mixin a `AbstractContainerScreen.render`.
- Atributos: `getAttributeModifiers` vía `ItemAttributeModifiers` (1.20.5+) es vanilla, no cambia.
- Config: un JSON/TOML propio (o Cloth Config); es una sola opción.
- Los mixins se quedan igual (Fabric usa los mismos con mapeos Mojang si usas Loom con `officialMojangMappings()`).

## Comprobar después de portar
- Abrir el inventario: casquito, panel, puntitos y check/X/candado en su sitio.
- Equipar, morir con keepInventory, cambiar de dimensión: las piezas se conservan y se sincronizan.
- Servidor con `secondaryArmorGivesEffects=false`: solo visual y candado negro.
