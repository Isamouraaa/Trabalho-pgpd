#!/usr/bin/env python3
import argparse, json, socket, sys, threading, time
from collections import deque


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--n", type=int, default=10**13, help="N (soma de 1^2..N^2)")
    ap.add_argument("--bloco", type=int, default=10**10, help="tamanho do bloco")
    ap.add_argument("--host", default="0.0.0.0")
    ap.add_argument("--porta", type=int, default=5000)
    ap.add_argument("--clientes", type=int, default=1,
                    help="nº de trabalhadores a aguardar antes de iniciar")
    a = ap.parse_args()

    blocos = deque((i, min(i + a.bloco - 1, a.n)) for i in range(1, a.n + 1, a.bloco))
    total_blocos = len(blocos)
    cond = threading.Condition()
    estado = {"soma": 0, "feitos": 0, "por_cliente": {}}
    iniciar = threading.Event()

    def atender(conn, addr):
        nome = f"{addr[0]}:{addr[1]}"
        f = conn.makefile("rw", encoding="utf-8", newline="\n")
        iniciar.wait()
        while True:
            with cond:
                while not blocos and estado["feitos"] < total_blocos:
                    cond.wait()
                if estado["feitos"] >= total_blocos:
                    break
                ini, fim = blocos.popleft()
            try:
                f.write(f"TASK {ini} {fim}\n"); f.flush()
                linha = f.readline()
                if not linha:
                    raise ConnectionError("conexão encerrada")
                _, _, _, valor = linha.split()
                with cond:
                    estado["soma"] += int(valor)
                    estado["feitos"] += 1
                    estado["por_cliente"][nome] = estado["por_cliente"].get(nome, 0) + 1
                    cond.notify_all()
            except Exception as e:
                print(f"[!] {nome} falhou ({e}); reenfileirando [{ini},{fim}]", flush=True)
                with cond:
                    blocos.appendleft((ini, fim))
                    cond.notify_all()
                conn.close()
                return
        try:
            f.write("STOP\n"); f.flush()
        except Exception:
            pass
        conn.close()

    srv = socket.socket()
    if sys.platform != "win32":
        srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    srv.bind((a.host, a.porta)); srv.listen(128)
    print(f"[coord] porta {a.porta}; {total_blocos} blocos; aguardando {a.clientes} cliente(s)", flush=True)
    threads = []
    for _ in range(a.clientes):
        conn, addr = srv.accept()
        t = threading.Thread(target=atender, args=(conn, addr), daemon=True)
        t.start(); threads.append(t)
        print(f"[coord] conectado: {addr}", flush=True)

    t0 = time.perf_counter()
    iniciar.set()
    with cond:
        while estado["feitos"] < total_blocos:
            cond.wait()
    dt = time.perf_counter() - t0
    for t in threads:
        t.join(timeout=5)

    esperado = a.n * (a.n + 1) * (2 * a.n + 1) // 6
    print("RESULTADO=" + json.dumps({
        "n": a.n, "soma": estado["soma"], "correto": estado["soma"] == esperado,
        "tempo_s": round(dt, 4), "clientes": a.clientes,
        "blocos_por_cliente": list(estado["por_cliente"].values())}), flush=True)


if __name__ == "__main__":
    main()
