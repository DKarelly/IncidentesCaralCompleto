package com.example.py_damb2026ii.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.py_damb2026ii.network.SupabaseClientProvider
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration

@Serializable
data class IncidenteDto(
    val id: String,
    @SerialName("empresa_id") val empresaId: String? = null,
    @SerialName("sucursal_id") val sucursalId: String? = null,
    @SerialName("sucursal_nombre") val sucursalNombre: String? = null,
    @SerialName("activo_id") val activoId: String? = null,
    @SerialName("activo_nombre") val activoNombre: String? = null,
    @SerialName("activo_codigo_qr") val activoCodigoQr: String? = null,
    @SerialName("solicitante_id") val solicitanteId: String? = null,
    @SerialName("solicitante_nombre") val solicitanteNombre: String? = null,
    @SerialName("tecnico_id") val tecnicoId: String? = null,
    @SerialName("tecnico_nombre") val tecnicoNombre: String? = null,
    val titulo: String,
    val descripcion: String,
    val categoria: String,
    val prioridad: String,
    val estado: String,
    @SerialName("fecha_registro") val fechaRegistro: String,
    @SerialName("fecha_resolucion") val fechaResolucion: String? = null
) {
    val codigo: String
        get() = "INC-" + id.take(8).uppercase()
}

@Serializable
data class FotoDto(
    val id: String,
    @SerialName("ruta_archivo") val rutaArchivo: String,
    @SerialName("subido_por") val subidoPor: String? = null,
    @SerialName("subido_por_nombre") val subidoPorNombre: String? = null,
    @SerialName("creado_en") val creadoEn: String
)

@Serializable
data class HistorialDto(
    val id: String,
    @SerialName("estado_anterior") val estadoAnterior: String? = null,
    @SerialName("estado_nuevo") val estadoNuevo: String,
    val comentario: String? = null,
    @SerialName("usuario_id") val usuarioId: String? = null,
    @SerialName("usuario_nombre") val usuarioNombre: String? = null,
    @SerialName("creado_en") val creadoEn: String
)

@Serializable
data class IncidenteDetalleDto(
    val id: String,
    @SerialName("empresa_id") val empresaId: String? = null,
    @SerialName("sucursal_id") val sucursalId: String? = null,
    @SerialName("sucursal_nombre") val sucursalNombre: String? = null,
    @SerialName("activo_id") val activoId: String? = null,
    @SerialName("activo_nombre") val activoNombre: String? = null,
    @SerialName("activo_codigo_qr") val activoCodigoQr: String? = null,
    @SerialName("solicitante_id") val solicitanteId: String? = null,
    @SerialName("solicitante_nombre") val solicitanteNombre: String? = null,
    @SerialName("tecnico_id") val tecnicoId: String? = null,
    @SerialName("tecnico_nombre") val tecnicoNombre: String? = null,
    val titulo: String,
    val descripcion: String,
    val categoria: String,
    val prioridad: String,
    val estado: String,
    @SerialName("fecha_registro") val fechaRegistro: String,
    @SerialName("fecha_resolucion") val fechaResolucion: String? = null,
    val fotos: List<FotoDto> = emptyList(),
    val historial: List<HistorialDto> = emptyList()
) {
    val codigo: String
        get() = "INC-" + id.take(8).uppercase()
}

@Serializable
data class UsuarioDto(
    val id: String,
    val nombre: String,
    val correo: String,
    val rol: String,
    val activo: Boolean
)

@Serializable
data class ActivoDto(
    val id: String,
    @SerialName("empresa_id") val empresaId: String,
    @SerialName("sucursal_id") val sucursalId: String,
    val nombre: String,
    @SerialName("codigo_qr") val codigoQr: String,
    val tipo: String,
    val estado: String
)

