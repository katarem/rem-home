package io.github.katarem.remhome.identity.infrastructure.avatar;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.katarem.remhome.support.DatabaseCleaner;
import io.github.katarem.remhome.support.HeaderIdentity;
import io.github.katarem.remhome.support.HeaderModeIntegrationTest;
import io.github.katarem.remhome.support.TestImages;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** In header mode there is no picture claim: no avatar is ever shown, even one stored by a former OIDC setup. */
@HeaderModeIntegrationTest
class MeAvatarHeaderModeIT {

    @Autowired
    private MockMvcTester mockMvc;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void reset() {
        databaseCleaner.clean();
    }

    private void storeAvatar(String username) throws NoSuchAlgorithmException {
        var imageId = UUID.randomUUID();
        jdbcClient
                .sql("""
                        insert into images (id, content_type, content, sha256, size_bytes)
                        values (:id, 'image/png', :content, :sha256, :size)
                        """)
                .param("id", imageId)
                .param("content", TestImages.PNG)
                .param(
                        "sha256",
                        HexFormat.of()
                                .formatHex(MessageDigest.getInstance("SHA-256").digest(TestImages.PNG)))
                .param("size", TestImages.PNG.length)
                .update();
        jdbcClient
                .sql("""
                        insert into user_avatars (username, image_id, source, source_url, fetched_at)
                        values (:username, :imageId, 'PICTURE_URL', 'https://auth.example.com/avatars/alice.png', now())
                        """)
                .param("username", username)
                .param("imageId", imageId)
                .update();
    }

    @Test
    void should_return_null_avatar_in_header_mode_even_when_avatar_is_stored() throws NoSuchAlgorithmException {
        // given
        storeAvatar("alice");

        // when
        var me = mockMvc.get().uri("/api/me").with(HeaderIdentity.user("alice")).exchange();

        // then
        assertThat(me).hasStatusOk();
        assertThat(me).bodyJson().isLenientlyEqualTo("""
                {"username": "alice", "avatarUrl": null}
                """);
    }
}
