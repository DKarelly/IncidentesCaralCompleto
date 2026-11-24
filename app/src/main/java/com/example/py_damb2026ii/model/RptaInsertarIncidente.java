package com.example.py_damb2026ii.model;

/**
 * RptaInsertarIncidente
 * Objeto DTO de respuesta genérica (Response) devuelto por la API Flask.
 * Utilizado para validar el éxito (code == 1) de operaciones de inserción, actualización o borrado.
 */
public class RptaInsertarIncidente {
    private int code; // Código de respuesta (1 = Éxito, 0 o negativo = Error)
    private String msge; // Mensaje informativo o descripción de error devuelto por la API

    public int getCode() { return code; }
    public String getMsge() { return msge; }
}
