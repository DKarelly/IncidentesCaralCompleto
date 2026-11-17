
package com.example.py_damb2026ii.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;

@Entity(
        tableName = "activos_incidente_cache",
        primaryKeys = {"id_incidente", "id_usuario_cache"}
)
public class ActivoIncidenteEntity {

    public int id_incidente;

    @NonNull
    public String id_usuario_cache = "";

    public int id_activo;

    public String nombre;
    public String codigo_qr;
    public String tipo;
    public String estado;
}
