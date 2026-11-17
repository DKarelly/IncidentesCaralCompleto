
package com.example.py_damb2026ii.model;

import java.util.List;

public class RptaEstadisticasAdministrador {

    private int code;
    private Data data;
    private String msge;

    public int getCode() {
        return code;
    }

    public Data getData() {
        return data;
    }

    public String getMsge() {
        return msge;
    }

    public static class Data {

        private Filtros filtros;
        private Metricas metricas;

        private int total_incidentes_periodo;
        private int total_resueltos_periodo;

        private List<DistribucionPrioridad> por_prioridad;
        private List<DistribucionEstado> por_estado;
        private List<ResueltosPorDia> resueltos_por_dia;

        public Filtros getFiltros() {
            return filtros;
        }

        public Metricas getMetricas() {
            return metricas;
        }

        public int getTotal_incidentes_periodo() {
            return total_incidentes_periodo;
        }

        public int getTotal_resueltos_periodo() {
            return total_resueltos_periodo;
        }

        public List<DistribucionPrioridad> getPor_prioridad() {
            return por_prioridad;
        }

        public List<DistribucionEstado> getPor_estado() {
            return por_estado;
        }

        public List<ResueltosPorDia> getResueltos_por_dia() {
            return resueltos_por_dia;
        }
    }

    public static class Filtros {

        private String fecha_inicio;
        private String fecha_fin;
        private Integer id_sucursal;

        public String getFecha_inicio() {
            return fecha_inicio;
        }

        public String getFecha_fin() {
            return fecha_fin;
        }

        public Integer getId_sucursal() {
            return id_sucursal;
        }
    }

    public static class Metricas {

        private int abiertos;
        private int resueltos_hoy;
        private int sla_incumplidos;

        public int getAbiertos() {
            return abiertos;
        }

        public int getResueltos_hoy() {
            return resueltos_hoy;
        }

        public int getSla_incumplidos() {
            return sla_incumplidos;
        }
    }

    public static class DistribucionPrioridad {

        private String prioridad;
        private int total;

        public String getPrioridad() {
            return prioridad;
        }

        public int getTotal() {
            return total;
        }
    }

    public static class DistribucionEstado {

        private String estado;
        private int total;

        public String getEstado() {
            return estado;
        }

        public int getTotal() {
            return total;
        }
    }

    public static class ResueltosPorDia {

        private String fecha;
        private String dia;
        private int total;

        public String getFecha() {
            return fecha;
        }

        public String getDia() {
            return dia;
        }

        public int getTotal() {
            return total;
        }
    }
}
