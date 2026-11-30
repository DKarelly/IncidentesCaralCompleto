package com.example.py_damb2026ii;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.py_damb2026ii.network.NotificacionEntry;
import com.example.py_damb2026ii.util.FechaHelper;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * NotificacionAdapter
 * Adaptador de RecyclerView para renderizar la lista de notificaciones en AlertsFragment.
 * Destaca visualmente los avisos no leídos y maneja el evento de selección para navegar al detalle.
 */
public class NotificacionAdapter
        extends RecyclerView.Adapter<NotificacionAdapter.ViewHolder> {

    private final List<NotificacionEntry> lista = new ArrayList<>();

    public interface OnNotificacionClickListener {
        void onClick(NotificacionEntry notificacion);
    }

    private final OnNotificacionClickListener listener;

    public NotificacionAdapter(
            OnNotificacionClickListener listener
    ) {
        this.listener = listener;
    }

    public void actualizar(List<NotificacionEntry> nuevas) {

        lista.clear();

        if (nuevas != null) {
            lista.addAll(nuevas);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notificacion, parent, false);

        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ViewHolder holder,
            int position
    ) {
        Context context = holder.itemView.getContext();
        NotificacionEntry item = lista.get(position);

        // Agrupar por fecha
        String grupo = obtenerGrupo(item.getFecha());

        boolean mostrarGrupo = position == 0
                || !grupo.equals(
                obtenerGrupo(lista.get(position - 1).getFecha())
        );

        holder.txtSection.setVisibility(
                mostrarGrupo ? View.VISIBLE : View.GONE
        );

        holder.txtSection.setText(grupo);

        // Información
        String titulo = item.getTitulo();

        if (item.getIdIncidente() != null && !item.getIdIncidente().isEmpty()
                && item.getCodigoIncidente() != null
                && !item.getCodigoIncidente().trim().isEmpty()) {

            titulo = item.getCodigoIncidente();
        }

        holder.txtTitle.setText(titulo);
        holder.txtMessage.setText(item.getMensaje());
        holder.txtTime.setText(
                obtenerTiempo(item.getFecha())
        );

        // Estado de lectura
        boolean noLeida = item.getLeida() == 0;

        holder.card.setCardBackgroundColor(
                ContextCompat.getColor(
                        context,
                        noLeida ? R.color.caral_soft_green : R.color.softCard
                )
        );

        holder.dot.setVisibility(
                noLeida ? View.VISIBLE : View.INVISIBLE
        );

        // Icono según tipo de notificación
        configurarIcono(holder.txtIcon, item);

        holder.card.setOnClickListener(v -> {

            if (listener != null) {
                listener.onClick(item);
            }

        });
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    // =================================================
    // ICONOS
    // =================================================

    private void configurarIcono(
            TextView icono,
            NotificacionEntry item
    ) {
        Context context = icono.getContext();
        String tipo = item.getTipo() == null
                ? ""
                : item.getTipo().toLowerCase(Locale.ROOT);

        String mensaje = item.getMensaje() == null
                ? ""
                : item.getMensaje().toLowerCase(Locale.ROOT);

        String simbolo = "+";
        int fondo = ContextCompat.getColor(context, R.color.caral_soft_green);
        int texto = ContextCompat.getColor(context, R.color.caral_green);

        if (tipo.contains("asignacion")) {

            simbolo = "↗";
            fondo = ContextCompat.getColor(context, R.color.caral_soft_green);
            texto = ContextCompat.getColor(context, R.color.caral_green);

        } else if (tipo.contains("estado")) {

            if (mensaje.contains("resuelto")
                    || mensaje.contains("cerrado")) {

                simbolo = "✓";
                fondo = ContextCompat.getColor(context, R.color.softSuccess);
                texto = ContextCompat.getColor(context, R.color.textSuccess);

            } else {

                simbolo = "↔";
                fondo = ContextCompat.getColor(context, R.color.caral_soft_green);
                texto = ContextCompat.getColor(context, R.color.caral_green);
            }

        } else if (tipo.contains("sla")) {

            simbolo = "!";
            fondo = ContextCompat.getColor(context, R.color.softDanger);
            texto = ContextCompat.getColor(context, R.color.textDanger);

        }

        icono.setText(simbolo);
        icono.setTextColor(texto);

        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(fondo);

        icono.setBackground(drawable);
    }

    // =================================================
    // AGRUPACIÓN POR FECHA
    // =================================================

    private Date convertirFecha(String fecha) {
        if (fecha == null || fecha.trim().isEmpty()) {
            return null;
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                java.time.OffsetDateTime odt = java.time.OffsetDateTime.parse(fecha);
                return Date.from(odt.toInstant());
            }
        } catch (Exception ignored) {}

        try {
            SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            formato.setTimeZone(TimeZone.getTimeZone("UTC"));
            String limpio = fecha.contains(".") ? fecha.substring(0, fecha.indexOf(".")) : fecha;
            if (limpio.endsWith("Z")) limpio = limpio.substring(0, limpio.length() - 1);
            return formato.parse(limpio);
        } catch (Exception e) {
            return null;
        }
    }

    private String obtenerGrupo(String fechaTexto) {

        Date fecha = convertirFecha(fechaTexto);

        if (fecha == null) {
            return "ANTERIORES";
        }

        Calendar fechaNotificacion = Calendar.getInstance();
        fechaNotificacion.setTime(fecha);

        Calendar hoy = Calendar.getInstance();

        if (mismoDia(fechaNotificacion, hoy)) {
            return "HOY";
        }

        Calendar ayer = (Calendar) hoy.clone();
        ayer.add(Calendar.DAY_OF_YEAR, -1);

        if (mismoDia(fechaNotificacion, ayer)) {
            return "AYER";
        }

        SimpleDateFormat formato =
                new SimpleDateFormat(
                        "EEEE d 'de' MMMM",
                        new Locale("es", "PE")
                );

        return formato.format(fecha).toUpperCase(
                new Locale("es", "PE")
        );
    }

    private boolean mismoDia(Calendar a, Calendar b) {

        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR)
                == b.get(Calendar.DAY_OF_YEAR);
    }

    // =================================================
    // TIEMPO TRANSCURRIDO
    // =================================================

    private String obtenerTiempo(String fechaTexto) {
        return FechaHelper.formatearFecha(fechaTexto);
    }

    // =================================================
    // VIEW HOLDER
    // =================================================

    static class ViewHolder extends RecyclerView.ViewHolder {

        MaterialCardView card;

        TextView txtSection;
        TextView txtIcon;
        TextView txtTitle;
        TextView txtMessage;
        TextView txtTime;
        View dot;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);

            card = itemView.findViewById(R.id.card_notification);
            txtSection = itemView.findViewById(R.id.txt_section_date);
            txtIcon = itemView.findViewById(R.id.txt_notification_icon);
            txtTitle = itemView.findViewById(R.id.txt_notification_title);
            txtMessage = itemView.findViewById(R.id.txt_notification_message);
            txtTime = itemView.findViewById(R.id.txt_notification_time);
            dot = itemView.findViewById(R.id.view_unread_dot);
        }
    }
}
