package com.brackethub.auth.api;

import java.util.Collection;
import java.util.Map;

public interface UserApi {

    Map<Long, String> findUsernames(Collection<Long> userIds);

    void lockUser(long userId);
}
