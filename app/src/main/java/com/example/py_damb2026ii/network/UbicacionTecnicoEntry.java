package com.example.py_damb2026ii.network;

/**
 * UbicacionTecnicoEntry
 * Objeto DTO que representa la posición GPS en tiempo real de un técnico enviada al mapa.
 */
public class UbicacionTecnicoEntry {

    public int id_tecnico; // ID del usuario técnico
    public int id_incidente; // ID del incidente en atención
    public int id_sucursal; // ID de la sucursal de atención
    public String codigo_incidente; // Código amigable del incidente

    public String latitud; // Coordenada latitud en string
    public String longitud; // Coordenada longitud en string
    public String precision_m; // Margen de precisión del GPS en metros

    public String fecha_actualizacion; // Fecha/hora del envío

    public String tecnico; // Nombre visible del técnico
    public String incidente; // Título del incidente
    public String estado; // Estado del incidente
    public String sucursal; // Nombre de la sucursal
}
