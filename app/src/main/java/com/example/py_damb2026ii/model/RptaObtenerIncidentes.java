package com.example.py_damb2026ii.model;

import com.example.py_damb2026ii.network.IncidentEntry;
import java.util.List;

/**
 * RptaObtenerIncidentes
 * Objeto DTO de respuesta (Response) que contiene el listado de incidentes devuelto por la API Flask.
 */
public class RptaObtenerIncidentes {
    private int code; // Código de estado (1 = Éxito)
    private List<IncidentEntry> data; // Lista de incidentes devueltos
    private String msge; // Mensaje del servidor

    public int getCode() { return code; }
    public List<IncidentEntry> getData() { return data; }
    public String getMsge() { return msge; }
}
