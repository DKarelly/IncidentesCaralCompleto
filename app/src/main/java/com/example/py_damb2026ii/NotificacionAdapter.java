
package com.example.py_damb2026ii;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.py_damb2026ii.network.NotificacionEntry;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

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

        if (item.getIdIncidente() > 0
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
                Color.parseColor(
                        noLeida ? "#EAF3F8" : "#FFFFFF"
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

        String tipo = item.getTipo() == null
                ? ""
                : item.getTipo().toLowerCase(Locale.ROOT);

        String mensaje = item.getMensaje() == null
                ? ""
                : item.getMensaje().toLowerCase(Locale.ROOT);

        String simbolo = "+";
        int fondo = Color.parseColor("#E1F0F7");
        int texto = Color.parseColor("#4E91B3");

        if (tipo.contains("asignacion")) {

            simbolo = "↗";
            fondo = Color.parseColor("#E1F0F7");
            texto = Color.parseColor("#4E91B3");

        } else if (tipo.contains("estado")) {

            if (mensaje.contains("resuelto")
                    || mensaje.contains("cerrado")) {

                simbolo = "✓";
                fondo = Color.parseColor("#E2F1E8");
                texto = Color.parseColor("#579B77");

            } else {

                simbolo = "↔";
                fondo = Color.parseColor("#E1F0F7");
                texto = Color.parseColor("#4E91B3");
            }

        } else if (tipo.contains("sla")) {

            simbolo = "!";
            fondo = Color.parseColor("#FBE6E2");
            texto = Color.parseColor("#D66D60");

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

            SimpleDateFormat formato =
                    new SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss",
                            Locale.getDefault()
                    );

            formato.setLenient(false);

            return formato.parse(fecha);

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

        Date fecha = convertirFecha(fechaTexto);

        if (fecha == null) {
            return fechaTexto == null ? "" : fechaTexto;
        }

        long diferencia = System.currentTimeMillis()
                - fecha.getTime();

        long minutos = Math.max(
                0,
                diferencia / 60000
        );

        if (minutos < 1) {
            return "Hace un momento";
        }

        if (minutos < 60) {
            return "Hace " + minutos + " min";
        }

        long horas = minutos / 60;

        if (horas < 24) {
            return "Hace " + horas
                    + (horas == 1 ? " hora" : " horas");
        }

        long dias = horas / 24;

        if (dias == 1) {
            return "Hace 1 día";
        }

        if (dias < 7) {
            return "Hace " + dias + " días";
        }

        return new SimpleDateFormat(
                "dd MMM · HH:mm",
                new Locale("es", "PE")
        ).format(fecha);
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

            card = itemView.findViewById(
                    R.id.card_notification
            );

            txtSection = itemView.findViewById(
                    R.id.txt_section_date
            );

            txtIcon = itemView.findViewById(
                    R.id.txt_notification_icon
            );

            txtTitle = itemView.findViewById(
                    R.id.txt_notification_title
            );

            txtMessage = itemView.findViewById(
                    R.id.txt_notification_message
            );

            txtTime = itemView.findViewById(
                    R.id.txt_notification_time
            );

            dot = itemView.findViewById(
                    R.id.view_unread_dot
            );
        }
    }
}
