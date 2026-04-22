package com.sieg.auth.store;

import com.sieg.auth.SiegToken;

/**
 * Interface para armazenamento de tokens SIEG por conta (ex: empresaId).
 * Deve ser implementada utilizando um banco de dados, Redis ou similar.
 */
public interface SiegTokenStore {

    /**
     * Salva o token para a conta especificada.
     */
    void saveToken(String accountKey, SiegToken token);

    /**
     * Recupera o token salvo para a conta especificada.
     * Retorna null se não houver token.
     */
    SiegToken getToken(String accountKey);

    /**
     * Exclui o token da conta especificada.
     */
    void deleteToken(String accountKey);
}
