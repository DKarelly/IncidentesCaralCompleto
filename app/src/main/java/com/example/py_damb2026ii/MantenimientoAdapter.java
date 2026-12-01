package com.example.py_damb2026ii;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.py_damb2026ii.repository.MantenimientoDto;
import com.example.py_damb2026ii.util.FechaHelper;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * MantenimientoAdapter
 * Adaptador para listar y gestionar órdenes de mantenimiento en MachineryFragment.
 */
public class MantenimientoAdapter extends RecyclerView.Adapter<MantenimientoAdapter.ViewHolder> {

    private final List<MantenimientoDto> lista = new ArrayList<>();
    private final OnMantenimientoActionListener listener;

    public interface OnMantenimientoActionListener {
        void onIniciar(MantenimientoDto mant);
        void onFinalizar(MantenimientoDto mant);
        void onClick(MantenimientoDto mant);
    }

    public MantenimientoAdapter(OnMantenimientoActionListener listener) {
        this.listener = listener;
    }

    public void actualizar(List<MantenimientoDto> nuevas) {
        lista.clear();
        if (nuevas != null) {
            lista.addAll(nuevas);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_mantenimiento, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MantenimientoDto item = lista.get(position);

        holder.txtCodigo.setText(item.getCodigo());
        holder.txtDescripcion.setText(item.getDescripcion());

        String fechas = "Programado: " + FechaHelper.formatearFecha(item.getInicioProgramado());
        if (item.getFinProgramado() != null && !item.getFinProgramado().isEmpty()) {
            fechas += " — " + FechaHelper.formatearFecha(item.getFinProgramado());
        }
        holder.txtFechas.setText(fechas);

        aplicarChipEstadoMantenimiento(holder.txtEstado, item.getEstado());

        String estado = item.getEstado() != null ? item.getEstado().toUpperCase(Locale.ROOT) : "";
        if ("PROGRAMADO".equals(estado) || "PENDIENTE".equals(estado)) {
            holder.btnIniciar.setVisibility(View.VISIBLE);
            holder.btnFinalizar.setVisibility(View.GONE);
        } else if ("EN_CURSO".equals(estado)) {
            holder.btnIniciar.setVisibility(View.GONE);
            holder.btnFinalizar.setVisibility(View.VISIBLE);
        } else {
            holder.btnIniciar.setVisibility(View.GONE);
            holder.btnFinalizar.setVisibility(View.GONE);
        }

        holder.btnIniciar.setOnClickListener(v -> {
            if (listener != null) listener.onIniciar(item);
        });

        holder.btnFinalizar.setOnClickListener(v -> {
            if (listener != null) listener.onFinalizar(item);
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(item);
        });
    }

    private void aplicarChipEstadoMantenimiento(TextView textView, String estadoRaw) {
        String estado = estadoRaw != null ? estadoRaw.toUpperCase(Locale.ROOT) : "";
        int bg = Color.parseColor("#FFF0D9");
        int fg = Color.parseColor("#E85D04");
        String label = estadoRaw;

        if ("PROGRAMADO".equals(estado)) {
            bg = Color.parseColor("#FFF0D9");
            fg = Color.parseColor("#C38A15");
            label = "Programado";
        } else if ("PENDIENTE".equals(estado)) {
            bg = Color.parseColor("#FFF0D9");
            fg = Color.parseColor("#E85D04");
            label = "Pendiente";
        } else if ("EN_CURSO".equals(estado)) {
            bg = Color.parseColor("#EAF3EC");
            fg = Color.parseColor("#197348");
            label = "En curso";
        } else if ("FINALIZADO".equals(estado) || "OPERATIVO".equals(estado)) {
            bg = Color.parseColor("#EAF3EC");
            fg = Color.parseColor("#197348");
            label = "Operativo";
        } else if ("CANCELADO".equals(estado)) {
            bg = Color.parseColor("#F9E2DF");
            fg = Color.parseColor("#CB746B");
            label = "Cancelado";
        }

        textView.setText(label);
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(bg);
        drawable.setCornerRadius(100f);
        textView.setBackground(drawable);
        textView.setTextColor(fg);
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView txtCodigo, txtEstado, txtDescripcion, txtFechas;
        MaterialButton btnIniciar, btnFinalizar;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtCodigo = itemView.findViewById(R.id.mant_codigo);
            txtEstado = itemView.findViewById(R.id.mant_estado_chip);
            txtDescripcion = itemView.findViewById(R.id.mant_descripcion);
            txtFechas = itemView.findViewById(R.id.mant_fechas);
            btnIniciar = itemView.findViewById(R.id.btn_iniciar_mant);
            btnFinalizar = itemView.findViewById(R.id.btn_finalizar_mant);
        }
    }
}
