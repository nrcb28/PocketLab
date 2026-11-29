# Changelog

## 1.0.0-beta06 (candidate)
- Compact tool selector, document picker launch failure handling and safer recovery of invalid manifest paths.
- Local bounded ZIP entry SHA-256 verifier, no extraction, explicit missing/mismatched checksum results.
- Reject session directory aliases and symlink stream reads; non-following session deletion, manifest path checks.
- Cooperative cancellation while exporting session ZIP/derived CSV.
- Added checksum verifier unit tests and Android integration assertion. Beta05 CI passed; beta06 pending.


## 1.0.0-beta05 (candidate)
- Correct Camera2 primitive array compile error found in beta04 CI.
- Bounded manual HTTPS response history (20), response timing statistics and CSV export, no extra requests.
- CI resolves and records release runtime dependency inventory.
- Optical tracking rejects multiple sizeable threshold regions and does not bridge missing frames; per-frame CSV export with estimated timestamps, brightness and calibrated image coordinates.
- Multi-page optical/network PDF reports, bounded content and page count.
- Session ZIP SHA256SUMS hashes exact archived entries including derived CSV and warnings; excludes symlink entries. Hashes detect accidental modification, not authenticity.
- Added regression and Android ZIP checksum assertions; CI pending.


## 1.0.0-beta04 (candidate)
- Local video import, first 120 frames, contrast centroid tracking, estimated speed, apparent low-frequency flicker, manual frame navigation.
- Polygon area, grayscale/negative/threshold/mean filters, offline QR text (ZXing), two-line externally calibrated spectral profile.
- CameraX preview with capability-gated Camera2 manual exposure/ISO/focus and PDF optical reports.
- Manual HTTPS baseline comparison and virtual resilience configurable recovery, degraded duration and PDF export; no attack traffic.
- Session recovery canonical-path/UUID guards and recovery of empty interrupted recordings. CI and physical validation pending.


## 1.0.0-beta03 (candidate)
- Camera inspection: 1–8× digital crop magnification, Sobel edge map, Laplacian variance relative sharpness, connected threshold region counts, same-size image differences and calibrated triangle area.
- Processing on bounded 512-pixel previews; threshold changes debounced, no semantic recognition or automatic image alignment. Geometry is planar and approximate.
- Eight-language UI and domain tests added. CI and physical testing pending.


## 1.0.0-beta02 (candidate)
- Camera lab using system preview capture: 32-bin digital luma histogram, mean/contrast, near-black/white fractions, center RGB/HSV and HEX.
- Three adjustable geometry points, segment pixels, image-plane angle and same-plane calibrated length in mm. No 3D accuracy guarantee.
- Local JSON image-statistics export; no image included. Analysis limited to 512-pixel longest edge, off main thread. Camera permission is contextual.
- Eight-language UI, domain tests, Android and physical validation pending.


## 1.0.0-beta01 (candidate)
- System camera preview capture with adjustable optical width markers; manual calibration, no automatic ranging.
- Shared-axis overlay of two sessions, passive network PDF summary, eight experiment presets.
- Bounded descriptive statistics, quartiles, type A/B uncertainty and ordinary least squares with Pearson r and R²; TXT export.
- Live display snapshot and publication reduced to nominal 10 Hz, independent of raw acquisition. Energy improvement not measured.
- Candidate beta only: CI, physical testing, accessibility and production signing gates remain.


## 1.0.0-alpha19
- Detailed device and Android sensor inventory (nominal specifications).
- Manual calibrated optical distance estimator using known distance and pixel widths of the same object. No integrated camera capture or automatic ranging.
- User-selected TXT calculation export and anonymized passive Wi-Fi JSON report.
- Certificate subject, issuer, validity, SHA-256 and cipher suite from existing manual HTTPS check; no added requests or TLS bypass.
- Mean difference for comparable session streams. Graph overlay and additional guided experiments pending.


## 1.0.0-alpha18
- Educational acoustic signal generator: sine, approximate square and triangle, 100–2000 Hz, 1–5 s, band-limited harmonics, fixed low digital amplitude and fade envelope; foreground cancellation.
- Up to 100 labeled events per saved session, monotonic relative timestamps, writer queue and atomic manifest; history navigation and PDF listing.
- Live scalar chart sample windows (45/90/180), zero-inclusive or auto scaling and displayed range. Calculator/converter/formula result copy to clipboard.
- Twelve localized resource keys per language, domain regression tests and expanded Android storage integration. Compilation and physical validation pending.


