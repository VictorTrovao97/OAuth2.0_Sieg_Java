package com.sieg.auth.samples;

import com.sieg.auth.SiegIntegrationClient;
import com.sieg.auth.SiegOAuthOptions;
import com.sieg.auth.store.InMemorySiegTokenStore;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.HashMap;
import java.util.Map;

public class Main {

    public static void main(String[] args) throws IOException {

        // 1. Configurar SDK
        SiegOAuthOptions options = new SiegOAuthOptions();
        options.setClientId("SEU_CLIENT_ID");
        options.setSecretKey("SUA_SECRET_KEY");
        options.setRedirectUri(URI.create("http://localhost:8080/oauth/callback"));

        HttpClient httpClient = HttpClient.newBuilder().build();
        InMemorySiegTokenStore tokenStore = new InMemorySiegTokenStore();

        SiegIntegrationClient siegClient = new SiegIntegrationClient(httpClient, options, tokenStore);

        // 2. Criar servidor local na porta 8080
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        // Simulação: Iniciar login
        // http://localhost:8080/sieg/connect
        server.createContext("/sieg/connect", exchange -> {
            String state = java.util.UUID.randomUUID().toString();
            String redirectUrl = siegClient.getAuthorizationUrl(state, "read");

            exchange.getResponseHeaders().add("Location", redirectUrl);
            exchange.sendResponseHeaders(302, -1);
        });

        // Simulação: Callback da SIEG
        // http://localhost:8080/oauth/callback?accessToken=XXX&state=YYY
        server.createContext("/oauth/callback", exchange -> {
            Map<String, String> params = queryToMap(exchange.getRequestURI().getQuery());
            String token = params.get("accessToken");
            String state = params.get("state");

            String accountKey = "empresa-demo"; // Exemplo prático

            String responseMessage;
            try {
                siegClient.completeAuthorization(accountKey, token, state);
                responseMessage = "Integracao SIEG concluida com sucesso para a conta 'empresa-demo'. Feche esta aba.";
            } catch (Exception e) {
                responseMessage = "Erro ao autorizar: " + e.getMessage();
                e.printStackTrace();
            }

            exchange.sendResponseHeaders(200, responseMessage.getBytes().length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(responseMessage.getBytes());
            }
        });

        server.setExecutor(null); // Cria um executor padrão
        server.start();
        System.out.println("Servidor iniciado! Acesse: http://localhost:8080/sieg/connect");
    }

    private static Map<String, String> queryToMap(String query) {
        Map<String, String> result = new HashMap<>();
        if (query == null)
            return result;
        for (String param : query.split("&")) {
            String[] entry = param.split("=");
            if (entry.length > 1) {
                result.put(entry[0], entry[1]);
            } else {
                result.put(entry[0], "");
            }
        }
        return result;
    }
}
