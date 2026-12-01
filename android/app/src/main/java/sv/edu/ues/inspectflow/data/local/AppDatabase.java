package sv.edu.ues.inspectflow.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import sv.edu.ues.inspectflow.data.local.dao.AnswerDao;
import sv.edu.ues.inspectflow.data.local.dao.CategoryDao;
import sv.edu.ues.inspectflow.data.local.dao.IncidentDao;
import sv.edu.ues.inspectflow.data.local.dao.InspectionDao;
import sv.edu.ues.inspectflow.data.local.dao.LocationDao;
import sv.edu.ues.inspectflow.data.local.dao.QuestionDao;
import sv.edu.ues.inspectflow.data.local.dao.SyncDao;
import sv.edu.ues.inspectflow.data.local.dao.TemplateDao;
import sv.edu.ues.inspectflow.data.local.dao.UserDao;
import sv.edu.ues.inspectflow.data.local.entity.AnswerEntity;
import sv.edu.ues.inspectflow.data.local.entity.CategoryEntity;
import sv.edu.ues.inspectflow.data.local.entity.IncidentEntity;
import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;
import sv.edu.ues.inspectflow.data.local.entity.QuestionEntity;
import sv.edu.ues.inspectflow.data.local.entity.SyncLogEntity;
import sv.edu.ues.inspectflow.data.local.entity.TemplateEntity;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;

/** Base de datos local (SQLite mediante Room). */
@Database(entities = {
        UserEntity.class,
        CategoryEntity.class,
        LocationEntity.class,
        TemplateEntity.class,
        QuestionEntity.class,
        InspectionEntity.class,
        AnswerEntity.class,
        IncidentEntity.class,
        SyncLogEntity.class
}, version = 2, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

    private static final String NAME = "inspectflow.db";
    private static volatile AppDatabase instance;

    /**
     * v1 → v2: punto en el mapa y punto de referencia de las ubicaciones (Google Maps).
     * Solo agrega columnas: los datos locales y los cambios pendientes se conservan.
     */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE locations ADD COLUMN reference TEXT");
            db.execSQL("ALTER TABLE locations ADD COLUMN latitude REAL");
            db.execSQL("ALTER TABLE locations ADD COLUMN longitude REAL");
        }
    };

    public abstract UserDao userDao();

    public abstract CategoryDao categoryDao();

    public abstract LocationDao locationDao();

    public abstract TemplateDao templateDao();

    public abstract QuestionDao questionDao();

    public abstract InspectionDao inspectionDao();

    public abstract AnswerDao answerDao();

    public abstract IncidentDao incidentDao();

    public abstract SyncDao syncDao();

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(), AppDatabase.class, NAME)
                            .addMigrations(MIGRATION_1_2)
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return instance;
    }
}
