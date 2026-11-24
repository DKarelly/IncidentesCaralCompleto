package com.example.py_damb2026ii;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;

import com.example.py_damb2026ii.network.IncidentEntry;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.List;
import java.util.ArrayList;
import com.example.py_damb2026ii.util.SlaHelper;

/**
 * IncidentCardRecyclerViewAdapter
 * Adaptador de RecyclerView para renderizar tarjetas de incidentes en el listado.
 * Muestra código del incidente, título, fecha, prioridad, estado y etiquetas visuales.
 * Soporta elementos pendientes de sincronización offline con botón de reintento.
 */
public class IncidentCardRecyclerViewAdapter extends RecyclerView.Adapter<IncidentCardViewHolder> {

    private final List<IncidentEntry> incidentList = new ArrayList<>();

    public IncidentCardRecyclerViewAdapter(List<IncidentEntry> incidentList) {
        updateData(incidentList);
    }

    public void updateData(List<IncidentEntry> nuevos) {
        this.incidentList.clear();

        if (nuevos != null) {
            this.incidentList.addAll(nuevos);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public IncidentCardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View layoutView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.usat_incident_card, parent, false);
        return new IncidentCardViewHolder(layoutView);
    }

    @Override
    public void onBindViewHolder(@NonNull IncidentCardViewHolder holder, int position) {
        if (incidentList == null || position >= incidentList.size()) return;

        IncidentEntry incident = incidentList.get(position);

        // Si es un incidente creado offline (ID negativo -id), mostrar tarjeta especial offline
        if (incident.id < 0) {
            holder.incidentCode.setText("OFFLINE");
            holder.incidentTitle.setText(valorSeguro(incident.titulo));
            holder.incidentDate.setText(formatearFechaCliente(incident.fecha_registro));
            holder.incidentTecnico.setText("Toca para reintentar envío ahora");
            holder.incidentSolicitante.setText("Pendiente de sincronizar");
            holder.incidentPriorityChip.setText(valorSeguro(incident.prioridad, "Media"));
            holder.incidentStatusChip.setText(valorSeguro(incident.estado, "Pendiente de sincronización"));
            holder.incidentSla.setVisibility(View.GONE);

            holder.incidentTitle.setTypeface(Typeface.DEFAULT_BOLD);

            aplicarChipPrioridad(holder.incidentPriorityChip, incident.prioridad);
            aplicarChipEstado(holder.incidentStatusChip, incident.estado);

            // Al pulsar sobre la tarjeta offline, reintentar la sincronización manual
            holder.itemView.setOnClickListener(v -> {
                Context ctx = v.getContext();
                android.content.SharedPreferences prefs = ctx.getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
                String token = prefs.getString("TOKEN_JWT", "");
                String userCacheId = prefs.getString("USER_NAME", "");
                com.google.android.material.snackbar.Snackbar.make(v, "Reintentando envío de incidentes pendientes...", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show();
                com.example.py_damb2026ii.repository.IncidentRepository.getInstance().sincronizarPendientes(
                        ctx, token, userCacheId, (syncedCount, extraMsg) -> {
                            String msg = "Se enviaron " + syncedCount + " incidentes pendientes" + (extraMsg != null ? extraMsg : "");
                            com.google.android.material.snackbar.Snackbar.make(v, msg, com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
                        }
                );
            });
        } else {
            // Incidente regular recibido del servidor
            holder.incidentCode.setText(valorSeguro(incident.codigo, "Código no disponible"));
            holder.incidentTitle.setText(valorSeguro(incident.titulo));
            holder.incidentDate.setText(formatearFechaCliente(incident.fecha_registro));
            holder.incidentTecnico.setText(valorSeguro(incident.tecnico, "Sin asignar"));
            holder.incidentSolicitante.setText("Solicita: " + valorSeguro(incident.solicitante, "Sin solicitante"));
            holder.incidentPriorityChip.setText(valorSeguro(incident.prioridad, "Media"));
            holder.incidentStatusChip.setText(valorSeguro(incident.estado, "Abierto"));

            holder.incidentTitle.setTypeface(Typeface.DEFAULT_BOLD);

            aplicarChipPrioridad(holder.incidentPriorityChip, incident.prioridad);
            aplicarChipEstado(holder.incidentStatusChip, incident.estado);
            aplicarSla(holder, incident);

            // Al pulsar sobre la tarjeta, navegar hacia el fragmento de detalle del incidente
            holder.itemView.setOnClickListener(v -> {
                Bundle args = new Bundle();
                args.putInt("id_incidente", incident.id);
                Navigation.findNavController(v).navigate(R.id.IncidentDetailFragment, args);
            });
        }
    }

    @Override
    public int getItemCount() {
        return incidentList != null ? incidentList.size() : 0;
    }

    private String valorSeguro(String valor) {
        return valor != null ? valor : "";
    }

    private String valorSeguro(String valor, String defecto) {
        return (valor != null && !valor.trim().isEmpty()) ? valor : defecto;
    }

    private void aplicarChipPrioridad(android.widget.TextView textView, String prioridad) {
        int bg = Color.parseColor("#F6E5E1");
        int fg = Color.parseColor("#D07B6B");

        if ("Media".equalsIgnoreCase(prioridad)) {
            bg = Color.parseColor("#F7EFD9");
            fg = Color.parseColor("#C38A15");
        } else if ("Baja".equalsIgnoreCase(prioridad)) {
            bg = Color.parseColor("#E4F2E8");
            fg = Color.parseColor("#5C9B78");
        }

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(100f);
        textView.setBackground(drawable);
        textView.setTextColor(fg);
    }

    private void aplicarChipEstado(android.widget.TextView textView, String estado) {
        int bg = Color.parseColor("#EAF4FB");
        int fg = Color.parseColor("#4D88B3");

        if (estado != null && (estado.contains("Pendiente") || estado.contains("Error"))) {
            bg = Color.parseColor("#FDE8E8");
            fg = Color.parseColor("#C53929");
        } else if ("Resuelto".equalsIgnoreCase(estado) || "Cerrado".equalsIgnoreCase(estado)) {
            bg = Color.parseColor("#E7F3EA");
            fg = Color.parseColor("#5C9B78");
        } else if ("En proceso".equalsIgnoreCase(estado)) {
            bg = Color.parseColor("#EAF4FB");
            fg = Color.parseColor("#4D88B3");
        } else if ("Abierto".equalsIgnoreCase(estado)) {
            bg = Color.parseColor("#EEF4F7");
            fg = Color.parseColor("#6C8698");
        }

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(100f);
        textView.setBackground(drawable);
        textView.setTextColor(fg);
    }

    private String formatearFechaCliente(String fechaApi) {
        if (fechaApi == null || fechaApi.trim().isEmpty()) return "";

        try {
            SimpleDateFormat entrada =
                    new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.ENGLISH);
            entrada.setTimeZone(TimeZone.getTimeZone("GMT"));

            Date fecha = entrada.parse(fechaApi);

            if (fecha == null) return fechaApi;

            SimpleDateFormat salida =
                    new SimpleDateFormat("dd MMM yyyy · h:mm a", new Locale("es", "PE"));

            String resultado = salida.format(fecha);
            resultado = resultado.replace("AM", "a. m.").replace("PM", "p. m.");

            return resultado;
        } catch (Exception e) {
            return fechaApi;
        }
    }

    private void aplicarSla(
            IncidentCardViewHolder holder,
            IncidentEntry incident
    ) {

        long fechaRegistro = SlaHelper.parsearFecha(
                incident.fecha_registro
        );

        if (fechaRegistro <= 0) {
            holder.incidentSla.setText("SLA: fecha no disponible");
            holder.incidentSla.setTextColor(SlaHelper.COLOR_GRIS);
            holder.incidentSla.setVisibility(View.VISIBLE);
            return;
        }

        long ahora = System.currentTimeMillis();

        int estadoSla = SlaHelper.calcularSla(
                incident.prioridad,
                incident.estado,
                fechaRegistro,
                ahora
        );

        holder.incidentSla.setText(
                SlaHelper.textoSla(
                        estadoSla,
                        incident.prioridad,
                        fechaRegistro,
                        ahora
                )
        );

        holder.incidentSla.setTextColor(
                SlaHelper.colorSla(estadoSla)
        );

        holder.incidentSla.setVisibility(View.VISIBLE);
    }
}
