package com.sieg.auth;

import java.net.URI;
import java.time.Duration;

public class SiegOAuthOptions {

    private String clientId = "";
    private String secretKey = "";
    private URI redirectUri;
    private URI baseAuthorizeUrl = URI.create("https://app.sieg.com/AuthorizeAccess.aspx");
    private URI baseApiUrl = URI.create("https://api.sieg.com/api/v1/oauth/");
    private String defaultAccessLevel = "read";
    private Duration autoRefreshThreshold = Duration.ofDays(1);
    private int permanentTokenExpirationDays = 30;

    // Getters e Setters

    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }

    public String getSecretKey() { return secretKey; }
    public void setSecretKey(String secretKey) { this.secretKey = secretKey; }

    public URI getRedirectUri() { return redirectUri; }
    public void setRedirectUri(URI redirectUri) { this.redirectUri = redirectUri; }

    public URI getBaseAuthorizeUrl() { return baseAuthorizeUrl; }
    public void setBaseAuthorizeUrl(URI baseAuthorizeUrl) { this.baseAuthorizeUrl = baseAuthorizeUrl; }

    public URI getBaseApiUrl() { return baseApiUrl; }
    public void setBaseApiUrl(URI baseApiUrl) { this.baseApiUrl = baseApiUrl; }

    public String getDefaultAccessLevel() { return defaultAccessLevel; }
    public void setDefaultAccessLevel(String defaultAccessLevel) { this.defaultAccessLevel = defaultAccessLevel; }

    public Duration getAutoRefreshThreshold() { return autoRefreshThreshold; }
    public void setAutoRefreshThreshold(Duration autoRefreshThreshold) { this.autoRefreshThreshold = autoRefreshThreshold; }

    public int getPermanentTokenExpirationDays() { return permanentTokenExpirationDays; }
    public void setPermanentTokenExpirationDays(int permanentTokenExpirationDays) { this.permanentTokenExpirationDays = permanentTokenExpirationDays; }
}
