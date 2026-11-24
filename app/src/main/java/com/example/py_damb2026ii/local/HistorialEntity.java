package com.example.py_damb2026ii.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * HistorialEntity
 * Entidad de Room ("historial_cache") que guarda en caché el historial de cambios de estado de un incidente.
 */
@Entity(tableName = "historial_cache")
public class HistorialEntity {
    @PrimaryKey(autoGenerate = true)
    public int id; // Autoincremental interno de Room
    public int id_incidente; // ID del incidente al que pertenece la traza de cambio
    public String estado_anterior; // Estado previo del incidente
    public String estado_nuevo; // Nuevo estado asignado
    public String comentario; // Comentario u observación ingresada
    public String usuario; // Nombre del usuario que realizó la modificación
    public String fecha_cambio; // Timestamp o fecha de la modificación
    public String id_usuario_cache; // Identificador del usuario local
}
