package com.example.py_damb2026ii;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;
import com.example.py_damb2026ii.databinding.ActivityMainBinding;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.util.RolHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;
    private AppBarConfiguration appBarConfiguration;
    private SharedPreferences prefs;

    private void resaltarBotonNav(ViewGroup boton, boolean seleccionado) {
        boton.setSelected(seleccionado);
        boton.setBackgroundResource(seleccionado ? R.drawable.bg_nav_selected : 0);
        boolean isDarkMode = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int color = ContextCompat.getColor(this, seleccionado ? (isDarkMode ? R.color.caral_gold : R.color.caral_green) : R.color.textSecondary);

        for (int i = 0; i < boton.getChildCount(); i++) {
            View hijo = boton.getChildAt(i);
            if (hijo instanceof TextView) {
                TextView texto = (TextView) hijo;
                texto.setTextColor(color);
                texto.setTypeface(null, seleccionado ? Typeface.BOLD : Typeface.NORMAL);
            }
            if (hijo instanceof ImageView) {
                ImageView icono = (ImageView) hijo;
                icono.setImageTintList(ColorStateList.valueOf(color));
            }
            if (hijo instanceof FrameLayout) {
                FrameLayout marco = (FrameLayout) hijo;
                for (int j = 0; j < marco.getChildCount(); j++) {
                    View elemento = marco.getChildAt(j);
                    if (elemento instanceof ImageView) {
                        ((ImageView) elemento).setImageTintList(ColorStateList.valueOf(color));
                    }
                }
            }
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        getWindow().setStatusBarColor(getColor(R.color.screenBackgroundColor));
        getWindow().setNavigationBarColor(getColor(R.color.softBlue));
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        );

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        verificarPermisoNotificaciones();

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return windowInsets;
        });

        ViewCompat.requestApplyInsets(binding.getRoot());
        prefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);

        if (prefs.getString("TOKEN_JWT", "").isEmpty()) {
            salir();
            return;
        }

        setSupportActionBar(binding.toolbar);

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment_content_main);
        if (host == null) return;

        navController = host.getNavController();
        String rol = prefs.getString("USER_ROLE", "").trim();
        boolean esAdmin = RolHelper.esAdmin(this);
        boolean esTecnico = RolHelper.esTecnico(this);
        boolean puedeGestionar = prefs.getBoolean("PUEDE_GESTIONAR_INCIDENTES", false) || esTecnico;
        boolean mostrarMapa = esAdmin || puedeGestionar || esTecnico;
        boolean mostrarGestion = esAdmin || puedeGestionar;
        boolean mostrarReportes = esAdmin && !esTecnico;

        binding.navReports.setVisibility(mostrarReportes ? View.VISIBLE : View.GONE);
        binding.navReports.setEnabled(mostrarReportes);
        binding.navReports.setClickable(mostrarReportes);

        binding.navMap.setVisibility(mostrarMapa ? View.VISIBLE : View.GONE);
        binding.navManagement.setVisibility(mostrarGestion ? View.VISIBLE : View.GONE);
        binding.navManagement.setEnabled(mostrarGestion);
        binding.navManagement.setClickable(mostrarGestion);

        appBarConfiguration = new AppBarConfiguration.Builder(
                R.id.IncidentListFragment, R.id.MapFragment, R.id.AlertsFragment,
                R.id.AdminReportsFragment, R.id.ProfileFragment, R.id.BranchListFragment, R.id.MachineryFragment
        ).build();

        NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);

        procesarIncidenteIntent(getIntent());
        String pendingId = prefs.getString("PENDING_INCIDENT_ID", "");
        if (!pendingId.isEmpty()) {
            prefs.edit().remove("PENDING_INCIDENT_ID").apply();
            navegarAlDetalleIncidente(pendingId);
        }

        binding.navIncidents.setOnClickListener(v -> volverAIncidentes());
        binding.navMap.setOnClickListener(v -> {
            if (!mostrarMapa) return;
            try {
                if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.MapFragment) {
                    navController.navigate(R.id.MapFragment);
                }
            } catch (Exception e) {
                try {
                    navController.navigate(R.id.MapFragment);
                } catch (Exception ignored) {}
            }
        });
        binding.navManagement.setOnClickListener(v -> {
            if (!mostrarGestion) return;
            if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.BranchListFragment) {
                navController.navigate(R.id.BranchListFragment);
            }
        });
        binding.navReports.setOnClickListener(v -> {
            try {
                if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.AdminReportsFragment) {
                    navController.navigate(R.id.AdminReportsFragment);
                }
            } catch (Exception e) {
                try {
                    navController.navigate(R.id.AdminReportsFragment);
                } catch (Exception ignored) {}
            }
        });
        binding.navMachinery.setOnClickListener(v -> {
            try {
                if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.MachineryFragment) {
                    navController.navigate(R.id.MachineryFragment);
                }
            } catch (Exception e) {
                try {
                    navController.navigate(R.id.MachineryFragment);
                } catch (Exception ignored) {}
            }
        });
        binding.navProfile.setOnClickListener(v -> abrirPerfil());

        binding.fab.setOnClickListener(v -> navController.navigate(R.id.AddIncidentFragment));

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            int id = destination.getId();

            boolean enListado = id == R.id.IncidentListFragment;
            boolean enAlertas = id == R.id.AlertsFragment;
            boolean enPerfil = id == R.id.ProfileFragment;
            boolean enMapa = id == R.id.MapFragment;
            boolean enGestion = id == R.id.BranchListFragment;
            boolean enReportes = id == R.id.AdminReportsFragment;
            boolean enMaquinaria = id == R.id.MachineryFragment;

            resaltarBotonNav(binding.navIncidents, enListado);
            resaltarBotonNav(binding.navMap, enMapa);
            resaltarBotonNav(binding.navManagement, enGestion);
            resaltarBotonNav(binding.navReports, enReportes);
            resaltarBotonNav(binding.navMachinery, enMaquinaria);
            resaltarBotonNav(binding.navProfile, enPerfil);

            binding.toolbar.setVisibility((enListado || enMapa || enGestion || enAlertas || enReportes || enMaquinaria) ? View.GONE : View.VISIBLE);
            binding.bottomBar.setVisibility(View.VISIBLE);

            boolean esTecnicoLocal = RolHelper.esTecnico(this) || "TECNICO".equalsIgnoreCase(rol);
            binding.fab.setVisibility(enListado && !esTecnicoLocal ? View.VISIBLE : View.GONE);

            if (!enListado) {
                String titulo;
                if (id == R.id.MapFragment) titulo = "Mapa de empresas";
                else if (id == R.id.ProfileFragment) titulo = "Mi perfil";
                else if (id == R.id.BranchListFragment) titulo = "Gestión";
                else if (id == R.id.AddCollaboratorFragment) titulo = "Nuevo colaborador";
                else if (id == R.id.AddBranchFragment) titulo = "Nueva sucursal";
                else if (id == R.id.AddIncidentFragment) titulo = "Nuevo incidente";
                else if (id == R.id.IncidentDetailFragment) titulo = "Detalle del incidente";
                else if (id == R.id.AdminReportsFragment) titulo = "Reportes y métricas";
                else if (id == R.id.MachineryFragment) titulo = "Maquinaria";
                else titulo = destination.getLabel() == null ? "IncidentCaral" : destination.getLabel().toString();

                binding.toolbar.setTitle(titulo);
            }
            invalidateOptionsMenu();
        });
    }

    private void volverAIncidentes() {
        if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.IncidentListFragment) {
            navController.popBackStack(R.id.IncidentListFragment, false);
        }
    }

    public void solicitarCerrarSesion() {
        confirmarSalir();
    }

    private void confirmarSalir() {
        new AlertDialog.Builder(this).setTitle("Cerrar sesión")
                .setMessage("¿Deseas salir de IncidentCaral?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salir", (d, w) -> salir()).show();
    }

    private void salir() {
        SesionHelper.cerrarSesionPorVencimiento(this);
    }

    @Override
    public boolean onSupportNavigateUp() {
        return navController != null && NavigationUI.navigateUp(navController, appBarConfiguration) || super.onSupportNavigateUp();
    }

    public void abrirPerfil() {
        if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.ProfileFragment) {
            navController.navigate(R.id.ProfileFragment);
        }
    }

    public void actualizarContadorAlertas() {
        TextView badge = findViewById(R.id.txt_alerts_badge);
        if (badge == null) return;

        SharedPreferences p = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        String token = p.getString("TOKEN_JWT", "");
        if (token.isEmpty()) {
            badge.setVisibility(View.GONE);
            return;
        }

        SupabaseIncidentRepository.INSTANCE.contarNotificacionesPendientes(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<Integer>() {
                    @Override
                    public void onSuccess(@NonNull Integer pendientes) {
                        TextView badgeActual = findViewById(R.id.txt_alerts_badge);
                        if (badgeActual == null || badgeActual != badge) return;

                        if (pendientes > 0) {
                            badge.setVisibility(View.VISIBLE);
                            badge.setText(pendientes > 9 ? "9+" : String.valueOf(pendientes));
                        } else {
                            badge.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {}
                }
        );
    }

    private void verificarPermisoNotificaciones() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.activity.result.ActivityResultLauncher<String> requestPermissionLauncher =
                        registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(), isGranted -> {});
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        procesarIncidenteIntent(intent);
    }

    private void procesarIncidenteIntent(Intent intent) {
        if (intent == null) return;
        String idIncidente = intent.getStringExtra("incidente_id");
        if (idIncidente == null || idIncidente.isEmpty()) {
            idIncidente = intent.getStringExtra("id_incidente");
        }
        if (idIncidente != null && !idIncidente.isEmpty()) {
            intent.removeExtra("incidente_id");
            intent.removeExtra("id_incidente");
            navegarAlDetalleIncidente(idIncidente);
        }
    }

    private void navegarAlDetalleIncidente(String idIncidente) {
        if (navController == null) return;
        Bundle args = new Bundle();
        args.putString("id_incidente", idIncidente);
        try {
            navController.navigate(R.id.IncidentDetailFragment, args);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
