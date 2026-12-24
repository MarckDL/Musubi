# Hisense Remote

> Aplicación Android nativa para controlar televisores Hisense con
> Android TV / Google TV mediante la red local. El primer objetivo es
> validar y ofrecer una experiencia completa con el televisor Hisense
> disponible; la arquitectura debe permitir incorporar otros fabricantes
> y plataformas compatibles en versiones futuras.

## 1. Visión y alcance

Desarrollar una aplicación móvil que sustituya al control remoto físico
del televisor objetivo, con navegación, volumen, canales, reproducción,
teclado y accesos directos a aplicaciones.

### Alcance inicial (MVP)

-   Android como plataforma móvil.
-   Conexión local por Wi-Fi.
-   Compatibilidad prioritaria con el televisor Hisense identificado en
    este documento.
-   Descubrimiento, emparejamiento y control mediante el protocolo
    compatible con Android TV Remote.
-   Interfaz moderna, rápida y accesible.
-   Sin backend ni cuenta de usuario: la comunicación se realiza dentro
    de la red local.

### Evolución futura (fuera del MVP)

Dejar preparada la arquitectura para agregar posteriormente:

-   Búsqueda y descubrimiento de múltiples dispositivos.
-   Guardado y administración de varios televisores.
-   Adaptadores de conexión para otros fabricantes.
-   Soporte para otras plataformas de Smart TV cuando exista un
    protocolo documentado o una integración viable (por ejemplo, Google
    TV / Android TV de otros fabricantes, Roku TV, VIDAA u otras).
-   Diferentes métodos de conexión, como Wi-Fi y, si el teléfono dispone
    de hardware compatible, infrarrojos.

**Importante:** la compatibilidad futura no forma parte de la primera
entrega. No implementar ahora integraciones especulativas ni mostrar
compatibilidad que no haya sido probada. La arquitectura sí debe evitar
que el protocolo de Hisense/Android TV quede acoplado a la interfaz.

## 2. Dispositivo de referencia

Datos visibles en las pantallas de información proporcionadas:

  Campo                 Valor
  --------------------- ---------------------
  Fabricante            Hisense
  Modelo mostrado       SmartTV 4K FFM
  Plataforma            Android TV 12
  Interfaz              Google TV
  Versión de software   V1037.01.00A.Q0313
  Versión extendida     D01
  Kernel                5.4.296
  Compilación           STT2.230929.001.102

Estos datos identifican el dispositivo de prueba, pero no garantizan por
sí solos que todas las funciones del protocolo estén habilitadas por el
firmware. Confirmar cada capacidad en el televisor real.

No incluir número de serie, direcciones MAC ni otros identificadores
privados en el repositorio.

## 3. Stack tecnológico propuesto

  -----------------------------------------------------------------------
  Área                                Tecnología
  ----------------------------------- -----------------------------------
  Lenguaje                            Kotlin

  UI                                  Jetpack Compose + Material 3

  Arquitectura                        MVVM, separación por capas

  Asincronía                          Kotlin Coroutines + Flow

  Descubrimiento                      Android NSD / mDNS

  Comunicación inicial                Android TV Remote Protocol v2,
                                      sujeto a validación

  Transporte                          TLS y Protocol Buffers, según
                                      protocolo

  Preferencias                        DataStore

  Material criptográfico              Android Keystore, según necesidades
                                      de la implementación

  Pruebas                             JUnit y pruebas instrumentadas
  -----------------------------------------------------------------------

Antes de adoptar una biblioteca externa, revisar mantenimiento,
licencia, compatibilidad, seguridad y posibilidad de uso en una
aplicación distribuible. Registrar la decisión técnica en `docs/`.

## 4. Arquitectura y extensibilidad

Separar la lógica de conexión del resto de la aplicación. La interfaz no
debe enviar paquetes de red directamente ni conocer detalles de un
protocolo concreto.

### Capas

-   **Presentation:** pantallas, componentes Compose, ViewModels y
    estados de UI.
-   **Domain:** modelos, casos de uso e interfaces de repositorio.
-   **Data:** descubrimiento, emparejamiento, transporte, protocolo,
    almacenamiento y adaptadores concretos.

