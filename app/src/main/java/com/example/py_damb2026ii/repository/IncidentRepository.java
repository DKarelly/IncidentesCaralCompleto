package com.example.py_damb2026ii.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.example.py_damb2026ii.local.AppDatabase;
import com.example.py_damb2026ii.local.IncidenteEntity;
import com.example.py_damb2026ii.network.IncidentEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class IncidentRepository {

    private static IncidentRepository instance;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean isSyncing = new AtomicBoolean(false);

    public interface RepositoryCallback<T> {
        void onDataLoaded(T data, boolean isFromCache, String errorMessage);
        void onHttpError(int code);
    }

    public interface SyncCallback {
        void onSyncCompleted(int syncedCount, String extraMessage);
    }

    public static synchronized IncidentRepository getInstance() {
        if (instance == null) {
            instance = new IncidentRepository();
        }
        return instance;
    }

    public void cargarIncidentes(Context context, String jwt, String userCacheId, RepositoryCallback<List<IncidentEntry>> callback) {
        if (context == null) return;
        Context appContext = context.getApplicationContext();

        executor.execute(() -> {
            List<IncidenteEntity> cached = AppDatabase.getInstance(appContext)
                    .incidenteDao().getIncidentesPorUsuario(userCacheId);

            List<IncidentEntry> entries = mapearEntitiesToEntries(cached);
            if (!entries.isEmpty() && callback != null) {
                mainHandler.post(() -> callback.onDataLoaded(entries, true, null));
            }

            SupabaseIncidentRepository.INSTANCE.listarIncidentes(
                    kotlinx.coroutines.CoroutineScopeKt.CoroutineScope(kotlinx.coroutines.Dispatchers.getIO()),
                    new ResultCallback<List<IncidenteDto>>() {
                        @Override
                        public void onSuccess(@NonNull List<IncidenteDto> data) {
                            executor.execute(() -> {
                                List<IncidenteEntity> newEntities = mapearDtosToEntities(data, userCacheId);
                                AppDatabase.getInstance(appContext).incidenteDao().deleteByUsuario(userCacheId);
                                AppDatabase.getInstance(appContext).incidenteDao().insertAll(newEntities);

                                List<IncidentEntry> combined = mapearEntitiesToEntries(newEntities);
                                if (callback != null) {
                                    mainHandler.post(() -> callback.onDataLoaded(combined, false, null));
                                }
                            });
                        }

                        @Override
                        public void onError(@NonNull String message, boolean authExpired) {
                            if (authExpired) {
                                if (callback != null) {
                                    mainHandler.post(() -> callback.onHttpError(401));
                                }
                            } else {
                                if (callback != null) {
                                    mainHandler.post(() -> callback.onDataLoaded(entries, true, message));
                                }
                            }
                        }
                    }
            );
        });
    }

    public void sincronizarPendientes(Context context, String jwt, String idUsuario, SyncCallback callback) {
        // TODO: Sincronización de solicitudes pendientes offline con Supabase pendiente de implementar en fases posteriores.
        if (callback != null) {
            callback.onSyncCompleted(0, null);
        }
    }

    private List<IncidentEntry> mapearEntitiesToEntries(List<IncidenteEntity> entities) {
        List<IncidentEntry> list = new ArrayList<>();
        if (entities != null) {
            for (IncidenteEntity e : entities) {
                IncidentEntry entry = new IncidentEntry();
                entry.id = e.id;
                entry.codigo = e.codigo;
                entry.titulo = e.titulo;
                entry.descripcion = e.descripcion;
                entry.categoria = e.categoria;
                entry.prioridad = e.prioridad;
                entry.estado = e.estado;
                entry.id_sucursal = e.id_sucursal;
                entry.fecha_registro = e.fecha_registro;
                entry.tecnico = e.tecnico;
                entry.solicitante = e.solicitante;
                entry.sucursal = e.sucursal;
                list.add(entry);
            }
        }
        return list;
    }

    private List<IncidenteEntity> mapearDtosToEntities(List<IncidenteDto> dtos, String userCacheId) {
        List<IncidenteEntity> list = new ArrayList<>();
        if (dtos == null) return list;
        for (IncidenteDto d : dtos) {
            IncidenteEntity entity = new IncidenteEntity();
            entity.id = d.getId();
            entity.codigo = d.getCodigo();
            entity.titulo = d.getTitulo();
            entity.descripcion = d.getDescripcion();
            entity.categoria = d.getCategoria();
            entity.prioridad = d.getPrioridad();
            entity.estado = d.getEstado();
            entity.id_sucursal = d.getSucursalId();
            entity.fecha_registro = d.getFechaRegistro();
            entity.tecnico = d.getTecnicoNombre();
            entity.solicitante = d.getSolicitanteNombre();
            entity.sucursal = d.getSucursalNombre();
            entity.id_usuario_cache = userCacheId;
            list.add(entity);
        }
        return list;
    }

    public void registrarIncidente(Context context, String jwt, String idUsuario,
                                   String titulo, String descripcion, String categoria, String prioridad,
                                   int idSucursal, Integer idActivo, String codigoQrActivo, List<android.net.Uri> fotos,
                                   RepositoryCallback<String> callback) {
        if (callback != null) {
            callback.onDataLoaded(null, false, "Migrado a SupabaseIncidentRepository");
        }
    }
}
