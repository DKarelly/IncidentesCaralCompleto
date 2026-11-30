package com.example.py_damb2026ii.network;

import androidx.annotation.NonNull;

/**
 * SucursalEntry
 * Objeto DTO que representa una sucursal de la empresa.
 */
public class SucursalEntry {
    public final String id; // UUID
    public final String nombre; // Nombre comercial
    public final String direccion; // Dirección física
    public final double latitud; // Coordenada de latitud GPS
    public final double longitud; // Coordenada de longitud GPS
    public final String id_empresa; // ID de la empresa

    public SucursalEntry(String id, String nombre, String direccion, double latitud, double longitud, String id_empresa) {
        this.id = id;
        this.nombre = nombre;
        this.direccion = direccion;
        this.latitud = latitud;
        this.longitud = longitud;
        this.id_empresa = id_empresa;
    }

    @NonNull
    @Override
    public String toString() {
        return nombre + " (" + (direccion != null ? direccion : "") + ")";
    }
}
