package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class CacheComptesTest {

    private final ConcurrentMapCacheManager cacheManager = new ConcurrentMapCacheManager(
        UserRepository.USERS_BY_LOGIN_CACHE,
        UserRepository.USERS_BY_EMAIL_CACHE
    );

    private final Cache parLogin = cacheManager.getCache(UserRepository.USERS_BY_LOGIN_CACHE);

    private final User compte = new User();

    @BeforeEach
    void setUp() {
        compte.setLogin("awa");
        parLogin.put("awa", "anciens droits");
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldEvictAtOnceOutsideATransaction() {
        CacheComptes.purger(cacheManager, compte);

        assertThat(parLogin.get("awa")).isNull();
    }

    @Test
    void shouldEvictAgainWhatWasReadBackBeforeTheTransactionEnded() {
        TransactionSynchronizationManager.initSynchronization();
        CacheComptes.purger(cacheManager, compte);
        // Un appel concurrent relit le compte avant la validation, et le remet en cache.
        parLogin.put("awa", "anciens droits");

        TransactionSynchronizationManager.getSynchronizations().forEach(synchronisation ->
            synchronisation.afterCompletion(TransactionSynchronization.STATUS_COMMITTED)
        );

        assertThat(parLogin.get("awa")).isNull();
    }
}
