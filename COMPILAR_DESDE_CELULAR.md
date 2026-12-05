# Compilar Bass Pro DSP desde un celular Android

Este proyecto incluye un flujo de GitHub Actions para compilar el APK en la nube. No necesitas instalar Android Studio ni Gradle en tu teléfono.

1. En Chrome, entra a https://github.com/ y crea una cuenta o inicia sesión.
2. Crea un repositorio nuevo llamado `BassProDSP`. Puedes dejarlo **Private**.
3. Sube el contenido de esta carpeta `BassProDSP` al repositorio, conservando las carpetas y archivos. Es importante que `.github/workflows/build-apk.yml` quede exactamente en esa ruta.
4. Abre la pestaña **Actions** del repositorio. Si GitHub pregunta si deseas habilitar los workflows, acepta.
5. Selecciona **Build Bass Pro DSP APK** y pulsa **Run workflow**.
6. Espera a que termine correctamente. Abre la ejecución y baja hasta **Artifacts**.
7. Descarga `BassProDSP-debug-apk.zip`, descomprímelo y abre `app-debug.apk` para instalarlo.

Si Android bloquea la instalación, permite temporalmente a Chrome o a tu administrador de archivos instalar aplicaciones desconocidas. Instala únicamente el APK generado por tu propio repositorio.

Este flujo genera un APK **debug** para pruebas e instalación directa. No es una versión firmada para publicar en Google Play.
