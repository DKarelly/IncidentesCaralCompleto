package com.example.py_damb2026ii.model;

/**
 * RequInsertarUsuario
 * DTO de solicitud (Request) para registrar un nuevo colaborador/usuario en el sistema.
 */
public class RequInsertarUsuario {
    private String nombre; // Nombre completo
    private String correo; // Correo electrónico de ingreso
    private String password; // Contraseña asignada
    private String rol; // Rol (Administrador, Técnico, Solicitante)
    private int id_sucursal; // ID de la sucursal asignada

    public void setNombre(String nombre) { this.nombre = nombre; }
    public void setCorreo(String correo) { this.correo = correo; }
    public void setPassword(String password) { this.password = password; }
    public void setRol(String rol) { this.rol = rol; }
    public void setId_sucursal(int id_sucursal) { this.id_sucursal = id_sucursal; }
}
