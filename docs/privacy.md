# Privacidad (borrador alpha)

PocketLab procesa mediciones localmente. El micrófono se utiliza solo al seleccionar Sonómetro o FFT y conceder permiso. La aplicación no guarda el PCM original; almacena los valores procesados si se inicia una grabación. La exportación es voluntaria mediante el selector de archivos de Android. No hay cuenta, anuncios, analítica, conexión a servidores ni permiso INTERNET. Los archivos privados se eliminan al desinstalar o borrar los datos de la app; las copias exportadas deben eliminarse por separado. Revisar esta política y los requisitos de Google Play antes de publicar.

## Alpha05
GPS solicita ubicación precisa únicamente al seleccionar ese instrumento. La posición se guarda localmente si se graba; exportar una sesión puede incluir coordenadas. El medidor Wi-Fi consulta RSSI de la conexión activa y no registra SSID, BSSID ni escanea redes. PDF y ZIP son exportaciones voluntarias. No se solicita ubicación en segundo plano ni permiso INTERNET.

## Alpha06
La cámara se usa para promediar el color central; no se guardan fotografías ni vídeo. BLE solicita permisos en contexto y busca solo periféricos del servicio PocketLab; no almacena direcciones en perfiles ni transmite datos a servidores. La ubicación precisa puede ser requerida por Android 10/11 para el escaneo. Las mediciones BLE no están autenticadas; utilizar dispositivos de confianza.

## Alpha13
On-demand network diagnostics expose local link properties and Wi-Fi scan results, including SSID/BSSID, channel, signal and advertised security. BLE diagnostics list visible advertisements and service UUIDs, and on explicit request list paired classic/LE devices; no hidden services. Results are transient UI state, not session files; no packet capture, remote probing, server transfer or external connection is made. Android may restrict/throttle scans. Location permission for Wi-Fi and older BLE APIs is contextual; INTERNET remains absent.

## Alpha15 (current)
The INTERNET permission is now declared solely for an explicit user-initiated HTTPS HEAD health check on an owner-controlled private IPv4 LAN service. No background requests, telemetry, redirects, public addresses or generated load. TLS verification remains enabled; no request body. One request in flight and a 30-second global cooldown. The simulation remains entirely offline; the health check is separate. The older no-INTERNET statements describe earlier versions. Request IP and result remain transient UI state.

## Alpha19
Manual optical calculation does not access camera images. Hardware inventory reads nominal sensor and device properties locally, not unique serial numbers. Optional TXT and Wi-Fi JSON exports use the Android document picker. Wi-Fi reports omit network identifiers; selected service certificate metadata is displayed transiently from the existing HTTPS check. No extra network requests.

## Beta01 candidate
Optical capture now optionally invokes the system camera with explicit permission. PocketLab holds only two returned preview bitmaps in transient UI memory; no upload or persistence by PocketLab. The camera app may have its own behavior and privacy policy. Wi-Fi PDF summary omits network identifiers. Statistical inputs are processed locally; export is voluntary.

## Beta02 camera lab
Explicit system camera preview capture; image held in transient UI memory and analyzed locally. PocketLab does not save or upload images. Optional JSON exports only numerical image statistics. No background capture. External system camera behavior may vary.

## Beta03 inspection
Two explicit system camera previews can be compared locally. No image upload, persistence by PocketLab, face identification or background camera capture. Results measure pixel patterns only.

## Beta04
Local video selection and optical analysis do not upload content; decoded frame buffers and QR strings are transient. QR text is never opened or executed. CameraX preview requires explicit permission and is unbound on exit. Optical PDF exports are user initiated and exclude images and QR contents. HTTPS comparison uses manual existing probes; no background requests. Virtual fault simulations remain offline.

## Beta06
Archive integrity verification opens a user-selected ZIP locally and checks hashes without extracting entries, persisting content or uploading data.
