#!/bin/bash
# Navega pelo app com as teclas do controle e fotografa cada tela.
set -x
PKG=art.rocchastudio.gtv
mkdir -p fotos
foto() { sleep "${2:-3}"; adb exec-out screencap -p > "fotos/$1.png"; }
tecla() { for k in "$@"; do adb shell input keyevent "KEYCODE_$k"; sleep 0.7; done; }
adb install -r gtv.apk
echo "<map><string name=\"server\">http://10.0.2.2:8000</string><string name=\"user\">u</string><string name=\"pass\">p</string></map>" > gtv.xml
adb shell "run-as $PKG mkdir -p shared_prefs"
adb shell "run-as $PKG sh -c 'cat > shared_prefs/gtv.xml'" < gtv.xml
adb shell am start -n $PKG/.LoginActivity
foto 01-inicio 12
# a primeira tecla só tira o emulador do modo de toque
tecla DPAD_UP
tecla DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_CENTER
foto 02-series-categorias 4
tecla DPAD_CENTER
foto 03-series-capas 4
tecla DPAD_RIGHT DPAD_CENTER
foto 04-detalhes 5
tecla DPAD_CENTER
foto 05-tocando 4
foto 06-proximo 20
sleep 20
foto 07-depois 1
tecla BACK BACK
foto 08-voltou 3
adb shell am force-stop $PKG
adb shell am start -n $PKG/.LoginActivity
foto 09-continuar 10
tecla DPAD_UP DPAD_RIGHT DPAD_RIGHT DPAD_CENTER
sleep 3
tecla DPAD_CENTER
sleep 3
tecla DPAD_RIGHT
for i in $(seq 1 14); do tecla DPAD_DOWN; done
foto 10-rolagem-continua 3
adb logcat -d | grep -E "AndroidRuntime|GTV" > fotos/erros.txt
cp servidor.log fotos/
true
