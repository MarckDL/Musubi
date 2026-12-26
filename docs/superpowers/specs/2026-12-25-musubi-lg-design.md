# Musubi en televisores LG (webOS): diseño

Aprobado por el usuario el 2026-12-25 (camino «por etapas»).

## Para qué

Que Musubi haga en las teles LG de dos amigos **lo mismo que en la Hisense** del usuario. Una es de
65" 4K UHD; se asume webOS en ambas (sin confirmar: pedir modelo y versión en la primera visita).

## Caminos considerados

1. Solo infrarrojos LG: rápido, sin teclado ni lista de apps.
2. Solo Wi-Fi webOS: casi todo, mucho trabajo, nada utilizable hasta el final.
3. **Elegido:** primero infrarrojos LG (usable en la primera visita), después varios televisores guardados y
   Wi-Fi webOS.

## Arranque y agregar televisores

Aprobado el 2026-12-25. No se pregunta marca ni sistema: sin televisor guardado, la app busca en la red
Android TV y (etapa C) webOS a la vez, y con una IP escrita a mano prueba cuál responde. Debajo, «Usar
infrarrojos» pregunta la marca, porque por infrarrojos no se puede detectar. «Ajustes > Agregar televisor»
(etapa B) abre la misma búsqueda. Descartado: elegir primero marca (no dice el sistema) o sistema (casi nadie
lo sabe).

## Varios televisores (aprobado el 2026-12-25)

- Una entrada por televisor real, con su marca. Wi-Fi e infrarrojos son dos formas de controlar la misma.
- La marca la informa la tele Android TV (`remote_configure.device_info.vendor`, sin confirmar qué manda la
  Hisense). Si no se reconoce, se pregunta al pasar a infrarrojos. Marca conocida sin códigos (Sony, TCL…):
  solo Wi-Fi.
- La línea de estado abre la lista para cambiar de tele y «Agregar televisor» (también en Ajustes).
- Infrarrojos desde «Agregar» crea otra entrada, con la marca que falta ya marcada.
- «Wi-Fi» en una entrada solo de infrarrojos busca y empareja sobre esa misma entrada.

## Alcance por función (Wi-Fi webOS)

Sí: flechas, OK, Atrás, Inicio, menú, volumen y silencio, canales y números, touchpad, teclado,
lista de apps y de entradas que entrega la tele, apagar.
No: **micrófono** (no hay endpoint de voz conocido). Encender: por infrarrojos o por Wake-on-LAN (añadido el 2026-12-25 a pedido del usuario).

## Restricciones

- No hay tele LG para probar: todo lo de LG se comprueba en visitas. Nunca afirmar que funciona sin eso.
- El emparejamiento actual de la Hisense no puede perderse al migrar a varios televisores.
- La clave de emparejamiento de webOS (`client-key`) es un secreto: cifrada, nunca en texto plano ni en logs.
- El certificado de la LG se fija al emparejar (no desactivar la verificación). Solo `wss` (3001);
  `ws` (3000, teles de antes de 2018) solo si una visita demuestra que hace falta.
- Dependencias nuevas, con motivo y licencia anotados.

## Fuera de alcance

Samsung, Sony fuera de Android TV, Roku; varios usuarios.

## Referencias

- Protocolo webOS: <https://github.com/home-assistant-libs/aiowebostv> (Apache-2.0).
- Códigos infrarrojos: <https://github.com/Lucaslhm/Flipper-IRDB>, carpeta `TVs/LG` (CC0).
