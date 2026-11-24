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
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.model.RptaContadorNotificaciones;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import com.example.py_damb2026ii.util.RefrescoPeriodico;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;

/**
 * MainActivity
 * Actividad principal contenedora de la interfaz con barra de navegación inferior personalizada y Jetpack NavController.
 * Administra el control de visibilidad por rol (Administrador, Técnico, Solicitante), el monitor de red offline,
 * el contador periódico de alertas no leídas y la redirección de notificaciones push FCM hacia el detalle de incidentes.
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding; // Objeto de ViewBinding de la actividad
    private NavController navController; // Controlador de navegación de Jetpack Navigation
    private AppBarConfiguration appBarConfiguration; // Configuración del mapa de navegación de la barra superior
    private SharedPreferences prefs; // Almacenamiento local de preferencias "USAT_SP"

    // Temporizador para consultar el número de notificaciones sin leer cada 30 segundos
    private final RefrescoPeriodico refrescoContador =
            new RefrescoPeriodico(30000, this::actualizarContadorAlertas);

    /**
     * Resalta visualmente el botón seleccionado en la barra de navegación inferior personalizada.
     * @param boton Contenedor ViewGroup del botón de navegación.
     * @param seleccionado Estado booleano de selección.
     */
    private void resaltarBotonNav(ViewGroup boton, boolean seleccionado) {
        // Establecer el estado de selección
        boton.setSelected(seleccionado);
        boton.setBackgroundResource(seleccionado ? R.drawable.bg_nav_selected : 0);

        // Definir color activo/inactivo
        int color = ContextCompat.getColor(this, seleccionado ? R.color.colorPrimaryDark : R.color.textSecondary);

        // Recorrer los componentes del botón para aplicar color y estilo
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
        // Desactivar ajuste automático de ventanas para personalizar barras del sistema
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        // Configurar colores de la barra de estado y barra de navegación
        getWindow().setStatusBarColor(getColor(R.color.screenBackgroundColor));
        getWindow().setNavigationBarColor(getColor(R.color.softBlue));
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        );

        // Inflar el diseño de la actividad con ViewBinding
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Ajustar paddings para evitar solapamiento con barras de estado/navegación del teléfono
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return windowInsets;
        });

        ViewCompat.requestApplyInsets(binding.getRoot());
        prefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);

        // Suscribirse al monitor de red reactivo para controlar el banner offline y disparar sincronización
        com.example.py_damb2026ii.util.NetworkMonitor networkMonitor = new com.example.py_damb2026ii.util.NetworkMonitor(this);
        networkMonitor.observe(this, isConnected -> {
            if (binding != null && binding.bannerOffline != null) {
                // Mostrar el banner rojo si está sin conexión
                binding.bannerOffline.setVisibility(isConnected ? View.GONE : View.VISIBLE);
            }
            // Si la conexión retorna, sincronizar automáticamente solicitudes offline
            if (Boolean.TRUE.equals(isConnected)) {
                String token = prefs.getString("TOKEN_JWT", "");
                String userCacheId = prefs.getString("USER_NAME", "");
                if (!token.isEmpty() && !userCacheId.isEmpty()) {
                    com.example.py_damb2026ii.repository.IncidentRepository.getInstance().sincronizarPendientes(
                            this, token, userCacheId, (syncedCount, extraMsg) -> runOnUiThread(() -> {
                                if (binding != null) {
                                    String text = "Se enviaron " + syncedCount + " incidentes pendientes" + (extraMsg != null ? extraMsg : "");
                                    Snackbar.make(binding.getRoot(), text, Snackbar.LENGTH_LONG).show();
                                }
                            })
                    );
                }
            }
        });

        // Verificar que exista una sesión JWT activa
        if (prefs.getString("TOKEN_JWT", "").isEmpty()) {
            salir();
            return;
        }

        setSupportActionBar(binding.toolbar);

        // Configurar NavController asignado al NavHostFragment
        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment_content_main);
        if (host == null) return;

        navController = host.getNavController();
        String rol = prefs.getString("USER_ROLE", "").trim();
        boolean esAdministradorEmpresa = "Administrador".equalsIgnoreCase(rol);

        // Control de permisos visuales: Reportes, Mapa y Gestión son exclusivos de Administrador
        binding.navReports.setVisibility(esAdministradorEmpresa ? View.VISIBLE : View.GONE);
        binding.navReports.setEnabled(esAdministradorEmpresa);
        binding.navReports.setClickable(esAdministradorEmpresa);

        binding.navMap.setVisibility(esAdministradorEmpresa ? View.VISIBLE : View.GONE);
        binding.navManagement.setVisibility(esAdministradorEmpresa ? View.VISIBLE : View.GONE);
        binding.navManagement.setEnabled(esAdministradorEmpresa);
        binding.navManagement.setClickable(esAdministradorEmpresa);

        // Definir los destinos superiores de la navegación
        appBarConfiguration = new AppBarConfiguration.Builder(
                R.id.IncidentListFragment, R.id.MapFragment, R.id.AlertsFragment,
                R.id.AdminReportsFragment, R.id.ProfileFragment, R.id.BranchListFragment
        ).build();

        NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);

        // Configurar clics de la barra de navegación inferior
        binding.navIncidents.setOnClickListener(v -> volverAIncidentes());
        binding.navMap.setOnClickListener(v -> {
            if (!esAdministradorEmpresa) return;
            if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.MapFragment) {
                navController.navigate(R.id.MapFragment);
            }
        });
        binding.navManagement.setOnClickListener(v -> {
            if (!esAdministradorEmpresa) return;
            if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.BranchListFragment) {
                navController.navigate(R.id.BranchListFragment);
            }
        });
        binding.navReports.setOnClickListener(v -> {
            if (!esAdministradorEmpresa) return;
            if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.AdminReportsFragment) {
                navController.navigate(R.id.AdminReportsFragment);
            }
        });
        binding.navProfile.setOnClickListener(v -> abrirPerfil());

        // Botón flotante (+) exclusivo del usuario Solicitante para registrar incidentes
        binding.fab.setOnClickListener(v -> navController.navigate(R.id.AddIncidentFragment));

        // Listener de cambios de pantalla para ajustar Toolbar, BottomBar y FAB dinámicamente
        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            int id = destination.getId();

            boolean enListado = id == R.id.IncidentListFragment;
            boolean enAlertas = id == R.id.AlertsFragment;
            boolean enPerfil = id == R.id.ProfileFragment;
            boolean enMapa = id == R.id.MapFragment;
            boolean enGestion = id == R.id.BranchListFragment;
            boolean enReportes = id == R.id.AdminReportsFragment;

            // Actualizar estilo visual de la pestaña activa
            resaltarBotonNav(binding.navIncidents, enListado);
            resaltarBotonNav(binding.navMap, enMapa);
            resaltarBotonNav(binding.navManagement, enGestion);
            resaltarBotonNav(binding.navReports, enReportes);
            resaltarBotonNav(binding.navProfile, enPerfil);

            // Ajustar visibilidad de barras superiores e inferiores
            binding.toolbar.setVisibility((enListado || enMapa || enGestion || enAlertas || enReportes) ? View.GONE : View.VISIBLE);
            binding.bottomBar.setVisibility((enListado || enPerfil || enMapa || enGestion || enAlertas || enReportes) ? View.VISIBLE : View.GONE);

            boolean solicitante = "Solicitante".equalsIgnoreCase(prefs.getString("USER_ROLE", ""));
            binding.fab.setVisibility(enListado && solicitante ? View.VISIBLE : View.GONE);

            // Ajustar el título en la Toolbar superior según el fragmento actual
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
                else titulo = destination.getLabel() == null ? "IncidentApp" : destination.getLabel().toString();

                binding.toolbar.setTitle(titulo);
            }
            invalidateOptionsMenu();
        });

        solicitarPermisoNotificaciones();
        procesarIntentNotificacion(getIntent());
    }

    /** Regresa al listado principal de incidentes si se está en otra pantalla. */
    private void volverAIncidentes() {
        if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.IncidentListFragment) {
            navController.popBackStack(R.id.IncidentListFragment, false);
        }
    }

    public void solicitarCerrarSesion() {
        confirmarSalir();
    }

    /** Muestra diálogo de confirmación para salir de la aplicación. */
    private void confirmarSalir() {
        new AlertDialog.Builder(this).setTitle("Cerrar sesión")
                .setMessage("¿Deseas salir de IncidentApp?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salir", (d, w) -> salir()).show();
    }

    /** Ejecuta la limpieza de sesión y redirige al inicio de sesión. */
    private void salir() {
        String jwt = prefs != null ? prefs.getString("TOKEN_JWT", "") : "";
        if (!jwt.isEmpty()) {
            SesionHelper.eliminarFcmTokenServidor(this, jwt);
        }
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken();
        } catch (Exception ignored) {}

        SesionHelper.borrarHistorialCache(this, prefs.getInt("USER_ID", -1));

        if (prefs != null) {
            prefs.edit().clear().apply();
        } else {
            getSharedPreferences("USAT_SP", Context.MODE_PRIVATE).edit().clear().apply();
        }

        try {
            Intent serviceIntent = new Intent(this, UbicacionTecnicoService.class);
            stopService(serviceIntent);
        } catch (Exception ignored) {}

        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        procesarIntentNotificacion(intent);
    }

    /** Procesa notificaciones al tocar avisos push redirigiendo a la pantalla de detalle del incidente. */
    private void procesarIntentNotificacion(Intent intent) {
        if (intent == null || navController == null) return;
        int idIncidente = intent.getIntExtra("id_incidente", -1);
        if (idIncidente <= 0 && prefs != null) {
            idIncidente = prefs.getInt("PENDING_INCIDENT_ID", -1);
            if (idIncidente > 0) {
                prefs.edit().remove("PENDING_INCIDENT_ID").apply();
            }
        }
        if (idIncidente > 0) {
            Bundle args = new Bundle();
            args.putInt("id_incidente", idIncidente);
            try {
                navController.navigate(R.id.IncidentDetailFragment, args);
            } catch (Exception ignored) {}
        }
    }

    /** Solicita el permiso POST_NOTIFICATIONS en Android 13+. */
    private void solicitarPermisoNotificaciones() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                registerForActivityResult(
                        new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                        isGranted -> {}
                ).launch(android.Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        return navController != null && NavigationUI.navigateUp(navController, appBarConfiguration) || super.onSupportNavigateUp();
    }

    /** Navega hacia la pantalla de perfil del usuario. */
    private void abrirPerfil() {
        if (navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.ProfileFragment) {
            navController.navigate(R.id.ProfileFragment);
        }
    }

    /** Consulta asíncrona a la API para actualizar el indicador flotante (badge) de alertas pendientes. */
    public void actualizarContadorAlertas() {
        if (prefs == null) return;
        TextView badge = findViewById(R.id.txt_alerts_badge);
        if (badge == null) return;

        String token = prefs.getString("TOKEN_JWT", "");
        if (token.isEmpty()) {
            badge.setVisibility(View.GONE);
            return;
        }

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        JCPyAnyApi api = retrofit.create(JCPyAnyApi.class);

        api.contarNotificacionesPendientes("JWT " + token).enqueue(new Callback<RptaContadorNotificaciones>() {
            @Override
            public void onResponse(Call<RptaContadorNotificaciones> call, Response<RptaContadorNotificaciones> response) {
                TextView badgeActual = findViewById(R.id.txt_alerts_badge);
                if (badgeActual == null || badgeActual != badge) return;

                if (!response.isSuccessful() || response.body() == null || response.body().getCode() != 1 || response.body().getData() == null) {
                    return;
                }

                int pendientes = response.body().getData().getPendientes();
                if (pendientes > 0) {
                    badge.setVisibility(View.VISIBLE);
                    badge.setText(pendientes > 9 ? "9+" : String.valueOf(pendientes));
                } else {
                    badge.setVisibility(View.GONE);
                }
            }

            @Override
            public void onFailure(Call<RptaContadorNotificaciones> call, Throwable t) {}
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        actualizarContadorAlertas();
        refrescoContador.iniciar(); // Iniciar timer de 30 segundos
    }
}
