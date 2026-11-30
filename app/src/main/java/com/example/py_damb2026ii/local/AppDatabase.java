package com.example.py_damb2026ii.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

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
        version = 2,
        exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase INSTANCE;

    public abstract IncidenteDAO incidenteDao();

    public abstract HistorialDAO historialDao();

    public abstract SolicitudPendienteDAO solicitudPendienteDao();

    public abstract ActivoIncidenteDAO activoIncidenteDao();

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
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
