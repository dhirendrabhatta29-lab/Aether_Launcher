package com.freelauncher.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ColorListConverter {
    @TypeConverter
    fun fromList(list: List<Long>): String = list.joinToString(",")

    @TypeConverter
    fun toList(data: String): List<Long> = if (data.isEmpty()) emptyList() else data.split(",").map { it.toLong() }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `custom_wallpapers` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`colors` TEXT NOT NULL, " +
                "`isDark` INTEGER NOT NULL DEFAULT 1, " +
                "`createdAt` INTEGER NOT NULL)"
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Replace legacy default feeds with Nepali & NY Times feeds on upgrade
        db.execSQL("DELETE FROM `rss_articles` WHERE `feedId` IN (SELECT `id` FROM `rss_feeds` WHERE `url` IN ('https://www.androidauthority.com/feed/', 'https://feeds.arstechnica.com/arstechnica/index', 'https://news.ycombinator.com/rss', 'https://www.theverge.com/rss/index.xml', 'https://9to5google.com/feed/'))")
        db.execSQL("DELETE FROM `rss_feeds` WHERE `url` IN ('https://www.androidauthority.com/feed/', 'https://feeds.arstechnica.com/arstechnica/index', 'https://news.ycombinator.com/rss', 'https://www.theverge.com/rss/index.xml', 'https://9to5google.com/feed/')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('OnlineKhabar', 'https://www.onlinekhabar.com/feed', 1, 'Nepal')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('OnlineKhabar English', 'https://english.onlinekhabar.com/feed', 1, 'Nepal')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('eKantipur', 'https://ekantipur.com/rss', 1, 'Nepal')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('The Kathmandu Post', 'https://kathmandupost.com/rss', 1, 'Nepal')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('New York Times', 'https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml', 1, 'World')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('Setopati', 'https://en.setopati.com/feed', 1, 'Nepal')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('Ratopati', 'https://www.ratopati.com/feed', 1, 'Nepal')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('Nepali Times', 'https://nepalitimes.com/feed', 1, 'Nepal')")
        db.execSQL("INSERT INTO `rss_feeds` (`title`, `url`, `isEnabled`, `category`) VALUES ('The Himalayan Times', 'https://thehimalayantimes.com/feed', 1, 'Nepal')")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `rss_articles` ADD COLUMN `imageUrl` TEXT NOT NULL DEFAULT ''")
    }
}

@Database(
    entities = [
        NoteEntity::class,
        CalendarEventEntity::class,
        RssFeedEntity::class,
        RssArticleEntity::class,
        FocusSessionEntity::class,
        LauncherSettingEntity::class,
        CustomWallpaperEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(ColorListConverter::class)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun calendarDao(): CalendarDao
    abstract fun rssDao(): RssDao
    abstract fun focusDao(): FocusDao
    abstract fun settingDao(): SettingDao
    abstract fun customWallpaperDao(): CustomWallpaperDao

    companion object {
        @Volatile
        private var INSTANCE: LauncherDatabase? = null

        fun getDatabase(context: Context): LauncherDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LauncherDatabase::class.java,
                    "free_launcher_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Pre-populate default RSS feeds & initial notes
                            CoroutineScope(Dispatchers.IO).launch {
                                val database = getDatabase(context)
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "OnlineKhabar",
                                        url = "https://www.onlinekhabar.com/feed",
                                        isEnabled = true,
                                        category = "Nepal"
                                    )
                                )
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "OnlineKhabar English",
                                        url = "https://english.onlinekhabar.com/feed",
                                        isEnabled = true,
                                        category = "Nepal"
                                    )
                                )
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "eKantipur",
                                        url = "https://ekantipur.com/rss",
                                        isEnabled = true,
                                        category = "Nepal"
                                    )
                                )
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "The Kathmandu Post",
                                        url = "https://kathmandupost.com/rss",
                                        isEnabled = true,
                                        category = "Nepal"
                                    )
                                )
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "New York Times",
                                        url = "https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml",
                                        isEnabled = true,
                                        category = "World"
                                    )
                                )
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "Setopati",
                                        url = "https://en.setopati.com/feed",
                                        isEnabled = true,
                                        category = "Nepal"
                                    )
                                )
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "Ratopati",
                                        url = "https://www.ratopati.com/feed",
                                        isEnabled = true,
                                        category = "Nepal"
                                    )
                                )
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "Nepali Times",
                                        url = "https://nepalitimes.com/feed",
                                        isEnabled = true,
                                        category = "Nepal"
                                    )
                                )
                                database.rssDao().insertFeed(
                                    RssFeedEntity(
                                        title = "The Himalayan Times",
                                        url = "https://thehimalayantimes.com/feed",
                                        isEnabled = true,
                                        category = "Nepal"
                                    )
                                )

                                // Pre-populate sample mindful note
                                database.noteDao().insertNote(
                                    NoteEntity(
                                        content = "Focus on what matters most today. Less screen time, more presence.",
                                        isPinned = true
                                    )
                                )

                                // Initial settings
                                database.settingDao().setSetting(
                                    LauncherSettingEntity("clock_style", "large_digital")
                                )
                                database.settingDao().setSetting(
                                    LauncherSettingEntity("time_card_v_align", "center")
                                )
                                database.settingDao().setSetting(
                                    LauncherSettingEntity("time_card_h_align", "center")
                                )
                                database.settingDao().setSetting(
                                    LauncherSettingEntity("time_card_scale", "1.0")
                                )
                                database.settingDao().setSetting(
                                    LauncherSettingEntity("font_family", "monospace")
                                )
                                database.settingDao().setSetting(
                                    LauncherSettingEntity("theme_style", "oled_black")
                                )
                                database.settingDao().setSetting(
                                    LauncherSettingEntity("wallpaper_id", "system_wallpaper")
                                )
                                database.settingDao().setSetting(
                                    LauncherSettingEntity("show_monograms", "true")
                                )
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
