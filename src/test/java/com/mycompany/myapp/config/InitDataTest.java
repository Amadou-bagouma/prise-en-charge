package com.mycompany.myapp.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.repository.AuthorityRepository;
import com.mycompany.myapp.repository.ParametreRepository;
import com.mycompany.myapp.repository.ProfilRepository;
import com.mycompany.myapp.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

class InitDataTest {

    @Test
    void initializationFailureIsRolledBackAndDoesNotEscapeTheStartupListener() {
        ParametreRepository parametreRepository = mock(ParametreRepository.class);
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(new SimpleTransactionStatus());
        doThrow(new IllegalStateException("Database read failed")).when(parametreRepository).findInitialisationByCode(anyString());

        InitData initData = new InitData(
            mock(AuthorityRepository.class),
            mock(ProfilRepository.class),
            mock(UserRepository.class),
            mock(CacheManager.class),
            parametreRepository,
            transactionManager
        );

        assertThatCode(initData::initialiser).doesNotThrowAnyException();

        verify(transactionManager).rollback(any(TransactionStatus.class));
    }
}
