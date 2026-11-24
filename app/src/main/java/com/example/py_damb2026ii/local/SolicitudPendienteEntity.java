package com.example.py_damb2026ii.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * SolicitudPendienteEntity
 * Entidad de Room ("solicitudes_pendientes") que representa una solicitud de incidente creada sin conexión.
 * Almacena datos del formulario, rutas locales de fotografías y códigos QR para su posterior sincronización.
 */
@Entity(tableName = "solicitudes_pendientes")
public class SolicitudPendienteEntity {
    @PrimaryKey(autoGenerate = true)
    public int id; // ID autoincremental de la solicitud pendiente
    public String titulo; // Título del incidente
    public String descripcion; // Descripción detallada
    public String categoria; // Categoría del problema
    public String prioridad; // Prioridad (Alta, Media, Baja)
    public int id_sucursal; // ID de la sucursal asignada
    public Integer id_activo; // ID del activo (nullable)
    public String codigo_qr_activo; // Código QR del activo escaneado offline (nullable)
    public String ruta_foto1; // Ruta local del archivo de foto 1 almacenada en disco (nullable)
    public String ruta_foto2; // Ruta local del archivo de foto 2 almacenada en disco (nullable)
    public String id_usuario; // Nombre o ID del usuario que creó la solicitud
    public String fecha_creacion; // Fecha/hora de creación local
    public String estado; // Estado de la solicitud ("Pendiente", "Enviando", "Error: ...")
}
