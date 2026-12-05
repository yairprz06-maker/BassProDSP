# Bass Pro DSP — Android source project v1.8

## Perfil de audio del usuario
- Estéreo Sony Xplod (modelo visible preliminarmente: CDX-GT427UX).
- Receptor Bluetooth AUX.
- Amplificador EASS Huracan 4120 de 4 canales para bocinas (según etiqueta).
- Amplificador Coustic PRO-1MINI monofónico para subwoofers.
- Dos Pioneer TS-W306C de 12 pulgadas, bobina sencilla (SVC) de 4 Ω cada uno.
- El usuario confirma impedancia final reportada de 2 Ω (compatible con dos SVC de 4 Ω en paralelo).

## Potencia indicada en la ficha fotografiada
Coustic PRO-1MINI:
- 400 W RMS x 1 a 4 Ω.
- 800 W RMS x 1 a 2 Ω.
- 1600 W RMS x 1 a 1 Ω.
- Bass Boost 0–12 dB.
- Respuesta 10 Hz–250 Hz.
- Sensibilidad de entrada 0.25–8 V.
- Fusibles 40 A x 3.

Pioneer TS-W306C:
- 400 W RMS nominales por unidad (dato de catálogo del modelo).
- Dos unidades: 800 W RMS nominales en conjunto.

La coincidencia de 800 W RMS a 2 Ω es solo una referencia de ficha. La potencia real depende de tensión de alimentación, instalación, ventilación y distorsión. Ajustar ganancia con método de medición adecuado y evitar clipping; no subir Bass Boost indiscriminadamente.

## Funciones del prototipo
- Reproductor de archivos de audio locales basado en AndroidX Media3.
- Acceso rápido a ajustes Bluetooth de Android.
- Controles de graves y agudos vinculados al efecto Equalizer del sistema cuando está disponible.
- Presets MIXTO, BASS, LOUD y FLAT. MIXTO usa una curva moderada de EQ para balancear impacto y claridad.
- Panel de instalación con 2 Ω reportados y equipos del usuario.

## Límites técnicos importantes
- Bluetooth AUX transmite audio estéreo. No ofrece por sí mismo un canal de control para el estéreo Sony ni los amplificadores.
- Los presets y controles de EQ solo afectan la reproducción local cuando Android expone y aplica el efecto Equalizer a esa sesión. Algunos teléfonos/rutas Bluetooth pueden omitirlo.
- La aplicación todavía no es un DSP multicanal: no controla realmente crossover HPF/LPF, fase, delay, ganancia por amplificador o salidas independientes.
- Para esos controles hace falta un procesador DSP externo compatible con protocolo documentado o desarrollar un motor DSP dentro de una ruta de audio compatible.

## Abrir y compilar
1. Descomprime el ZIP.
2. Abre la carpeta BassProDSP en Android Studio.
3. Sincroniza Gradle y ejecuta en un dispositivo Android.
4. Este paquete contiene el proyecto fuente; no es un APK ya instalado.

Application ID: com.bassprodsp
Version: 1.8
