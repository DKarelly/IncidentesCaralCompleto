package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.py_damb2026ii.databinding.FragmentAddCollaboratorBinding;
import com.example.py_damb2026ii.network.SucursalEntry;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SucursalDto;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * AddCollaboratorFragment
 * Formulario para registrar nuevos colaboradores llamando a la Edge Function de Supabase.
 */
public class AddCollaboratorFragment extends Fragment {

    private FragmentAddCollaboratorBinding binding;
    private SharedPreferences sharedPref;
    private final List<SucursalEntry> sucursales = new ArrayList<>();
    private ArrayAdapter<SucursalEntry> branchAdapter;

    public AddCollaboratorFragment() {}

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        sharedPref = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        binding = FragmentAddCollaboratorBinding.inflate(inflater, container, false);

        String rolUsuario = sharedPref.getString("USER_ROLE", "").trim();
        List<String> rolesDisponibles = new ArrayList<>();
        if ("ADMIN_GLOBAL".equalsIgnoreCase(rolUsuario)) {
            rolesDisponibles.add("ADMIN_GLOBAL");
            rolesDisponibles.add("ADMIN_EMPRESA");
            rolesDisponibles.add("TECNICO");
            rolesDisponibles.add("EMPLEADO");
        } else {
            rolesDisponibles.add("TECNICO");
            rolesDisponibles.add("EMPLEADO");
        }

        ArrayAdapter<String> roleAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                rolesDisponibles
        );
        roleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerRole.setAdapter(roleAdapter);

        branchAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                sucursales
        );
        branchAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerBranch.setAdapter(branchAdapter);

        binding.btnCreateBranch.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.AddBranchFragment)
        );

        binding.btnSaveCollaborator.setOnClickListener(v -> registrarColaborador());
        binding.btnCancelCollaborator.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        return binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            cargarSucursales();
        }
    }

    private void cargarSucursales() {
        SupabaseIncidentRepository.INSTANCE.listarSucursales(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<SucursalDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<SucursalDto> data) {
                        if (!isAdded() || binding == null) return;
                        sucursales.clear();
                        for (SucursalDto dto : data) {
                            sucursales.add(new SucursalEntry(dto.getId(), dto.getNombre(), dto.getDireccion(), dto.getLat(), dto.getLng(), null));
                        }
                        branchAdapter.notifyDataSetChanged();
                        boolean vacio = sucursales.isEmpty();
                        binding.txtNoBranches.setVisibility(vacio ? View.VISIBLE : View.GONE);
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

    private void registrarColaborador() {
        binding.tilCollaboratorName.setError(null);
        binding.tilCollaboratorEmail.setError(null);
        binding.tilCollaboratorPassword.setError(null);

        String nombre = binding.etCollaboratorName.getText() != null ? binding.etCollaboratorName.getText().toString().trim() : "";
        String correo = binding.etCollaboratorEmail.getText() != null ? binding.etCollaboratorEmail.getText().toString().trim() : "";
        String contrasena = binding.etCollaboratorPassword.getText() != null ? binding.etCollaboratorPassword.getText().toString() : "";

        if (nombre.isEmpty()) {
            binding.tilCollaboratorName.setError("Ingrese el nombre completo");
            return;
        }
        if (correo.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            binding.tilCollaboratorEmail.setError("Ingrese un correo válido");
            return;
        }
        if (contrasena.length() < 8 || contrasena.length() > 128) {
            binding.tilCollaboratorPassword.setError("La contraseña debe tener entre 8 y 128 caracteres");
            return;
        }

        String rol = binding.spinnerRole.getSelectedItem() != null ? binding.spinnerRole.getSelectedItem().toString() : "TECNICO";
        String sucursalId = null;
        if (!"ADMIN_GLOBAL".equalsIgnoreCase(rol)) {
            SucursalEntry seleccionada = (SucursalEntry) binding.spinnerBranch.getSelectedItem();
            if (seleccionada != null) {
                sucursalId = seleccionada.id;
            } else {
                Snackbar.make(binding.getRoot(), "Debe seleccionar una sucursal", Snackbar.LENGTH_LONG).show();
                return;
            }
        }

        binding.btnSaveCollaborator.setEnabled(false);
        binding.btnSaveCollaborator.setText("Registrando...");

        SupabaseIncidentRepository.INSTANCE.crearUsuarioEdge(
                nombre,
                correo,
                contrasena,
                rol,
                sucursalId,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<String>() {
                    @Override
                    public void onSuccess(@NonNull String data) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSaveCollaborator.setEnabled(true);
                        binding.btnSaveCollaborator.setText("Registrar colaborador");
                        Snackbar.make(binding.getRoot(), "Colaborador registrado correctamente", Snackbar.LENGTH_LONG).show();
                        Navigation.findNavController(binding.getRoot()).popBackStack();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSaveCollaborator.setEnabled(true);
                        binding.btnSaveCollaborator.setText("Registrar colaborador");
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
