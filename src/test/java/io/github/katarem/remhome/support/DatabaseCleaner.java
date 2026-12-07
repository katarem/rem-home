package io.github.katarem.remhome.support;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Restores the database to its freshly migrated state. Integration tests call it before each test because the
 * "localdb" database is shared between test runs.
 */
@TestComponent
public class DatabaseCleaner {

    private final JdbcClient jdbcClient;

    public DatabaseCleaner(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void clean() {
        // Deletes instead of truncate: "settings" references "images" and its singleton row must survive.
        jdbcClient.sql("""
                        update settings
                        set welcome_message = '', wallpaper_image_id = null, favicon_image_id = null, updated_at = now()
                        where id = 1
                        """).update();
        jdbcClient.sql("delete from app_required_groups").update();
        jdbcClient.sql("delete from apps").update();
        jdbcClient.sql("delete from user_avatars").update();
        jdbcClient.sql("delete from images").update();
    }
}
