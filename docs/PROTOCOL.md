# Protocolo — Android TV Remote v2

Fase 0, 2026-12-24. Emparejamiento probado desde el PC (Fase 1); ver TESTING.md.

## Comprobado en el televisor real (sin emparejar)

| Qué | Resultado |
|---|---|
| mDNS `_androidtvremote2._tcp` | Anunciado, nombre "SmartTV 4K FFM", puerto 6466 |
| Puerto 6467 (emparejamiento) | Abierto, TLS. No se anuncia por mDNS |
| TLS | 1.3 (firma del servidor `rsa_pss_rsae_sha256`); también negocia 1.2 |
| Certificado del TV | RSA 2048, **la misma clave pública en 6466 y 6467** |

El CN del certificado incluye la MAC del televisor: no registrarlo en logs ni capturas.

## Flujo (según las implementaciones de referencia)

Ambos puertos: TLS con **certificado de cliente autofirmado** (RSA 2048). Cada mensaje es
`[longitud varint][protobuf]`; una lectura puede traer medio mensaje o varios.

**Emparejamiento (6467, `polo.proto`, `protocol_version = 2`)**

1. `PairingRequest` (service_name `atvremote`) → `Ack`
2. `Options` (hexadecimal, 6 símbolos) → `Options`
3. `Configuration` → `ConfigurationAck`; el TV muestra el código
4. `secret = SHA-256(mod_cliente ‖ exp_cliente ‖ mod_tv ‖ exp_tv ‖ últimos 4 hex del código)`
   — enteros big-endian **sin** byte de signo (`BigInteger.toByteArray()` sirve solo si se
   quita el `00` inicial). El primer byte del hash debe igualar los 2 primeros hex del código.
5. `Secret` → `SecretAck`

**Control (6466, `remotemessage.proto`)**

- El TV envía `remote_configure` y `remote_set_active`; hay que responder con las funciones activas
  (PING 1, KEY 2, IME 4, VOICE 8, POWER 32, VOLUME 64, APP_LINK 512). El TV dice cuáles admite.
- `remote_start` marca la sesión lista e indica si la pantalla está encendida.
- `remote_ping_request` cada ~5 s: responder siempre. Sin mensajes en 16 s, dar la conexión por caída.
- Teclas: `remote_key_inject` (`SHORT`, o `START_LONG`/`END_LONG`).
- Apps: `remote_app_link_launch_request` con un deep link.
- Texto: `remote_ime_batch_edit`, devolviendo los contadores que envió el TV.
- El TV informa volumen y app en primer plano.

## Qué implica para las funciones del plan

Estado de cada prueba en TESTING.md.

| Función | Situación |
|---|---|
| D-pad, OK, Home, Back, volumen, mute | Teclas estándar; riesgo bajo |
| Play/pausa, stop, siguiente, canal | Teclas estándar; cada app decide si responde |
| Power | `KEYCODE_POWER`. Para encender, el TV debe mantener Wi-Fi en reposo. Probar |
| Selección de entrada | El panel del TV no se puede abrir: el servicio descarta `TV_INPUT`, `STB_INPUT`, `AVR_INPUT` y `TV_INPUT_HDMI_1`. Se abre cada entrada con `content://android.media.tv/passthrough/<id>` |
| Teclado | Vía IME, activado desde la Fase 4. Puede mostrar "usa el teclado del móvil"; falta una opción para desactivarlo. Solo en campos de texto de Android: YouTube dibuja su propio teclado y no recibe texto ni teclas de letras |
| Atajos a apps | Solo por deep link |
| **Listar apps instaladas** | **No soportado** por el protocolo (contradice §6.3 del plan) |
| Saber si un atajo falló | No hay respuesta de error fiable; solo observar la app en primer plano |
| Touchpad | No hay puntero: cada deslizamiento se traduce a teclas D-pad |

