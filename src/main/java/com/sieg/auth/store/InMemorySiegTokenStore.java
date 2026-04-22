package com.sieg.auth.store;

import com.sieg.auth.SiegToken;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementação em memória para testes e demonstração.
 */
public class InMemorySiegTokenStore implements SiegTokenStore {

    private final Map<String, SiegToken> store = new ConcurrentHashMap<>();

    @Override
    public void saveToken(String accountKey, SiegToken token) {
        if (accountKey == null || accountKey.isBlank()) {
            throw new IllegalArgumentException("AccountKey inválida.");
        }
        store.put(accountKey, token);
    }

    @Override
    public SiegToken getToken(String accountKey) {
        return store.get(accountKey);
    }

    @Override
    public void deleteToken(String accountKey) {
        store.remove(accountKey);
    }
}
