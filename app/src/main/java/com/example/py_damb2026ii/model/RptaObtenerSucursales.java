package com.example.py_damb2026ii.model;

import com.example.py_damb2026ii.network.SucursalEntry;
import java.util.List;

/**
 * RptaObtenerSucursales
 * DTO de respuesta que contiene el listado de sucursales devuelto por la API Flask.
 */
public class RptaObtenerSucursales {
    private int code; // Código de estado (1 = Éxito)
    private List<SucursalEntry> data; // Lista de sucursales
    private String msge; // Mensaje del servidor

    public int getCode() { return code; }
    public List<SucursalEntry> getData() { return data; }
    public String getMsge() { return msge; }
}
