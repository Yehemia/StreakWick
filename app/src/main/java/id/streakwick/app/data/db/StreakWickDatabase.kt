package id.streakwick.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import id.streakwick.app.data.db.dao.MessageTemplateDao
import id.streakwick.app.data.db.dao.RunLogDao
import id.streakwick.app.data.db.dao.TargetDao
import id.streakwick.app.data.db.entity.MessageTemplateEntity
import id.streakwick.app.data.db.entity.RunLogEntity
import id.streakwick.app.data.db.entity.RunLogItemEntity
import id.streakwick.app.data.db.entity.TargetEntity

@Database(
    entities = [
        TargetEntity::class,
        MessageTemplateEntity::class,
        RunLogEntity::class,
        RunLogItemEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class StreakWickDatabase : RoomDatabase() {
    abstract fun targetDao(): TargetDao
    abstract fun messageTemplateDao(): MessageTemplateDao
    abstract fun runLogDao(): RunLogDao

    companion object {
        private const val DATABASE_NAME = "streakwick.db"

        fun build(context: Context): StreakWickDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                StreakWickDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
