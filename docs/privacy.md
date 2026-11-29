# Privacidad (borrador alpha)

PocketLab procesa mediciones localmente. El micrófono se utiliza solo al seleccionar Sonómetro o FFT y conceder permiso. La aplicación no guarda el PCM original; almacena los valores procesados si se inicia una grabación. La exportación es voluntaria mediante el selector de archivos de Android. No hay cuenta, anuncios, analítica, conexión a servidores ni permiso INTERNET. Los archivos privados se eliminan al desinstalar o borrar los datos de la app; las copias exportadas deben eliminarse por separado. Revisar esta política y los requisitos de Google Play antes de publicar.

## Alpha05
GPS solicita ubicación precisa únicamente al seleccionar ese instrumento. La posición se guarda localmente si se graba; exportar una sesión puede incluir coordenadas. El medidor Wi-Fi consulta RSSI de la conexión activa y no registra SSID, BSSID ni escanea redes. PDF y ZIP son exportaciones voluntarias. No se solicita ubicación en segundo plano ni permiso INTERNET.

## Alpha06
La cámara se usa para promediar el color central; no se guardan fotografías ni vídeo. BLE solicita permisos en contexto y busca solo periféricos del servicio PocketLab; no almacena direcciones en perfiles ni transmite datos a servidores. La ubicación precisa puede ser requerida por Android 10/11 para el escaneo. Las mediciones BLE no están autenticadas; utilizar dispositivos de confianza.

## Alpha13
On-demand network diagnostics expose local link properties and Wi-Fi scan results, including SSID/BSSID, channel, signal and advertised security. BLE diagnostics list visible advertisements and service UUIDs, and on explicit request list paired classic/LE devices; no hidden services. Results are transient UI state, not session files; no packet capture, remote probing, server transfer or external connection is made. Android may restrict/throttle scans. Location permission for Wi-Fi and older BLE APIs is contextual; INTERNET remains absent.
