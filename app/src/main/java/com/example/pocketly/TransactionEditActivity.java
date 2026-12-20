package com.example.pocketly;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Thêm và sửa giao dịch dùng chung một màn hình (T1) + ảnh hoá đơn (T2), Thiện phụ trách.
 * Nhận transaction_id qua Intent: -1 là thêm mới, khác -1 là sửa.
 * Khi thêm mới có thể nhận thêm "type" = "income" / "expense" để chọn sẵn loại.
 */
public class TransactionEditActivity extends AppCompatActivity {

    public static final String EXTRA_TRANSACTION_ID = "transaction_id";
    public static final String EXTRA_TYPE = "type";
    public static final String EXTRA_PREFILL_AMOUNT = "prefill_amount";
    public static final String EXTRA_PREFILL_NOTE = "prefill_note";

    // Khoá lưu trạng thái khi xoay màn hình
    private static final String STATE_TYPE = "state_type";
    private static final String STATE_CATEGORY = "state_category";
    private static final String STATE_WALLET = "state_wallet";
    private static final String STATE_DATE = "state_date";
    private static final String STATE_IMAGE = "state_image";
    private static final String STATE_PENDING_CAMERA = "state_pending_camera";
    private static final String STATE_CREATED_IMAGES = "state_created_images";

    // Ảnh lưu lại có cạnh dài tối đa 1600px để nhẹ máy mà vẫn đọc rõ hoá đơn
    private static final int MAX_IMAGE_SIZE = 1600;

    private TransactionRepository repository;
    private CategoryRepository categoryRepository;
    private WalletRepository walletRepository;
    private int userId;
    private int transactionId = -1;
    private String originalImagePath;   // ảnh cũ của giao dịch khi mở để sửa

    // Lựa chọn hiện tại trên màn hình
    private String selectedType = Transaction.TYPE_EXPENSE;
    private int selectedCategoryId = -1;
    private int selectedWalletId = -1;
    private String selectedDate;        // yyyy-MM-dd
    private String imagePath;           // ảnh đang hiển thị (null = không có ảnh)
    private String pendingCameraPath;   // file đang chờ app Camera ghi ảnh vào
    private ArrayList<String> createdImages = new ArrayList<>(); // ảnh mới tạo trong lần mở màn này
    private boolean saved = false;

    private TextInputLayout tilAmount;
    private TextInputEditText edtAmount;
    private TextInputEditText edtDate;
    private TextInputEditText edtNote;
    private ChipGroup chipGroupCategory;
    private ChipGroup chipGroupWallet;
    private TextView tvCategoryError;
    private TextView tvWalletError;
    private View layoutReceipt;
    private ImageView ivReceipt;

