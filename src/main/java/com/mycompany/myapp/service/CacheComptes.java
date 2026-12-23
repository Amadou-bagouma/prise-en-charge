package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.UserRepository;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Retire un compte des caches, pour que ses droits soient relus.
 *
 * <p>Le retrait est fait tout de suite, puis refait une fois la transaction terminee. Une seule
 * purge ne suffit pas : un appel recu entre elle et la validation relirait l'ancien compte en
 * base et le remettrait en cache, et un droit retire resterait en vigueur.
 */
public final class CacheComptes {

    private CacheComptes() {}

    public static void purger(CacheManager cacheManager, User compte) {
        String login = compte.getLogin();
        String courriel = compte.getEmail();
        toutDeSuiteEtApresLaTransaction(() -> retirer(cacheManager, login, courriel));
    }

    static void toutDeSuiteEtApresLaTransaction(Runnable retrait) {
        retrait.run();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int statut) {
                        retrait.run();
                    }
                }
            );
        }
    }

    private static void retirer(CacheManager cacheManager, String login, String courriel) {
        retirer(cacheManager.getCache(UserRepository.USERS_BY_LOGIN_CACHE), login);
        retirer(cacheManager.getCache(UserRepository.USERS_BY_EMAIL_CACHE), courriel);
    }

    static void retirer(Cache cache, String cle) {
        if (cache != null && cle != null) {
            cache.evictIfPresent(cle);
        }
    }
}
