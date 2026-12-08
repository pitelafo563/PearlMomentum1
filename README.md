# PearlMomentum

Plugin para Paper 26.3 que devuelve las fisicas de las perlas de ender de 1.21.11:
al teletransportarte con una perla **conservas tu momentum** (en 26.3 Mojang lo resetea a 0).

## Compilar

Requiere Java 25 y Gradle 9.x.

    gradle wrapper      # una sola vez, si no tienes el wrapper
    ./gradlew build

El jar queda en `build/libs/PearlMomentum-1.0.0.jar`. Copialo a `plugins/`.

Si Gradle no encuentra `paper-api:26.3.build.+`, pon una version concreta en
`build.gradle.kts` (por ejemplo `26.3.build.152-beta`; builds en https://papermc.io/downloads/paper).

## Modos

- `native` (por defecto): cancela el teletransporte de la perla y lo repite con
  `TeleportFlag.Relative.VELOCITY_X/Y/Z`, igual que vanilla 1.21.11. Aplica a mano el
  reseteo de fall distance y el dano de la perla (`pearl-damage`).
- `reapply`: respaldo. Deja pasar el teletransporte vanilla y reaplica la velocidad un tick despues.

## Limitaciones conocidas del modo native

- Al cancelar el teletransporte original, otras cosas que hace la perla en ese codigo
  (por ejemplo cooldown de portal o cualquier efecto extra de 26.3) no se replican.
- Los demas plugins ven el evento `ENDER_PEARL` dos veces: el primero cancelado por este plugin y el segundo real.

## Comandos y permisos

- `/pearlmomentum reload` (`pearlmomentum.admin`, por defecto op)
- `pearlmomentum.use` (por defecto todos).
