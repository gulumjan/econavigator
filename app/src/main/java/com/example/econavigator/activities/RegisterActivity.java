package com.example.econavigator.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.econavigator.R;
import com.example.econavigator.firebase.FirebaseAuthManager;
import com.example.econavigator.models.AppUser;
import com.example.econavigator.utils.FirebaseConfig;

/**
 * Самостоятельная регистрация пользователя по email и паролю.
 */
public class RegisterActivity extends AppCompatActivity {

    private EditText etName, etSurname, etAge, etAddress, etEmail, etPassword, etPasswordConfirm;
    private Spinner spinnerDistrict;
    private CheckBox cbConsent;
    private Button btnRegister;
    private TextView tvLoginLink;
    private ProgressBar progressBar;

    private FirebaseAuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        initViews();
        setupDistrictSpinner();
        authManager = new FirebaseAuthManager(this);
    }

    private void initViews() {
        etName = findViewById(R.id.et_name);
        etSurname = findViewById(R.id.et_surname);
        etAge = findViewById(R.id.et_age);
        etAddress = findViewById(R.id.et_address);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etPasswordConfirm = findViewById(R.id.et_password_confirm);
        spinnerDistrict = findViewById(R.id.spinner_district);
        cbConsent = findViewById(R.id.cb_consent);
        btnRegister = findViewById(R.id.btn_register);
        tvLoginLink = findViewById(R.id.tv_login_link);
        progressBar = findViewById(R.id.progress_bar);

        btnRegister.setOnClickListener(v -> registerUser());
        tvLoginLink.setOnClickListener(v -> finish());
    }

    private void setupDistrictSpinner() {
        String[] districts = FirebaseConfig.DISTRICTS_BISHKEK;
        String[] items = new String[districts.length + 1];
        items[0] = "Выберите район";
        System.arraycopy(districts, 0, items, 1, districts.length);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDistrict.setAdapter(adapter);
    }

    private void registerUser() {
        String name = etName.getText().toString().trim();
        String surname = etSurname.getText().toString().trim();
        String ageText = etAge.getText().toString().trim();
        String address = etAddress.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String passwordConfirm = etPasswordConfirm.getText().toString();

        // ---- Валидация (границы совпадают с правилами базы) ----
        if (TextUtils.isEmpty(name)) {
            etName.setError("Введите имя");
            etName.requestFocus();
            return;
        }
        if (name.length() > 50) {
            etName.setError("Не больше 50 символов");
            etName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(surname)) {
            etSurname.setError("Введите фамилию");
            etSurname.requestFocus();
            return;
        }
        if (surname.length() > 50) {
            etSurname.setError("Не больше 50 символов");
            etSurname.requestFocus();
            return;
        }

        int age;
        try {
            age = Integer.parseInt(ageText);
        } catch (NumberFormatException e) {
            etAge.setError("Введите возраст числом");
            etAge.requestFocus();
            return;
        }
        if (age < FirebaseConfig.MIN_AGE || age > FirebaseConfig.MAX_AGE) {
            etAge.setError("Возраст от " + FirebaseConfig.MIN_AGE + " до " + FirebaseConfig.MAX_AGE);
            etAge.requestFocus();
            return;
        }

        int districtPosition = spinnerDistrict.getSelectedItemPosition();
        if (districtPosition == 0) {
            Toast.makeText(this, "Выберите район Бишкека", Toast.LENGTH_SHORT).show();
            spinnerDistrict.requestFocus();
            return;
        }
        String district = FirebaseConfig.DISTRICTS_BISHKEK[districtPosition - 1];

        if (address.length() < 3) {
            etAddress.setError("Введите улицу и дом");
            etAddress.requestFocus();
            return;
        }
        if (address.length() > 150) {
            etAddress.setError("Не больше 150 символов");
            etAddress.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Введите email");
            etEmail.requestFocus();
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Неверный формат email");
            etEmail.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Пароль должен быть минимум 6 символов");
            etPassword.requestFocus();
            return;
        }
        if (!password.equals(passwordConfirm)) {
            etPasswordConfirm.setError("Пароли не совпадают");
            etPasswordConfirm.requestFocus();
            return;
        }

        if (!cbConsent.isChecked()) {
            Toast.makeText(this,
                    "Нужно согласие с условиями и политикой конфиденциальности",
                    Toast.LENGTH_LONG).show();
            return;
        }

        // ---- Регистрация ----
        FirebaseAuthManager.RegistrationData data = new FirebaseAuthManager.RegistrationData();
        data.email = email;
        data.password = password;
        data.name = name;
        data.surname = surname;
        data.age = age;
        data.district = district;
        data.address = address;

        showLoading(true);

        authManager.registerUser(data, new FirebaseAuthManager.AuthCallback() {
            @Override
            public void onSuccess(AppUser user) {
                showLoading(false);
                Toast.makeText(RegisterActivity.this,
                        "Добро пожаловать, " + user.getName() + "! 🌱\n"
                                + "Мы отправили письмо для подтверждения на " + user.getEmail(),
                        Toast.LENGTH_LONG).show();

                Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }

            @Override
            public void onError(String error) {
                showLoading(false);

                String message;
                if (error.contains("email address is already in use")) {
                    message = "Этот email уже зарегистрирован. Попробуйте войти";
                } else if (error.contains("badly formatted")) {
                    message = "Неверный формат email";
                } else if (error.contains("password") && error.contains("weak")) {
                    message = "Слишком простой пароль";
                } else if (error.contains("network")) {
                    message = "Проверьте подключение к интернету";
                } else {
                    message = "Ошибка регистрации: " + error;
                }
                Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showLoading(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        btnRegister.setEnabled(!show);
        tvLoginLink.setEnabled(!show);
        etName.setEnabled(!show);
        etSurname.setEnabled(!show);
        etAge.setEnabled(!show);
        etAddress.setEnabled(!show);
        etEmail.setEnabled(!show);
        etPassword.setEnabled(!show);
        etPasswordConfirm.setEnabled(!show);
        spinnerDistrict.setEnabled(!show);
        cbConsent.setEnabled(!show);
    }
}