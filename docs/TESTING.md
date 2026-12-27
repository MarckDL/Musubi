# Pruebas

## Diseño de la prueba de concepto (Fase 1)

**Paso A — desde el PC** (`:protocol`, comando de consola; certificado en un keystore local,
fuera de git): emparejar y enviar `DPAD_DOWN`. Solo requiere leer el código en el TV.

**Paso B — desde el móvil** (app mínima): pedir permiso, descubrir por NSD, emparejar con
clave en Keystore, enviar una tecla.

Salida de la fase: el cursor del televisor se mueve desde el móvil.

## Casos

Estados: pendiente, implementada, probada, no soportada. Al probar, anotar firmware
(`V1037.01.00A.Q0313`), resultado observado y errores.

| # | Prueba | Resultado esperado | Estado |
|---|---|---|---|
| 1 | Descubrir por mDNS | Aparece el TV | Visto desde el PC con `avahi-browse`; app pendiente |
| 2 | Emparejar con código | `SecretAck` | probada desde el PC y el celular (2026-12-24) |
| 3 | Código erróneo | Error claro, sin bloqueo | pendiente |
| 4 | D-pad y OK | Mueve y selecciona | flecha derecha probada desde el PC; en la app el usuario confirma que funciona, sin detalle por tecla |
| 5 | Home, Back | Actúa | Home probado desde el PC; Back pendiente |
| 6 | Volumen, mute | Cambia; llega el nivel | probada en el celular (2026-12-24), según el usuario |
| 7 | Cerrar y abrir la app | Reconecta sin código | probada en el celular (2026-12-24): tras cerrar la app y al volver del inicio |
| 8 | TV apagado o reiniciado | Aviso, sin cierre; reconecta | implementada, con pruebas automáticas; falta probar con el TV |
| 9 | Power en reposo | Enciende (puede no soportarse) | pendiente |
| 10 | Keystore + TLS 1.3 en el móvil | Handshake correcto | probada en el celular (Android 16): conecta |
| 11 | Funciones que declara el TV | Registrar el valor de `remote_configure` | probada: 639 (ping, teclas, IME, voz, power, volumen, apps, y el bit 16 sin identificar) |
| 12 | Deep links (7 apps) | Abre cada app | 2026-12-25: Max abre; Crunchyroll abre con `crunchyroll://`; Spotify no instalado; el resto sin reporte |
| 13 | Texto con `ñ`, tildes, emoji | Se escribe igual | 2026-12-25 desde el PC: funciona (añade texto, ñ correcta) en la búsqueda de Google TV; **no** en YouTube, que usa teclado propio. Desde el celular: escribe en el buscador de Google TV |

Para el caso 13: las referencias difieren en la posición del cursor (`len` en Python,
`len-1` en el proyecto Kotlin); empezar por la de Python.

| 14 | Olvidar el celular en el TV | La app pide volver a emparejar | implementada; error real del TV comprobado desde el PC |
| 15 | El TV cambia de IP | La app lo sigue por mDNS | implementada, sin probar |

| 16 | Botón 2× (avance rápido) | Reproduce a 2× | el usuario lo vio en un video por USB (2026-12-24); depende de la app |
| 20 | Power, canales | Cada botón actúa | implementada, sin probar |
| 26 | Menú de entradas: Inicio, TV, HDMI 1–3, AV, AirPlay | Cambia de entrada | probado (2026-12-25): Inicio, HDMI 1–3, AV y AirPlay funcionan; TV con `KEYCODE_TV` no. Con la URI de canales abre (confirmado por el usuario) |
| 27 | Abrir el panel de entradas del TV | Aparece el panel | no soportada: el servicio remoto descarta `TV_INPUT` y el panel no tiene enlace |
| 28 | Abrir la unidad USB | Abre el explorador | no soportada: `com.vt.tv.mediacenter` no tiene enlace y `market://launch` falla |
| 17 | Mantener flechas, volumen y canales | Repite y se detiene al soltar | probada en el celular (2026-12-24), según el usuario |
| 18 | Mantener OK | Menú contextual | probada en el celular (2026-12-24), según el usuario |
| 19 | Latencia y pulsaciones rápidas | Responde sin cortarse | pendiente |

