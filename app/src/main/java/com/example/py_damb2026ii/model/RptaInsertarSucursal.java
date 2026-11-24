package com.example.py_damb2026ii.model;

/**
 * RptaInsertarSucursal
 * Objeto DTO de respuesta (Response) tras intentar registrar una nueva sucursal.
 */
public class RptaInsertarSucursal {
    private int code; // Código de respuesta (1 = Éxito)
    private String msge; // Mensaje del servidor

    public int getCode() { return code; }
    public String getMsge() { return msge; }
}
