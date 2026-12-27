package com.brackethub.team.api;

import java.util.Map;

public interface TeamApi {

    boolean existsSport(long sportId);

    Map<Long, String> findSportNames();
}