@Serializable
data class SucursalDto(
    val id: String,
    @SerialName("empresa_id") val empresaId: String,
    val nombre: String,
    val direccion: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val activo: Boolean = true
) {
    fun getIdStr(): String = id
    fun getNombreStr(): String = nombre
    fun getDireccionStr(): String = direccion ?: ""
    fun getLat(): Double = latitud ?: 0.0
    fun getLng(): Double = longitud ?: 0.0

    override fun toString(): String {
        return nombre + if (!direccion.isNullOrEmpty()) " ($direccion)" else ""
    }
}

@Serializable
data class UsuarioPerfilDto(
    val id: String,
    @SerialName("empresa_id") val empresaId: String? = null,
    @SerialName("sucursal_id") val sucursalId: String? = null,
    val nombre: String,
    val correo: String,
    val rol: String,
    val activo: Boolean
) {
    fun getIdStr(): String = id
    fun getNombreStr(): String = nombre
    fun getCorreoStr(): String = correo
    fun getRolStr(): String = rol
    fun isActivoBool(): Boolean = activo
}

@Serializable
data class UbicacionTecnicoDto(
    @SerialName("tecnico_nombre") val tecnicoNombre: String,
    @SerialName("incidente_titulo") val incidenteTitulo: String,
    @SerialName("sucursal_nombre") val sucursalNombre: String,
    val latitud: Double,
    val longitud: Double,
    @SerialName("precision_m") val precisionM: Double? = null,
    @SerialName("fecha_actualizacion") val fechaActualizacion: String
)

@Serializable
data class NotificacionDto(
    val id: String,
    @SerialName("empresa_id") val empresaId: String,
    @SerialName("incidente_id") val incidenteId: String,
    @SerialName("usuario_id") val usuarioId: String,
    val titulo: String,
    val mensaje: String,
    val leido: Boolean,
    @SerialName("creada_en") val creadaEn: String
) {
    fun getIdStr(): String = id
    fun getIncidenteIdStr(): String = incidenteId
    fun getTituloStr(): String = titulo
    fun getMensajeStr(): String = mensaje
    fun isLeidoBool(): Boolean = leido
    fun getCreadoEnStr(): String = creadaEn
}

@Serializable
data class PrioridadCountDto(
    val prioridad: String,
    val total: Int
)

@Serializable
data class EstadoCountDto(
    val estado: String,
    val total: Int
)

@Serializable
data class DiaCountDto(
    val fecha: String,
    val total: Int
)

@Serializable
data class EstadisticasAdminDto(
    @SerialName("total_incidentes_periodo") val totalIncidentesPeriodo: Int,
    @SerialName("total_resueltos_periodo") val totalResueltosPeriodo: Int,
    @SerialName("tiempo_promedio_resolucion_horas") val tiempoPromedioResolucionHoras: Double? = null,
    @SerialName("por_prioridad") val porPrioridad: List<PrioridadCountDto> = emptyList(),
    @SerialName("por_estado") val porEstado: List<EstadoCountDto> = emptyList(),
    @SerialName("resueltos_por_dia") val resueltosPorDia: List<DiaCountDto> = emptyList()
)

@Serializable
data class TecnicoRendimientoDto(
    val posicion: Int = 0,
    @SerialName("tecnico_id") val tecnicoId: String = "",
    val nombre: String = "",
    @SerialName("sucursal_nombre") val sucursalNombre: String? = null,
    val resueltos: Int = 0,
    val asignados: Int = 0,
    val pendientes: Int = 0,
    @SerialName("tiempo_promedio_horas") val tiempoPromedioHoras: Double? = null
)

@Serializable
data class RendimientoTecnicosResponseDto(
    @SerialName("total_tecnicos") val totalTecnicos: Int = 0,
    val top: List<TecnicoRendimientoDto> = emptyList(),
    val menor: List<TecnicoRendimientoDto> = emptyList()
)

@Serializable
data class SucursalReporteDto(
    @SerialName("sucursal_id") val sucursalId: String = "",
    @SerialName("sucursal_nombre") val sucursalNombre: String = "",
    val total: Int = 0,
    val resueltos: Int = 0,
    val pendientes: Int = 0,
    val abiertos: Int = 0,
    @SerialName("en_proceso") val enProceso: Int = 0,
    @SerialName("tiempo_promedio_horas") val tiempoPromedioHoras: Double? = null
)

