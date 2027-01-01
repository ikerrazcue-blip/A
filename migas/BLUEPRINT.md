# Blueprint: diario de comidas tipo Fitia

Alcance: solo información pública, vista en resultados de búsqueda el 2027-01-01. No se ha abierto la app, ni su web
(bloqueada por la red), ni el APK. Objetivo: una app propia con funciones equivalentes, sin código, datos, textos ni pantallas de Fitia.

| ID | Fuente | Fiabilidad |
|---|---|---|
| DOC-1 | Resumen de búsqueda de fitia.app (funcionalidades, gratis vs Premium) | De apoyo |
| DOC-2 | Resumen de búsqueda de App Store y reseñas | De apoyo |
| USR-1 | Descripción de la lista y el audio dada por el usuario | Directa |
| UI-1 | Siete capturas aportadas por el usuario, 2027-01-01 | Directa; solo muestran que el control existe |

| Función | Estado | Evidencia | En Migas |
|---|---|---|---|
| Lista escrita que se convierte en alimentos | Inferida | USR-1, DOC-2 | Sí, intérprete local |
| ¿La lista es de pago? | Contradictoria | USR-1 dice que sí; DOC-1, que el texto es gratis | Gratis |
| Registro por voz | Inferida; de pago según una tabla | USR-1, DOC-1 | Sí, dictado a la misma lista |
| Calorías y macros diarios | Inferida | DOC-2 | Sí |
| Planes de comidas | Inferida, Premium | DOC-1, DOC-2 | Menú sencillo ajustado a calorías |
| Alimentos propios | Inferida | DOC-1 | Sí |
| Agua, pasos, ejercicio, suplementos, notas, rango de peso, racha | Observada en capturas del usuario (UI-1) | Sí, con diseño propio; pasos a mano |
| Código de barras, foto, sincronización de salud, coach, lista de la compra | Inferida; la sincronización, observada (UI-1) | No |
| Fórmulas internas, pantallas, API | Desconocida | – | Diseño propio |

## Reglas de Migas
- Objetivo: Mifflin-St Jeor por actividad; nunca por debajo del metabolismo basal salvo que se escriban las calorías a mano.
- Sin cantidad se usa una ración supuesta y se avisa. Lo que no se reconoce no se inventa: se muestra como no encontrado.
- Nutrientes: USDA SR Legacy (`foods.txt` enlaza cada nombre con su ficha). Platos (`recipes.txt`): calculados por ingredientes.
- Aproximaciones: merluza = merlán; dorada = lubina; queso curado = cabra semicurado; pesos por unidad estimados.
