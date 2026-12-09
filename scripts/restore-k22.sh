#!/usr/bin/env bash
set -euo pipefail

# Restaura los ajustes y paquetes originales de usuario 0 en LG K22 (LM-K200).
ADB="${ADB:-adb}"
SERIAL="${1:-$($ADB devices -l | awk '/dh0lm|LM_K200/ && $2=="device" {print $1; exit}')}"

if [ -z "$SERIAL" ]; then
  echo "No se detecto un LG K22 (LM-K200) autorizado por ADB."
  exit 1
fi

$ADB -s "$SERIAL" shell '
  wm size reset >/dev/null 2>&1 || true
  wm density reset >/dev/null 2>&1 || true
  cmd device_config delete activity_manager max_cached_processes >/dev/null 2>&1 || true
  settings delete global private_dns_mode
  settings delete global private_dns_specifier
  settings delete global activity_manager_constants
  settings delete global device_idle_constants
  settings delete global tcp_default_init_rwnd
  settings delete global window_animation_scale
  settings delete global transition_animation_scale
  settings delete global animator_duration_scale
  settings put system screen_off_timeout 60000

  for p in $(pm list packages -u | cut -d: -f2 | tr -d "\r"); do
    cmd package install-existing "$p" >/dev/null 2>&1 || true
    pm enable "$p" >/dev/null 2>&1 || true
    cmd appops set "$p" RUN_IN_BACKGROUND allow >/dev/null 2>&1 || true
    cmd appops set "$p" RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 || true
  done
'
echo "Restauracion completada. Reinicia el dispositivo."

