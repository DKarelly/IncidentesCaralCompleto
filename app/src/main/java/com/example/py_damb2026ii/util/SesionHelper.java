package com.example.py_damb2026ii.util;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.widget.Toast;

import com.example.py_damb2026ii.LoginActivity;
import com.example.py_damb2026ii.UbicacionTecnicoService;
import com.example.py_damb2026ii.repository.SupabaseAuthRepository;
import com.google.firebase.messaging.FirebaseMessaging;

public class SesionHelper {

    private static boolean isNetworkAvailable(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkCapabilities capabilities = cm.getNetworkCapabilities(cm.getActiveNetwork());
                return capabilities != null && (
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                );
            }
        } catch (Exception ignored) {}
        return true; // Default to true if check fails to avoid false negatives
    }

    public static void cerrarSesionPorVencimiento(Context ctx) {
        if (ctx == null) return;

        SharedPreferences prefs = ctx.getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        long sessionStart = prefs.getLong("SESSION_START", 0L);
        long thirtyDays = 30L * 24L * 60L * 60L * 1000L;
        long now = System.currentTimeMillis();

        // Si no han pasado 30 días, NUNCA cierres sesión por un 401 transitorio o de red tras suspensión/bloqueo de pantalla!
        if (sessionStart > 0 && (now - sessionStart) < thirtyDays) {
            return;
        }

        // No cerrar sesión si el dispositivo está offline (evita falsos 401 tras suspensión o reinicio)
        if (!isNetworkAvailable(ctx)) {
            return;
        }

        SupabaseAuthRepository.INSTANCE.logout();

        try {
            FirebaseMessaging.getInstance().deleteToken();
        } catch (Exception ignored) {}

        prefs.edit().clear().commit();

        try {
            Intent serviceIntent = new Intent(ctx, UbicacionTecnicoService.class);
            ctx.stopService(serviceIntent);
        } catch (Exception ignored) {}

        Toast.makeText(ctx, "Tu sesión expiró. Inicia sesión nuevamente.", Toast.LENGTH_LONG).show();

        Intent intent = new Intent(ctx, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        ctx.startActivity(intent);
    }

    public static boolean puedeGestionarIncidentes(SharedPreferences prefs) {
        if (prefs == null) return false;
        String rol = prefs.getString("USER_ROLE", "");
        boolean puedeGestionar = prefs.getBoolean("PUEDE_GESTIONAR_INCIDENTES", false);
        return "ADMIN_GLOBAL".equalsIgnoreCase(rol) ||
               "ADMIN_EMPRESA".equalsIgnoreCase(rol) ||
               ("EMPLEADO".equalsIgnoreCase(rol) && puedeGestionar);
    }

    public static boolean esAreaAutorizada(SharedPreferences prefs, String areaIncidente) {
        if (prefs == null) return false;
        String rol = prefs.getString("USER_ROLE", "");
        if ("ADMIN_GLOBAL".equalsIgnoreCase(rol) || "ADMIN_EMPRESA".equalsIgnoreCase(rol)) return true;
        String areasStr = prefs.getString("AREAS_AUTORIZADAS", "");
        if (areasStr.isEmpty()) return true;
        if (areaIncidente == null || areaIncidente.trim().isEmpty()) return true;
        String[] areas = areasStr.split(",");
        for (String a : areas) {
            if (a.trim().equalsIgnoreCase(areaIncidente.trim())) {
                return true;
            }
        }
        return false;
    }
}
