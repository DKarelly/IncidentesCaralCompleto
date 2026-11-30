package com.example.py_damb2026ii;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.py_damb2026ii.repository.SupabaseAuthRepository;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

/**
 * MyFirebaseMessagingService
 * Servicio en segundo plano para el manejo de notificaciones push de FCM usando Supabase.
 */
public class MyFirebaseMessagingService extends FirebaseMessagingService {

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        SharedPreferences prefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        prefs.edit().putString("FCM_TOKEN", token).apply();

        String jwt = prefs.getString("TOKEN_JWT", "");
        if (!jwt.isEmpty()) {
            SupabaseAuthRepository.INSTANCE.registrarTokenPush(token);
        }
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        Map<String, String> data = remoteMessage.getData();
        if (data == null || data.isEmpty()) return;

        String titulo = data.get("titulo");
        String cuerpo = data.get("cuerpo");
        String idIncidente = data.get("incidente_id");
        if (idIncidente == null || idIncidente.isEmpty()) {
            idIncidente = data.get("id_incidente");
        }

        if (titulo == null) titulo = "CARAL";
        if (cuerpo == null) cuerpo = "Tienes una nueva notificación de incidente.";

        SharedPreferences prefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        if (prefs.getString("TOKEN_JWT", "").isEmpty() && idIncidente != null && !idIncidente.isEmpty()) {
            prefs.edit().putString("PENDING_INCIDENT_ID", idIncidente).apply();
        }

        Intent intent = new Intent(this, SplashActivity.class);
        intent.putExtra("incidente_id", idIncidente);
        intent.putExtra("id_incidente", idIncidente);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, "incidentes")
                .setSmallIcon(R.drawable.usat_app_logo)
                .setContentTitle(titulo)
                .setContentText(cuerpo)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
        try {
            notificationManager.notify((int) System.currentTimeMillis(), builder.build());
        } catch (SecurityException ignored) {}
    }
}
