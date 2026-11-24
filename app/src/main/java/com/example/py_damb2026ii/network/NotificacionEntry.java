package com.example.py_damb2026ii.network;

/**
 * NotificacionEntry
 * Objeto DTO que representa una notificación o alerta individual devuelta por la API Flask.
 */
public class NotificacionEntry {

    private int id; // ID único de la notificación
    private int id_incidente; // ID del incidente asociado
    private String tipo; // Tipo de aviso (ASIGNACION, ESTADO, PRIORIDAD, etc.)
    private String titulo; // Título del mensaje
    private String mensaje; // Cuerpo o contenido de la alerta
    private int leida; // Estado de lectura (1 = Leída, 0 = Pendiente)
    private String codigo_incidente; // Código amigable del incidente
    private String fecha; // Timestamp de emisión

    public int getId() { return id; }
    public int getIdIncidente() { return id_incidente; }
    public String getTipo() { return tipo; }
    public String getTitulo() { return titulo; }
    public String getMensaje() { return mensaje; }
    public String getCodigoIncidente() { return codigo_incidente; }
    public int getLeida() { return leida; }
    public String getFecha() { return fecha; }
}
