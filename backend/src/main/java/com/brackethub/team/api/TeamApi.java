package com.brackethub.team.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface TeamApi {

    boolean existsSport(long sportId);

    Map<Long, String> findSportNames();

    TeamSnapshot getTeam(long teamId);

    TeamSnapshot lockTeam(long teamId);

    List<TeamSnapshot> lockTeams(Collection<Long> teamIds);

    List<TeamSnapshot> getTeams(Collection<Long> teamIds);
}
