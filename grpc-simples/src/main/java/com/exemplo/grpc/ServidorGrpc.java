package com.exemplo.grpc;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;

public class ServidorGrpc {

    public static void main(String[] args) throws Exception {
        Server servidor = ServerBuilder.forPort(50051)
                .addService(new SaudacaoServiceImpl())
                .build();

        servidor.start();
        System.out.println("Servidor gRPC iniciado na porta 50051...");
        servidor.awaitTermination();
    }

    static class SaudacaoServiceImpl extends SaudacaoServiceGrpc.SaudacaoServiceImplBase {
        @Override
        public void dizerOla(OlaRequest request, StreamObserver<OlaResponse> responseObserver) {
            System.out.println("Requisicao recebida com o nome: " + request.getNome());
            String texto = "Ola, " + request.getNome() + "!";

            OlaResponse resposta = OlaResponse.newBuilder()
                    .setMensagem(texto)
                    .build();

            responseObserver.onNext(resposta);
            responseObserver.onCompleted();
        }
    }
}
