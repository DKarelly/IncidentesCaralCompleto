
package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.example.py_damb2026ii.databinding.FragmentProfileBinding;

import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.model.RptaMiPerfil;
import com.example.py_damb2026ii.util.SesionHelper;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * ProfileFragment
 * Vista de perfil del usuario autenticado.
 * Muestra nombre, correo electrónico, rol activo, sucursal asignada y botón para cerrar sesión.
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
        actualizarVisibilidadSucursal(rol);

        // Información del usuario
        binding.txtProfileName.setText(nombre);
        binding.txtProfileRole.setText(rol);

        binding.txtProfileNameDetail.setText(nombre);
        binding.txtProfileRoleDetail.setText(rol);

        binding.txtProfileInitials.setText(obtenerIniciales(nombre));



        // Cerrar sesión
        binding.btnLogout.setOnClickListener(v ->
                ((MainActivity) requireActivity())
                        .solicitarCerrarSesion()
        );

        cargarMiPerfil(prefs);

        return binding.getRoot();
    }


    private String valorPerfil(String texto, String defecto) {

        return texto != null && !texto.trim().isEmpty()
                ? texto.trim()
                : defecto;
    }


    private void cargarMiPerfil(SharedPreferences prefs) {

        String token = prefs.getString("TOKEN_JWT", "");
        int idUsuario = prefs.getInt("USER_ID", -1);

        // Datos almacenados de esta misma cuenta
        String prefijo = "PERFIL_" + idUsuario + "_";

        binding.txtProfileEmail.setText(
                prefs.getString(
                        prefijo + "CORREO",
                        "No disponible sin conexión"
                )
        );

        binding.txtProfileCompany.setText(
                prefs.getString(
                        prefijo + "EMPRESA",
                        "No disponible sin conexión"
                )
        );

        binding.txtProfileBranch.setText(
                prefs.getString(
                        prefijo + "SUCURSAL",
                        "No disponible sin conexión"
                )
        );

        binding.txtProfileBranchAddress.setText(
                prefs.getString(
                        prefijo + "DIRECCION",
                        "No disponible sin conexión"
                )
        );



        if (token.isEmpty()) return;

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);

        api.obtenerMiPerfil("JWT " + token)
                .enqueue(new Callback<RptaMiPerfil>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<RptaMiPerfil> call,
                            @NonNull Response<RptaMiPerfil> response) {

                        if (!isAdded() || binding == null) return;

                        if (response.code() == 401) {
                            SesionHelper.cerrarSesionPorVencimiento(
                                    requireContext()
                            );
                            return;
                        }

                        RptaMiPerfil resultado = response.body();

                        if (!response.isSuccessful()
                                || resultado == null
                                || resultado.getCode() != 1
                                || resultado.getData() == null) {
                            return;
                        }

                        RptaMiPerfil.Datos usuario =
                                resultado.getData();

                        // Evitar mostrar datos de otra sesión
                        if (idUsuario <= 0
                                || usuario.id != idUsuario
                                || prefs.getInt("USER_ID", -1) != idUsuario) {
                            return;
                        }

                        String nombre = valorPerfil(
                                usuario.nombre, "Usuario"
                        );

                        String rol = valorPerfil(
                                usuario.rol, "Colaborador"
                        );
                        actualizarVisibilidadSucursal(rol);

                        String correo = valorPerfil(
                                usuario.correo, "No registrado"
                        );

                        String empresa = valorPerfil(
                                usuario.empresa,
                                "Administrador General".equalsIgnoreCase(rol)
                                        ? "Administración global"
                                        : "No asignada"
                        );

                        String sucursal = valorPerfil(
                                usuario.sucursal,
                                "Administrador".equalsIgnoreCase(rol)
                                        || "Administrador General".equalsIgnoreCase(rol)
                                        ? "Sin sucursal fija"
                                        : "No asignada"
                        );

                        String direccion = valorPerfil(
                                usuario.direccion_sucursal,
                                "No aplica"
                        );

                        // Encabezado
                        binding.txtProfileName.setText(nombre);
                        binding.txtProfileRole.setText(rol);
                        binding.txtProfileInitials.setText(
                                obtenerIniciales(nombre)
                        );

                        // Información completa
                        binding.txtProfileNameDetail.setText(nombre);
                        binding.txtProfileRoleDetail.setText(rol);
                        binding.txtProfileEmail.setText(correo);
                        binding.txtProfileCompany.setText(empresa);
                        binding.txtProfileBranch.setText(sucursal);
                        binding.txtProfileBranchAddress.setText(direccion);



                        // Conservar la información de esta cuenta
                        // para visualizarla sin conexión.
                        prefs.edit()
                                .putString(prefijo + "CORREO", correo)
                                .putString(prefijo + "EMPRESA", empresa)
                                .putString(prefijo + "SUCURSAL", sucursal)
                                .putString(prefijo + "DIRECCION", direccion)
                                .apply();
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<RptaMiPerfil> call,
                            @NonNull Throwable t) {

                        // Se mantienen visibles los datos
                        // almacenados de la sesión actual.
                    }
                });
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
                "Técnico".equalsIgnoreCase(rol)
                        || "Solicitante".equalsIgnoreCase(rol);

        int visibilidad = mostrar
                ? View.VISIBLE
                : View.GONE;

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
