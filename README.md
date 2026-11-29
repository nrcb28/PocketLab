# PocketLab — 1.0.0-beta03

Laboratorio científico portátil offline, Android nativo. Kotlin, Jetpack Compose, Material 3, StateFlow, Room y DataStore.

## Compatibilidad
Android 10 (API 29) y superiores. compileSdk/targetSdk 35, sin maxSdkVersion. Los sensores y el micrófono son opcionales: se detectan en ejecución. No requiere Google Play Services. Las funciones científicas funcionan offline; INTERNET se utiliza únicamente en la comprobación HTTPS voluntaria de un servicio LAN propio. La compatibilidad con dispositivos, ROM de fabricantes y futuras versiones no está certificada hasta ejecutar las pruebas. [Matriz de compatibilidad](docs/testing/compatibility.md).

## Funciones
- Inspección óptica: ampliación digital 1–8×, bordes Sobel, nitidez relativa, regiones conectadas por umbral, mapa de diferencias entre imágenes y área triangular calibrada.
- Laboratorio de cámara: histograma, luminosidad digital, contraste, color central RGB/HSV, medición de segmentos y ángulos, escala calibrada en el plano y exportación JSON de resultados sin foto.
- Candidata beta01: captura óptica por cámara del sistema, ocho experimentos guiados, estadística e incertidumbre, regresión, superposición de sesiones y PDF de estabilidad Wi-Fi. Validación pendiente.
- Inventario de hardware Android, estimación óptica por anchos de imagen introducidos manualmente, exportación TXT de cálculos y JSON de estabilidad Wi-Fi, detalles TLS de la comprobación HTTPS existente.
- Generador educativo de señales acústicas, copia de resultados de cálculo, ventanas de gráfica configurables y marcadores de eventos persistentes en grabaciones.
- Herramientas científicas offline: calculadora, conversor, fórmulas, cronómetro con vueltas y metrónomo; cuatro experimentos guiados.
- Guía educativa de los 18 instrumentos, con aplicaciones, unidades, límites y datos de hardware; disponible incluso sin el sensor físico.
- Cuatro plantillas de Lab Studio que seleccionan únicamente sensores disponibles y proponen una duración editable.
- Analizadores Wi-Fi/BLE, escenarios de resiliencia offline con parada anticipada y comprobación HTTPS de salud manual y limitada.
- 18 instrumentos (12 MVP + GPS, Wi-Fi RSSI, temperatura, humedad, colorímetro y BLE) con hardware real, gráficas, estadísticas y Lab Studio multisensor.
- FFT configurable 1024/2048/4096/8192, tres ventanas, 50% de solapamiento, espectrograma acotado y sonómetro simultáneo.
- Calibración manual de offsets persistente, referencia barométrica editable y SPL estimado solo con referencia externa.
- Grabación PLB little-endian por bloques con CRC32; recuperación de cola truncada al iniciar; Room para índice y perfiles, DataStore para parámetros.
- Colorímetro CameraX RGB/HEX/HSV y sensores BLE con protocolo v1; ejemplos ESP32/Arduino.
- Ocho idiomas: español, inglés, francés, italiano, chino simplificado, ruso, japonés y árabe. Selector en Ajustes, telemetría, estados, controles, estadísticas y contenido principal de PDF traducidos. Los detalles técnicos de diagnóstico mantienen el mensaje original.
- Informes científicos PDF generados localmente, filtros de visualización y pausa térmica preventiva.
- Reproducción interactiva del resumen temporal con cursor, pausa y velocidad 1×/10×/60×.
- Análisis local de sesiones con envolvente mínimo/máximo, estadísticas, búsqueda y eliminación confirmada.
- Exportación ZIP con PLB, CSV derivado, JSON y advertencias de integridad. Las sesiones CSV anteriores se conservan.
- Temas claro, oscuro y del sistema, favoritos persistentes y comparación descriptiva de dos experimentos.
- Panel de rendimiento: CPU del proceso, heap Java y variación de batería; diagnóstico ADB y pruebas de estrés sintéticas.
- Validación temporal de audio, timeout de micrófono y pruebas Android de almacenamiento/exportación.
- Experimentos de duración activa programable (hasta 24 h; 0 sin límite), descripción, etiquetas y parada automática. No adquiere en segundo plano.
- Una sola cola de escritura IO con capacidad 512; hilo compartido de sensores físicos y actualización visual agrupada; FFT con coeficientes y buffers reutilizados; gráficas reducidas sin reducir la resolución de archivos.

## Compilación
JDK 17, Gradle 8.9, Android SDK 35. Abrir la raíz en Android Studio.
```bash
gradle :core:domain:test :app:lintDebug :app:assembleDebug
gradle :app:bundleRelease
```
Generar wrapper local con `gradle wrapper --gradle-version 8.9`. CI en GitHub Actions. AAB de publicación requiere firma y revisión de requisitos Play.

## Límites
Alpha no certificada; compilación e instrumentación pendientes de resultados de CI. No se garantiza precisión metrológica, rendimiento, sesiones de 60 minutos ni compatibilidad de cada ROM. Solo adquisición en primer plano. Recuperación preserva bloques completos, no datos todavía en memoria. Las calibraciones son manuales y no certificadas. Espectrograma es una vista reducida. PLB guarda calidad, tiempo y valores; banderas de audio agregadas en el manifiesto. Pendientes: validación física, perfiles avanzados, reproducción raw de sesiones, Hilt y modularización completa, revisión lingüística y accesibilidad integral. GPS requiere permiso preciso y señal; las coordenadas Float32 tienen precisión limitada. El instrumento Wi-Fi mide RSSI de la conexión activa; el analizador separado muestra redes cercanas y resultados de diagnóstico. Los sensores ambientales dependen del hardware. Colorímetro aproximado sin vista previa ni calibración metrológica; BLE solo protocolo PocketLab v1 sin autenticación. Reproducción raw, traducción completa, pruebas físicas, claves de firma y Pro pendientes.

[Arquitectura](docs/architecture/overview.md) · [Pruebas](docs/testing/acceptance.md) · [Cambios](CHANGELOG.md) · [Privacidad](docs/privacy.md).

[Protocolo BLE](docs/architecture/ble-v1.md) · [Firma y distribución](docs/release.md).

[Revisión de seguridad, rendimiento e idiomas](docs/testing/security-performance.md).

[Validación beta y perfilado físico](docs/testing/beta-validation.md).

[Pre-beta validation](docs/testing/pre-beta.md).
