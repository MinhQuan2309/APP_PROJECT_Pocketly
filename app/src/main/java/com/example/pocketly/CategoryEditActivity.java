package com.example.pocketly;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/** Thêm hoặc sửa danh mục thu chi (H2). Nhận category_id qua Intent (-1 là thêm mới). */
public class CategoryEditActivity extends AppCompatActivity {

    private CategoryRepository repository;
    private int userId;
    private int categoryId = -1;

    private String selectedType = Category.TYPE_EXPENSE;
    private String selectedColor = CategoryRepository.COLOR_HEXES[0];
    private String selectedIcon = CategoryRepository.ICON_NAMES[0];

    private ImageView ivPreview;
    private TextInputLayout tilName;
    private TextInputEditText edtName;
    private final List<ImageView> colorViews = new ArrayList<>();
    private final List<ImageView> iconViews = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category_edit);

        repository = new CategoryRepository(this);
        userId = CategoryRepository.resolveUserId(this);
        categoryId = getIntent().getIntExtra(CategoryActivity.EXTRA_CATEGORY_ID, -1);

        String extraType = getIntent().getStringExtra(CategoryActivity.EXTRA_TYPE);
        if (Category.TYPE_INCOME.equals(extraType)) {
            selectedType = Category.TYPE_INCOME;
        }

        ImageButton btnBack = findViewById(R.id.btnBack);
        TextView tvTitle = findViewById(R.id.tvTitle);
        ivPreview = findViewById(R.id.ivPreview);
        ChipGroup chipGroupType = findViewById(R.id.chipGroupType);
        Chip chipTypeExpense = findViewById(R.id.chipTypeExpense);
        Chip chipTypeIncome = findViewById(R.id.chipTypeIncome);
        tilName = findViewById(R.id.tilName);
        edtName = findViewById(R.id.edtName);
        GridLayout gridColors = findViewById(R.id.gridColors);
        GridLayout gridIcons = findViewById(R.id.gridIcons);
        Button btnSave = findViewById(R.id.btnSave);
        Button btnDeleteCategory = findViewById(R.id.btnDeleteCategory);

        if (categoryId != -1) {
            Category existing = repository.getById(categoryId, userId);
            if (existing == null) {
                finish();
                return;
            }
            tvTitle.setText(R.string.category_edit);
            edtName.setText(existing.name);
            selectedType = existing.type;
            if (existing.color != null && !existing.color.isEmpty()) {
                selectedColor = existing.color;
            }
            if (existing.icon != null && !existing.icon.isEmpty()) {
                selectedIcon = existing.icon;
            }
            btnDeleteCategory.setVisibility(View.VISIBLE);

            if (repository.isUsed(categoryId, userId)) {
                chipTypeExpense.setEnabled(Category.TYPE_EXPENSE.equals(selectedType));
                chipTypeIncome.setEnabled(Category.TYPE_INCOME.equals(selectedType));
            }
        }

        if (Category.TYPE_INCOME.equals(selectedType)) {
            chipTypeIncome.setChecked(true);
        } else {
            chipTypeExpense.setChecked(true);
        }

        chipGroupType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedType = checkedIds.contains(R.id.chipTypeIncome)
                    ? Category.TYPE_INCOME : Category.TYPE_EXPENSE;
            tilName.setError(null);
        });

        edtName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilName.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        setupColorGrid(gridColors);
        setupIconGrid(gridIcons);
        refreshSelectionUi();

        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> save());
        btnDeleteCategory.setOnClickListener(v -> confirmDelete());
    }

    private void setupColorGrid(GridLayout grid) {
        int size = dp(40);
        int checkPad = dp(10);
        int cellPad = dp(6);

        for (String hex : CategoryRepository.COLOR_HEXES) {
            FrameLayout cell = createGridCell(cellPad);

            ImageView swatch = new ImageView(this);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
            swatch.setLayoutParams(lp);
            swatch.setPadding(checkPad, checkPad, checkPad, checkPad);
            swatch.setImageTintList(ColorStateList.valueOf(Color.WHITE));

            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(CategoryRepository.parseColor(hex));
            swatch.setBackground(circle);

            cell.setOnClickListener(v -> {
                selectedColor = hex;
                refreshSelectionUi();
            });
            swatch.setOnClickListener(v -> {
                selectedColor = hex;
                refreshSelectionUi();
            });

            cell.addView(swatch);
            grid.addView(cell);
            colorViews.add(swatch);
        }
    }

    private void setupIconGrid(GridLayout grid) {
        int size = dp(48);
        int iconPad = dp(12);
        int cellPad = dp(6);

        for (String iconName : CategoryRepository.ICON_NAMES) {
            FrameLayout cell = createGridCell(cellPad);

            ImageView iconView = new ImageView(this);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
            iconView.setLayoutParams(lp);
            iconView.setPadding(iconPad, iconPad, iconPad, iconPad);
            iconView.setImageResource(CategoryRepository.getIconResId(iconName));

            cell.setOnClickListener(v -> {
                selectedIcon = iconName;
                refreshSelectionUi();
            });
            iconView.setOnClickListener(v -> {
                selectedIcon = iconName;
                refreshSelectionUi();
            });

            cell.addView(iconView);
            grid.addView(cell);
            iconViews.add(iconView);
        }
    }

    private FrameLayout createGridCell(int verticalPad) {
        FrameLayout cell = new FrameLayout(this);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
                GridLayout.spec(GridLayout.UNDEFINED, 1f));
        params.width = 0;
        params.height = GridLayout.LayoutParams.WRAP_CONTENT;
        cell.setLayoutParams(params);
        cell.setPadding(0, verticalPad, 0, verticalPad);
        return cell;
    }

    private void refreshSelectionUi() {
        int color = CategoryRepository.parseColor(selectedColor);
        int softBg = ColorUtils.setAlphaComponent(color, 38);
        int grey0 = ContextCompat.getColor(this, R.color.grey_0);
        int grey100 = ContextCompat.getColor(this, R.color.grey_100);
        int grey700 = ContextCompat.getColor(this, R.color.grey_700);

        ivPreview.setImageResource(CategoryRepository.getIconResId(selectedIcon));
        ivPreview.setImageTintList(ColorStateList.valueOf(color));
        ivPreview.setBackgroundTintList(ColorStateList.valueOf(softBg));

        for (int i = 0; i < colorViews.size(); i++) {
            boolean active = CategoryRepository.COLOR_HEXES[i].equalsIgnoreCase(selectedColor);
            colorViews.get(i).setImageResource(active ? R.drawable.ic_check : 0);
        }

        for (int i = 0; i < iconViews.size(); i++) {
            boolean active = CategoryRepository.ICON_NAMES[i].equals(selectedIcon);
            ImageView view = iconViews.get(i);

            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(active ? softBg : grey0);
            bg.setStroke(dp(active ? 2 : 1), active ? color : grey100);
            view.setBackground(bg);
            view.setImageTintList(ColorStateList.valueOf(active ? color : grey700));
        }
    }

    private void save() {
        String name = edtName.getText() != null ? edtName.getText().toString().trim() : "";
        if (name.isEmpty()) {
            tilName.setError(getString(R.string.category_error_empty_name));
            edtName.requestFocus();
            return;
        }
        if (repository.existsByName(userId, selectedType, name, categoryId)) {
            tilName.setError(getString(R.string.category_error_duplicate));
            edtName.requestFocus();
            return;
        }

        Category category = new Category(categoryId, userId, name, selectedType, selectedIcon, selectedColor);
        if (categoryId == -1) {
            repository.insert(category);
        } else {
            repository.update(category);
        }
        Toast.makeText(this, R.string.category_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDelete() {
        if (repository.isUsed(categoryId, userId)) {
            Toast.makeText(this, R.string.category_delete_in_use, Toast.LENGTH_SHORT).show();
            return;
        }

        String name = edtName.getText() != null ? edtName.getText().toString().trim() : "";
        new AlertDialog.Builder(this)
                .setTitle(R.string.category_delete)
                .setMessage(getString(R.string.category_delete_confirm, name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.pin_delete, (dialog, which) -> {
                    if (repository.delete(categoryId, userId)) {
                        Toast.makeText(this, R.string.category_deleted, Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, R.string.category_delete_in_use, Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
