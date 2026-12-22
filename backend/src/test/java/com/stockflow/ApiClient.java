package com.stockflow;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.stockflow.auth.AuthenticatedUser;
import com.stockflow.users.Role;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Calls the API as a given user and inserts the rows that tests start from. */
@TestComponent
public class ApiClient {

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;

    ApiClient(MockMvc mockMvc, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
    }

    public AuthenticatedUser insertUser(String name, Role role) {
        String email = name.toLowerCase() + "@stockflow.test";
        long id = insert("insert into users (name, email, password_hash, role) values (?, ?, 'x', ?) returning id",
                name, email, role.name());
        return new AuthenticatedUser(id, name, email, role);
    }

    public long insertProduct(String sku, String price, int stock) {
        long category = insert("""
                with added as (insert into categories (name) values ('Tools') on conflict do nothing returning id)
                select id from added union all select id from categories where name = 'Tools'
                """);
        return insert("""
                insert into products (category_id, sku, name, price, cost, stock, min_stock)
                values (?, ?, ?, ?, 1, ?, 2) returning id
                """, category, sku, "Product " + sku, new BigDecimal(price), stock);
    }

    public long insert(String sql, Object... values) {
        return jdbc.queryForObject(sql, Long.class, values);
    }

    public ResultActions getAs(AuthenticatedUser user, String path) throws Exception {
        return perform(user, get(path));
    }

    public ResultActions postAs(AuthenticatedUser user, String path, String json) throws Exception {
        return perform(user, post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    public ResultActions putAs(AuthenticatedUser user, String path, String json) throws Exception {
        return perform(user, put(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    public static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private ResultActions perform(AuthenticatedUser user, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(authentication(UsernamePasswordAuthenticationToken.authenticated(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role()))))));
    }
}
