package com.exemplo.grpc;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class ClienteGrpc {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);
        System.out.print("Digite seu nome: ");
        String nome = scanner.nextLine();

        ManagedChannel canal = ManagedChannelBuilder
                .forAddress("localhost", 50051)
                .usePlaintext()
                .build();

        try {
            SaudacaoServiceGrpc.SaudacaoServiceBlockingStub stub =
                    SaudacaoServiceGrpc.newBlockingStub(canal);

            OlaRequest requisicao = OlaRequest.newBuilder()
                    .setNome(nome)
                    .build();

            OlaResponse resposta = stub.dizerOla(requisicao);
            System.out.println("Resposta do servidor: " + resposta.getMensagem());
        } finally {
            canal.shutdown();
            scanner.close();
        }
    }
}
