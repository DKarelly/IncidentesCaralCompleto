package com.example.py_damb2026ii.network;

/**
 * IncidentEntry
 * Objeto DTO que representa la estructura JSON de un incidente devuelta por la API Flask.
 */
public class IncidentEntry {
    public int id; // ID único del incidente
    public String codigo; // Código amigable (ej. INC-001)
    public String titulo; // Título o asunto
    public String descripcion; // Descripción del problema
    public String categoria; // Categoría (Red, Hardware, Software, Impresora, Acceso, Otro)
    public String prioridad; // Prioridad (Alta, Media, Baja)
    public String estado; // Estado (Abierto, En proceso, Resuelto, Cerrado)
    public int id_sucursal; // ID de la sucursal
    public String fecha_registro; // Fecha de creación

    // Campos extendidos devueltos para el perfil de Administrador
    public String tecnico; // Nombre del técnico asignado
    public String solicitante; // Nombre del usuario solicitante
    public String sucursal; // Nombre de la sucursal
}
