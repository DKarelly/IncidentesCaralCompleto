package com.example.py_damb2026ii.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * AppDatabase
 * Base de datos SQLite local administrada mediante el ORM Room.
 * Implementa el patrón Singleton con sincronización para asegurar una única instancia activa.
 * Mantiene la caché offline de incidentes, historial de cambios, solicitudes pendientes y activos.
 */
@Database(
        entities = {
                IncidenteEntity.class,
                HistorialEntity.class,
                SolicitudPendienteEntity.class,
                ActivoIncidenteEntity.class
        },
        version = 3,
        exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase INSTANCE;

    public abstract IncidenteDAO incidenteDao();

    public abstract HistorialDAO historialDao();

    public abstract SolicitudPendienteDAO solicitudPendienteDao();

    public abstract ActivoIncidenteDAO activoIncidenteDao();

    // =====================================================
    // MIGRACIONES DE ESTRUCTURA DE LA BASE DE DATOS
    // =====================================================

    /** Migración V1 -> V2: Creación de la tabla de activos vinculados */
    private static final Migration MIGRATION_1_2 =
            new Migration(1, 2) {
                @Override
                public void migrate(@NonNull SupportSQLiteDatabase db) {
                    db.execSQL(
                            "CREATE TABLE IF NOT EXISTS " +
                                    "`activos_incidente_cache` (" +
                                    "`id_incidente` INTEGER NOT NULL, " +
                                    "`id_usuario_cache` TEXT NOT NULL, " +
                                    "`id_activo` INTEGER NOT NULL, " +
                                    "`nombre` TEXT, " +
                                    "`codigo_qr` TEXT, " +
                                    "`tipo` TEXT, " +
                                    "`estado` TEXT, " +
                                    "PRIMARY KEY(`id_incidente`, `id_usuario_cache`))"
                    );
                }
            };

    /** Migración V2 -> V3: Adición de la columna código de formato a la caché de incidentes */
    private static final Migration MIGRATION_2_3 =
            new Migration(2, 3) {
                @Override
                public void migrate(@NonNull SupportSQLiteDatabase db) {
                    db.execSQL(
                            "ALTER TABLE `incidentes_cache` " +
                                    "ADD COLUMN `codigo` TEXT"
                    );
                }
            };

    /**
     * Retorna la instancia Singleton de AppDatabase.
     */
    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    "incidentes_db"
                            )
                            .addMigrations(
                                    MIGRATION_1_2,
                                    MIGRATION_2_3
                            )
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
