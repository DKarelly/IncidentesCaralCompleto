package com.example.py_damb2026ii;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.model.RptaInsertarIncidente;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * MyFirebaseMessagingService
 * Servicio en segundo plano que extiende FirebaseMessagingService para el manejo de notificaciones push de FCM.
 * Se encarga de capturar y actualizar tokens de dispositivo ante cambios de instalación, y de procesar
 * cargas útiles de datos (data-only payloads) para construir y mostrar notificaciones locales interactivas.
 */
public class MyFirebaseMessagingService extends FirebaseMessagingService {

    /**
     * Invocado automáticamente por Firebase Cloud Messaging cuando se genera o renueva un token de dispositivo.
     * Guarda el token en SharedPreferences y, si hay sesión activa, lo registra en el servidor backend Flask.
     * 
     * @param token Nuevo token FCM generado por Firebase.
     */
    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        Log.d("FCM_TOKEN", "Nuevo token FCM recibido: " + token);

        // Almacenar el token localmente en el archivo de preferencias "USAT_SP"
        SharedPreferences prefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        prefs.edit().putString("FCM_TOKEN", token).apply();

        // Si el usuario ya ha iniciado sesión (existe token JWT), registrar el token FCM en el servidor
        String jwt = prefs.getString("TOKEN_JWT", "");
        if (!jwt.isEmpty()) {
            enviarTokenServidor(jwt, token);
        }
    }

    /**
     * Envía una petición POST asíncrona mediante Retrofit al backend para asociar el token FCM al usuario.
     */
    private void enviarTokenServidor(String jwt, String fcmToken) {
        // Construir cliente HTTP Retrofit 2
        JCPyAnyApi api = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(JCPyAnyApi.class);

        // Crear mapa con el cuerpo de la solicitud JSON
        Map<String, String> body = new HashMap<>();
        body.put("fcm_token", fcmToken);

        // Ejecutar llamada al endpoint api_registrarFcmToken
        api.registrarFcmToken("JWT " + jwt, body).enqueue(new Callback<RptaInsertarIncidente>() {
            @Override
            public void onResponse(@NonNull Call<RptaInsertarIncidente> call, @NonNull Response<RptaInsertarIncidente> response) {
                if (response.isSuccessful()) {
                    Log.d("FCM_TOKEN", "Token FCM registrado en el servidor exitosamente");
                } else {
                    Log.e("FCM_TOKEN", "Error al registrar FCM token en servidor: " + response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<RptaInsertarIncidente> call, @NonNull Throwable t) {
                Log.e("FCM_TOKEN", "Fallo de red al registrar FCM token: " + t.getMessage());
            }
        });
    }

    /**
     * Invocado cuando la aplicación recibe una notificación push enviada desde el servidor a través de FCM.
     * Procesa los datos (título, cuerpo, id_incidente) y lanza una notificación local interactiva.
     * 
     * @param remoteMessage Objeto con la carga útil del mensaje recibido.
     */
    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        // Extraer los datos personalizados (data payload)
        Map<String, String> data = remoteMessage.getData();
        if (data == null || data.isEmpty()) return;

        // Leer los campos enviados por la API de Flask
        String titulo = data.get("titulo");
        String cuerpo = data.get("cuerpo");
        String idIncidenteStr = data.get("id_incidente");

        // Asignar valores por defecto si alguno viniera nulo
        if (titulo == null) titulo = "IncidentApp";
        if (cuerpo == null) cuerpo = "Tienes una nueva notificación de incidente.";

        // Convertir el ID del incidente a entero
        int idIncidente = 0;
        try {
            if (idIncidenteStr != null) {
                idIncidente = Integer.parseInt(idIncidenteStr);
            }
        } catch (NumberFormatException ignored) {}

        SharedPreferences prefs = getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        // Si el usuario no ha iniciado sesión pero recibe una alerta, guardar PENDING_INCIDENT_ID para abrirlo tras el login
        if (prefs.getString("TOKEN_JWT", "").isEmpty() && idIncidente > 0) {
            prefs.edit().putInt("PENDING_INCIDENT_ID", idIncidente).apply();
        }

        // Crear Intent para abrir MainActivity al presionar la notificación
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("id_incidente", idIncidente);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        // Envolver el Intent en un PendingIntent inmutable
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Construir la notificación local utilizando NotificationCompat para compatibilidad
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, "incidentes")
                .setSmallIcon(R.drawable.usat_app_logo)
                .setContentTitle(titulo)
                .setContentText(cuerpo)
                .setAutoCancel(true) // Cerrar la notificación al hacer clic
                .setPriority(NotificationCompat.PRIORITY_HIGH) // Prioridad alta para mostrar banner flotante
                .setContentIntent(pendingIntent);

        // Mostrar la notificación en el sistema
        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
        try {
            notificationManager.notify((int) System.currentTimeMillis(), builder.build());
        } catch (SecurityException ignored) {}
    }
}
