package com.stockflow.customers;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stockflow.ApiClient;
import com.stockflow.IntegrationTest;
import com.stockflow.auth.AuthenticatedUser;
import com.stockflow.users.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class CustomerApiTest {

    @Autowired
    private ApiClient api;

    private AuthenticatedUser employee;

    @BeforeEach
    void insertUser() {
        employee = api.insertUser("Eva", Role.EMPLOYEE);
    }

    @Test
    void createsAndEdits() throws Exception {
        long id = ApiClient.idOf(create(" Luis ", "luis@example.com", " 123 ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Luis"))
                .andExpect(jsonPath("$.document").value("123")));

        api.putAs(employee, "/api/customers/" + id, customer("Luis Diaz", "", "123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").isEmpty());
        api.getAs(employee, "/api/customers/" + id).andExpect(jsonPath("$.name").value("Luis Diaz"));
    }

    @Test
    void documentIsUniqueButOptional() throws Exception {
        create("Luis", "", "123");
        create("Eva", "", "").andExpect(status().isCreated());
        create("Ana", "", "").andExpect(status().isCreated());
        create("Other", "", "123")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.document").exists());
    }

    @Test
    void validatesFields() throws Exception {
        create(" ", "not-an-email", "x".repeat(41))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(3));
    }

    @Test
    void searchesEveryField() throws Exception {
        create("Luis", "l@example.com", "AB-1");
        create("ana", "", "");
        create("Under_score", "", "");

        search("").andExpect(jsonPath("$.items[*].name", contains("ana", "Luis", "Under_score")));
        search("LUI").andExpect(jsonPath("$.items[*].name", contains("Luis")));
        search("ab-").andExpect(jsonPath("$.items[*].name", contains("Luis")));
        search("l@ex").andExpect(jsonPath("$.items[*].name", contains("Luis")));
        search("_").andExpect(jsonPath("$.items[*].name", contains("Under_score")));
    }

    @Test
    void unknownCustomerIsNotFound() throws Exception {
        api.getAs(employee, "/api/customers/999999").andExpect(status().isNotFound());
        api.putAs(employee, "/api/customers/999999", customer("X", "", "")).andExpect(status().isNotFound());
    }

    private ResultActions search(String text) throws Exception {
        return api.getAs(employee, "/api/customers?search=" + text);
    }

    private ResultActions create(String name, String email, String document) throws Exception {
        return api.postAs(employee, "/api/customers", customer(name, email, document));
    }

    private static String customer(String name, String email, String document) {
        return "{\"name\": \"%s\", \"email\": \"%s\", \"document\": \"%s\"}".formatted(name, email, document);
    }
}
