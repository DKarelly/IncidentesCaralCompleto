package com.example.py_damb2026ii.model;

/**
 * RptaInsertarUsuario
 * DTO de respuesta (Response) tras intentar crear un nuevo usuario.
 */
public class RptaInsertarUsuario {
    private int code; // Código de estado (1 = Éxito)
    private String msge; // Mensaje del servidor

    public int getCode() { return code; }
    public String getMsge() { return msge; }
}
