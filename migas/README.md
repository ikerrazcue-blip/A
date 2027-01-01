# Migas

Diario de comidas personal: escribes o dictas una lista y la convierte en alimentos, calorías y macros.
`index.html` es la app completa y se abre sola en el navegador, sin servidor.

```bash
npm pack tempo-food-db && tar xzf tempo-food-db-*.tgz      # datos USDA SR Legacy (TempoLife, CC-BY-4.0)
python3 build.py package/data/tempolife-foods.json          # regenera index.html
node test.cjs                                               # pruebas (Playwright)
```

Para añadir alimentos, edita `foods.txt` o `recipes.txt` y la interfaz en `template.html`; no edites `index.html`.
