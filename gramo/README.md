# Gramo

Diario de comidas personal: escribes o dictas una lista y la convierte en alimentos, calorías y macros.
`index.html` es la app completa y se abre sola en el navegador, sin servidor.

```bash
npm pack tempo-food-db && tar xzf tempo-food-db-*.tgz      # datos USDA SR Legacy (TempoLife, CC-BY-4.0)
python3 build.py package/data/tempolife-foods.json          # regenera index.html
node test.cjs                                               # pruebas (Playwright)
```

Para añadir alimentos, edita `foods.txt` o `recipes.txt` y la interfaz en `template.html`; no edites `index.html`.

## Android

`android/` es una app nativa (Kotlin y Jetpack Compose) con los mismos datos; `build.py` también genera su `alimentos.json`.

```bash
cd android && gradle :app:testDebugUnitTest :app:assembleRelease      # SDK de Android 36 y Java 21
```

- **Lectura:** `Ia.kt` pasa la frase entera a Gemma 4 E2B (LiteRT-LM, dentro del móvil), que devuelve momento, gramos y alimento. `Lector.kt` busca cada alimento en la tabla. Si es un plato que no está, la IA lo separa en ingredientes y se calcula con ellos. La IA nunca pone calorías.
- Las instrucciones y ejemplos del modelo están en `assets/ia_leer.txt` e `ia_dividir.txt`. Sin el modelo descargado (2,5 GB) se usa una lectura sencilla.
- **Piezas físicas:** `Piezas.kt`, `Tacto.kt`, `Sonido.kt`. Plan en `CONTROLES.md`.
- **Firma:** se lee de `android/firma.properties` (`archivo`, `clave`, `alias`), que no está en el repositorio. Sin la misma clave, una versión nueva no se instala encima de la anterior.
- `-Pabi=x86_64` compila para el emulador. `aprox.txt` reúne los pocos alimentos sin ficha oficial; la app los marca como aproximados.
