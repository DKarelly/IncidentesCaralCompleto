
package com.example.py_damb2026ii.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface ActivoIncidenteDAO {

    // Guardar o actualizar el activo
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void guardar(ActivoIncidenteEntity activo);

    // Obtener activo del incidente y usuario
    @Query("SELECT * FROM activos_incidente_cache " +
            "WHERE id_incidente = :idIncidente " +
            "AND id_usuario_cache = :idUsuario")
    ActivoIncidenteEntity obtener(
            int idIncidente,
            String idUsuario
    );

    // Eliminar asociación anterior
    @Query("DELETE FROM activos_incidente_cache " +
            "WHERE id_incidente = :idIncidente " +
            "AND id_usuario_cache = :idUsuario")
    void eliminar(
            int idIncidente,
            String idUsuario
    );

    // Limpiar los activos de un usuario
    @Query("DELETE FROM activos_incidente_cache " +
            "WHERE id_usuario_cache = :idUsuario")
    void eliminarPorUsuario(String idUsuario);
}
