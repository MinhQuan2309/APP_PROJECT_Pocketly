package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.List;

/** Danh sách danh mục thu chi (H2). */
public class CategoryActivity extends AppCompatActivity {

    public static final String EXTRA_CATEGORY_ID = "category_id";
    public static final String EXTRA_TYPE = "type";

    private CategoryRepository repository;
    private CategoryAdapter adapter;
    private TextView tvEmpty;
    private String currentType = Category.TYPE_EXPENSE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category);

        repository = new CategoryRepository(this);

        ImageButton btnBack = findViewById(R.id.btnBack);
        ChipGroup chipGroupFilter = findViewById(R.id.chipGroupFilter);
        Chip chipIncome = findViewById(R.id.chipIncome);
        RecyclerView rvCategories = findViewById(R.id.rvCategories);
        tvEmpty = findViewById(R.id.tvEmpty);
        Button btnAddCategory = findViewById(R.id.btnAddCategory);

        String initialType = getIntent().getStringExtra(EXTRA_TYPE);
        if (Category.TYPE_INCOME.equals(initialType)) {
            currentType = Category.TYPE_INCOME;
            chipIncome.setChecked(true);
        }

        adapter = new CategoryAdapter(new CategoryAdapter.Listener() {
            @Override
            public void onEdit(Category category) {
                openEdit(category.id, category.type);
            }

            @Override
            public void onDelete(Category category) {
                confirmDelete(category);
            }
        });

        rvCategories.setLayoutManager(new LinearLayoutManager(this));
        rvCategories.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());

        chipGroupFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipIncome)) {
                currentType = Category.TYPE_INCOME;
            } else {
                currentType = Category.TYPE_EXPENSE;
            }
            loadCategories();
        });

        btnAddCategory.setOnClickListener(v -> openEdit(-1, currentType));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadCategories();
    }

    private void loadCategories() {
        int userId = CategoryRepository.resolveUserId(this);
        List<Category> list = repository.getByType(userId, currentType);
        adapter.submitList(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openEdit(int categoryId, String type) {
        Intent intent = new Intent(this, CategoryEditActivity.class);
        intent.putExtra(EXTRA_CATEGORY_ID, categoryId);
        intent.putExtra(EXTRA_TYPE, type);
        startActivity(intent);
    }

    private void confirmDelete(Category category) {
        int userId = CategoryRepository.resolveUserId(this);
        if (repository.isUsed(category.id, userId)) {
            Toast.makeText(this, R.string.category_delete_in_use, Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.category_delete)
                .setMessage(getString(R.string.category_delete_confirm, category.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.pin_delete, (dialog, which) -> {
                    if (repository.delete(category.id, userId)) {
                        Toast.makeText(this, R.string.category_deleted, Toast.LENGTH_SHORT).show();
                        loadCategories();
                    } else {
                        Toast.makeText(this, R.string.category_delete_in_use, Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
