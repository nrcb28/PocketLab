# PocketLab: interfaz guiada

Cambios sobre validation/alpha11: navegación compacta, contraste de barras del sistema, inicio con accesos descriptivos, ayuda desplegable de sensores, herramientas, adquisición, sesiones y redes. No se modifican motores ni permisos.

## Verificación pendiente en CI/dispositivo
- Compilar :app:assembleDebug, :app:lintDebug y :core:domain:test.
- Revisar navegación, Atrás, fuente al 100%, 150% y 200%, temas claro/oscuro, español e inglés.
- Abrir los 18 instrumentos, incluso los no disponibles; comprobar que Medir/Grabar solo se activan con hardware disponible.
- Abrir las 14 herramientas, verificar textos y controles reales.
- Comprobar Wi-Fi, BLE, simulación local, servicio autorizado, sesiones, exportación y calibración sin regresiones.
- Las nuevas cadenas están en español e inglés; restantes idiomas recurren al recurso por defecto hasta traducirse.