| 21 | Borrar y Enter desde el teclado | Actúan en el campo del TV | implementada, sin probar |
| 22 | Touchpad: deslizar y tocar | Mueve y confirma | implementada, sin probar |
| 23 | IME activo al escribir en el TV con el control físico | El TV no cambia su teclado | pendiente |

| 24 | Editar el texto que ya está en el campo | El celular y la tele muestran lo mismo | probada en el celular (2026-12-25), según el usuario |
| 25 | Buscar en YouTube desde el teclado | Abre los resultados | probada en el celular (2026-12-25), según el usuario |

## Riesgos

| Riesgo | Mitigación |
|---|---|
| Keystore incompatible con TLS | Caso 10; alternativa en ARCHITECTURE.md §3 |
| El TV deja de aceptar el emparejamiento | Borrar datos de "Android TV Remote Service" en el TV |
| La IP cambia | Redescubrir por mDNS |
| El router aísla clientes o bloquea mDNS | IP manual |
| Fallo de instalación en el móvil | Depuración USB activada; `adb` está en `~/Android/Sdk/platform-tools` |

## Fase 5: ajustes

| Prueba | Esperado | Estado |
|--------|----------|--------|
| Pantallas en tema oscuro y claro (rediseño ámbar) | Legibles, sin recortes | vistas en el celular (2026-12-25); botones de la rueda y las barras sin probar en el televisor |
| Nombre del televisor | Aparece en la línea de estado | implementado, sin probar |
| Ocultar y ordenar apps | La pestaña Apps lo respeta y se conserva al reabrir | orden cubierto por pruebas; sin probar en el celular |
| Reconexión automática desactivada | Un solo intento y botón «Reconectar ahora» | cubierto por pruebas; sin probar en el televisor |
| Olvidar televisor | Pide confirmación | implementado, sin probar |
| Letra grande (1,3) | Todo usable | probada en el celular (2026-12-25): se lee bien; Control requiere desplazar |
| APK release | Conecta y se ve igual que debug | probada en el celular (2026-12-25): conecta, muestra estado y volumen; emparejar con release sin probar |
| Logo de Disney+ | Se ve en su tarjeta | probada en el celular (2026-12-25) |
| Actualizar desde la app | Busca, descarga e instala | probada en el celular (2026-12-25): de 0.1 a 0.2 y de 0.2 a 0.3, confirmado por el usuario |
| Modal de novedades tras actualizar | Sale una vez; no en instalación nueva | probada en el celular (2026-12-25): el usuario actualizó de 0.2 a 0.3 desde la app y salió el modal |
| Pantallas de emparejamiento | Legibles | vista la de búsqueda en el celular (2026-12-25) |
| Instalar en otro celular y emparejar con release | Controla el televisor | sin probar |
| Elegir color (muestras y barra de tono) | Cambia toda la app y se conserva | muestras probadas en el celular (2026-12-25); barra sin probar |
| Sacar color de una imagen | Ofrece los colores de la foto | cálculo cubierto por pruebas; selector de fotos sin probar |
| Aviso de versión nueva al abrir | Sale si hay una versión mayor; «Después» no la repite | confirmado por el usuario con la 0.5 (2026-12-25) |
| Infrarrojos (prueba de códigos) | Alguna familia cambia el volumen | probada por el usuario (2026-12-25): A, B y C cambian el volumen |
| Lista de apps en Ajustes | Arrastrar reordena; interruptor oculta; «Restablecer» vuelve al inicio | probada en el celular (2026-12-25) |
| Modo infrarrojos | Control, touchpad y botones de Netflix, YouTube, Prime y Disney+ sin Wi-Fi | probado por el usuario en el televisor (2026-12-25): todo funciona; Netflix abre con su icono |
| Elegir Wi-Fi o infrarrojos la primera vez (hasta 0.6) | Solo en celulares con emisor; se pregunta una vez | probada en el celular (2026-12-25) con una instalación limpia |
| Micrófono | La tele escucha y responde a lo dicho | probado por el usuario desde el celular (2026-12-25) |
| Teclado numérico | Marcar un número cambia al canal | probado por el usuario (2026-12-25) |
| Botones CH por Wi-Fi | Cambian de canal en la TV en vivo | probado por el usuario (2026-12-25) |
| Atajo Paramount+ | Abre la app | probado por el usuario (2026-12-25) con `pplusintl://` |
| Botón mantenido o muy pulsado | No sigue repitiendo al soltar | el usuario y los toques simulados no lo reprodujeron; hay tope de 10 s. Envío inmediato (0.6) sin medir contra el televisor |
| Arranque 0.7: búsqueda directa, botón de infrarrojos y pregunta de marca | Sin pregunta previa de Wi-Fi/infrarrojos | sin probar en el celular |

