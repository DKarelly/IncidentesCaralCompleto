package com.example.py_damb2026ii.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * FechaHelper
 * Utilidad centralizada para formatear fechas ISO en formato "25 Nov 2026, 20:40".
 */
public class FechaHelper {

    public static String formatearFecha(String fechaIso) {
        if (fechaIso == null || fechaIso.trim().isEmpty()) return "";
        try {
            Date fecha;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                java.time.OffsetDateTime odt = java.time.OffsetDateTime.parse(fechaIso);
                java.time.ZonedDateTime localZt = odt.atZoneSameInstant(java.time.ZoneId.systemDefault());
                fecha = Date.from(localZt.toInstant());
            } else {
                SimpleDateFormat formatoIso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
                formatoIso.setTimeZone(TimeZone.getTimeZone("UTC"));
                String limpio = fechaIso.contains(".") ? fechaIso.substring(0, fechaIso.indexOf(".")) : fechaIso;
                if (limpio.endsWith("Z")) limpio = limpio.substring(0, limpio.length() - 1);
                fecha = formatoIso.parse(limpio);
            }
            SimpleDateFormat sdf = new SimpleDateFormat("d MMM yyyy, HH:mm", new Locale("es", "ES"));
            return capitalizarMes(sdf.format(fecha));
        } catch (Exception e) {
            return fechaIso.length() >= 16 ? fechaIso.replace("T", ", ").substring(0, 16) : fechaIso;
        }
    }

    private static String capitalizarMes(String texto) {
        if (texto == null) return "";
        StringBuilder sb = new StringBuilder();
        boolean capitalizeNext = false;
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (Character.isDigit(c)) {
                sb.append(c);
            } else if (c == ' ' || c == '.') {
                sb.append(c);
                capitalizeNext = true;
            } else if (capitalizeNext && Character.isLetter(c)) {
                sb.append(Character.toUpperCase(c));
                capitalizeNext = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString().replace(".", "");
    }
}
