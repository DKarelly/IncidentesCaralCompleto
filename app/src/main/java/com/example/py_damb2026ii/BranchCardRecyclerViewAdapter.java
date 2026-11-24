package com.example.py_damb2026ii;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.py_damb2026ii.network.SucursalEntry;

import java.util.List;

/**
 * BranchCardRecyclerViewAdapter
 * Adaptador de RecyclerView para renderizar las tarjetas de sucursales en la vista de gestión.
 */
public class BranchCardRecyclerViewAdapter extends RecyclerView.Adapter<BranchCardViewHolder> {
    private final List<SucursalEntry> branchList;

    public BranchCardRecyclerViewAdapter(List<SucursalEntry> branchList) {
        this.branchList = branchList;
    }

    @NonNull
    @Override
    public BranchCardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Inflar el diseño de la tarjeta usat_branch_card
        View layoutView = LayoutInflater.from(parent.getContext()).inflate(R.layout.usat_branch_card, parent, false);
        return new BranchCardViewHolder(layoutView);
    }

    @Override
    public void onBindViewHolder(@NonNull BranchCardViewHolder holder, int position) {
        if (branchList != null && position < branchList.size()) {
            SucursalEntry branch = branchList.get(position);
            // Asignar los valores de la sucursal a los campos de texto
            holder.branchName.setText(branch.nombre);
            holder.branchAddress.setText(branch.direccion);
            holder.branchLatLon.setText("Lat: " + branch.latitud + ", Lon: " + branch.longitud);
            holder.branchId.setText("ID: " + branch.id);
        }
    }

    @Override
    public int getItemCount() {
        return branchList != null ? branchList.size() : 0;
    }
}
