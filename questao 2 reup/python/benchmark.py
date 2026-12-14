#!/usr/bin/env python3
import argparse, csv, json, os, subprocess, sys, time

ap = argparse.ArgumentParser()
ap.add_argument("--n", type=int, default=3 * 10**7)
ap.add_argument("--bloco", type=int, default=10**6)
ap.add_argument("--clientes", type=int, nargs="+", default=[1, 2, 4])
ap.add_argument("--unidades", type=int, default=os.cpu_count(), help="threads/processos por cliente")
ap.add_argument("--repeticoes", type=int, default=1)
a = ap.parse_args()
ncpu = os.cpu_count()
modos = ["sequencial", "concorrente", "paralelo", "afinidade"]
porta = 6000
linhas = []

for modo in modos:
    for k in a.clientes:
        tempos = []
        for _ in range(a.repeticoes):
            porta += 1
            coord = subprocess.Popen([sys.executable, "coordenador.py", "--n", str(a.n),
                "--bloco", str(a.bloco), "--porta", str(porta), "--clientes", str(k)],
                stdout=subprocess.PIPE, text=True)
            time.sleep(0.5)
            un = 1 if modo == "sequencial" else a.unidades
            ws = [subprocess.Popen([sys.executable, "trabalhador.py", "--porta", str(porta),
                "--modo", modo, "--unidades", str(un), "--nucleo-base", str((i * un) % ncpu)])
                for i in range(k)]
            saida = coord.communicate()[0]
            for w in ws: w.wait()
            r = json.loads([l for l in saida.splitlines() if l.startswith("RESULTADO=")][0][10:])
            assert r["correto"], "soma incorreta!"
            tempos.append(r["tempo_s"])
        t = sum(tempos) / len(tempos)
        linhas.append({"modo": modo, "clientes": k, "unidades": un, "tempo_s": round(t, 3)})
        print(f"{modo:12s} clientes={k} unidades={un} tempo={t:.3f}s", flush=True)

base = next(l["tempo_s"] for l in linhas if l["modo"] == "sequencial" and l["clientes"] == 1)
for l in linhas:
    l["speedup"] = round(base / l["tempo_s"], 2)
with open("resultados.csv", "w", newline="") as f:
    w = csv.DictWriter(f, fieldnames=list(linhas[0])); w.writeheader(); w.writerows(linhas)
print("\nmodo         clientes unidades tempo(s) speedup")
for l in linhas:
    print(f"{l['modo']:12s} {l['clientes']:8d} {l['unidades']:8d} {l['tempo_s']:8.3f} {l['speedup']:7.2f}")
