package com.example.py_damb2026ii.network;

import androidx.annotation.NonNull;

/**
 * SucursalEntry
 * Objeto DTO que representa una sucursal de la empresa devuelta por la API Flask.
 */
public class SucursalEntry {
    public final int id; // ID de la sucursal
    public final String nombre; // Nombre comercial
    public final String direccion; // Dirección física
    public final double latitud; // Coordenada de latitud GPS
    public final double longitud; // Coordenada de longitud GPS
    public final Integer id_empresa; // ID de la empresa a la que pertenece

    public SucursalEntry(int id, String nombre, String direccion, double latitud, double longitud, Integer id_empresa) {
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
        // Formato mostrado dentro de los Spinners desplegables
        return nombre + " (" + direccion + ")";
    }
}
