package com.example.py_damb2026ii;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.example.py_damb2026ii.databinding.FragmentAddIncidentBinding;
import com.example.py_damb2026ii.repository.ActivoDto;
import com.example.py_damb2026ii.repository.AreaEmpresaDto;
import com.example.py_damb2026ii.repository.CategoriaEmpresaDto;
import com.example.py_damb2026ii.repository.IncidentCallback;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SucursalDto;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.util.QrHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import android.net.Uri;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * AddIncidentFragment
 * Formulario para el registro de nuevos incidentes soportando áreas, categorías, escáner universal y capitalización de 'Otro'.
 */
public class AddIncidentFragment extends Fragment {

    private FragmentAddIncidentBinding binding;
    private SharedPreferences sharedPref;
    private final List<SucursalDto> sucursalesList = new ArrayList<>();
    private ArrayAdapter<SucursalDto> sucursalAdapter;

    private final List<AreaEmpresaDto> areasList = new ArrayList<>();
    private ArrayAdapter<AreaEmpresaDto> areaAdapter;

    private final List<CategoriaEmpresaDto> categoriasList = new ArrayList<>();
    private ArrayAdapter<CategoriaEmpresaDto> categoriaAdapter;

    private String activoSeleccionadoId = null;
    private static final int MAX_FOTOS = 2;

    private final ArrayList<Uri> fotosSeleccionadas = new ArrayList<>();
    private ActivityResultLauncher<String> selectorGaleria;
    private ActivityResultLauncher<Uri> tomarFoto;
    private Uri fotoTemporal;