## Visita LG (0.7, infrarrojos)

Anotar modelo y versión de webOS. Probar, sin Wi-Fi: encender, apagar, flechas, OK, Atrás, Inicio, menú,
entrada, volumen, silencio, mantener una flecha, CH, números, Netflix y Prime Video.

## 0.8: varios televisores

| Prueba | Estado |
|---|---|
| Actualizar desde 0.7 con la Hisense emparejada: conecta sin código | sin probar |
| Qué fabricante informa la Hisense (Ajustes > Televisor) | sin probar |
| Agregar por infrarrojos, cambiar de tele y olvidar solo una | sin probar |
| «Wi-Fi» en una entrada de infrarrojos la empareja sin duplicarla | sin probar |

## 0.9: LG por Wi-Fi (visita)

Automático: protocolo contra una tele simulada y certificado fijado contra un servidor local. En una LG real
todo está sin probar. Celular y tele en la misma red.

| Prueba | Estado |
|---|---|
| Aparece sola como «LG webOS»; si no, escribir su IP | sin probar |
| Aviso en la tele: aceptar; y en otra ocasión rechazar (debe decirlo y dejar reintentar) | sin probar |
| Cerrar y abrir la app: conecta sin aviso | sin probar |
| Flechas, OK, Atrás, Inicio, menú, volumen, silencio, CH, números, 2× | sin probar |
| Teclado, apps, entradas, apagar | sin probar |
| Encender: activar en la tele el encendido desde el móvil o por Wi-Fi, conectar una vez, apagar y pulsar encendido | sin probar |
| Si algo falla: «Copiar registro de conexión» y anotar modelo y versión de webOS | |

El 2026-12-25 el usuario probó la 0.9 con la Hisense y funciona bien (sin detalle por caso).

## 0.10 a 0.12

| Prueba | Estado |
|---|---|
| Actualizar desde la app a la 0.10 | probado por el usuario (2026-12-25) |
| LG real: conectar por Wi-Fi y listar apps | probado por un amigo del usuario (2026-12-26, 0.10), sin errores reportados |
| Micrófono con el cuadro nuevo | probado por el usuario |
| Hisense: tocar una app en reposo la enciende y la abre | probado por el usuario (2026-12-26) |
| Volumen deslizable: subir y bajar | probado por el usuario (2026-12-26); sin reporte de la vibración en los topes |
| Teclado → YouTube: enviar el texto completo busca | probado por el usuario (2026-12-26) |
| Teclado: pulsaciones de teclas dentro de YouTube | probado: YouTube las ignora |
| Teclado: pulsaciones de teclas en Netflix u otra app con teclado propio | sin probar |
| Teclado: escribir letra a letra en un campo de la tele | sin probar |
| Entradas en tarjetas: elegir una | sin probar |
| LG: íconos de las apps | probado (2026-12-27, captura): se ven encendida; apagada se perdían |
| LG: tocar una app apagada (Wake-on-LAN) | sin probar |
| LG infrarrojos: mantener pulsada una app (encendido `20DF23DC`, espera 12 s) | sin probar |
| LG: encender por Wi-Fi con la tele apagada (0.12) | falló: ni el botón ni tocar una app (reporte de un amigo, 2026-12-27) |
| LG: encender por Wi-Fi con el botón (0.13) | probado por un amigo del usuario (2026-12-27): enciende |
| LG: tocar una app apagada enciende y la abre (0.13) | falló (2026-12-27) |
| LG: lo mismo con reintentos hasta verla en pantalla (0.14) | sin probar |
| LG: íconos visibles con la tele apagada (0.14) | sin probar |
