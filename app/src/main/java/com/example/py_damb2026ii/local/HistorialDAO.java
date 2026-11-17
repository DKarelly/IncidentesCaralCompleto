
package com.example.py_damb2026ii.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface HistorialDAO {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<HistorialEntity> historial);

    // Obtener historial del incidente y usuario autenticado
    @Query("SELECT * FROM historial_cache " +
            "WHERE id_incidente = :idIncidente " +
            "AND id_usuario_cache = :idUsuarioCache " +
            "ORDER BY id ASC")
    List<HistorialEntity> getHistorialPorIncidente(
            int idIncidente,
            String idUsuarioCache
    );

    // Eliminar versión antigua antes de actualizar
    @Query("DELETE FROM historial_cache " +
            "WHERE id_incidente = :idIncidente " +
            "AND id_usuario_cache = :idUsuarioCache")
    void deleteByIncidenteUsuario(
            int idIncidente,
            String idUsuarioCache
    );

    @Query("DELETE FROM historial_cache " +
            "WHERE id_usuario_cache = :idUsuarioCache")
    void deleteByUsuario(String idUsuarioCache);

    @Query("DELETE FROM historial_cache")
    void deleteAll();
}
