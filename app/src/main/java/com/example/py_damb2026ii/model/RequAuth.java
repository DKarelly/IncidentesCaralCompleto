package com.example.py_damb2026ii.model;

/**
 * RequAuth
 * Objeto DTO de solicitud (Request) para el endpoint /auth de inicio de sesión.
 */
public class RequAuth {
    private String username; // Correo o usuario de ingreso
    private String password; // Contraseña plana para autenticación

    public void setUsername(String username) {
        this.username = username;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
