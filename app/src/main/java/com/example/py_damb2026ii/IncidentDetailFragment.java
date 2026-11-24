package com.example.py_damb2026ii;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.databinding.FragmentIncidentDetailBinding;
import com.example.py_damb2026ii.model.RptaDetalleIncidente;
import com.example.py_damb2026ii.model.RptaInsertarIncidente;
import com.example.py_damb2026ii.model.RptaObtenerUsuarios;
import com.example.py_damb2026ii.model.RptaObtenerActivoQR;
import com.example.py_damb2026ii.util.QrHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import androidx.navigation.Navigation;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;

import androidx.core.content.ContextCompat;
import android.widget.ImageView;
import android.graphics.drawable.ColorDrawable;
import com.bumptech.glide.Glide;
import com.example.py_damb2026ii.util.SlaHelper;
import android.net.Uri;
import com.example.py_damb2026ii.local.AppDatabase;
import com.example.py_damb2026ii.local.HistorialEntity;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.example.py_damb2026ii.local.IncidenteEntity;
import com.example.py_damb2026ii.local.ActivoIncidenteEntity;

/**
 * IncidentDetailFragment
 * Vista detallada de un incidente de TI específico.
 * Muestra información completa, fotografías adjuntas, activo vinculado, historial de cambios de estado,
 * asignación de técnicos, cambio de prioridad y cálculo del semáforo SLA.
 */
public class IncidentDetailFragment extends Fragment {

    private FragmentIncidentDetailBinding binding;
    private SharedPreferences sharedPref;

    private int idIncidenteActual = -1;
    private String codigoIncidenteActual = "";
    private String estadoActual = "";
    private int selectedTecnicoId = -1;
    private int tecnicoOriginalId = -1;
    private Integer idActivoIncidenteActual = null;
    private boolean tecnicosExpandido = false;
    private String prioridadSeleccionada = "Media";
    private String prioridadOriginal = "Media";
    private static final int REQUEST_GPS_PERMISSION = 7001;
    private Double latitudSucursalActual;
    private Double longitudSucursalActual;

    private final ExecutorService historialExecutor =
            Executors.newSingleThreadExecutor();

    private final Handler historialHandler =
            new Handler(Looper.getMainLooper());

    private boolean detalleServidorCargado = false;
    private boolean resumenLocalDisponible = false;
    private boolean solicitudGpsEnCurso = false;

