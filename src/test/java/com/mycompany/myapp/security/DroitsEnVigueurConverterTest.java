package com.mycompany.myapp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Authority;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

class DroitsEnVigueurConverterTest {

    private final UserRepository userRepository = mock(UserRepository.class);

    private final DroitsEnVigueurConverter converter = new DroitsEnVigueurConverter(userRepository);

    /** Un jeton emis quand le compte etait administrateur. */
    private final Jwt jeton = Jwt.withTokenValue("jeton")
        .header("alg", "HS512")
        .subject("awa")
        .claim(SecurityUtils.AUTHORITIES_CLAIM, List.of(AuthoritiesConstants.ADMIN))
        .build();

    @Test
    void shouldUseTheRightsOfTheAccountAndNotThoseOfTheToken() {
        when(userRepository.findOneWithAuthoritiesByLogin("awa")).thenReturn(Optional.of(compte(true)));

        var authentification = converter.convert(jeton);

        assertThat(authentification.getName()).isEqualTo("awa");
        assertThat(authentification.getAuthorities())
            .extracting(GrantedAuthority::getAuthority)
            .containsExactly(ActionsConstants.DEMANDE_CONSULTER);
    }

    @Test
    void shouldRejectTheTokenOfAClosedAccount() {
        when(userRepository.findOneWithAuthoritiesByLogin("awa")).thenReturn(Optional.of(compte(false)));

        assertThatThrownBy(() -> converter.convert(jeton)).isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void shouldRejectTheTokenOfADeletedAccount() {
        when(userRepository.findOneWithAuthoritiesByLogin("awa")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> converter.convert(jeton)).isInstanceOf(InvalidBearerTokenException.class);
    }

    private static User compte(boolean ouvert) {
        Authority droit = new Authority();
        droit.setName(ActionsConstants.DEMANDE_CONSULTER);
        User user = new User();
        user.setLogin("awa");
        user.setActivated(ouvert);
        user.setAuthorities(Set.of(droit));
        return user;
    }
}
