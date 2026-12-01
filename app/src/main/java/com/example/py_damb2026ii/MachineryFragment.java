package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.py_damb2026ii.databinding.FragmentMachineryBinding;
import com.example.py_damb2026ii.repository.MantenimientoDto;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.util.FechaHelper;
import com.example.py_damb2026ii.util.QrHelper;
import com.example.py_damb2026ii.util.RolHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import kotlin.Unit;

/**
 * MachineryFragment
 * Pantalla para la gestión y control de maquinaria, filtros de búsqueda, estado y registro de mantenimiento móvil vía QR (Migración 40).
 */
public class MachineryFragment extends Fragment {

    private FragmentMachineryBinding binding;
    private MantenimientoAdapter adapter;
    private SharedPreferences sharedPref;

    private final List<MantenimientoDto> listaMantenimientos = new ArrayList<>();
    private String filtroEstado = "TODOS";
    private String filtroBusqueda = "";

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentMachineryBinding.inflate(inflater, container, false);
        sharedPref = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);

        binding.recyclerMantenimientos.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MantenimientoAdapter(new MantenimientoAdapter.OnMantenimientoActionListener() {
            @Override
            public void onIniciar(MantenimientoDto mant) {
                avanzar(mant.getId(), "INICIAR", null);
            }

            @Override
            public void onFinalizar(MantenimientoDto mant) {
                pedirDetalleFinalizacion(mant.getId());
            }

            @Override
            public void onClick(MantenimientoDto mant) {
                Bundle args = new Bundle();
                args.putString("mantenimiento_id", mant.getId());
                androidx.navigation.Navigation.findNavController(requireView()).navigate(R.id.MaintenanceDetailFragment, args);
            }
        });
        binding.recyclerMantenimientos.setAdapter(adapter);

        configurarFiltros();

        binding.fabNuevoMantenimiento.setVisibility(View.VISIBLE);
        binding.fabNuevoMantenimiento.setEnabled(true);
        binding.fabNuevoMantenimiento.setClickable(true);
        binding.fabNuevoMantenimiento.setOnClickListener(v -> {
            androidx.navigation.Navigation.findNavController(v).navigate(R.id.AddMaintenanceFragment);
        });

        cargarMantenimientos();

        return binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        cargarMantenimientos();
    }

    private void configurarFiltros() {
        binding.inputSearchMaquinaria.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filtroBusqueda = s != null ? s.toString().toLowerCase(Locale.ROOT).trim() : "";
                filtrarYRenderizar();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.chipEstadoTodos.setOnClickListener(v -> seleccionarFiltroEstado("TODOS", binding.chipEstadoTodos));
        binding.chipEstadoProgramado.setOnClickListener(v -> seleccionarFiltroEstado("PROGRAMADO", binding.chipEstadoProgramado));
        binding.chipEstadoEnCurso.setOnClickListener(v -> seleccionarFiltroEstado("EN_CURSO", binding.chipEstadoEnCurso));
        binding.chipEstadoOperativo.setOnClickListener(v -> seleccionarFiltroEstado("OPERATIVO", binding.chipEstadoOperativo));
    }

    private void seleccionarFiltroEstado(String estado, MaterialButton chipSeleccionado) {
        filtroEstado = estado;
        int colorActivo = ContextCompat.getColor(requireContext(), R.color.caral_green);
        int colorInactivo = ContextCompat.getColor(requireContext(), R.color.caral_soft_green);
        int textoActivo = Color.WHITE;
        int textoInactivo = ContextCompat.getColor(requireContext(), R.color.textSecondary);

        binding.chipEstadoTodos.setBackgroundTintList(ColorStateList.valueOf("TODOS".equals(estado) ? colorActivo : colorInactivo));
        binding.chipEstadoTodos.setTextColor("TODOS".equals(estado) ? textoActivo : textoInactivo);

        binding.chipEstadoProgramado.setBackgroundTintList(ColorStateList.valueOf("PROGRAMADO".equals(estado) ? colorActivo : colorInactivo));
        binding.chipEstadoProgramado.setTextColor("PROGRAMADO".equals(estado) ? textoActivo : textoInactivo);

        binding.chipEstadoEnCurso.setBackgroundTintList(ColorStateList.valueOf("EN_CURSO".equals(estado) ? colorActivo : colorInactivo));
        binding.chipEstadoEnCurso.setTextColor("EN_CURSO".equals(estado) ? textoActivo : textoInactivo);

        binding.chipEstadoOperativo.setBackgroundTintList(ColorStateList.valueOf("OPERATIVO".equals(estado) ? colorActivo : colorInactivo));
        binding.chipEstadoOperativo.setTextColor("OPERATIVO".equals(estado) ? textoActivo : textoInactivo);

        filtrarYRenderizar();
    }

    private void filtrarYRenderizar() {
        if (binding == null) return;
        List<MantenimientoDto> filtrados = new ArrayList<>();
        for (MantenimientoDto m : listaMantenimientos) {
            String estadoM = m.getEstado() != null ? m.getEstado().toUpperCase(Locale.ROOT) : "";
            boolean coincideEstado = "TODOS".equals(filtroEstado) 
                    || ("OPERATIVO".equals(filtroEstado) && (estadoM.contains("OPERATIVO") || estadoM.contains("FINALIZADO")))
                    || estadoM.contains(filtroEstado);

            String codigo = m.getCodigo() != null ? m.getCodigo().toLowerCase(Locale.ROOT) : "";
            String desc = m.getDescripcion() != null ? m.getDescripcion().toLowerCase(Locale.ROOT) : "";
            boolean coincideBusqueda = filtroBusqueda.isEmpty() || codigo.contains(filtroBusqueda) || desc.contains(filtroBusqueda);

            if (coincideEstado && coincideBusqueda) {
                filtrados.add(m);
            }
        }

        adapter.actualizar(filtrados);
        boolean vacio = filtrados.isEmpty();
        binding.txtEmptyMantenimientos.setVisibility(vacio ? View.VISIBLE : View.GONE);
        binding.recyclerMantenimientos.setVisibility(vacio ? View.GONE : View.VISIBLE);
    }

    private void mostrarDialogoIniciarMantenimiento(String codigoQr) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        builder.setTitle("Registrar Mantenimiento (QR)");
        builder.setMessage("Código QR escaneado: " + codigoQr + "\nIngrese la descripción del mantenimiento:");

        final EditText inputDesc = new EditText(requireContext());
        inputDesc.setHint("Descripción obligatoria del trabajo...");
        inputDesc.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        inputDesc.setMinLines(3);
        inputDesc.setGravity(Gravity.TOP | Gravity.START);
        inputDesc.setPadding(dp(16), dp(12), dp(16), dp(12));

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(8), dp(20), dp(0));
        container.addView(inputDesc);
        builder.setView(container);

        builder.setPositiveButton("Iniciar", (dialog, which) -> {
            String desc = inputDesc.getText() != null ? inputDesc.getText().toString().trim() : "";
            if (desc.isEmpty()) {
                Snackbar.make(binding.getRoot(), "La descripción es obligatoria", Snackbar.LENGTH_LONG).show();
                return;
            }

            SupabaseIncidentRepository.INSTANCE.iniciarMantenimientoMovil(
                    codigoQr,
                    desc,
                    androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                    new ResultCallback<String>() {
                        @Override
                        public void onSuccess(@NonNull String mantId) {
                            if (!isAdded() || binding == null) return;
                            Snackbar.make(binding.getRoot(), "Mantenimiento iniciado (En curso)", Snackbar.LENGTH_LONG).show();
                            cargarMantenimientos();
                        }

                        @Override
                        public void onError(@NonNull String message, boolean authExpired) {
                            if (!isAdded() || binding == null) return;
                            if (authExpired) {
                                SesionHelper.cerrarSesionPorVencimiento(requireContext());
                                return;
                            }
                            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                        }
                    }
            );
        });
        builder.setNegativeButton("Cancelar", null);
        builder.show();
    }

    private void cargarMantenimientos() {
        if (binding == null) return;
        SupabaseIncidentRepository.INSTANCE.listarMantenimientos(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<MantenimientoDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<MantenimientoDto> data) {
                        if (!isAdded() || binding == null) return;
                        listaMantenimientos.clear();
                        if (data != null) {
                            listaMantenimientos.addAll(data);
                        }
                        filtrarYRenderizar();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        Snackbar.make(binding.getRoot(), "Error cargando mantenimientos: " + message, Snackbar.LENGTH_LONG).show();
                    }
                }
        );
    }

    private void avanzar(String mantenimientoId, String accion, String detalle) {
        SupabaseIncidentRepository.INSTANCE.avanzarMantenimiento(
                mantenimientoId,
                accion,
                detalle,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<Unit>() {
                    @Override
                    public void onSuccess(@NonNull Unit data) {
                        if (!isAdded() || binding == null) return;
                        Snackbar.make(binding.getRoot(), "Mantenimiento actualizado exitosamente", Snackbar.LENGTH_SHORT).show();
                        cargarMantenimientos();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                    }
                }
        );
    }

    private void pedirDetalleFinalizacion(String mantenimientoId) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        builder.setTitle("Finalizar mantenimiento");
        builder.setMessage("Ingrese la descripción del trabajo realizado para dejar la maquinaria en estado Operativo:");

        final EditText inputComentario = new EditText(requireContext());
        inputComentario.setHint("Descripción del trabajo realizado...");
        inputComentario.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        inputComentario.setMinLines(3);
        inputComentario.setGravity(Gravity.TOP | Gravity.START);
        inputComentario.setPadding(dp(16), dp(12), dp(16), dp(12));

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(8), dp(20), dp(0));
        container.addView(inputComentario);
        builder.setView(container);

        builder.setPositiveButton("Finalizar", (dialog, which) -> {
            String detalle = inputComentario.getText() != null ? inputComentario.getText().toString().trim() : "";
            if (detalle.isEmpty()) {
                Snackbar.make(binding.getRoot(), "La descripción es obligatoria para finalizar el mantenimiento.", Snackbar.LENGTH_LONG).show();
                return;
            }
            avanzar(mantenimientoId, "FINALIZAR", detalle);
        });
        builder.setNegativeButton("Cancelar", null);
        builder.show();
    }

    private int dp(int val) {
        return (int) (val * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