@Serializable
data class CategoriaReporteDto(
    val categoria: String = "",
    val total: Int = 0,
    val resueltos: Int = 0,
    val pendientes: Int = 0
)

@Serializable
data class IncidenteReporteDto(
    val id: String = "",
    val titulo: String = "",
    val descripcion: String? = null,
    val categoria: String = "",
    val prioridad: String = "",
    val estado: String = "",
    @SerialName("fecha_registro") val fechaRegistro: String = "",
    @SerialName("fecha_resolucion") val fechaResolucion: String? = null,
    @SerialName("sucursal_id") val sucursalId: String = "",
    @SerialName("sucursal_nombre") val sucursalNombre: String = "",
    @SerialName("tecnico_id") val tecnicoId: String? = null,
    @SerialName("tecnico_nombre") val tecnicoNombre: String? = null,
    @SerialName("solicitante_id") val solicitanteId: String? = null,
    @SerialName("solicitante_nombre") val solicitanteNombre: String? = null,
    @SerialName("antiguedad_horas") val antiguedadHoras: Double? = null,
    @SerialName("tiempo_resolucion_horas") val tiempoResolucionHoras: Double? = null
) {
    val codigo: String
        get() = "INC-" + id.take(8).uppercase()
}

@Serializable
data class TiemposReporteDto(
    @SerialName("promedio_resolucion_horas") val promedioResolucionHoras: Double? = null,
    @SerialName("promedio_antiguedad_pendientes_horas") val promedioAntiguedadPendientesHoras: Double? = null
)

@Serializable
data class ReportesIncidentesResponseDto(
    @SerialName("por_sucursal") val porSucursal: List<SucursalReporteDto> = emptyList(),
    @SerialName("por_categoria") val porCategoria: List<CategoriaReporteDto> = emptyList(),
    val pendientes: List<IncidenteReporteDto> = emptyList(),
    val detalle: List<IncidenteReporteDto> = emptyList(),
    val tiempos: TiemposReporteDto? = null
)

@Serializable
data class AreaEmpresaDto(
    val id: String = "",
    @SerialName("empresa_id") val empresaId: String = "",
    val nombre: String = "",
    @SerialName("area_padre_id") val areaPadreId: String? = null,
    val activa: Boolean = true
) {
    override fun toString(): String = nombre
}

@Serializable
data class CategoriaEmpresaDto(
    val id: String = "",
    @SerialName("area_id") val areaId: String? = null,
    val nombre: String = "",
    val activa: Boolean = true
) {
    override fun toString(): String = nombre
}

@Serializable
data class MantenimientoDto(
    val id: String = "",
    @SerialName("empresa_id") val empresaId: String = "",
    @SerialName("sucursal_id") val sucursalId: String = "",
    @SerialName("activo_id") val activoId: String = "",
    @SerialName("tecnico_id") val tecnicoId: String? = null,
    val descripcion: String = "",
    val estado: String = "PENDIENTE",
    @SerialName("fecha_registro") val fechaRegistro: String = "",
    @SerialName("inicio_programado") val inicioProgramado: String? = null,
    @SerialName("fin_programado") val finProgramado: String? = null,
    @SerialName("sla_minutos") val slaMinutos: Int? = null,
    @SerialName("inicio_real") val inicioReal: String? = null,
    @SerialName("fin_real") val finReal: String? = null,
    @SerialName("detalle_cierre") val detalleCierre: String? = null
) {
    val codigo: String
        get() = "MANT-" + id.take(8).uppercase()
}

@Serializable
data class CrearIncidenteParams(
    @SerialName("p_empresa_id") val empresaId: String,
    @SerialName("p_sucursal_id") val sucursalId: String,
    @SerialName("p_area_id") val areaId: String,
    @SerialName("p_titulo") val titulo: String,
    @SerialName("p_descripcion") val descripcion: String,
    @SerialName("p_categoria") val categoria: String,
    @SerialName("p_categoria_detalle") val categoriaDetalle: String? = null,
    @SerialName("p_prioridad") val prioridad: String,
    @SerialName("p_activo_id") val activoId: String? = null
)

