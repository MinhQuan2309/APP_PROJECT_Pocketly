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

/**
 * Adapter danh sách giao dịch của màn Lịch sử (T4, Thiện phụ trách).
 * Có 2 loại dòng: dòng tiêu đề ngày ("Hôm nay", "Hôm qua"...) và dòng giao dịch.
 */
public class TransactionAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_HEADER = 0;
    private static final int VIEW_ITEM = 1;

    /** Bấm vào một giao dịch. */
    public interface Listener {
        void onTransactionClick(Transaction transaction);
    }

    /** Một dòng trong danh sách: hoặc là tiêu đề ngày, hoặc là một giao dịch. */
    private static class Row {
        String dayLabel;          // khác null nếu là dòng tiêu đề
        long dayTotal;            // tổng thu - chi của ngày (chỉ dòng tiêu đề)
        Transaction transaction;  // khác null nếu là dòng giao dịch
    }

    private final List<Row> rows = new ArrayList<>();
    private final Listener listener;

    public TransactionAdapter(Listener listener) {
        this.listener = listener;
    }

    /**
     * Nạp danh sách mới. groupByDay = true thì chèn tiêu đề trước mỗi ngày
     * (chỉ dùng khi sắp xếp theo ngày; sắp theo số tiền thì không chia nhóm).
     */
    public void submitList(List<Transaction> list, boolean groupByDay) {
        rows.clear();
        Row header = null;
        String lastDate = null;
        for (Transaction t : list) {
            // Gặp ngày mới thì thêm một dòng tiêu đề
            if (groupByDay && !t.date.equals(lastDate)) {
                header = new Row();
                header.dayLabel = dayLabel(t.date);
                rows.add(header);
                lastDate = t.date;
            }
            // Cộng dồn tổng của ngày vào dòng tiêu đề
            if (header != null) {
                header.dayTotal += t.signedAmount();
            }
            Row row = new Row();
            row.transaction = t;
            rows.add(row);
        }
        notifyDataSetChanged();
    }

    /** "Hôm nay", "Hôm qua", còn lại hiện dd/MM/yyyy (dùng lại hàm của Trang chủ). */
    private static String dayLabel(String isoDate) {
        return HomeRepository.formatDateLabel(isoDate);
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).dayLabel != null ? VIEW_HEADER : VIEW_ITEM;
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_HEADER) {
            return new HeaderHolder(inflater.inflate(R.layout.item_transaction_header, parent, false));
        }
        return new ItemHolder(inflater.inflate(R.layout.item_transaction, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);

        // Dòng tiêu đề ngày
        if (holder instanceof HeaderHolder) {
            HeaderHolder h = (HeaderHolder) holder;
            h.tvDayLabel.setText(row.dayLabel);
            h.tvDayTotal.setText(Money.formatSigned(row.dayTotal));
            h.tvDayTotal.setTextColor(h.itemView.getContext().getColor(
                    row.dayTotal >= 0 ? R.color.success_300 : R.color.error_300));
            return;
        }

        // Dòng giao dịch
        ItemHolder h = (ItemHolder) holder;
        Transaction t = row.transaction;

        // Biểu tượng danh mục: icon đậm màu, nền cùng màu nhưng nhạt
        int color = CategoryRepository.parseColor(t.categoryColor);
        h.ivCategoryIcon.setImageResource(CategoryRepository.getIconResId(t.categoryIcon));
        h.ivCategoryIcon.setImageTintList(ColorStateList.valueOf(color));
        h.ivCategoryIcon.setBackgroundTintList(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 38)));

        h.tvCategoryName.setText(t.categoryName);

        // Dòng phụ: "ghi chú · tên ví", không có ghi chú thì chỉ hiện tên ví
        String subtitle = t.walletName;
        if (t.note != null && !t.note.trim().isEmpty()) {
            subtitle = t.note.trim() + " · " + t.walletName;
        }
        h.tvSubtitle.setText(subtitle);

        // Số tiền: thu xanh, chi đỏ
        h.tvAmount.setText(Money.formatSigned(t.signedAmount()));
        h.tvAmount.setTextColor(h.itemView.getContext().getColor(
                t.isIncome() ? R.color.success_300 : R.color.error_300));

        // Có ảnh hoá đơn thì hiện chữ nhỏ "Có hoá đơn"
        boolean hasImage = t.imagePath != null && !t.imagePath.isEmpty();
        h.tvHasReceipt.setVisibility(hasImage ? View.VISIBLE : View.GONE);

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onTransactionClick(t);
        });
    }

    /** Giữ các view của dòng tiêu đề ngày. */
    static class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView tvDayLabel;
        final TextView tvDayTotal;

        HeaderHolder(@NonNull View itemView) {
            super(itemView);
            tvDayLabel = itemView.findViewById(R.id.tvDayLabel);
            tvDayTotal = itemView.findViewById(R.id.tvDayTotal);
        }
    }

    /** Giữ các view của dòng giao dịch. */
    static class ItemHolder extends RecyclerView.ViewHolder {
        final ImageView ivCategoryIcon;
        final TextView tvCategoryName;
        final TextView tvSubtitle;
        final TextView tvAmount;
        final TextView tvHasReceipt;

        ItemHolder(@NonNull View itemView) {
            super(itemView);
            ivCategoryIcon = itemView.findViewById(R.id.ivCategoryIcon);
            tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
            tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvHasReceipt = itemView.findViewById(R.id.tvHasReceipt);
        }
    }
}
