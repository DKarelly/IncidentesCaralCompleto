package com.example.py_damb2026ii.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

/**
 * SolicitudPendienteDAO
 * Interface DAO de Room para administrar la tabla de solicitudes_pendientes creadas offline.
 */
@Dao
public interface SolicitudPendienteDAO {
    /** Inserta o reemplaza una solicitud pendiente registrada offline. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(SolicitudPendienteEntity solicitud);

    /** Obtiene todas las solicitudes pendientes ordenadas por fecha para el usuario especificado. */
    @Query("SELECT * FROM solicitudes_pendientes WHERE id_usuario = :idUsuario ORDER BY id ASC")
    List<SolicitudPendienteEntity> getPendientesPorUsuario(String idUsuario);

    /** Actualiza el estado de una solicitud pendiente ("Pendiente", "Enviando", "Error"). */
    @Query("UPDATE solicitudes_pendientes SET estado = :estado WHERE id = :id")
    void actualizarEstado(int id, String estado);

    /** Resetea solicitudes atascadas en estado "Enviando" devolviéndolas a "Pendiente". */
    @Query("UPDATE solicitudes_pendientes SET estado = 'Pendiente' WHERE estado = 'Enviando'")
    void resetearEnviando();

    /** Elimina una solicitud pendiente de Room una vez enviada exitosamente al servidor. */
    @Query("DELETE FROM solicitudes_pendientes WHERE id = :id")
    void deleteById(int id);

    /** Elimina todas las solicitudes pendientes de un usuario específico. */
    @Query("DELETE FROM solicitudes_pendientes WHERE id_usuario = :idUsuario")
    void deleteByUsuario(String idUsuario);
}
