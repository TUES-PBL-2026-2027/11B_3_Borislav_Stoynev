package com.brackethub.statistics.service;

import com.brackethub.tournament.api.MatchSnapshot;

public class TeamTally {

    private static final int POINTS_FOR_WIN = 3;
    private static final int POINTS_FOR_DRAW = 1;

    private final long teamId;
    private int wins;
    private int draws;
    private int losses;
    private int scored;
    private int conceded;

    public TeamTally(long teamId) {
        this.teamId = teamId;
    }

    public void addMatch(MatchSnapshot match) {
        if (match.teamAId() == teamId) {
            addScores(match.scoreA(), match.scoreB());
        } else {
            addScores(match.scoreB(), match.scoreA());
        }
    }

    public long teamId() {
        return teamId;
    }

    public int played() {
        return wins + draws + losses;
    }

    public int wins() {
        return wins;
    }

    public int draws() {
        return draws;
    }

    public int losses() {
        return losses;
    }

    public int scored() {
        return scored;
    }

    public int conceded() {
        return conceded;
    }

    public int difference() {
        return scored - conceded;
    }

    public int points() {
        return wins * POINTS_FOR_WIN + draws * POINTS_FOR_DRAW;
    }

    private void addScores(int ownScore, int opponentScore) {
        scored += ownScore;
        conceded += opponentScore;
        if (ownScore > opponentScore) {
            wins++;
        } else if (ownScore == opponentScore) {
            draws++;
        } else {
            losses++;
        }
    }
}
