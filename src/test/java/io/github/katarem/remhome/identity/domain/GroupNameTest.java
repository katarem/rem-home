package io.github.katarem.remhome.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GroupNameTest {

    @Test
    void should_create_group_name_when_value_is_valid() {
        // when
        var group = new GroupName("jellyfin_user");

        // then
        assertThat(group.value()).isEqualTo("jellyfin_user");
        assertThat(GroupName.isValid("jellyfin_user")).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "with space", "with,comma", "tab\tseparated", "new\nline"})
    void should_reject_group_name_when_value_is_empty_or_contains_separators(String value) {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> new GroupName(value));
        assertThat(GroupName.isValid(value)).isFalse();
    }

    @Test
    void should_reject_group_name_when_longer_than_200_characters() {
        // given
        var tooLong = "g".repeat(GroupName.MAX_LENGTH + 1);

        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> new GroupName(tooLong));
        assertThat(GroupName.isValid("g".repeat(GroupName.MAX_LENGTH))).isTrue();
    }

    @Test
    void should_compare_group_names_case_sensitively() {
        // when / then
        assertThat(new GroupName("Admins")).isNotEqualTo(new GroupName("admins"));
        assertThat(new GroupName("admins")).isEqualTo(new GroupName("admins"));
    }

    @Test
    void should_not_be_valid_when_value_is_null() {
        // when / then
        assertThat(GroupName.isValid(null)).isFalse();
    }
}
