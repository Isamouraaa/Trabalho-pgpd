import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.math.BigInteger;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

public class Coordenador {

    private static final long DEFAULT_N = 10_000_000_000_000L;
    private static final long DEFAULT_BLOCO = 10_000_000_000L;

    private static class Estado {
        BigInteger soma = BigInteger.ZERO;
        int feitos = 0;
        final Map<String, Integer> porCliente = new LinkedHashMap<>();
    }

    public static void main(String[] args) throws Exception {
        long n = DEFAULT_N;
        long tamanhoBloco = DEFAULT_BLOCO;
        String host = "0.0.0.0";
        int porta = 5000;
        int clientes = 1;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--n":
                    n = Long.parseLong(args[++i]);
                    break;
                case "--bloco":
                    tamanhoBloco = Long.parseLong(args[++i]);
                    break;
                case "--host":
                    host = args[++i];
                    break;
                case "--porta":
                    porta = Integer.parseInt(args[++i]);
                    break;
                case "--clientes":
                    clientes = Integer.parseInt(args[++i]);
                    break;
                default:
                    throw new IllegalArgumentException("Argumento desconhecido: " + args[i]);
            }
        }

        final Deque<long[]> blocos = new ArrayDeque<>();
        for (long i = 1; i <= n; i += tamanhoBloco) {
            long fim = Math.min(i + tamanhoBloco - 1, n);
            blocos.addLast(new long[]{i, fim});
        }
        final int totalBlocos = blocos.size();
        final Object lock = new Object();
        final Estado estado = new Estado();
        final CountDownLatch iniciar = new CountDownLatch(1);

        try (ServerSocket servidor = new ServerSocket()) {
            servidor.setReuseAddress(true);
            servidor.bind(new InetSocketAddress(InetAddress.getByName(host), porta), 128);

            System.out.println("[coord] porta " + porta + "; " + totalBlocos + " blocos; aguardando "
                    + clientes + " cliente(s)");
            mostrarEnderecosRede(porta);

            List<Thread> threads = new ArrayList<>();
            boolean tentouLiberarPorta = false;
            boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
            if (isWindows) {
                servidor.setSoTimeout(20_000);
            }

            for (int c = 0; c < clientes; c++) {
                Socket conn;
                while (true) {
                    try {
                        conn = servidor.accept();
                        servidor.setSoTimeout(0);
                        break;
                    } catch (SocketTimeoutException e) {
                        if (!tentouLiberarPorta && c == 0) {
                            tentouLiberarPorta = true;
                            tentarLiberarFirewallSeNecessario(porta);
                        }
                        servidor.setSoTimeout(0);
                    }
                }
                final Socket clienteSocket = conn;
                String nome = clienteSocket.getInetAddress().getHostAddress() + ":" + clienteSocket.getPort();
                Thread t = new Thread(() -> atender(clienteSocket, nome, blocos, totalBlocos, lock, estado, iniciar));
                t.setDaemon(true);
                t.start();
                threads.add(t);
                System.out.println("[coord] conectado: " + nome);
            }

            long t0 = System.nanoTime();
            iniciar.countDown();

            synchronized (lock) {
                while (estado.feitos < totalBlocos) {
                    lock.wait();
                }
            }
            double dt = (System.nanoTime() - t0) / 1_000_000_000.0;

            for (Thread t : threads) {
                t.join(5000);
            }

            BigInteger bn = BigInteger.valueOf(n);
            BigInteger esperado = bn.multiply(bn.add(BigInteger.ONE))
                    .multiply(bn.multiply(BigInteger.valueOf(2)).add(BigInteger.ONE))
                    .divide(BigInteger.valueOf(6));
            boolean correto = estado.soma.equals(esperado);

            StringBuilder blocosPorCliente = new StringBuilder("[");
            int idx = 0;
            for (Integer qtd : estado.porCliente.values()) {
                if (idx++ > 0) blocosPorCliente.append(", ");
                blocosPorCliente.append(qtd);
            }
            blocosPorCliente.append("]");

            System.out.printf(Locale.US,
                    "RESULTADO={\"n\": %d, \"soma\": %s, \"correto\": %s, \"tempo_s\": %.4f, \"clientes\": %d, \"blocos_por_cliente\": %s}%n",
                    n, estado.soma.toString(), correto, dt, clientes, blocosPorCliente);
        }
    }

    private static void atender(
            Socket conn,
            String nome,
            Deque<long[]> blocos,
            int totalBlocos,
            Object lock,
            Estado estado,
            CountDownLatch iniciar) {
        try (Socket socket = conn;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(
                     new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {

            iniciar.await();

            while (true) {
                long[] bloco;
                synchronized (lock) {
                    while (blocos.isEmpty() && estado.feitos < totalBlocos) {
                        lock.wait();
                    }
                    if (estado.feitos >= totalBlocos) {
                        break;
                    }
                    bloco = blocos.pollFirst();
                }

                try {
                    out.write("TASK " + bloco[0] + " " + bloco[1] + "\n");
                    out.flush();

                    String linha = in.readLine();
                    if (linha == null) {
                        throw new IOException("conexao encerrada");
                    }
                    String[] partes = linha.trim().split("\\s+");
                    BigInteger valor = new BigInteger(partes[3]);

                    synchronized (lock) {
                        estado.soma = estado.soma.add(valor);
                        estado.feitos++;
                        estado.porCliente.put(nome, estado.porCliente.getOrDefault(nome, 0) + 1);
                        lock.notifyAll();
                    }
                } catch (Exception e) {
                    System.out.println("[!] " + nome + " falhou (" + e.getMessage()
                            + "); reenfileirando [" + bloco[0] + "," + bloco[1] + "]");
                    synchronized (lock) {
                        blocos.addFirst(bloco);
                        lock.notifyAll();
                    }
                    return;
                }
            }

            try {
                out.write("STOP\n");
                out.flush();
            } catch (IOException ignored) {
            }
        } catch (Exception ignored) {
        }
    }

    private static void tentarLiberarFirewallSeNecessario(int porta) {
        System.out.println("\n[coord] Nenhum trabalhador conectou em 20s.");
        System.out.println("[coord] Se estiver usando outro PC, o Firewall do Windows pode estar bloqueando a porta " + porta + ".");
        System.out.print("[coord] Deseja solicitar acesso de Administrador para liberar a porta " + porta + " agora? [s/N]: ");
        try {
            BufferedReader teclado = new BufferedReader(
                    new InputStreamReader(System.in, StandardCharsets.UTF_8));
            String resp = teclado.readLine();
            if (resp != null && resp.trim().equalsIgnoreCase("s")) {
                ProcessBuilder pb = new ProcessBuilder(
                        "powershell", "-ExecutionPolicy", "Bypass",
                        "-File", "liberar_porta.ps1", "-Porta", String.valueOf(porta));
                pb.inheritIO();
                Process p = pb.start();
                p.waitFor();
                System.out.println("[coord] Continuando espera na porta " + porta + "...");
            } else {
                System.out.println("[coord] Continuando espera sem alterar o Firewall...");
            }
        } catch (Exception e) {
            System.err.println("[coord] Nao foi possivel abrir o script de Firewall: " + e.getMessage());
        }
    }

    private static void mostrarEnderecosRede(int porta) {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address) {
                        System.out.println("[coord] IP disponivel (" + ni.getDisplayName() + "): "
                                + addr.getHostAddress() + ":" + porta);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }
}
