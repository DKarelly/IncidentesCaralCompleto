package com.example.py_damb2026ii.network;

/**
 * NotificacionEntry
 * Objeto DTO que representa una notificación o alerta individual.
 */
public class NotificacionEntry {

    private String id; // UUID
    private String incidente_id; // UUID
    private String titulo;
    private String mensaje;
    private boolean leido;
    private String creada_en;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getIdIncidente() { return incidente_id; }
    public void setIdIncidente(String incidente_id) { this.incidente_id = incidente_id; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getMensaje() { return mensaje; }
    public void setMensaje(String mensaje) { this.mensaje = mensaje; }
    public boolean isLeido() { return leido; }
    public int getLeida() { return leido ? 1 : 0; }
    public void setLeido(boolean leido) { this.leido = leido; }
    public void setLeido(int leido) { this.leido = (leido == 1); }
    public String getFecha() { return creada_en; }
    public void setFecha(String creada_en) { this.creada_en = creada_en; }
    public String getTipo() { return "AVISO"; }
    public String getCodigoIncidente() {
        if (incidente_id != null && incidente_id.length() >= 8) {
            return "INC-" + incidente_id.substring(0, 8).toUpperCase();
        } else if (incidente_id != null) {
            return "INC-" + incidente_id.toUpperCase();
        }
        return "";
    }
}
