"""Une alimentos.txt con los valores USDA SR Legacy y genera index.html.

Uso: python3 construir.py [tempolife-foods.json]
Sin argumento reutiliza datos.json, ya calculado.
"""
import difflib, json, pathlib, sys

AQUI = pathlib.Path(__file__).resolve().parent
CAMPOS = ("kcal_per_100g", "protein_g", "carbs_g", "fat_g")


def calcular(origen):
    filas = {}
    for f in json.loads(pathlib.Path(origen).read_text()):
        if f["source"] == "usda_sr_legacy":
            filas.setdefault(f["name"], []).append([f[c] or 0 for c in CAMPOS])
    salida, fallos = [], []
    for linea in (AQUI / "alimentos.txt").read_text().splitlines():
        if not linea.strip() or linea.startswith("#"):
            continue
        nombre, alias, fila, gramos, unidades = [p.strip() for p in linea.split("|")]
        if fila == "=0":
            v, origen_fila = [0, 0, 0, 0], ""
        elif fila.startswith("="):
            partes = [p.split(":") for p in fila[1:].split("+")]
            total = sum(float(g) for _, g in partes)
            base = {a["n"]: a["v"] for a in salida}
            v = [round(sum(base[n][i] * float(g) for n, g in partes) / total, 1) for i in range(4)]
            origen_fila = ""
        elif fila not in filas:
            fallos.append((fila, difflib.get_close_matches(fila, filas, 5, 0.5)))
            continue
        else:
            v, origen_fila = filas[fila][0], fila
            kcals = [x[0] for x in filas[fila]]
            if max(kcals) - min(kcals) > 0.05 * max(kcals):
                print("Revisar, filas repetidas con valores distintos:", fila, filas[fila])
        salida.append({"n": nombre, "a": [a.strip() for a in alias.split(";")], "v": v, "g": float(gramos),
                       "u": {k: float(x) for k, x in (p.split("=") for p in unidades.split(",") if p)},
                       "f": origen_fila})
    for fila, parecidas in fallos:
        print("NO EXISTE:", fila, "->", parecidas)
    if fallos:
        sys.exit(1)
    for a in salida:
        k, p, c, g = a["v"]
        if abs(4 * p + 4 * c + 9 * g - k) > max(25, 0.2 * k):
            print("Energía y macros no cuadran:", a["n"], a["v"])
    (AQUI / "datos.json").write_text("[\n" + ",\n".join(json.dumps(a, ensure_ascii=False) for a in salida) + "\n]\n")


if len(sys.argv) > 1:
    calcular(sys.argv[1])
datos = (AQUI / "datos.json").read_text().replace("<", "\\u003c")
plantilla = AQUI / "plantilla.html"
if plantilla.exists():
    motor = (AQUI / "motor.js").read_text()
    html = plantilla.read_text().replace("/*DATOS*/", datos).replace("/*MOTOR*/", motor)
    (AQUI / "index.html").write_text(html)
print(len(json.loads(datos)), "alimentos")
