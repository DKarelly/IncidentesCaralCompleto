
package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.databinding.FragmentAlertsBinding;
import com.example.py_damb2026ii.model.RptaInsertarIncidente;
import com.example.py_damb2026ii.model.RptaObtenerNotificaciones;
import com.example.py_damb2026ii.network.NotificacionEntry;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import android.util.Log;
import com.example.py_damb2026ii.util.RefrescoPeriodico;

/**
 * AlertsFragment
 * Pantalla del centro de notificaciones y alertas del sistema.
 * Muestra el historial de avisos para el usuario autenticado, marcando como leídas de forma individual o masiva.
 */
public class AlertsFragment extends Fragment {

    private FragmentAlertsBinding binding;

    private SharedPreferences prefs;

    private JCPyAnyApi api;

    private NotificacionAdapter adapter;


    private final RefrescoPeriodico refrescoAlertas =
            new RefrescoPeriodico(30000, () -> {

                if (isAdded() && binding != null && api != null) {
                    cargarNotificaciones();
                }
            });


    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {

        binding = FragmentAlertsBinding.inflate(
                inflater,
                container,
                false
        );

        prefs = requireActivity().getSharedPreferences(
                "USAT_SP",
                Context.MODE_PRIVATE
        );

        // Configurar API
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(
                        GsonConverterFactory.create()
                )
                .build();

        api = retrofit.create(JCPyAnyApi.class);

        // Mostrar rol
        String rol = prefs.getString(
                "USER_ROLE",
                "Usuario"
        );

        binding.txtRoleAlerts.setText(rol);

        // Configurar RecyclerView
        adapter = new NotificacionAdapter(
                this::abrirNotificacion
        );

        binding.recyclerAlerts.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        binding.recyclerAlerts.setAdapter(adapter);
        binding.swipeRefreshAlerts.setColorSchemeResources(
                R.color.colorPrimary,
                R.color.colorPrimaryDark
        );

        // Solo permitir deslizar cuando estamos
        // al principio de la lista.
        binding.swipeRefreshAlerts.setOnChildScrollUpCallback(
                (parent, child) ->
                        binding != null &&
                                binding.recyclerAlerts.canScrollVertically(-1)
        );

        // Actualizar notificaciones manualmente
        binding.swipeRefreshAlerts.setOnRefreshListener(
                this::cargarNotificaciones
        );


        // Marcar todas como leídas
        binding.btnMarkAllRead.setOnClickListener(
                v -> marcarTodasLeidas()
        );

        return binding.getRoot();
    }


    @Override
    public void onResume() {

        super.onResume();

        if (binding != null) {
            cargarNotificaciones();
        }

        refrescoAlertas.iniciar();
    }

    @Override
    public void onPause() {

        refrescoAlertas.detener();

        super.onPause();
    }


    // =================================================
    // CARGAR NOTIFICACIONES
    // =================================================

