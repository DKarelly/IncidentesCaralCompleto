package com.example.py_damb2026ii.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

/**
 * IncidenteDAO
 * Objeto de Acceso a Datos (DAO) de Room para gestionar operaciones SQL sobre la tabla incidentes_cache.
 */
@Dao
public interface IncidenteDAO {
    /** Inserta o reemplaza una lista de incidentes en la caché local. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<IncidenteEntity> incidentes);

    /** Obtiene todos los incidentes almacenados en caché para el usuario especificado. */
    @Query("SELECT * FROM incidentes_cache WHERE id_usuario_cache = :idUsuarioCache ORDER BY fecha_registro DESC")
    List<IncidenteEntity> getIncidentesPorUsuario(String idUsuarioCache);

    /** Elimina la caché de incidentes del usuario indicado. */
    @Query("DELETE FROM incidentes_cache WHERE id_usuario_cache = :idUsuarioCache")
    void deleteByUsuario(String idUsuarioCache);

    /** Limpia completamente la tabla de caché de incidentes. */
    @Query("DELETE FROM incidentes_cache")
    void deleteAll();
}