### Abstracción de dispositivos

Diseñar desde el inicio una interfaz de alto nivel para las operaciones
comunes del control remoto. Por ejemplo:

-   `RemoteDevice`: información y capacidades del dispositivo.
-   `DeviceDiscovery`: búsqueda de dispositivos compatibles.
-   `DeviceConnection`: conectar, desconectar y observar el estado.
-   `RemoteController`: enviar acciones de navegación, volumen y
    reproducción.
-   `DeviceProvider` o `RemoteProtocolAdapter`: implementación
    específica de cada protocolo.

Los nombres son orientativos; el agente puede proponer otros si
documenta la razón.

La interfaz común debe contemplar capacidades opcionales. No todos los
televisores ofrecen las mismas acciones. La UI debe ocultar o
deshabilitar funciones no soportadas, en lugar de asumir que todos los
dispositivos tienen el mismo comportamiento.

### Preparación para varios dispositivos

Aunque el MVP utilice un solo televisor, los modelos y repositorios no
deben asumir un único dispositivo global. Preparar:

-   Identificador interno estable por dispositivo.
-   Nombre visible, fabricante, modelo y plataforma cuando estén
    disponibles.
-   Estado de conexión.
-   Capacidades detectadas.
-   Referencia segura a credenciales, sin exponerlas a la UI.
-   Lista de dispositivos conocidos y opción para olvidar/desvincular.

En el MVP se puede mostrar un único dispositivo o una pantalla sencilla
de conexión. La experiencia completa de múltiples dispositivos se
implementará más adelante.

### Estructura de carpetas sugerida

``` text
app/src/main/java/<package>/
├── core/
│   ├── model/
│   ├── result/
│   └── util/
├── domain/
│   ├── device/
│   ├── remote/
│   └── repository/
├── data/
│   ├── discovery/
│   ├── connection/
│   ├── protocol/
│   │   └── androidtv/
│   ├── storage/
│   └── provider/
├── presentation/
│   ├── connection/
│   ├── remote/
│   ├── apps/
│   ├── touchpad/
│   ├── settings/
│   └── components/
└── di/
```

La estructura puede ajustarse al tamaño real del proyecto. Evitar crear
capas o abstracciones vacías sin una necesidad concreta.

## 5. Conexión con Android TV / Google TV

Investigar y validar Android TV Remote Protocol v2 con el dispositivo de
referencia.

Investigar, sin asumir compatibilidad antes de probar:

1.  Descubrimiento mediante mDNS/NSD.
2.  Servicios y puertos anunciados por el televisor.
3.  Flujo de emparejamiento y código mostrado en pantalla.
4.  Establecimiento de conexión segura.
5.  Formato de mensajes y Protocol Buffers.
6.  Comandos soportados y eventos recibidos.
7.  Persistencia y renovación de credenciales, si corresponde.
8.  Comportamiento al cambiar de red, suspender o reiniciar el
    televisor.

Los puertos habitualmente asociados al protocolo son 6467 para
emparejamiento y 6466 para control, pero deben verificarse mediante el
servicio anunciado y la documentación/implementación elegida.

No utilizar ADB como sustituto silencioso del protocolo remoto. Si se
evalúa alguna alternativa, justificarla y solicitar aprobación antes de
incorporarla.

## 6. Funcionalidades del MVP

### 6.1 Conexión

-   Buscar televisores compatibles en la red local.
-   Mostrar dispositivos encontrados.
-   Permitir introducir una IP manualmente como alternativa de
    diagnóstico.
-   Emparejar mediante el código de autorización del televisor.
-   Mostrar estados: buscando, encontrado, emparejando, conectado y
    desconectado.
-   Recordar el dispositivo emparejado de forma segura.
-   Reconectar cuando sea posible.
-   Permitir olvidar el dispositivo.

### 6.2 Control remoto principal

