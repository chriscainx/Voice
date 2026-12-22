package voice.core.scanner

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import voice.core.datastore.VoiceDataStoreFactory

@SingleIn(AppScope::class)
public class SortChaptersByTrackStore(store: DataStore<Boolean>) : DataStore<Boolean> by store {

  @Inject
  public constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.boolean("sortChaptersByTrack", defaultValue = false),
  )
}
