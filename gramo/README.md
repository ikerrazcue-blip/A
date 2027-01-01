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

- **Lectura:** Gemma 4 E2B (LiteRT-LM, dentro del móvil) lee la frase entera y devuelve, por alimento, el trozo de frase, el momento, cuántos, de qué medida y qué es. No hace cuentas ni pone calorías:
  1. La app contrasta la cantidad con el trozo de frase (`contar`) y multiplica por lo que pesa la medida en la tabla (`gramos`). El peso que estima la IA solo se usa si la tabla no lo tiene.
  2. Si el nombre no está tal cual, la app saca los parecidos (`candidatos`), la IA elige uno (`ia_elegir.txt`) y la app comprueba que no sea solo un ingrediente (`valida`).
  3. Si no es ninguno, la IA lo separa en ingredientes (`ia_dividir.txt`) y se calcula con ellos. Si tampoco, queda sin valores y no suma.
- **Coach** (`Coach.kt`): un paso lee si hay órdenes (`ia_ordenes.txt`), la app descarta lo que la persona no haya dicho y ejecuta el resto, siempre con Deshacer; otro paso conversa con los datos del diario delante (`ia_coach.txt`). Las ideas de platos las pesa y suma la app.
- Las instrucciones y ejemplos del modelo están en `assets/ia_*.txt`. Sin el modelo descargado (2,5 GB) se usa una lectura sencilla.
- **Piezas físicas:** `Piezas.kt`, `Tacto.kt`, `Sonido.kt`. Plan en `CONTROLES.md`.
- **Firma:** se lee de `android/firma.properties` (`archivo`, `clave`, `alias`), que no está en el repositorio. Sin la misma clave, una versión nueva no se instala encima de la anterior.
- `-Pabi=x86_64` compila para el emulador. `aprox.txt` reúne los pocos alimentos sin ficha oficial; la app los marca como aproximados.
