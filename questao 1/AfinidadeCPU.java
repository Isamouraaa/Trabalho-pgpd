import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

public class AfinidadeCPU {

    private static volatile boolean avisoExibido = false;

    private interface Kernel32 extends Library {
        Kernel32 INSTANCE = Native.load("kernel32", Kernel32.class);
        Pointer GetCurrentThread();
        Pointer SetThreadAffinityMask(Pointer hThread, Pointer dwThreadAffinityMask);
    }

    public static void fixarNoNucleo(int coreId) {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (!os.contains("win")) {
            avisarUmaVez("afinidade via Kernel32 disponivel apenas no Windows; ignorando.");
            return;
        }
        try {
            long mascara = 1L << coreId;
            Pointer threadAtual = Kernel32.INSTANCE.GetCurrentThread();
            Pointer resultado = Kernel32.INSTANCE.SetThreadAffinityMask(
                    threadAtual, Pointer.createConstant(mascara));
            if (Pointer.nativeValue(resultado) == 0) {
                avisarUmaVez("SetThreadAffinityMask falhou para o nucleo " + coreId);
            }
        } catch (Throwable e) {
            avisarUmaVez("afinidade indisponivel neste ambiente (" + e.getMessage() + ")");
        }
    }

    private static synchronized void avisarUmaVez(String msg) {
        if (!avisoExibido) {
            System.err.println("[aviso] " + msg);
            avisoExibido = true;
        }
    }
}
