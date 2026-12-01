package com.example.py_damb2026ii;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.py_damb2026ii.databinding.FragmentAddMaintenanceBinding;
import com.example.py_damb2026ii.repository.ActivoDto;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.util.QrHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;

/**
 * AddMaintenanceFragment
 * Formulario para registrar e iniciar un nuevo mantenimiento mediante escaneo QR (Migración 40).
 */
public class AddMaintenanceFragment extends Fragment {

    private FragmentAddMaintenanceBinding binding;
    private String codigoQrEscaneado = null;

    public AddMaintenanceFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAddMaintenanceBinding.inflate(inflater, container, false);

        binding.cardEscanearMaquinaria.setOnClickListener(v -> {
            QrHelper.escanearQr(requireContext(), new QrHelper.OnQrScannedListener() {
                @Override
                public void onScanned(String rawValue) {
                    codigoQrEscaneado = rawValue;
                    consultarActivoQR(rawValue);
                }
                @Override public void onError(Exception e) {}
                @Override public void onCancelled() {}
            });
        });

        binding.btnIniciarMantenimientoForm.setOnClickListener(v -> registrarMantenimiento());
        binding.btnCancelAddMantenimiento.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        return binding.getRoot();
    }

    private void consultarActivoQR(String codigoQR) {
        SupabaseIncidentRepository.INSTANCE.buscarActivoPorQr(
                codigoQR,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<ActivoDto>() {
                    @Override
                    public void onSuccess(@NonNull ActivoDto activo) {
                        if (!isAdded() || binding == null) return;
                        if (activo != null) {
                            binding.txtEstadoMaquinaria.setText("Activo: " + activo.getNombre() + " (" + activo.getTipo() + ")");
                            Snackbar.make(binding.getRoot(), "Maquinaria vinculada correctamente", Snackbar.LENGTH_SHORT).show();
                        } else {
                            codigoQrEscaneado = null;
                            binding.txtEstadoMaquinaria.setText("Toca para escanear código QR del activo");
                            Snackbar.make(binding.getRoot(), "Activo no encontrado", Snackbar.LENGTH_LONG).show();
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

    private void registrarMantenimiento() {
        if (codigoQrEscaneado == null || codigoQrEscaneado.isEmpty()) {
            Snackbar.make(binding.getRoot(), "Debe escanear el código QR de la maquinaria primero", Snackbar.LENGTH_LONG).show();
            return;
        }

        String descripcion = binding.descripcionMantEditText.getText() != null
                ? binding.descripcionMantEditText.getText().toString().trim() : "";

        if (descripcion.isEmpty()) {
            Snackbar.make(binding.getRoot(), "Complete la descripción del mantenimiento", Snackbar.LENGTH_LONG).show();
            return;
        }

        binding.btnIniciarMantenimientoForm.setEnabled(false);
        binding.btnIniciarMantenimientoForm.setText("Iniciando...");

        SupabaseIncidentRepository.INSTANCE.iniciarMantenimientoMovil(
                codigoQrEscaneado,
                descripcion,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<String>() {
                    @Override
                    public void onSuccess(@NonNull String mantId) {
                        if (!isAdded() || binding == null) return;
                        Snackbar.make(binding.getRoot(), "Mantenimiento iniciado exitosamente", Snackbar.LENGTH_LONG).show();
                        Navigation.findNavController(binding.getRoot()).navigate(R.id.MachineryFragment);
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        binding.btnIniciarMantenimientoForm.setEnabled(true);
                        binding.btnIniciarMantenimientoForm.setText("Iniciar mantenimiento (En curso)");
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                    }
                }
        );
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
