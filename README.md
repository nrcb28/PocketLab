# PocketLab

**Laboratorio científico portátil para Android** · Kotlin · Jetpack Compose · Material 3

PocketLab convierte sensores reales del teléfono en instrumentos científicos. El núcleo funciona offline y no solicita registro ni transmite datos. Este repositorio contiene una segunda implementación **alpha02**, no una versión de publicación validada.

## Funcionalidad inicial

- Inventario de hardware y catálogo de los 12 instrumentos MVP: acelerómetro, giroscopio, magnetómetro, luxómetro, barómetro, vibrómetro, sonómetro, FFT, inclinómetro, brújula, proximidad y altímetro.
- Lecturas físicas con SensorManager y AudioRecord; detección de hardware ausente; permiso de micrófono en contexto.
- Magnitud vectorial, altitud barométrica, RMS/dBFS, FFT radix-2 y ventanas DSP; gráficas de Canvas.
- Studio con selección multisensor, inicio, pausa, reanudación, finalización, referencia monotónica y archivos locales.
- Historial y exportación ZIP con CSV por instrumento y manifiesto JSON mediante Storage Access Framework.
- Tema oscuro científico y navegación inferior.
- Pruebas unitarias DSP y pipeline GitHub Actions para compilar APK debug y AAB release sin firma de publicación.

## Compilación

Requisitos: JDK 17, Android SDK Platform 35, Gradle 8.9, Android Studio compatible con AGP 8.7.3. Se fija un toolchain inicial reproducible; actualizar y validar targetSdk antes de publicar en Google Play.

```bash
gradle :core:domain:test
gradle :app:assembleDebug
gradle :app:bundleRelease
```

Android Studio: abrir la raíz del proyecto y sincronizar Gradle. Si se desea un wrapper local, ejecutar `gradle wrapper --gradle-version 8.9`. No se incluyen binarios de Gradle ni claves.

APK: `app/build/outputs/apk/debug/app-debug.apk`. La CI genera artefactos únicamente cuando la compilación finaliza con éxito.

## Uso

1. Abrir Inicio y comprobar el inventario.
2. En Instrumentos seleccionar un sensor y pulsar Medir o Grabar.
3. En Studio seleccionar sensores compatibles, nombrar el experimento e iniciarlo.
4. Pausar o finalizar; las pausas conservan huecos temporales.
5. En Sesiones exportar un ZIP a una ubicación elegida.

## Estado y limitaciones

El código es una base iterativa de los sprints 1–6, todavía sin validación de compilación ni hardware físico en el momento de la entrega. No se declaran superadas las pruebas de aceptación. No hay mediciones simuladas ni datos de prueba en la interfaz.

- La persistencia inicial utiliza CSV/JSON; Room, DataStore, PLB con CRC y recuperación transaccional están pendientes.
- Audio: dBFS no SPL; FFT fija de 1024 con Hann y solapamiento del 50 %, frecuencia dominante según tasa real y detección de saturación. Sonómetro y FFT comparten micrófono. AudioTimestamp BOOTTIME cuando es plausible; fallback estimado identificado. Espectrograma y calibración pendientes.
- Las tasas son solicitudes, no garantías. No se garantiza medición en segundo plano. La app pausa al dejar primer plano, salvo recreación por orientación.
- Calibración persistente, edición de tasas/referencia, filtros y análisis avanzado, idioma inglés, accesibilidad completa y métricas de rendimiento pendientes.
- Hilt, Room, Navigation Compose y separación de todos los módulos de la PRD pendientes.
- No se incluye GPS, colorímetro, Wi-Fi, BLE ni monetización en esta alpha.
- Nombre provisional: verificar disponibilidad de marca antes de publicar.

Cambios detallados: [CHANGELOG](CHANGELOG.md). Más información: [arquitectura](docs/architecture/overview.md), [matriz de aceptación](docs/testing/acceptance.md), [privacidad](docs/privacy.md).
