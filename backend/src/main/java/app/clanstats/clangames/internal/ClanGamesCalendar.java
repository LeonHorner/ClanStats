package app.clanstats.clangames.internal;

import app.clanstats.collector.CollectionCalendar;
import app.clanstats.collector.TimeWindow;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** Clan Games events are periods of intensive player collection. */
@Component
class ClanGamesCalendar implements CollectionCalendar {

    private final ClanGamesRepository repository;

    ClanGamesCalendar(ClanGamesRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<TimeWindow> intensiveWindows(Instant from, Instant to) {
        return repository.eventsOverlapping(from, to).stream()
                .map(event -> new TimeWindow(event.start(), event.end()))
                .toList();
    }
}
