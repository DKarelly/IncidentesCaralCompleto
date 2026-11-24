package com.example.py_damb2026ii.util;

import android.os.Handler;
import android.os.Looper;

/**
 * RefrescoPeriodico
 * Temporizador reutilizable basado en Handler para ejecutar tareas periódicas en segundo plano
 * (por ejemplo, actualizar el contador de alertas o la lista de incidentes cada 30 segundos).
 */
public class RefrescoPeriodico {

    // Manejador asociado al hilo principal de la interfaz
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long intervalo; // Tiempo de espera en milisegundos
    private final Runnable accion; // Tarea que se ejecutará periódicamente

    private boolean activo = false; // Estado de ejecución del temporizador

    // Tarea Runnable que ejecuta la acción y se autoprograma nuevamente
    private final Runnable ciclo = new Runnable() {
        @Override
        public void run() {
            if (!activo) return;

            // Ejecutar la acción o consulta programada
            accion.run();

            // Programar la siguiente repetición tras el intervalo especificado
            if (activo) {
                handler.postDelayed(this, intervalo);
            }
        }
    };

    /**
     * Constructor del refresco periódico.
     * @param intervalo Tiempo en milisegundos entre cada repetición.
     * @param accion Tarea a ejecutar en cada ciclo.
     */
    public RefrescoPeriodico(long intervalo, Runnable accion) {
        this.intervalo = intervalo;
        this.accion = accion;
    }

    /** Inicia el ciclo de ejecuciones periódicas. */
    public void iniciar() {
        detener();
        activo = true;
        // Programar la primera ejecución tras el intervalo inicial
        handler.postDelayed(ciclo, intervalo);
    }

    /** Detiene las ejecuciones futuras y remueve callbacks pendientes del Handler. */
    public void detener() {
        activo = false;
        handler.removeCallbacks(ciclo);
    }
}
