#!/usr/bin/env bash
set -euo pipefail

# Optimiza un LG K22 (LM-K200 / Android 10 / 2 GB RAM) via ADB sin root.
# Reversible con scripts/restore-k22.sh. Preserva bancos, 2FA, mensajeria y datos.

ADB="${ADB:-adb}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="$ROOT/docs/downloads/K22Turbo-v1.0.apk"

if ! command -v "$ADB" >/dev/null 2>&1; then
  echo "Error: adb no esta en PATH."
  exit 1
fi

SERIAL="${1:-$($ADB devices -l | awk '/dh0lm|LM_K200/ && $2=="device" {print $1; exit}')}"
if [ -z "$SERIAL" ]; then
  echo "No se detecto un LG K22 (LM-K200) autorizado por ADB."
  echo "En Linux agrega la regla udev para fabricante LG (idVendor=1004) y acepta la huella en pantalla."
  exit 1
fi

MODEL="$($ADB -s "$SERIAL" shell getprop ro.product.model | tr -d '\r')"
SDK="$($ADB -s "$SERIAL" shell getprop ro.build.version.sdk | tr -d '\r')"
echo "Dispositivo: $MODEL (SDK $SDK)"

PKGS=(
  com.gameloft.android.ANMP.GloftDOHM com.gameloft.android.ANMP.GloftGHHM
  com.gameloft.android.GloftANPH com.gameloft.android.GloftLBPH com.gameloft.android.GloftMBCF
  com.booking
  com.facebook.appmanager com.facebook.services com.facebook.system
  com.qualcomm.qti.logkit.lite com.qualcomm.qti.qms.service.telemetry
  com.qualcomm.qti.qms.service.connectionsecurity com.qualcomm.qti.qmmi
  com.qualcomm.qti.workloadclassifier com.example.logcatscanner com.example.batterycontorl
  com.huaqin.atcmd com.huaqin.hiddenmenu com.wdstechnology.android.kryten
  com.dsi.ant.server com.lge.nfwlocationattribution
  com.google.android.apps.wellbeing com.google.android.projection.gearhead
  com.google.android.apps.podcasts com.google.android.apps.magazines com.google.android.videos
  com.google.android.apps.tachyon com.google.android.apps.subscriptions.red
  com.google.android.apps.googleassistant com.google.android.apps.work.oobconfig
  com.google.android.apps.restore com.google.android.feedback
  com.google.android.printservice.recommendation com.google.android.marvin.talkback
  com.google.android.onetimeinitializer com.google.android.partnersetup
  com.google.android.setupwizard com.google.android.tag com.google.android.apps.turbo
  com.android.bips com.android.printspooler
  com.android.bookmarkprovider com.android.providers.partnerbookmarks
  com.android.partnerbrowsercustomizations.homepages com.android.dreams.basic
  com.android.egg com.android.protips com.android.traceur
  com.android.wallpaper.livepicker com.android.wallpaperbackup
  com.android.calllogbackup com.android.sharedstoragebackup com.android.backupconfirm
  com.android.cts.ctsshim com.android.cts.priv.ctsshim
  com.android.bluetoothmidiservice com.android.companiondevicemanager
  com.android.htmlviewer com.android.email.partnerprovider
  com.android.simappdialog com.android.managedprovisioning com.android.stk
)

echo "Limpiando bloatware seguro para usuario 0 (${#PKGS[@]} paquetes)..."
REMOVED=0
for p in "${PKGS[@]}"; do
  if $ADB -s "$SERIAL" shell pm uninstall --user 0 "$p" 2>/dev/null | grep -q "Success"; then
    REMOVED=$((REMOVED + 1))
  elif $ADB -s "$SERIAL" shell pm disable-user --user 0 "$p" 2>/dev/null | grep -qi "disabled"; then
    REMOVED=$((REMOVED + 1))
  fi
done
echo "Paquetes limpiados: $REMOVED"

