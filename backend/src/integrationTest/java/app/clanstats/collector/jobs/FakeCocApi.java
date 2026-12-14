package app.clanstats.collector.jobs;

import app.clanstats.coc.Tag;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.cocapi.CocApi;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Answers API requests with programmed responses per endpoint and tag. Thread-safe. */
public final class FakeCocApi implements CocApi {

    private final Map<String, Function<Tag, ApiResponse>> answers = new ConcurrentHashMap<>();

    public FakeCocApi answerClan(Function<Tag, ApiResponse> answer) {
        answers.put("clan", answer);
        return this;
    }

    public FakeCocApi answerPlayer(Function<Tag, ApiResponse> answer) {
        answers.put("player", answer);
        return this;
    }

    public FakeCocApi answerCurrentWar(Function<Tag, ApiResponse> answer) {
        answers.put("currentWar", answer);
        return this;
    }

    public FakeCocApi answerLeagueGroup(Function<Tag, ApiResponse> answer) {
        answers.put("leagueGroup", answer);
        return this;
    }

    public FakeCocApi answerLeagueWar(Function<Tag, ApiResponse> answer) {
        answers.put("leagueWar", answer);
        return this;
    }

    public FakeCocApi answerCapitalRaids(Function<Tag, ApiResponse> answer) {
        answers.put("capitalRaids", answer);
        return this;
    }

    @Override
    public ApiResponse capitalRaids(Tag clanTag) {
        return answer("capitalRaids", clanTag);
    }

    @Override
    public ApiResponse leagueGroup(Tag clanTag) {
        return answer("leagueGroup", clanTag);
    }

    @Override
    public ApiResponse leagueWar(Tag warTag) {
        return answer("leagueWar", warTag);
    }

    @Override
    public ApiResponse clan(Tag tag) {
        return answer("clan", tag);
    }

    @Override
    public ApiResponse player(Tag tag) {
        return answer("player", tag);
    }

    @Override
    public ApiResponse currentWar(Tag tag) {
        return answer("currentWar", tag);
    }

    private ApiResponse answer(String endpoint, Tag tag) {
        var answer = answers.get(endpoint);
        return answer == null ? new ApiResponse.NotFound(Instant.EPOCH) : answer.apply(tag);
    }
}
