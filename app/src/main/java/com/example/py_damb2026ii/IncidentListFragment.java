package com.example.py_damb2026ii;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.databinding.FragmentIncidentListBinding;
import com.example.py_damb2026ii.model.RptaObtenerIncidentes;
import com.example.py_damb2026ii.network.IncidentEntry;
import com.example.py_damb2026ii.viewmodel.IncidentListViewModel;
import com.google.android.material.button.MaterialButton;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import com.example.py_damb2026ii.util.RefrescoPeriodico;
import androidx.navigation.Navigation;

/**
 * IncidentListFragment
 * Listado principal de incidentes registrados en el sistema.
 * Permite filtrar por estado (Abierto, En proceso, Resuelto, Cerrado), por prioridad (Alta, Media, Baja),
 * realizar búsqueda por texto, actualización mediante SwipeRefresh y sincronización offline.
 */
public class IncidentListFragment extends Fragment {
    private FragmentIncidentListBinding binding;
    private SharedPreferences prefs;
    private IncidentCardRecyclerViewAdapter adapter;
    private IncidentListViewModel viewModel;
    private final List<IncidentEntry> datos = new ArrayList<>();
    private String filtroEstado = "Todos";
    private String filtroPrioridad = "Todas";


    private final RefrescoPeriodico refrescoIncidentes =
            new RefrescoPeriodico(30000, () -> {

                if (!isAdded() || binding == null
                        || prefs == null || viewModel == null) {
                    return;
                }

                String token = prefs.getString("TOKEN_JWT", "");

                String usuarioCache = prefs.getString(
                        "USER_NAME",
                        "user_cache"
                );

                if (token.isEmpty()) return;

                // Solo refrescar datos.
                // No volver a sincronizar pendientes cada 30 segundos.
                viewModel.cargarIncidentes(token, usuarioCache);
            });



    @Override public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding=FragmentIncidentListBinding.inflate(inflater,container,false);
        prefs=requireActivity().getSharedPreferences("USAT_SP",Context.MODE_PRIVATE);

        viewModel = new ViewModelProvider(this).get(IncidentListViewModel.class);
        viewModel.getIncidentes().observe(getViewLifecycleOwner(), list -> {
            if (binding == null) return;
            if (list != null) {
                datos.clear();
                datos.addAll(list);
                filtrar();
            }
        });
        viewModel.getState().observe(getViewLifecycleOwner(), state -> {
            if (binding == null) return;
            if (state == IncidentListViewModel.State.AUTH_EXPIRED) {
                com.example.py_damb2026ii.util.SesionHelper.cerrarSesionPorVencimiento(requireContext());
            }
        });
        String rol=prefs.getString("USER_ROLE","Solicitante");
        binding.txtRoleMini.setText(rol);
        binding.txtListTitle.setText("Administrador".equalsIgnoreCase(rol) ? "Todos los incidentes" :
                "Técnico".equalsIgnoreCase(rol) ? "Asignados a mí" : "Mis incidentes");

        binding.btnAlertsTop.setOnClickListener(v -> {

            Navigation.findNavController(v).navigate(
                    R.id.AlertsFragment
            );

        });

        adapter=new IncidentCardRecyclerViewAdapter(new ArrayList<>());
        binding.recyclerViewIncidents.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerViewIncidents.setAdapter(adapter);


        binding.swipeRefreshIncidents.setColorSchemeResources(
                R.color.colorPrimary,
                R.color.colorPrimaryDark
        );

        binding.swipeRefreshIncidents.setOnRefreshListener(() -> {

            String token = prefs.getString("TOKEN_JWT", "");

            String usuarioCache = prefs.getString(
                    "USER_NAME",
                    "user_cache"
            );

            if (token.isEmpty()) {
                binding.swipeRefreshIncidents.setRefreshing(false);
                return;
            }

            // Consultar incidentes sin borrar filtros ni búsqueda
            viewModel.cargarIncidentes(token, usuarioCache);
        });

