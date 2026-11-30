package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.py_damb2026ii.databinding.FragmentBranchListBinding;
import com.example.py_damb2026ii.model.RptaObtenerUsuarios;
import com.example.py_damb2026ii.network.SucursalEntry;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SucursalDto;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.repository.UsuarioPerfilDto;
import com.example.py_damb2026ii.util.RolHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * BranchListFragment
 * Gestor de sucursales y colaboradores usando Supabase.
 */
public class BranchListFragment extends Fragment {

    private FragmentBranchListBinding binding;
    private SharedPreferences sharedPref;

    private final List<SucursalEntry> sucursales = new ArrayList<>();
    private final List<RptaObtenerUsuarios.Usuario> colaboradores = new ArrayList<>();

    private boolean mostrandoSucursales = true;
    private BranchCardRecyclerViewAdapter sucursalAdapter;
    private CollaboratorCardRecyclerViewAdapter colaboradorAdapter;

    public BranchListFragment() {}

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState) {

        sharedPref = requireActivity().getSharedPreferences(
                "USAT_SP",
                Context.MODE_PRIVATE
        );

        binding = FragmentBranchListBinding.inflate(
                inflater,
                container,
                false
        );

        binding.recyclerViewBranches.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        binding.recyclerViewCollaborators.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        sucursalAdapter = new BranchCardRecyclerViewAdapter(new ArrayList<>());
        binding.recyclerViewBranches.setAdapter(sucursalAdapter);

        colaboradorAdapter = new CollaboratorCardRecyclerViewAdapter(new ArrayList<>());
        binding.recyclerViewCollaborators.setAdapter(colaboradorAdapter);

        configurarEventos();
        mostrarPestana(true);

        cargarSucursales();
        cargarColaboradores();

        return binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            cargarSucursales();
            cargarColaboradores();
        }
    }

    private boolean esAdministradorEmpresa() {
        return RolHelper.esAdmin(requireContext()) || RolHelper.puedeGestionar(requireContext());
    }

    private void configurarEventos() {
        binding.btnTabBranches.setOnClickListener(v -> mostrarPestana(true));
        binding.btnTabCollaborators.setOnClickListener(v -> mostrarPestana(false));

        binding.btnAddBranch.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.AddBranchFragment)
        );

        binding.btnAddCollaborator.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.AddCollaboratorFragment)
        );

        binding.inputSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int before, int count) { filtrar(); }
            public void afterTextChanged(Editable e) {}
        });
    }

    private void mostrarPestana(boolean sucursalesTab) {
        mostrandoSucursales = sucursalesTab;

        int colorActivo = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_green);
        int colorInactivo = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_text_secondary);
        int fondoActivo = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_soft_green);
        int fondoInactivo = Color.parseColor("#FFFFFF");

        binding.btnTabBranches.setBackgroundTintList(ColorStateList.valueOf(sucursalesTab ? fondoActivo : fondoInactivo));
        binding.btnTabBranches.setTextColor(sucursalesTab ? colorActivo : colorInactivo);

        binding.btnTabCollaborators.setBackgroundTintList(ColorStateList.valueOf(!sucursalesTab ? fondoActivo : fondoInactivo));
        binding.btnTabCollaborators.setTextColor(!sucursalesTab ? colorActivo : colorInactivo);

        binding.recyclerViewBranches.setVisibility(sucursalesTab ? View.VISIBLE : View.GONE);
        binding.recyclerViewCollaborators.setVisibility(!sucursalesTab ? View.VISIBLE : View.GONE);

        binding.txtEmptyBranches.setVisibility(sucursalesTab && sucursales.isEmpty() ? View.VISIBLE : View.GONE);
        binding.txtEmptyCollaborators.setVisibility(!sucursalesTab && colaboradores.isEmpty() ? View.VISIBLE : View.GONE);

        boolean esAdmin = esAdministradorEmpresa();
        binding.btnAddBranch.setVisibility(sucursalesTab && esAdmin ? View.VISIBLE : View.GONE);
        binding.btnAddCollaborator.setVisibility(!sucursalesTab && esAdmin ? View.VISIBLE : View.GONE);

        filtrar();
    }

    private void cargarSucursales() {
        if (mostrandoSucursales) {
            mostrarEstado("Cargando sucursales...", true);
        }

        SupabaseIncidentRepository.INSTANCE.listarSucursales(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<SucursalDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<SucursalDto> data) {
                        if (!isAdded() || binding == null) return;
                        sucursales.clear();
                        for (SucursalDto dto : data) {
                            if (dto != null) {
                                sucursales.add(new SucursalEntry(dto.getId(), dto.getNombre(), dto.getDireccion(), dto.getLat(), dto.getLng(), null));
                            }
                        }
                        renderizarSucursales();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        mostrarEstado("Error cargando sucursales: " + message, true);
                    }
                }
        );
    }

    private void cargarColaboradores() {
        if (!mostrandoSucursales) {
            mostrarEstado("Cargando colaboradores...", false);
        }

        SupabaseIncidentRepository.INSTANCE.listarUsuarios(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<UsuarioPerfilDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<UsuarioPerfilDto> data) {
                        if (!isAdded() || binding == null) return;
                        colaboradores.clear();
                        for (UsuarioPerfilDto dto : data) {
                            if (dto != null) {
                                String rol = dto.getRol();
                                RptaObtenerUsuarios.Usuario u = new RptaObtenerUsuarios.Usuario();
                                u.setId(dto.getId());
                                u.setNombre(dto.getNombre());
                                u.setCorreo(dto.getCorreo());
                                u.setRol(dto.getRol());
                                u.setActivo(dto.isActivoBool());
                                colaboradores.add(u);
                            }
                        }
                        renderizarColaboradores();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        mostrarEstado("Error cargando colaboradores: " + message, false);
                    }
                }
        );
    }

    private void renderizarSucursales() {
        if (binding == null || !mostrandoSucursales) return;
        String q = binding.inputSearch.getText() == null ? "" : binding.inputSearch.getText().toString().toLowerCase(Locale.ROOT).trim();

        List<SucursalEntry> filtradas = new ArrayList<>();
        for (SucursalEntry s : sucursales) {
            if (q.isEmpty() || s.nombre.toLowerCase(Locale.ROOT).contains(q) || (s.direccion != null && s.direccion.toLowerCase(Locale.ROOT).contains(q))) {
                filtradas.add(s);
            }
        }

        sucursalAdapter.updateData(filtradas);
        binding.txtEmptyBranches.setVisibility(filtradas.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerViewBranches.setVisibility(filtradas.isEmpty() ? View.GONE : View.VISIBLE);
        if (!filtradas.isEmpty()) {
            binding.txtEmptyBranches.setText("");
        }
    }

    private void renderizarColaboradores() {
        if (binding == null || mostrandoSucursales) return;
        String q = binding.inputSearch.getText() == null ? "" : binding.inputSearch.getText().toString().toLowerCase(Locale.ROOT).trim();

        List<RptaObtenerUsuarios.Usuario> filtrados = new ArrayList<>();
        for (RptaObtenerUsuarios.Usuario c : colaboradores) {
            String nombre = c.getNombre() != null ? c.getNombre() : "";
            String correo = c.getCorreo() != null ? c.getCorreo() : "";
            String rol = c.getRol() != null ? c.getRol() : "";
            if (q.isEmpty() || nombre.toLowerCase(Locale.ROOT).contains(q) || correo.toLowerCase(Locale.ROOT).contains(q) || rol.toLowerCase(Locale.ROOT).contains(q)) {
                filtrados.add(c);
            }
        }

        colaboradorAdapter.updateData(filtrados);
        binding.txtEmptyCollaborators.setVisibility(filtrados.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerViewCollaborators.setVisibility(filtrados.isEmpty() ? View.GONE : View.VISIBLE);
        if (!filtrados.isEmpty()) {
            binding.txtEmptyCollaborators.setText("");
        }
    }

    private void filtrar() {
        if (mostrandoSucursales) {
            renderizarSucursales();
        } else {
            renderizarColaboradores();
        }
    }

    private void mostrarEstado(String mensaje, boolean sucursalesTab) {
        if (binding == null) return;
        if (sucursalesTab) {
            binding.txtEmptyBranches.setText(mensaje);
            binding.txtEmptyBranches.setVisibility(View.VISIBLE);
            binding.recyclerViewBranches.setVisibility(View.GONE);
        } else {
            binding.txtEmptyCollaborators.setText(mensaje);
            binding.txtEmptyCollaborators.setVisibility(View.VISIBLE);
            binding.recyclerViewCollaborators.setVisibility(View.GONE);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