## 1.0.0-alpha17
- Offline scientific tools: 11 calculation operations, 32 units in nine dimensions, seven evaluable SI formulas, monotonic stopwatch with up to 100 laps and foreground metronome (40–180 BPM).
- Four guided experiments with practical procedures and safety/measurement notes.
- Added finite-result checks, absolute-zero constraint and tests. UI localized in eight languages. Android CI pending.


## 1.0.0-alpha16
- Guías educativas localizadas para los 18 instrumentos: medida, usos y limitaciones, unidad, dimensiones y frecuencia solicitada.
- Catálogo consultable incluso para hardware ausente; adquisición deshabilitada si no disponible.
- Búsqueda por descripción y cuatro plantillas de experimentos con selección de hardware disponible y duración editable.
- 33 recursos nuevos por idioma y pruebas de selección de plantillas. Validación Android pendiente.


## 1.0.0-alpha15
- Expanded offline resilience simulator: virtual outage/degradation/data corruption, stop fault with recovery, local integrity results.
- Separate opt-in low-volume HTTPS health check against an owner-operated private LAN service; no generated load.
- Explicit INTERNET permission for health check only, updated privacy and validation tests. Android CI pending.


## 1.0.0-alpha14
- Offline resilience simulator: configurable 1–300 s synthetic congestion, initial and recovery phases, cancel control and local SHA-256 fixture check.
- Eight-language UI. No traffic generation, real network targeting or resilience certification. Android CI pending.


## 1.0.0-alpha13
- Selected access point passive stability test (30/60/120 s), association observations, RSSI and negotiated link rate, same/overlapping channel neighbor indicators. No generated network load.
- Paired classic/LE Bluetooth device inventory and Android connection validation status.
- Network status, Wi-Fi survey (channel, RSSI, advertised security and result age), generic BLE advertisement scan.
- Foreground only, contextual permissions, eight-language controls, no INTERNET.
- Signed release workflow can publish a verified APK/AAB and certificate information directly to GitHub Releases after signing secrets are configured.
- Channel mapping unit tests; Android and hardware validation pending.


## 1.0.0-alpha12
- Checkpoints de escritura independientes de la llegada de muestras, incluso con sensores eventuales; tiempo activo recuperado identificado como mínimo.
- Registro de instrumentos seleccionados sin datos y aviso en detalle/PDF; prioridad PLB frente a CSV duplicado.
- Permisos parciales: confirmación explícita para continuar con los instrumentos autorizados.
- Validación de dimensiones, valores finitos, timestamps y secuencias antes de almacenar; sin reescritura de muestras.
- CI: remove obsolete SDK `tools` installation from all three workflows after confirmed setup failure; use explicit SDK packages.
- Experimentos con duración activa programada, descripción y etiquetas; parada automática en primer plano.
- Cronómetro monotónico excluye pausas y preparación. Duración total sigue preservando huecos.
- Metadatos de tiempo activo y plan en JSON, historial y PDF; sesiones anteriores compatibles.
- Cinco recursos nuevos por idioma y pruebas de regresión del cronómetro. Android CI pendiente.


## 1.0.0-alpha11 (validation candidate)
- Audio timestamps validated with explicit estimated fallback, stalled read timeout, stale segment rejection.
- Writer callback isolation, bounded manifest reads, export allowlist, explicit backup exclusions.
- Android storage/recovery/export/PDF integration tests; manifest policy and debug APK signature validation in CI.
- Local AudioTiming harness passed; full Android and physical validation pending.


## 1.0.0-alpha10
- Temas claro, oscuro y automático; favoritos persistentes; comparación descriptiva de experimentos en los ocho idiomas.
- Hilo compartido de SensorManager, buffers de orientación reutilizados y agrupación de actualizaciones visuales.
- Lector PLB valida bloques completos sin retener todos los objetos; rechaza dimensiones inválidas antes de reservar el bloque.
- Pruebas de integridad, documentación de validación y limitaciones. Android y firma pendientes.


## 1.0.0-alpha09
- Monitor de CPU por núcleo, heap Java, pico observado y variación de batería; ocho idiomas.
- Apertura de destinos SAF en IO, bloqueo de informes durante adquisición y título acotado.
- Descripciones accesibles en gráficas.
- Prueba de 360.000 registros sintéticos, entradas PLB inválidas y regresión de métricas; script de perfilado ADB.
- Verificación local del cálculo de métricas; build Android y pruebas físicas pendientes.


