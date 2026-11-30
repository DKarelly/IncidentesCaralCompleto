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

import com.example.py_damb2026ii.databinding.FragmentAlertsBinding;
import com.example.py_damb2026ii.network.NotificacionEntry;
import com.example.py_damb2026ii.repository.NotificacionDto;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

import com.example.py_damb2026ii.util.RefrescoPeriodico;
import kotlin.Unit;

/**
 * AlertsFragment
 * Centro de notificaciones del usuario consultando Supabase.
 */
public class AlertsFragment extends Fragment {

    private FragmentAlertsBinding binding;
    private SharedPreferences prefs;
    private NotificacionAdapter adapter;

    private final RefrescoPeriodico refrescoAlertas =
            new RefrescoPeriodico(30000, () -> {
                if (isAdded() && binding != null) {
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
        binding = FragmentAlertsBinding.inflate(inflater, container, false);
        prefs = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);

        String rol = prefs.getString("USER_ROLE", "Usuario");
        binding.txtRoleAlerts.setText(rol);

        adapter = new NotificacionAdapter(this::abrirNotificacion);
        binding.recyclerAlerts.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerAlerts.setAdapter(adapter);

        binding.swipeRefreshAlerts.setColorSchemeResources(
                R.color.colorPrimary,
                R.color.colorPrimaryDark
        );

        binding.swipeRefreshAlerts.setOnChildScrollUpCallback(
                (parent, child) -> binding != null && binding.recyclerAlerts.canScrollVertically(-1)
        );
        binding.swipeRefreshAlerts.setOnRefreshListener(this::cargarNotificaciones);

        binding.btnMarkAllRead.setOnClickListener(v -> marcarTodasLeidas());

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

    private void cargarNotificaciones() {
        binding.txtEmptyAlerts.setVisibility(View.GONE);

        SupabaseIncidentRepository.INSTANCE.listarNotificaciones(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<NotificacionDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<NotificacionDto> data) {
                        if (binding == null || !isAdded()) return;
                        binding.swipeRefreshAlerts.setRefreshing(false);

                        List<NotificacionEntry> entries = new ArrayList<>();
                        int pendientes = 0;

                        for (NotificacionDto dto : data) {
                            NotificacionEntry entry = new NotificacionEntry();
                            entry.setId(dto.getIdStr());
                            entry.setIdIncidente(dto.getIncidenteId());
                            entry.setTitulo(dto.getTituloStr());
                            entry.setMensaje(dto.getMensajeStr());
                            entry.setLeido(dto.isLeidoBool());
                            entry.setFecha(dto.getCreadoEnStr());
                            entries.add(entry);

                            if (!dto.isLeidoBool()) {
                                pendientes++;
                            }
                        }

                        adapter.actualizar(entries);
                        binding.txtAlertsCount.setText(pendientes + " sin leer");

                        boolean vacio = entries.isEmpty();
                        binding.txtEmptyAlerts.setVisibility(vacio ? View.VISIBLE : View.GONE);
                        binding.recyclerAlerts.setVisibility(vacio ? View.GONE : View.VISIBLE);

                        binding.btnMarkAllRead.setEnabled(pendientes > 0);
                        binding.btnMarkAllRead.setAlpha(pendientes > 0 ? 1f : 0.5f);

                        if (getActivity() instanceof MainActivity) {
                            ((MainActivity) getActivity()).actualizarContadorAlertas();
                        }
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (binding == null || !isAdded()) return;
                        binding.swipeRefreshAlerts.setRefreshing(false);
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        mostrarMensaje(message);
                    }
                }
        );
    }

    private void marcarTodasLeidas() {
        binding.btnMarkAllRead.setEnabled(false);

        SupabaseIncidentRepository.INSTANCE.marcarTodasNotificacionesLeidas(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<Integer>() {
                    @Override
                    public void onSuccess(@NonNull Integer count) {
                        if (binding == null || !isAdded()) return;
                        mostrarMensaje("Todas las alertas están leídas");
                        cargarNotificaciones();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (binding == null || !isAdded()) return;
                        binding.btnMarkAllRead.setEnabled(true);
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        mostrarMensaje(message);
                    }
                }
        );
    }

    private void abrirNotificacion(NotificacionEntry notificacion) {
        if (notificacion.getIdIncidente() == null || notificacion.getIdIncidente().isEmpty()) {
            mostrarMensaje("Esta alerta no tiene un incidente asociado");
            return;
        }

        if (notificacion.getLeida() == 1) {
            navegarAlIncidente(notificacion.getIdIncidente());
            return;
        }

        SupabaseIncidentRepository.INSTANCE.marcarNotificacionLeida(
                notificacion.getId(),
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<Unit>() {
                    @Override
                    public void onSuccess(@NonNull Unit data) {
                        if (!isAdded() || binding == null) return;
                        cargarNotificaciones();
                        navegarAlIncidente(notificacion.getIdIncidente());
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        navegarAlIncidente(notificacion.getIdIncidente());
                    }
                }
        );
    }

    private void navegarAlIncidente(String idIncidente) {
        if (!isAdded()) return;
        Bundle args = new Bundle();
        args.putString("id_incidente", idIncidente);
        NavHostFragment.findNavController(this).navigate(R.id.IncidentDetailFragment, args);
    }

    private void mostrarMensaje(String mensaje) {
        if (binding == null) return;
        Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroyView() {
        refrescoAlertas.detener();
        super.onDestroyView();
        binding = null;
    }
}