        viewModel.getFinRefresco().observe(
                getViewLifecycleOwner(),
                tiempo -> {

                    if (binding != null) {
                        binding.swipeRefreshIncidents.setRefreshing(false);
                    }
                }
        );


        // FILTROS POR ESTADO

        binding.btnFilterTodos.setOnClickListener(
                v -> seleccionarEstado("Todos")
        );

        binding.btnFilterAbierto.setOnClickListener(
                v -> seleccionarEstado("Abierto")
        );

        binding.btnFilterProceso.setOnClickListener(
                v -> seleccionarEstado("En proceso")
        );

        binding.btnFilterResuelto.setOnClickListener(
                v -> seleccionarEstado("Resuelto")
        );

        binding.btnFilterCerrado.setOnClickListener(
                v -> seleccionarEstado("Cerrado")
        );


        // FILTROS POR PRIORIDAD

        binding.btnPriorityTodas.setOnClickListener(
                v -> seleccionarPrioridad("Todas")
        );

        binding.btnPriorityAlta.setOnClickListener(
                v -> seleccionarPrioridad("Alta")
        );

        binding.btnPriorityMedia.setOnClickListener(
                v -> seleccionarPrioridad("Media")
        );

        binding.btnPriorityBaja.setOnClickListener(
                v -> seleccionarPrioridad("Baja")
        );


        // BUSCADOR

        binding.inputSearch.addTextChangedListener(new TextWatcher() {

            public void beforeTextChanged(
                    CharSequence s, int st, int c, int a) {}

            public void onTextChanged(
                    CharSequence s, int st, int before, int count) {
                filtrar();
            }

            public void afterTextChanged(Editable e) {}

        });

        seleccionarEstado("Todos");
        seleccionarPrioridad("Todas");

