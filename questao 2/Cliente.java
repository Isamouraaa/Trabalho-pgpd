import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.Scanner;

public class Cliente {
    private static final String HOST_SERVIDOR = "127.0.0.1";
    private static final int PORTA_SERVIDOR = 6000;

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            System.out.print("Digite o valor de N para calcular (1^2 + 2^2 + ... + N^2): ");
            long n = scanner.nextLong();

            try (Socket socket = new Socket(HOST_SERVIDOR, PORTA_SERVIDOR);
                 DataOutputStream saida = new DataOutputStream(socket.getOutputStream());
                 DataInputStream entrada = new DataInputStream(socket.getInputStream())) {

                saida.writeLong(n);
                saida.flush();

                long resultado = entrada.readLong();
                System.out.println("Resultado = " + resultado);
            } catch (IOException e) {
                System.err.println("Erro ao conectar ao Servidor: " + e.getMessage());
            }
        }
    }
}
