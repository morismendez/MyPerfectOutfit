package com.myperfectoutfit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.myperfectoutfit.data.local.converters.Converters
import com.myperfectoutfit.data.local.dao.BagDao
import com.myperfectoutfit.data.local.dao.ChatMessageDao
import com.myperfectoutfit.data.local.dao.CustomCategoryDao
import com.myperfectoutfit.data.local.dao.DressDao
import com.myperfectoutfit.data.local.dao.FragranceDao
import com.myperfectoutfit.data.local.dao.JacketDao
import com.myperfectoutfit.data.local.dao.OutfitHistoryDao
import com.myperfectoutfit.data.local.dao.PantDao
import com.myperfectoutfit.data.local.dao.PlannedOutfitDao
import com.myperfectoutfit.data.local.dao.ShirtDao
import com.myperfectoutfit.data.local.dao.ShoeDao
import com.myperfectoutfit.data.local.dao.SkirtDao
import com.myperfectoutfit.data.local.dao.StyleRuleDao
import com.myperfectoutfit.data.local.dao.SuitcaseDao
import com.myperfectoutfit.data.local.dao.TieDao
import com.myperfectoutfit.data.local.dao.UserDao
import com.myperfectoutfit.data.local.dao.WatchDao
import com.myperfectoutfit.data.local.dao.BatchImportDao
import com.myperfectoutfit.data.local.entities.BagEntity
import com.myperfectoutfit.data.local.entities.ChatMessageEntity
import com.myperfectoutfit.data.local.entities.CustomCategoryEntity
import com.myperfectoutfit.data.local.entities.CustomGarmentEntity
import com.myperfectoutfit.data.local.entities.DressEntity
import com.myperfectoutfit.data.local.entities.FragranceEntity
import com.myperfectoutfit.data.local.entities.ImportBatchEntity
import com.myperfectoutfit.data.local.entities.BatchDraftItemEntity
import com.myperfectoutfit.data.local.entities.JacketEntity
import com.myperfectoutfit.data.local.entities.OutfitHistoryEntity
import com.myperfectoutfit.data.local.entities.PantEntity
import com.myperfectoutfit.data.local.entities.PlannedOutfitEntity
import com.myperfectoutfit.data.local.entities.ShirtEntity
import com.myperfectoutfit.data.local.entities.ShoeEntity
import com.myperfectoutfit.data.local.entities.SkirtEntity
import com.myperfectoutfit.data.local.entities.StyleRuleEntity
import com.myperfectoutfit.data.local.entities.SuitcaseEntity
import com.myperfectoutfit.data.local.entities.TieEntity
import com.myperfectoutfit.data.local.entities.UserEntity
import com.myperfectoutfit.data.local.entities.WatchEntity

