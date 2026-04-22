package com.sieg.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sieg.auth.exceptions.SiegAuthException;
import com.sieg.auth.exceptions.SiegHttpException;
import com.sieg.auth.store.SiegTokenStore;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Cliente de alto nível para encapsular o fluxo OAuth 2.0 com a SIEG.
 */
public class SiegIntegrationClient {

    private static final Logger LOGGER = Logger.getLogger(SiegIntegrationClient.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final HttpClient httpClient;
    private final SiegOAuthOptions options;
    private final SiegTokenStore tokenStore;

    public SiegIntegrationClient(HttpClient httpClient, SiegOAuthOptions options, SiegTokenStore tokenStore) {
        if (httpClient == null) throw new IllegalArgumentException("httpClient é obrigatório.");
        if (options == null) throw new IllegalArgumentException("options é obrigatório.");
        if (tokenStore == null) throw new IllegalArgumentException("tokenStore é obrigatório.");

        if (options.getClientId() == null || options.getClientId().isBlank()) {
            throw new IllegalArgumentException("ClientId deve ser configurado em SiegOAuthOptions.");
        }
        if (options.getSecretKey() == null || options.getSecretKey().isBlank()) {
            throw new IllegalArgumentException("SecretKey deve ser configurada em SiegOAuthOptions.");
        }
        if (options.getRedirectUri() == null) {
            throw new IllegalArgumentException("RedirectUri deve ser configurada em SiegOAuthOptions.");
        }

        this.httpClient = httpClient;
        this.options = options;
        this.tokenStore = tokenStore;
    }

    /**
     * Gera a URL inicial para onde o usuário deve ser redirecionado para consentir o acesso nativo da SIEG.
     */
    public String getAuthorizationUrl(String state, String accessLevel) {
        if (state == null || state.isBlank()) {
            throw new IllegalArgumentException("state não pode ser vazio.");
        }

        String level = (accessLevel != null && !accessLevel.isBlank()) ? accessLevel : options.getDefaultAccessLevel();
        level = (level != null) ? level : "read";

        LOGGER.log(Level.FINE, "Montando URL de autorização SIEG com state={0} e accessLevel={1}.", new Object[]{state, level});

        String baseUrl = options.getBaseAuthorizeUrl().toString();
        StringBuilder urlBuilder = new StringBuilder(baseUrl);
        urlBuilder.append("?");
        appendQueryParam(urlBuilder, "clientId", options.getClientId());
        urlBuilder.append("&");
        appendQueryParam(urlBuilder, "state", state);
        urlBuilder.append("&");
        appendQueryParam(urlBuilder, "accessLevel", level);

        return urlBuilder.toString();
    }

    /**
     * Conclui a autorização consumindo o código temporário e gerando o token definitivo.
     */
    public void completeAuthorization(String accountKey, String temporaryAccessToken, String state) {
        if (accountKey == null || accountKey.isBlank()) throw new IllegalArgumentException("accountKey não pode ser vazio.");
        if (temporaryAccessToken == null || temporaryAccessToken.isBlank()) throw new IllegalArgumentException("temporaryAccessToken não pode ser vazio.");
        if (state == null || state.isBlank()) throw new IllegalArgumentException("state não pode ser vazio.");

        LOGGER.info("Concluindo autorização SIEG para conta: " + accountKey);

        URI endpoint = options.getBaseApiUrl().resolve("generate-token");

        GenerateTokenRequest payload = new GenerateTokenRequest(temporaryAccessToken, state, options.getRedirectUri().toString());

        ApiResponse<GenerateTokenData> apiResponse = postJson(endpoint, payload, GenerateTokenResponse.class);

        if (!apiResponse.isSuccess() || apiResponse.getData() == null || apiResponse.getData().getAccessToken().isBlank()) {
            throw new SiegAuthException("Falha ao gerar token definitivo na SIEG. StatusCode=" + apiResponse.getStatusCode() + ", Error=" + apiResponse.getErrorMessage());
        }

        SiegToken token = new SiegToken(
                apiResponse.getData().getAccessToken(),
                Instant.now().plus(java.time.Duration.ofDays(options.getPermanentTokenExpirationDays()))
        );

        tokenStore.saveToken(accountKey, token);
        LOGGER.info("Autorização SIEG concluída e token salvo para conta: " + accountKey);
    }

    /**
     * Recupera o token válido, realizando auto-refresh transparente se estiver próximo da expiração.
     */
    public String getValidAccessToken(String accountKey) {
        if (accountKey == null || accountKey.isBlank()) throw new IllegalArgumentException("accountKey não pode ser vazio.");

        SiegToken token = tokenStore.getToken(accountKey);

        if (token == null) {
            throw new SiegAuthException("Nenhum token SIEG encontrado para a conta '" + accountKey + "'. Certifique-se de concluir o fluxo de autorização primeiro.");
        }

        if (token.isExpired(options.getAutoRefreshThreshold())) {
            synchronized (this) {
                // Double-check lock para evitar que múltiplas threads deem refresh no mesmo token simultaneamente
                token = tokenStore.getToken(accountKey);
                if (token.isExpired(options.getAutoRefreshThreshold())) {
                    LOGGER.info("Token SIEG para conta '" + accountKey + "' próximo de expirar. Iniciando auto-refresh.");
                    refreshTokenInternal(token.getAccessToken());

                    SiegToken renewed = new SiegToken(
                            token.getAccessToken(),
                            Instant.now().plus(java.time.Duration.ofDays(options.getPermanentTokenExpirationDays()))
                    );
                    tokenStore.saveToken(accountKey, renewed);
                    token = renewed;
                    LOGGER.info("Auto-refresh concluído para conta '" + accountKey + "'.");
                }
            }
        }

        return token.getAccessToken();
    }

    /**
     * Revoga ativamente um token na SIEG e o exclui do Storage interno.
     */
    public void revoke(String accountKey) {
        if (accountKey == null || accountKey.isBlank()) throw new IllegalArgumentException("accountKey não pode ser vazio.");

        SiegToken token = tokenStore.getToken(accountKey);
        if (token == null) {
            LOGGER.warning("Nenhum token SIEG encontrado para a conta '" + accountKey + "' ao tentar revogar.");
            return;
        }

        LOGGER.info("Revogando token SIEG para conta: " + accountKey);

        URI endpoint = options.getBaseApiUrl().resolve("revoke");
        TokenRequest payload = new TokenRequest(token.getAccessToken());

        ApiResponse<?> apiResponse = postJson(endpoint, payload, RevokeResponse.class);

        if (!apiResponse.isSuccess()) {
            throw new SiegAuthException("Falha ao revogar token na SIEG para conta '" + accountKey + "'. StatusCode=" + apiResponse.getStatusCode() + ", Error=" + apiResponse.getErrorMessage());
        }

        tokenStore.deleteToken(accountKey);
        LOGGER.info("Token SIEG revogado com sucesso e removido do armazenamento.");
    }

    private void refreshTokenInternal(String accessToken) {
        URI endpoint = options.getBaseApiUrl().resolve("refresh");
        TokenRequest payload = new TokenRequest(accessToken);

        ApiResponse<?> apiResponse = postJson(endpoint, payload, RevokeResponse.class); // Usa o mesmo layout de resposta nula do revoke

        if (!apiResponse.isSuccess()) {
            throw new SiegAuthException("Falha ao atualizar token na SIEG. StatusCode=" + apiResponse.getStatusCode() + ", Error=" + apiResponse.getErrorMessage());
        }
    }

    private <T extends ApiResponse<?>> T postJson(URI uri, Object payload, Class<T> responseType) {
        try {
            String jsonPayload = MAPPER.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(uri)
                    .header("Content-Type", "application/json")
                    .header("X-Client-Id", options.getClientId())
                    .header("X-Secret-Key", options.getSecretKey())
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOGGER.severe(() -> "Chamada HTTP falhou: " + uri + " com código " + response.statusCode());
                throw new SiegHttpException(response.statusCode(), response.body(), "Chamada HTTP para '" + uri + "' retornou " + response.statusCode());
            }

            return MAPPER.readValue(response.body(), responseType);

        } catch (SiegAuthException e) {
            throw e;
        } catch (Exception e) {
            throw new SiegAuthException("Erro interno ao comunicar com a API da SIEG: " + uri, e);
        }
    }

