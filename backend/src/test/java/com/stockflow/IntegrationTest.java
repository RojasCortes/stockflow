package com.stockflow;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/** Full application on PostgreSQL. Classes sharing it reuse one context and one container. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = {
        "stockflow.security.jwt-secret=dGVzdC1vbmx5LXNpZ25pbmcta2V5LTAxMjM0NTY3ODk=",
        // The developer's .env may turn it on.
        "stockflow.demo.enabled=false",
        "stockflow.bootstrap-admin.name=Test Admin",
        "stockflow.bootstrap-admin.email=" + IntegrationTest.ADMIN_EMAIL,
        "stockflow.bootstrap-admin.password=" + IntegrationTest.ADMIN_PASSWORD,
})
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, ApiClient.class})
public @interface IntegrationTest {

    String ADMIN_EMAIL = "admin@stockflow.test";
    String ADMIN_PASSWORD = "test-admin-password";
}
