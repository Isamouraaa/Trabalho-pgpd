# Compilar (Java 8+)
javac --release 8 -cp ".;lib/jna-5.5.0.jar" AfinidadeCPU.java Coordenador.java Trabalhador.java Benchmark.java

# Liberar porta no Firewall do Windows (rodar 1x como Administrador no PC do Coordenador)
powershell -ExecutionPolicy Bypass -File liberar_porta.ps1 -Porta 5000

# Host (PC do Coordenador)
java -cp ".;lib/jna-5.5.0.jar" Coordenador --n 10000000000000 --bloco 10000000000 --porta 5000 --clientes 1

# Outras maquinas (troque IP_COORD pelo IP exibido pelo Coordenador)
java -cp ".;lib/jna-5.5.0.jar" Trabalhador --host IP_COORD --porta 5000 --modo concorrente --unidades 8
java -cp ".;lib/jna-5.5.0.jar" Trabalhador --host IP_COORD --porta 5000 --modo paralelo    --unidades 8
java -cp ".;lib/jna-5.5.0.jar" Trabalhador --host IP_COORD --porta 5000 --modo afinidade   --unidades 8

# Propria maquina (localhost)
java -cp ".;lib/jna-5.5.0.jar" Trabalhador --porta 5000 --modo concorrente --unidades 8
java -cp ".;lib/jna-5.5.0.jar" Trabalhador --porta 5000 --modo paralelo    --unidades 8
java -cp ".;lib/jna-5.5.0.jar" Trabalhador --porta 5000 --modo afinidade   --unidades 8

# Benchmark (sequencial, concorrente, paralelo e afinidade)
java -cp ".;lib/jna-5.5.0.jar" Benchmark --n 100000000 --bloco 5000000 --clientes 1,2 --repeticoes 3
