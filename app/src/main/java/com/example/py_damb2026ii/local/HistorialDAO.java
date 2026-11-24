package com.example.py_damb2026ii.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

/**
 * HistorialDAO
 * Interface DAO de Room para operaciones SQL sobre la tabla historial_cache.
 */
@Dao
public interface HistorialDAO {

    /** Inserta o reemplaza registros de historial en la caché local. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<HistorialEntity> historial);

    /** Obtiene el historial de cambios almacenado para un incidente y usuario específico. */
    @Query("SELECT * FROM historial_cache " +
            "WHERE id_incidente = :idIncidente " +
            "AND id_usuario_cache = :idUsuarioCache " +
            "ORDER BY id ASC")
    List<HistorialEntity> getHistorialPorIncidente(
            int idIncidente,
            String idUsuarioCache
    );

    /** Elimina la traza de historial en caché para un incidente específico de un usuario. */
    @Query("DELETE FROM historial_cache " +
            "WHERE id_incidente = :idIncidente " +
            "AND id_usuario_cache = :idUsuarioCache")
    void deleteByIncidenteUsuario(
            int idIncidente,
            String idUsuarioCache
    );

    /** Elimina el historial en caché asociado a un usuario. */
    @Query("DELETE FROM historial_cache " +
            "WHERE id_usuario_cache = :idUsuarioCache")
    void deleteByUsuario(String idUsuarioCache);

    /** Limpia completamente la tabla de historial en caché. */
    @Query("DELETE FROM historial_cache")
    void deleteAll();
}
