package com.stockflow.shared.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stockflow.ApiClient;
import com.stockflow.IntegrationTest;
import com.stockflow.users.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Uses the small client in src/test/resources/static. */
@IntegrationTest
@Transactional
class WebClientTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ApiClient api;

    @Test
    void servesTheHomePage() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/login", "/sales/12"})
    void clientRoutesOpenTheClient(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Client page")))
                .andExpect(header().string("Cache-Control", "no-cache"));
    }

    @Test
    void assetsAreCachedForGood() throws Exception {
        mockMvc.perform(get("/assets/app-1a2b.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("immutable")));
    }

    @Test
    void missingFilesAreNotReplacedByThePage() throws Exception {
        mockMvc.perform(get("/assets/old.js")).andExpect(status().isNotFound());
    }

    @Test
    void apiPathsNeverReturnThePage() throws Exception {
        mockMvc.perform(get("/api/unknown")).andExpect(status().isUnauthorized());
        api.getAs(api.insertUser("Ana", Role.ADMIN), "/api/unknown").andExpect(status().isNotFound());
        mockMvc.perform(post("/login")).andExpect(status().isUnauthorized());
    }
}
