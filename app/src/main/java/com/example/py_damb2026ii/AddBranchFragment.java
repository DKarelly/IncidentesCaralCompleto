package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.databinding.FragmentAddBranchBinding;
import com.example.py_damb2026ii.model.RequInsertarSucursal;
import com.example.py_damb2026ii.model.RptaInsertarSucursal;
import com.google.android.material.snackbar.Snackbar;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * AddBranchFragment
 * Pantalla con formulario para que el Administrador registre nuevas sucursales de la empresa.
 * Captura nombre, dirección y coordenadas GPS (latitud/longitud), validando campos y conectando con Retrofit.
 */
public class AddBranchFragment extends Fragment {

    private FragmentAddBranchBinding binding; // Objeto de ViewBinding
    private SharedPreferences sharedPref; // Preferencias para leer TOKEN_JWT

    public AddBranchFragment() {
        // Constructor público vacío requerido por la arquitectura de Android
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inicializar almacenamiento de preferencias locales "USAT_SP"
        sharedPref = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        binding = FragmentAddBranchBinding.inflate(inflater, container, false);

        // Listener del botón para procesar y enviar la sucursal
        binding.addBranchButton.setOnClickListener(v -> insertarSucursal());

        // Listener del botón para cancelar y regresar a la pantalla anterior
        binding.cancelAddBranchButton.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        return binding.getRoot();
    }

    /**
     * Valida los campos de entrada del formulario y envía la nueva sucursal a la API REST de Flask.
     */
    private void insertarSucursal() {
        // Limpiar mensajes de error previos en los inputs
        binding.nombreSucursalInput.setError(null);
        binding.direccionSucursalInput.setError(null);
        binding.latitudSucursalInput.setError(null);
        binding.longitudSucursalInput.setError(null);

        // Obtener los valores ingresados por el usuario
        String nombre = binding.nombreSucursalEdit.getText().toString().trim();
        String direccion = binding.direccionSucursalEdit.getText().toString().trim();
        String latitudTexto = binding.latitudSucursalEdit.getText().toString().trim();
        String longitudTexto = binding.longitudSucursalEdit.getText().toString().trim();

        // Validar nombre obligatorio
        if (nombre.isEmpty()) {
            binding.nombreSucursalInput.setError("Ingrese el nombre");
            return;
        }

        // Validar dirección obligatoria
        if (direccion.isEmpty()) {
            binding.direccionSucursalInput.setError("Ingrese la dirección");
            return;
        }

        double latitud;
        double longitud;

        // Validar formato numérico de coordenadas GPS
        try {
            if (latitudTexto.isEmpty() || longitudTexto.isEmpty()) {
                throw new NumberFormatException();
            }

            latitud = Double.parseDouble(latitudTexto);
            longitud = Double.parseDouble(longitudTexto);

            // Validar rangos geográficos válidos
            if (latitud < -90 || latitud > 90) {
                binding.latitudSucursalInput.setError("Latitud no válida");
                return;
            }

            if (longitud < -180 || longitud > 180) {
                binding.longitudSucursalInput.setError("Longitud no válida");
                return;
            }

        } catch (NumberFormatException e) {
            binding.latitudSucursalInput.setError("Ingrese coordenadas numéricas válidas");
            return;
        }

        // Recuperar token JWT de la sesión activa
        String token = sharedPref.getString("TOKEN_JWT", "");
        if (token.isEmpty()) {
            Snackbar.make(binding.getRoot(), "La sesión ha expirado", Snackbar.LENGTH_LONG).show();
            return;
        }

        // Crear DTO de solicitud
        RequInsertarSucursal requ = new RequInsertarSucursal();
        requ.setNombre(nombre);
        requ.setDireccion(direccion);
        requ.setLatitud(latitud);
        requ.setLongitud(longitud);

        // Deshabilitar botón para evitar envíos duplicados
        binding.addBranchButton.setEnabled(false);

        // Construir cliente HTTP Retrofit
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);

        // Enviar petición POST api_insertarSucursal
        Call<RptaInsertarSucursal> call = api.insertarSucursal("JWT " + token, requ);
        call.enqueue(new Callback<RptaInsertarSucursal>() {

            @Override
            public void onResponse(@NonNull Call<RptaInsertarSucursal> call, @NonNull Response<RptaInsertarSucursal> response) {
                if (!isAdded() || binding == null) return;

                // Redirigir al login si el token expiró (HTTP 401)
                if (response.code() == 401) {
                    com.example.py_damb2026ii.util.SesionHelper.cerrarSesionPorVencimiento(requireContext());
                    return;
                }

                binding.addBranchButton.setEnabled(true);
                RptaInsertarSucursal rpta = response.body();

                // Validar respuesta exitosa (code == 1)
                if (response.isSuccessful() && rpta != null && rpta.getCode() == 1) {
                    Snackbar.make(binding.getRoot(), "Sucursal registrada correctamente", Snackbar.LENGTH_LONG).show();
                    Navigation.findNavController(binding.getRoot()).popBackStack();
                } else {
                    String mensaje = rpta != null ? rpta.getMsge() : "No se pudo registrar la sucursal. HTTP " + response.code();
                    Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<RptaInsertarSucursal> call, @NonNull Throwable throwable) {
                if (!isAdded() || binding == null) return;
                binding.addBranchButton.setEnabled(true);
                Snackbar.make(binding.getRoot(), "Error de conexión: " + throwable.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }
}
