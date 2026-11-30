package com.example.py_damb2026ii;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/**
 * UbicacionTecnicoService
 * Servicio en primer plano (Foreground Service) de seguimiento GPS continuo para técnicos.
 * Transmite las coordenadas de ubicación del técnico hacia Supabase mediante RPC.
 */
public class UbicacionTecnicoService extends Service {

    public static final String ACTION_INICIAR = "com.example.py_damb2026ii.INICIAR_GPS";
    public static final String ACTION_DETENER = "com.example.py_damb2026ii.DETENER_GPS";

    public static final String EXTRA_ID_INCIDENTE = "id_incidente";
    public static final String EXTRA_TOKEN = "token";
    public static final String EXTRA_CODIGO_INCIDENTE = "codigo_incidente";

    private static final String CHANNEL_ID = "canal_ubicacion_tecnico";
    private static final int NOTIFICATION_ID = 7301;

    private String codigoIncidenteActual = "";
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;

    private String idIncidenteActual = "";
    private SharedPreferences prefs;

    @Override
    public void onCreate() {
        super.onCreate();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        prefs = getSharedPreferences("USAT_SP", MODE_PRIVATE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_INICIAR;

        if (ACTION_DETENER.equals(action)) {
            detenerSeguimiento(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        String token = "";
        if (intent != null) {
            idIncidenteActual = intent.getStringExtra(EXTRA_ID_INCIDENTE);
            if (idIncidenteActual == null) idIncidenteActual = "";
            token = intent.getStringExtra(EXTRA_TOKEN);
            String codigoRecibido = intent.getStringExtra(EXTRA_CODIGO_INCIDENTE);

            if (codigoRecibido != null && !codigoRecibido.trim().isEmpty()) {
                codigoIncidenteActual = codigoRecibido.trim();
                prefs.edit().putString("GPS_CODIGO_INCIDENTE", codigoIncidenteActual).apply();
            } else {
                codigoIncidenteActual = prefs.getString("GPS_CODIGO_INCIDENTE", "");
            }

            if (!idIncidenteActual.isEmpty()) {
                prefs.edit().putString("GPS_ID_INCIDENTE", idIncidenteActual).apply();
            }
        } else {
            idIncidenteActual = prefs.getString("GPS_ID_INCIDENTE", "");
            token = prefs.getString("TOKEN_JWT", "");
            codigoIncidenteActual = prefs.getString("GPS_CODIGO_INCIDENTE", "");
        }

        if (idIncidenteActual.isEmpty() || token == null || token.isEmpty()) {
            stopSelf();
            return START_NOT_STICKY;
        }

        crearCanalNotificacion();
        Notification notificacion = crearNotificacion();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notificacion, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIFICATION_ID, notificacion);
        }

        iniciarActualizacionesGPS();
        return START_STICKY;
    }

    private void iniciarActualizacionesGPS() {
        boolean permisoPreciso = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean permisoAproximado = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (!permisoPreciso && !permisoAproximado) {
            detenerSeguimiento(true);
            stopSelf();
            return;
        }

        LocationRequest solicitud = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 30000L)
                .setMinUpdateIntervalMillis(15000L)
                .setMinUpdateDistanceMeters(15f)
                .build();

        if (locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                for (Location loc : locationResult.getLocations()) {
                    if (loc != null) {
                        enviarUbicacion(loc);
                    }
                }
            }
        };

        try {
            fusedLocationClient.requestLocationUpdates(solicitud, locationCallback, Looper.getMainLooper());
        } catch (SecurityException e) {
            Log.e("GPS_TECNICO", "Permiso GPS no disponible", e);
            detenerSeguimiento(true);
            stopSelf();
        }
    }

    private void enviarUbicacion(Location ubicacion) {
        SupabaseIncidentRepository.INSTANCE.actualizarUbicacionTecnico(
                idIncidenteActual,
                ubicacion.getLatitude(),
                ubicacion.getLongitude(),
                (double) ubicacion.getAccuracy(),
                kotlinx.coroutines.CoroutineScopeKt.CoroutineScope(kotlinx.coroutines.Dispatchers.getIO()),
                null
        );
        Log.d("GPS_TECNICO", "Ubicación enviada a Supabase");
    }

    private void crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(
                    CHANNEL_ID, "Ubicación del técnico", NotificationManager.IMPORTANCE_LOW
            );
            canal.setDescription("Indica cuándo se está compartiendo la ubicación");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(canal);
            }
        }
    }

    private Notification crearNotificacion() {
        String titulo = codigoIncidenteActual.isEmpty() ? "Seguimiento GPS activo" : "Atendiendo " + codigoIncidenteActual;
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(titulo)
                .setContentText("Transmitiendo ubicación en tiempo real...")
                .setSmallIcon(R.drawable.ic_map_simple)
                .setOngoing(true)
                .build();
    }

    private void detenerSeguimiento(boolean limpiarPrefs) {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        if (limpiarPrefs && prefs != null) {
            prefs.edit().remove("GPS_ID_INCIDENTE").remove("GPS_CODIGO_INCIDENTE").apply();
        }
    }

    @Override
    public void onDestroy() {
        detenerSeguimiento(false);
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
