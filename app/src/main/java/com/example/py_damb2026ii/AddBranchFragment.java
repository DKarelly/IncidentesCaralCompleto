package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.example.py_damb2026ii.databinding.FragmentAddBranchBinding;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.google.android.material.snackbar.Snackbar;

import kotlin.Unit;

/**
 * AddBranchFragment
 * Pantalla para que el Administrador registre nuevas sucursales usando Supabase.
 */
public class AddBranchFragment extends Fragment {

    private FragmentAddBranchBinding binding;
    private SharedPreferences sharedPref;

    public AddBranchFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        sharedPref = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        binding = FragmentAddBranchBinding.inflate(inflater, container, false);

        binding.addBranchButton.setOnClickListener(v -> insertarSucursal());
        binding.cancelAddBranchButton.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        return binding.getRoot();
    }

    private void insertarSucursal() {
        binding.nombreSucursalInput.setError(null);
        binding.direccionSucursalInput.setError(null);
        binding.latitudSucursalInput.setError(null);
        binding.longitudSucursalInput.setError(null);

        String nombre = binding.nombreSucursalEdit.getText().toString().trim();
        String direccion = binding.direccionSucursalEdit.getText().toString().trim();
        String latitudTexto = binding.latitudSucursalEdit.getText().toString().trim();
        String longitudTexto = binding.longitudSucursalEdit.getText().toString().trim();

        if (nombre.isEmpty()) {
            binding.nombreSucursalInput.setError("Ingrese el nombre");
            return;
        }

        if (direccion.isEmpty()) {
            binding.direccionSucursalInput.setError("Ingrese la dirección");
            return;
        }

        Double latitud = null;
        Double longitud = null;

        try {
            if (!latitudTexto.isEmpty()) {
                latitud = Double.parseDouble(latitudTexto);
                if (latitud < -90 || latitud > 90) {
                    binding.latitudSucursalInput.setError("Latitud no válida");
                    return;
                }
            }
            if (!longitudTexto.isEmpty()) {
                longitud = Double.parseDouble(longitudTexto);
                if (longitud < -180 || longitud > 180) {
                    binding.longitudSucursalInput.setError("Longitud no válida");
                    return;
                }
            }
        } catch (NumberFormatException e) {
            binding.latitudSucursalInput.setError("Ingrese coordenadas numéricas válidas");
            return;
        }

        binding.addBranchButton.setEnabled(false);

        SupabaseIncidentRepository.INSTANCE.insertarSucursal(
                requireContext(),
                nombre,
                direccion,
                latitud,
                longitud,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<Unit>() {
                    @Override
                    public void onSuccess(@NonNull Unit data) {
                        if (!isAdded() || binding == null) return;
                        binding.addBranchButton.setEnabled(true);
                        Snackbar.make(binding.getRoot(), "Sucursal registrada correctamente", Snackbar.LENGTH_LONG).show();
                        Navigation.findNavController(binding.getRoot()).popBackStack();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        binding.addBranchButton.setEnabled(true);
                        if (authExpired) {
                            com.example.py_damb2026ii.util.SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                    }
                }
        );
    }
}
