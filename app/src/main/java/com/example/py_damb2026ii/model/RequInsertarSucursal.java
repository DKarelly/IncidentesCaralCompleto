package com.example.py_damb2026ii.model;

/**
 * RequInsertarSucursal
 * Objeto DTO de solicitud (Request) para crear una nueva sucursal en la API Flask.
 */
public class RequInsertarSucursal {
    private String nombre; // Nombre comercial
    private String direccion; // Dirección física
    private double latitud; // Coordenada de latitud GPS
    private double longitud; // Coordenada de longitud GPS
    private Integer id_empresa; // ID de la empresa (nullable)

    public void setNombre(String nombre) { this.nombre = nombre; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public void setLatitud(double latitud) { this.latitud = latitud; }
    public void setLongitud(double longitud) { this.longitud = longitud; }
    public void setId_empresa(Integer id_empresa) { this.id_empresa = id_empresa; }
}
