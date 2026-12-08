package com.example.pocketly;

import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.ImageButton;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Màn Đăng ký (Q5): tạo tài khoản trong bảng users, xong thì đăng nhập luôn. */
public class RegisterActivity extends AppCompatActivity {

    private static final int MIN_PASSWORD_LENGTH = 6;

    private TextInputLayout layoutUsername;
    private TextInputLayout layoutEmail;
    private TextInputLayout layoutPassword;
    private TextInputLayout layoutConfirm;
    private TextInputEditText edtUsername;
    private TextInputEditText edtEmail;
    private TextInputEditText edtPassword;
    private TextInputEditText edtConfirm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        layoutUsername = findViewById(R.id.layoutUsername);
        layoutEmail = findViewById(R.id.layoutEmail);
        layoutPassword = findViewById(R.id.layoutPassword);
        layoutConfirm = findViewById(R.id.layoutConfirm);
        edtUsername = findViewById(R.id.edtUsername);
        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);
        edtConfirm = findViewById(R.id.edtConfirm);

        LoginActivity.clearErrorOnType(layoutUsername, edtUsername);
        LoginActivity.clearErrorOnType(layoutEmail, edtEmail);
        LoginActivity.clearErrorOnType(layoutPassword, edtPassword);
        LoginActivity.clearErrorOnType(layoutConfirm, edtConfirm);

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        Button btnRegister = findViewById(R.id.btnRegister);
        btnRegister.setOnClickListener(v -> attemptRegister());

        // Màn Đăng nhập nằm ngay dưới trong ngăn xếp, chỉ cần đóng màn này
        Button btnGoLogin = findViewById(R.id.btnGoLogin);
        btnGoLogin.setOnClickListener(v -> finish());
    }

    private void attemptRegister() {
        String username = LoginActivity.textOf(edtUsername);
        String email = LoginActivity.textOf(edtEmail);
        // Mật khẩu không trim: dấu cách cũng là ký tự của mật khẩu
        String password = edtPassword.getText() == null ? "" : edtPassword.getText().toString();
        String confirm = edtConfirm.getText() == null ? "" : edtConfirm.getText().toString();

        layoutUsername.setError(null);
        layoutEmail.setError(null);
        layoutPassword.setError(null);
        layoutConfirm.setError(null);

        boolean valid = true;
        if (username.isEmpty()) {
            layoutUsername.setError(getString(R.string.auth_error_username_empty));
            valid = false;
        }
        if (email.isEmpty()) {
            layoutEmail.setError(getString(R.string.auth_error_email_empty));
            valid = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            layoutEmail.setError(getString(R.string.auth_error_email_invalid));
            valid = false;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            layoutPassword.setError(getString(R.string.auth_error_password_short, MIN_PASSWORD_LENGTH));
            valid = false;
        }
        if (!confirm.equals(password)) {
            layoutConfirm.setError(getString(R.string.auth_error_password_mismatch));
            valid = false;
        }
        if (!valid) return;

        UserRepository.User user = new UserRepository(this).register(username, email, password);
        if (user == null) {
            layoutEmail.setError(getString(R.string.auth_error_email_taken));
            return;
        }

        LoginActivity.openHome(this, user);
    }
}
