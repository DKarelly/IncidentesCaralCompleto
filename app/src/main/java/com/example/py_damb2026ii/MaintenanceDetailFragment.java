package com.example.py_damb2026ii;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.py_damb2026ii.databinding.FragmentMaintenanceDetailBinding;
import com.example.py_damb2026ii.repository.MantenimientoDto;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.util.FechaHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;
import java.util.Locale;

import kotlin.Unit;

/**
 * MaintenanceDetailFragment
 * Vista de detalle de una orden de mantenimiento con el mismo diseño gerencial de incidentes.
 */
public class MaintenanceDetailFragment extends Fragment {

    private FragmentMaintenanceDetailBinding binding;
    private String mantenimientoId;
    private MantenimientoDto mantenimientoActual;

    public MaintenanceDetailFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentMaintenanceDetailBinding.inflate(inflater, container, false);

        if (getArguments() != null) {
            mantenimientoId = getArguments().getString("mantenimiento_id");
        }

        if (mantenimientoId != null && !mantenimientoId.isEmpty()) {
            cargarDetalle();
        }

        binding.btnMantIniciar.setOnClickListener(v -> avanzar("INICIAR", null));
        binding.btnMantFinalizar.setOnClickListener(v -> pedirDetalleFinalizacion());

        return binding.getRoot();
    }

    private void cargarDetalle() {
        if (binding == null) return;
        SupabaseIncidentRepository.INSTANCE.listarMantenimientos(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<MantenimientoDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<MantenimientoDto> data) {
                        if (!isAdded() || binding == null) return;
                        for (MantenimientoDto m : data) {
                            if (m.getId().equals(mantenimientoId)) {
                                mantenimientoActual = m;
                                poblarVista(m);
                                break;
                            }
                        }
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

    private void poblarVista(MantenimientoDto m) {
        if (binding == null) return;

        binding.mantDetailCode.setText(m.getCodigo());
        binding.mantDetailStatus.setText(m.getEstado());
        binding.mantDetailDescripcion.setText(m.getDescripcion());
        binding.mantDetailInicio.setText(FechaHelper.formatearFecha(m.getInicioProgramado()));
        binding.mantDetailFin.setText(FechaHelper.formatearFecha(m.getFinProgramado()));
        binding.mantDetailSla.setText(m.getSlaMinutos() != null ? "SLA: " + m.getSlaMinutos() + " minutos" : "SLA: No definido");

        binding.mantDetailInicioReal.setText(m.getInicioReal() != null ? FechaHelper.formatearFecha(m.getInicioReal()) : "No iniciado");
        binding.mantDetailFinReal.setText(m.getFinReal() != null ? FechaHelper.formatearFecha(m.getFinReal()) : "Pendiente de finalizar");
        binding.mantDetailDetalleCierre.setText(m.getDetalleCierre() != null && !m.getDetalleCierre().isEmpty() ? m.getDetalleCierre() : "Sin observaciones de cierre");

        String estado = m.getEstado() != null ? m.getEstado().toUpperCase(Locale.ROOT) : "";
        if ("PROGRAMADO".equals(estado) || "PENDIENTE".equals(estado)) {
            binding.btnMantIniciar.setVisibility(View.VISIBLE);
            binding.btnMantFinalizar.setVisibility(View.GONE);
        } else if ("EN_CURSO".equals(estado)) {
            binding.btnMantIniciar.setVisibility(View.GONE);
            binding.btnMantFinalizar.setVisibility(View.VISIBLE);
        } else {
            binding.btnMantIniciar.setVisibility(View.GONE);
            binding.btnMantFinalizar.setVisibility(View.GONE);
        }
    }

    private void avanzar(String accion, String detalle) {
        if (mantenimientoId == null) return;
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
                        cargarDetalle();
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

    private void pedirDetalleFinalizacion() {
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
            avanzar("FINALIZAR", detalle);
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
