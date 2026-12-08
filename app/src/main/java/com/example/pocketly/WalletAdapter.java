package com.example.pocketly;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class WalletAdapter extends RecyclerView.Adapter<WalletAdapter.ViewHolder> {

    public interface Listener {
        void onEdit(Wallet wallet);
        void onDelete(Wallet wallet);
    }

    private final List<Wallet> items = new ArrayList<>();
    private final Listener listener;

    public WalletAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<Wallet> wallets) {
        items.clear();
        if (wallets != null) {
            items.addAll(wallets);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_wallet, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Wallet item = items.get(position);
        Context ctx = holder.itemView.getContext();
        int accent = ContextCompat.getColor(ctx, WalletRepository.getTypeColorResId(item.type));

        holder.ivIcon.setImageResource(WalletRepository.getTypeIconResId(item.type));
        holder.ivIcon.setImageTintList(ColorStateList.valueOf(accent));
        holder.ivIcon.setBackgroundTintList(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 38)));

        holder.tvName.setText(item.name);
        holder.tvType.setText(WalletRepository.getTypeLabelResId(item.type));
        holder.tvBalance.setText(Money.format(item.balance));
        holder.tvBalance.setTextColor(ContextCompat.getColor(
                ctx, item.balance < 0 ? R.color.error_300 : R.color.primary_300));

        holder.itemView.setOnClickListener(v -> listener.onEdit(item));
        holder.btnDelete.setOnClickListener(v -> listener.onDelete(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivIcon;
        final TextView tvName;
        final TextView tvType;
        final TextView tvBalance;
        final ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivIcon);
            tvName = itemView.findViewById(R.id.tvName);
            tvType = itemView.findViewById(R.id.tvType);
            tvBalance = itemView.findViewById(R.id.tvBalance);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}
