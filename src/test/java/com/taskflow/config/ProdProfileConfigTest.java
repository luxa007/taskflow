package com.taskflow.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * The tests run on the dev profile, so nothing else loads the prod part of application.yml. This
 * guards the two accidents that already happened once: a duplicate key (Spring Boot refuses to start)
 * and the prod JPA settings being lost (Hibernate would stop validating the schema).
 */
class ProdProfileConfigTest {

    private static List<Object> documents() throws Exception {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);   // Spring Boot refuses duplicate keys, so this test does too
        try (InputStream in = ProdProfileConfigTest.class.getResourceAsStream("/application.yml")) {
            List<Object> docs = new ArrayList<>();
            new Yaml(new SafeConstructor(options)).loadAll(in).forEach(docs::add);
            return docs;
        }
    }

    @SuppressWarnings("unchecked")
    private static Object path(Object root, String... keys) {
        Object current = root;
        for (String key : keys) {
            if (!(current instanceof Map)) {
                return null;
            }
            current = ((Map<String, Object>) current).get(key);
        }
        return current;
    }

    private static Object prodDocument() throws Exception {
        return documents().stream()
                .filter(d -> "prod".equals(path(d, "spring", "config", "activate", "on-profile")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("application.yml has no prod document"));
    }

    @Test
    void fileHasNoDuplicateKeys() throws Exception {
        assertThat(documents()).isNotEmpty();
    }

    @Test
    void prodValidatesTheSchemaInsteadOfCreatingIt() throws Exception {
        assertThat(path(prodDocument(), "spring", "jpa", "hibernate", "ddl-auto")).isEqualTo("validate");
        assertThat(path(prodDocument(), "spring", "jpa", "show-sql")).isEqualTo(false);
    }

    @Test
    void prodReadsItsDatabaseFromTheEnvironmentAndHasNoDevAdmin() throws Exception {
        assertThat(path(prodDocument(), "spring", "datasource", "url")).isEqualTo("${DATABASE_URL}");
        assertThat(path(prodDocument(), "taskflow", "bootstrap-admin")).isNull();
    }

    @Test
    void prodHasNoJwtSecretDefault() throws Exception {
        assertThat(path(prodDocument(), "taskflow", "jwt", "secret")).isEqualTo("${JWT_SECRET}");
    }
}
