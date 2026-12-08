package com.example.pocketly;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Adapter danh sách thẻ ví trượt ngang trên Trang chủ (P1). */
public class HomeWalletAdapter extends RecyclerView.Adapter<HomeWalletAdapter.ViewHolder> {

    public interface Listener {
        void onWalletClick(HomeRepository.WalletSummary wallet);
    }

    private final List<HomeRepository.WalletSummary> items = new ArrayList<>();
    private final Listener listener;
    private boolean hideBalance = false;

    public HomeWalletAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<HomeRepository.WalletSummary> wallets) {
        items.clear();
        if (wallets != null) {
            items.addAll(wallets);
        }
        notifyDataSetChanged();
    }

    public void setHideBalance(boolean hide) {
        if (this.hideBalance != hide) {
            this.hideBalance = hide;
            notifyDataSetChanged();
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_home_wallet, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HomeRepository.WalletSummary item = items.get(position);
        Context ctx = holder.itemView.getContext();

        holder.ivWalletIcon.setImageResource(walletIconOf(item.type));
        holder.tvWalletType.setText(HomeRepository.walletTypeLabel(item.type));
        holder.tvWalletName.setText(item.name);

        if (hideBalance) {
            holder.tvWalletBalance.setText(R.string.home_balance_hidden);
            holder.tvWalletBalance.setTextColor(ContextCompat.getColor(ctx, R.color.grey_700));
        } else {
            holder.tvWalletBalance.setText(Money.format(item.balance));
            int colorRes = item.balance < 0 ? R.color.error_300 : R.color.primary_300;
            holder.tvWalletBalance.setTextColor(ContextCompat.getColor(ctx, colorRes));
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onWalletClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static int walletIconOf(String type) {
        if (HomeRepository.WALLET_BANK.equals(type)) return R.drawable.ic_bank;
        if (HomeRepository.WALLET_EWALLET.equals(type)) return R.drawable.ic_ewallet;
        return R.drawable.ic_wallet;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivWalletIcon;
        final TextView tvWalletType;
        final TextView tvWalletName;
        final TextView tvWalletBalance;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivWalletIcon = itemView.findViewById(R.id.ivWalletIcon);
            tvWalletType = itemView.findViewById(R.id.tvWalletType);
            tvWalletName = itemView.findViewById(R.id.tvWalletName);
            tvWalletBalance = itemView.findViewById(R.id.tvWalletBalance);
        }
    }
}
