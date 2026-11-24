package com.example.py_damb2026ii.model;

import com.example.py_damb2026ii.network.NotificacionEntry;
import java.util.List;

/**
 * RptaObtenerNotificaciones
 * DTO de respuesta que contiene la lista completa de alertas del usuario.
 */
public class RptaObtenerNotificaciones {
    private int code;
    private Datos data;
    private String msge;

    public int getCode() { return code; }
    public Datos getData() { return data; }
    public String getMsge() { return msge; }

    public static class Datos {
        private List<NotificacionEntry> notificaciones;
        private int pendientes;

        public List<NotificacionEntry> getNotificaciones() { return notificaciones; }
        public int getPendientes() { return pendientes; }
    }
}
