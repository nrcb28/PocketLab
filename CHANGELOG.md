# Changelog

## 1.0.0-alpha02
- Fix: pausa/reanudación espera liberación de recursos antes de abrir nuevas suscripciones.
- Fix: selección de instrumentos y permiso pendiente sobreviven a recreación de pantalla.
- Fix: secuencia de archivo continua y huecos observados separados por segmento.
- Fix: liberación del hilo si falla el registro de sensor; FFT valida tamaños y PCM inválido.
- Mejora: sonómetro y FFT desde una sola captura; ventanas solapadas, tasa PCM real, pico dominante, saturación y timestamp estimado explícito.
- Mejora: métricas acumuladas de señal, tasa efectiva, manifiesto periódico y metadatos de audio.
- Mejora: pruebas unitarias de regresión; documentación de límites.

No se declara compilación Android aprobada ni pruebas físicas realizadas. Persistencia PLB/Room, calibración, espectrograma y otros requisitos siguen pendientes. El formato CSV/JSON cambia en sesiones nuevas; sesiones anteriores se exportan sin migración.