interface IncidentCallback {
    fun onSuccess(incidenteId: String)
    fun onError(message: String)
}

interface ResultCallback<T> {
    fun onSuccess(data: T)
    fun onError(message: String, authExpired: Boolean)
}

object SupabaseIncidentRepository {

    private const val TAG = "SupabaseIncidentRepo"

    fun listarIncidentes(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<IncidenteDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_v_incidentes"]
                    .select {
                        order("fecha_registro", Order.DESCENDING)
                    }
                    .decodeList<IncidenteDto>()

                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar incidentes"
                withContext(Dispatchers.Main) {
                    callback.onError(msg, authExpired)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error de red: ${e.message}", false)
                }
            }
        }
    }

    fun obtenerDetalle(incidenteId: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<IncidenteDetalleDto>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mapOf("p_incidente_id" to incidenteId)
                val result = postgrest.rpc("inc_obtener_incidente_detalle", params).decodeAs<IncidenteDetalleDto>()

                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al obtener detalle"
                withContext(Dispatchers.Main) {
                    callback.onError(msg, authExpired)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error de red: ${e.message}", false)
                }
            }
        }
    }

    fun cambiarEstado(incidenteId: String, estadoNuevo: String, comentario: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Unit>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mapOf(
                    "p_incidente_id" to incidenteId,
                    "p_estado_nuevo" to estadoNuevo,
                    "p_comentario" to comentario
                )
                postgrest.rpc("inc_cambiar_estado", params)
                withContext(Dispatchers.Main) {
                    callback.onSuccess(Unit)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al cambiar estado"
                withContext(Dispatchers.Main) {
                    callback.onError(msg, authExpired)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error de red: ${e.message}", false)
                }
            }
        }
    }

    fun asignarTecnico(incidenteId: String, tecnicoId: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Unit>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mapOf(
                    "p_incidente_id" to incidenteId,
                    "p_tecnico_id" to tecnicoId
                )
                postgrest.rpc("inc_asignar_tecnico", params)
                withContext(Dispatchers.Main) {
                    callback.onSuccess(Unit)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al asignar técnico"
                withContext(Dispatchers.Main) {
                    callback.onError(msg, authExpired)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error de red: ${e.message}", false)
                }
            }
        }
    }

    fun cambiarPrioridad(incidenteId: String, prioridad: String, comentario: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Unit>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mapOf(
                    "p_incidente_id" to incidenteId,
                    "p_prioridad" to prioridad,
                    "p_comentario" to comentario
                )
                postgrest.rpc("inc_cambiar_prioridad", params)
                withContext(Dispatchers.Main) {
                    callback.onSuccess(Unit)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al cambiar prioridad"
                withContext(Dispatchers.Main) {
                    callback.onError(msg, authExpired)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error de red: ${e.message}", false)
                }
            }
        }
    }

    fun listarTecnicos(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<UsuarioDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_usuarios"]
                    .select {
                        filter {
                            eq("rol", "TECNICO")
                            eq("activo", true)
                        }
                    }
                    .decodeList<UsuarioDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar técnicos"
                withContext(Dispatchers.Main) {
                    callback.onError(msg, authExpired)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error de red: ${e.message}", false)
                }
            }
        }
    }

    fun buscarActivoPorQr(codigoQr: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<ActivoDto?>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_activos_ti"]
                    .select {
                        filter {
                            eq("codigo_qr", codigoQr)
                        }
                    }
                    .decodeList<ActivoDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result.firstOrNull())
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al buscar activo"
                withContext(Dispatchers.Main) {
                    callback.onError(msg, authExpired)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error de red: ${e.message}", false)
                }
            }
        }
    }

    fun listarSucursales(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<SucursalDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_sucursales"].select().decodeList<SucursalDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar sucursales"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error al listar sucursales: ${e.message}", false) }
            }
        }
    }

    fun listarAreasEmpresa(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<AreaEmpresaDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["areas_empresa"].select {
                    filter { eq("activa", true) }
                }.decodeList<AreaEmpresaDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar áreas"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error al listar áreas: ${e.message}", false) }
            }
        }
    }

    fun listarCategoriasPorArea(areaId: String?, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<CategoriaEmpresaDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val query = if (!areaId.isNullOrEmpty()) {
                    postgrest["inc_categorias"].select {
                        filter {
                            eq("activa", true)
                            eq("area_id", areaId)
                        }
                    }
                } else {
                    postgrest["inc_categorias"].select {
                        filter { eq("activa", true) }
                    }
                }
                val result = query.decodeList<CategoriaEmpresaDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar categorías"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error al listar categorías: ${e.message}", false) }
            }
        }
    }

    fun insertarSucursal(context: Context, nombre: String, direccion: String?, latitud: Double?, longitud: Double?, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Unit>) {
        scope.launch(Dispatchers.IO) {
            try {
                val prefs = context.getSharedPreferences("USAT_SP", Context.MODE_PRIVATE)
                val empresaId = prefs.getString("USER_EMPRESA_ID", "")
                if (empresaId.isNullOrEmpty()) {
                    withContext(Dispatchers.Main) { callback.onError("No se encontró la empresa en la sesión.", false) }
                    return@launch
                }
                val postgrest = SupabaseClientProvider.client.postgrest
                val data = mapOf(
                    "empresa_id" to empresaId,
                    "nombre" to nombre,
                    "direccion" to direccion,
                    "latitud" to latitud,
                    "longitud" to longitud
                )
                postgrest["inc_sucursales"].insert(data)
                withContext(Dispatchers.Main) {
                    callback.onSuccess(Unit)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al insertar sucursal"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun eliminarSucursal(id: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Unit>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                postgrest["inc_sucursales"].delete {
                    filter { eq("id", id) }
                }
                withContext(Dispatchers.Main) {
                    callback.onSuccess(Unit)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al eliminar sucursal"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun listarUsuarios(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<UsuarioPerfilDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_usuarios"].select().decodeList<UsuarioPerfilDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar usuarios"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error al listar usuarios: ${e.message}", false) }
            }
        }
    }

    fun actualizarUsuario(usuarioId: String, nombre: String, rol: String, sucursalId: String?, activo: Boolean, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Unit>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mapOf(
                    "p_usuario_id" to usuarioId,
                    "p_nombre" to nombre,
                    "p_rol" to rol,
                    "p_sucursal_id" to sucursalId,
                    "p_activo" to activo
                )
                postgrest.rpc("inc_actualizar_usuario", params)
                withContext(Dispatchers.Main) {
                    callback.onSuccess(Unit)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al actualizar usuario"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun actualizarUbicacionTecnico(incidenteId: String, latitud: Double, longitud: Double, precisionM: Double?, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Unit>? = null) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mutableMapOf<String, Any>(
                    "p_incidente_id" to incidenteId,
                    "p_latitud" to latitud,
                    "p_longitud" to longitud
                )
                if (precisionM != null) {
                    params["p_precision_m"] = precisionM
                }
                postgrest.rpc("inc_actualizar_ubicacion_tecnico", params)
                withContext(Dispatchers.Main) {
                    callback?.onSuccess(Unit)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback?.onError("Error actualizando ubicación: ${e.message}", false)
                }
            }
        }
    }

    fun listarUbicacionesTecnicos(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<UbicacionTecnicoDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_v_ubicaciones_tecnicos"].select().decodeList<UbicacionTecnicoDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar ubicaciones"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun listarNotificaciones(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<NotificacionDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_notificaciones"]
                    .select {
                        order("creada_en", Order.DESCENDING)
                    }
                    .decodeList<NotificacionDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar notificaciones"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun contarNotificacionesPendientes(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Int>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_notificaciones"]
                    .select {
                        filter {
                            eq("leido", false)
                        }
                    }
                    .decodeList<NotificacionDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result.size)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(0)
                }
            }
        }
    }

    fun marcarTodasNotificacionesLeidas(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Int>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest.rpc("inc_marcar_notificaciones_leidas")
                val count = result.data.toIntOrNull() ?: 0
                withContext(Dispatchers.Main) {
                    callback.onSuccess(count)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al marcar notificaciones"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun marcarNotificacionLeida(notificacionId: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<Unit>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                postgrest["inc_notificaciones"].update({
                    set("leido", true)
                }) {
                    filter { eq("id", notificacionId) }
                }
                withContext(Dispatchers.Main) {
                    callback.onSuccess(Unit)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al marcar notificación"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun obtenerEstadisticasAdmin(
        fechaInicio: String,
        fechaFin: String,
        sucursalId: String?,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        callback: ResultCallback<EstadisticasAdminDto>
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mutableMapOf<String, String>(
                    "p_fecha_inicio" to fechaInicio,
                    "p_fecha_fin" to fechaFin
                )
                if (!sucursalId.isNullOrEmpty()) {
                    params["p_sucursal_id"] = sucursalId
                }
                val result = postgrest.rpc("inc_estadisticas_admin", params).decodeAs<EstadisticasAdminDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al obtener estadísticas"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun obtenerRendimientoTecnicos(
        fechaInicio: String,
        fechaFin: String,
        sucursalId: String?,
        limite: Int = 10,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        callback: ResultCallback<RendimientoTecnicosResponseDto>
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mutableMapOf<String, String>(
                    "p_fecha_inicio" to fechaInicio,
                    "p_fecha_fin" to fechaFin,
                    "p_limite" to limite.toString()
                )
                if (!sucursalId.isNullOrEmpty()) {
                    params["p_sucursal_id"] = sucursalId
                }
                val result = postgrest.rpc("inc_rendimiento_tecnicos", params).decodeAs<RendimientoTecnicosResponseDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al obtener rendimiento de técnicos"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun obtenerReportesIncidentes(
        fechaInicio: String,
        fechaFin: String,
        sucursalId: String?,
        tecnicoId: String?,
        estado: String?,
        prioridad: String?,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        callback: ResultCallback<ReportesIncidentesResponseDto>
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mutableMapOf<String, String>(
                    "p_fecha_inicio" to fechaInicio,
                    "p_fecha_fin" to fechaFin
                )
                if (!sucursalId.isNullOrEmpty()) params["p_sucursal_id"] = sucursalId
                if (!tecnicoId.isNullOrEmpty()) params["p_tecnico_id"] = tecnicoId
                if (!estado.isNullOrEmpty()) params["p_estado"] = estado
                if (!prioridad.isNullOrEmpty()) params["p_prioridad"] = prioridad

                val result = postgrest.rpc("inc_reportes_incidentes", params).decodeAs<ReportesIncidentesResponseDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al obtener reportes complementarios"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun registrarIncidente(
        empresaId: String,
        sucursalId: String,
        areaId: String,
        titulo: String,
        descripcion: String,
        categoria: String,
        categoriaDetalle: String?,
        prioridad: String,
        activoId: String?,
        callback: IncidentCallback,
        scope: CoroutineScope
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                if (empresaId.isEmpty() || sucursalId.isEmpty() || areaId.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        callback.onError("Debe seleccionar empresa, sucursal y área válidas.")
                    }
                    return@launch
                }

                val body = CrearIncidenteParams(
                    empresaId = empresaId,
                    sucursalId = sucursalId,
                    areaId = areaId,
                    titulo = titulo,
                    descripcion = descripcion,
                    categoria = categoria,
                    categoriaDetalle = if (categoriaDetalle.isNullOrEmpty()) null else categoriaDetalle,
                    prioridad = prioridad,
                    activoId = if (activoId.isNullOrEmpty()) null else activoId
                )

                val json = kotlinx.serialization.json.Json {
                    explicitNulls = true
                    encodeDefaults = true
                    ignoreUnknownKeys = true
                }
                val jsonString = json.encodeToString(CrearIncidenteParams.serializer(), body)
                Log.d("SUPABASE_RPC", "JSON serializado para inc_crear_incidente: $jsonString")

                val postgrest = SupabaseClientProvider.client.postgrest
                val jsonElement = json.parseToJsonElement(jsonString)
                val result = postgrest.rpc("inc_crear_incidente", jsonElement)
                val incidenteId = result.data.trim('"').trim()

                withContext(Dispatchers.Main) {
                    callback.onSuccess(incidenteId)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val msg = e.error ?: e.description ?: e.message ?: "Error al registrar incidente"
                Log.e("SUPABASE_RPC", "RestException en inc_crear_incidente: $msg", e)
                withContext(Dispatchers.Main) {
                    callback.onError(msg)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                val msg = e.message ?: "Error de red"
                Log.e("SUPABASE_RPC", "Exception en inc_crear_incidente: $msg", e)
                withContext(Dispatchers.Main) {
                    callback.onError("Error al registrar incidente: $msg")
                }
            }
        }
    }

    fun subirFotos(
        context: Context,
        incidenteId: String,
        uris: List<Uri>,
        callback: IncidentCallback,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                if (uris.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        callback.onSuccess(incidenteId)
                    }
                    return@launch
                }

                if (uris.size > 2) {
                    withContext(Dispatchers.Main) {
                        callback.onError("Máximo 2 fotografías permitidas.")
                    }
                    return@launch
                }

                val prefs = context.getSharedPreferences("USAT_SP", Context.MODE_PRIVATE)
                val empresaId = prefs.getString("USER_EMPRESA_ID", "")
                val userId = prefs.getString("USER_ID", "")

                if (empresaId.isNullOrEmpty() || userId.isNullOrEmpty()) {
                    withContext(Dispatchers.Main) {
                        callback.onError("No se encontró la empresa o usuario en la sesión.")
                    }
                    return@launch
                }

                val postgrest = SupabaseClientProvider.client.postgrest
                val storage = SupabaseClientProvider.client.storage
                val bucket = storage.from("incidente-fotos")

                for ((index, uri) in uris.withIndex()) {
                    val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                    if (mimeType !in listOf("image/jpeg", "image/png", "image/webp")) {
                        withContext(Dispatchers.Main) {
                            callback.onError("Formato no permitido. Solo JPEG, PNG o WebP.")
                        }
                        return@launch
                    }

                    val inputStream = context.contentResolver.openInputStream(uri)
                    val bytes = inputStream?.readBytes() ?: continue
                    inputStream.close()

                    if (bytes.size > 5 * 1024 * 1024) {
                        withContext(Dispatchers.Main) {
                            callback.onError("La foto excede el límite de 5 MB.")
                        }
                        return@launch
                    }

                    val ext = when (mimeType) {
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        else -> "jpg"
                    }
                    val fileName = "foto_${System.currentTimeMillis()}_$index.$ext"
                    val rutaArchivo = "$incidenteId/$fileName"

                    val fotoMap = mapOf(
                        "empresa_id" to empresaId,
                        "incidente_id" to incidenteId,
                        "ruta_archivo" to rutaArchivo,
                        "subido_por" to userId
                    )
                    try {
                        postgrest["inc_fotos_incidente"].insert(fotoMap)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error insertando registro de foto en BD", e)
                        throw e
                    }

                    try {
                        bucket.upload(rutaArchivo, bytes) {
                            upsert = true
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error subiendo foto a Storage, eliminando registro", e)
                        try {
                            postgrest["inc_fotos_incidente"].delete {
                                filter { eq("ruta_archivo", rutaArchivo) }
                            }
                        } catch (delEx: Exception) {
                            delEx.printStackTrace()
                        }
                        throw e
                    }
                }

                withContext(Dispatchers.Main) {
                    callback.onSuccess(incidenteId)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error al subir fotos: ${e.message}")
                }
            }
        }
    }

    fun obtenerUrlFirmada(rutaArchivo: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<String>) {
        scope.launch(Dispatchers.IO) {
            try {
                val storage = SupabaseClientProvider.client.storage
                val url = storage.from("incidente-fotos").createSignedUrl(rutaArchivo, expiresIn = Duration.parse("1h"))
                withContext(Dispatchers.Main) {
                    callback.onSuccess(url)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback.onError("Error generando URL firmada: ${e.message}", false)
                }
            }
        }
    }

    fun crearUsuarioEdge(
        nombre: String,
        correo: String,
        contrasenaTemporal: String,
        rol: String,
        sucursalId: String?,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        callback: ResultCallback<String>
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                val functions = SupabaseClientProvider.client.functions
                val body = mapOf(
                    "nombre" to nombre,
                    "correo" to correo,
                    "contrasena_temporal" to contrasenaTemporal,
                    "rol" to rol,
                    "sucursal_id" to (sucursalId ?: "")
                )
                val response = functions.invoke(
                    function = "crear-usuario-incidentapp",
                    body = body
                )
                withContext(Dispatchers.Main) {
                    callback.onSuccess(response.toString())
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al crear usuario"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                val msg = e.message ?: "Error al crear usuario"
                withContext(Dispatchers.Main) { callback.onError(msg, false) }
            }
        }
    }

    fun listarMantenimientos(scope: CoroutineScope = CoroutineScope(Dispatchers.IO), callback: ResultCallback<List<MantenimientoDto>>) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val result = postgrest["inc_mantenimientos"].select {
                    order("fecha_registro", Order.DESCENDING)
                }.decodeList<MantenimientoDto>()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(result)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al listar mantenimientos"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun avanzarMantenimiento(
        mantenimientoId: String,
        accion: String,
        detalle: String?,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        callback: ResultCallback<Unit>
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mutableMapOf<String, String>(
                    "p_mantenimiento_id" to mantenimientoId,
                    "p_accion" to accion
                )
                if (!detalle.isNullOrEmpty()) {
                    params["p_detalle"] = detalle
                }
                postgrest.rpc("inc_avanzar_mantenimiento", params)
                withContext(Dispatchers.Main) {
                    callback.onSuccess(Unit)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al actualizar mantenimiento"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun programarMantenimiento(
        activoId: String,
        descripcion: String,
        inicio: String,
        fin: String,
        slaMinutos: Int,
        tecnicoId: String,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        callback: ResultCallback<String>
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mapOf(
                    "p_activo_id" to activoId,
                    "p_descripcion" to descripcion,
                    "p_inicio" to inicio,
                    "p_fin" to fin,
                    "p_sla_minutos" to slaMinutos.toString(),
                    "p_tecnico_id" to tecnicoId
                )
                val result = postgrest.rpc("inc_programar_mantenimiento", params)
                val mantId = result.data.trim('"').trim()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(mantId)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al programar mantenimiento"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }

    fun iniciarMantenimientoMovil(
        codigoQr: String,
        descripcion: String,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        callback: ResultCallback<String>
    ) {
        scope.launch(Dispatchers.IO) {
            try {
                val postgrest = SupabaseClientProvider.client.postgrest
                val params = mapOf(
                    "p_codigo_qr" to codigoQr,
                    "p_descripcion" to descripcion
                )
                val result = postgrest.rpc("inc_iniciar_mantenimiento_movil", params)
                val mantId = result.data.trim('"').trim()
                withContext(Dispatchers.Main) {
                    callback.onSuccess(mantId)
                }
            } catch (e: RestException) {
                e.printStackTrace()
                val authExpired = e.response.status.value == 401
                val msg = e.error ?: e.description ?: e.message ?: "Error al iniciar mantenimiento"
                withContext(Dispatchers.Main) { callback.onError(msg, authExpired) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { callback.onError("Error de red: ${e.message}", false) }
            }
        }
    }
}
