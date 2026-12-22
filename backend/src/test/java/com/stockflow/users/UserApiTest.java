package com.stockflow.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stockflow.ApiClient;
import com.stockflow.IntegrationTest;
import com.stockflow.auth.AuthenticatedUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class UserApiTest {

    @Autowired
    private ApiClient api;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private AuthenticatedUser admin;
    private AuthenticatedUser employee;

    @BeforeEach
    void insertUsers() {
        admin = api.insertUser("Ana", Role.ADMIN);
        employee = api.insertUser("Eva", Role.EMPLOYEE);
    }

    @Test
    void updatesNameRoleAndAccess() throws Exception {
        update(admin, employee, "ADMIN", false, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New name"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.active").value(false));
        assertThat(passwordHash()).isEqualTo("x");
    }

    @Test
    void changesPassword() throws Exception {
        update(admin, employee, "EMPLOYEE", true, "\"another-password\"").andExpect(status().isOk());
        assertThat(passwordEncoder.matches("another-password", passwordHash())).isTrue();

        update(admin, employee, "EMPLOYEE", true, "\"short\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @ParameterizedTest
    @CsvSource({"EMPLOYEE, true, role", "ADMIN, false, active"})
    void administratorsCannotLockThemselvesOut(String role, boolean active, String field) throws Exception {
        update(admin, admin, role, active, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors." + field).exists());
        update(admin, admin, "ADMIN", true, null).andExpect(status().isOk());
    }

    @Test
    void employeesCannotUpdateUsers() throws Exception {
        update(employee, employee, "ADMIN", true, null).andExpect(status().isForbidden());
    }

    private ResultActions update(AuthenticatedUser by, AuthenticatedUser user, String role, boolean active,
            String password) throws Exception {
        return api.putAs(by, "/api/users/" + user.id(), """
                {"name": " New name ", "role": "%s", "active": %s, "password": %s}
                """.formatted(role, active, password));
    }

    private String passwordHash() {
        entityManager.flush();
        return jdbc.queryForObject("select password_hash from users where id = ?", String.class, employee.id());
    }
}
