package com.example.pocketly;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class WalletTransferAdapter extends RecyclerView.Adapter<WalletTransferAdapter.ViewHolder> {

    public interface Listener {
        void onDelete(WalletTransfer transfer);
    }

    private final List<WalletTransfer> items = new ArrayList<>();
    private final Listener listener;

    public WalletTransferAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<WalletTransfer> transfers) {
        items.clear();
        if (transfers != null) {
            items.addAll(transfers);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_wallet_transfer, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        WalletTransfer item = items.get(position);
        holder.tvRoute.setText(item.fromWalletName + " → " + item.toWalletName);

        String dateText = TransactionEditActivity.toDisplayDate(item.date);
        if (item.note != null && !item.note.trim().isEmpty()) {
            holder.tvMeta.setText(dateText + " · " + item.note.trim());
        } else {
            holder.tvMeta.setText(dateText);
        }

        holder.tvAmount.setText(Money.format(item.amount));
        holder.btnDelete.setOnClickListener(v -> listener.onDelete(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvRoute;
        final TextView tvMeta;
        final TextView tvAmount;
        final ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRoute = itemView.findViewById(R.id.tvRoute);
            tvMeta = itemView.findViewById(R.id.tvMeta);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}
