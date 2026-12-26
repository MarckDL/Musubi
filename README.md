# Musubi

Control remoto Android para un televisor Hisense con Android TV, por la red local.
Personal, para casa. Fases 0 a 6 del plan programadas; qué está probado en el televisor se dice abajo.

## Instalar y conectar

1. Celular y televisor en la misma red Wi-Fi, con el televisor encendido.
2. Instalar la app (ver abajo) y aceptar el permiso de red local si lo pide.
3. Tocar el televisor encontrado (o escribir su IP) y escribir el código de 6 caracteres que muestra.

No necesita ADB, opciones de desarrollador ni instalar nada en el televisor.

Al entrar por primera vez la app busca televisores en la red. Si el celular tiene emisor de infrarrojos,
debajo hay un botón para usarlo eligiendo la marca, Hisense o LG (LG sin probar).

Por Wi-Fi funciona con Google TV / Android TV y, sin probar todavía, con LG webOS (sin micrófono).

Se pueden guardar varios televisores: tocar el nombre de arriba cambia de uno a otro o agrega otro. Por infrarrojos no hace falta Wi-Fi ni emparejar: control, touchpad y algunas apps, apuntando al televisor.

## Instalar el APK en otro celular

Android 8 o superior (no sirve en iPhone).

1. Abrir el archivo `Musubi-x.y.apk` en el celular.
2. Permitir «instalar apps desconocidas» a la app desde la que se abre. Si Play Protect avisa, elegir instalar de todos modos.
3. Abrir Musubi en la misma red Wi-Fi que el televisor y emparejar.

Para actualizar: **Ajustes > Actualizaciones > Buscar actualizaciones**. La primera vez, Android pide permitir
que Musubi instale apps.

## Funciones

Televisor de referencia: Hisense «SmartTV 4K FFM», Android TV 12.

| Función | Estado |
|---|---|
| Emparejar y reconectar sin código | probada |
| Flechas, OK, Inicio, volumen, silencio, mantener pulsado | probada |
| Velocidad 2× | probada (depende de la app) |
| Edición de texto y búsqueda en YouTube desde el teclado | probada |
| Escribir en la tele letra a letra | sin probar en el televisor |
| Volumen deslizable (opcional, Ajustes → Volumen) | probado |
| Tocar una app con la tele en reposo la enciende y la abre | probado |
| Touchpad | probada |
| Entradas: Inicio, TV, HDMI 1–3, AV, AirPlay | probada |
| Atajos a apps | probados Max y Crunchyroll; Netflix, YouTube, Prime y Disney+ sin reporte; Spotify no instalado |
| Ajustes, colores y tema | vistos en parte en el celular |
| Encendido, canales, Atrás | sin probar |
| Micrófono (se cierra solo al terminar de hablar) | probado |
| Teclado numérico y botones CH para cambiar canal | probados por Wi-Fi |
| Paramount+ (versión internacional) | probado |
| Modo infrarrojos | probado |
| Televisor apagado o con otra IP | programada, sin probar en el televisor |
| Panel de entradas del televisor y unidad USB | no soportadas |

Detalle en `docs/TESTING.md`.

## Limitaciones conocidas

- El servicio remoto del televisor descarta las teclas de entrada: no se puede abrir su panel de entradas ni la USB.
- Los identificadores de HDMI, AV y AirPlay se leyeron de este televisor; en otro modelo pueden no funcionar.
- El protocolo no dice qué apps están instaladas ni si un enlace falló.
- Las apps con teclado propio no reciben texto. YouTube ignora también las pulsaciones de teclas: para él está la
  búsqueda directa (modo «YouTube» del teclado). En otras apps así, usar el micrófono o el touchpad.
- LG: los íconos de sus apps, el encendido al tocar una app y los infrarrojos están sin probar en una LG.
- El protocolo no es una API pública de Google: una actualización del televisor puede romperlo.
- Hecha para un televisor y un celular en vertical.

Requisitos: JDK 17 y Android SDK 37.

```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :protocol:test :app:testDebugUnitTest   # pruebas sin televisor
./gradlew :app:installDebug                       # instalar en el celular conectado
```

Desarrollo, APK release y herramienta de PC: `docs/DEVELOPMENT.md`. Cambios: `CHANGELOG.md`.
