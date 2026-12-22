<div align="center">

# 🌌 NightHolo Free

**Hologramas con texto, imagen y acciones al hacer clic.**

🆓 **Versión gratis (Free).** Existe una versión Pro de pago con imágenes más realistas.

![Paper](https://img.shields.io/badge/Paper-1.21%2B-a855f7?style=flat-square)
![Java](https://img.shields.io/badge/Java-21%2B-6366f1?style=flat-square)
![Version](https://img.shields.io/badge/versi%C3%B3n-1.3.0-22c55e?style=flat-square)
![Precio](https://img.shields.io/badge/precio-GRATIS%20%7C%20FREE-f472b6?style=flat-square)

</div>

---

## ✨ ¿Qué es?

Hologramas hechos con las pantallas de texto de Minecraft. Pones texto con colores, una imagen y acciones, y el jugador solo tiene que hacerle clic. Sin armor stands y sin pack de recursos.

## 📸 Así se ve

<div align="center">

![Holograma con imagen](imagenes/nightholo-imagen.png)

*Texto con degradado, imagen y texto vivo (`%online%`).*

![Clic en el holograma](imagenes/nightholo-clic.png)

*Al hacer clic suena un sonido, sale un mensaje y se ejecutan las acciones.*

</div>

## 🚀 Características

- 📝 Texto con colores y degradados (MiniMessage)
- 🖼️ **Imágenes** dibujadas con letras de color, desde archivo o desde una URL
- 🖱️ **Acciones al hacer clic**: mensaje, enlace, menú de DeluxeMenus, comandos, sonido y teletransporte
- 🔴 Detección por rayo: el clic no tapa los golpes ni afecta al PvP
- 🔄 **Texto vivo**: `%online%`, `%max%` y placeholders de PlaceholderAPI que se actualizan solos
- 🔒 Permiso opcional por holograma
- 🎁 Presets listos: `default`, `bienvenida`, `menu` y `ranking-hunt` (top de [NightHunt](https://github.com/ronaljavier145-lang/NightHunt))

## 📦 Instalación

1. Descarga el `.jar` desde [Releases](../../releases)
2. Ponlo en la carpeta `plugins` de tu servidor
3. Reinicia el servidor

Requiere **Paper 1.21 o superior** y **Java 21 o superior**. PlaceholderAPI y DeluxeMenus son opcionales.

## 💬 Comandos

Alias: `/nh` · Permiso: `nightholo.admin`

| Comando | Qué hace |
|---|---|
| `/nh create [id] [preset]` | Crea un holograma donde estás |
| `/nh remove [id]` | Lo borra |
| `/nh move [id]` | Lo mueve a tu posición |
| `/nh setline [id] [n] [texto]` | Cambia una línea (`n` nuevo la añade, texto `-` la borra) |
| `/nh setaction [id] [n] [acción]` | Pone una acción |
| `/nh setimage [id] [archivo\|url\|none]` | Pone la imagen |
| `/nh list` | Lista los hologramas |
| `/nh reload` | Recarga todo |

## 🖱️ Acciones

| Acción | Qué hace |
|---|---|
| `[MESSAGE] texto` | Mensaje con colores |
| `[URL] https://...` | Enlace en el chat |
| `[DELUXEMENU] menu` | Abre un menú de DeluxeMenus |
| `[COMMAND] comando` | Lo ejecuta el jugador (`{player}` = su nombre) |
| `[CONSOLE] comando` | Lo ejecuta la consola |
| `[SOUND] sonido vol tono` | Reproduce un sonido |
| `[TELEPORT] mundo x y z [yaw pitch]` | Teletransporta al jugador |

> ⚠️ `[CONSOLE]` corre con todos los permisos. Solo quien tenga `nightholo.admin` puede ponerla.

## 🖼️ Imágenes

Pon el archivo en `plugins/NightHolo/images/` y usa `/nh setimage id archivo.png`. También sirve una URL. El tamaño y los colores se ajustan en `presets.yml`, en la sección `image`.

## 🔨 Compilar

```
mvn package
```

El `.jar` queda en `target/`.

---

<div align="center">

Hecho por **NightFox** · Versión Free · Gratis para todos

</div>
