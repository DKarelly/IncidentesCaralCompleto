package com.example.py_damb2026ii.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

/**
 * ActivoIncidenteDAO
 * Interface DAO de Room para operaciones sobre la tabla activos_incidente_cache.
 */
@Dao
public interface ActivoIncidenteDAO {

    /** Guarda o reemplaza los datos del activo en caché. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void guardar(ActivoIncidenteEntity activo);

    /** Obtiene los datos del activo en caché vinculado a un incidente y usuario. */
    @Query("SELECT * FROM activos_incidente_cache " +
            "WHERE id_incidente = :idIncidente " +
            "AND id_usuario_cache = :idUsuario")
    ActivoIncidenteEntity obtener(
            int idIncidente,
            String idUsuario
    );

    /** Elimina la asociación del activo en caché para un incidente. */
    @Query("DELETE FROM activos_incidente_cache " +
            "WHERE id_incidente = :idIncidente " +
            "AND id_usuario_cache = :idUsuario")
    void eliminar(
            int idIncidente,
            String idUsuario
    );

    /** Limpia los activos almacenados en caché para un usuario. */
    @Query("DELETE FROM activos_incidente_cache " +
            "WHERE id_usuario_cache = :idUsuario")
    void eliminarPorUsuario(String idUsuario);
}