echo "Aplicando perfil nativo 2GB RAM, DNS Privado DoT y tuning TCP/Doze..."
$ADB -s "$SERIAL" shell '
  settings put global private_dns_mode hostname
  settings put global private_dns_specifier one.one.one.one
  settings put global tcp_default_init_rwnd 60
  settings put global wifi_verbose_logging_enabled 0
  settings put global wifi_scan_always_enabled 0
  settings put global ble_scan_always_enabled 0
  settings put global wifi_wakeup_enabled 0
  settings put global wifi_networks_available_notification_on 0
  settings put global wifi_sleep_policy 2
  settings put global mobile_data_always_on 0
  settings put global network_recommendations_enabled 0

  settings put global activity_manager_constants "max_cached_processes=8,background_settle_time=5000,bg_start_timeout=10000,cur_max_cached_processes=8,cur_max_empty_processes=4"
  settings put global device_idle_constants "light_after_inactive_to=45000,light_pre_idle_to=45000,inactive_to=180000,sensing_to=0,locating_to=0,motion_inactive_to=45000"

  settings put global window_animation_scale 0.25
  settings put global transition_animation_scale 0.25
  settings put global animator_duration_scale 0.25
  settings put secure long_press_timeout 250
  settings put secure multi_press_timeout 250
  settings put system screen_off_timeout 120000
  settings put system status_bar_show_battery_percent 1
  settings put global send_action_app_error 0
  settings put secure send_action_app_error 0
  settings put global activity_starts_logging_enabled 0
  settings put global app_standby_enabled 1
  settings put global adaptive_battery_management_enabled 1

  for p in com.facebook.katana com.instagram.android com.linkedin.android \
           com.google.android.googlequicksearchbox com.google.android.apps.maps \
           com.google.android.apps.photos com.google.android.apps.docs \
           com.google.android.apps.youtube.music com.google.android.youtube com.google.android.tts; do
    cmd appops set "$p" RUN_IN_BACKGROUND ignore >/dev/null 2>&1 || true
    cmd appops set "$p" RUN_ANY_IN_BACKGROUND ignore >/dev/null 2>&1 || true
    am force-stop "$p" >/dev/null 2>&1 || true
  done
'

if [ -f "$APK" ]; then
  echo "Instalando K22 Turbo v1.0, permisos nativos y Quick Settings Tile..."
  $ADB -s "$SERIAL" install -r -g "$APK" >/dev/null
  $ADB -s "$SERIAL" shell '
    pm grant com.lgk22.turbo android.permission.WRITE_SECURE_SETTINGS
    pm grant com.lgk22.turbo android.permission.READ_EXTERNAL_STORAGE
    pm grant com.lgk22.turbo android.permission.WRITE_EXTERNAL_STORAGE
    pm grant com.lgk22.turbo android.permission.ACCESS_FINE_LOCATION
    cmd appops set com.lgk22.turbo GET_USAGE_STATS allow
    cmd appops set com.lgk22.turbo WRITE_SETTINGS allow
    cmd package compile -m speed com.lgk22.turbo >/dev/null 2>&1 || true
    cur_tiles=$(settings get secure sysui_qs_tiles)
    tile="custom(com.lgk22.turbo/.K22TileService)"
    case "$cur_tiles" in
      *"$tile"*) ;;
      *) settings put secure sysui_qs_tiles "wifi,$tile,${cur_tiles#wifi,}" ;;
    esac
  '
fi

echo "Compilando Launcher/SystemUI (AOT speed), limpiando caches y ejecutando fstrim..."
$ADB -s "$SERIAL" shell '
  pm trim-caches 999999999999 >/dev/null 2>&1 || true
  sm fstrim >/dev/null 2>&1 || true
  am kill-all >/dev/null 2>&1 || true
  cmd package compile -m speed com.android.launcher3 >/dev/null 2>&1 || true
  cmd package compile -m speed com.android.systemui >/dev/null 2>&1 || true
'
echo "Listo. Reinicia el LG K22 una vez para arrancar limpio."

