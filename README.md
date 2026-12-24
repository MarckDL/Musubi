# Musubi

Control remoto Android para un televisor Hisense con Android TV, por la red local.
Estado: control principal (Fase 3): D-pad, volumen, reproducción, canales y reconexión. Pruebas y resultados en `docs/TESTING.md`.

Requisitos: JDK 17 y Android SDK 37.

```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :protocol:test                 # pruebas sin televisor
./gradlew :app:installDebug              # instalar en el celular conectado
```

Desde el PC, sin celular (el keystore queda fuera del repositorio):

```sh
keytool -genkeypair -alias client -keyalg RSA -keysize 2048 -dname CN=atvremote \
  -validity 3650 -keystore ~/.local/share/musubi/pc.p12 -storetype PKCS12 -storepass musubi
./gradlew :protocol:installDist
P=protocol/build/install/protocol/bin/protocol
$P ~/.local/share/musubi/pc.p12 pair <ip-del-tv>
$P ~/.local/share/musubi/pc.p12 key <ip-del-tv> HOME DPAD_RIGHT
```
