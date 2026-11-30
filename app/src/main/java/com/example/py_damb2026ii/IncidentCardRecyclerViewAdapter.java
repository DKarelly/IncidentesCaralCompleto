package com.example.py_damb2026ii;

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
import com.example.py_damb2026ii.util.FechaHelper;
import com.example.py_damb2026ii.util.SlaHelper;

/**
 * IncidentCardRecyclerViewAdapter
 * Adaptador de RecyclerView para renderizar tarjetas de incidentes en el listado.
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

        holder.incidentCode.setText(valorSeguro(incident.codigo, "INC-........"));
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

        holder.itemView.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("id_incidente", incident.id);
            Navigation.findNavController(v).navigate(R.id.IncidentDetailFragment, args);
        });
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
        int bg = Color.parseColor("#EAF3EC");
        int fg = Color.parseColor("#197348");

        if (estado != null && (estado.contains("Pendiente") || estado.contains("Error"))) {
            bg = Color.parseColor("#F9E2DF");
            fg = Color.parseColor("#CB746B");
        } else if ("Resuelto".equalsIgnoreCase(estado) || "Cerrado".equalsIgnoreCase(estado)) {
            bg = Color.parseColor("#EAF3EC");
            fg = Color.parseColor("#197348");
        } else if ("En proceso".equalsIgnoreCase(estado)) {
            bg = Color.parseColor("#FFF0D9");
            fg = Color.parseColor("#E85D04");
        } else if ("Abierto".equalsIgnoreCase(estado)) {
            bg = Color.parseColor("#EAF3EC");
            fg = Color.parseColor("#496052");
        }

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(100f);
        textView.setBackground(drawable);
        textView.setTextColor(fg);
    }

    private String formatearFechaCliente(String fechaApi) {
        return FechaHelper.formatearFecha(fechaApi);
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
