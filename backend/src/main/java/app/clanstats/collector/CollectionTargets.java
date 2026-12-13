package app.clanstats.collector;

import app.clanstats.coc.Tag;
import java.util.List;

/** The clans whose data is collected. Implemented by the module that manages tracked clans. */
public interface CollectionTargets {

    /** Tags of the clans to collect, read when the collector starts. */
    List<Tag> activeClans();
}
