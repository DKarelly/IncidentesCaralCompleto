package com.example.py_damb2026ii;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.bumptech.glide.Glide;
import com.example.py_damb2026ii.databinding.FragmentIncidentDetailBinding;
import com.example.py_damb2026ii.repository.FotoDto;
import com.example.py_damb2026ii.repository.HistorialDto;
import com.example.py_damb2026ii.repository.IncidenteDetalleDto;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SucursalDto;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.repository.UsuarioDto;
import com.example.py_damb2026ii.util.FechaHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import kotlin.Unit;

/**
 * IncidentDetailFragment
 * Vista detallada de un incidente de TI específico.
 */
public class IncidentDetailFragment extends Fragment {

    private FragmentIncidentDetailBinding binding;
    private SharedPreferences sharedPref;
    private String idIncidenteActual = "";
    private String sucursalIdActual = "";
    private String prioridadSeleccionada = "Media";
    private List<UsuarioDto> tecnicosList = new ArrayList<>();
    private Spinner tecnicoSpinner;

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState) {

        binding = FragmentIncidentDetailBinding.inflate(inflater, container, false);
        sharedPref = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);

        if (getArguments() != null) {
            idIncidenteActual = getArguments().getString("id_incidente", "");
        }

        binding.btnCambiarEstado.setOnClickListener(v -> mostrarDialogoCambioEstado());
        binding.btnCerrarIncidente.setOnClickListener(v -> mostrarDialogoCerrarReabrir("Cerrado"));
        binding.btnReabrirIncidente.setOnClickListener(v -> mostrarDialogoCerrarReabrir("Abierto"));
        binding.btnGuardarCambios.setOnClickListener(v -> guardarCambiosAdmin());

        binding.btnPriorityAlta.setOnClickListener(v -> seleccionarPrioridad("Alta"));
        binding.btnPriorityMedia.setOnClickListener(v -> seleccionarPrioridad("Media"));
        binding.btnPriorityBaja.setOnClickListener(v -> seleccionarPrioridad("Baja"));

        binding.btnComoLlegar.setVisibility(View.VISIBLE);
        binding.btnVerEnMapa.setVisibility(View.VISIBLE);
        binding.btnComoLlegar.setOnClickListener(v -> abrirRutaSucursal());
        binding.btnVerEnMapa.setOnClickListener(v -> verEnMapa());

        if (!idIncidenteActual.isEmpty()) {
            cargarDetalle(idIncidenteActual);
            verificarPermisosYUI();
        } else {
            binding.detailTitle.setText("No se seleccionó un incidente");
        }

        return binding.getRoot();
    }

    private void abrirRutaSucursal() {
        if (sucursalIdActual.isEmpty()) {
            Snackbar.make(binding.getRoot(), "La sucursal no tiene ubicación registrada", Snackbar.LENGTH_SHORT).show();
            return;
        }
        SupabaseIncidentRepository.INSTANCE.listarSucursales(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<SucursalDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<SucursalDto> data) {
                        if (!isAdded() || binding == null) return;
                        SucursalDto encontrada = null;
                        for (SucursalDto s : data) {
                            if (s.getId().equals(sucursalIdActual)) {
                                encontrada = s;
                                break;
                            }
                        }
                        if (encontrada != null && encontrada.getLat() != 0.0 && encontrada.getLng() != 0.0) {
                            double lat = encontrada.getLat();
                            double lon = encontrada.getLng();
                            Uri uri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" + lat + "," + lon);
                            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                            try {
                                startActivity(intent);
                            } catch (Exception e) {
                                Snackbar.make(binding.getRoot(), "No hay una aplicación de mapas disponible", Snackbar.LENGTH_SHORT).show();
                            }
                        } else {
                            Snackbar.make(binding.getRoot(), "La sucursal no tiene ubicación registrada", Snackbar.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        Snackbar.make(binding.getRoot(), "No se pudo obtener la ubicación de la sucursal", Snackbar.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void verEnMapa() {
        if (sucursalIdActual.isEmpty()) {
            Snackbar.make(binding.getRoot(), "Sucursal no disponible", Snackbar.LENGTH_SHORT).show();
            return;
        }
        Bundle args = new Bundle();
        args.putString("sucursal_id", sucursalIdActual);
        NavHostFragment.findNavController(this).navigate(R.id.MapFragment, args);
    }

    private void verificarPermisosYUI() {
        String rol = sharedPref.getString("USER_ROLE", "").trim();
        boolean esAdmin = "ADMIN_GLOBAL".equalsIgnoreCase(rol) || "ADMIN_EMPRESA".equalsIgnoreCase(rol) || "Administrador".equalsIgnoreCase(rol);
        boolean esTecnico = "TECNICO".equalsIgnoreCase(rol) || "Técnico".equalsIgnoreCase(rol);

        binding.layoutAdminSection.setVisibility(esAdmin ? View.VISIBLE : View.GONE);
        binding.layoutTecnicoAcciones.setVisibility(esTecnico ? View.VISIBLE : View.GONE);

        if (esAdmin) {
            configurarSpinnerTecnicos();
        }
    }

    private void configurarSpinnerTecnicos() {
        binding.adminTecnicosContainer.removeAllViews();
        tecnicoSpinner = new Spinner(requireContext());
        binding.adminTecnicosContainer.addView(tecnicoSpinner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        SupabaseIncidentRepository.INSTANCE.listarTecnicos(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<UsuarioDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<UsuarioDto> data) {
                        if (!isAdded() || binding == null) return;
                        tecnicosList = data;
                        List<String> nombres = new ArrayList<>();
                        nombres.add("Seleccionar técnico...");
                        for (UsuarioDto u : data) {
                            nombres.add(u.getNombre() + " (" + u.getCorreo() + ")");
                        }
                        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                                requireContext(), android.R.layout.simple_spinner_item, nombres
                        );
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                        tecnicoSpinner.setAdapter(adapter);
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        mostrarError("Error cargando técnicos: " + message);
                    }
                }
        );
    }

    private void seleccionarPrioridad(String prioridad) {
        prioridadSeleccionada = prioridad;
        actualizarBotonesPrioridad();
    }

    private void actualizarBotonesPrioridad() {
        estilizarBotonPrioridad(binding.btnPriorityAlta, "Alta".equalsIgnoreCase(prioridadSeleccionada));
        estilizarBotonPrioridad(binding.btnPriorityMedia, "Media".equalsIgnoreCase(prioridadSeleccionada));
        estilizarBotonPrioridad(binding.btnPriorityBaja, "Baja".equalsIgnoreCase(prioridadSeleccionada));
    }

    private void estilizarBotonPrioridad(com.google.android.material.button.MaterialButton boton, boolean seleccionado) {
        boton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(seleccionado ? androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_green) : androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_soft_green)));
        boton.setTextColor(seleccionado ? Color.WHITE : androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_green));
    }

    private void cargarDetalle(String idIncidente) {
        SupabaseIncidentRepository.INSTANCE.obtenerDetalle(
                idIncidente,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<IncidenteDetalleDto>() {
                    @Override
                    public void onSuccess(@NonNull IncidenteDetalleDto detalle) {
                        if (!isAdded() || binding == null) return;

                        sucursalIdActual = detalle.getSucursalId() != null ? detalle.getSucursalId() : "";

                        binding.detailTitle.setText(detalle.getTitulo());
                        binding.detailCode.setText(detalle.getCodigo());
                        binding.detailCategoria.setText("Categoría: " + detalle.getCategoria());
                        binding.detailSucursal.setText("Sucursal: " + valorSeguro(detalle.getSucursalNombre(), "—"));
                        binding.detailSolicitante.setText("Solicitante: " + valorSeguro(detalle.getSolicitanteNombre(), "Sin asignar"));
                        binding.detailTecnico.setText("Técnico: " + valorSeguro(detalle.getTecnicoNombre(), "Sin asignar"));
                        binding.detailFecha.setText("Registrado: " + formatearFechaCliente(detalle.getFechaRegistro()));
                        binding.detailDescription.setText(detalle.getDescripcion());
                        binding.detailStatus.setText(detalle.getEstado());

                        prioridadSeleccionada = detalle.getPrioridad();
                        actualizarBotonesPrioridad();

                        if (detalle.getActivoId() != null) {
                            binding.detailActivoCard.setVisibility(View.VISIBLE);
                            binding.detailActivoNombre.setText(valorSeguro(detalle.getActivoNombre(), "Activo"));
                            binding.detailActivoCodigoQr.setText(valorSeguro(detalle.getActivoCodigoQr(), "Sin QR"));
                        } else {
                            binding.detailActivoCard.setVisibility(View.GONE);
                        }

                        mostrarHistorial(detalle.getHistorial());
                        mostrarFotos(detalle.getFotos());
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        mostrarError(message);
                    }
                }
        );
    }

    private void mostrarHistorial(List<HistorialDto> historial) {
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

        List<HistorialDto> lista = new ArrayList<>(historial);
        Collections.reverse(lista);

        for (int i = 0; i < lista.size(); i++) {
            HistorialDto cambio = lista.get(i);
            contenedor.addView(crearItemHistorial(cambio, i < lista.size() - 1));
        }
    }

    private View crearItemHistorial(HistorialDto cambio, boolean mostrarLinea) {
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
        titulo.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.textPrimary));
        titulo.setTextSize(14);
        titulo.setTypeface(Typeface.DEFAULT_BOLD);

        TextView comentario = new TextView(requireContext());
        comentario.setText(valorSeguro(cambio.getComentario(), "Sin comentario"));
        comentario.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.textSecondary));
        comentario.setTextSize(12);
        comentario.setPadding(0, dp(4), 0, 0);

        TextView info = new TextView(requireContext());
        info.setText(valorSeguro(cambio.getUsuarioNombre(), "Usuario") + " · " + formatearFechaCliente(cambio.getCreadoEn()));
        info.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_green));
        info.setTextSize(11);
        info.setPadding(0, dp(4), 0, 0);

        contenido.addView(titulo);
        contenido.addView(comentario);
        contenido.addView(info);

        fila.addView(timeline);
        fila.addView(contenido);

        return fila;
    }

    private String obtenerTituloHistorial(HistorialDto cambio) {
        String ant = cambio.getEstadoAnterior() != null ? cambio.getEstadoAnterior() : "Creado";
        String nue = cambio.getEstadoNuevo();
        return ant + " → " + nue;
    }

    private void mostrarFotos(List<FotoDto> fotos) {
        if (fotos == null || fotos.isEmpty()) {
            binding.detailFotosCard.setVisibility(View.GONE);
            return;
        }
        binding.detailFotosCard.setVisibility(View.VISIBLE);
        binding.detailFotosContainer.removeAllViews();

        for (FotoDto foto : fotos) {
            ImageView img = new ImageView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(110),
                    dp(110)
            );
            lp.rightMargin = dp(8);
            img.setLayoutParams(lp);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setBackgroundColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_soft_green));

            SupabaseIncidentRepository.INSTANCE.obtenerUrlFirmada(
                    foto.getRutaArchivo(),
                    androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                    new ResultCallback<String>() {
                        @Override
                        public void onSuccess(@NonNull String url) {
                            if (!isAdded() || binding == null) return;
                            Glide.with(requireContext()).load(url).into(img);
                        }

                        @Override
                        public void onError(@NonNull String message, boolean authExpired) {}
                    }
            );

            binding.detailFotosContainer.addView(img);
        }
    }

    private void mostrarDialogoCambioEstado() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Cambiar estado del incidente");

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(10), dp(20), dp(10));

        final Spinner spinner = new Spinner(requireContext());
        List<String> estados = new ArrayList<>();
        estados.add("Abierto");
        estados.add("En proceso");
        estados.add("Resuelto");
        estados.add("Cerrado");
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_item, estados
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);

        final EditText inputComentario = new EditText(requireContext());
        inputComentario.setHint("Comentario obligatorio...");

        layout.addView(spinner);
        layout.addView(inputComentario);
        builder.setView(layout);

        builder.setPositiveButton("Guardar", (dialog, which) -> {
            String nuevoEstado = spinner.getSelectedItem().toString();
            String comentario = inputComentario.getText().toString().trim();
            if (comentario.isEmpty()) {
                mostrarError("El comentario es obligatorio para cambiar de estado.");
                return;
            }
            ejecutarCambioEstado(nuevoEstado, comentario);
        });
        builder.setNegativeButton("Cancelar", null);
        builder.show();
    }

    private void ejecutarCambioEstado(String estadoNuevo, String comentario) {
        SupabaseIncidentRepository.INSTANCE.cambiarEstado(
                idIncidenteActual,
                estadoNuevo,
                comentario,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<Unit>() {
                    @Override
                    public void onSuccess(@NonNull Unit data) {
                        if (!isAdded() || binding == null) return;
                        Snackbar.make(binding.getRoot(), "Estado actualizado correctamente", Snackbar.LENGTH_SHORT).show();
                        cargarDetalle(idIncidenteActual);
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        mostrarError(message);
                    }
                }
        );
    }

    private void mostrarDialogoCerrarReabrir(String estadoNuevo) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle(estadoNuevo.equals("Cerrado") ? "Cerrar incidente" : "Reabrir incidente");

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(10), dp(20), dp(10));

        final EditText inputComentario = new EditText(requireContext());
        inputComentario.setHint("Comentario obligatorio...");
        layout.addView(inputComentario);
        builder.setView(layout);

        builder.setPositiveButton("Confirmar", (dialog, which) -> {
            String comentario = inputComentario.getText().toString().trim();
            if (comentario.isEmpty()) {
                mostrarError("El comentario es obligatorio.");
                return;
            }
            ejecutarCambioEstado(estadoNuevo, comentario);
        });
        builder.setNegativeButton("Cancelar", null);
        builder.show();
    }

    private void guardarCambiosAdmin() {
        String comentario = "Actualización de administrador";

        if (tecnicoSpinner != null && tecnicoSpinner.getSelectedItemPosition() > 0) {
            int pos = tecnicoSpinner.getSelectedItemPosition() - 1;
            UsuarioDto tecnicoSel = tecnicosList.get(pos);
            SupabaseIncidentRepository.INSTANCE.asignarTecnico(
                    idIncidenteActual,
                    tecnicoSel.getId(),
                    androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                    new ResultCallback<Unit>() {
                        @Override
                        public void onSuccess(@NonNull Unit data) {
                            if (!isAdded() || binding == null) return;
                            aplicarCambiosPrioridadYComentario(comentario);
                        }

                        @Override
                        public void onError(@NonNull String message, boolean authExpired) {
                            if (!isAdded() || binding == null) return;
                            if (authExpired) {
                                SesionHelper.cerrarSesionPorVencimiento(requireContext());
                                return;
                            }
                            mostrarError(message);
                        }
                    }
            );
        } else {
            aplicarCambiosPrioridadYComentario(comentario);
        }
    }

    private void aplicarCambiosPrioridadYComentario(String comentario) {
        SupabaseIncidentRepository.INSTANCE.cambiarPrioridad(
                idIncidenteActual,
                prioridadSeleccionada,
                comentario,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<Unit>() {
                    @Override
                    public void onSuccess(@NonNull Unit data) {
                        if (!isAdded() || binding == null) return;
                        Snackbar.make(binding.getRoot(), "Cambios guardados correctamente", Snackbar.LENGTH_SHORT).show();
                        cargarDetalle(idIncidenteActual);
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        mostrarError(message);
                    }
                }
        );
    }

    private int dp(int val) {
        return (int) (val * getResources().getDisplayMetrics().density);
    }

    private String valorSeguro(String valor, String defecto) {
        return (valor != null && !valor.trim().isEmpty()) ? valor : defecto;
    }

    private String formatearFechaCliente(String fechaIso) {
        return FechaHelper.formatearFecha(fechaIso);
    }

    private void mostrarError(String mensaje) {
        if (binding == null) return;
        Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