    public AddIncidentFragment() {}

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        selectorGaleria = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        agregarFoto(uri);
                    }
                }
        );

        tomarFoto = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                resultado -> {
                    try {
                        if (resultado && fotoTemporal != null) {
                            agregarFoto(fotoTemporal);
                        } else {
                            fotoTemporal = null;
                        }
                    } catch (Exception e) {
                        Log.e("FOTOS_INCIDENTE", "Error procesando foto de cámara", e);
                        mostrarError("No se pudo procesar la fotografía.");
                    }
                }
        );
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        sharedPref = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        binding = FragmentAddIncidentBinding.inflate(inflater, container, false);

        binding.btnAgregarFoto.setOnClickListener(v -> mostrarOpcionesFoto());

        actualizarVistaFotos();
        setupSpinners();
        cargarSucursales();
        cargarAreas();

        binding.btnIrRegistrarSucursal.setVisibility(View.GONE);

        // El escáner de equipo/maquinaria siempre está visible y disponible
        binding.cardEscanearEquipo.setVisibility(View.VISIBLE);

        binding.cardEscanearEquipo.setOnClickListener(v -> {
            if (activoSeleccionadoId != null) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Activo seleccionado")
                        .setMessage("¿Deseas desvincular el activo actual?")
                        .setPositiveButton("Quitar", (dialog, which) -> {
                            activoSeleccionadoId = null;
                            binding.txtEstadoActivo.setText("Identifica el activo con QR · Toca para escanear");
                            Snackbar.make(binding.getRoot(), "Activo desvinculado", Snackbar.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            } else {
                QrHelper.escanearQr(requireContext(), new QrHelper.OnQrScannedListener() {
                    @Override
                    public void onScanned(String rawValue) {
                        consultarActivoQR(rawValue);
                    }
                    @Override public void onError(Exception e) {}
                    @Override public void onCancelled() {}
                });
            }
        });

        binding.addIncidentButton.setOnClickListener(v -> insertarIncidente(() -> {
            Snackbar.make(binding.getRoot(), "Incidente registrado correctamente", Snackbar.LENGTH_LONG)
                    .setAnchorView(requireActivity().findViewById(R.id.fab))
                    .setAction("Action", null).show();
            Navigation.findNavController(v).navigate(R.id.IncidentListFragment);
        }));

        binding.btnCancelAddIncident.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            String tempStr = savedInstanceState.getString("FOTO_TEMPORAL");
            if (tempStr != null) {
                fotoTemporal = Uri.parse(tempStr);
            }
            ArrayList<Uri> restored = savedInstanceState.getParcelableArrayList("FOTOS_SELECCIONADAS");
            if (restored != null) {
                fotosSeleccionadas.clear();
                fotosSeleccionadas.addAll(restored);
                actualizarVistaFotos();
            }
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (fotoTemporal != null) {
            outState.putString("FOTO_TEMPORAL", fotoTemporal.toString());
        }
        outState.putParcelableArrayList("FOTOS_SELECCIONADAS", fotosSeleccionadas);
    }

    private <T> ArrayAdapter<T> crearAdapterSpinner(List<T> items) {
        ArrayAdapter<T> adapter = new ArrayAdapter<T>(requireContext(), android.R.layout.simple_spinner_item, items) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView tv = view.findViewById(android.R.id.text1);
                if (tv != null) {
                    tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.textPrimary));
                    tv.setTextSize(14f);
                }
                return view;
            }

            @Override
            public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View view = super.getDropDownView(position, convertView, parent);
                TextView tv = view.findViewById(android.R.id.text1);
                if (tv != null) {
                    tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.textPrimary));
                    tv.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.screenBackground));
                    tv.setTextSize(14f);
                }
                return view;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private ArrayAdapter<String> crearAdapterStringSpinner(String[] items) {
        List<String> list = Arrays.asList(items);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(requireContext(), android.R.layout.simple_spinner_item, list) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView tv = view.findViewById(android.R.id.text1);
                if (tv != null) {
                    tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.textPrimary));
                    tv.setTextSize(14f);
                }
                return view;
            }

            @Override
            public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View view = super.getDropDownView(position, convertView, parent);
                TextView tv = view.findViewById(android.R.id.text1);
                if (tv != null) {
                    tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.textPrimary));
                    tv.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.screenBackground));
                    tv.setTextSize(14f);
                }
                return view;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private void setupSpinners() {
        String[] prioridades = {"🔴 Alta", "🟡 Media", "🟢 Baja"};
        ArrayAdapter<String> prioAdapter = crearAdapterStringSpinner(prioridades);
        binding.prioridadSpinner.setAdapter(prioAdapter);
    }

    private void cargarAreas() {
        areaAdapter = crearAdapterSpinner(areasList);
        binding.areaSpinner.setAdapter(areaAdapter);

        SupabaseIncidentRepository.INSTANCE.listarAreasEmpresa(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<AreaEmpresaDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<AreaEmpresaDto> data) {
                        if (!isAdded() || binding == null) return;

                        String areasAuthStr = sharedPref.getString("AREAS_AUTORIZADAS", "");
                        List<AreaEmpresaDto> filtradas = new ArrayList<>();
                        if (areasAuthStr.isEmpty()) {
                            filtradas.addAll(data);
                        } else {
                            String[] authArr = areasAuthStr.split(",");
                            for (AreaEmpresaDto area : data) {
                                boolean permitida = false;
                                for (String a : authArr) {
                                    if (a.trim().equalsIgnoreCase(area.getNombre().trim()) || a.trim().equalsIgnoreCase(area.getId())) {
                                        permitida = true;
                                        break;
                                    }
                                }
                                if (permitida) {
                                    filtradas.add(area);
                                }
                            }
                            if (filtradas.isEmpty()) {
                                filtradas.addAll(data);
                            }
                        }

                        areasList.clear();
                        areasList.addAll(filtradas);
                        areaAdapter.notifyDataSetChanged();

                        if (!areasList.isEmpty()) {
                            binding.areaSpinner.setSelection(0);
                            actualizarAreaSeleccionada(areasList.get(0));
                        }
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        Snackbar.make(binding.getRoot(), "Error cargando áreas: " + message, Snackbar.LENGTH_LONG).show();
                    }
                }
        );

        binding.areaSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < areasList.size()) {
                    actualizarAreaSeleccionada(areasList.get(position));
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void actualizarAreaSeleccionada(AreaEmpresaDto area) {
        if (binding == null) return;
        boolean esTi = area.getNombre() != null && area.getNombre().toUpperCase(Locale.ROOT).contains("TI");
        binding.cardEscanearEquipo.setVisibility(View.VISIBLE);
        cargarCategoriasPorArea(area.getId(), esTi);
    }

    private void cargarCategoriasPorArea(String areaId, boolean esTi) {
        categoriaAdapter = crearAdapterSpinner(categoriasList);
        binding.categoriaSpinner.setAdapter(categoriaAdapter);

        SupabaseIncidentRepository.INSTANCE.listarCategoriasPorArea(
                areaId,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<CategoriaEmpresaDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<CategoriaEmpresaDto> data) {
                        if (!isAdded() || binding == null) return;
                        categoriasList.clear();
                        if (data.isEmpty() && esTi) {
                            categoriasList.add(new CategoriaEmpresaDto("1", areaId, "Red", true));
                            categoriasList.add(new CategoriaEmpresaDto("2", areaId, "Hardware", true));
                            categoriasList.add(new CategoriaEmpresaDto("3", areaId, "Software", true));
                            categoriasList.add(new CategoriaEmpresaDto("4", areaId, "Acceso", true));
                            categoriasList.add(new CategoriaEmpresaDto("5", areaId, "Impresora", true));
                        }
                        boolean tieneOtro = false;
                        for (CategoriaEmpresaDto c : data) {
                            if ("Otro".equalsIgnoreCase(c.getNombre())) {
                                tieneOtro = true;
                                break;
                            }
                        }
                        if (!tieneOtro) {
                            categoriasList.add(new CategoriaEmpresaDto("0", areaId, "Otro", true));
                        }
                        if (!data.isEmpty()) {
                            categoriasList.addAll(data);
                        }
                        categoriaAdapter.notifyDataSetChanged();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        categoriasList.clear();
                        if (esTi) {
                            categoriasList.add(new CategoriaEmpresaDto("1", areaId, "Red", true));
                            categoriasList.add(new CategoriaEmpresaDto("2", areaId, "Hardware", true));
                            categoriasList.add(new CategoriaEmpresaDto("3", areaId, "Software", true));
                            categoriasList.add(new CategoriaEmpresaDto("4", areaId, "Acceso", true));
                            categoriasList.add(new CategoriaEmpresaDto("5", areaId, "Impresora", true));
                        }
                        categoriasList.add(new CategoriaEmpresaDto("0", areaId, "Otro", true));
                        categoriaAdapter.notifyDataSetChanged();
                    }
                }
        );

        binding.categoriaSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < categoriasList.size()) {
                    CategoriaEmpresaDto cat = categoriasList.get(position);
                    String nombreCat = cat.getNombre() != null ? cat.getNombre().trim() : "";
                    if ("Otro".equalsIgnoreCase(nombreCat) || nombreCat.toLowerCase(Locale.ROOT).contains("otro")) {
                        binding.categoriaCustomInput.setVisibility(View.VISIBLE);
                    } else {
                        binding.categoriaCustomInput.setVisibility(View.GONE);
                    }
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void cargarSucursales() {
        sucursalAdapter = crearAdapterSpinner(sucursalesList);
        binding.sucursalSpinner.setAdapter(sucursalAdapter);

        SupabaseIncidentRepository.INSTANCE.listarSucursales(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<SucursalDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<SucursalDto> data) {
                        if (!isAdded() || binding == null) return;
                        sucursalesList.clear();
                        sucursalesList.addAll(data);
                        sucursalAdapter.notifyDataSetChanged();

                        String rol = sharedPref.getString("USER_ROLE", "").trim();
                        String userSucursalId = sharedPref.getString("USER_SUCURSAL_ID", "");

                        if ("EMPLEADO".equalsIgnoreCase(rol) || "TECNICO".equalsIgnoreCase(rol) || "Técnico".equalsIgnoreCase(rol) || "Solicitante".equalsIgnoreCase(rol)) {
                            for (int i = 0; i < sucursalesList.size(); i++) {
                                if (sucursalesList.get(i).getId().equals(userSucursalId)) {
                                    binding.sucursalSpinner.setSelection(i);
                                    break;
                                }
                            }
                            binding.sucursalSpinner.setEnabled(false);
                        } else {
                            binding.sucursalSpinner.setEnabled(true);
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

    private void consultarActivoQR(String codigoQR) {
        SupabaseIncidentRepository.INSTANCE.buscarActivoPorQr(
                codigoQR,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<ActivoDto>() {
                    @Override
                    public void onSuccess(@NonNull ActivoDto activo) {
                        if (!isAdded() || binding == null) return;
                        if (activo != null) {
                            activoSeleccionadoId = activo.getId();
                            binding.txtEstadoActivo.setText(activo.getNombre() + " (" + activo.getTipo() + ")");
                            Snackbar.make(binding.getRoot(), "Activo vinculado correctamente", Snackbar.LENGTH_SHORT).show();
                        } else {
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

    private String capitalizarPrimeraLetra(String texto) {
        if (texto == null || texto.trim().isEmpty()) return "";
        String t = texto.trim();
        if (t.length() == 1) return t.toUpperCase(Locale.ROOT);
        return t.substring(0, 1).toUpperCase(Locale.ROOT) + t.substring(1);
    }

    private void insertarIncidente(Runnable transaccionOK) {
        String titulo = binding.tituloEditText.getText() != null
                ? binding.tituloEditText.getText().toString().trim() : "";

        String descripcion = binding.descripcionEditText.getText() != null
                ? binding.descripcionEditText.getText().toString().trim() : "";

        if (titulo.isEmpty() || descripcion.isEmpty()) {
            Snackbar.make(binding.getRoot(),
                    "Complete el título y la descripción",
                    Snackbar.LENGTH_LONG).show();
            return;
        }

        AreaEmpresaDto areaSeleccionada = (AreaEmpresaDto) binding.areaSpinner.getSelectedItem();
        if (areaSeleccionada == null) {
            Snackbar.make(binding.getRoot(), "Debe seleccionar un área", Snackbar.LENGTH_LONG).show();
            return;
        }
        String areaId = areaSeleccionada.getId();

        SucursalDto sucursalSeleccionada = (SucursalDto) binding.sucursalSpinner.getSelectedItem();
        if (sucursalSeleccionada == null) {
            Snackbar.make(binding.getRoot(), "Debe seleccionar una sucursal", Snackbar.LENGTH_LONG).show();
            return;
        }
        String empresaId = sucursalSeleccionada.getEmpresaId();
        String sucursalId = sucursalSeleccionada.getId();

        CategoriaEmpresaDto catSeleccionada = (CategoriaEmpresaDto) binding.categoriaSpinner.getSelectedItem();
        if (catSeleccionada == null) {
            Snackbar.make(binding.getRoot(), "Debe seleccionar una categoría", Snackbar.LENGTH_LONG).show();
            return;
        }
        String categoria = catSeleccionada.getNombre();
        String categoriaDetalle = null;
        if ("Otro".equalsIgnoreCase(categoria) || categoria.toLowerCase(Locale.ROOT).contains("otro")) {
            String rawDetalle = binding.categoriaCustomEdit.getText() != null
                    ? binding.categoriaCustomEdit.getText().toString().trim() : "";
            if (rawDetalle.isEmpty()) {
                Snackbar.make(binding.getRoot(), "Debe especificar el detalle para la categoría 'Otro'", Snackbar.LENGTH_LONG).show();
                return;
            }
            categoriaDetalle = capitalizarPrimeraLetra(rawDetalle);
        }

        String prioridadRaw = binding.prioridadSpinner.getSelectedItem().toString();
        String prioridad = "Media";
        if (prioridadRaw.contains("Alta")) {
            prioridad = "Alta";
        } else if (prioridadRaw.contains("Baja")) {
            prioridad = "Baja";
        }

        String finalActivoId = activoSeleccionadoId;

        binding.addIncidentButton.setEnabled(false);
        binding.addIncidentButton.setText("Enviando...");

        SupabaseIncidentRepository.INSTANCE.registrarIncidente(
                empresaId,
                sucursalId,
                areaId,
                titulo,
                descripcion,
                categoria,
                categoriaDetalle,
                prioridad,
                finalActivoId,
                new IncidentCallback() {
                    @Override
                    public void onSuccess(@NonNull String incidenteId) {
                        if (!isAdded() || binding == null) return;

                        if (!fotosSeleccionadas.isEmpty()) {
                            binding.addIncidentButton.setText("Subiendo fotos...");
                            SupabaseIncidentRepository.INSTANCE.subirFotos(
                                    requireContext(),
                                    incidenteId,
                                    fotosSeleccionadas,
                                    new IncidentCallback() {
                                        @Override
                                        public void onSuccess(@NonNull String id) {
                                            if (!isAdded() || binding == null) return;
                                            binding.addIncidentButton.setEnabled(true);
                                            binding.addIncidentButton.setText("Enviar incidente");
                                            if (transaccionOK != null) transaccionOK.run();
                                        }

                                        @Override
                                        public void onError(@NonNull String message) {
                                            if (!isAdded() || binding == null) return;
                                            binding.addIncidentButton.setEnabled(true);
                                            binding.addIncidentButton.setText("Enviar incidente");
                                            Snackbar.make(binding.getRoot(), "Incidente creado, pero error al subir fotos: " + message, Snackbar.LENGTH_LONG).show();
                                            if (transaccionOK != null) transaccionOK.run();
                                        }
                                    },
                                    androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(AddIncidentFragment.this)
                            );
                        } else {
                            binding.addIncidentButton.setEnabled(true);
                            binding.addIncidentButton.setText("Enviar incidente");
                            if (transaccionOK != null) transaccionOK.run();
                        }
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        if (!isAdded() || binding == null) return;
                        binding.addIncidentButton.setEnabled(true);
                        binding.addIncidentButton.setText("Enviar incidente");
                        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                    }
                },
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this)
        );
    }

    private void mostrarOpcionesFoto() {
        if (fotosSeleccionadas.size() >= MAX_FOTOS) {
            Snackbar.make(binding.getRoot(), "Solo puedes adjuntar 2 fotografías.", Snackbar.LENGTH_SHORT).show();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Agregar fotografía")
                .setItems(new CharSequence[]{"Cámara", "Galería"}, (dialog, which) -> {
                    if (which == 0) {
                        abrirCamara();
                    } else {
                        selectorGaleria.launch("image/*");
                    }
                })
                .show();
    }

    private void abrirCamara() {
        try {
            File photoDir = new File(requireContext().getCacheDir(), "incident_photos");
            if (!photoDir.exists()) {
                photoDir.mkdirs();
            }
            File fotoFile = File.createTempFile("incidente_" + System.currentTimeMillis(), ".jpg", photoDir);
            fotoTemporal = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".fileprovider", fotoFile);
            tomarFoto.launch(fotoTemporal);
        } catch (Exception e) {
            Log.e("FOTOS_INCIDENTE", "No se pudo iniciar la cámara", e);
            mostrarError("No se pudo iniciar la cámara");
        }
    }

    private void agregarFoto(Uri uri) {
        if (fotosSeleccionadas.size() >= MAX_FOTOS) return;
        new Thread(() -> {
            try {
                Uri compressed = comprimirYGuardarImagen(requireContext(), uri);
                if (isAdded() && getActivity() != null) {
                    requireActivity().runOnUiThread(() -> {
                        if (binding == null) return;
                        fotosSeleccionadas.add(compressed);
                        actualizarVistaFotos();
                    });
                }
            } catch (Exception e) {
                Log.e("FOTOS_INCIDENTE", "Error procesando foto", e);
                if (isAdded() && getActivity() != null) {
                    requireActivity().runOnUiThread(() -> {
                        mostrarError("Error al procesar la fotografía.");
                    });
                }
            }
        }).start();
    }

    private Uri comprimirYGuardarImagen(Context context, Uri sourceUri) {
        try {
            android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeStream(context.getContentResolver().openInputStream(sourceUri), null, options);
            int width = options.outWidth;
            int height = options.outHeight;

            int maxDimension = 1600;
            int sampleSize = 1;
            if (width > maxDimension || height > maxDimension) {
                int halfWidth = width / 2;
                int halfHeight = height / 2;
                while ((halfWidth / sampleSize) >= maxDimension && (halfHeight / sampleSize) >= maxDimension) {
                    sampleSize *= 2;
                }
            }

            options.inJustDecodeBounds = false;
            options.inSampleSize = sampleSize;
            android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(context.getContentResolver().openInputStream(sourceUri), null, options);
            if (bitmap == null) return sourceUri;

            if (bitmap.getWidth() > maxDimension || bitmap.getHeight() > maxDimension) {
                float scale = Math.min((float) maxDimension / bitmap.getWidth(), (float) maxDimension / bitmap.getHeight());
                int newW = Math.round(bitmap.getWidth() * scale);
                int newH = Math.round(bitmap.getHeight() * scale);
                bitmap = android.graphics.Bitmap.createScaledBitmap(bitmap, newW, newH, true);
            }

            File photoDir = new File(context.getCacheDir(), "incident_photos");
            if (!photoDir.exists()) {
                photoDir.mkdirs();
            }
            File compressedFile = new File(photoDir, "compressed_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(compressedFile);
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, fos);
            fos.flush();
            fos.close();
            bitmap.recycle();

            return FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", compressedFile);
        } catch (Exception e) {
            Log.e("FOTOS_INCIDENTE", "Error compressing image", e);
            return sourceUri;
        }
    }

    private void actualizarVistaFotos() {
        if (binding == null) return;
        if (binding.fotosContador != null) {
            binding.fotosContador.setText(fotosSeleccionadas.size() + " / " + MAX_FOTOS);
        }
        if (binding.fotosPreviewContainer != null) {
            View btnAgregar = binding.fotosPreviewContainer.findViewById(R.id.btn_agregar_foto);
            binding.fotosPreviewContainer.removeAllViews();
            for (Uri uri : fotosSeleccionadas) {
                ImageView img = new ImageView(requireContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(76), dp(80));
                lp.rightMargin = dp(8);
                img.setLayoutParams(lp);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setBackgroundColor(Color.parseColor("#EAF3EC"));
                Glide.with(this).load(uri).centerCrop().override(240, 240).into(img);
                binding.fotosPreviewContainer.addView(img);
            }
            if (fotosSeleccionadas.size() < MAX_FOTOS && btnAgregar != null) {
                binding.fotosPreviewContainer.addView(btnAgregar);
            }
        }
    }

    private int dp(int val) {
        return (int) (val * getResources().getDisplayMetrics().density);
    }

    private void mostrarError(String mensaje) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