        return binding.getRoot();
    }

    @Override
    public void onResume() {

        super.onResume();

        if (binding != null && adapter != null) {
            cargar();
        }

        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity())
                    .actualizarContadorAlertas();
        }

        // Activar actualización cada 30 segundos
        refrescoIncidentes.iniciar();
    }

    private String iniciales(String nombre,String rol){
        if(nombre==null || nombre.trim().isEmpty())return "Administrador".equalsIgnoreCase(rol)?"AD":"Técnico".equalsIgnoreCase(rol)?"TI":"SO";
        String limpio=nombre.split("@")[0].trim();
        String[] palabras=limpio.split("[ ._\\-]+");
        if(palabras.length>=2 && !palabras[1].isEmpty()) return (""+Character.toUpperCase(palabras[0].charAt(0))+Character.toUpperCase(palabras[1].charAt(0)));
        return palabras[0].length()>=2?palabras[0].substring(0,2).toUpperCase(Locale.ROOT):palabras[0].toUpperCase(Locale.ROOT);
    }

    private void seleccionarEstado(String estado) {

        if (binding == null) return;

        filtroEstado = estado;

        estilizar(binding.btnFilterTodos,
                "Todos".equalsIgnoreCase(estado));

        estilizar(binding.btnFilterAbierto,
                "Abierto".equalsIgnoreCase(estado));

        estilizar(binding.btnFilterProceso,
                "En proceso".equalsIgnoreCase(estado));

        estilizar(binding.btnFilterResuelto,
                "Resuelto".equalsIgnoreCase(estado));

        estilizar(binding.btnFilterCerrado,
                "Cerrado".equalsIgnoreCase(estado));

        filtrar();
    }


    private void seleccionarPrioridad(String prioridad) {

        if (binding == null) return;

        filtroPrioridad = prioridad;

        estilizar(binding.btnPriorityTodas,
                "Todas".equalsIgnoreCase(prioridad));

        estilizar(binding.btnPriorityAlta,
                "Alta".equalsIgnoreCase(prioridad));

        estilizar(binding.btnPriorityMedia,
                "Media".equalsIgnoreCase(prioridad));

        estilizar(binding.btnPriorityBaja,
                "Baja".equalsIgnoreCase(prioridad));

        filtrar();
    }

    private void estilizar(MaterialButton b,boolean elegido){
        b.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(),elegido?R.color.softBlue:R.color.white));
        b.setTextColor(ContextCompat.getColor(requireContext(),elegido?R.color.colorPrimary:R.color.textSecondary));
        b.setStrokeColor(ContextCompat.getColorStateList(requireContext(),elegido?R.color.colorPrimary:R.color.softBorder));
        b.setStrokeWidth(elegido?2:1);
    }


    private String normalizarFiltro(String valor) {

        if (valor == null) return "";

        return valor.trim()
                .replace("_", " ")
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }



    private void filtrar() {

        if (binding == null || adapter == null) return;

        String q = binding.inputSearch.getText() == null
                ? ""
                : binding.inputSearch.getText().toString()
                .toLowerCase(Locale.ROOT).trim();

        List<IncidentEntry> salida = new ArrayList<>();

        String estadoFiltro = normalizarFiltro(filtroEstado);
        String prioridadFiltro = normalizarFiltro(filtroPrioridad);

        for (IncidentEntry x : datos) {

            // FILTRO POR ESTADO

            String estadoActual = normalizarFiltro(x.estado);

            boolean coincideEstado =
                    "todos".equals(estadoFiltro)
                            || estadoActual.equals(estadoFiltro);


            // FILTRO POR PRIORIDAD

            String prioridadActual = normalizarFiltro(x.prioridad);

            boolean coincidePrioridad =
                    "todas".equals(prioridadFiltro)
                            || prioridadActual.equals(prioridadFiltro);


            // BUSCADOR

            String titulo = x.titulo == null
                    ? ""
                    : x.titulo.toLowerCase(Locale.ROOT);

            String descripcion = x.descripcion == null
                    ? ""
                    : x.descripcion.toLowerCase(Locale.ROOT);

            String codigo = x.codigo == null
                    ? ""
                    : x.codigo.toLowerCase(Locale.ROOT);

            String id = String.valueOf(x.id);

            boolean coincideTexto = q.isEmpty()
                    || titulo.contains(q)
                    || descripcion.contains(q)
                    || codigo.contains(q)
                    || id.contains(q);


            // APLICAR LOS TRES FILTROS

            if (coincideEstado
                    && coincidePrioridad
                    && coincideTexto) {

                salida.add(x);
            }
        }

        adapter.updateData(salida);

        binding.listMessage.setVisibility(
                salida.isEmpty() ? View.VISIBLE : View.GONE
        );

        binding.listMessage.setText(
                datos.isEmpty()
                        ? "No hay incidentes para mostrar"
                        : "No hay coincidencias con los filtros"
        );
    }


    private void cargar(){
        if(binding==null || viewModel == null)return;
        binding.listMessage.setVisibility(View.VISIBLE);
        binding.listMessage.setText("Cargando incidentes...");
        String token=prefs.getString("TOKEN_JWT","");
        String userCacheId = prefs.getString("USER_NAME", "user_cache");

        com.example.py_damb2026ii.repository.IncidentRepository.getInstance().sincronizarPendientes(
                requireContext(),
                token,
                userCacheId,
                (syncedCount, extraMsg) -> {
                    if (isAdded() && binding != null) {
                        String text = "Se enviaron " + syncedCount + " incidentes pendientes" + (extraMsg != null ? extraMsg : "");
                        com.google.android.material.snackbar.Snackbar.make(binding.getRoot(), text, com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
                        viewModel.cargarIncidentes(token, userCacheId);
                    }
                }
        );

        viewModel.cargarIncidentes(token, userCacheId);
    }

    @Override
    public void onPause() {

        // Detener actualizaciones al salir de la pantalla
        refrescoIncidentes.detener();

        super.onPause();
    }

    @Override
    public void onDestroyView() {

        // Evitar que queden consultas programadas
        refrescoIncidentes.detener();

        super.onDestroyView();

        binding = null;
    }

}
