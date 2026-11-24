package com.example.py_damb2026ii.model;

/**
 * RequInsertarIncidente
 * Objeto DTO de solicitud (Request) para el registro de un nuevo incidente en la API Flask.
 */
public class RequInsertarIncidente {
    private String titulo; // Título del incidente
    private String descripcion; // Descripción detallada
    private String categoria; // Categoría (Red, Hardware, Software, etc.)
    private String prioridad; // Prioridad (Alta, Media, Baja)
    private int id_sucursal; // ID de la sucursal
    private Integer id_activo; // ID del activo vinculado (nullable)

    public void setTitulo(String titulo) { this.titulo = titulo; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public void setCategoria(String categoria) { this.categoria = categoria; }
    public void setPrioridad(String prioridad) { this.prioridad = prioridad; }
    public void setId_sucursal(int id_sucursal) { this.id_sucursal = id_sucursal; }
    public void setId_activo(Integer id_activo) { this.id_activo = id_activo; }
}
