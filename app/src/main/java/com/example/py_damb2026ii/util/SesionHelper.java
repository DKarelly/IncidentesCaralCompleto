package com.example.py_damb2026ii.util;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.LoginActivity;
import com.example.py_damb2026ii.R;
import com.example.py_damb2026ii.UbicacionTecnicoService;
import com.example.py_damb2026ii.model.RptaInsertarIncidente;
import com.google.firebase.messaging.FirebaseMessaging;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * SesionHelper
 * Clase utilitaria centralizada para la gestión de cierres de sesión.
 * Maneja la expiración de tokens JWT (respuestas HTTP 401), eliminación de tokens FCM,
 * limpieza de base de datos Room local y detención de servicios GPS en segundo plano.
 */
public class SesionHelper {

    /**
     * Realiza un cierre de sesión seguro cuando la sesión expira o el usuario decide salir.
     * @param ctx Contexto de la aplicación o actividad invocadora.
     */
    public static void cerrarSesionPorVencimiento(Context ctx) {
        if (ctx == null) return;

        SharedPreferences prefs = ctx.getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        String jwt = prefs.getString("TOKEN_JWT", "");

        // 1. Notificar al servidor backend la eliminación del token FCM
        if (!jwt.isEmpty()) {
            eliminarFcmTokenServidor(ctx, jwt);
        }

        // 2. Anular el token de Firebase Messaging localmente
        try {
            FirebaseMessaging.getInstance().deleteToken();
        } catch (Exception ignored) {}

        // 3. Limpiar caché de incidentes e historial en la base de datos Room local
        final String userCacheId = prefs.getString("USER_NAME", "");
        final Context appContext = ctx.getApplicationContext();
        java.util.concurrent.Executors.newSingleThreadExecutor().execute(() -> {
            try {
                if (!userCacheId.isEmpty()) {
                    com.example.py_damb2026ii.local.AppDatabase.getInstance(appContext).incidenteDao().deleteByUsuario(userCacheId);
                    com.example.py_damb2026ii.local.AppDatabase.getInstance(appContext).historialDao().deleteByUsuario(userCacheId);
                } else {
                    com.example.py_damb2026ii.local.AppDatabase.getInstance(appContext).incidenteDao().deleteAll();
                    com.example.py_damb2026ii.local.AppDatabase.getInstance(appContext).historialDao().deleteAll();
                }
            } catch (Exception ignored) {}
        });

        borrarHistorialCache(ctx, prefs.getInt("USER_ID", -1));

        // 4. Borrar SharedPreferences ("USAT_SP")
        prefs.edit().clear().apply();

        // 5. Detener el servicio en primer plano de seguimiento GPS del técnico si estuviera activo
        try {
            Intent serviceIntent = new Intent(ctx, UbicacionTecnicoService.class);
            ctx.stopService(serviceIntent);
        } catch (Exception ignored) {}

        // 6. Notificar al usuario mediante un aviso flotante Toast
        Toast.makeText(ctx, "Tu sesión expiró. Inicia sesión nuevamente.", Toast.LENGTH_LONG).show();

        // 7. Redirigir a LoginActivity eliminando la pila previa de actividades
        Intent intent = new Intent(ctx, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        ctx.startActivity(intent);
    }

    /**
     * Envía una petición asíncrona al backend para desvincular el token FCM del usuario.
     */
    public static void eliminarFcmTokenServidor(Context ctx, String jwtToken) {
        try {
            JCPyAnyApi api = new Retrofit.Builder()
                    .baseUrl(ctx.getString(R.string.dominioWS))
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(JCPyAnyApi.class);

            api.eliminarFcmToken("JWT " + jwtToken).enqueue(new Callback<RptaInsertarIncidente>() {
                @Override
                public void onResponse(@NonNull Call<RptaInsertarIncidente> call, @NonNull Response<RptaInsertarIncidente> response) {}
                @Override
                public void onFailure(@NonNull Call<RptaInsertarIncidente> call, @NonNull Throwable t) {}
            });
        } catch (Exception ignored) {}
    }

    /**
     * Elimina los registros de historial de cambios almacenados en Room para el usuario especificado.
     */
    public static void borrarHistorialCache(Context context, int idUsuario) {
        if (idUsuario <= 0) return;

        Context appContext = context.getApplicationContext();
        new Thread(() -> {
            try {
                com.example.py_damb2026ii.local.AppDatabase
                        .getInstance(appContext)
                        .historialDao()
                        .deleteByUsuario(String.valueOf(idUsuario));
            } catch (Exception e) {
                android.util.Log.e("HISTORIAL_ROOM", "Error limpiando caché", e);
            }
        }).start();
    }
}
