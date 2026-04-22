# Sieg.Auth SDK (OAuth 2.0 SIEG) - Java

Biblioteca Java (Maven) construída para abstrair e encapsular totalmente o fluxo de autenticação OAuth 2.0 da **SIEG**. Projetada para sistemas emissores de notas fiscais, possui manipulação nativa de validação e *auto-refresh* dinâmico do *AccessToken*.

## 🚀 Requisitos
- **Java 11 ou superior** (Testado no Java 17 e 21). Utiliza o `java.net.http.HttpClient` nativo super performático, sem depender do OkHttp ou apache-httpclient.
- **Jackson Databind** (única dependência externa, utilizada para tratamento nativo do JSON).

## 📦 Instalação

Adicione a seguinte dependência no seu arquivo `pom.xml`:

```xml
<dependency>
    <groupId>com.sieg.auth</groupId>
    <artifactId>sieg-auth</artifactId>
    <version>1.0.0</version>
</dependency>
```

> **Nota:** Como o pacote foi recém criado, considere clonar este repositório, executar um `mvn clean install` e consumir do seu próprio repositório `.m2` local se ainda não foi hospedado no Maven Central.

## 🛠 Como Utilizar na sua Aplicação

### 1. Configurando o SDK na Inicialização

O primeiro passo, independentemente do Framework (Spring Boot, Quarkus ou nativo), é declarar o Client em seu injetor de dependências com suas credenciais.

```java
import com.sieg.auth.SiegIntegrationClient;
import com.sieg.auth.SiegOAuthOptions;
import com.sieg.auth.store.InMemorySiegTokenStore;

import java.net.URI;
import java.net.http.HttpClient;

// 1. Informar as suas opções de cliente da SIEG
SiegOAuthOptions options = new SiegOAuthOptions();
options.setClientId("SEU_CLIENT_ID");
options.setSecretKey("SUA_SECRET_KEY");
options.setRedirectUri(URI.create("http://seusistema.com/oauth/callback"));

// 2. Iniciar o storage e o Client HTTP de alta performance nativo
HttpClient httpClient = HttpClient.newBuilder().build();
SiegTokenStore tokenStore = new InMemorySiegTokenStore(); 
// IMPORTANTE: Em Produção, use um Store que grave no Banco de Dados em vez do InMemorySiegTokenStore!

// 3. O Client pronto para uso
SiegIntegrationClient siegClient = new SiegIntegrationClient(httpClient, options, tokenStore);
```

### 2. Iniciando a Conexão

No seu sistema, quando o usuário clicar no botão "Conectar com a SIEG":
Você deve gerar o endereço de Autorização nativo para redirecionar o usuário à SIEG.

```java
// String única de verificação temporária. Você pode salvar no seu banco atrelada à empresa do cliente.
String state = java.util.UUID.randomUUID().toString(); 

// A permissão padrão usualmente é "read"
String redirectUrl = siegClient.getAuthorizationUrl(state, "read");

// Redirecione o HTTP (Código 302) do navegador do usuário apontando para a variável 'redirectUrl'
```

### 3. Recebendo o Callback (A sua URL RedirectUri)

A SIEG validará o usuário e o retornará via **GET** HTTP para a sua aba de Callback entregando um Pedaço de Token Temporário:
`http://seusistema.com/oauth/callback?accessToken=XXX&state=YYY`

Você capta os dados da query e chama a função de efetivação:
```java
String temporaryToken = /* pegar accessToken na url */;
String state = /* pegar state na url */;

// Essa seria a "empresa" interna logada no seu banco correspondente ao state.
String accountKey = "empresa-123"; 

// Este comando consumirá a chave temporária, buscará o Token definitivo
// nos servidores da SIEG e o armazenará de forma automática no SiegTokenStore.
siegClient.completeAuthorization(accountKey, temporaryToken, state);

System.out.println("Integração concluída com sucesso!");
```

### 4. Consultando o Sistema (Chamadas Diárias)

Para qualquer dia que sua API de disparo de nota for rodar, basta solicitar o **AccessToken** válido daquele cliente!
```java
// O SDK se encarrega de validar se os dias expiraram e se é necessário ir no 
// endpoint 'refresh' da SIEG renová-lo em back-ground, antes de retornar
String tokenLimpoParaConsulta = siegClient.getValidAccessToken("empresa-123");
```

### 5. Encerrando Integração (Revogar)
```java
// A SIEG descarta o token nativo lá, e nós descartamos aqui internamente do SiegTokenStore.
siegClient.revoke("empresa-123");
```

### Executar como um Teste (Exemplo Embutido)
No próprio repositório está presente um servidor interativo utilizando as bibliotecas nativas do Java. Acesse o arquivo `src/main/java/com/sieg/auth/samples/Main.java`, insira suas chaves, clique no _Run_ da sua IDE, e acesse em sua máquina **`http://localhost:8080/sieg/connect`**.
