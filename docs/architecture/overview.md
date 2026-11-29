# Arquitectura alpha

La especificación PocketLab PRD/SRS 1.0 es la fuente de alcance. La primera implementación se divide en core:domain (Kotlin JVM, contratos y DSP) y app (adaptadores Android, persistencia, ViewModel y Compose). Los adaptadores dependen del dominio, no al revés.

SensorManager → callbackFlow con buffer de 1024 → ViewModel → grabación CSV en IO + StateFlow limitado a ~15 Hz → Compose Canvas.
AudioRecord → bloques PCM16 mono → DSP → Flow → mismo pipeline.

El reloj monotónico de SensorEvent y elapsedRealtimeNanos establece el inicio de sesión. El audio alpha usa el instante de lectura, no una correlación precisa de frame; no se certifica sincronización de audio. Los datos no se interpolan. La escritura periódica reduce la pérdida ante interrupciones, pero no garantiza recuperación íntegra.

## Formato transitorio
Carpeta privada sessions/UUID, CSV por instrumento con timestamp_ns relativo, sensor_id, sequence, quality y v0...vN. manifest.json contiene schemaVersion, sessionId, nombre, duración, estado completo y descripción de streams cuando se finaliza. ZIP preserva archivos tal como se guardaron. La secuencia se reinicia al reanudar; pérdida estimada por huecos dentro de un segmento, no una garantía de contabilidad exacta. La versión PLB de la PRD sigue pendiente.

## Decisiones
- Dos módulos iniciales para reducir complejidad, no la modularización final.
- SDK 35 y Gradle 8.9 fijados para una primera compilación; verificar requisitos vigentes de Play.
- Sin permisos de red ni captura de audio PCM persistente.
- Sin foreground service en esta etapa; adquisición pausada al salir de la actividad.
- No agregar dependencias ni funciones de la versión Pro hasta validación.