    private void appendQueryParam(StringBuilder builder, String name, String value) {
        builder.append(URLEncoder.encode(name, StandardCharsets.UTF_8))
               .append("=")
               .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
    }

    // --- DTOs ---

    public static class GenerateTokenRequest {
        @JsonProperty("AccessToken")
        private String accessToken;
        @JsonProperty("State")
        private String state;
        @JsonProperty("RedirectUri")
        private String redirectUri;

        public GenerateTokenRequest(String accessToken, String state, String redirectUri) {
            this.accessToken = accessToken;
            this.state = state;
            this.redirectUri = redirectUri;
        }
    }

    public static class TokenRequest {
        @JsonProperty("Token")
        private String token;

        public TokenRequest(String token) {
            this.token = token;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ApiResponse<T> {
        @JsonProperty("IsSuccess")
        private boolean isSuccess;
        @JsonProperty("ErrorMessage")
        private String errorMessage;
        @JsonProperty("StatusCode")
        private int statusCode;
        @JsonProperty("Data")
        private T data;
        @JsonProperty("IsFailure")
        private boolean isFailure;

        public boolean isSuccess() { return isSuccess; }
        public String getErrorMessage() { return errorMessage; }
        public int getStatusCode() { return statusCode; }
        public T getData() { return data; }
        public boolean isFailure() { return isFailure; }
    }

    public static class GenerateTokenResponse extends ApiResponse<GenerateTokenData> {}
    public static class RevokeResponse extends ApiResponse<String> {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GenerateTokenData {
        @JsonProperty("AccessLevel")
        private int accessLevel;
        @JsonProperty("AccessToken")
        private String accessToken;
        @JsonProperty("TokenType")
        private String tokenType;

        public int getAccessLevel() { return accessLevel; }
        public String getAccessToken() { return accessToken; }
        public String getTokenType() { return tokenType; }
    }
}
