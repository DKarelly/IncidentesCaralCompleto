package com.example.py_damb2026ii.model;

import java.util.List;

public class RptaObtenerUsuarios {
    private int code;
    private List<Usuario> data;
    private String msge;

    public int getCode() { return code; }
    public List<Usuario> getData() { return data; }
    public String getMsge() { return msge; }

    public static class Usuario {
        private Object id;
        private String nombre;
        private String correo;
        private String rol;
        private Object activo;
        private Object id_sucursal;
        private String nombre_sucursal;

        public Object getId() { return id; }
        public String getNombre() { return nombre; }
        public String getCorreo() { return correo; }
        public String getRol() { return rol; }
        public Object getIdSucursal() { return id_sucursal; }
        public String getNombreSucursal() { return nombre_sucursal; }

        public void setId(Object id) { this.id = id; }
        public void setNombre(String nombre) { this.nombre = nombre; }
        public void setCorreo(String correo) { this.correo = correo; }
        public void setRol(String rol) { this.rol = rol; }
        public void setActivo(boolean activo) { this.activo = activo; }
        public void setNombreSucursal(String nombreSucursal) { this.nombre_sucursal = nombreSucursal; }

        public boolean isActivo() {
            if (activo instanceof Boolean) return (Boolean) activo;
            if (activo instanceof Number) return ((Number) activo).intValue() == 1;
            return activo != null && ("1".equals(String.valueOf(activo)) || "true".equalsIgnoreCase(String.valueOf(activo)));
        }
    }
}
