package com.stockflow.auth;

import com.stockflow.users.User;
import com.stockflow.users.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
class AuthService {

    static final String ISSUER = "stockflow";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final SecuritySettings settings;
    private final String unknownUserHash;
    private final LoginAttempts attempts = new LoginAttempts(Clock.systemUTC());

    AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
            SecuritySettings settings) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.settings = settings;
        this.unknownUserHash = passwordEncoder.encode("unknown-user");
    }

    LoginResponse login(LoginRequest request, String clientAddress) {
        String attempt = request.email().strip().toLowerCase(Locale.ROOT) + " " + clientAddress;
        User user = users.findByEmail(request.email().strip()).orElse(null);
        // After the query, so that a database outage does not count as a failed attempt.
        attempts.begin(attempt);
        // Always verify a hash, so response time does not reveal which emails exist.
        String hash = user != null ? user.getPasswordHash() : unknownUserHash;
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
        if (user == null || !passwordMatches || !user.isActive()) {
            throw new BadCredentialsException("Incorrect email or password");
        }
        attempts.succeeded(attempt);

        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(settings.tokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginResponse(token, expiresAt, AuthenticatedUser.from(user));
    }
}
