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
 * ViewModel de la arquitectura MVVM para la pantalla de listado de incidentes.
 * Expone objetos LiveData observables para la lista de incidentes y el estado de carga (State).
 * Garantiza que la UI sobreviva a cambios de configuración (como rotación de pantalla).
 */
public class IncidentListViewModel extends AndroidViewModel {

    /** Estados posibles de la vista durante la carga de datos. */
    public enum State {
        LOADING, SUCCESS, ERROR, EMPTY, MODO_CACHE, AUTH_EXPIRED
    }

    // LiveData reactivos expuestos a la vista
    private final MutableLiveData<State> state = new MutableLiveData<>(State.LOADING);
    private final MutableLiveData<List<IncidentEntry>> incidentes = new MutableLiveData<>();
    private final MutableLiveData<String> mensajeError = new MutableLiveData<>();
    private final MutableLiveData<Long> finRefresco = new MutableLiveData<>();

    public LiveData<Long> getFinRefresco() {
        return finRefresco;
    }

    public IncidentListViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<State> getState() {
        return state;
    }

    public LiveData<List<IncidentEntry>> getIncidentes() {
        return incidentes;
    }

    public LiveData<String> getMensajeError() {
        return mensajeError;
    }

    /**
     * Inicia la consulta de incidentes mediante el Repositorio de datos.
     * @param jwt Token de autenticación del usuario.
     * @param userCacheId Identificador del usuario para filtrar la caché local.
     */
    public void cargarIncidentes(String jwt, String userCacheId) {
        state.setValue(State.LOADING);
        IncidentRepository.getInstance().cargarIncidentes(
                getApplication(),
                jwt,
                userCacheId,
                new IncidentRepository.RepositoryCallback<List<IncidentEntry>>() {
                    @Override
                    public void onDataLoaded(List<IncidentEntry> data, boolean isFromCache, String errorMessage) {
                        incidentes.postValue(data);
                        if (data == null || data.isEmpty()) {
                            state.postValue(State.EMPTY);
                        } else if (isFromCache) {
                            state.postValue(State.MODO_CACHE);
                        } else {
                            state.postValue(State.SUCCESS);
                        }
                        if (errorMessage != null) {
                            mensajeError.postValue(errorMessage);
                        }

                        // Notificar fin de refresco para detener el SwipeRefreshLayout
                        if (!isFromCache || errorMessage != null) {
                            finRefresco.postValue(System.nanoTime());
                        }
                    }

                    @Override
                    public void onHttpError(int code) {
                        if (code == 401) {
                            state.postValue(State.AUTH_EXPIRED);
                        } else {
                            state.postValue(State.ERROR);
                            mensajeError.postValue("HTTP " + code);
                        }
                        finRefresco.postValue(System.nanoTime());
                    }
                }
        );
    }
}
