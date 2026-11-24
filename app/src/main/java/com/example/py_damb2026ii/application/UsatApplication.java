package com.example.py_damb2026ii.application;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * UsatApplication
 * Punto de entrada global de la aplicación Android.
 * Inicializa el contexto de la aplicación, activa vectores compatibles y configura
 * el canal de notificaciones push de alta prioridad para Android 8.0+ (API 26+).
 */
public class UsatApplication extends Application {

    private static UsatApplication instance;
    private static Context appContext;

    /**
     * Retorna la instancia global del Singleton de la aplicación.
     */
    public static UsatApplication getInstance() {
        return instance;
    }

    /**
     * Retorna el Contexto global de la aplicación.
     */
    public static Context getAppContext() {
        return appContext;
    }

    public void setAppContext(Context mAppContext) {
        this.appContext = mAppContext;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;

        this.setAppContext(getApplicationContext());
        // Habilitar compatibilidad con imágenes vectoriales en versiones antiguas de Android
        AppCompatDelegate.setCompatVectorFromResourcesEnabled(true);

        // Inicializar el canal de notificaciones requerido para Android O y superior
        crearCanalNotificaciones();
    }

    /**
     * Crea el canal de notificaciones con ID "incidentes" e importancia ALTA
     * para permitir avisos en pantalla y alertas sonoras de notificaciones push FCM.
     */
    private void crearCanalNotificaciones() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            android.app.NotificationChannel channel = new android.app.NotificationChannel(
                    "incidentes",
                    "Notificaciones de Incidentes",
                    android.app.NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Canal para notificaciones push de incidentes de TI");
            android.app.NotificationManager manager = getSystemService(android.app.NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}
