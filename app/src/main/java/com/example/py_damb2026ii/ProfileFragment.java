package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.example.py_damb2026ii.databinding.FragmentProfileBinding;

/**
 * ProfileFragment
 * Vista de perfil del usuario y selector de tema (Claro, Oscuro, Sistema).
 */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState
    ) {
        binding = FragmentProfileBinding.inflate(
                inflater, container, false
        );

        SharedPreferences prefs = requireActivity()
                .getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);

        String nombre = prefs.getString("USER_NAME", "Usuario");
        String rol = prefs.getString("USER_ROLE", "Colaborador");
        String correo = prefs.getString("USER_EMAIL", "No registrado");
        String empresa = prefs.getString("USER_EMPRESA_NOMBRE", "Empresa");
        String sucursal = prefs.getString("USER_SUCURSAL_NOMBRE", "Sucursal");

        actualizarVisibilidadSucursal(rol);

        binding.txtProfileName.setText(nombre);
        binding.txtProfileRole.setText(rol);
        binding.txtProfileNameDetail.setText(nombre);
        binding.txtProfileRoleDetail.setText(rol);
        binding.txtProfileEmail.setText(correo);
        binding.txtProfileCompany.setText(empresa);
        binding.txtProfileBranch.setText(sucursal);
        binding.txtProfileBranchAddress.setText("Dirección de sucursal");
        binding.txtProfileInitials.setText(obtenerIniciales(nombre));

        String currentTheme = prefs.getString("THEME_MODE", "system");
        if ("light".equals(currentTheme)) {
            binding.rbThemeLight.setChecked(true);
        } else if ("dark".equals(currentTheme)) {
            binding.rbThemeDark.setChecked(true);
        } else {
            binding.rbThemeSystem.setChecked(true);
        }

        binding.rgTheme.setOnCheckedChangeListener((group, checkedId) -> {
            String mode = "system";
            int nightMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            if (checkedId == R.id.rb_theme_light) {
                mode = "light";
                nightMode = AppCompatDelegate.MODE_NIGHT_NO;
            } else if (checkedId == R.id.rb_theme_dark) {
                mode = "dark";
                nightMode = AppCompatDelegate.MODE_NIGHT_YES;
            }

            prefs.edit().putString("THEME_MODE", mode).apply();
            AppCompatDelegate.setDefaultNightMode(nightMode);
            requireActivity().recreate();
        });

        binding.btnLogout.setOnClickListener(v ->
                ((MainActivity) requireActivity())
                        .solicitarCerrarSesion()
        );

        return binding.getRoot();
    }

    private String obtenerIniciales(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) {
            return "US";
        }
        String[] partes = nombre.trim().split("\\s+");
        if (partes.length >= 2) {
            return ("" + partes[0].charAt(0)
                    + partes[1].charAt(0)).toUpperCase();
        }
        return partes[0].substring(
                0, Math.min(2, partes[0].length())
        ).toUpperCase();
    }

    private void actualizarVisibilidadSucursal(String rol) {
        if (binding == null) return;
        boolean mostrar =
                "TECNICO".equalsIgnoreCase(rol)
                        || "EMPLEADO".equalsIgnoreCase(rol)
                        || "Técnico".equalsIgnoreCase(rol)
                        || "Solicitante".equalsIgnoreCase(rol);

        int visibilidad = mostrar ? View.VISIBLE : View.GONE;
        binding.labelProfileBranch.setVisibility(visibilidad);
        binding.txtProfileBranch.setVisibility(visibilidad);
        binding.labelProfileBranchAddress.setVisibility(visibilidad);
        binding.txtProfileBranchAddress.setVisibility(visibilidad);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
