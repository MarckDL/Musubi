# Auditoría de diseño (2026-12-25)

Método: guía `audit` nativa de impeccable sobre el código y capturas del celular. No se midió rendimiento ni se probó TalkBack.

| Área | Nota (0–4) | Principal hallazgo |
|------|------------|--------------------|
| Accesibilidad | 3 | Letra grande sin probar |
| Rendimiento | 3 | Sin medir; pantallas pequeñas y sin listas largas |
| Apariencia y temas | 3 | Destello oscuro al abrir en tema claro |
| Convenciones de Android | 3 | Emparejamiento sin el diseño nuevo |
| Adaptación a pantallas | 2 | Horizontal sin probar; obliga a desplazar |

Corregido ahora: tema claro neutro, color elegible con texto legible (cubierto por pruebas) y ancho máximo de 480 dp.

Corregido después (compila y pasa pruebas; sin ver en el celular): pantallas de emparejamiento, arranque según el tema y contorno de OK, interruptores y casillas.

Pendiente:
1. Probar TalkBack (la letra grande ya se probó: usable, Control requiere desplazar).
2. Distribución propia para horizontal.
3. Textos fijos en el código, sin `strings.xml`.
