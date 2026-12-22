package com.stockflow.auth;

import com.stockflow.users.User;
import com.stockflow.users.UserRepository;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/**
 * Loads the user on every request instead of trusting claims in the token, so deactivating
 * someone or changing their role takes effect immediately.
 */
@Component
class UserJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository users;

    UserJwtConverter(UserRepository users) {
        this.users = users;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        User user = users.findById(Long.valueOf(jwt.getSubject()))
                .filter(User::isActive)
                .orElseThrow(() -> new InvalidBearerTokenException("The user is no longer active"));
        return UsernamePasswordAuthenticationToken.authenticated(AuthenticatedUser.from(user), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
    }
}
