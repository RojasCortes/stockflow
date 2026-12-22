package com.stockflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Errors follow the request's Accept-Language. */
@IntegrationTest
@Transactional
class MessagesTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @CsvSource({
            "en, Incorrect email or password",
            "es, Correo o contraseña incorrectos",
            "es-CO, Correo o contraseña incorrectos",
            "ja, Incorrect email or password",
    })
    void badCredentials(String language, String message) throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, language)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + language + "@stockflow.test\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(message));
    }

    @Test
    void missingToken() throws Exception {
        mockMvc.perform(get("/api/products").header(HttpHeaders.ACCEPT_LANGUAGE, "es"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Inicia sesión para continuar"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void fieldErrors() throws Exception {
        createCategory(" ")
                .andExpect(jsonPath("$.detail").value("Algunos campos no son válidos"))
                .andExpect(jsonPath("$.errors.name").value("no debe estar vacío"));
        createCategory("Tools");
        createCategory("tools")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.name").value("Esta categoría ya existe"));
    }

    @Test
    void everyMessageIsTranslated() throws IOException {
        assertThat(keys("messages_es.properties")).isEqualTo(keys("messages.properties"));
    }

    private ResultActions createCategory(String name) throws Exception {
        return mockMvc.perform(post("/api/categories")
                .header(HttpHeaders.ACCEPT_LANGUAGE, "es")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}"));
    }

    private static Set<Object> keys(String file) throws IOException {
        Properties properties = PropertiesLoaderUtils.loadProperties(new ClassPathResource(file));
        return properties.keySet();
    }
}
