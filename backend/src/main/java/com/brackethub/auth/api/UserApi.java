package com.brackethub.auth.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

public interface UserApi {

    Optional<UserSummary> findByUsername(String username);

    Map<Long, String> findUsernames(Collection<Long> userIds);

    void lockUser(long userId);
}
