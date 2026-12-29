package echo.music.iad1tya.ai

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import echo.music.iad1tya.db.MusicDatabase

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AiDatabaseEntryPoint {
  fun musicDatabase(): MusicDatabase
}

internal fun resolveMusicDatabase(context: Context): MusicDatabase =
  EntryPointAccessors.fromApplication(
      context.applicationContext,
      AiDatabaseEntryPoint::class.java,
    )
    .musicDatabase()
