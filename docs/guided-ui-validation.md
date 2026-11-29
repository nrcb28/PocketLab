# PocketLab: interfaz guiada

Cambios sobre validation/alpha11: navegación compacta, contraste de barras del sistema, inicio con accesos descriptivos, ayuda desplegable de sensores, herramientas, adquisición, sesiones y redes. No se modifican motores ni permisos.

## Verificación pendiente en CI/dispositivo
- Compilar :app:assembleDebug, :app:lintDebug y :core:domain:test.
- Revisar navegación, Atrás, fuente al 100%, 150% y 200%, temas claro/oscuro, español e inglés.
- Abrir los 18 instrumentos, incluso los no disponibles; comprobar que Medir/Grabar solo se activan con hardware disponible.
- Abrir las 14 herramientas, verificar textos y controles reales.
- Comprobar Wi-Fi, BLE, simulación local, servicio autorizado, sesiones, exportación y calibración sin regresiones.
- Las nuevas cadenas están en español e inglés; los seis idiomas restantes tienen ayuda nueva en inglés como respaldo explícito hasta disponer de traducciones nativas. Las cadenas anteriores se mantienen.

## Segunda ampliación de UX
- Cambiar modo principiante/avanzado y reiniciar la app: la selección debe persistir; los detalles siguen accesibles.
- Buscar por términos con y sin acento, abrir instrumentos y herramientas desde el centro de ayuda, volver con Atrás.
- Verificar las 18 categorías de instrumentos y sus ejemplos, los 14 enlaces de herramientas y las definiciones offline.
- Verificar permisos Android sin solicitar permisos nuevos al abrir ayuda.
- Comprobar gráfica de señal y FFT, calidad baja y desconocida, y que las estadísticas permanezcan accesibles.

## Asistente y personalización
- Ejecutar LabAdvisorTest; comprobar avisos simultáneos, sin muestras, filtros de dificultad y cursor.
- Seleccionar hasta cuatro accesos, cerrar la app y comprobar persistencia.
- Probar recomendaciones completas y parciales; no iniciar automáticamente la adquisición.
- Diagnóstico de disponibilidad: probar permisos denegados y concedidos, GPS y BLE sin periférico; no confundir disponibilidad con sensor calibrado.
- Inspeccionar la gráfica con el cursor y verificar que no une valores no finitos; el cursor usa orden de muestra y no reconstruye tiempos.
- Asistente determinista local, sin modelo generativo ni diagnóstico metrológico.

## Guided autocalibration
- Unit tests: AutoCalibrationTest. Device tests: horizontal face-up accelerometer, stationary gyro and linear acceleration; reject movement, upside-down accelerometer, low quality, insufficient data and excessive offsets.
- Confirm offset preview replaces rather than adds to existing offsets; gravity remains in accelerometer readings; verify cancellation, screen change, background, stale settings, reset and persistence. No factory calibration or scale correction.
- Verify no session created, no calibration capture concurrent with acquisition, and no existing profiles altered without confirmation. Compare PDF descriptions, overlay toggles and local question library.
- Generative on-device model is not implemented; local questions are a searchable fixed knowledge base.
