#!/usr/bin/env python3
import argparse, multiprocessing as mp, os, socket, sys
from concurrent.futures import ThreadPoolExecutor


def fixar_nucleo(nucleo):
    if sys.platform == "win32":
        import ctypes
        k32 = ctypes.windll.kernel32
        k32.GetCurrentProcess.restype = ctypes.c_void_p
        k32.SetProcessAffinityMask.argtypes = [ctypes.c_void_p, ctypes.c_size_t]
        k32.SetProcessAffinityMask.restype = ctypes.c_int
        if not k32.SetProcessAffinityMask(k32.GetCurrentProcess(), 1 << nucleo):
            raise OSError(f"SetProcessAffinityMask falhou (núcleo {nucleo})")
    elif hasattr(os, "sched_setaffinity"):
        os.sched_setaffinity(0, {nucleo})
    else:
        print("[aviso] afinidade não suportada neste SO; ignorando", flush=True)


def soma_quadrados(ini, fim):
    s = 0
    for i in range(ini, fim + 1):
        s += i * i
    return s


def dividir(ini, fim, k):
    tam = fim - ini + 1
    passo, resto = divmod(tam, k)
    partes, atual = [], ini
    for j in range(k):
        n = passo + (1 if j < resto else 0)
        if n:
            partes.append((atual, atual + n - 1))
        atual += n
    return partes


def _fixa_afinidade(nucleos):
    idx = (mp.current_process()._identity[0] - 1) % len(nucleos)
    fixar_nucleo(nucleos[idx])


def _calc(args):
    return soma_quadrados(*args)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--porta", type=int, default=5000)
    ap.add_argument("--modo", choices=["sequencial", "concorrente", "paralelo", "afinidade"],
                    default="paralelo")
    ap.add_argument("--unidades", type=int, default=os.cpu_count(),
                    help="nº de threads/processos internos")
    ap.add_argument("--nucleo-base", type=int, default=0,
                    help="primeiro núcleo usado no modo afinidade")
    a = ap.parse_args()

    ncpu = os.cpu_count()
    pool = None
    if a.modo == "concorrente":
        pool = ThreadPoolExecutor(a.unidades)
    elif a.modo == "paralelo":
        pool = mp.Pool(a.unidades)
    elif a.modo == "afinidade":
        nucleos = [(a.nucleo_base + i) % ncpu for i in range(a.unidades)]
        pool = mp.Pool(a.unidades, initializer=_fixa_afinidade, initargs=(nucleos,))

    def calcular(ini, fim):
        if a.modo == "sequencial":
            return soma_quadrados(ini, fim)
        partes = dividir(ini, fim, a.unidades)
        if a.modo == "concorrente":
            return sum(pool.map(_calc, partes))
        return sum(pool.map(_calc, partes, chunksize=1))

    s = socket.create_connection((a.host, a.porta))
    f = s.makefile("rw", encoding="utf-8", newline="\n")
    while True:
        linha = f.readline()
        if not linha or linha.startswith("STOP"):
            break
        _, ini, fim = linha.split()
        ini, fim = int(ini), int(fim)
        f.write(f"RESULT {ini} {fim} {calcular(ini, fim)}\n"); f.flush()
    s.close()
    if pool:
        pool.shutdown() if a.modo == "concorrente" else (pool.close(), pool.join())


if __name__ == "__main__":
    main()
