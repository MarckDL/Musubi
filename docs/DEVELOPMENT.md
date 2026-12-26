# Desarrollo

Requisitos: JDK 17 y Android SDK 37.

```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :protocol:test :app:testDebugUnitTest   # pruebas
./gradlew :app:assembleDebug                      # app/build/outputs/apk/debug/
./gradlew :app:assembleRelease                    # app/build/outputs/apk/release/
```

Módulos: `protocol/` (Kotlin puro: emparejamiento y sesión) y `app/` (Android, Compose).

## Release

Comprimido con R8 y firmado con la **clave de debug** de este equipo: se instala encima de la versión
de debug sin perder el emparejamiento. Para distribuirlo habría que usar una clave propia, guardada fuera
del repositorio; cambiar de clave obliga a desinstalar y emparejar de nuevo. `proguard-rules.pro` conserva los
campos de protobuf, que se leen por reflexión.

## Publicar una versión

La app busca la última versión publicada en GitHub Releases y toma el primer `.apk` adjunto.

1. Subir `versionCode` y `versionName` en `app/build.gradle.kts`, y escribir sus novedades en `NEWS`
   (`WhatsNew.kt`); una prueba falla si faltan.
2. `./gradlew :app:assembleRelease`, con pruebas en verde.
3. Hacer commit y subirlo.
4. Copiar el APK como `Musubi-X.Y.apk` y publicarlo:
   `gh release create vX.Y Musubi-X.Y.apk --title "Musubi X.Y" --notes-file novedades.txt`

Las notas son lo que la app muestra como «Novedades» antes de descargar: texto corto y sin formato.

Android solo acepta una actualización firmada con la **misma clave**. Es `~/.android/debug.keystore`, con copia en
`~/.local/share/musubi/firma-apk.keystore`. Guardar otra copia fuera del PC: si se pierde, hay que desinstalar
y emparejar de nuevo en cada celular. Nunca va al repositorio.

## Herramienta de PC

Prueba el protocolo sin celular. El keystore queda fuera del repositorio.

```sh
keytool -genkeypair -alias client -keyalg RSA -keysize 2048 -dname CN=musubi-pc \
  -validity 3650 -keystore ~/.local/share/musubi/pc.p12 -storetype PKCS12 -storepass musubi
./gradlew :protocol:installDist
P=protocol/build/install/protocol/bin/protocol
$P ~/.local/share/musubi/pc.p12 pair <ip-del-tv>
$P ~/.local/share/musubi/pc.p12 key <ip-del-tv> HOME DPAD_RIGHT
$P ~/.local/share/musubi/pc.p12 watch <ip-del-tv>    # muestra lo que envía el televisor
```

## Seguridad

- Infrarrojos: el celular solo emite al tocar un botón; no recibe nada.
- Micrófono: solo mientras se habla, hacia el televisor por TLS; no se guarda ni se registra.
- Permisos: `RECORD_AUDIO`, `INTERNET`, `ACCESS_LOCAL_NETWORK`, `TRANSMIT_IR` y `REQUEST_INSTALL_PACKAGES` (para abrir una actualización; Android pide confirmación).
- Actualizaciones: al abrir la app y al pulsar el botón, por HTTPS a GitHub (no se envían datos del usuario). Se comprueba que el APK sea de Musubi y Android exige la misma firma.
- La clave privada vive en Android Keystore; del televisor se guarda su certificado y se exige en cada conexión.
- `allowBackup="false"`; solo la pantalla principal está exportada.
- El registro de Android solo recibe el tipo de error: ni códigos, ni IP, ni texto escrito.
- Elegir un color desde una imagen usa el selector de fotos del sistema, sin permiso de almacenamiento.

## Terceros

| Componente | Uso | Licencia |
|---|---|---|
| Protobuf javalite, kotlinx.coroutines, AndroidX y Compose | librerías | BSD-3-Clause / Apache-2.0 |
| OkHttp 5.5.1 | WebSocket para LG webOS | Apache-2.0 |
| aiowebostv | carta de registro de webOS | Apache-2.0 (`third_party/aiowebostv-LICENSE.txt`) |
| Lexend | tipografía | OFL 1.1 (`third_party/Lexend-OFL.txt`) |
| Simple Icons | trazados de logos | CC0 |
| Logo de Disney+ (Wikimedia Commons) | tarjeta de la app | marca de su dueño |

Los logos son marcas registradas de sus empresas y se usan solo para identificar cada app.
