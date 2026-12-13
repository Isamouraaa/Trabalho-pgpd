import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.List;

public class Servidor {
    private static final int PORTA_SERVIDOR = 6000;

    public static void main(String[] args) {
        // Endereços das instâncias de Trabalhadora disponíveis
        List<String> hosts = Arrays.asList("localhost", "localhost");
        List<Integer> portas = Arrays.asList(5001, 5002);

        Controladora controladora = new Controladora(hosts, portas);

        try (ServerSocket serverSocket = new ServerSocket(PORTA_SERVIDOR)) {
            System.out.println("Servidor iniciado na porta " + PORTA_SERVIDOR + ". Aguardando clientes...");

            while (true) {
                Socket clienteSocket = serverSocket.accept();
                System.out.println("Novo cliente conectado: " + clienteSocket.getInetAddress().getHostAddress());

                // Cria uma thread dedicada para atender cada cliente
                Thread threadCliente = new Thread(() -> atenderCliente(clienteSocket, controladora));
                threadCliente.start();
            }
        } catch (IOException e) {
            System.err.println("Erro no Servidor: " + e.getMessage());
        }
    }

    private static void atenderCliente(Socket clienteSocket, Controladora controladora) {
        try (Socket socket = clienteSocket;
             DataInputStream entrada = new DataInputStream(socket.getInputStream());
             DataOutputStream saida = new DataOutputStream(socket.getOutputStream())) {

            long n = entrada.readLong();
            System.out.println("[" + Thread.currentThread().getName() + "] Recebido N = " + n);

            long resultado = controladora.calcularSomaQuadrados(n);

            saida.writeLong(resultado);
            saida.flush();
            System.out.println("[" + Thread.currentThread().getName() + "] Resultado enviado: " + resultado);
        } catch (IOException | InterruptedException e) {
            System.err.println("Erro ao atender cliente: " + e.getMessage());
        }
    }
}
