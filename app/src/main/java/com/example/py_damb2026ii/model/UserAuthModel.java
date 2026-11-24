package com.example.py_damb2026ii.model;

/**
 * UserAuthModel
 * Modelo DTO que representa la estructura básica de autenticación del usuario.
 */
public class UserAuthModel {
    private int id; // ID del usuario
    private String username; // Nombre de usuario o correo
    private String rol; // Rol asignado
    private boolean activo; // Estado activo en el sistema

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getRol() { return rol; }
    public boolean isActivo() { return activo; }
}
