"""Genera index.html a partir de template.html, foods.txt, recipes.txt y la tabla USDA.
Uso: python3 build.py ruta/tempolife-foods.json   (npm pack tempo-food-db)"""
import json, sys, difflib, re
from pathlib import Path
here = Path(__file__).parent
usda = {}
for x in json.load(open(sys.argv[1])):
    if x['source'] == 'usda_sr_legacy': usda.setdefault(x['name'], x)
def rows(f): return [l.split('|') for l in (here/f).read_text().splitlines() if l and l[0] != '#']
def meas(s): return {k: float(v) for k, v in (m.split(':') for m in s.split(',') if m)}
foods, bad, aliases = [], [], {}
def add(n, al, v, u, m, g, src):
    al = al.split(';')
    for a in al:
        if a in aliases: bad.append(f'alias repetido: {a} ({n} / {aliases[a]})')
        aliases[a] = n
    foods.append(dict(n=n, a=al, k=v[0], p=v[1], c=v[2], f=v[3], b=v[4], u=float(u), m=meas(m), g=g, s=src))
for n, al, key, u, m, g in rows('foods.txt'):
    x = usda.get(key)
    if not x:
        bad.append(f'{n}: {key} -> {difflib.get_close_matches(key, usda, 4, .5)}'); continue
    v = [x[c] or 0 for c in ('kcal_per_100g', 'protein_g', 'carbs_g', 'fat_g', 'fiber_g')]
    add(n, al, v, u, m, g, 'USDA: ' + key)
by = {f['n']: f for f in foods}
for n, al, u, m, ing, tot in rows('recipes.txt'):
    parts = re.findall(r'([^:]+):([\d.]+)(?:,|$)', ing)
    miss = [p for p, _ in parts if p not in by]
    if miss: bad.append(f'{n}: faltan {miss}'); continue
    v = [round(sum(by[p][c] * float(g) for p, g in parts) / float(tot), 1) for c in 'kpcfb']
    add(n, al, v, u, m, '', 'Receta calculada con datos USDA')
for n, al, v, u, m, g in rows('aprox.txt'):
    add(n, al, [float(x) for x in v.split(';')], u, m, g, 'Aproximado, sin ficha oficial')
if bad: sys.exit('\n'.join(bad))
if (here/'template.html').exists():
    data = '[\n' + ',\n'.join(json.dumps(f, ensure_ascii=False, separators=(',', ':')) for f in foods) + '\n]'
    (here/'index.html').write_text((here/'template.html').read_text().replace('/*FOODS*/[]', data.replace('<', '\\u003c')))
as_ = here/'android/app/src/main/assets'; as_.mkdir(parents=True, exist_ok=True)
(as_/'alimentos.json').write_text(json.dumps(foods, ensure_ascii=False, separators=(',', ':')))
print(len(foods), 'alimentos,', len(aliases), 'formas de nombrarlos')
