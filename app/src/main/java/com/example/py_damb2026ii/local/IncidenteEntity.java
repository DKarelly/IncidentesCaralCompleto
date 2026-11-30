package com.example.py_damb2026ii.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * IncidenteEntity
 * Entidad de base de datos Room ("incidentes_cache") que representa la caché local de incidentes.
 * Permite almacenar y consultar incidentes por usuario para su funcionamiento en modo offline.
 */
@Entity(tableName = "incidentes_cache")
public class IncidenteEntity {
    @PrimaryKey
    @NonNull
    public String id = ""; // UUID único del incidente devuelto por el servidor
    public String codigo; // Código amigable (ej. INC-XXXX)
    public String titulo; // Título o asunto del incidente
    public String descripcion; // Descripción detallada del problema
    public String categoria; // Categoría (Red, Hardware, Software, etc.)
    public String prioridad; // Prioridad (Alta, Media, Baja)
    public String estado; // Estado actual (Abierto, En proceso, Resuelto, Cerrado)
    public String id_sucursal; // UUID de la sucursal asignada
    public String fecha_registro; // Fecha de creación
    public String tecnico; // Nombre del técnico asignado
    public String solicitante; // Nombre del usuario solicitante
    public String sucursal; // Nombre de la sucursal
    public String id_usuario_cache; // Identificador del usuario local para asociar su caché
}
