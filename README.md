# Panel de burbujas — proyecto Android

Proyecto Android que muestra el panel web dentro de una aplicación Android mediante WebView. El archivo de interfaz está en `app/src/main/assets/index.html`.

## Generar el APK desde GitHub

Este repositorio incluye GitHub Actions para compilar automáticamente un APK de prueba.

1. Crea un repositorio nuevo en GitHub.
2. Sube **todo el contenido** de esta carpeta (`PanelBurbujasAndroid`) a la raíz del repositorio. No subas solamente el archivo ZIP.
3. Abre la pestaña **Actions** del repositorio y habilita GitHub Actions si GitHub lo solicita.
4. En cada envío a la rama `main` o `master`, el flujo **Construir APK Android** compilará la aplicación. También puedes iniciarlo manualmente desde **Actions → Construir APK Android → Run workflow**.
5. Cuando termine correctamente, abre la ejecución y descarga el artefacto **Panel-de-burbujas-APK**. Dentro estará `app-debug.apk`.
6. Descarga ese APK en tu OnePlus Nord 3 y permite la instalación desde esa fuente si Android lo solicita.

## Compilación local opcional

También puedes abrir esta carpeta en Android Studio, instalar Android SDK Platform 36 y ejecutar **Build → Build Bundle(s) / APK(s) → Build APK(s)**. El APK de depuración se genera en `app/build/outputs/apk/debug/app-debug.apk`.

## Datos del proyecto

- Nombre: Panel de burbujas
- Identificador Android: `mx.panelburbujas.app`
- Versión: `1.0` (versionCode 1)
- SDK mínimo: Android 8.0 (API 26)
- SDK de compilación: Android 16 / API 36
- Orientación: vertical

## Estado funcional actual

La interfaz y el centro de permisos Android están preparados como base de desarrollo. La app usa WebViewAssetLoader para cargar el HTML local de forma segura.

- El centro de permisos solicita cámara, micrófono y notificaciones, y abre las pantallas de acceso especial para No molestar y modificar ajustes del sistema.
- La solicitud de captura de pantalla usa el diálogo oficial de MediaProjection. La autorización no equivale todavía a guardar un vídeo.
- El volumen multimedia y el brillo tienen integración nativa inicial; el brillo requiere conceder el acceso especial correspondiente.
- Los accesos a Wi-Fi, Bluetooth, modo avión, datos móviles y ahorro de batería llevan a las pantallas de Android cuando el sistema lo permite.
- La linterna y la apertura de cámara/calculadora tienen integración inicial.
- La grabadora, el guardado de capturas/vídeos, el cronómetro y los controles multimedia aún requieren desarrollo y pruebas en el teléfono.
- Android limita ciertas operaciones del sistema; conceder permisos no elimina esas restricciones.

## Revisión de diseño

Antes de compilar, puedes abrir `app/src/main/assets/index.html` en un navegador para revisar la interfaz. El APK contiene el mismo HTML que está dentro de esa carpeta.
