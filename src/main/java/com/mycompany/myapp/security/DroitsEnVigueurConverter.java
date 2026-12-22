package com.mycompany.myapp.security;

import com.mycompany.myapp.domain.Authority;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.UserRepository;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Lit les droits d'un appel sur le compte, et non dans le jeton.
 *
 * <p>Le jeton recopie les droits au moment de la connexion et vit un jour, trente avec « se
 * souvenir de moi ». S'y fier laisserait un droit retire, ou un compte ferme, agir jusque-la. Le
 * jeton ne dit donc plus que <em>qui</em> appelle ; ce que ce compte peut faire se lit a chaque
 * appel, dans le cache des comptes que tout changement de droits purge.
 */
public class DroitsEnVigueurConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;

    public DroitsEnVigueurConverter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jeton) {
        User compte =
            userRepository
                .findOneWithAuthoritiesByLogin(jeton.getSubject())
                .filter(User::isActivated)
                // Refus d'authentification et non d'acces : l'ecran renvoie alors a la connexion.
                .orElseThrow(() -> new InvalidBearerTokenException("Ce compte est ferme ou n'existe plus"));
        List<SimpleGrantedAuthority> droits = compte
            .getAuthorities()
            .stream()
            .map(Authority::getName)
            .map(SimpleGrantedAuthority::new)
            .toList();
        return new JwtAuthenticationToken(jeton, droits, jeton.getSubject());
    }
}
