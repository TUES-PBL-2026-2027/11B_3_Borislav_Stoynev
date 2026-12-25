package com.brackethub.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.brackethub.IntegrationTest;
import com.brackethub.auth.entity.Role;
import com.brackethub.auth.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;

class UserRepositoryTest extends IntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void insertsAndFindsUserById() {
        String username = unique("alice");

        long userId = userRepository.insert(username, username + "@example.com", "hash", Role.USER);
        User user = userRepository.findById(userId).orElseThrow();

        assertThat(user.username()).isEqualTo(username);
        assertThat(user.email()).isEqualTo(username + "@example.com");
        assertThat(user.role()).isEqualTo(Role.USER);
        assertThat(user.createdAt()).isNotNull();
    }

    @Test
    void findsUserByEmailIgnoringCase() {
        String username = unique("bob");
        long userId = userRepository.insert(username, username + "@example.com", "hash", Role.USER);

        User user = userRepository.findByEmail(username.toUpperCase() + "@EXAMPLE.COM").orElseThrow();

        assertThat(user.id()).isEqualTo(userId);
    }

    @Test
    void checksUsernameIgnoringCase() {
        String username = unique("carol");
        userRepository.insert(username, username + "@example.com", "hash", Role.USER);

        assertThat(userRepository.existsByUsername(username.toUpperCase())).isTrue();
        assertThat(userRepository.existsByUsername(unique("nobody"))).isFalse();
    }

    @Test
    void ignoresTheSameUserWhenCheckingUsernameForOtherUser() {
        String username = unique("dave");
        long userId = userRepository.insert(username, username + "@example.com", "hash", Role.USER);
        long otherUserId = userRepository.insert(unique("erin"), unique("erin") + "@example.com", "hash", Role.USER);

        assertThat(userRepository.existsByUsernameForOtherUser(username, userId)).isFalse();
        assertThat(userRepository.existsByUsernameForOtherUser(username, otherUserId)).isTrue();
    }

    @Test
    void rejectsDuplicateUsernameWithDifferentCase() {
        String username = unique("frank");
        userRepository.insert(username, username + "@example.com", "hash", Role.USER);

        assertThatThrownBy(() -> userRepository.insert(
                username.toUpperCase(), unique("other") + "@example.com", "hash", Role.USER))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void updatesUsernamePasswordHashAndRole() {
        String username = unique("grace");
        long userId = userRepository.insert(username, username + "@example.com", "hash", Role.USER);
        String newUsername = unique("grace2");

        userRepository.updateUsername(userId, newUsername);
        userRepository.updatePasswordHash(userId, "new-hash");
        userRepository.updateRole(userId, Role.ORGANIZER);
        User user = userRepository.findById(userId).orElseThrow();

        assertThat(user.username()).isEqualTo(newUsername);
        assertThat(user.passwordHash()).isEqualTo("new-hash");
        assertThat(user.role()).isEqualTo(Role.ORGANIZER);
    }
}