package com.example.py_damb2026ii.network;

/**
 * IncidentEntry
 * Objeto DTO que representa la estructura de un incidente en la app.
 */
public class IncidentEntry {
    public String id; // UUID del incidente
    public String codigo; // Código amigable (ej. INC-XXXXXXXX)
    public String titulo; // Título o asunto
    public String descripcion; // Descripción del problema
    public String categoria; // Categoría
    public String prioridad; // Prioridad (Alta, Media, Baja)
    public String estado; // Estado
    public String id_sucursal; // UUID de la sucursal
    public String fecha_registro; // Fecha de creación

    // Campos extendidos
    public String tecnico; // Nombre del técnico asignado
    public String solicitante; // Nombre del usuario solicitante
    public String sucursal; // Nombre de la sucursal
    public boolean isPending = false; // Bandera para solicitudes pendientes offline
}
