package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Authority;
import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.Profil;
import com.mycompany.myapp.domain.Tache;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.BoiteReceptionRepository;
import com.mycompany.myapp.repository.ProfilRepository;
import com.mycompany.myapp.repository.TacheRepository;
import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.service.impl.BoiteReceptionServiceImpl;
import com.mycompany.myapp.service.mapper.BoiteReceptionMapper;
import com.mycompany.myapp.service.mapper.TacheMapper;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Une boite de reception ne montre que les taches dont le compte peut ouvrir le dossier. */
class BoiteReceptionServiceImplTest {

    private static final long NIAMEY = 1L;

    private final ProfilRepository profils = mock(ProfilRepository.class);
    private final UserRepository comptes = mock(UserRepository.class);
    private final TacheRepository taches = mock(TacheRepository.class);
    private final PerimetreAgent perimetre = mock(PerimetreAgent.class);
    private final BoiteReceptionServiceImpl service = new BoiteReceptionServiceImpl(
        mock(BoiteReceptionRepository.class),
        mock(BoiteReceptionMapper.class),
        profils,
        comptes,
        taches,
        mock(TacheMapper.class),
        new RoutageBoiteReception(),
        perimetre
    );

    @BeforeEach
    void connecterLInfirmerieDeNiamey() {
        Authority droit = new Authority();
        droit.setName(AuthoritiesConstants.VALIDATEUR_INFIRMERIE);
        Profil profil = new Profil();
        profil.setId(4L);
        profil.setAuthorities(Set.of(droit));
        User compte = new User();
        compte.setId(9L);
        compte.setProfil(profil);
        when(comptes.findOneWithAuthoritiesByLogin("awa")).thenReturn(Optional.of(compte));
        when(profils.findOneWithAuthoritiesById(4L)).thenReturn(Optional.of(profil));
        when(perimetre.regionDuCompteCourant()).thenReturn(Optional.of(NIAMEY));
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("awa", "n/a"));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void laListeEstBorneeALaRegionDuCompte() {
        when(taches.trouverOuvertesPourDroits(anyCollection(), anyCollection(), eq(NIAMEY), any())).thenReturn(Page.empty());
        when(taches.trouverPourDroits(anyCollection(), eq(NIAMEY), any())).thenReturn(Page.empty());

        assertThat(service.mesTaches(Pageable.unpaged(), true)).isEmpty();
        assertThat(service.mesTaches(Pageable.unpaged(), false)).isEmpty();

        verify(taches).trouverOuvertesPourDroits(anyCollection(), anyCollection(), eq(NIAMEY), any());
        verify(taches).trouverPourDroits(anyCollection(), eq(NIAMEY), any());
    }

    @Test
    void uneTacheDUneAutreRegionNeSePrendPasEnCharge() {
        DemandePriseEnCharge dossier = new DemandePriseEnCharge();
        dossier.setId(45951L);
        Tache tache = new Tache();
        tache.setDroitRequis(AuthoritiesConstants.VALIDATEUR_INFIRMERIE);
        tache.setDemande(dossier);
        when(taches.findById(7L)).thenReturn(Optional.of(tache));
        doThrow(new AccessDeniedException("autre region")).when(perimetre).exigerDemandeDansLePerimetre(45951L);

        assertThatThrownBy(() -> service.prendreEnCharge(7L)).isInstanceOf(AccessDeniedException.class);
        verify(taches, never()).save(any());
    }
}
