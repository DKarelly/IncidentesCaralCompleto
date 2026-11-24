package com.example.py_damb2026ii.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;

/**
 * ActivoIncidenteEntity
 * Entidad de Room ("activos_incidente_cache") para almacenar la caché del activo tecnológico
 * (equipo, impresora, servidor, etc.) vinculado a un incidente específico.
 */
@Entity(
        tableName = "activos_incidente_cache",
        primaryKeys = {"id_incidente", "id_usuario_cache"}
)
public class ActivoIncidenteEntity {

    public int id_incidente; // ID del incidente al que pertenece el activo

    @NonNull
    public String id_usuario_cache = ""; // Usuario local en caché

    public int id_activo; // ID del activo en el backend
    public String nombre; // Nombre del equipo
    public String codigo_qr; // Código QR escaneado
    public String tipo; // Tipo de activo (Servidor, Laptop, Impresora)
    public String estado; // Estado operativo del activo
}
