<p align="left">
  <img src="docs/icons/k22-turbo.svg" width="56" height="56" alt="K22 Turbo">
</p>

# LG K22 Turbo — Optimizador Nativo 2 GB RAM

Herramientas ADB y aplicación nativa (`K22 Turbo v1.0`, 33 KB) diseñadas específicamente para **LG K22 (`LM-K200` / `dh0lm`, Qualcomm QM215, 2 GB RAM, Android 10 / API 29, 32-bit `armeabi-v7a`)**.

Página en GitHub Pages: **https://mylnzon58.github.io/lg-k22-turbo/**

## Compatibilidad

| Requisito | Especificación |
| :--- | :--- |
| Modelo | LG K22 (`LM-K200` / `dh0lm`) |
| SoC y arquitectura | Qualcomm QM215 (Snapdragon 215), 2 GB RAM, `armeabi-v7a` |
| Sistema | Android 10 (API 29) sin root |
| Reversibilidad | 100 % reversible con `scripts/restore-k22.sh` |

Preserva apps bancarias, billeteras, autenticadores 2FA, mensajería, cámara, fotos y servicios de Google.

## 1. Preparar el LG K22 en modo desarrollo (antes de conectar)

1. En el LG K22 ve a **Ajustes > Sistema > Acerca del teléfono** y toca **7 veces** en **Número de compilación**.
2. Entra a **Ajustes > Sistema > Opciones para desarrolladores** y activa **Depuración por USB**.
3. Conecta el cable micro-USB de datos a la PC y en la notificación USB elige **Transferencia de archivos**.
4. **Si usas Linux/Ubuntu** y `adb devices` muestra `no permissions`, añade la regla `udev` de LG (`1004`):

```bash
echo 'SUBSYSTEM=="usb", ATTR{idVendor}=="1004", MODE="0666", GROUP="plugdev"' | sudo tee /etc/udev/rules.d/51-lg-android.rules
sudo udevadm control --reload-rules && sudo udevadm trigger --attr-match=idVendor=1004
```

5. Acepta el cuadro **"¿Permitir depuración por USB?"** (marca *Permitir siempre*) en la pantalla del LG K22.

## 2. Instalación recomendada con Antigravity

Con el LG K22 conectado por Depuración USB, abre este repositorio en **Antigravity** y pega esta instrucción:

```text
Tengo un LG K22 (LM-K200, Android 10, 2 GB RAM) conectado por Depuración USB.
Ejecuta scripts/optimize-k22.sh para limpiar bloatware de fábrica, activar el perfil nativo de 2 GB RAM con DNS privado,
liberar cachés con fstrim e instalar K22 Turbo v1.0 con sus permisos ADB y el botón rápido en la barra superior.
```

### Ejecución manual por terminal

```bash
chmod +x scripts/*.sh
./scripts/optimize-k22.sh
```

Para revertir ajustes y restaurar los paquetes del sistema:

```bash
./scripts/restore-k22.sh
```

## Qué incluye K22 Turbo v1.0 (`docs/downloads/K22Turbo-v1.0.apk`)

Aplicación nativa de **33 KB** compilada para API 29, sin anuncios ni servicios residentes:

- **Monitor real de 2 GB RAM + presión zRAM:** muestra RAM disponible y cuántos MB están comprimidos en swap (`zRAM`).
- **Quick Settings Tile (`K22 Turbo`):** botón nativo en la cortina superior de Android 10 para liberar RAM y cachés desde cualquier app en un toque.
- **DNS Privado Android 10 (DNS-over-TLS):** selector en vivo entre **Cloudflare (`1.1.1.1`)**, **AdGuard** (bloqueo de anuncios sin VPN ni gasto de RAM), **Google** y **Auto**.
- **Perfil nativo 2 GB Extremo:** fija tope de 8 procesos en caché (`max_cached_processes=8`) para frenar el swap en zRAM, activa Doze 5× (`device_idle_constants`) y ventana TCP `rwnd=60`.
- **Lanzador Rápido:** libera RAM y zRAM automáticamente antes de abrir apps pesadas.
- **Tema Claro / Oscuro puro (`#000000`)** y selector en vivo de animaciones (`0x`, `0.25x`, `0.5x`, `1x`).

Para compilar el APK desde el código fuente (requiere JDK 17 y Android SDK build-tools):

```bash
./app/build.sh
```

## Qué cambia la optimización nativa

| Área | Cambio aplicado |
| :--- | :--- |
| Bloatware | Desactiva ~60 paquetes de fábrica sin uso (Gameloft, Booking, Digital Wellbeing, Android Auto, telemetría Qualcomm/Huaqin, stubs ocultos de Facebook, asistentes iniciales). |
| Memoria (2 GB RAM) | Limita procesos zombi en caché a 8 (`activity_manager_constants`) y restringe el segundo plano de apps pesadas no críticas. |
| Almacenamiento eMMC | Vacía cachés acumuladas (`pm trim-caches`) y ejecuta `sm fstrim` para recuperar velocidad de escritura. |
| Red y latencia | Activa DNS Privado `one.one.one.one` (DoT), `tcp_default_init_rwnd=60` y apaga escaneos/logs Wi-Fi y BLE. |
| Interfaz | Compilación AOT `speed` en Launcher y SystemUI, animaciones en `0.25x` y toque en `250 ms`. |

## Licencia y privacidad

Código distribuido bajo licencia [MIT](LICENSE). El repositorio no almacena seriales, respaldos ni claves privadas.

