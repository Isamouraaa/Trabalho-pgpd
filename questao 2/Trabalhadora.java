import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Trabalhadora {
    public static void main(String[] args) {
        int porta = 5001;
        if (args.length > 0) {
            porta = Integer.parseInt(args[0]);
        }

        try (ServerSocket serverSocket = new ServerSocket(porta)) {
            System.out.println("Trabalhadora iniciada na porta " + porta + ". Aguardando tarefas...");

            while (true) {
                try (Socket socket = serverSocket.accept();
                     DataInputStream entrada = new DataInputStream(socket.getInputStream());
                     DataOutputStream saida = new DataOutputStream(socket.getOutputStream())) {

                    long inicio = entrada.readLong();
                    long fim = entrada.readLong();

                    System.out.println("Trabalhadora [" + porta + "] calculando intervalo: [" + inicio + ", " + fim + "]");

                    long somaParcial = 0;
                    for (long i = inicio; i <= fim; i++) {
                        somaParcial += i * i;
                    }

                    saida.writeLong(somaParcial);
                    saida.flush();
                    System.out.println("Trabalhadora [" + porta + "] enviou resultado parcial: " + somaParcial);
                } catch (IOException e) {
                    System.err.println("Erro ao processar tarefa na Trabalhadora [" + porta + "]: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("Erro ao iniciar Trabalhadora na porta " + porta + ": " + e.getMessage());
        }
    }
}