-   Direcciones: arriba, abajo, izquierda y derecha.
-   OK / Enter.
-   Home.
-   Back.
-   Volumen + y -.
-   Mute.
-   Play / Pause.
-   Stop, siguiente y anterior cuando estén soportados.
-   Canal + y - cuando estén soportados.
-   Power y selección de entrada únicamente si el protocolo/firmware
    ofrece un método funcional.

La pulsación prolongada debe implementarse solo cuando el protocolo y el
comportamiento del dispositivo lo permitan. Evitar repetir comandos a
una velocidad que sature la conexión.

### 6.3 Accesos directos a aplicaciones

Favoritos iniciales:

-   Netflix.
-   Max (HBO Max).
-   Crunchyroll.
-   Disney+.
-   YouTube.
-   Prime Video.
-   Spotify.

Obtener y verificar los identificadores de paquete para la región y
versión pertinentes. Consultar las aplicaciones instaladas cuando el
sistema lo permita. No asumir que el nombre comercial implica un
identificador universal.

Si una aplicación no está instalada o no se puede abrir mediante el
mecanismo disponible, informar claramente al usuario.

### 6.4 Teclado virtual

-   Enviar texto a campos compatibles.
-   Borrar.
-   Enter.
-   Utilizar el teclado del teléfono.
-   Gestionar correctamente caracteres especiales y límites del
    protocolo.

### 6.5 Touchpad

-   Deslizamientos en cuatro direcciones.
-   Toque para confirmar.
-   Sensibilidad configurable si aporta valor.
-   Mantener el D-pad tradicional como alternativa.

### 6.6 Ajustes

-   Nombre personalizado del televisor.
-   Reconexión automática.
-   Vibración de botones.
-   Tema oscuro y claro.
-   Orden de aplicaciones favoritas.
-   Administrar y olvidar dispositivo.

## 7. Diseño UX/UI

Dirección visual:

-   Minimalista y moderna.
-   Tema oscuro como predeterminado.
-   Fondos grafito y superficies diferenciadas.
-   Botones grandes y cómodos para uso con una mano.
-   Iconografía consistente.
-   Animaciones discretas.
-   Estados de conexión siempre visibles.
-   Accesibilidad: contraste, áreas táctiles y etiquetas para lectores
    de pantalla.

Navegación inferior sugerida:

1.  Control.
2.  Aplicaciones.
3.  Touchpad.
4.  Ajustes.

Cuando ya exista un dispositivo emparejado, abrir directamente el
control principal. La pantalla de conexión debe ser clara y no bloquear
innecesariamente el resto de la app.

## 8. Seguridad y privacidad

-   Mantener la comunicación dentro de la red local.
-   No enviar telemetría ni datos a servidores externos en el MVP.
-   No guardar códigos de emparejamiento en logs.
-   Proteger claves y material criptográfico con mecanismos apropiados
    de Android.
-   No guardar certificados ni claves privadas en texto plano.
-   Validar certificados y el flujo de emparejamiento según el
    protocolo.
-   Solicitar solo los permisos de red necesarios.
-   Explicar al usuario por qué se requiere acceso a dispositivos de la
    red local, cuando corresponda.
-   No incluir números de serie, MAC ni IP domésticas en el repositorio
    o capturas públicas.

## 9. Plan de desarrollo por fases

### Fase 0 --- Investigación técnica

-   Revisar documentación y proyectos de referencia.
-   Comparar bibliotecas y licencias.
-   Verificar el estado de mantenimiento.
-   Identificar restricciones de Android y del protocolo.
-   Redactar `docs/PROTOCOL.md` y una decisión de arquitectura.

**Salida:** informe técnico y plan de prueba. No construir todavía toda
la interfaz.

### Fase 1 --- Prueba de concepto real

-   Crear un proyecto Android mínimo.
-   Descubrir el Hisense en la red.
-   Emparejarlo.
-   Establecer conexión.
-   Enviar una acción sencilla de navegación.
-   Registrar resultados y limitaciones.

**Criterio de salida:** conexión y al menos un comando comprobados en el
televisor real.

### Fase 2 --- Motor de comunicación