@Database(
    entities = [
        UserEntity::class,
        ShirtEntity::class,
        PantEntity::class,
        TieEntity::class,
        ShoeEntity::class,
        WatchEntity::class,
        FragranceEntity::class,
        JacketEntity::class,
        OutfitHistoryEntity::class,
        BagEntity::class,
        DressEntity::class,
        SkirtEntity::class,
        CustomCategoryEntity::class,
        CustomGarmentEntity::class,
        StyleRuleEntity::class,
        PlannedOutfitEntity::class,
        SuitcaseEntity::class,
        ChatMessageEntity::class,
        ImportBatchEntity::class,
        BatchDraftItemEntity::class
    ],
    version = 21,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    // DAOs
    abstract fun userDao(): UserDao
    abstract fun shirtDao(): ShirtDao
    abstract fun pantDao(): PantDao
    abstract fun tieDao(): TieDao
    abstract fun shoeDao(): ShoeDao
    abstract fun watchDao(): WatchDao
    abstract fun fragranceDao(): FragranceDao
    abstract fun jacketDao(): JacketDao
    abstract fun historyDao(): OutfitHistoryDao
    abstract fun bagDao(): BagDao
    abstract fun dressDao(): DressDao
    abstract fun skirtDao(): SkirtDao
    abstract fun customDao(): CustomCategoryDao
    abstract fun ruleDao(): StyleRuleDao
    abstract fun plannedOutfitDao(): PlannedOutfitDao
    abstract fun suitcaseDao(): SuitcaseDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun batchImportDao(): BatchImportDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // --- MIGRACIONES ROBUSTAS ---
        
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `outfit_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `userId` INTEGER NOT NULL, `dateString` TEXT NOT NULL, `shirtId` INTEGER, `pantId` INTEGER, `shoeId` INTEGER, `tieId` INTEGER, `watchId` INTEGER, `fragranceId` INTEGER, `summaryText` TEXT NOT NULL)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `bags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `code` TEXT NOT NULL, `brand` TEXT, `color` TEXT NOT NULL, `style` TEXT NOT NULL, `material` TEXT NOT NULL, `size` TEXT NOT NULL, `imageUrl` TEXT NOT NULL, `isAvailable` INTEGER NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE TABLE IF NOT EXISTS `dresses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `code` TEXT NOT NULL, `brand` TEXT, `color` TEXT NOT NULL, `pattern` TEXT NOT NULL, `length` TEXT NOT NULL, `sleeveStyle` TEXT NOT NULL, `material` TEXT NOT NULL, `imageUrl` TEXT NOT NULL, `laundryState` TEXT NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE TABLE IF NOT EXISTS `skirts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `code` TEXT NOT NULL, `brand` TEXT, `color` TEXT NOT NULL, `pattern` TEXT NOT NULL, `length` TEXT NOT NULL, `style` TEXT NOT NULL, `material` TEXT NOT NULL, `imageUrl` TEXT NOT NULL, `laundryState` TEXT NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `custom_categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `name` TEXT NOT NULL, `attributeNames` TEXT NOT NULL, `needsLaundry` INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE TABLE IF NOT EXISTS `custom_garments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category_id` INTEGER NOT NULL, `user_id` INTEGER NOT NULL, `imageUrl` TEXT NOT NULL, `laundryState` TEXT NOT NULL, `isAvailable` INTEGER NOT NULL, `attributeValues` TEXT NOT NULL, FOREIGN KEY(`category_id`) REFERENCES `custom_categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `style_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `isActive` INTEGER NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        val MIGRATION_5_11: Migration = object : Migration(5, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `shirts` ")
                db.execSQL("CREATE TABLE IF NOT EXISTS `shirts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `code` TEXT NOT NULL, `brand` TEXT NOT NULL, `subType` TEXT NOT NULL, `primaryColor` TEXT NOT NULL, `secondaryColor` TEXT, `pattern` TEXT NOT NULL, `sleeveLength` TEXT NOT NULL, `necklineStyle` TEXT NOT NULL, `material` TEXT NOT NULL, `formalityLevel` TEXT NOT NULL, `fit` TEXT NOT NULL, `imageUrl` TEXT NOT NULL, `laundryState` TEXT NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                
                db.execSQL("DROP TABLE IF EXISTS `pants` ")
                db.execSQL("CREATE TABLE IF NOT EXISTS `pants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `code` TEXT NOT NULL, `brand` TEXT, `subType` TEXT NOT NULL, `primaryColor` TEXT NOT NULL, `secondaryColor` TEXT, `material` TEXT NOT NULL, `lengthStyle` TEXT NOT NULL, `waistRise` TEXT NOT NULL, `fitStyle` TEXT NOT NULL, `formalityLevel` TEXT NOT NULL, `imageUrl` TEXT NOT NULL, `laundryState` TEXT NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                
                db.execSQL("DROP TABLE IF EXISTS `shoes` ")
                db.execSQL("CREATE TABLE IF NOT EXISTS `shoes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `code` TEXT NOT NULL, `brand` TEXT NOT NULL, `subType` TEXT NOT NULL, `style` TEXT NOT NULL, `color` TEXT NOT NULL, `secondaryColor` TEXT, `material` TEXT NOT NULL, `heelHeightStyle` TEXT NOT NULL, `toeStyle` TEXT NOT NULL, `closureType` TEXT NOT NULL, `formalityLevel` TEXT NOT NULL, `imageUrl` TEXT NOT NULL, `isAvailable` INTEGER NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        val MIGRATION_11_12: Migration = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `outfit_history` ADD COLUMN `jacketId` INTEGER")
                db.execSQL("ALTER TABLE `outfit_history` ADD COLUMN `bagId` INTEGER")
                db.execSQL("ALTER TABLE `outfit_history` ADD COLUMN `dressId` INTEGER")
                db.execSQL("ALTER TABLE `outfit_history` ADD COLUMN `skirtId` INTEGER")
                db.execSQL("ALTER TABLE `outfit_history` ADD COLUMN `customGarmentIds` TEXT")
            }
        }

        val MIGRATION_12_13: Migration = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `daily_outfits` ")
            }
        }

        val MIGRATION_13_14: Migration = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `users` ADD COLUMN `categoryDisplayMode` TEXT NOT NULL DEFAULT 'BOTH'")
            }
        }

        val MIGRATION_14_15: Migration = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `planned_outfits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `dateString` TEXT NOT NULL, `shirtId` INTEGER, `pantId` INTEGER, `shoeId` INTEGER, `tieId` INTEGER, `watchId` INTEGER, `fragranceId` INTEGER, `jacketId` INTEGER, `bagId` INTEGER, `dressId` INTEGER, `skirtId` INTEGER, `customGarmentIds` TEXT, `notes` TEXT, `isConfirmed` INTEGER NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        val MIGRATION_15_16: Migration = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `suitcases` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `tripName` TEXT NOT NULL, `startDate` TEXT NOT NULL, `endDate` TEXT NOT NULL, `suitcaseType` TEXT NOT NULL, `tripStyle` TEXT NOT NULL, `specialEvents` TEXT NOT NULL, `garmentIds` TEXT NOT NULL, `aiSuggestions` TEXT, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        val MIGRATION_16_17: Migration = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `suitcases` ADD COLUMN `missingSuggestions` TEXT")
                db.execSQL("ALTER TABLE `suitcases` ADD COLUMN `essentials` TEXT")
            }
        }

        val MIGRATION_17_18: Migration = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `suitcases` ADD COLUMN `isCompleted` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_18_19: Migration = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `chat_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `user_id` INTEGER NOT NULL, `text` TEXT NOT NULL, `isUser` INTEGER NOT NULL, `imageUri` TEXT, `timestamp` INTEGER NOT NULL, FOREIGN KEY(`user_id`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        val MIGRATION_19_20: Migration = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `suggestedGarmentIds` TEXT")
            }
        }

        val MIGRATION_20_21: Migration = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `import_batches` (`batchId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `userId` INTEGER NOT NULL, `category` TEXT NOT NULL, `status` TEXT NOT NULL, `totalCount` INTEGER NOT NULL, `processedCount` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `batch_draft_items` (`draftId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `batchId` INTEGER NOT NULL, `localImagePath` TEXT NOT NULL, `analysisJson` TEXT, `uncertainFieldsJson` TEXT, `doubtNote` TEXT, `status` TEXT NOT NULL)")
            }
        }

        val MIGRATION_9_11: Migration = object : Migration(9, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {}
        }

        val MIGRATION_10_11: Migration = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {}
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wardrobe_database"
                )
                .addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, 
                    MIGRATION_4_5, MIGRATION_5_11, MIGRATION_11_12, MIGRATION_12_13,
                    MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17,
                    MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21,
                    MIGRATION_9_11, MIGRATION_10_11
                )
                .build()
                INSTANCE = instance
                instance
            }
        }

        fun closeInstance() {
            INSTANCE?.close()
            INSTANCE = null
        }
    }
}