## 1.0.0-alpha08
- 58 recursos adicionales por idioma; telemetría, estados, calidad, estadísticas, filtros, avisos y contenido de informes PDF localizados.
- StaticLayout para texto PDF con manejo RTL; nombres localizados en historial y PDF.
- Buscador de instrumentos y filtro de disponibilidad, tarjetas de salud, icono de aplicación.
- Corrección de smart cast Kotlin en persistencia de ajustes; verificador de traducciones y artefactos de diagnóstico CI.
- Validación Android, firma y revisión lingüística nativa aún pendientes.


## 1.0.0-alpha07
- Ocho idiomas con 89 recursos compartidos cada uno, nombres de 18 instrumentos, selector persistente y RTL.
- Optimización de RGB y búsqueda de pico FFT; cancelación térmica, timeout BLE y cierre de cámara.
- Validación de ruta de sesión y almacenamiento inicial; bloqueo de operaciones pesadas concurrentes.
- Pruebas de regresión para FFT reutilizada y color; revisión estática documentada. Validación Android y traducción técnica completa pendientes.


## 1.0.0-alpha06
- Colorímetro CameraX: ROI central, RGB/HEX/HSV y muestra de color, procesamiento limitado a 10 Hz.
- BLE v1: descubrimiento filtrado, selección, notificaciones GATT, validación de paquetes y contador; firmware de ejemplo ESP32/Arduino.
- Navegación y acciones principales ES/EN, ajustes visuales y flujo de firma manual seguro.
- Pruebas JVM de color y protocolo; Android y hardware pendientes.


## 1.0.0-alpha05
- Reproducción interactiva de resúmenes históricos, cursor y velocidad ajustable.
- Corrección de carrera al iniciar monitor térmico; comprobación antes de adquirir.
- GPS foreground, RSSI Wi-Fi conectado, temperatura ambiente y humedad opcionales.
- Permisos de ubicación y micrófono contextuales; no se añade INTERNET.
- Informes PDF locales con resumen, gráficos, estadísticas y advertencias.
- Filtros de visualización de movimiento (media móvil y paso bajo), sin modificar datos almacenados.
- Monitorización térmica y batería, pausa preventiva al alcanzar estado severo.
- Corrección de tratamiento escalar de GPS: precisión horizontal, no magnitud de coordenadas.
- Pruebas JVM añadidas; compilación Android y hardware pendientes.


## 1.0.0-alpha04
- Análisis de PLB y CSV anteriores con resumen temporal acotado y preservación de extremos.
- Búsqueda, detalle y eliminación confirmada de sesiones.
- Manifiestos atómicos; recuperación única de sesiones incompletas y eliminación de estadísticas obsoletas.
- Exportación con advertencias sobre archivos dañados; reserva de disco y bloqueo de cambios de tasa PCM en una sesión.
- Protección contra exportación/análisis concurrente y etiquetas de calibración obsoletas.
- Pruebas JVM de resumen temporal; validación Android pendiente.


## 1.0.0-alpha03
- Android 10+ (API 29+), optional sensor declarations, compatibility emulator matrix.
- PLB storage with CRC32 and incomplete-tail recovery, Room session index and calibration profiles, DataStore settings.
- Configurable FFT and window, reusable FFT plan, bounded spectrogram, calibration panel.
- Single bounded IO writer, background preparation guard, metadata and export.
- New PLB/calibration and Android smoke tests; results pending.


## 1.0.0-alpha02
- Fix: pausa/reanudación espera liberación de recursos antes de abrir nuevas suscripciones.
- Fix: selección de instrumentos y permiso pendiente sobreviven a recreación de pantalla.
- Fix: secuencia de archivo continua y huecos observados separados por segmento.
- Fix: liberación del hilo si falla el registro de sensor; FFT valida tamaños y PCM inválido.
- Mejora: sonómetro y FFT desde una sola captura; ventanas solapadas, tasa PCM real, pico dominante, saturación y timestamp estimado explícito.
- Mejora: métricas acumuladas de señal, tasa efectiva, manifiesto periódico y metadatos de audio.
- Mejora: pruebas unitarias de regresión; documentación de límites.

No se declara compilación Android aprobada ni pruebas físicas realizadas. Persistencia PLB/Room, calibración, espectrograma y otros requisitos siguen pendientes. El formato CSV/JSON cambia en sesiones nuevas; sesiones anteriores se exportan sin migración.
