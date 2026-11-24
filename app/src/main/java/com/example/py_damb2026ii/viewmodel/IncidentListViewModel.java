package com.example.py_damb2026ii.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.py_damb2026ii.network.IncidentEntry;
import com.example.py_damb2026ii.repository.IncidentRepository;

import java.util.List;

/**
 * IncidentListViewModel
 * ViewModel que implementa el patrón de arquitectura MVVM (Model-View-ViewModel).
 * 
 * ¿Por qué se usa un ViewModel?
 * 1. Desacopla la lógica de negocio y de datos respecto a la interfaz visual (Fragmento).
 * 2. Sobrevive a los cambios de configuración del teléfono (como cuando el usuario gira la pantalla).
 * 3. Utiliza LiveData para enviar eventos y datos reactivos hacia la vista (IncidentListFragment).
 */
public class IncidentListViewModel extends AndroidViewModel {

    /**
     * Enumeración (enum) con los estados posibles de la interfaz visual:
     * - LOADING: La aplicación está consultando datos (muestra el indicador de carga).
     * - SUCCESS: Datos cargados correctamente desde el servidor remoto.
     * - ERROR: Ocurrió una falla durante la consulta.
     * - EMPTY: La consulta no devolvió incidentes (lista vacía).
     * - MODO_CACHE: Los datos mostrados provienen de la base de datos local Room (sin conexión).
     * - AUTH_EXPIRED: El token JWT venció (HTTP 401), requiere reorientar al login.
     */
    public enum State {
        LOADING, SUCCESS, ERROR, EMPTY, MODO_CACHE, AUTH_EXPIRED
    }

    // MutableLiveData (modificables dentro del ViewModel)
    private final MutableLiveData<State> state = new MutableLiveData<>(State.LOADING);
    private final MutableLiveData<List<IncidentEntry>> incidentes = new MutableLiveData<>();
    private final MutableLiveData<String> mensajeError = new MutableLiveData<>();
    private final MutableLiveData<Long> finRefresco = new MutableLiveData<>();

    /** Constructor del ViewModel vinculado al ciclo de vida de la aplicación Android. */
    public IncidentListViewModel(@NonNull Application application) {
        super(application);
    }

    // Métodos Getters que exponen LiveData de SOLO LECTURA a la vista (IncidentListFragment)

    /** Retorna el LiveData del estado actual de la interfaz. */
    public LiveData<State> getState() {
        return state;
    }

    /** Retorna el LiveData reactivo con la lista de incidentes. */
    public LiveData<List<IncidentEntry>> getIncidentes() {
        return incidentes;
    }

    /** Retorna el LiveData de mensajes de error. */
    public LiveData<String> getMensajeError() {
        return mensajeError;
    }

    /** Retorna el evento de notificación para ocultar la animación de SwipeRefreshLayout. */
    public LiveData<Long> getFinRefresco() {
        return finRefresco;
    }

    /**
     * Inicia la consulta de incidentes conectándose con la clase Repositorio (IncidentRepository).
     * 
     * @param jwt Token de autenticación del usuario firmado en formato String.
     * @param userCacheId Identificador único de usuario para filtrar los registros locales.
     */
    public void cargarIncidentes(String jwt, String userCacheId) {
        // Notificar a la vista que se inició la carga de datos
        state.setValue(State.LOADING);

        // Solicitar los datos al Repositorio central
        IncidentRepository.getInstance().cargarIncidentes(
                getApplication(), // Contexto global de la aplicación
                jwt,
                userCacheId,
                new IncidentRepository.RepositoryCallback<List<IncidentEntry>>() {
                    
                    /** Callback invocado cuando el repositorio entrega una lista de incidentes. */
                    @Override
                    public void onDataLoaded(List<IncidentEntry> data, boolean isFromCache, String errorMessage) {
                        // Publicar la lista de incidentes recibidos en el LiveData
                        incidentes.postValue(data);

                        // Determinar el nuevo estado de la interfaz visual
                        if (data == null || data.isEmpty()) {
                            state.postValue(State.EMPTY); // Lista vacía
                        } else if (isFromCache) {
                            state.postValue(State.MODO_CACHE); // Datos cargados desde Room (offline)
                        } else {
                            state.postValue(State.SUCCESS); // Datos frescos del servidor
                        }

                        // Si el repositorio envió un mensaje de error, notificarlo a la vista
                        if (errorMessage != null) {
                            mensajeError.postValue(errorMessage);
                        }

                        // Notificar el fin del refresco para detener la animación del SwipeRefreshLayout
                        if (!isFromCache || errorMessage != null) {
                            finRefresco.postValue(System.nanoTime());
                        }
                    }

                    /** Callback invocado cuando el servidor devuelve un código de error HTTP. */
                    @Override
                    public void onHttpError(int code) {
                        if (code == 401) {
                            // Sesión vencida: notificar para que el Fragmento cierre la sesión
                            state.postValue(State.AUTH_EXPIRED);
                        } else {
                            state.postValue(State.ERROR);
                            mensajeError.postValue("HTTP " + code);
                        }
                        // Detener la animación de refresco
                        finRefresco.postValue(System.nanoTime());
                    }
                }
        );
    }
}
