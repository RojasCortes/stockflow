package com.stockflow.products;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.stockflow.IntegrationTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
@WithMockUser(roles = "ADMIN")
class ProductApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    private long tools;
    private long paint;

    @BeforeEach
    void insertCategories() {
        tools = insertCategory("Tools");
        paint = insertCategory("Paint");
    }

    @Test
    void createsProductWithNormalizedSkuAndNoStock() throws Exception {
        create(tools, " dr-1 ", " Drill ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("DR-1"))
                .andExpect(jsonPath("$.name").value("Drill"))
                .andExpect(jsonPath("$.category.name").value("Tools"))
                .andExpect(jsonPath("$.price").value(19.99))
                .andExpect(jsonPath("$.stock").value(0))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void rejectsDuplicateSkuIgnoringCase() throws Exception {
        create(tools, "DR-1", "Drill");
        create(tools, "dr-1", "Other")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.sku").exists());
    }

    @Test
    void updateKeepsOwnSkuButCannotTakeAnother() throws Exception {
        create(tools, "DR-1", "Drill");
        long id = idOf(create(tools, "HM-1", "Hammer"));

        send(put("/api/products/" + id), product(paint, "HM-1", "Big hammer", "25.00", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Big hammer"))
                .andExpect(jsonPath("$.category.name").value("Paint"));
        send(put("/api/products/" + id), product(tools, "DR-1", "Hammer", "25.00", "2"))
                .andExpect(status().isConflict());
    }

    @Test
    void editingDetailsDoesNotOverwriteStockChangedMeanwhile() throws Exception {
        long id = idOf(create(tools, "DR-1", "Drill"));
        // The persistence context still holds stock = 0, as in a concurrent request.
        jdbc.update("update products set stock = 7 where id = ?", id);

        send(put("/api/products/" + id), product(tools, "DR-1", "New name", "19.99", "2")).andExpect(status().isOk());
        entityManager.flush();

        assertThat(jdbc.queryForMap("select name, stock from products where id = ?", id))
                .containsEntry("name", "New name")
                .containsEntry("stock", 7);
    }

    @ParameterizedTest
    @CsvSource({
            "price,    -0.01, 1",
            "price,    1.999, 1",
            "minStock, 1.00, -1",
    })
    void rejectsInvalidAmounts(String field, String price, String minStock) throws Exception {
        send(post("/api/products"), product(tools, "DR-1", "Drill", price, minStock))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
    }

    @Test
    void rejectsFractionalMinStock() throws Exception {
        send(post("/api/products"), product(tools, "DR-1", "Drill", "1.00", "2.5"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportsEveryMissingField() throws Exception {
        send(post("/api/products"), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(6));
    }

    @Test
    void rejectsUnknownCategory() throws Exception {
        create(999_999, "DR-1", "Drill")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.categoryId").exists());
    }

    @Test
    void deactivatesAndReactivates() throws Exception {
        long id = idOf(create(tools, "DR-1", "Drill"));

        mockMvc.perform(delete("/api/products/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/products/" + id)).andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(get("/api/products?active=true")).andExpect(jsonPath("$.items", empty()));

        mockMvc.perform(post("/api/products/" + id + "/activate")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/products?active=true")).andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        mockMvc.perform(get("/api/products/999999")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/products/999999")).andExpect(status().isNotFound());
        send(put("/api/products/999999"), product(tools, "X", "X", "1.00", "1")).andExpect(status().isNotFound());
    }

    @Test
    void searchesByNameOrSkuAndFiltersByCategory() throws Exception {
        create(tools, "DR-1", "Drill");
        create(tools, "HM-1", "Hammer");
        create(paint, "PT-1", "Drill-resistant paint");

        mockMvc.perform(get("/api/products").param("search", "DRILL"))
                .andExpect(jsonPath("$.items[*].sku", contains("DR-1", "PT-1")));
        mockMvc.perform(get("/api/products").param("search", "hm-"))
                .andExpect(jsonPath("$.items[*].sku", contains("HM-1")));
        mockMvc.perform(get("/api/products").param("search", "drill").param("categoryId", String.valueOf(paint)))
                .andExpect(jsonPath("$.items[*].sku", contains("PT-1")));
    }

    @Test
    void searchTreatsWildcardsAsText() throws Exception {
        create(tools, "A_1", "Cotton 100%");
        create(tools, "AB1", "Cotton");

        mockMvc.perform(get("/api/products").param("search", "%"))
                .andExpect(jsonPath("$.items[*].sku", contains("A_1")));
        mockMvc.perform(get("/api/products").param("search", "a_1"))
                .andExpect(jsonPath("$.items[*].sku", contains("A_1")));
    }

    @Test
    void paginatesInNameOrder() throws Exception {
        create(tools, "3", "cable");
        create(tools, "1", "Adapter");
        create(tools, "2", "Bolt");

        mockMvc.perform(get("/api/products?page=1&size=2"))
                .andExpect(jsonPath("$.items[*].name", contains("cable")))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101", "page=x", "categoryId=x"})
    void rejectsInvalidSearchParameters(String query) throws Exception {
        mockMvc.perform(get("/api/products?" + query)).andExpect(status().isBadRequest());
    }

    @Test
    void createsCategoriesWithUniqueNames() throws Exception {
        send(post("/api/categories"), "{\"name\": \"garden\"}").andExpect(status().isCreated());
        send(post("/api/categories"), "{\"name\": \" TOOLS \"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.name").exists());

        mockMvc.perform(get("/api/categories"))
                .andExpect(jsonPath("$[*].name", contains("garden", "Paint", "Tools")));
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void employeeCanReadButNotChange() throws Exception {
        long id = jdbc.queryForObject("""
                insert into products (category_id, sku, name, price, cost) values (?, 'DR-1', 'Drill', 1, 1) returning id
                """, Long.class, tools);

        mockMvc.perform(get("/api/products")).andExpect(jsonPath("$.totalItems").value(1));
        mockMvc.perform(get("/api/products/" + id)).andExpect(status().isOk());
        mockMvc.perform(get("/api/categories")).andExpect(status().isOk());

        create(tools, "HM-1", "Hammer").andExpect(status().isForbidden());
        send(put("/api/products/" + id), product(tools, "DR-1", "X", "1.00", "1")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/products/" + id)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/products/" + id + "/activate")).andExpect(status().isForbidden());
        send(post("/api/categories"), "{\"name\": \"Garden\"}").andExpect(status().isForbidden());
    }

    private long insertCategory(String name) {
        return jdbc.queryForObject("insert into categories (name) values (?) returning id", Long.class, name);
    }

    private ResultActions create(long categoryId, String sku, String name) throws Exception {
        return send(post("/api/products"), product(categoryId, sku, name, "19.99", "2"));
    }

    private static String product(long categoryId, String sku, String name, String price, String minStock) {
        return """
                {"categoryId": %d, "sku": "%s", "name": "%s", "price": %s, "cost": 10.00, "minStock": %s}
                """.formatted(categoryId, sku, name, price, minStock);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
