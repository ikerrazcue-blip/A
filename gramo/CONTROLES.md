# Controles físicos de Gramo

Regla: solo lo que **confirma, mide o borra** se siente como una pieza. Navegar, leer y escribir siguen siendo normales.
Cada pieza tiene recorrido, muescas, tope y vuelta; lo que se ve, lo que suena y lo que vibra ocurre a la vez.

| Pieza | Dónde | Gesto | Tacto | Estado |
|---|---|---|---|---|
| Palanca | Guardar comida | Arrastrar el tirador por la regla hasta el tope; si se suelta antes, vuelve | 11 muescas cada vez más fuertes y golpe seco | Hecha |
| Pulsador | Vasos de agua, suplementos | Tocar | El botón se hunde y hace clic | Hecha |
| Rueda | Gramos de un alimento | Deslizar la regla bajo la aguja | Una muesca cada 5 g, más marcada cada 50 g; tiene inercia | Hecha |
| Báscula | Pesarme | Deslizar una regla bajo una aguja fija | Muesca cada 0,1 kg, fuerte cada kilo | Hecha |
| Cerrojo | Borrar modelo o restaurar copia | Mantener y girar un cuarto de vuelta | Tensión que crece y suelta al final | Después |
| Sello | Cerrar el día | Mantener pulsado hasta que estampa | Golpe grave | Por decidir |

## Motor
- `tacto(gesto, fuerza)`; gestos: `muesca`, `clic`, `tope`, `muelle`.
- En la APK, `Tacto.kt` usa las primitivas hápticas de Android; si el móvil no las tiene, efectos predefinidos; si tampoco, pulsos cortos.
- El sonido se sintetiza al abrir la app (ruido filtrado más un golpe grave) en `Sonido.kt`. No hay grabaciones.

## Límites
- Con lector de pantalla o teclado, la palanca se activa como un botón. En Objetivo se puede volver al botón normal o quitar el sonido.
- La intensidad real solo se puede afinar en la mano, con cada móvil.
