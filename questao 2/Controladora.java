import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

public class Controladora {
    private final List<String> hostsTrabalhadoras;
    private final List<Integer> portasTrabalhadoras;

    public Controladora(List<String> hostsTrabalhadoras, List<Integer> portasTrabalhadoras) {
        this.hostsTrabalhadoras = hostsTrabalhadoras;
        this.portasTrabalhadoras = portasTrabalhadoras;
    }

    public long calcularSomaQuadrados(long n) throws InterruptedException {
        if (n <= 0) {
            return 0;
        }

        int numTrabalhadoras = portasTrabalhadoras.size();
        long[] resultadosParciais = new long[numTrabalhadoras];
        List<Thread> threads = new ArrayList<>();

        long tamanhoBase = n / numTrabalhadoras;
        long resto = n % numTrabalhadoras;
        long inicioAtual = 1;

        for (int i = 0; i < numTrabalhadoras; i++) {
            long quantidade = tamanhoBase + (i < resto ? 1 : 0);
            if (quantidade == 0) {
                continue;
            }

            long inicio = inicioAtual;
            long fim = inicioAtual + quantidade - 1;
            inicioAtual = fim + 1;

            final int indice = i;
            final String host = hostsTrabalhadoras.get(i);
            final int porta = portasTrabalhadoras.get(i);

            Thread t = new Thread(() -> {
                try (Socket socket = new Socket(host, porta);
                     DataOutputStream saida = new DataOutputStream(socket.getOutputStream());
                     DataInputStream entrada = new DataInputStream(socket.getInputStream())) {

                    saida.writeLong(inicio);
                    saida.writeLong(fim);
                    saida.flush();

                    resultadosParciais[indice] = entrada.readLong();
                } catch (IOException e) {
                    System.err.println("Erro na comunicação com Trabalhadora " + host + ":" + porta + " - " + e.getMessage());
                }
            });

            threads.add(t);
            t.start();
        }

        for (Thread t : threads) {
            t.join();
        }

        long somaTotal = 0;
        for (long parcial : resultadosParciais) {
            somaTotal += parcial;
        }

        return somaTotal;
    }
}