    private final List<RptaObtenerUsuarios.Usuario> tecnicosDisponibles = new ArrayList<>();

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState) {

        binding = FragmentIncidentDetailBinding.inflate(inflater, container, false);
        sharedPref = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);

        // Obtener el ID de incidente pasado por argumentos desde el NavController
        if (getArguments() != null) {
            idIncidenteActual = getArguments().getInt("id_incidente", -1);
        }

        prepararDetalleVacio();

        // Configurar botones de acción principales
        binding.btnCambiarEstado.setOnClickListener(v -> mostrarDialogoCambioEstado());
        binding.btnGuardarCambios.setOnClickListener(v -> guardarCambiosAdmin());
        binding.btnCerrarIncidente.setOnClickListener(v -> cerrarIncidenteAdmin());
        binding.btnReabrirIncidente.setOnClickListener(v -> reabrirIncidenteAdmin());
        binding.btnComoLlegar.setOnClickListener(v -> abrirRutaSucursal());

        // Botón para escanear y verificar el código QR del activo asignado al incidente
        binding.btnVerificarEquipo.setOnClickListener(v -> {
            QrHelper.escanearQr(requireContext(), new QrHelper.OnQrScannedListener() {
                @Override
                public void onScanned(String rawValue) {
                    verificarActivoEscaneado(rawValue, idActivoIncidenteActual);
                }
                @Override public void onError(Exception e) {}
                @Override public void onCancelled() {}
            });
        });

        // Botones de selección de prioridad (Alta, Media, Baja)
        binding.btnPriorityAlta.setOnClickListener(v -> seleccionarPrioridad("Alta"));
        binding.btnPriorityMedia.setOnClickListener(v -> seleccionarPrioridad("Media"));
        binding.btnPriorityBaja.setOnClickListener(v -> seleccionarPrioridad("Baja"));

        if (idIncidenteActual > 0) {
            // 1. Cargar primero la caché local de Room para respuesta rápida
            cargarResumenLocal(idIncidenteActual);

            // 2. Consultar el detalle actualizado desde la API Flask
            cargarDetalle(idIncidenteActual);
        } else {
            binding.detailTitle.setText("No se seleccionó un incidente");
        }

        return binding.getRoot();
    }

    private void cargarDetalle(int idIncidente) {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);
        String token = sharedPref.getString("TOKEN_JWT", "");

        Call<RptaDetalleIncidente> call =
                api.obtenerDetalleIncidente("JWT " + token, idIncidente);

        call.enqueue(new Callback<RptaDetalleIncidente>() {
            @Override
            public void onResponse(
                    @NonNull Call<RptaDetalleIncidente> call,
                    @NonNull Response<RptaDetalleIncidente> response) {

                if (!isAdded() || binding == null) return;

                if (response.code() == 401) {
                    com.example.py_damb2026ii.util.SesionHelper.cerrarSesionPorVencimiento(requireContext());
                    return;
                }
                if (response.code() == 403 || response.code() == 404) {

                    detalleServidorCargado = true;
                    prepararDetalleVacio();

                    binding.detailTitle.setText(
                            "Incidente no disponible"
                    );

                    mostrarError("No tienes acceso a este incidente");

                    return;
                }


                if (!response.isSuccessful() || response.body() == null) {

                    mostrarError("Error HTTP: " + response.code());

                    // Recuperar historial local si falla el servidor
                    if (response.code() >= 500) {
                        cargarHistorialLocal(idIncidente);
                        cargarActivoLocal(idIncidente);
                    }

                    return;
                }


                RptaDetalleIncidente rpta = response.body();



                if (rpta.getCode() != 1 || rpta.getData() == null || rpta.getData().incidente == null) {
                    mostrarError(rpta.getMsge());
                    return;
                }

                detalleServidorCargado = true;
                mostrarIncidente(rpta.getData().incidente);
                mostrarHistorial(rpta.getData().historial);
                mostrarFotos(rpta.getData().fotos);

                // Actualizar caché con el historial real de Flask
                guardarHistorialLocal(
                        idIncidente,
                        rpta.getData().historial
                );

                // Guardar información del activo asociado
                guardarActivoLocal(
                        idIncidente,
                        rpta.getData().incidente
                );

                if (esAdministrador() && !incidenteFinalizado()) {
                    cargarTecnicosInline();
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaDetalleIncidente> call,
                    @NonNull Throwable throwable) {

                if (!isAdded() || binding == null) return;

                mostrarError("Sin conexión con el servidor");

                // Recuperar historial de Room
                cargarHistorialLocal(idIncidente);
                // Recuperar activo asociado desde Room
                cargarActivoLocal(idIncidente);
            }
        });
    }


    private boolean incidenteFinalizado() {
        return "Resuelto".equalsIgnoreCase(estadoActual)
                || "Cerrado".equalsIgnoreCase(estadoActual);
    }

    private void mostrarIncidente(RptaDetalleIncidente.Incidente incidente) {
        binding.detailCode.setText(
                valorSeguro(incidente.codigo, "Código no disponible")
        );
        binding.detailTitle.setText(valorSeguro(incidente.titulo, "Sin título"));
        binding.detailDescription.setText(valorSeguro(incidente.descripcion, "Sin descripción"));
        binding.detailSolicitante.setText(valorSeguro(incidente.solicitante, "Sin solicitante"));
        binding.detailTecnico.setText(valorSeguro(incidente.tecnico, "Sin asignar"));
        binding.detailCategoria.setText(valorSeguro(incidente.categoria, "Sin categoría"));
        binding.detailSucursal.setText(valorSeguro(incidente.sucursal, "Sin sucursal"));
        latitudSucursalActual = incidente.sucursal_latitud;
        longitudSucursalActual = incidente.sucursal_longitud;
        binding.detailFecha.setText(formatearFechaCliente(incidente.fecha_registro));
        actualizarSlaDetalle(incidente);

        binding.detailPriority.setText(valorSeguro(incidente.prioridad, "Media"));
        binding.detailStatus.setText(valorSeguro(incidente.estado, "Abierto"));

        aplicarChipPrioridad(binding.detailPriority, incidente.prioridad);
        aplicarChipEstado(binding.detailStatus, incidente.estado);

        estadoActual = valorSeguro(incidente.estado, "Abierto");
        prioridadSeleccionada = valorSeguro(incidente.prioridad, "Media");
        prioridadOriginal = prioridadSeleccionada;
        actualizarBotonesPrioridad();

        selectedTecnicoId = incidente.id_tecnico != null ? incidente.id_tecnico : -1;
        tecnicoOriginalId = selectedTecnicoId;
        idActivoIncidenteActual = incidente.id_activo;

        codigoIncidenteActual = incidente.codigo != null
                ? incidente.codigo.trim()
                : "";

// Mostrar información del activo asociado
        if (incidente.id_activo != null) {

            binding.detailActivoCard.setVisibility(View.VISIBLE);

            binding.detailActivoNombre.setText(
                    valorSeguro(incidente.activo_nombre, "Nombre no disponible")
            );

            binding.detailActivoCodigoQr.setText(
                    valorSeguro(incidente.activo_codigo_qr, "Sin código QR")
            );

            binding.detailActivoTipo.setText(
                    valorSeguro(incidente.activo_tipo, "Sin tipo")
            );

            binding.detailActivoEstado.setText(
                    valorSeguro(incidente.activo_estado, "Sin estado")
            );

        } else {

            binding.detailActivoCard.setVisibility(View.GONE);

        }


        String rol = sharedPref.getString("USER_ROLE", "");

        // Mostrar acciones solamente al técnico
        binding.layoutTecnicoAcciones.setVisibility(
                "Técnico".equalsIgnoreCase(rol)
                        ? View.VISIBLE
                        : View.GONE
        );

        binding.btnComoLlegar.setVisibility(
                "Técnico".equalsIgnoreCase(rol)
                        ? View.VISIBLE
                        : View.GONE
        );



        if ("Administrador".equalsIgnoreCase(rol)) {

            binding.detailSubtitle.setVisibility(View.GONE);

            boolean resuelto =
                    "Resuelto".equalsIgnoreCase(estadoActual);

            boolean cerrado =
                    "Cerrado".equalsIgnoreCase(estadoActual);

            boolean puedeEditar = !incidenteFinalizado();

            // La sección administrativa permanece disponible
            binding.layoutAdminSection.setVisibility(View.VISIBLE);

            // Opciones de edición
            binding.adminTecnicosTitle.setVisibility(
                    puedeEditar ? View.VISIBLE : View.GONE
            );

            binding.adminTecnicosContainer.setVisibility(
                    puedeEditar ? View.VISIBLE : View.GONE
            );

            binding.adminPrioridadTitle.setVisibility(
                    puedeEditar ? View.VISIBLE : View.GONE
            );

            binding.adminPrioridadContainer.setVisibility(
                    puedeEditar ? View.VISIBLE : View.GONE
            );

            binding.btnGuardarCambios.setVisibility(
                    puedeEditar ? View.VISIBLE : View.GONE
            );

            // Cerrar: disponible mientras no esté cerrado
            binding.btnCerrarIncidente.setVisibility(
                    cerrado ? View.GONE : View.VISIBLE
            );

            binding.btnCerrarIncidente.setText("Cerrar incidente");

            // Reabrir: disponible para Resuelto y Cerrado
            binding.btnReabrirIncidente.setVisibility(
                    (resuelto || cerrado) ? View.VISIBLE : View.GONE
            );

            binding.btnCambiarEstado.setVisibility(View.GONE);
            binding.btnVerificarEquipo.setVisibility(View.GONE);

        } else if ("Técnico".equalsIgnoreCase(rol)) {

            binding.detailSubtitle.setText("Técnico · gestión en campo");
            binding.layoutAdminSection.setVisibility(View.GONE);

            boolean puedeCambiar =
                    "Abierto".equalsIgnoreCase(estadoActual)
                            || "En proceso".equalsIgnoreCase(estadoActual);

            binding.btnCambiarEstado.setVisibility(
                    puedeCambiar ? View.VISIBLE : View.GONE
            );

            binding.btnVerificarEquipo.setVisibility(View.VISIBLE);

        } else {

            binding.detailSubtitle.setText("Solicitante · solo lectura");
            binding.layoutAdminSection.setVisibility(View.GONE);
            binding.btnCambiarEstado.setVisibility(View.GONE);
            binding.btnVerificarEquipo.setVisibility(View.GONE);

        }
        // SEGUIMIENTO GPS DEL TÉCNICO

        if ("Técnico".equalsIgnoreCase(rol)) {

            if ("En proceso".equalsIgnoreCase(estadoActual)) {

                solicitarPermisoYIniciarSeguimiento();

            } else if (incidenteFinalizado()) {

                detenerServicioGPS();
            }
        }
    }


    private void guardarHistorialLocal(
            int idIncidente,
            List<RptaDetalleIncidente.CambioEstado> historial
    ) {

        int idUsuario = sharedPref.getInt("USER_ID", -1);

        if (idUsuario <= 0 || historial == null) return;

        String usuarioCache = String.valueOf(idUsuario);

        Context contexto =
                requireContext().getApplicationContext();

        List<HistorialEntity> registros = new ArrayList<>();

        for (RptaDetalleIncidente.CambioEstado cambio : historial) {

            HistorialEntity entity = new HistorialEntity();

            entity.id_incidente = idIncidente;
            entity.id_usuario_cache = usuarioCache;
            entity.estado_anterior = cambio.estado_anterior;
            entity.estado_nuevo = cambio.estado_nuevo;
            entity.comentario = cambio.comentario;
            entity.usuario = cambio.usuario;
            entity.fecha_cambio = cambio.fecha_cambio;

            registros.add(entity);
        }

        historialExecutor.execute(() -> {

            try {

                // Evitar escribir datos de una sesión anterior
                if (sharedPref.getInt("USER_ID", -1) != idUsuario) {
                    return;
                }

                AppDatabase db =
                        AppDatabase.getInstance(contexto);

                // Reemplazar historial completo en una transacción
                db.runInTransaction(() -> {

                    db.historialDao().deleteByIncidenteUsuario(
                            idIncidente,
                            usuarioCache
                    );

                    if (!registros.isEmpty()) {
                        db.historialDao().insertAll(registros);
                    }
                });

                Log.d("HISTORIAL_ROOM",
                        "Historial guardado: INC-" + idIncidente);

            } catch (Exception e) {

                Log.e("HISTORIAL_ROOM",
                        "Error guardando historial", e);
            }
        });
    }




    private void cargarHistorialLocal(int idIncidente) {

        int idUsuario = sharedPref.getInt("USER_ID", -1);

        if (idUsuario <= 0) return;

        String usuarioCache = String.valueOf(idUsuario);

        Context contexto =
                requireContext().getApplicationContext();

        historialExecutor.execute(() -> {

            try {

                List<HistorialEntity> registros =
                        AppDatabase.getInstance(contexto)
                                .historialDao()
                                .getHistorialPorIncidente(
                                        idIncidente,
                                        usuarioCache
                                );

                List<RptaDetalleIncidente.CambioEstado> historial =
                        new ArrayList<>();

                for (HistorialEntity entity : registros) {

                    RptaDetalleIncidente.CambioEstado cambio =
                            new RptaDetalleIncidente.CambioEstado();

                    cambio.estado_anterior = entity.estado_anterior;
                    cambio.estado_nuevo = entity.estado_nuevo;
                    cambio.comentario = entity.comentario;
                    cambio.usuario = entity.usuario;
                    cambio.fecha_cambio = entity.fecha_cambio;

                    historial.add(cambio);
                }

                historialHandler.post(() -> {

                    if (!isAdded() || binding == null) return;

                    if (idIncidenteActual != idIncidente) return;

                    if (sharedPref.getInt("USER_ID", -1) != idUsuario) {
                        return;
                    }

                    if (!historial.isEmpty()) {

                        mostrarHistorial(historial);

                        Snackbar.make(
                                binding.getRoot(),
                                "Sin conexión: mostrando historial guardado",
                                Snackbar.LENGTH_LONG
                        ).show();

                    } else {

                        Snackbar.make(
                                binding.getRoot(),
                                "No hay historial guardado en este dispositivo",
                                Snackbar.LENGTH_LONG
                        ).show();
                    }
                });

            } catch (Exception e) {

                Log.e("HISTORIAL_ROOM",
                        "Error recuperando historial", e);
            }
        });
    }


    private void mostrarHistorial(List<RptaDetalleIncidente.CambioEstado> historial) {
        LinearLayout contenedor = binding.detailHistorialContainer;
        contenedor.removeAllViews();

        if (historial == null || historial.isEmpty()) {
            TextView vacio = new TextView(requireContext());
            vacio.setText("No hay cambios registrados");
            vacio.setTextColor(Color.parseColor("#6F8799"));
            vacio.setTextSize(14);
            contenedor.addView(vacio);
            return;
        }

        List<RptaDetalleIncidente.CambioEstado> lista = new ArrayList<>(historial);
        Collections.reverse(lista);

        for (int i = 0; i < lista.size(); i++) {
            RptaDetalleIncidente.CambioEstado cambio = lista.get(i);
            contenedor.addView(crearItemHistorial(cambio, i < lista.size() - 1));
        }
    }

    private View crearItemHistorial(RptaDetalleIncidente.CambioEstado cambio, boolean mostrarLinea) {
        LinearLayout fila = new LinearLayout(requireContext());
        fila.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout.LayoutParams filaParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        filaParams.bottomMargin = dp(14);
        fila.setLayoutParams(filaParams);

        LinearLayout timeline = new LinearLayout(requireContext());
        timeline.setOrientation(LinearLayout.VERTICAL);
        timeline.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);

        LinearLayout.LayoutParams timelineParams = new LinearLayout.LayoutParams(dp(24), LinearLayout.LayoutParams.WRAP_CONTENT);
        timeline.setLayoutParams(timelineParams);

        View punto = new View(requireContext());
        LinearLayout.LayoutParams puntoParams = new LinearLayout.LayoutParams(dp(12), dp(12));
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(Color.WHITE);
        dot.setStroke(dp(2), Color.parseColor("#6AA5CE"));
        punto.setBackground(dot);
        timeline.addView(punto, puntoParams);

        if (mostrarLinea) {
            View linea = new View(requireContext());
            LinearLayout.LayoutParams lineaParams = new LinearLayout.LayoutParams(dp(2), dp(52));
            lineaParams.topMargin = dp(4);
            linea.setBackgroundColor(Color.parseColor("#DCE7EF"));
            timeline.addView(linea, lineaParams);
        }

        LinearLayout contenido = new LinearLayout(requireContext());
        contenido.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams contenidoParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
        );
        contenidoParams.leftMargin = dp(8);
        contenido.setLayoutParams(contenidoParams);

        TextView titulo = new TextView(requireContext());
        titulo.setText(obtenerTituloHistorial(cambio));
        titulo.setTextColor(Color.parseColor("#1B3145"));
        titulo.setTextSize(14);
        titulo.setTypeface(Typeface.DEFAULT_BOLD);

        TextView comentario = new TextView(requireContext());
        comentario.setText(valorSeguro(cambio.comentario, "Sin comentario"));
        comentario.setTextColor(Color.parseColor("#5B7487"));
        comentario.setTextSize(12);
        comentario.setPadding(0, dp(4), 0, 0);

        TextView info = new TextView(requireContext());
        info.setText(valorSeguro(cambio.usuario, "Usuario") + " · " + formatearFechaCliente(cambio.fecha_cambio));
        info.setTextColor(Color.parseColor("#4D88B3"));
        info.setTextSize(11);
        info.setPadding(0, dp(4), 0, 0);

        contenido.addView(titulo);
        contenido.addView(comentario);
        contenido.addView(info);

        fila.addView(timeline);
        fila.addView(contenido);

        return fila;
    }

    private String obtenerTituloHistorial(RptaDetalleIncidente.CambioEstado cambio) {
        if (cambio.estado_anterior == null || cambio.estado_anterior.trim().isEmpty()) {
            return valorSeguro(cambio.estado_nuevo, "Abierto");
        }
        return valorSeguro(cambio.estado_nuevo, "Estado");
    }


    private void cargarTecnicosInline() {

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);

        String token = sharedPref.getString("TOKEN_JWT", "");

        // Consultar técnicos de la sucursal del incidente actual.
        Call<RptaObtenerUsuarios> call =
                api.obtenerTecnicosPorIncidente(
                        "JWT " + token,
                        idIncidenteActual
                );

        call.enqueue(new Callback<RptaObtenerUsuarios>() {

            @Override
            public void onResponse(
                    @NonNull Call<RptaObtenerUsuarios> call,
                    @NonNull Response<RptaObtenerUsuarios> response) {

                if (!isAdded() || binding == null) return;

                if (response.code() == 401) {
                    com.example.py_damb2026ii.util.SesionHelper.cerrarSesionPorVencimiento(requireContext());
                    return;
                }

                if (!response.isSuccessful() || response.body() == null) {

                    Snackbar.make(
                            binding.getRoot(),
                            "Error al obtener técnicos. HTTP " + response.code(),
                            Snackbar.LENGTH_LONG
                    ).show();

                    return;
                }

                RptaObtenerUsuarios rpta = response.body();

                if (rpta.getCode() != 1 || rpta.getData() == null) {

                    Snackbar.make(
                            binding.getRoot(),
                            rpta.getMsge() != null
                                    ? rpta.getMsge()
                                    : "No se pudieron obtener técnicos",
                            Snackbar.LENGTH_LONG
                    ).show();

                    return;
                }

                tecnicosDisponibles.clear();

                for (RptaObtenerUsuarios.Usuario usuario : rpta.getData()) {

                    if (usuario.isActivo()) {
                        tecnicosDisponibles.add(usuario);
                    }

                }

                if (tecnicosDisponibles.isEmpty()) {

                    selectedTecnicoId = -1;

                    Snackbar.make(
                            binding.getRoot(),
                            "No hay técnicos activos en la sucursal de este incidente",
                            Snackbar.LENGTH_LONG
                    ).show();

                }

                mostrarTecnicosInline();

            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaObtenerUsuarios> call,
                    @NonNull Throwable throwable) {

                if (!isAdded() || binding == null) return;

                Snackbar.make(
                        binding.getRoot(),
                        "Error de conexión: " + throwable.getMessage(),
                        Snackbar.LENGTH_LONG
                ).show();

            }

        });

    }


    private void mostrarTecnicosInline() {

        binding.adminTecnicosContainer.removeAllViews();

        if (tecnicosDisponibles.isEmpty()) {
            TextView vacio = new TextView(requireContext());
            vacio.setText("No hay técnicos activos");
            vacio.setTextColor(Color.parseColor("#6F8799"));
            vacio.setTextSize(14);
            binding.adminTecnicosContainer.addView(vacio);
            return;
        }

        String nombreSeleccionado = "Seleccionar técnico";
        String iniciales = "?";

        for (RptaObtenerUsuarios.Usuario tecnico : tecnicosDisponibles) {
            if (tecnico.getId() == selectedTecnicoId) {
                nombreSeleccionado = tecnico.getNombre();
                iniciales = obtenerIniciales(nombreSeleccionado);
                break;
            }
        }

        // Contenedor del selector
        MaterialCardView combo = new MaterialCardView(requireContext());

        combo.setRadius(dp(16));
        combo.setCardBackgroundColor(Color.WHITE);
        combo.setStrokeColor(Color.parseColor("#D5E5EE"));
        combo.setStrokeWidth(dp(1));
        combo.setCardElevation(dp(1));
        combo.setClickable(true);
        combo.setFocusable(true);

        LinearLayout fila = new LinearLayout(requireContext());
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding(dp(14), dp(12), dp(14), dp(12));

        // Avatar circular
        TextView avatar = new TextView(requireContext());
        avatar.setWidth(dp(42));
        avatar.setHeight(dp(42));
        avatar.setGravity(Gravity.CENTER);
        avatar.setText(iniciales);
        avatar.setTextSize(14);
        avatar.setTypeface(Typeface.DEFAULT_BOLD);
        avatar.setTextColor(Color.parseColor("#4D88B3"));

        GradientDrawable fondoAvatar = new GradientDrawable();
        fondoAvatar.setShape(GradientDrawable.OVAL);
        fondoAvatar.setColor(Color.parseColor("#E4F2F8"));
        avatar.setBackground(fondoAvatar);

        // Nombre y subtítulo
        LinearLayout textos = new LinearLayout(requireContext());
        textos.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams textoParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                );

        textoParams.leftMargin = dp(12);
        textos.setLayoutParams(textoParams);

        TextView nombre = new TextView(requireContext());
        nombre.setText(nombreSeleccionado);
        nombre.setTextSize(15);
        nombre.setTypeface(Typeface.DEFAULT_BOLD);
        nombre.setTextColor(Color.parseColor("#1B3145"));
        nombre.setSingleLine(true);
        nombre.setEllipsize(android.text.TextUtils.TruncateAt.END);

        TextView subtitulo = new TextView(requireContext());
        subtitulo.setText(
                selectedTecnicoId > 0
                        ? "Técnico seleccionado"
                        : "Elige un técnico"
        );
        subtitulo.setTextSize(12);
        subtitulo.setTextColor(Color.parseColor("#7A92A3"));

        textos.addView(nombre);
        textos.addView(subtitulo);

        // Flecha desplegable
        TextView flecha = new TextView(requireContext());
        flecha.setText(tecnicosExpandido ? "⌃" : "⌄");
        flecha.setTextSize(25);
        flecha.setTextColor(Color.parseColor("#6E8798"));
        flecha.setGravity(Gravity.CENTER);

        fila.addView(avatar);
        fila.addView(textos);
        fila.addView(flecha);

        combo.addView(fila);
        binding.adminTecnicosContainer.addView(combo);

        // Abrir o cerrar opciones
        combo.setOnClickListener(v -> {
            tecnicosExpandido = !tecnicosExpandido;
            mostrarTecnicosInline();
        });

        // Mostrar técnicos solo si está desplegado
        if (tecnicosExpandido) {

            LinearLayout opciones = new LinearLayout(requireContext());
            opciones.setOrientation(LinearLayout.VERTICAL);

            opciones.setPadding(
                    0, dp(8), 0, 0
            );

            for (RptaObtenerUsuarios.Usuario tecnico : tecnicosDisponibles) {

                boolean seleccionado =
                        tecnico.getId() == selectedTecnicoId;

                opciones.addView(
                        crearCardTecnico(tecnico, seleccionado)
                );
            }

            binding.adminTecnicosContainer.addView(opciones);
        }
    }


    private View crearCardTecnico(RptaObtenerUsuarios.Usuario tecnico, boolean seleccionado) {
        MaterialCardView card = new MaterialCardView(requireContext());

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.bottomMargin = dp(10);
        card.setLayoutParams(cardParams);
        card.setRadius(dp(16));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(seleccionado
                ? Color.parseColor("#73A8D0")
                : Color.parseColor("#D9E6EE"));
        card.setCardBackgroundColor(seleccionado
                ? Color.parseColor("#EAF4FB")
                : Color.WHITE);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout fila = new LinearLayout(requireContext());
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView avatar = new TextView(requireContext());
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(dp(42), dp(42));
        avatar.setLayoutParams(avatarParams);
        avatar.setGravity(Gravity.CENTER);
        avatar.setText(obtenerIniciales(tecnico.getNombre()));
        avatar.setTextColor(Color.WHITE);
        avatar.setTextSize(14);
        avatar.setTypeface(Typeface.DEFAULT_BOLD);

        GradientDrawable avatarBg = new GradientDrawable();
        avatarBg.setShape(GradientDrawable.OVAL);
        avatarBg.setColor(Color.parseColor("#5C9B78"));
        avatar.setBackground(avatarBg);

        LinearLayout textos = new LinearLayout(requireContext());
        textos.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams textosParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
        );
        textosParams.leftMargin = dp(12);
        textos.setLayoutParams(textosParams);

        TextView nombre = new TextView(requireContext());
        nombre.setText(valorSeguro(tecnico.getNombre(), "Técnico"));
        nombre.setTextSize(16);
        nombre.setTextColor(Color.parseColor("#1B3145"));
        nombre.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitulo = new TextView(requireContext());
        subtitulo.setText("Técnico disponible");
        subtitulo.setTextSize(13);
        subtitulo.setTextColor(Color.parseColor("#6F8799"));

        TextView check = new TextView(requireContext());
        check.setText(seleccionado ? "✓" : "");
        check.setTextSize(20);
        check.setTextColor(Color.parseColor("#4D88B3"));
        check.setTypeface(Typeface.DEFAULT_BOLD);

        textos.addView(nombre);
        textos.addView(subtitulo);

        fila.addView(avatar);
        fila.addView(textos);
        fila.addView(check);

        card.addView(fila);

        card.setOnClickListener(v -> {
            selectedTecnicoId = tecnico.getId();
            tecnicosExpandido = false;
            mostrarTecnicosInline();
        });

        return card;
    }

    private void seleccionarPrioridad(String prioridad) {
        prioridadSeleccionada = prioridad;
        actualizarBotonesPrioridad();
    }

    private void actualizarBotonesPrioridad() {
        estilizarBotonPrioridad(binding.btnPriorityAlta, "Alta".equalsIgnoreCase(prioridadSeleccionada), "Alta");
        estilizarBotonPrioridad(binding.btnPriorityMedia, "Media".equalsIgnoreCase(prioridadSeleccionada), "Media");
        estilizarBotonPrioridad(binding.btnPriorityBaja, "Baja".equalsIgnoreCase(prioridadSeleccionada), "Baja");
    }

    private void estilizarBotonPrioridad(MaterialButton boton, boolean seleccionado, String prioridad) {
        int stroke = Color.parseColor("#D7E4ED");
        int bg = Color.WHITE;
        int fg = Color.parseColor("#5E7688");

        if (seleccionado) {
            if ("Alta".equalsIgnoreCase(prioridad)) {
                stroke = Color.parseColor("#D9867E");
                fg = Color.parseColor("#C86B63");
                bg = Color.parseColor("#FFF7F6");
            } else if ("Media".equalsIgnoreCase(prioridad)) {
                stroke = Color.parseColor("#D6A247");
                fg = Color.parseColor("#C38A15");
                bg = Color.parseColor("#FFF9ED");
            } else {
                stroke = Color.parseColor("#7BB08D");
                fg = Color.parseColor("#5C9B78");
                bg = Color.parseColor("#F4FBF6");
            }
        }

        boton.setStrokeColor(ColorStateList.valueOf(stroke));
        boton.setStrokeWidth(dp(1));
        boton.setBackgroundTintList(ColorStateList.valueOf(bg));
        boton.setTextColor(fg);
    }



    private void guardarCambiosAdmin() {

        if (incidenteFinalizado()) {
            Snackbar.make(
                    binding.getRoot(),
                    "Este incidente ya está finalizado y no admite modificaciones.",
                    Snackbar.LENGTH_LONG
            ).show();
            return;
        }

        boolean cambioPrioridad =
                !prioridadSeleccionada.equalsIgnoreCase(prioridadOriginal);

        boolean cambioTecnico =
                selectedTecnicoId > 0
                        && selectedTecnicoId != tecnicoOriginalId;

        // Verificar si hay cambios
        if (!cambioPrioridad && !cambioTecnico) {
            Snackbar.make(
                    binding.getRoot(),
                    "No hay cambios por guardar.",
                    Snackbar.LENGTH_SHORT
            ).show();
            return;
        }

        // Guardar prioridad primero
        if (cambioPrioridad) {
            guardarPrioridadAdmin(cambioTecnico);
        }
        // Si solo cambió el técnico
        else if (cambioTecnico) {
            asignarTecnico(selectedTecnicoId);
        }
    }


    private void guardarPrioridadAdmin(boolean asignarTecnicoDespues) {

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);

        String token = sharedPref.getString("TOKEN_JWT", "");

        Map<String, String> datos = new HashMap<>();
        datos.put("prioridad", prioridadSeleccionada);

        Call<RptaInsertarIncidente> call =
                api.cambiarPrioridadIncidente(
                        "JWT " + token,
                        idIncidenteActual,
                        datos
                );

        binding.btnGuardarCambios.setEnabled(false);

        call.enqueue(new Callback<RptaInsertarIncidente>() {

            @Override
            public void onResponse(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Response<RptaInsertarIncidente> response) {

                if (!isAdded() || binding == null) return;

                if (response.code() == 401) {
                    com.example.py_damb2026ii.util.SesionHelper
                            .cerrarSesionPorVencimiento(requireContext());
                    return;
                }

                RptaInsertarIncidente rpta = response.body();

                if (response.isSuccessful()
                        && rpta != null
                        && rpta.getCode() == 1) {

                    // Actualizar prioridad original
                    prioridadOriginal = prioridadSeleccionada;

                    binding.detailPriority.setText(prioridadSeleccionada);
                    aplicarChipPrioridad(
                            binding.detailPriority,
                            prioridadSeleccionada
                    );

                    // Si también cambió el técnico, asignarlo después
                    if (asignarTecnicoDespues) {

                        asignarTecnico(selectedTecnicoId);

                    } else {

                        android.widget.Toast.makeText(
                                requireContext(),
                                "Prioridad actualizada correctamente",
                                android.widget.Toast.LENGTH_SHORT
                        ).show();

                        androidx.navigation.NavController navController =
                                Navigation.findNavController(binding.getRoot());

                        if (!navController.popBackStack(
                                R.id.IncidentListFragment, false)) {

                            navController.navigate(R.id.IncidentListFragment);
                        }
                    }

                } else {

                    binding.btnGuardarCambios.setEnabled(true);

                    String mensaje = rpta != null
                            ? rpta.getMsge()
                            : "Error HTTP: " + response.code();

                    Snackbar.make(
                            binding.getRoot(),
                            valorSeguro(mensaje, "No se pudo actualizar la prioridad"),
                            Snackbar.LENGTH_LONG
                    ).show();
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Throwable throwable) {

                if (!isAdded() || binding == null) return;

                binding.btnGuardarCambios.setEnabled(true);

                Snackbar.make(
                        binding.getRoot(),
                        "Error de conexión: " + throwable.getMessage(),
                        Snackbar.LENGTH_LONG
                ).show();
            }
        });
    }



    private void cerrarIncidenteAdmin() {

        if ("Cerrado".equalsIgnoreCase(estadoActual)) {

            Snackbar.make(
                    binding.getRoot(),
                    "El incidente ya está cerrado.",
                    Snackbar.LENGTH_LONG
            ).show();

            return;
        }

        mostrarDialogoCambioEstadoAdmin("Cerrado");
    }


    private void reabrirIncidenteAdmin() {

        if (!"Resuelto".equalsIgnoreCase(estadoActual)
                && !"Cerrado".equalsIgnoreCase(estadoActual)) {

            Snackbar.make(
                    binding.getRoot(),
                    "El incidente no necesita ser reabierto.",
                    Snackbar.LENGTH_LONG
            ).show();

            return;
        }

        mostrarDialogoCambioEstadoAdmin("Abierto");
    }


    private void mostrarDialogoCambioEstadoAdmin(String nuevoEstado) {

        boolean esCierre = "Cerrado".equalsIgnoreCase(nuevoEstado);

        String titulo = esCierre
                ? "Cerrar incidente"
                : "Reabrir incidente";

        EditText inputComentario = new EditText(requireContext());

        inputComentario.setHint(
                esCierre
                        ? "Motivo del cierre"
                        : "Motivo de la reapertura"
        );

        inputComentario.setMinLines(3);

        inputComentario.setInputType(
                InputType.TYPE_CLASS_TEXT |
                        InputType.TYPE_TEXT_FLAG_MULTI_LINE
        );

        LinearLayout contenedor = new LinearLayout(requireContext());

        contenedor.setOrientation(LinearLayout.VERTICAL);
        contenedor.setPadding(dp(24), dp(8), dp(24), dp(8));

        contenedor.addView(inputComentario);

        AlertDialog dialogo = new AlertDialog.Builder(requireContext())
                .setTitle(titulo)
                .setView(contenedor)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Confirmar", null)
                .create();

        dialogo.setOnShowListener(d ->
                dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(v -> {

                            String comentario = inputComentario
                                    .getText()
                                    .toString()
                                    .trim();

                            if (comentario.isEmpty()) {

                                inputComentario.setError(
                                        "El comentario es obligatorio"
                                );

                                return;
                            }

                            enviarCambioEstado(
                                    nuevoEstado,
                                    comentario,
                                    dialogo
                            );
                        })
        );

        dialogo.show();
    }
    private void mostrarDialogoCambioEstado() {
        String nuevoEstado;

        if ("Abierto".equalsIgnoreCase(estadoActual)) {
            nuevoEstado = "En proceso";
        } else if ("En proceso".equalsIgnoreCase(estadoActual)) {
            nuevoEstado = "Resuelto";
        } else {
            return;
        }

        EditText inputComentario = new EditText(requireContext());
        inputComentario.setHint("Comentario obligatorio");
        inputComentario.setMinLines(3);
        inputComentario.setInputType(
                InputType.TYPE_CLASS_TEXT |
                        InputType.TYPE_TEXT_FLAG_MULTI_LINE
        );

        LinearLayout contenedor = new LinearLayout(requireContext());
        contenedor.setOrientation(LinearLayout.VERTICAL);
        contenedor.setPadding(dp(24), dp(8), dp(24), dp(8));
        contenedor.addView(inputComentario);

        AlertDialog dialogo = new AlertDialog.Builder(requireContext())
                .setTitle("Cambiar a " + nuevoEstado)
                .setView(contenedor)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", null)
                .create();

        dialogo.setOnShowListener(d ->
                dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(v -> {
                            String comentario = inputComentario.getText().toString().trim();

                            if (comentario.isEmpty()) {
                                inputComentario.setError("El comentario es obligatorio");
                                return;
                            }

                            enviarCambioEstado(nuevoEstado, comentario, dialogo);
                        })
        );

        dialogo.show();
    }

    private void enviarCambioEstado(
            String nuevoEstado,
            String comentario,
            AlertDialog dialogo) {

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);
        String token = sharedPref.getString("TOKEN_JWT", "");

        Map<String, String> datos = new HashMap<>();
        datos.put("estado", nuevoEstado);
        datos.put("comentario", comentario);

        Call<RptaInsertarIncidente> call =
                api.cambiarEstadoIncidente("JWT " + token, idIncidenteActual, datos);

        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);

        call.enqueue(new Callback<RptaInsertarIncidente>() {
            @Override
            public void onResponse(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Response<RptaInsertarIncidente> response) {

                if (!isAdded() || binding == null) {
                    dialogo.dismiss();
                    return;
                }

                if (response.code() == 401) {
                    dialogo.dismiss();
                    com.example.py_damb2026ii.util.SesionHelper.cerrarSesionPorVencimiento(requireContext());
                    return;
                }

                RptaInsertarIncidente rpta = response.body();

                if (response.isSuccessful() && rpta != null && rpta.getCode() == 1) {
                    dialogo.dismiss();

                    Snackbar.make(binding.getRoot(),
                            "Estado actualizado correctamente",
                            Snackbar.LENGTH_LONG).show();

                    cargarDetalle(idIncidenteActual);

                } else {
                    dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);

                    String mensaje = rpta != null
                            ? rpta.getMsge()
                            : "Error HTTP: " + response.code();

                    Snackbar.make(binding.getRoot(),
                            valorSeguro(mensaje, "Error al actualizar"),
                            Snackbar.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Throwable throwable) {

                if (!isAdded() || binding == null) {
                    dialogo.dismiss();
                    return;
                }

                dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);

                Snackbar.make(binding.getRoot(),
                        "Error de conexión: " + throwable.getMessage(),
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void enviarCambioEstadoDirecto(String nuevoEstado, String comentario) {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);
        String token = sharedPref.getString("TOKEN_JWT", "");

        Map<String, String> datos = new HashMap<>();
        datos.put("estado", nuevoEstado);
        datos.put("comentario", comentario);

        Call<RptaInsertarIncidente> call =
                api.cambiarEstadoIncidente("JWT " + token, idIncidenteActual, datos);

        call.enqueue(new Callback<RptaInsertarIncidente>() {
            @Override
            public void onResponse(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Response<RptaInsertarIncidente> response) {

                if (!isAdded() || binding == null) return;

                if (response.code() == 401) {
                    com.example.py_damb2026ii.util.SesionHelper.cerrarSesionPorVencimiento(requireContext());
                    return;
                }

                RptaInsertarIncidente rpta = response.body();

                if (response.isSuccessful() && rpta != null && rpta.getCode() == 1) {
                    Snackbar.make(binding.getRoot(),
                            "Incidente cerrado correctamente",
                            Snackbar.LENGTH_LONG).show();
                    cargarDetalle(idIncidenteActual);
                } else {
                    String mensaje = rpta != null
                            ? rpta.getMsge()
                            : "Error HTTP: " + response.code();

                    Snackbar.make(binding.getRoot(),
                            valorSeguro(mensaje, "No se pudo cerrar el incidente"),
                            Snackbar.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Throwable throwable) {

                if (!isAdded() || binding == null) return;

                Snackbar.make(binding.getRoot(),
                        "Error de conexión: " + throwable.getMessage(),
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void asignarTecnico(int idTecnico) {

        if (incidenteFinalizado()) {
            Snackbar.make(
                    binding.getRoot(),
                    "Este incidente ya está finalizado y no admite modificaciones.",
                    Snackbar.LENGTH_LONG
            ).show();
            return;
        }

        if (idIncidenteActual <= 0) {
            Snackbar.make(binding.getRoot(),
                    "No se ha seleccionado un incidente",
                    Snackbar.LENGTH_LONG).show();
            return;
        }

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);
        String token = sharedPref.getString("TOKEN_JWT", "");

        Map<String, Integer> datos = new HashMap<>();
        datos.put("id_tecnico", idTecnico);

        Call<RptaInsertarIncidente> call =
                api.asignarTecnico("JWT " + token, idIncidenteActual, datos);

        binding.btnGuardarCambios.setEnabled(false);

        call.enqueue(new Callback<RptaInsertarIncidente>() {
            @Override
            public void onResponse(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Response<RptaInsertarIncidente> response) {

                if (!isAdded() || binding == null) return;

                if (response.code() == 401) {
                    com.example.py_damb2026ii.util.SesionHelper.cerrarSesionPorVencimiento(requireContext());
                    return;
                }

                binding.btnGuardarCambios.setEnabled(true);

                RptaInsertarIncidente rpta = response.body();

                if (response.isSuccessful() && rpta != null && rpta.getCode() == 1) {

                    android.widget.Toast.makeText(
                            requireContext(),
                            "Cambios guardados correctamente",
                            android.widget.Toast.LENGTH_SHORT
                    ).show();

                    androidx.navigation.NavController navController =
                            Navigation.findNavController(binding.getRoot());

                    if (!navController.popBackStack(
                            R.id.IncidentListFragment, false)) {

                        navController.navigate(R.id.IncidentListFragment);
                    }

                } else {
                    String mensaje = rpta != null
                            ? rpta.getMsge()
                            : "Error HTTP: " + response.code();

                    Snackbar.make(binding.getRoot(),
                            valorSeguro(mensaje, "No se pudo asignar el técnico"),
                            Snackbar.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Throwable throwable) {

                if (!isAdded() || binding == null) return;

                binding.btnGuardarCambios.setEnabled(true);

                Snackbar.make(binding.getRoot(),
                        "Error de conexión: " + throwable.getMessage(),
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void aplicarChipPrioridad(TextView textView, String prioridad) {
        int bg = Color.parseColor("#F6E5E1");
        int fg = Color.parseColor("#D07B6B");

        if ("Media".equalsIgnoreCase(prioridad)) {
            bg = Color.parseColor("#F7EFD9");
            fg = Color.parseColor("#C38A15");
        } else if ("Baja".equalsIgnoreCase(prioridad)) {
            bg = Color.parseColor("#E4F2E8");
            fg = Color.parseColor("#5C9B78");
        }

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(dp(20));
        textView.setBackground(drawable);
        textView.setTextColor(fg);
    }

    private void aplicarChipEstado(TextView textView, String estado) {
        int bg = Color.parseColor("#EAF4FB");
        int fg = Color.parseColor("#4D88B3");

        if ("Resuelto".equalsIgnoreCase(estado) || "Cerrado".equalsIgnoreCase(estado)) {
            bg = Color.parseColor("#E7F3EA");
            fg = Color.parseColor("#5C9B78");
        } else if ("Abierto".equalsIgnoreCase(estado)) {
            bg = Color.parseColor("#EEF4F7");
            fg = Color.parseColor("#6C8698");
        }

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(dp(20));
        textView.setBackground(drawable);
        textView.setTextColor(fg);
    }

    private void mostrarError(String mensaje) {

        if (binding == null) return;

        if (!resumenLocalDisponible
                && !detalleServidorCargado) {

            binding.detailTitle.setText(
                    "Detalle no disponible"
            );

            binding.detailSubtitle.setText(
                    "Sin información guardada"
            );
        }

        Snackbar.make(
                binding.getRoot(),
                valorSeguro(mensaje, "Error desconocido"),
                Snackbar.LENGTH_LONG
        ).show();
    }

    private boolean esAdministrador() {
        String rol = sharedPref.getString("USER_ROLE", "");
        return "Administrador".equalsIgnoreCase(rol);
    }

    private String valorSeguro(String valor, String defecto) {
        return (valor != null && !valor.trim().isEmpty()) ? valor : defecto;
    }

    private String obtenerIniciales(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) return "TE";

        String[] partes = nombre.trim().split("\\s+");

        if (partes.length == 1) {
            return partes[0].substring(0, Math.min(2, partes[0].length())).toUpperCase();
        }

        return ("" + partes[0].charAt(0) + partes[1].charAt(0)).toUpperCase();
    }

    private String formatearFechaCliente(String fechaApi) {
        if (fechaApi == null || fechaApi.trim().isEmpty()) return "";

        try {
            SimpleDateFormat entrada =
                    new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.ENGLISH);
            entrada.setTimeZone(TimeZone.getTimeZone("GMT"));

            Date fecha = entrada.parse(fechaApi);

            if (fecha == null) return fechaApi;

            SimpleDateFormat salida =
                    new SimpleDateFormat("dd MMM yyyy · h:mm a", new Locale("es", "PE"));

            String resultado = salida.format(fecha);
            resultado = resultado.replace("AM", "a. m.").replace("PM", "p. m.");

            return resultado;
        } catch (Exception e) {
            return fechaApi;
        }
    }


    private void solicitarPermisoYIniciarSeguimiento() {

        if (!isAdded() || idIncidenteActual <= 0) return;

        boolean permisoPreciso =
                ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        boolean permisoAproximado =
                ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        if (permisoPreciso || permisoAproximado) {

            iniciarServicioGPS();
            return;
        }

        if (!solicitudGpsEnCurso) {

            solicitudGpsEnCurso = true;

            requestPermissions(
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    REQUEST_GPS_PERMISSION
            );
        }
    }




    private void iniciarServicioGPS() {

        if (!isAdded() || idIncidenteActual <= 0) return;

        // Obtener el token de la sesión actual
        String token = sharedPref.getString("TOKEN_JWT", "");

        Intent intent = new Intent(
                requireContext(),
                UbicacionTecnicoService.class
        );

        intent.setAction(UbicacionTecnicoService.ACTION_INICIAR);

        intent.putExtra(
                UbicacionTecnicoService.EXTRA_ID_INCIDENTE,
                idIncidenteActual
        );

        intent.putExtra(
                UbicacionTecnicoService.EXTRA_CODIGO_INCIDENTE,
                codigoIncidenteActual
        );

        intent.putExtra(
                UbicacionTecnicoService.EXTRA_TOKEN,
                token
        );

        try {

            ContextCompat.startForegroundService(
                    requireContext(),
                    intent
            );

            Snackbar.make(
                    binding.getRoot(),
                    "Compartiendo ubicación durante la atención.",
                    Snackbar.LENGTH_LONG
            ).show();

        } catch (Exception e) {

            Snackbar.make(
                    binding.getRoot(),
                    "No se pudo iniciar el seguimiento GPS: " + e.getMessage(),
                    Snackbar.LENGTH_LONG
            ).show();
        }
    }



    private void detenerServicioGPS() {

        if (!isAdded()) return;

        Intent intent = new Intent(
                requireContext(),
                UbicacionTecnicoService.class
        );

        intent.setAction(UbicacionTecnicoService.ACTION_DETENER);

        intent.putExtra(
                UbicacionTecnicoService.EXTRA_ID_INCIDENTE,
                idIncidenteActual
        );

        requireContext().startService(intent);
    }


    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode != REQUEST_GPS_PERMISSION) return;

        solicitudGpsEnCurso = false;

        boolean permisoPreciso =
                ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        boolean permisoAproximado =
                ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        if (permisoPreciso || permisoAproximado) {

            if ("Técnico".equalsIgnoreCase(
                    sharedPref.getString("USER_ROLE", ""))
                    && "En proceso".equalsIgnoreCase(estadoActual)) {

                iniciarServicioGPS();
            }

        } else {

            if (binding != null) {

                Snackbar.make(
                        binding.getRoot(),
                        "Sin permiso GPS. El incidente seguirá funcionando, pero no compartirás tu ubicación.",
                        Snackbar.LENGTH_LONG
                ).show();
            }
        }
    }

    private String construirUrlFoto(String ruta) {

        String base = getString(R.string.dominioWS);

        if (!base.endsWith("/")) {
            base += "/";
        }

        if (ruta.startsWith("/")) {
            ruta = ruta.substring(1);
        }

        return base + ruta;
    }
    private void mostrarFotos(List<RptaDetalleIncidente.Foto> fotos) {

        if (binding == null) return;

        LinearLayout contenedor = binding.detailFotosContainer;

        contenedor.removeAllViews();

        if (fotos == null || fotos.isEmpty()) {
            binding.detailFotosCard.setVisibility(View.GONE);
            return;
        }

        int contador = 1;

        for (RptaDetalleIncidente.Foto foto : fotos) {

            if (foto == null ||
                    foto.ruta_archivo == null ||
                    foto.ruta_archivo.trim().isEmpty()) {
                continue;
            }

            binding.detailFotosCard.setVisibility(View.VISIBLE);

            // Título de la fotografía
            TextView titulo = new TextView(requireContext());

            titulo.setText("Fotografía " + contador);
            titulo.setTextColor(Color.parseColor("#5B7487"));
            titulo.setTextSize(13);

            LinearLayout.LayoutParams tituloParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            tituloParams.bottomMargin = dp(8);

            contenedor.addView(titulo, tituloParams);

            // Imagen
            ImageView imagen = new ImageView(requireContext());

            LinearLayout.LayoutParams imagenParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(190)
                    );

            imagenParams.bottomMargin = dp(16);

            imagen.setLayoutParams(imagenParams);
            imagen.setScaleType(ImageView.ScaleType.CENTER_CROP);

            imagen.setBackground(
                    new ColorDrawable(Color.parseColor("#EAF4FB"))
            );

            contenedor.addView(imagen);

            // Dirección de la imagen en PythonAnywhere
            String url = construirUrlFoto(foto.ruta_archivo);

            Glide.with(this)
                    .load(url)
                    .placeholder(new ColorDrawable(Color.LTGRAY))
                    .error(new ColorDrawable(Color.LTGRAY))
                    .centerCrop()
                    .into(imagen);

            contador++;
        }

        if (contador == 1) {
            binding.detailFotosCard.setVisibility(View.GONE);
        }
    }


    private int dp(int valor) {
        return (int) (valor * requireContext().getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void verificarActivoEscaneado(String codigoQR, Integer idActivoEsperado) {
        if (idActivoEsperado == null || idActivoEsperado <= 0) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Verificación de Equipo")
                    .setMessage("Este incidente no tiene un equipo asociado")
                    .setPositiveButton("Aceptar", null)
                    .show();
            return;
        }

        JCPyAnyApi api = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(JCPyAnyApi.class);

        String token = sharedPref.getString("TOKEN_JWT", "");
        api.obtenerActivoQR("JWT " + token, codigoQR).enqueue(new Callback<RptaObtenerActivoQR>() {
            @Override
            public void onResponse(@NonNull Call<RptaObtenerActivoQR> call, @NonNull Response<RptaObtenerActivoQR> response) {
                if (!isAdded() || binding == null) return;
                if (response.code() == 401) {
                    SesionHelper.cerrarSesionPorVencimiento(requireContext());
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    Snackbar.make(binding.getRoot(), "Activo no encontrado", Snackbar.LENGTH_SHORT).show();
                    return;
                }
                RptaObtenerActivoQR rpta = response.body();
                if (rpta.getCode() == 1 && rpta.getData() != null) {
                    RptaObtenerActivoQR.ActivoQR activo = rpta.getData();
                    String mensaje;
                    if (activo.id == idActivoEsperado) {
                        mensaje = "Equipo correcto: " + activo.nombre;
                    } else {
                        mensaje = "El equipo escaneado no coincide con el del incidente";
                    }
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Verificación de Equipo")
                            .setMessage(mensaje)
                            .setPositiveButton("Aceptar", null)
                            .show();
                } else {
                    Snackbar.make(binding.getRoot(), rpta.getMsge() != null ? rpta.getMsge() : "Activo no encontrado", Snackbar.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<RptaObtenerActivoQR> call, @NonNull Throwable t) {
                if (!isAdded() || binding == null) return;
                Snackbar.make(binding.getRoot(), "Error de red al verificar", Snackbar.LENGTH_SHORT).show();
            }


        });
    }

    private void actualizarSlaDetalle(
            RptaDetalleIncidente.Incidente incidente
    ) {

        long fechaRegistro = SlaHelper.parsearFecha(
                incidente.fecha_registro
        );

        if (fechaRegistro <= 0) {
            binding.detailSla.setText("SLA: fecha no disponible");
            binding.detailSla.setTextColor(SlaHelper.COLOR_GRIS);
            return;
        }

        long ahora = System.currentTimeMillis();

        int estadoSla = SlaHelper.calcularSla(
                incidente.prioridad,
                incidente.estado,
                fechaRegistro,
                ahora
        );

        binding.detailSla.setText(
                SlaHelper.textoSla(
                        estadoSla,
                        incidente.prioridad,
                        fechaRegistro,
                        ahora
                )
        );

        binding.detailSla.setTextColor(
                SlaHelper.colorSla(estadoSla)
        );
    }


    private void abrirRutaSucursal() {

        if (binding == null) return;

        if (latitudSucursalActual == null ||
                longitudSucursalActual == null) {

            Snackbar.make(
                    binding.getRoot(),
                    "La sucursal no tiene coordenadas registradas",
                    Snackbar.LENGTH_LONG
            ).show();

            return;
        }

        double lat = latitudSucursalActual;
        double lon = longitudSucursalActual;

        if (Double.isNaN(lat) || Double.isNaN(lon) ||
                Double.isInfinite(lat) || Double.isInfinite(lon) ||
                lat < -90 || lat > 90 ||
                lon < -180 || lon > 180) {

            Snackbar.make(
                    binding.getRoot(),
                    "Las coordenadas de la sucursal no son válidas",
                    Snackbar.LENGTH_LONG
            ).show();

            return;
        }

        Uri uri = Uri.parse(
                "https://www.google.com/maps/dir/?api=1"
                        + "&destination=" + lat + "," + lon
                        + "&travelmode=driving"
        );

        Intent intent = new Intent(
                Intent.ACTION_VIEW,
                uri
        );

        try {

            startActivity(intent);

        } catch (Exception e) {

            Snackbar.make(
                    binding.getRoot(),
                    "No se pudo abrir Google Maps",
                    Snackbar.LENGTH_LONG
            ).show();
        }
    }


    @Override
    public void onDestroy() {
        historialExecutor.shutdown();
        super.onDestroy();
    }




    private void prepararDetalleVacio() {

        binding.detailCode.setText("");

        binding.detailSubtitle.setText("Cargando información...");
        binding.detailSubtitle.setVisibility(View.VISIBLE);

        binding.detailTitle.setText("Cargando incidente...");
        binding.detailDescription.setText("");

        binding.detailSolicitante.setText("—");
        binding.detailTecnico.setText("—");
        binding.detailCategoria.setText("—");
        binding.detailSucursal.setText("—");

        binding.detailFecha.setText("");

        binding.detailPriority.setText("");
        binding.detailStatus.setText("");

        binding.detailSla.setText("");
        binding.detailSla.setVisibility(View.GONE);

        binding.detailActivoCard.setVisibility(View.GONE);
        binding.detailFotosCard.setVisibility(View.GONE);

        binding.layoutAdminSection.setVisibility(View.GONE);
        binding.layoutTecnicoAcciones.setVisibility(View.GONE);
        binding.btnComoLlegar.setVisibility(View.GONE);

        binding.detailHistorialContainer.removeAllViews();
    }


    private void cargarResumenLocal(int idIncidente) {

        String usuario = sharedPref.getString(
                "USER_NAME", ""
        ).trim();

        if (usuario.isEmpty()) return;

        Context contexto =
                requireContext().getApplicationContext();

        historialExecutor.execute(() -> {

            try {

                List<IncidenteEntity> guardados =
                        AppDatabase.getInstance(contexto)
                                .incidenteDao()
                                .getIncidentesPorUsuario(usuario);

                IncidenteEntity encontrado = null;

                for (IncidenteEntity item : guardados) {

                    if (item.id == idIncidente) {
                        encontrado = item;
                        break;
                    }
                }

                IncidenteEntity resultado = encontrado;

                historialHandler.post(() -> {

                    if (!isAdded() || binding == null) return;

                    if (idIncidenteActual != idIncidente) return;

                    if (detalleServidorCargado) return;

                    if (!usuario.equals(
                            sharedPref.getString("USER_NAME", "").trim()
                    )) return;

                    if (resultado != null) {

                        resumenLocalDisponible = true;
                        mostrarResumenLocal(resultado);
                    }

                });

            } catch (Exception e) {

                Log.e(
                        "INCIDENTE_ROOM",
                        "Error recuperando incidente", e
                );
            }
        });
    }


    // Mostrar solamente información disponible en Room
    private void mostrarResumenLocal(IncidenteEntity incidente) {

        binding.detailCode.setText(
                valorSeguro(incidente.codigo, "Código no disponible")
        );

        binding.detailSubtitle.setText(
                "Datos guardados en este dispositivo"
        );

        binding.detailTitle.setText(
                valorSeguro(incidente.titulo, "Sin título")
        );

        binding.detailDescription.setText(
                valorSeguro(incidente.descripcion, "Sin descripción")
        );

        binding.detailSolicitante.setText(
                valorSeguro(incidente.solicitante, "Sin información")
        );

        binding.detailTecnico.setText(
                valorSeguro(incidente.tecnico, "Sin asignar")
        );

        binding.detailCategoria.setText(
                valorSeguro(incidente.categoria, "Sin categoría")
        );

        binding.detailSucursal.setText(
                valorSeguro(incidente.sucursal, "Sin sucursal")
        );

        binding.detailFecha.setText(
                formatearFechaCliente(incidente.fecha_registro)
        );

        String prioridad = valorSeguro(
                incidente.prioridad, "Media"
        );

        String estado = valorSeguro(
                incidente.estado, "Abierto"
        );

        binding.detailPriority.setText(prioridad);
        binding.detailStatus.setText(estado);

        aplicarChipPrioridad(binding.detailPriority, prioridad);
        aplicarChipEstado(binding.detailStatus, estado);

        codigoIncidenteActual = incidente.codigo != null
                ? incidente.codigo.trim()
                : "";

        // SLA calculado con los datos guardados
        long fecha = SlaHelper.parsearFecha(
                incidente.fecha_registro
        );

        if (fecha > 0) {

            long ahora = System.currentTimeMillis();

            int sla = SlaHelper.calcularSla(
                    prioridad,
                    estado,
                    fecha,
                    ahora
            );

            binding.detailSla.setText(
                    SlaHelper.textoSla(
                            sla,
                            prioridad,
                            fecha,
                            ahora
                    )
            );

            binding.detailSla.setTextColor(
                    SlaHelper.colorSla(sla)
            );

            binding.detailSla.setVisibility(View.VISIBLE);
        }

        // Sin conexión no mostramos acciones remotas
        binding.layoutAdminSection.setVisibility(View.GONE);
        binding.layoutTecnicoAcciones.setVisibility(View.GONE);
        binding.btnComoLlegar.setVisibility(View.GONE);
    }


    private void guardarActivoLocal(
            int idIncidente,
            RptaDetalleIncidente.Incidente incidente
    ) {

        if (incidente == null) return;

        int idUsuario = sharedPref.getInt("USER_ID", -1);

        if (idUsuario <= 0) return;

        String usuarioCache = String.valueOf(idUsuario);

        Context contexto =
                requireContext().getApplicationContext();

        ActivoIncidenteEntity activo = null;

        if (incidente.id_activo != null
                && incidente.id_activo > 0) {

            activo = new ActivoIncidenteEntity();

            activo.id_incidente = idIncidente;
            activo.id_usuario_cache = usuarioCache;
            activo.id_activo = incidente.id_activo;

            activo.nombre = incidente.activo_nombre;
            activo.codigo_qr = incidente.activo_codigo_qr;
            activo.tipo = incidente.activo_tipo;
            activo.estado = incidente.activo_estado;
        }

        ActivoIncidenteEntity activoFinal = activo;

        historialExecutor.execute(() -> {

            try {

                if (sharedPref.getInt("USER_ID", -1) != idUsuario) {
                    return;
                }

                AppDatabase db =
                        AppDatabase.getInstance(contexto);

                if (activoFinal != null) {

                    db.activoIncidenteDao().guardar(activoFinal);

                    Log.d(
                            "ACTIVO_ROOM",
                            "Activo guardado para INC-" + idIncidente
                    );

                } else {

                    // Si el incidente ya no tiene activo,
                    // eliminar la asociación anterior.
                    db.activoIncidenteDao().eliminar(
                            idIncidente,
                            usuarioCache
                    );
                }

            } catch (Exception e) {

                Log.e(
                        "ACTIVO_ROOM",
                        "Error guardando activo",
                        e
                );
            }
        });
    }



    private void cargarActivoLocal(int idIncidente) {

        int idUsuario = sharedPref.getInt("USER_ID", -1);

        if (idUsuario <= 0) return;

        String usuarioCache = String.valueOf(idUsuario);

        Context contexto =
                requireContext().getApplicationContext();

        historialExecutor.execute(() -> {

            try {

                ActivoIncidenteEntity activo =
                        AppDatabase.getInstance(contexto)
                                .activoIncidenteDao()
                                .obtener(
                                        idIncidente,
                                        usuarioCache
                                );

                historialHandler.post(() -> {

                    if (!isAdded() || binding == null) return;

                    if (idIncidenteActual != idIncidente) return;

                    if (sharedPref.getInt("USER_ID", -1) != idUsuario) {
                        return;
                    }

                    // No sobrescribir la respuesta actual de Flask
                    if (detalleServidorCargado) return;

                    if (activo == null) {

                        binding.detailActivoCard.setVisibility(
                                View.GONE
                        );

                        return;
                    }

                    // Mostrar activo guardado
                    binding.detailActivoCard.setVisibility(
                            View.VISIBLE
                    );

                    binding.detailActivoNombre.setText(
                            valorSeguro(
                                    activo.nombre,
                                    "Nombre no disponible"
                            )
                    );

                    binding.detailActivoCodigoQr.setText(
                            valorSeguro(
                                    activo.codigo_qr,
                                    "Sin código QR"
                            )
                    );

                    binding.detailActivoTipo.setText(
                            valorSeguro(
                                    activo.tipo,
                                    "Sin tipo"
                            )
                    );

                    binding.detailActivoEstado.setText(
                            valorSeguro(
                                    activo.estado,
                                    "Sin estado"
                            )
                    );

                });

            } catch (Exception e) {

                Log.e(
                        "ACTIVO_ROOM",
                        "Error recuperando activo",
                        e
                );
            }
        });
    }


}