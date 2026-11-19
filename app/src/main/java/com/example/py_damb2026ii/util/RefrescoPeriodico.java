
package com.example.py_damb2026ii.util;

import android.os.Handler;
import android.os.Looper;

public class RefrescoPeriodico {

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final long intervalo;
    private final Runnable accion;

    private boolean activo = false;

    private final Runnable ciclo = new Runnable() {
        @Override
        public void run() {

            if (!activo) return;

            // Ejecutar la consulta de la pantalla
            accion.run();

            // Programar siguiente actualización
            if (activo) {
                handler.postDelayed(this, intervalo);
            }
        }
    };

    public RefrescoPeriodico(long intervalo, Runnable accion) {
        this.intervalo = intervalo;
        this.accion = accion;
    }

    public void iniciar() {

        detener();

        activo = true;

        // Primer refresco dentro de 30 segundos
        handler.postDelayed(ciclo, intervalo);
    }

    public void detener() {

        activo = false;

        handler.removeCallbacks(ciclo);
    }
}
