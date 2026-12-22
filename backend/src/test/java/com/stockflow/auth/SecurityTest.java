package com.stockflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.stockflow.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class SecurityTest {

    private static final String EMPLOYEE_EMAIL = "eva@stockflow.test";
    private static final String EMPLOYEE_PASSWORD = "employee-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private EntityManager entityManager;

    @Test
    void loginReturnsTokenThatIdentifiesTheUser() throws Exception {
        String token = adminToken();

        getWithToken("/api/auth/me", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(IntegrationTest.ADMIN_EMAIL))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void loginIgnoresEmailCase() throws Exception {
        login(IntegrationTest.ADMIN_EMAIL.toUpperCase(), IntegrationTest.ADMIN_PASSWORD)
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource({
            IntegrationTest.ADMIN_EMAIL + ", wrong-password",
            "nobody@stockflow.test, " + IntegrationTest.ADMIN_PASSWORD,
    })
    void wrongPasswordAndUnknownEmailLookTheSame(String email, String password) throws Exception {
        login(email, password)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Incorrect email or password"));
    }

    @Test
    void blocksRepeatedFailures() throws Exception {
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            login("guess@stockflow.test", "wrong-password").andExpect(status().isUnauthorized());
        }
        login(" GUESS@stockflow.test", "wrong-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void loginValidatesFields() throws Exception {
        login("", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/me", "/api/users", "/api/anything"})
    void requestsWithoutTokenAreRejected(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void malformedTokenIsRejected() throws Exception {
        getWithToken("/api/auth/me", "not-a-token").andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        JwtEncoder attacker = new NimbusJwtEncoder(new ImmutableSecret<>(new byte[32]));
        String token = issueToken(attacker, AuthService.ISSUER, Instant.now().plusSeconds(600));
        getWithToken("/api/auth/me", token).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() throws Exception {
        String token = issueToken(jwtEncoder, "someone-else", Instant.now().plusSeconds(600));
        getWithToken("/api/auth/me", token).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        // Control: the same token is accepted while it is current.
        getWithToken("/api/auth/me", issueToken(jwtEncoder, AuthService.ISSUER, Instant.now().plusSeconds(600)))
                .andExpect(status().isOk());

        getWithToken("/api/auth/me", issueToken(jwtEncoder, AuthService.ISSUER, Instant.now().minusSeconds(600)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void employeeCannotManageUsers() throws Exception {
        createEmployee().andExpect(status().isCreated());
        String token = tokenFrom(login(EMPLOYEE_EMAIL, EMPLOYEE_PASSWORD));

        getWithToken("/api/auth/me", token).andExpect(status().isOk());
        getWithToken("/api/users", token)
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        createUser(token, "other@stockflow.test", "another-password", "ADMIN")
                .andExpect(status().isForbidden());
    }

    @Test
    void deactivatedUserLosesAccessImmediately() throws Exception {
        createEmployee();
        String token = tokenFrom(login(EMPLOYEE_EMAIL, EMPLOYEE_PASSWORD));
        updateEmployee("active = false");

        getWithToken("/api/auth/me", token).andExpect(status().isUnauthorized());
        login(EMPLOYEE_EMAIL, EMPLOYEE_PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void roleChangeAppliesToExistingTokens() throws Exception {
        createEmployee();
        String token = tokenFrom(login(EMPLOYEE_EMAIL, EMPLOYEE_PASSWORD));
        updateEmployee("role = 'ADMIN'");

        getWithToken("/api/users", token).andExpect(status().isOk());
    }

    @Test
    void passwordsAreHashedAndNeverReturned() throws Exception {
        createEmployee()
                .andExpect(status().isCreated())
                .andExpect(content().string(not(containsString("assword"))));
        entityManager.flush();

        String hash = jdbc.queryForObject(
                "select password_hash from users where email = ?", String.class, EMPLOYEE_EMAIL);
        assertThat(hash).startsWith("$2").doesNotContain(EMPLOYEE_PASSWORD);
    }

    @Test
    void duplicateEmailIsAConflict() throws Exception {
        createUser(adminToken(), IntegrationTest.ADMIN_EMAIL.toUpperCase(), "another-password", "EMPLOYEE")
                .andExpect(status().isConflict());
    }

    @Test
    void shortPasswordIsRejected() throws Exception {
        createUser(adminToken(), "new@stockflow.test", "short", "EMPLOYEE")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void refusesMissingOrWeakSigningKey() {
        for (String secret : new String[] {"", "c2hvcnQ=", "${JWT_SECRET}"}) {
            SecuritySettings settings = new SecuritySettings(secret, Duration.ofHours(1));
            assertThatThrownBy(settings::signingKey)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("JWT_SECRET");
        }
    }

    private String adminToken() throws Exception {
        return tokenFrom(login(IntegrationTest.ADMIN_EMAIL, IntegrationTest.ADMIN_PASSWORD));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    private static String tokenFrom(ResultActions login) throws Exception {
        String body = login.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private ResultActions createEmployee() throws Exception {
        return createUser(adminToken(), EMPLOYEE_EMAIL, EMPLOYEE_PASSWORD, "EMPLOYEE");
    }

    private ResultActions createUser(String token, String email, String password, String role) throws Exception {
        return mockMvc.perform(post("/api/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Eva", "email": "%s", "password": "%s", "role": "%s"}
                        """.formatted(email, password, role)));
    }

    /** Changes the row directly, then clears the JPA cache so the next request reads it. */
    private void updateEmployee(String assignment) {
        entityManager.flush();
        assertThat(jdbc.update("update users set " + assignment + " where email = ?", EMPLOYEE_EMAIL)).isEqualTo(1);
        entityManager.clear();
    }

    private ResultActions getWithToken(String path, String token) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private String issueToken(JwtEncoder encoder, String issuer, Instant expiresAt) {
        Long adminId = jdbc.queryForObject(
                "select id from users where email = ?", Long.class, IntegrationTest.ADMIN_EMAIL);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(adminId.toString())
                .issuedAt(expiresAt.minusSeconds(3600))
                .expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
