package com.example.py_damb2026ii.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * RolHelper
 * Utilidad centralizada para evaluar los roles reales de Supabase y variantes de administrador.
 */
public class RolHelper {

    public static final String ROL_ADMIN_GLOBAL = "ADMIN_GLOBAL";
    public static final String ROL_ADMIN_EMPRESA = "ADMIN_EMPRESA";
    public static final String ROL_TECNICO = "TECNICO";
    public static final String ROL_EMPLEADO = "EMPLEADO";

    public static String getRolActual(Context context) {
        if (context == null) return "";
        SharedPreferences prefs = context.getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        return prefs.getString("USER_ROLE", "").trim().toUpperCase();
    }

    public static boolean esAdmin(Context context) {
        String rol = getRolActual(context);
        return ROL_ADMIN_GLOBAL.equals(rol) 
                || ROL_ADMIN_EMPRESA.equals(rol) 
                || "ADMINISTRADOR".equals(rol) 
                || "ADMIN".equals(rol)
                || rol.contains("ADMIN");
    }

    public static boolean esAdminGlobal(Context context) {
        return ROL_ADMIN_GLOBAL.equals(getRolActual(context)) || "ADMINISTRADOR GLOBAL".equals(getRolActual(context));
    }

    public static boolean esAdminEmpresa(Context context) {
        return ROL_ADMIN_EMPRESA.equals(getRolActual(context)) || "ADMINISTRADOR DE EMPRESA".equals(getRolActual(context));
    }

    public static boolean esTecnico(Context context) {
        String rol = getRolActual(context);
        return ROL_TECNICO.equals(rol) || rol.contains("TECNICO") || rol.contains("TÉCNICO");
    }

    public static boolean esEmpleado(Context context) {
        String rol = getRolActual(context);
        return ROL_EMPLEADO.equals(rol) || rol.contains("EMPLEADO") || rol.contains("SOLICITANTE");
    }

    public static boolean puedeGestionar(Context context) {
        if (context == null) return false;
        SharedPreferences prefs = context.getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        boolean puede = prefs.getBoolean("PUEDE_GESTIONAR_INCIDENTES", false);
        return esAdmin(context) || puede || esTecnico(context);
    }

    public static String etiquetaRol(String rol) {
        if (rol == null) return "Colaborador";
        String r = rol.trim().toUpperCase();
        switch (r) {
            case "ADMIN_GLOBAL":
            case "ADMINISTRADOR GLOBAL":
                return "Administrador global";
            case "ADMIN_EMPRESA":
            case "ADMINISTRADOR DE EMPRESA":
                return "Administrador de empresa";
            case "TECNICO":
            case "TÉCNICO":
                return "Técnico";
            case "EMPLEADO":
            case "SOLICITANTE":
                return "Empleado";
            default:
                if (r.contains("TECNICO") || r.contains("TÉCNICO")) return "Técnico";
                if (r.contains("ADMIN")) return "Administrador";
                if (r.contains("SOLICITANTE") || r.contains("EMPLEADO")) return "Empleado";
                return rol;
        }
    }

    public static String etiquetaRol(Context context) {
        return etiquetaRol(getRolActual(context));
    }
}