-   Implementar adaptador Android TV Remote.
-   Modelar estados y errores.
-   Implementar comandos y eventos.
-   Añadir reconexión y cierre limpio.
-   Añadir pruebas unitarias de serialización, estados y manejo de
    errores.

**Criterio de salida:** motor separado de la UI y probado.

### Fase 3 --- Control principal

-   Construir pantalla de control.
-   Integrar D-pad, OK, Home y Back.
-   Añadir volumen y mute.
-   Añadir reproducción y otras acciones que hayan sido verificadas.
-   Probar latencia, pulsaciones repetidas y desconexiones.

### Fase 4 --- Funciones adicionales

-   Accesos directos a aplicaciones.
-   Teclado virtual.
-   Touchpad.
-   Favoritos.

Implementar únicamente funciones que el dispositivo y el protocolo
permitan.

### Fase 5 --- Persistencia y configuración

-   Guardar el dispositivo emparejado.
-   Proteger credenciales.
-   Reconexión.
-   Preferencias de usuario.
-   Olvidar/desvincular dispositivo.

### Fase 6 --- Calidad y entrega

-   Pruebas en el dispositivo real.
-   Pruebas de regresión.
-   Revisar permisos y seguridad.
-   Resolver errores.
-   Documentar limitaciones.
-   Generar APK de debug y, cuando esté listo, build release.

## 10. Pruebas y criterios de aceptación

No marcar una función como completada solo porque compile o porque
exista un botón en pantalla.

Para cada función, registrar:

-   Estado: pendiente, implementada, probada o no soportada.
-   Dispositivo y firmware utilizados.
-   Pasos de prueba.
-   Resultado esperado y resultado observado.
-   Errores conocidos.

Criterios mínimos del MVP:

-   El teléfono descubre el Hisense en la misma red.
-   El emparejamiento funciona y persiste de forma segura.
-   La conexión puede restablecerse después de cerrar y abrir la app.
-   D-pad y OK controlan la navegación real.
-   Home y Back funcionan si están soportados.
-   Volumen y mute funcionan si están soportados.
-   Los fallos de conexión se muestran de forma comprensible.
-   La app no se bloquea cuando el televisor no está disponible.

## 11. Documentación y entregables

Mantener actualizados:

-   `README.md`: requisitos, configuración y ejecución.
-   `docs/ARCHITECTURE.md`: capas, módulos y decisiones.
-   `docs/PROTOCOL.md`: protocolo, bibliotecas, licencias y capacidades
    verificadas.
-   `docs/DEVELOPMENT.md`: instrucciones de desarrollo.
-   `docs/TESTING.md`: pruebas realizadas y resultados.
-   `CHANGELOG.md`: cambios relevantes.

Entregar:

-   Código fuente completo.
-   Proyecto Android Studio compilable.
-   APK instalable.
-   Instrucciones para conectar el televisor.
-   Matriz de funciones soportadas/no soportadas.
-   Limitaciones conocidas.

## 12. Instrucciones para el agente de código

1.  Inspeccionar el repositorio antes de modificar archivos.
2.  Presentar un resumen del estado inicial y los cambios propuestos.
3.  No reemplazar configuraciones existentes sin revisarlas.
4.  Trabajar por fases y mantener el proyecto compilable.
5.  Ejecutar pruebas después de cada cambio significativo.
6.  No inventar resultados de pruebas ni afirmar que se probó en el
    televisor si no hubo acceso real.
7.  No agregar dependencias sin justificar su necesidad y licencia.
8.  Mantener secretos, certificados y datos personales fuera del control
    de versiones.
9.  Documentar decisiones técnicas importantes.
10. Si una función no está soportada por el firmware, documentarlo y
    proponer alternativas sin simular que funciona.

### Primera tarea obligatoria

Comenzar por la Fase 0 y la Fase 1.

Entregar primero: - análisis de compatibilidad; - bibliotecas candidatas
y licencias; - diseño de la prueba de concepto; - riesgos y permisos
requeridos; - resultados reales de descubrimiento, emparejamiento y
envío de comandos, si se dispone del televisor.

No avanzar al desarrollo completo de la interfaz hasta demostrar la
comunicación con el dispositivo de referencia.
