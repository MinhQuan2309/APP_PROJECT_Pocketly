package com.example.pocketly;

import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Đổi mật khẩu (Q6): nhập mật khẩu hiện tại, mật khẩu mới và nhập lại. */
public class ChangePasswordActivity extends AppCompatActivity {

    private TextInputLayout layoutCurrent;
    private TextInputLayout layoutNew;
    private TextInputLayout layoutConfirm;
    private TextInputEditText edtCurrent;
    private TextInputEditText edtNew;
    private TextInputEditText edtConfirm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_password);

        layoutCurrent = findViewById(R.id.layoutCurrent);
        layoutNew = findViewById(R.id.layoutNew);
        layoutConfirm = findViewById(R.id.layoutConfirm);
        edtCurrent = findViewById(R.id.edtCurrent);
        edtNew = findViewById(R.id.edtNew);
        edtConfirm = findViewById(R.id.edtConfirm);

        LoginActivity.clearErrorOnType(layoutCurrent, edtCurrent);
        LoginActivity.clearErrorOnType(layoutNew, edtNew);
        LoginActivity.clearErrorOnType(layoutConfirm, edtConfirm);

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        Button btnSave = findViewById(R.id.btnSave);
        btnSave.setOnClickListener(v -> attemptChange());
    }

    private void attemptChange() {
        String current = rawText(edtCurrent);
        String newPassword = rawText(edtNew);
        String confirm = rawText(edtConfirm);

        layoutCurrent.setError(null);
        layoutNew.setError(null);
        layoutConfirm.setError(null);

        boolean valid = true;
        if (current.isEmpty()) {
            layoutCurrent.setError(getString(R.string.auth_error_password_empty));
            valid = false;
        }
        if (newPassword.length() < RegisterActivity.MIN_PASSWORD_LENGTH) {
            layoutNew.setError(getString(R.string.auth_error_password_short,
                    RegisterActivity.MIN_PASSWORD_LENGTH));
            valid = false;
        } else if (newPassword.equals(current)) {
            layoutNew.setError(getString(R.string.change_password_error_same));
            valid = false;
        }
        if (!confirm.equals(newPassword)) {
            layoutConfirm.setError(getString(R.string.auth_error_password_mismatch));
            valid = false;
        }
        if (!valid) return;

        boolean changed = new UserRepository(this)
                .changePassword(Session.getUserId(this), current, newPassword);
        if (!changed) {
            layoutCurrent.setError(getString(R.string.change_password_error_wrong));
            return;
        }

        Toast.makeText(this, R.string.change_password_done, Toast.LENGTH_SHORT).show();
        finish();
    }

    /** Mật khẩu không trim: dấu cách cũng là ký tự của mật khẩu. */
    private static String rawText(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }
}
