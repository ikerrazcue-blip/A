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

`android/` mete la misma `index.html` en una app con vibración, dictado del sistema e IA dentro del móvil.

```bash
cd android && gradle :app:assembleRelease      # necesita el SDK de Android 36
```

- La firma se lee de `android/firma.properties` (`archivo`, `clave`, `alias`), que no está en el repositorio. Sin la misma clave, una versión nueva no se instala encima de la anterior.
- IA: Gemma 4 E2B (Apache 2.0) con LiteRT-LM. Se descarga desde la app (2,5 GB). Solo propone ingredientes y gramos; las calorías salen siempre de la tabla.
- `-Pabi=x86_64` compila para el emulador. Plan de los controles físicos: `CONTROLES.md`.
