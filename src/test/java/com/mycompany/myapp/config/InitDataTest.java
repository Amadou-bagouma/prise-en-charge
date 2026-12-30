package com.mycompany.myapp.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Authority;
import com.mycompany.myapp.domain.Profil;
import com.mycompany.myapp.repository.AuthorityRepository;
import com.mycompany.myapp.repository.ParametreRepository;
import com.mycompany.myapp.repository.ProfilRepository;
import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.security.ActionsConstants;
import java.util.List;
import java.util.Optional;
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

    @Test
    void leSecretaireMedicalDejaComposeEstCompleteEtNonDouble() {
        Profil existant = new Profil();
        existant.setNom("Secrétaire médical");
        AuthorityRepository authorityRepository = mock(AuthorityRepository.class);
        when(authorityRepository.findById(anyString())).thenAnswer(appel -> {
            Authority droit = new Authority();
            droit.setName(appel.getArgument(0));
            return Optional.of(droit);
        });
        ProfilRepository profilRepository = mock(ProfilRepository.class);
        when(profilRepository.findAll()).thenReturn(List.of(existant));
        when(profilRepository.findOneWithAuthoritiesByNom("Secrétaire médical")).thenReturn(Optional.of(existant));
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(new SimpleTransactionStatus());

        new InitData(
            authorityRepository,
            profilRepository,
            mock(UserRepository.class),
            mock(CacheManager.class),
            mock(ParametreRepository.class),
            transactionManager
        ).initialiser();

        assertThat(existant.getAuthorities()).extracting(Authority::getName).contains(ActionsConstants.DEMANDE_TOUS_AGENTS);
        verify(profilRepository, never()).save(argThat(profil -> "Secretaire Medical".equals(profil.getNom())));
    }

    @Test
    void leGestionnaireDejaEnPlaceRecoitLeDroitSurTousLesAgents() {
        Profil existant = new Profil();
        existant.setNom("Gestionnaire");
        AuthorityRepository authorityRepository = mock(AuthorityRepository.class);
        when(authorityRepository.findById(anyString())).thenAnswer(appel -> {
            Authority droit = new Authority();
            droit.setName(appel.getArgument(0));
            return Optional.of(droit);
        });
        ProfilRepository profilRepository = mock(ProfilRepository.class);
        when(profilRepository.findOneWithAuthoritiesByNom("Gestionnaire")).thenReturn(Optional.of(existant));
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(new SimpleTransactionStatus());

        new InitData(
            authorityRepository,
            profilRepository,
            mock(UserRepository.class),
            mock(CacheManager.class),
            mock(ParametreRepository.class),
            transactionManager
        ).initialiser();

        assertThat(existant.getAuthorities()).extracting(Authority::getName).contains(ActionsConstants.DEMANDE_TOUS_AGENTS);
    }
}
