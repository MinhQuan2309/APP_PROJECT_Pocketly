package com.example.pocketly;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Màn Đăng nhập (Q5): kiểm tra email + mật khẩu trong bảng users, đúng thì lưu Session. */
public class LoginActivity extends AppCompatActivity {

    private TextInputLayout layoutEmail;
    private TextInputLayout layoutPassword;
    private TextInputEditText edtEmail;
    private TextInputEditText edtPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        layoutEmail = findViewById(R.id.layoutEmail);
        layoutPassword = findViewById(R.id.layoutPassword);
        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);

        clearErrorOnType(layoutEmail, edtEmail);
        clearErrorOnType(layoutPassword, edtPassword);

        Button btnLogin = findViewById(R.id.btnLogin);
        btnLogin.setOnClickListener(v -> attemptLogin());

        Button btnGoRegister = findViewById(R.id.btnGoRegister);
        btnGoRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void attemptLogin() {
        String email = textOf(edtEmail);
        String password = textOf(edtPassword);

        layoutEmail.setError(null);
        layoutPassword.setError(null);

        boolean valid = true;
        if (email.isEmpty()) {
            layoutEmail.setError(getString(R.string.auth_error_email_empty));
            valid = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            layoutEmail.setError(getString(R.string.auth_error_email_invalid));
            valid = false;
        }
        if (password.isEmpty()) {
            layoutPassword.setError(getString(R.string.auth_error_password_empty));
            valid = false;
        }
        if (!valid) return;

        UserRepository.User user = new UserRepository(this).login(email, password);
        if (user == null) {
            layoutPassword.setError(getString(R.string.auth_error_wrong_login));
            return;
        }

        openHome(this, user);
    }

    /**
     * Lưu Session rồi vào Trang chủ, xoá các màn Đăng nhập/Đăng ký khỏi ngăn xếp
     * để bấm Back ở Trang chủ không quay lại đây. Dùng chung cho màn Đăng ký.
     */
    static void openHome(Context context, UserRepository.User user) {
        Session.saveLogin(context, user.id, user.username, user.email);
        // Vừa nhập mật khẩu xong thì không bắt nhập thêm mã PIN
        PinActivity.markUnlocked();

        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(intent);
    }

    /** Người dùng gõ lại vào ô nào thì ẩn lỗi đỏ của ô đó. Dùng chung cho màn Đăng ký. */
    static void clearErrorOnType(TextInputLayout layout, TextInputEditText editText) {
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                layout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    static String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }
}
