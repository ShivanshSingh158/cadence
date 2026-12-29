package echo.music.iad1tya.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import echo.music.iad1tya.constants.MaxSongCacheSizeKey
import echo.music.iad1tya.db.InternalDatabase
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.generate.GenerationStatus
import echo.music.iad1tya.generate.ListenBrainzTasteApi
import echo.music.iad1tya.generate.LocalTasteEngine
import echo.music.iad1tya.generate.RealGenerationStatus
import echo.music.iad1tya.generate.RealListenBrainzTasteApi
import echo.music.iad1tya.generate.RecommendationEngine
import echo.music.iad1tya.listentogether.ListenTogetherClient
import echo.music.iad1tya.listentogether.ListenTogetherManager
import echo.music.iad1tya.utils.CadenceBackgroundScope
import echo.music.iad1tya.utils.cachedSettingsPreferences
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.lastfm.LastFmTasteApi
import echo.music.iad1tya.utils.lastfm.RealLastFmTasteApi
import echo.music.iad1tya.utils.warmSettingsCache
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

  @Provides
  @Singleton
  @ApplicationScope
  fun provideApplicationScope(): CoroutineScope {
    return CoroutineScope(SupervisorJob() + Dispatchers.Default)
  }

  @Singleton
  @Provides
  fun provideDao(
    database: InternalDatabase,
  ) = database.dao

  @Singleton
  @Provides
  fun provideSongPlayStatsDao(
    database: InternalDatabase,
  ) = database.songPlayStatsDao

  @Singleton
  @Provides
  fun provideRecommendationExclusionDao(
    database: InternalDatabase,
  ) = database.recommendationExclusionDao

  @Singleton
  @Provides
  fun provideTasteProfileDao(
    database: InternalDatabase,
  ) = database.tasteProfileDao

  @Singleton
  @Provides
  fun provideLastFmTasteApi(
    api: RealLastFmTasteApi,
  ): LastFmTasteApi = api

  @Singleton
  @Provides
  fun provideListenBrainzTasteApi(
    api: RealListenBrainzTasteApi,
  ): ListenBrainzTasteApi = api

  @Singleton
  @Provides
  fun providePreferencesDataStore(
    @ApplicationContext context: Context,
  ): DataStore<Preferences> = context.dataStore

  @Singleton
  @Provides
  fun provideGenerationStatus(
    status: RealGenerationStatus,
  ): GenerationStatus = status

  @Singleton
  @Provides
  fun provideLocalTasteEngine(
    recommendationEngine: RecommendationEngine,
  ): LocalTasteEngine = recommendationEngine

  @Singleton
  @Provides
  fun provideDatabase(
    internalDatabase: InternalDatabase,
  ): MusicDatabase = MusicDatabase(internalDatabase)

  private val staleFormatCleanupScheduled = AtomicBoolean(false)
  private val quarantineCleanupScheduled = AtomicBoolean(false)
  private val cacheSizeReconcileScheduled = AtomicBoolean(false)

  @Singleton
  @Provides
  fun provideInternalDatabase(
    @ApplicationContext context: Context,
  ): InternalDatabase {
    val dbRef = AtomicReference<InternalDatabase?>(null)
    val built =
      Room.databaseBuilder(context, InternalDatabase::class.java, InternalDatabase.DB_NAME)
        .addMigrations(*echo.music.iad1tya.db.ALL_MIGRATIONS)
        .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .setTransactionExecutor(InternalDatabase.sharedTransactionExecutor)
        .setQueryExecutor(InternalDatabase.sharedQueryExecutor)
        .addCallback(
          object : androidx.room.RoomDatabase.Callback() {
            override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
              super.onOpen(db)
              try {
                db.query("PRAGMA busy_timeout = 60000").close()
                db.query("PRAGMA cache_size = -16000").close()
                db.query("PRAGMA wal_autocheckpoint = 1000").close()
                db.query("PRAGMA synchronous = NORMAL").close()
              } catch (e: Exception) {
                timber.log.Timber.tag("MusicDatabase").e(e, "Failed to set PRAGMA settings")
              }
              if (staleFormatCleanupScheduled.compareAndSet(false, true)) {
                CadenceBackgroundScope.io.launch {
                  runCatching {
                    dbRef.get()?.openHelper?.writableDatabase?.execSQL(
                      "DELETE FROM format WHERE (codecs = 'alac' OR bitrate = 1411200) AND id NOT LIKE 'local_%' AND id NOT IN (SELECT mediaId FROM pinned_download)",
                    )
                  }.onFailure { e ->
                    staleFormatCleanupScheduled.set(false)
                    timber.log.Timber.tag("MusicDatabase")
                      .w(e, "Failed background stale format cleanup")
                  }
                }
              }
            }
          },
        )
        .build()
    dbRef.set(built)
    return built
  }

  @Singleton
  @Provides
  fun provideDatabaseProvider(
    @ApplicationContext context: Context,
  ): DatabaseProvider = StandaloneDatabaseProvider(context)

  @Volatile var playerCacheEvictor: com.music.echo.playback.PinAwareLruCacheEvictor? = null
  @Volatile private var unifiedMediaStore: SimpleCache? = null

  private fun getOrCreateUnifiedMediaStore(
    context: Context,
    databaseProvider: DatabaseProvider,
  ): SimpleCache {
    unifiedMediaStore?.let { return it }
    synchronized(this) {
      unifiedMediaStore?.let { return it }
      // Prune stale quarantined media_store directories (>7 days old) off the caller thread
      if (quarantineCleanupScheduled.compareAndSet(false, true)) {
        val filesDir = context.filesDir
        CadenceBackgroundScope.io.launch {
          runCatching {
            val cutoff = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
            filesDir.listFiles()
              ?.filter {
                it.isDirectory && it.name.startsWith("media_store.corrupt.") && it.lastModified() < cutoff
              }
              ?.forEach { it.deleteRecursively() }
          }.onFailure { e ->
            quarantineCleanupScheduled.set(false)
            timber.log.Timber.tag("AppModule").w(e, "Failed pruning quarantined media_store dirs")
          }
        }
      }
      val storeDir = context.filesDir.resolve("media_store").apply { mkdirs() }
      val smartDefaultMb =
        com.music.echo.playback.PinAwareLruCacheEvictor.computeSmartDefaultCacheMb(storeDir)
      // Never block Main on cold-start DataStore read; use cached value or smart default and reconcile async.
      val cachedPrefs = cachedSettingsPreferences
      val cacheSizeMb =
        runCatching { cachedPrefs?.get(MaxSongCacheSizeKey) }.getOrNull() ?: smartDefaultMb
      val initialPinned = echo.music.iad1tya.playback.MediaStoreMigrator.readPinnedMirror(storeDir)
      val evictor =
        com.music.echo.playback.PinAwareLruCacheEvictor(
          maxBytes = if (cacheSizeMb == -1) -1L else cacheSizeMb * 1024L * 1024L,
          storageDir = storeDir,
        ).also {
          it.pinnedKeys = initialPinned
          playerCacheEvictor = it
        }
      if (cachedPrefs == null && cacheSizeReconcileScheduled.compareAndSet(false, true)) {
        val appContext = context.applicationContext
        CadenceBackgroundScope.io.launch {
          runCatching {
            val prefs = appContext.dataStore.warmSettingsCache() ?: return@launch
            val configuredMb = prefs[MaxSongCacheSizeKey] ?: return@launch
            val configuredMaxBytes = if (configuredMb == -1) -1L else configuredMb * 1024L * 1024L
            if (evictor.maxBytes != configuredMaxBytes) {
              val shrank =
                configuredMaxBytes > 0L && (evictor.maxBytes <= 0L || configuredMaxBytes < evictor.maxBytes)
              evictor.maxBytes = configuredMaxBytes
              if (shrank) {
                unifiedMediaStore?.let { cache -> evictor.applyNow(cache) }
              }
            }
          }.onFailure { e ->
            cacheSizeReconcileScheduled.set(false)
            timber.log.Timber.tag("AppModule").w(e, "Failed reconciling media_store cache cap")
          }
        }
      }
      return try {
        SimpleCache(storeDir, evictor, databaseProvider)
      } catch (e: Exception) {
        timber.log.Timber.tag("AppModule").e(e, "media_store failed to open; quarantining and recreating")
        runCatching {
          if (storeDir.exists()) {
            val quarantine = context.filesDir.resolve("media_store.corrupt.${System.currentTimeMillis()}")
            if (!storeDir.renameTo(quarantine)) storeDir.deleteRecursively()
          }
          context.filesDir.resolve("media_store_reset_needed").writeText(System.currentTimeMillis().toString())
        }
        val fallbackDir =
          try {
            storeDir.apply { mkdirs() }
          } catch (_: Exception) {
            context.cacheDir.resolve("media_store_fallback_${System.currentTimeMillis()}").apply { mkdirs() }
          }
        try {
          SimpleCache(fallbackDir, evictor, databaseProvider)
        } catch (retryError: Exception) {
          timber.log.Timber.tag("AppModule").e(retryError, "media_store retry failed; using temp cache")
          val tempDir = context.cacheDir.resolve("media_store_tmp_${System.currentTimeMillis()}").apply { mkdirs() }
          SimpleCache(tempDir, evictor, StandaloneDatabaseProvider(context))
        }
      }.also { unifiedMediaStore = it }
    }
  }

  @Singleton
  @Provides
  @PlayerCache
  fun providePlayerCache(
    @ApplicationContext context: Context,
    databaseProvider: DatabaseProvider,
  ): SimpleCache = getOrCreateUnifiedMediaStore(context, databaseProvider)

  @Singleton
  @Provides
  @DownloadCache
  fun provideDownloadCache(
    @ApplicationContext context: Context,
    databaseProvider: DatabaseProvider,
  ): SimpleCache = getOrCreateUnifiedMediaStore(context, databaseProvider)

  @Singleton
  @Provides
  fun provideListenTogetherClient(
    @ApplicationContext context: Context,
  ): ListenTogetherClient = ListenTogetherClient(context)

  @Singleton
  @Provides
  fun provideListenTogetherManager(
    @ApplicationContext context: Context,
    client: ListenTogetherClient,
  ): ListenTogetherManager = ListenTogetherManager(client, context)
}
