
package com.example.py_damb2026ii.model;

public class RptaContadorNotificaciones {

    private int code;
    private Datos data;
    private String msge;

    public int getCode() {
        return code;
    }

    public Datos getData() {
        return data;
    }

    public String getMsge() {
        return msge;
    }

    public static class Datos {

        private int pendientes;

        public int getPendientes() {
            return pendientes;
        }
    }
}
