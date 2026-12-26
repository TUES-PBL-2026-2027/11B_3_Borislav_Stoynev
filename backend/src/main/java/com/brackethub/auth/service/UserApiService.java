package com.brackethub.auth.service;

import com.brackethub.auth.api.UserApi;
import com.brackethub.auth.api.UserSummary;
import com.brackethub.auth.entity.User;
import com.brackethub.auth.repository.UserRepository;
import com.brackethub.exception.custom.ResourceNotFoundException;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserApiService implements UserApi {

    private final UserRepository userRepository;

    public UserApiService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummary> findByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(user -> new UserSummary(user.id(), user.username()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> findUsernames(Collection<Long> userIds) {
        return userRepository.findAllByIds(userIds).stream()
                .collect(Collectors.toMap(User::id, User::username));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockUser(long userId) {
        if (!userRepository.lockById(userId)) {
            throw new ResourceNotFoundException("User not found");
        }
    }
}