    // Mở app Camera, ảnh được ghi thẳng vào file mình tạo sẵn
    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (pendingCameraPath == null) return;
                File photo = new File(pendingCameraPath);
                if (Boolean.TRUE.equals(success) && photo.length() > 0) {
                    // Thu nhỏ và xoay đúng chiều ảnh vừa chụp
                    if (shrinkImageFile(photo)) {
                        setImage(pendingCameraPath);
                    } else {
                        Toast.makeText(this, R.string.tx_photo_error, Toast.LENGTH_SHORT).show();
                    }
                } else {
                    // Người dùng huỷ chụp: xoá file rỗng
                    photo.delete();
                    createdImages.remove(pendingCameraPath);
                }
                pendingCameraPath = null;
            });

    // Mở thư viện ảnh để chọn một ảnh có sẵn
    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                String path = copyImageFromUri(uri);
                if (path != null) {
                    setImage(path);
                } else {
                    Toast.makeText(this, R.string.tx_photo_error, Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transaction_edit);

        repository = new TransactionRepository(this);
        categoryRepository = new CategoryRepository(this);
        walletRepository = new WalletRepository(this);
        userId = CategoryRepository.resolveUserId(this);
        transactionId = getIntent().getIntExtra(EXTRA_TRANSACTION_ID, -1);

        bindViews();

        // Mặc định ngày hôm nay
        selectedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().getTime());

        if (transactionId != -1) {
            // Chế độ sửa: đọc giao dịch cũ lên form
            Transaction old = repository.getById(transactionId, userId);
            if (old == null) {
                Toast.makeText(this, R.string.tx_not_found, Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            ((TextView) findViewById(R.id.tvTitle)).setText(R.string.tx_edit_title);
            selectedType = old.type;
            selectedCategoryId = old.categoryId;
            selectedWalletId = old.walletId;
            selectedDate = old.date;
            originalImagePath = old.imagePath;
            imagePath = old.imagePath;
            edtAmount.setText(String.valueOf(old.amount));
            edtNote.setText(old.note);
        } else {
            if (Transaction.TYPE_INCOME.equals(getIntent().getStringExtra(EXTRA_TYPE))) {
                // Chế độ thêm: Trang chủ có thể gửi sẵn loại thu/chi
                selectedType = Transaction.TYPE_INCOME;
            }
            long prefillAmount = getIntent().getLongExtra(EXTRA_PREFILL_AMOUNT, 0L);
            if (prefillAmount > 0L) {
                edtAmount.setText(String.valueOf(prefillAmount));
            }
            String prefillNote = getIntent().getStringExtra(EXTRA_PREFILL_NOTE);
            if (prefillNote != null && !prefillNote.trim().isEmpty()) {
                edtNote.setText(prefillNote.trim());
            }
        }

        // Xoay màn hình: lấy lại các lựa chọn đang dở
        if (savedInstanceState != null) {
            selectedType = savedInstanceState.getString(STATE_TYPE, selectedType);
            selectedCategoryId = savedInstanceState.getInt(STATE_CATEGORY, selectedCategoryId);
            selectedWalletId = savedInstanceState.getInt(STATE_WALLET, selectedWalletId);
            selectedDate = savedInstanceState.getString(STATE_DATE, selectedDate);
            imagePath = savedInstanceState.getString(STATE_IMAGE);
            pendingCameraPath = savedInstanceState.getString(STATE_PENDING_CAMERA);
            ArrayList<String> list = savedInstanceState.getStringArrayList(STATE_CREATED_IMAGES);
            if (list != null) createdImages = list;
        }

        setupTypeChips();
        setupActions();
        showDate();
        showImage();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Tải lại ở onResume để danh mục / ví vừa thêm bên màn Quản lý hiện ngay
        loadCategories();
        loadWallets();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TYPE, selectedType);
        outState.putInt(STATE_CATEGORY, selectedCategoryId);
        outState.putInt(STATE_WALLET, selectedWalletId);
        outState.putString(STATE_DATE, selectedDate);
        outState.putString(STATE_IMAGE, imagePath);
        outState.putString(STATE_PENDING_CAMERA, pendingCameraPath);
        outState.putStringArrayList(STATE_CREATED_IMAGES, createdImages);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Thoát mà không lưu: xoá các ảnh mới chụp/chọn để không rác bộ nhớ
        if (isFinishing() && !saved) {
            for (String path : createdImages) {
                TransactionRepository.deleteImageFile(path);
            }
        }
    }

    /** Lấy các view trong layout. */
    private void bindViews() {
        tilAmount = findViewById(R.id.tilAmount);
        edtAmount = findViewById(R.id.edtAmount);
        edtDate = findViewById(R.id.edtDate);
        edtNote = findViewById(R.id.edtNote);
        chipGroupCategory = findViewById(R.id.chipGroupCategory);
        chipGroupWallet = findViewById(R.id.chipGroupWallet);
        tvCategoryError = findViewById(R.id.tvCategoryError);
        tvWalletError = findViewById(R.id.tvWalletError);
        layoutReceipt = findViewById(R.id.layoutReceipt);
        ivReceipt = findViewById(R.id.ivReceipt);
    }

    /** Chip Khoản chi / Khoản thu: đổi loại thì danh mục đổi theo. */
    private void setupTypeChips() {
        ChipGroup chipGroupType = findViewById(R.id.chipGroupType);
        Chip chipIncome = findViewById(R.id.chipIncome);
        Chip chipExpense = findViewById(R.id.chipExpense);
        if (Transaction.TYPE_INCOME.equals(selectedType)) {
            chipIncome.setChecked(true);
        } else {
            chipExpense.setChecked(true);
        }

        chipGroupType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            String newType = checkedIds.contains(R.id.chipIncome)
                    ? Transaction.TYPE_INCOME : Transaction.TYPE_EXPENSE;
            if (!newType.equals(selectedType)) {
                selectedType = newType;
                selectedCategoryId = -1; // danh mục thu và chi khác nhau nên chọn lại
                loadCategories();
            }
        });
    }

    /** Gắn sự kiện cho các nút trên màn hình. */
    private void setupActions() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        // Gõ lại số tiền thì ẩn lỗi cũ
        edtAmount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilAmount.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Bấm ô ngày hoặc biểu tượng lịch đều mở DatePicker
        edtDate.setOnClickListener(v -> pickDate());
        TextInputLayout tilDate = findViewById(R.id.tilDate);
        tilDate.setEndIconOnClickListener(v -> pickDate());

        // Mở màn Quản lý danh mục của Hải (H2)
        Button btnManageCategories = findViewById(R.id.btnManageCategories);
        btnManageCategories.setOnClickListener(v ->
                startActivity(new Intent(this, CategoryActivity.class)));

        // Ảnh hoá đơn
        Button btnCamera = findViewById(R.id.btnCamera);
        Button btnGallery = findViewById(R.id.btnGallery);
        ImageButton btnRemoveImage = findViewById(R.id.btnRemoveImage);
        btnCamera.setOnClickListener(v -> openCamera());
        btnGallery.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnRemoveImage.setOnClickListener(v -> setImage(null));
        ivReceipt.setOnClickListener(v -> showFullImage(this, imagePath));

        Button btnSave = findViewById(R.id.btnSave);
        btnSave.setOnClickListener(v -> save());
    }

    /** Hiện danh mục theo loại thu/chi dưới dạng chip có biểu tượng và màu. */
    private void loadCategories() {
        List<Category> categories = categoryRepository.getByType(userId, selectedType);
        chipGroupCategory.setOnCheckedStateChangeListener(null);
        chipGroupCategory.removeAllViews();

        // Danh mục đang chọn không còn (bị xoá / khác loại) thì chọn danh mục đầu tiên
        if (!containsCategory(categories, selectedCategoryId)) {
            selectedCategoryId = categories.isEmpty() ? -1 : categories.get(0).id;
        }

        for (Category category : categories) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setTag(category.id);
            chip.setText(category.name);
            chip.setCheckable(true);
            chip.setChipIconResource(CategoryRepository.getIconResId(category.icon));
            chip.setChipIconTint(ColorStateList.valueOf(CategoryRepository.parseColor(category.color)));
            chip.setChipIconVisible(true);
            chipGroupCategory.addView(chip);
            if (category.id == selectedCategoryId) {
                chip.setChecked(true);
            }
        }

        // Ghi nhớ danh mục người dùng bấm chọn
        chipGroupCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedCategoryId = checkedIds.isEmpty() ? -1
                    : (int) group.findViewById(checkedIds.get(0)).getTag();
            tvCategoryError.setVisibility(View.GONE);
        });
    }

    /** Hiện danh sách ví dưới dạng chip, kèm số dư hiện tại để người dùng dễ chọn. */
    private void loadWallets() {
        List<Wallet> wallets = walletRepository.getAll(userId);
        chipGroupWallet.setOnCheckedStateChangeListener(null);
        chipGroupWallet.removeAllViews();

        // Ví đang chọn không còn thì chọn ví đầu tiên
        boolean found = false;
        for (Wallet w : wallets) {
            if (w.id == selectedWalletId) found = true;
        }
        if (!found) {
            selectedWalletId = wallets.isEmpty() ? -1 : wallets.get(0).id;
        }

        for (Wallet wallet : wallets) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setTag(wallet.id);
            chip.setText(wallet.name + " · " + Money.format(wallet.balance));
            chip.setCheckable(true);
            chip.setChipIconResource(WalletRepository.getTypeIconResId(wallet.type));
            chip.setChipIconTint(ColorStateList.valueOf(
                    getColor(WalletRepository.getTypeColorResId(wallet.type))));
            chip.setChipIconVisible(true);
            chipGroupWallet.addView(chip);
            if (wallet.id == selectedWalletId) {
                chip.setChecked(true);
            }
        }

        chipGroupWallet.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedWalletId = checkedIds.isEmpty() ? -1
                    : (int) group.findViewById(checkedIds.get(0)).getTag();
            tvWalletError.setVisibility(View.GONE);
        });
    }

    /** Kiểm tra id danh mục có nằm trong danh sách không. */
    private boolean containsCategory(List<Category> list, int id) {
        for (Category c : list) {
            if (c.id == id) return true;
        }
        return false;
    }

    /** Mở hộp chọn ngày (DatePicker), mặc định đang ở ngày đã chọn. */
    private void pickDate() {
        Calendar cal = Calendar.getInstance();
        try {
            cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDate));
        } catch (Exception e) {
            // Ngày lỗi thì dùng hôm nay
        }
        new DatePickerDialog(this, (view, year, month, day) -> {
            // month của DatePicker tính từ 0 nên phải +1
            selectedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
            showDate();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    /** Hiện ngày dạng dd/MM/yyyy cho dễ đọc (trong database vẫn lưu yyyy-MM-dd). */
    private void showDate() {
        edtDate.setText(toDisplayDate(selectedDate));
    }

    /** Đổi "2026-12-06" thành "06/12/2026". */
    public static String toDisplayDate(String isoDate) {
        if (isoDate == null || isoDate.length() < 10) return "";
        return isoDate.substring(8, 10) + "/" + isoDate.substring(5, 7) + "/" + isoDate.substring(0, 4);
    }

    /** Kiểm tra dữ liệu nhập rồi lưu (thêm mới hoặc cập nhật). */
    private void save() {
        // 1. Số tiền: không trống, không chữ, không âm, phải lớn hơn 0
        String rawAmount = edtAmount.getText() != null ? edtAmount.getText().toString().trim() : "";
        if (rawAmount.isEmpty()) {
            tilAmount.setError(getString(R.string.tx_error_amount_empty));
            edtAmount.requestFocus();
            return;
        }
        long amount = TransactionRepository.parseAmount(rawAmount);
        if (amount < 0) {
            tilAmount.setError(getString(R.string.tx_error_amount_invalid));
            edtAmount.requestFocus();
            return;
        }
        if (amount == 0) {
            tilAmount.setError(getString(R.string.tx_error_amount_zero));
            edtAmount.requestFocus();
            return;
        }

        // 2. Bắt buộc chọn danh mục và ví
        if (selectedCategoryId == -1) {
            tvCategoryError.setVisibility(View.VISIBLE);
            return;
        }
        if (selectedWalletId == -1) {
            tvWalletError.setVisibility(View.VISIBLE);
            return;
        }

        // 3. Gom dữ liệu vào đối tượng Transaction
        Transaction t = new Transaction();
        t.id = transactionId;
        t.userId = userId;
        t.amount = amount;
        t.type = selectedType;
        t.categoryId = selectedCategoryId;
        t.walletId = selectedWalletId;
        t.date = selectedDate;
        String note = edtNote.getText() != null ? edtNote.getText().toString().trim() : "";
        t.note = note.isEmpty() ? null : note;
        t.imagePath = imagePath;

        // 4. Ghi vào database
        if (transactionId == -1) {
            repository.insert(t);
        } else {
            repository.update(t);
        }
        saved = true;

        // 5. Dọn ảnh không dùng nữa: ảnh mới chụp nhưng đã bỏ, và ảnh cũ đã bị thay
        for (String path : createdImages) {
            if (!path.equals(imagePath)) TransactionRepository.deleteImageFile(path);
        }
        if (originalImagePath != null && !originalImagePath.equals(imagePath)) {
            TransactionRepository.deleteImageFile(originalImagePath);
        }

        // 6. Khoản chi thì nhờ hàm của Hải kiểm tra ngân sách (H5)
        TransactionRepository.checkBudget(this, t);

        Toast.makeText(this, R.string.tx_saved, Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    // ===================== ẢNH HOÁ ĐƠN (T2) =====================

    /** Tạo file trống trong files/receipts rồi mở app Camera ghi ảnh vào file đó. */
    private void openCamera() {
        try {
            File photo = newReceiptFile();
            pendingCameraPath = photo.getAbsolutePath();
            createdImages.add(pendingCameraPath);
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
            takePictureLauncher.launch(uri);
        } catch (Exception e) {
            // Máy không có app Camera hoặc không tạo được file
            pendingCameraPath = null;
            Toast.makeText(this, R.string.tx_camera_error, Toast.LENGTH_SHORT).show();
        }
    }

    /** Tạo file mới dạng receipt_<thời gian>.jpg trong bộ nhớ riêng của app. */
    private File newReceiptFile() {
        File dir = new File(getFilesDir(), "receipts");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "receipt_" + System.currentTimeMillis() + ".jpg");
    }

    /** Chép ảnh chọn từ thư viện vào bộ nhớ app (đường dẫn content:// có thể mất quyền sau này). */
    private String copyImageFromUri(Uri uri) {
        File file = newReceiptFile();
        try (InputStream in = getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(file)) {
            if (in == null) return null;
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        } catch (Exception e) {
            file.delete();
            return null;
        }
        createdImages.add(file.getAbsolutePath());
        if (!shrinkImageFile(file)) {
            return null; // không phải ảnh hợp lệ
        }
        return file.getAbsolutePath();
    }

    /** Đọc ảnh đã thu nhỏ, xoay đúng chiều, rồi ghi đè lại file dạng JPEG cho nhẹ. */
    private boolean shrinkImageFile(File file) {
        Bitmap bitmap = loadBitmap(file.getAbsolutePath(), MAX_IMAGE_SIZE);
        if (bitmap == null) return false;
        try (OutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Đổi ảnh đang chọn (null = bỏ ảnh) và cập nhật khung xem trước. */
    private void setImage(String path) {
        imagePath = path;
        showImage();
    }

    /** Hiện / ẩn khung xem trước ảnh hoá đơn. */
    private void showImage() {
        Bitmap bitmap = imagePath != null ? loadBitmap(imagePath, 800) : null;
        if (bitmap == null) {
            layoutReceipt.setVisibility(View.GONE);
            ivReceipt.setImageDrawable(null);
        } else {
            layoutReceipt.setVisibility(View.VISIBLE);
            ivReceipt.setImageBitmap(bitmap);
        }
    }

    /**
     * Đọc ảnh từ file, thu nhỏ để cạnh dài không quá maxSize (tránh hết bộ nhớ)
     * và xoay theo thông tin EXIF của camera. Trả về null nếu file không phải ảnh.
     * Màn Chi tiết giao dịch (T3) cũng dùng hàm này.
     */
    public static Bitmap loadBitmap(String path, int maxSize) {
        if (path == null || !new File(path).exists()) return null;

        // Bước 1: chỉ đọc kích thước ảnh
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;

        // Bước 2: tính tỉ lệ thu nhỏ (luỹ thừa của 2) rồi đọc ảnh thật
        int sample = 1;
        while (Math.max(options.outWidth, options.outHeight) / (sample * 2) >= maxSize) {
            sample *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        Bitmap bitmap = BitmapFactory.decodeFile(path, options);
        if (bitmap == null) return null;

        // Bước 3: thu nhỏ thêm cho vừa maxSize
        int longSide = Math.max(bitmap.getWidth(), bitmap.getHeight());
        Matrix matrix = new Matrix();
        if (longSide > maxSize) {
            float scale = (float) maxSize / longSide;
            matrix.postScale(scale, scale);
        }

        // Bước 4: xoay theo chiều lúc chụp
        try {
            int orientation = new ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) matrix.postRotate(90);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) matrix.postRotate(180);
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) matrix.postRotate(270);
        } catch (Exception e) {
            // Không đọc được EXIF thì giữ nguyên chiều
        }

        if (matrix.isIdentity()) return bitmap;
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    /** Mở ảnh hoá đơn toàn màn hình nền đen, bấm vào ảnh để đóng. */
    public static void showFullImage(Context context, String path) {
        Bitmap bitmap = loadBitmap(path, 2048);
        if (bitmap == null) {
            Toast.makeText(context, R.string.tx_photo_error, Toast.LENGTH_SHORT).show();
            return;
        }
        Dialog dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView imageView = new ImageView(context);
        imageView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        imageView.setBackgroundColor(Color.BLACK);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setImageBitmap(bitmap);
        imageView.setContentDescription(context.getString(R.string.tx_section_receipt));
        imageView.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(imageView);
        dialog.show();
    }
}