**Deep links candidatos** (los de Netflix, YouTube, Prime y Disney+ vienen de la
[documentación de Home Assistant](https://www.home-assistant.io/integrations/androidtv_remote/)):
`netflix://`, `vnd.youtube://`, `https://app.primevideo.com`, `https://www.disneyplus.com`.
Max, Crunchyroll y Spotify: sin enlace confirmado; averiguarlos en el TV.
Home Assistant advierte además que en algunos equipos Netflix no responde a comandos remotos.

## Bibliotecas y licencias

No encontré una biblioteca Kotlin mantenida y publicada en Maven para este protocolo.

| Referencia | Licencia | Último commit | Uso |
|---|---|---|---|
| [tronikos/androidtvremote2](https://github.com/tronikos/androidtvremote2) (Python, lo usa Home Assistant) | Apache-2.0 | 2026-11-12 | Fuente de verdad; **copiar sus `.proto`** con licencia y atribución |
| [amrakshay/android-tv-remote](https://github.com/amrakshay/android-tv-remote) (Kotlin) | MIT | 2026-10-30 | Ejemplo en el mismo lenguaje; proyecto sin usuarios conocidos |
| [sudomastery/tv-remote](https://github.com/sudomastery/tv-remote) (Kotlin) | Sin LICENSE en la raíz | 2026-11-16 | Solo leer, no copiar |
| [louis49/androidtv-remote](https://github.com/louis49/androidtv-remote) (JS) | MIT | 2022-02-24 | Origen de `remotemessage.proto` |

Dependencias propuestas para el motor (versiones estables consultadas hoy):

| Dependencia | Versión | Licencia | Para qué |
|---|---|---|---|
| `protobuf-javalite` / `protoc` | 4.37.1 | BSD-3 | Mensajes |
| `protobuf-gradle-plugin` | 0.10.1 | BSD-3 | Generar código (0.10+ para AGP 9) |
| `kotlinx-coroutines-core` | 1.11.0 | Apache-2.0 | Asincronía |

No hace falta BouncyCastle: Android Keystore genera el certificado autofirmado.

## Permisos de Android

- `INTERNET`.
- `ACCESS_LOCAL_NETWORK` (permiso en tiempo de ejecución) al usar `targetSdk 37`. Cubre mDNS y
  sockets. Si se deniega, las conexiones TCP fallan por timeout: comprobarlo antes de conectar.
  [Documentación](https://developer.android.com/privacy-and-security/local-network-permission).
- Vibración (Fase 5): `VIBRATE`.

## Voz (0.5)

Con la función 8 activa (el televisor declara 639): el celular envía `KEYCODE_SEARCH`, el televisor
responde `remote_voice_begin{session_id}`, el celular devuelve el mismo id y manda
`remote_voice_payload` con PCM de 16 bits, 8 kHz, mono, y termina con `remote_voice_end`.

Comprobado en el televisor (MediaTek), igual que en el reporte 49 de androidtvremote2:

- Los bloques deben ser de **20 KB**. Con 8 KB la tele abre el asistente y no reconoce nada.
- La tele envía `remote_voice_payload{session_id}` cuando oye el final de la frase. Hay que seguir
  mandando silencio hasta entonces y unos segundos más; cerrar antes cancela la búsqueda.

## Enlaces que la tele no puede abrir

Responde `remote_error` (no es motivo para cortar la conexión) y a veces cierra la conexión ella.
`market://launch?id=` se rechaza. Paramount+ internacional (`com.cbs.ca`) abre con
`pplusintl://www.paramountplus.com/browse`; la versión de EE. UU. (`com.cbs.ott`) usa `pplus://`.
Ambos esquemas salen del manifiesto de cada app.

## Observado el 2026-12-25

Al pasar de Inicio a la TV en vivo, el televisor no informó la app en pantalla a un cliente que solo
escuchaba (sí los cambios de volumen), por lo que la app no decide nada según la app abierta.

## LG webOS

Según [aiowebostv](https://github.com/home-assistant-libs/aiowebostv) (Apache-2.0); sin probar en un televisor.

- `wss://<ip>:3001`, JSON. Primero `register` con la carta de permisos firmada; si la tele la rechaza, sin firma.
  La primera vez responde `pairingType: PROMPT` y, al aceptar, `registered` con `client-key`.
- Las teclas van por otro socket (`com.webos.service.networkinput/getPointerInputSocket`): `type:button\nname:UP\n\n`.
- Peticiones `ssap://`: volumen, app en pantalla, apps, entradas, texto (`ime/insertText`), apagar.
- Encender: Wake-on-LAN (UDP 9, difusión) a las MAC que da `com.webos.service.connectionmanager/getinfo`.
  La MAC se guarda solo en el celular y no va al registro.
- Descubrimiento SSDP, `ST: urn:lge-com:service:webos-second-screen:1`.
- El certificado es autofirmado: se fija su clave pública al emparejar (la referencia no lo verifica).
  La `client-key` se guarda cifrada con el Keystore.

Dependencia añadida: OkHttp 5.5.1 (Apache-2.0), el cliente WebSocket.
