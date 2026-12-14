import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Benchmark {

    private static class LinhaResultado {
        final String modo;
        final int clientes;
        final int unidades;
        final double tempoS;
        double speedup;

        LinhaResultado(String modo, int clientes, int unidades, double tempoS) {
            this.modo = modo;
            this.clientes = clientes;
            this.unidades = unidades;
            this.tempoS = tempoS;
        }
    }

    public static void main(String[] args) throws Exception {
        long n = 30_000_000L;
        long bloco = 1_000_000L;
        int[] clientesLista = {1, 2, 4};
        int ncpu = Runtime.getRuntime().availableProcessors();
        int unidades = ncpu;
        int repeticoes = 1;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--n":
                    n = Long.parseLong(args[++i]);
                    break;
                case "--bloco":
                    bloco = Long.parseLong(args[++i]);
                    break;
                case "--clientes":
                    String[] parts = args[++i].split(",");
                    clientesLista = new int[parts.length];
                    for (int j = 0; j < parts.length; j++) {
                        clientesLista[j] = Integer.parseInt(parts[j].trim());
                    }
                    break;
                case "--unidades":
                    unidades = Integer.parseInt(args[++i]);
                    break;
                case "--repeticoes":
                    repeticoes = Integer.parseInt(args[++i]);
                    break;
                default:
                    throw new IllegalArgumentException("Argumento desconhecido: " + args[i]);
            }
        }

        String javaBin = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        String classpath = "." + File.pathSeparator + "lib" + File.separator + "jna-5.5.0.jar";

        String[] modos = {"sequencial", "concorrente", "paralelo", "afinidade"};
        int porta = 6000;
        List<LinhaResultado> linhas = new ArrayList<>();

        for (String modo : modos) {
            for (int k : clientesLista) {
                double somaTempos = 0.0;
                int un = modo.equals("sequencial") ? 1 : unidades;

                for (int r = 0; r < repeticoes; r++) {
                    porta++;
                    ProcessBuilder pbCoord = new ProcessBuilder(
                            javaBin, "-cp", classpath, "Coordenador",
                            "--n", String.valueOf(n),
                            "--bloco", String.valueOf(bloco),
                            "--porta", String.valueOf(porta),
                            "--clientes", String.valueOf(k));
                    pbCoord.redirectErrorStream(true);
                    Process coord = pbCoord.start();

                    Thread.sleep(500);

                    List<Process> trabalhadores = new ArrayList<>(k);
                    for (int idx = 0; idx < k; idx++) {
                        int nucleoBase = (idx * un) % ncpu;
                        ProcessBuilder pbTrab = new ProcessBuilder(
                                javaBin, "-cp", classpath, "Trabalhador",
                                "--porta", String.valueOf(porta),
                                "--modo", modo,
                                "--unidades", String.valueOf(un),
                                "--nucleo-base", String.valueOf(nucleoBase));
                        pbTrab.inheritIO();
                        trabalhadores.add(pbTrab.start());
                    }

                    String linhaResultado = null;
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(coord.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (line.startsWith("RESULTADO=")) {
                                linhaResultado = line.substring("RESULTADO=".length());
                            }
                        }
                    }
                    coord.waitFor();
                    for (Process w : trabalhadores) {
                        w.waitFor();
                    }

                    if (linhaResultado == null) {
                        throw new IllegalStateException("Coordenador nao retornou RESULTADO para modo=" + modo);
                    }
                    if (!linhaResultado.contains("\"correto\": true")) {
                        throw new IllegalStateException("Soma incorreta! Saida: " + linhaResultado);
                    }
                    somaTempos += extrairTempo(linhaResultado);
                }

                double media = Math.round((somaTempos / repeticoes) * 1000.0) / 1000.0;
                linhas.add(new LinhaResultado(modo, k, un, media));
                System.out.printf(Locale.US, "%-12s clientes=%d unidades=%d tempo=%.3fs%n",
                        modo, k, un, media);
            }
        }

        final int primeiroCliente = clientesLista[0];
        double base = linhas.stream()
                .filter(l -> l.modo.equals("sequencial") && l.clientes == primeiroCliente)
                .findFirst()
                .map(l -> l.tempoS)
                .orElse(linhas.get(0).tempoS);

        for (LinhaResultado l : linhas) {
            l.speedup = Math.round((base / l.tempoS) * 100.0) / 100.0;
        }

        try (PrintWriter pw = new PrintWriter(new FileWriter("resultados.csv"))) {
            pw.println("modo,clientes,unidades,tempo_s,speedup");
            for (LinhaResultado l : linhas) {
                pw.printf(Locale.US, "%s,%d,%d,%.3f,%.2f%n",
                        l.modo, l.clientes, l.unidades, l.tempoS, l.speedup);
            }
        }

        System.out.println("\nmodo         clientes unidades tempo(s) speedup");
        for (LinhaResultado l : linhas) {
            System.out.printf(Locale.US, "%-12s %8d %8d %8.3f %7.2f%n",
                    l.modo, l.clientes, l.unidades, l.tempoS, l.speedup);
        }
    }

    private static double extrairTempo(String json) {
        String key = "\"tempo_s\": ";
        int idx = json.indexOf(key);
        if (idx < 0) {
            throw new IllegalStateException("Campo tempo_s nao encontrado em: " + json);
        }
        int start = idx + key.length();
        int end = json.indexOf(',', start);
        return Double.parseDouble(json.substring(start, end).trim());
    }
}
