package com.example.py_damb2026ii.model;

/**
 * RptaContadorNotificaciones
 * DTO de respuesta para obtener el número de alertas no leídas del usuario.
 */
public class RptaContadorNotificaciones {
    private int code;
    private Datos data;
    private String msge;

    public int getCode() { return code; }
    public Datos getData() { return data; }
    public String getMsge() { return msge; }

    public static class Datos {
        private int pendientes; // Cantidad de alertas sin leer
        public int getPendientes() { return pendientes; }
    }
}
