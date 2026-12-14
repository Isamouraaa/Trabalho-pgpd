import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.math.BigInteger;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class Trabalhador {

    private static final int CONNECT_TIMEOUT_MS = 10_000;

    public static void main(String[] args) throws Exception {
        String host = "127.0.0.1";
        int porta = 5000;
        String modo = "paralelo";
        int ncpu = Runtime.getRuntime().availableProcessors();
        int unidades = ncpu;
        int nucleoBase = 0;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--host":
                    host = args[++i];
                    break;
                case "--porta":
                    porta = Integer.parseInt(args[++i]);
                    break;
                case "--modo":
                    modo = args[++i].toLowerCase();
                    break;
                case "--unidades":
                    unidades = Integer.parseInt(args[++i]);
                    break;
                case "--nucleo-base":
                    nucleoBase = Integer.parseInt(args[++i]);
                    break;
                default:
                    throw new IllegalArgumentException("Argumento desconhecido: " + args[i]);
            }
        }

        if (!modo.equals("sequencial") && !modo.equals("concorrente")
                && !modo.equals("paralelo") && !modo.equals("afinidade")) {
            throw new IllegalArgumentException("Modo invalido: " + modo);
        }

        ExecutorService pool = modo.equals("sequencial") ? null : Executors.newFixedThreadPool(unidades);

        try (Socket socket = conectar(host, porta);
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(
                     new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {

            String linha;
            while ((linha = in.readLine()) != null) {
                if (linha.startsWith("STOP")) {
                    break;
                }
                String[] partes = linha.trim().split("\\s+");
                long ini = Long.parseLong(partes[1]);
                long fim = Long.parseLong(partes[2]);

                BigInteger res = calcular(modo, pool, unidades, nucleoBase, ncpu, ini, fim);
                out.write("RESULT " + ini + " " + fim + " " + res.toString() + "\n");
                out.flush();
            }
        } finally {
            if (pool != null) {
                pool.shutdown();
            }
        }
    }

    private static Socket conectar(String host, int porta) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, porta), CONNECT_TIMEOUT_MS);
            return socket;
        } catch (SocketTimeoutException | ConnectException e) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            System.err.println("[erro] Nao foi possivel conectar ao coordenador em " + host + ":" + porta);
            System.err.println("[dica] Se estiver usando dois PCs diferentes:");
            System.err.println("  1. No PC do Coordenador, libere a porta TCP " + porta
                    + " no Firewall do Windows (ex: execute liberar_porta.ps1 como Administrador).");
            System.err.println("  2. Verifique se o IP informado bate com o IP exibido pelo Coordenador.");
            System.err.println("  3. Confira se os dois PCs estao na mesma rede/VPN e sem isolamento de cliente no Wi-Fi.");
            throw e;
        }
    }

    private static BigInteger calcular(
            String modo,
            ExecutorService pool,
            int unidades,
            int nucleoBase,
            int ncpu,
            long ini,
            long fim) throws Exception {
        if (modo.equals("sequencial")) {
            return contadorPrimos(ini, fim);
        }

        List<long[]> partes = dividir(ini, fim, unidades);
        List<Future<BigInteger>> futuros = new ArrayList<>(partes.size());

        for (int idx = 0; idx < partes.size(); idx++) {
            final long[] parte = partes.get(idx);
            final int indice = idx;
            futuros.add(pool.submit(() -> {
                if (modo.equals("concorrente")) {
                    AfinidadeCPU.fixarNoNucleo(nucleoBase % ncpu);
                } else if (modo.equals("afinidade")) {
                    AfinidadeCPU.fixarNoNucleo((nucleoBase + indice) % ncpu);
                }
                return contadorPrimos(parte[0], parte[1]);
            }));
        }

        BigInteger total = BigInteger.ZERO;
        for (Future<BigInteger> f : futuros) {
            total = total.add(f.get());
        }
        return total;
    }

    private static BigInteger contaPrimos(long ini, long fim) {
        BigInteger s = BigInteger.ZERO;
        cursor = 1;
        contador = 0;
        for (long i = ini; i <= fim; i++) {
            BigInteger bi = BigInteger.valueOf(i);
            if (i <= 0) {continue;}
            if (i == 2) {contador += 1;}
            if (i % 2 == 0) {contador += 1;}
            else {continue;}
        }
        return contador;
    }

    private static List<long[]> dividir(long ini, long fim, int k) {
        long tam = fim - ini + 1;
        long passo = tam / k;
        long resto = tam % k;
        List<long[]> partes = new ArrayList<>(k);
        long atual = ini;
        for (int j = 0; j < k; j++) {
            long n = passo + (j < resto ? 1 : 0);
            if (n > 0) {
                partes.add(new long[]{atual, atual + n - 1});
            }
            atual += n;
        }
        return partes;
    }
}
