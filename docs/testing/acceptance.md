# Pruebas de aceptación — estado inicial

No se ha realizado validación física. Las pruebas DSP incluidas deben ejecutarse por Gradle/CI. Ninguna fila se considera aprobada sin evidencia.

| ID | Validación | Estado |
|---|---|---|
| QA-01 | Sensor ausente, sin datos ficticios | Pendiente dispositivo |
| QA-02 | Permisos, resto operativo | Pendiente dispositivo |
| QA-03 | FFT 1 kHz, error ≤ un bin | Test unitario escrito |
| QA-04 | Acelerómetro en reposo | Pendiente dispositivo |
| QA-05 | Magnitud vectorial | Test unitario escrito |
| QA-06 | RMS del seno | Test unitario escrito |
| QA-07 | Grabación 60 min | Pendiente dispositivo |
| QA-08 | Rotación, sesión intacta | Pendiente dispositivo |
| QA-09 | CSV valores y registros | Pendiente integración |
| QA-10 | Reloj común multisensor | Pendiente integración; audio limitado |
| QA-11 | Recuperación de bloques PLB | No implementado |
| QA-12 | Disco lleno | Pendiente integración |
| QA-13 | Modo avión | Pendiente dispositivo |
| QA-14 | Pausa y huecos | Pendiente integración |
| QA-15 | Pantalla apagada | Fuera de alcance alpha |
| QA-16 | Calibración persistente | No implementado |

Registrar dispositivo, Android, versión de app, sensores, tasas observadas, duración, pérdida, memoria y resultado. Probar en cinco teléfonos diferentes según PRD.

## Regresión alpha02

Pruebas JVM añadidas: huecos iniciales e intermedios, reinicio de segmento sin pérdidas ficticias, tasa efectiva, frecuencia dominante y rechazo de PCM inválido. Validar en dispositivo: pausa/reanudación rápida, audio simultáneo, permiso tras rotación, saturación, exportación tras interrupción y precisión BOOTTIME. Los resultados Android siguen pendientes.

## Alpha03 additions

PLB round trip, CRC corruption and truncation tests; manual calibration validation; Android instrumentation smoke tests across API 29–36 configured. All execution results remain pending. Test persistent settings, simultaneous audio, spectra of all sizes, restored incomplete files, storage exhaustion, thermal and memory profiling, and physical measurements before acceptance.

## Alpha04
Pruebas de resumen temporal: extremos, memoria acotada, huecos, entrada inválida y tiempo máximo. Pendiente verificar en Android: análisis de sesiones legacy/PLB, borrado confirmado, falta de espacio, cambios de tasa PCM, advertencias ZIP y recuperación repetida.

## Alpha05
Pruebas JVM: escalar GPS, media móvil y reinicio tras hueco, respuesta a escalón paso bajo. Pruebas físicas pendientes: GNSS sin red, denegación de precisión, Wi-Fi desconectado, ausencia de humedad/temperatura, PDF multipágina, pausa térmica, datos sin filtro en PLB y Android 10–16. No se afirma que estas pruebas Android hayan pasado.

## Alpha06
Tests de RGB/HSV/HEX, paquetes BLE inválidos, secuencias y rollover. Pendiente comprobar cámara trasera, permisos Android 10/11 y 12+, conexión/reconexión BLE, pérdida de paquetes, ausencia de hardware, firmware en placa real, traducción, firma y CI. No se declaran resultados físicos.

## Alpha07
Validar los ocho idiomas y disposición RTL en Android 10–16; pruebas JVM de reutilización FFT y RGB compacto añadidas. Ver security-performance.md. Compilación completa, firma y rendimiento físico no verificados.

## Alpha08
Check language parity with python3 scripts/check_locales.py. Device tests: all eight locales, large font and RTL, PDF pagination and glyphs in Chinese/Japanese/Arabic, catalog search, available-only filtering, session errors and exports. CI now uploads diagnostic reports even after failed builds. Android build results remain pending.

## Alpha09
See beta-validation.md for stress, CPU/heap metrics, accessibility, security and release gates. PerformanceMeter standalone Kotlin checks passed; the new JUnit storage stress and malformed-input tests are written but not executed here. Android/device results pending.

## Alpha10
New tests: malformed record with correct CRC must emit no partial block; excessive dimension count rejected before allocation. Test shared sensor thread under rapid start/pause/stop, theme modes, favorites after restart and descriptive comparison. See beta-validation.md. No claim of Android test execution.
