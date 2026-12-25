# Arquitectura — decisiones de la Fase 0 (2026-12-24)

Uso personal en casa. Propuestas hasta que la prueba de concepto las confirme.

## Dos módulos

- `:protocol` — Kotlin/JVM puro (sin Android): protobuf, framing, emparejamiento, sesión.
  Se prueba con JUnit y con un comando de consola contra el TV, sin móvil.
- `:app` — Compose, ViewModel, NSD, Keystore, DataStore.

La UI habla con `RemoteController` (`:protocol`): publica `LinkState`, envía teclas y deep links
y reconecta con espera creciente (1 a 30 s). No reintenta si el TV ya no reconoce el celular o si
el certificado es otro. La app lo detiene al pasar a segundo plano. Con IME activo también envía texto y conoce la app en pantalla.
Esa interfaz basta para añadir otros fabricantes después. No se crean todavía las capas
`domain/`, casos de uso ni inyección de dependencias que sugiere el plan: con un solo
protocolo estarían vacías.

## Decisiones

1. **Implementación propia** sobre los `.proto` de androidtvremote2 (Apache-2.0). Alternativas:
   copiar un proyecto Kotlin ajeno (poco probado) o ADB (descartado por el plan).
2. **Certificado del TV fijado (pinning).** El código de emparejamiento autentica su clave;
   se guarda y se exige la misma en 6466. Las referencias aceptan cualquier certificado.
3. **Clave del cliente en Android Keystore**, no exportable. Riesgo: con TLS 1.3 (RSA-PSS)
   Conscrypt puede exigir `DIGEST_NONE` y `ENCRYPTION_PADDING_NONE`
   ([caso conocido](https://github.com/google/conscrypt/issues/1201)). Probar en el móvil en la
   Fase 1; si falla, clave en archivo cifrado con una clave AES del Keystore.
4. **`targetSdk 37` + `ACCESS_LOCAL_NETWORK`.** El selector de NSD evita el permiso, pero no
   cubre la IP manual que pide el plan.
5. **`minSdk`**: se decide según la versión de Android del móvil que se vaya a usar.
