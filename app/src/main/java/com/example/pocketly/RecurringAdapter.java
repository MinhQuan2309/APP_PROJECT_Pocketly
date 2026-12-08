package com.example.pocketly;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Adapter danh sách lịch định kỳ (T6, Thiện phụ trách). */
public class RecurringAdapter extends RecyclerView.Adapter<RecurringAdapter.ViewHolder> {

    /** Bấm vào một lịch để sửa hoặc xoá. */
    public interface Listener {
        void onClick(RecurringRepository.Recurring item);
    }

    private final List<RecurringRepository.Recurring> items = new ArrayList<>();
    private final Listener listener;

    public RecurringAdapter(Listener listener) {
        this.listener = listener;
    }

    /** Nạp danh sách mới và vẽ lại. */
    public void submitList(List<RecurringRepository.Recurring> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_recurring, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        RecurringRepository.Recurring r = items.get(position);

        // Biểu tượng danh mục
        int color = CategoryRepository.parseColor(r.categoryColor);
        h.ivCategoryIcon.setImageResource(CategoryRepository.getIconResId(r.categoryIcon));
        h.ivCategoryIcon.setImageTintList(ColorStateList.valueOf(color));
        h.ivCategoryIcon.setBackgroundTintList(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 38)));

        // Tên: ghi chú nếu có, không thì tên danh mục
        boolean hasNote = r.note != null && !r.note.trim().isEmpty();
        h.tvName.setText(hasNote ? r.note : r.categoryName);

        // "Ngày 5 hằng tháng · Tiền mặt" và "Kỳ tới: 05/01/2027"
        h.tvSchedule.setText(h.itemView.getContext().getString(
                R.string.recurring_schedule_format, r.dayOfMonth, r.walletName));
        h.tvNextDue.setText(h.itemView.getContext().getString(R.string.recurring_next_format,
                TransactionEditActivity.toDisplayDate(RecurringRepository.nextDueDate(r))));

        // Số tiền: thu xanh, chi đỏ
        h.tvAmount.setText(Money.formatSigned(r.isIncome() ? r.amount : -r.amount));
        h.tvAmount.setTextColor(h.itemView.getContext().getColor(
                r.isIncome() ? R.color.success_300 : R.color.error_300));

        h.itemView.setOnClickListener(v -> listener.onClick(r));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /** Giữ các view của một dòng. */
    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivCategoryIcon;
        final TextView tvName;
        final TextView tvSchedule;
        final TextView tvNextDue;
        final TextView tvAmount;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCategoryIcon = itemView.findViewById(R.id.ivCategoryIcon);
            tvName = itemView.findViewById(R.id.tvName);
            tvSchedule = itemView.findViewById(R.id.tvSchedule);
            tvNextDue = itemView.findViewById(R.id.tvNextDue);
            tvAmount = itemView.findViewById(R.id.tvAmount);
        }
    }
}
