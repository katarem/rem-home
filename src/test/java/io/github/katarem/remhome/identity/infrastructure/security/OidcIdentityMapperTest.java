package io.github.katarem.remhome.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.katarem.remhome.identity.domain.GroupName;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OidcIdentityMapperTest {

    private final OidcIdentityMapper mapper = new OidcIdentityMapper("preferred_username", "groups");

    @Test
    void should_map_username_name_email_and_groups_when_claims_are_present() {
        // given
        var claims = Map.<String, Object>of(
                "sub", "8d3e",
                "preferred_username", "alice",
                "name", "Alice Liddell",
                "email", "alice@example.com",
                "groups", List.of("jellyfin_user", "ops"));

        // when
        var user = mapper.toCurrentUser(claims);

        // then
        assertThat(user.username()).isEqualTo("alice");
        assertThat(user.displayName()).isEqualTo("Alice Liddell");
        assertThat(user.email()).isEqualTo("alice@example.com");
        assertThat(user.groups()).containsExactly(new GroupName("jellyfin_user"), new GroupName("ops"));
    }

    @Test
    void should_read_groups_from_comma_separated_string_when_claim_is_a_string() {
        // given
        var claims = Map.<String, Object>of("sub", "8d3e", "groups", "a, b ,,c");

        // when
        var user = mapper.toCurrentUser(claims);

        // then
        assertThat(user.groups()).extracting(GroupName::value).containsExactly("a", "b", "c");
    }

    @Test
    void should_read_groups_from_configured_claim() {
        // given
        var rolesMapper = new OidcIdentityMapper("preferred_username", "roles");
        var claims = Map.<String, Object>of("sub", "8d3e", "groups", List.of("ignored"), "roles", List.of("admins"));

        // when
        var user = rolesMapper.toCurrentUser(claims);

        // then
        assertThat(user.groups()).extracting(GroupName::value).containsExactly("admins");
    }

    @Test
    void should_skip_null_blank_and_invalid_groups() {
        // given
        var claims = Map.<String, Object>of("sub", "8d3e", "groups", Arrays.asList("ok", null, " ", "Domain Users"));

        // when
        var user = mapper.toCurrentUser(claims);

        // then
        assertThat(user.groups()).extracting(GroupName::value).containsExactly("ok");
    }

    @Test
    void should_fall_back_to_subject_and_defaults_when_optional_claims_are_missing() {
        // when
        var user = mapper.toCurrentUser(Map.of("sub", "8d3e"));

        // then
        assertThat(user.username()).isEqualTo("8d3e");
        assertThat(user.displayName()).isEqualTo("8d3e");
        assertThat(user.email()).isEmpty();
        assertThat(user.groups()).isEmpty();
    }

    @Test
    void should_fail_when_neither_username_nor_subject_is_present() {
        // when / then
        assertThatIllegalArgumentException()
                .isThrownBy(() -> mapper.toCurrentUser(Map.of("name", "Alice")))
                .withMessageContaining("preferred_username");
    }
}
