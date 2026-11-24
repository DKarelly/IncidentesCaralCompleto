package com.example.py_damb2026ii.model;

import com.example.py_damb2026ii.network.UbicacionTecnicoEntry;
import java.util.List;

/**
 * RptaObtenerUbicacionesTecnicos
 * DTO de respuesta que contiene la lista de ubicaciones GPS activas de los técnicos para el mapa.
 */
public class RptaObtenerUbicacionesTecnicos {
    private int code;
    private List<UbicacionTecnicoEntry> data;
    private String msge;

    public int getCode() { return code; }
    public List<UbicacionTecnicoEntry> getData() { return data; }
    public String getMsge() { return msge; }
}
