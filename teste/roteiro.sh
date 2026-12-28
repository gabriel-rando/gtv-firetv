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
adb shell am start -n $PKG/.SplashActivity
foto 00-abertura 1.6
foto 01-inicio 12
# a primeira tecla só tira o emulador do modo de toque
tecla DPAD_UP
tecla DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_CENTER
foto 02-series-fileiras 6
tecla DPAD_CENTER
foto 04-detalhes 5
tecla DPAD_CENTER
foto 05-tocando 4
foto 06-proximo 20
sleep 20
foto 07-depois 1
tecla BACK BACK
foto 08-voltou 3
adb shell am force-stop $PKG
adb shell am start -n $PKG/.SplashActivity
foto 09-continuar 10
tecla DPAD_UP DPAD_RIGHT DPAD_RIGHT DPAD_CENTER
foto 10-fileiras 6
for i in $(seq 1 15); do tecla DPAD_DOWN; done
foto 11-volta-ao-comeco 5
tecla BACK DPAD_RIGHT DPAD_RIGHT DPAD_CENTER
foto 12-busca 3
tecla DPAD_DOWN DPAD_CENTER
foto 13-teclado 4
adb shell input text "titulo"
tecla ENTER
foto 14-resultados 6
tecla BACK BACK
foto 15-voltou-inicio 3
adb shell am force-stop $PKG
sleep 2
adb shell screenrecord --time-limit 7 /sdcard/a.mp4 &
sleep 1
adb shell am start -n $PKG/.SplashActivity
sleep 9
adb pull /sdcard/a.mp4 a.mp4
ffmpeg -loglevel error -i a.mp4 -vf "fps=3,scale=480:-1,tile=4x6" -frames:v 1 fotos/zz-abertura.png
adb logcat -d | grep -E "AndroidRuntime|GTV" > fotos/erros.txt
cp servidor.log fotos/
true
