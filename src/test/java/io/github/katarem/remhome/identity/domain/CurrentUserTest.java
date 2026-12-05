package io.github.katarem.remhome.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CurrentUserTest {

    private static final GroupName JELLYFIN = new GroupName("jellyfin_user");
    private static final GroupName OPS = new GroupName("ops");

    @Test
    void should_default_display_name_to_username_when_display_name_is_blank() {
        // when
        var user = new CurrentUser("alice", "  ", null, Set.of());

        // then
        assertThat(user.displayName()).isEqualTo("alice");
        assertThat(user.email()).isEmpty();
        assertThat(user.groups()).isEmpty();
    }

    @Test
    void should_strip_values_when_created() {
        // when
        var user = new CurrentUser(" alice ", " Alice Liddell ", " alice@example.com ", Set.of());

        // then
        assertThat(user.username()).isEqualTo("alice");
        assertThat(user.displayName()).isEqualTo("Alice Liddell");
        assertThat(user.email()).isEqualTo("alice@example.com");
    }

    @Test
    void should_reject_user_when_username_is_blank() {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> new CurrentUser(" ", "Alice", "", Set.of()));
        assertThatThrownBy(() -> new CurrentUser(null, "Alice", "", Set.of())).isInstanceOf(NullPointerException.class);
    }

    @Test
    void should_keep_group_order_and_be_immutable_when_created() {
        // given
        var groups = new LinkedHashSet<>(List.of(OPS, JELLYFIN));

        // when
        var user = new CurrentUser("alice", "Alice", "", groups);
        groups.clear();

        // then
        assertThat(user.groups()).containsExactly(OPS, JELLYFIN);
        assertThatThrownBy(() -> user.groups().add(new GroupName("other")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void should_tell_membership_by_exact_group_name() {
        // given
        var user = new CurrentUser("alice", "Alice", "", Set.of(JELLYFIN));

        // when / then
        assertThat(user.isMemberOf(JELLYFIN)).isTrue();
        assertThat(user.isMemberOf(new GroupName("Jellyfin_User"))).isFalse();
        assertThat(user.isMemberOf(OPS)).isFalse();
    }
}
