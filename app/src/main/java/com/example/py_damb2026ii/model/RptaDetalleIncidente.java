package com.example.py_damb2026ii.model;

import java.util.List;

/**
 * RptaDetalleIncidente
 * Objeto DTO completo que contiene el detalle de un incidente, su activo vinculado,
 * las fotografías adjuntas y el historial de cambios de estado.
 */
public class RptaDetalleIncidente {

    private int code; // Código de estado de la respuesta
    private Datos data; // Contenedor con la información estructurada
    private String msge; // Mensaje del servidor

    public int getCode() { return code; }
    public Datos getData() { return data; }
    public String getMsge() { return msge; }

    /** Objeto contenedor de información del incidente. */
    public static class Datos {
        public Incidente incidente;
        public List<CambioEstado> historial;
        public List<Foto> fotos;
    }

    /** Datos de cada fotografía adjunta al incidente. */
    public static class Foto {
        public int id;
        public String ruta_archivo;
        public String fecha_subida;
    }

    /** Información detallada del incidente y su activo vinculado. */
    public static class Incidente {
        public int id;
        public String titulo;
        public String descripcion;
        public String categoria;
        public String prioridad;
        public String estado;
        public String sucursal;
        public String codigo;
        public String sucursal_direccion;
        public Double sucursal_latitud;
        public Double sucursal_longitud;

        public String solicitante;
        public String tecnico;
        public String fecha_registro;
        public Integer id_activo;
        public Integer id_tecnico;

        public String activo_nombre;
        public String activo_codigo_qr;
        public String activo_tipo;
        public String activo_estado;
    }

    /** Registro de cada modificación o cambio de estado realizado sobre el incidente. */
    public static class CambioEstado {
        public String estado_anterior;
        public String estado_nuevo;
        public String comentario;
        public String usuario;
        public String fecha_cambio;
    }
}
