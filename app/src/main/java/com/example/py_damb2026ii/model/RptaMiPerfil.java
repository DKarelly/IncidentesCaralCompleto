package com.example.py_damb2026ii.model;

/**
 * RptaMiPerfil
 * DTO de respuesta con la información completa del perfil del usuario autenticado.
 */
public class RptaMiPerfil {
    private int code;
    private Datos data;
    private String msge;

    public int getCode() { return code; }
    public Datos getData() { return data; }
    public String getMsge() { return msge; }

    public static class Datos {
        public int id;
        public String nombre;
        public String correo;
        public String rol;
        public Integer id_empresa;
        public Integer id_sucursal;
        public String empresa;
        public String sucursal;
        public String direccion_sucursal;
    }
}
