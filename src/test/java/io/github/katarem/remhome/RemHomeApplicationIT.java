package io.github.katarem.remhome;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.PostgresTestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
@Import({PostgresTestcontainersConfiguration.class, DatabaseCleaner.class})
class RemHomeApplicationIT {

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    @Test
    void should_apply_flyway_migrations_when_context_starts() {
        // when
        var appliedVersions = jdbcClient
                .sql("select version from flyway_schema_history where success order by installed_rank")
                .query(String.class)
                .list();
        var settingsRows = jdbcClient
                .sql("select count(*) from settings")
                .query(Long.class)
                .single();

        // then
        assertThat(appliedVersions).containsExactly("1");
        assertThat(settingsRows).isEqualTo(1L);
    }

    @Test
    void should_report_health_up_when_database_is_available() {
        // when
        var response = mockMvc.get().uri("/actuator/health").exchange();

        // then
        assertThat(response).hasStatusOk();
        assertThat(response).bodyJson().extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void should_reject_unauthenticated_api_requests_with_401() {
        // when
        var response = mockMvc.get().uri("/api/home").exchange();

        // then
        assertThat(response).hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