    private void cargarNotificaciones() {

        String token = prefs.getString(
                "TOKEN_JWT",
                ""
        );

        binding.txtEmptyAlerts.setVisibility(View.GONE);

        api.obtenerNotificaciones(
                "JWT " + token
        ).enqueue(new Callback<RptaObtenerNotificaciones>() {

            @Override
            public void onResponse(
                    @NonNull Call<RptaObtenerNotificaciones> call,
                    @NonNull Response<RptaObtenerNotificaciones> response
            ) {

                if (binding == null || !isAdded()) return;
                binding.swipeRefreshAlerts.setRefreshing(false);

                if (response.code() == 401) {

                    SesionHelper.cerrarSesionPorVencimiento(
                            requireContext()
                    );

                    return;
                }

                if (!response.isSuccessful()
                        || response.body() == null
                        || response.body().getCode() != 1
                        || response.body().getData() == null) {

                    mostrarMensaje(
                            "No se pudieron cargar las alertas"
                    );

                    return;
                }

                RptaObtenerNotificaciones.Datos datos =
                        response.body().getData();

                adapter.actualizar(
                        datos.getNotificaciones()
                );

                int pendientes = datos.getPendientes();

                binding.txtAlertsCount.setText(
                        pendientes + (
                                pendientes == 1
                                        ? " sin leer"
                                        : " sin leer"
                        )
                );

                boolean vacio =
                        datos.getNotificaciones() == null
                                || datos.getNotificaciones().isEmpty();

                binding.txtEmptyAlerts.setVisibility(
                        vacio ? View.VISIBLE : View.GONE
                );

                binding.recyclerAlerts.setVisibility(
                        vacio ? View.GONE : View.VISIBLE
                );

                binding.btnMarkAllRead.setEnabled(
                        pendientes > 0
                );

                binding.btnMarkAllRead.setAlpha(
                        pendientes > 0 ? 1f : 0.5f
                );

                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity())
                            .actualizarContadorAlertas();
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaObtenerNotificaciones> call,
                    @NonNull Throwable t
            ) {

                if (binding == null || !isAdded()) return;
                binding.swipeRefreshAlerts.setRefreshing(false);

                mostrarMensaje(
                        "Error de conexión al consultar alertas"
                );
            }
        });
    }

    // =================================================
    // MARCAR TODAS COMO LEÍDAS
    // =================================================

    private void marcarTodasLeidas() {

        String token = prefs.getString(
                "TOKEN_JWT",
                ""
        );

        binding.btnMarkAllRead.setEnabled(false);

        api.marcarTodasNotificacionesLeidas(
                "JWT " + token
        ).enqueue(new Callback<RptaInsertarIncidente>() {

            @Override
            public void onResponse(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Response<RptaInsertarIncidente> response
            ) {

                if (binding == null || !isAdded()) return;

                if (response.code() == 401) {

                    SesionHelper.cerrarSesionPorVencimiento(
                            requireContext()
                    );

                    return;
                }

                if (response.isSuccessful()
                        && response.body() != null
                        && response.body().getCode() == 1) {

                    mostrarMensaje(
                            "Todas las alertas están leídas"
                    );

                    cargarNotificaciones();

                } else {

                    binding.btnMarkAllRead.setEnabled(true);

                    mostrarMensaje(
                            "No se pudieron marcar las alertas"
                    );
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Throwable t
            ) {

                if (binding == null || !isAdded()) return;

                binding.btnMarkAllRead.setEnabled(true);

                mostrarMensaje(
                        "Error de conexión al actualizar alertas"
                );
            }
        });
    }

    // =================================================
    // ABRIR NOTIFICACIÓN
    // =================================================

    private void abrirNotificacion(
            NotificacionEntry notificacion
    ) {

        if (notificacion.getIdIncidente() <= 0) {

            mostrarMensaje(
                    "Esta alerta no tiene un incidente asociado"
            );

            return;
        }

        // Si ya está leída, abrir directamente
        if (notificacion.getLeida() == 1) {

            navegarAlIncidente(
                    notificacion.getIdIncidente()
            );

            return;
        }

        String token = prefs.getString(
                "TOKEN_JWT",
                ""
        );

        // Marcar primero como leída
        api.marcarNotificacionLeida(
                "JWT " + token,
                notificacion.getId()
        ).enqueue(new Callback<RptaInsertarIncidente>() {

            @Override
            public void onResponse(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Response<RptaInsertarIncidente> response
            ) {

                if (!isAdded() || binding == null) return;

                if (response.code() == 401) {

                    SesionHelper.cerrarSesionPorVencimiento(
                            requireContext()
                    );

                    return;
                }

                if (!response.isSuccessful()
                        || response.body() == null
                        || response.body().getCode() != 1) {

                    mostrarMensaje(
                            "No se pudo actualizar el estado de lectura"
                    );

                }

                cargarNotificaciones();

                navegarAlIncidente(
                        notificacion.getIdIncidente()
                );
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaInsertarIncidente> call,
                    @NonNull Throwable t
            ) {

                if (!isAdded() || binding == null) return;

                mostrarMensaje(
                        "No se pudo actualizar la notificación"
                );

                // Aunque falle la actualización,
                // permitimos consultar el incidente.
                navegarAlIncidente(
                        notificacion.getIdIncidente()
                );
            }
        });
    }

    // =================================================
    // NAVEGAR AL DETALLE
    // =================================================

    private void navegarAlIncidente(int idIncidente) {

        if (!isAdded()) return;

        Bundle args = new Bundle();

        args.putInt(
                "id_incidente",
                idIncidente
        );

        NavHostFragment.findNavController(this).navigate(
                R.id.IncidentDetailFragment,
                args
        );
    }

    private void mostrarMensaje(String mensaje) {

        if (binding == null) return;

        Snackbar.make(
                binding.getRoot(),
                mensaje,
                Snackbar.LENGTH_SHORT
        ).show();
    }

    @Override
    public void onDestroyView() {

        refrescoAlertas.detener();

        super.onDestroyView();

        binding = null;
    }
}
