package com.example.py_damb2026ii.util;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

/**
 * NetworkMonitor
 * Clase reactiva personalizada que extiende LiveData<Boolean> para monitorear el estado de Internet en tiempo real.
 * 
 * ¿Cómo funciona?
 * 1. Hereda de LiveData<Boolean>: Emite true cuando HAY conexión a Internet y false cuando NO HAY conexión.
 * 2. Utiliza ConnectivityManager del sistema Android para escuchar cambios de Wi-Fi / Datos Móviles sin gastar batería.
 * 3. Permite a actividades (como MainActivity) observar dinámicamente si el usuario está offline para mostrar
 *    el banner rojo de "Sin conexión" y activar la sincronización automática apenas retorna el Internet.
 */
public class NetworkMonitor extends LiveData<Boolean> {

    // Servicio del sistema Android encargado de consultar y gestionar conexiones de red
    private final ConnectivityManager connectivityManager;

    // Listener (callback) que escucha en tiempo real cuando una red se conecta, desconecta o cambia de señal
    private final ConnectivityManager.NetworkCallback networkCallback;

    /**
     * Constructor del monitor de conectividad de red.
     * 
     * @param context Contexto de la aplicación para acceder a CONNECTIVITY_SERVICE.
     */
    public NetworkMonitor(Context context) {
        // Obtener el servicio ConnectivityManager desde el contexto global de la aplicación
        connectivityManager = (ConnectivityManager) context.getApplicationContext()
                .getSystemService(Context.CONNECTIVITY_SERVICE);

        // Crear la implementación del callback de eventos de red
        networkCallback = new ConnectivityManager.NetworkCallback() {
            
            /** Invocado cuando el teléfono se conecta a una nueva interfaz de red (Wi-Fi o Datos Móviles). */
            @Override
            public void onAvailable(@NonNull Network network) {
                checkState(); // Verificar de inmediato el estado real de la red
            }

            /** Invocado cuando cambian las capacidades de la red (por ejemplo, cuando se valida el acceso a Internet). */
            @Override
            public void onCapabilitiesChanged(@NonNull Network network, @NonNull NetworkCapabilities caps) {
                // Verificar que la red tenga capacidad de transporte a Internet Y esté validada por Android
                boolean hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                
                // Publicar el resultado booleano en el LiveData hacia los observadores (MainActivity)
                postValue(hasInternet);
            }

            /** Invocado cuando el dispositivo pierde por completo la conexión de red (modo avión o sin señal). */
            @Override
            public void onLost(@NonNull Network network) {
                postValue(false); // Emitir false (modo offline)
            }
        };
    }

    /**
     * Método del ciclo de vida de LiveData:
     * Se activa automáticamente cuando la vista (MainActivity) empieza a observar este LiveData.
     * Registra el callback de red en el sistema operativo Android.
     */
    @Override
    protected void onActive() {
        super.onActive();
        checkState(); // Verificar el estado inicial al momento de activar la pantalla

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            // Android 7.0 (API 24) o superior: Registrar el callback por defecto
            connectivityManager.registerDefaultNetworkCallback(networkCallback);
        } else {
            // Versiones anteriores: Construir una solicitud con filtro NET_CAPABILITY_INTERNET
            NetworkRequest request = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();
            connectivityManager.registerNetworkCallback(request, networkCallback);
        }
    }

    /**
     * Método del ciclo de vida de LiveData:
     * Se ejecuta cuando la vista se destruye o deja de ser visible.
     * Remueve el callback para no gastar batería ni generar fugas de memoria.
     */
    @Override
    protected void onInactive() {
        super.onInactive();
        try {
            // Desregistrar el listener de red del sistema
            connectivityManager.unregisterNetworkCallback(networkCallback);
        } catch (Exception ignored) {}
    }

    /**
     * Comprueba síncronamente el estado actual de la red y emite el valor resultante.
     */
    public void checkState() {
        boolean connected = false;

        if (connectivityManager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // Obtener la red activa actualmente en Android 6.0+
                Network activeNetwork = connectivityManager.getActiveNetwork();
                if (activeNetwork != null) {
                    NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(activeNetwork);
                    // Comprobar que la red activa tenga acceso a Internet y esté validada
                    connected = caps != null
                            && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                }
            } else {
                // Compatibilidad con versiones antiguas de Android
                android.net.NetworkInfo info = connectivityManager.getActiveNetworkInfo();
                connected = info != null && info.isConnected();
            }
        }

        // Publicar el resultado (true o false) hacia los suscriptores
        postValue(connected);
    }
}
