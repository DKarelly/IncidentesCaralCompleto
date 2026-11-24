package com.example.py_damb2026ii.model;

/**
 * RptaObtenerActivoQR
 * DTO de respuesta tras consultar un activo tecnológico mediante el código QR escaneado.
 */
public class RptaObtenerActivoQR {
    private int code; // Código de estado (1 = Éxito)
    private String msge; // Mensaje del servidor
    private ActivoQR data; // Datos del activo encontrado

    /** Estructura del activo devuelto. */
    public static class ActivoQR {
        public int id;
        public String codigo_qr;
        public String nombre;
        public String tipo;
        public String estado;
        public int id_sucursal;
        public String nombre_sucursal;
    }

    public int getCode() { return code; }
    public String getMsge() { return msge; }
    public ActivoQR getData() { return data; }
}
