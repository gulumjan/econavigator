package com.example.econavigator.firebase;

import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.example.econavigator.models.AppUser;
import com.example.econavigator.utils.FirebaseConfig;
import com.example.econavigator.utils.SharedPrefsManager;

public class FirebaseAuthManager {

    private static final String TAG = "FirebaseAuthManager";
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private Context context;

    public interface AuthCallback {
        void onSuccess(AppUser student);
        void onError(String error);
    }

    public FirebaseAuthManager(Context context) {
        this.context = context;
        this.mAuth = FirebaseAuth.getInstance();

        // Адрес базы берём из одного места: FirebaseConfig
        FirebaseDatabase database = FirebaseDatabase.getInstance(FirebaseConfig.DATABASE_URL);
        this.mDatabase = database.getReference();
    }

    /**
     * Вход по email и паролю
     */
    public void login(String email, String password, AuthCallback callback) {
        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            loadUserData(user.getUid(), callback);
                        } else {
                            callback.onError("Не удалось получить пользователя после входа");
                        }
                    } else {
                        String error = task.getException() != null ?
                                task.getException().getMessage() : "Ошибка входа";
                        callback.onError(error);
                    }
                });
    }

    /**
     * Данные формы регистрации.
     */
    public static class RegistrationData {
        public String email;
        public String password;
        public String name;
        public String surname;
        public int age;
        public String district;
        public String address; // улица и дом (приватное поле)
    }

    /**
     * Самостоятельная регистрация по email и паролю.
     * Создаёт аккаунт, запись users/{uid}, публичный профиль для рейтинга
     * и отправляет письмо для подтверждения email.
     */
    public void registerUser(RegistrationData data, AuthCallback callback) {
        mAuth.createUserWithEmailAndPassword(data.email, data.password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        String error = task.getException() != null ?
                                task.getException().getMessage() : "Ошибка регистрации";
                        callback.onError(error);
                        return;
                    }

                    FirebaseUser firebaseUser = mAuth.getCurrentUser();
                    if (firebaseUser == null) {
                        callback.onError("Не удалось создать пользователя");
                        return;
                    }

                    AppUser user = new AppUser(
                            firebaseUser.getUid(), data.email, data.name, null, FirebaseConfig.ROLE_USER);
                    user.setSurname(data.surname);
                    user.setAge(data.age);
                    user.setCity(FirebaseConfig.CITY_BISHKEK);
                    user.setDistrict(data.district);
                    user.setAddress(data.address);
                    user.setProfileComplete(true);

                    mDatabase.child(FirebaseConfig.NODE_USERS).child(firebaseUser.getUid())
                            .setValue(user)
                            .addOnCompleteListener(dbTask -> {
                                if (dbTask.isSuccessful()) {
                                    // Публичный профиль для рейтинга (без приватных данных)
                                    new FirebaseDataManager().updatePublicProfile(user);

                                    // Письмо для подтверждения email
                                    firebaseUser.sendEmailVerification();

                                    saveToSharedPrefs(user);
                                    callback.onSuccess(user);
                                } else {
                                    // Профиль не сохранился: удаляем аккаунт, чтобы email
                                    // не остался занятым без данных
                                    firebaseUser.delete();
                                    callback.onError("Не удалось сохранить профиль. Попробуйте ещё раз");
                                }
                            });
                });
    }

    /**
     * Отправить письмо для подтверждения email ещё раз.
     */
    public void resendVerificationEmail(AuthCallback callback) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            callback.onError("Сначала войдите в аккаунт");
            return;
        }
        user.sendEmailVerification().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                callback.onSuccess(null);
            } else {
                callback.onError(task.getException() != null ?
                        task.getException().getMessage() : "Не удалось отправить письмо");
            }
        });
    }

    /**
     * Загрузить данные пользователя.
     * Если записи в users ещё нет, ищем её в старом узле students и переносим
     * (роль "student" становится "user").
     */
    private void loadUserData(String uid, AuthCallback callback) {
        mDatabase.child(FirebaseConfig.NODE_USERS).child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        AppUser user = snapshot.getValue(AppUser.class);
                        if (user != null) {
                            finishLogin(uid, user, callback);
                        } else {
                            loadLegacyUser(uid, callback);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    /**
     * Старый узел students: переносим запись в users и продолжаем вход.
     */
    private void loadLegacyUser(String uid, AuthCallback callback) {
        mDatabase.child(FirebaseConfig.NODE_LEGACY_STUDENTS).child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        AppUser legacy = snapshot.getValue(AppUser.class);
                        if (legacy == null) {
                            callback.onError("Пользователь не найден в базе");
                            return;
                        }
                        legacy.setUid(uid);
                        if (FirebaseConfig.ROLE_LEGACY_STUDENT.equals(legacy.getRole())) {
                            legacy.setRole(FirebaseConfig.ROLE_USER);
                        }
                        mDatabase.child(FirebaseConfig.NODE_USERS).child(uid)
                                .setValue(legacy)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        finishLogin(uid, legacy, callback);
                                    } else {
                                        callback.onError("Не удалось перенести данные пользователя");
                                    }
                                });
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        // Старый узел закрыт правилами, значит записи нет и здесь
                        callback.onError("Пользователь не найден в базе");
                    }
                });
    }

    /**
     * Общая часть успешного входа.
     */
    private void finishLogin(String uid, AppUser user, AuthCallback callback) {
        user.setUid(uid); // в старых записях поле uid может отсутствовать

        // Сохраняем в SharedPrefs
        saveToSharedPrefs(user);

        // Обновляем время последнего входа
        updateLastLogin(uid);

        // Публичный профиль для рейтинга: создаём/обновляем при каждом входе.
        // Админ при входе переносит старые данные (students -> users)
        // и создаёт публичные профили всем существующим пользователям.
        FirebaseDataManager dataManager = new FirebaseDataManager();
        if (user.isAdmin()) {
            dataManager.migrateLegacyStudents();
            dataManager.migratePublicProfiles();
        } else {
            dataManager.updatePublicProfile(user);
        }

        callback.onSuccess(user);
    }

    /**
     * Обновить время последнего входа
     */
    private void updateLastLogin(String uid) {
        mDatabase.child(FirebaseConfig.NODE_USERS).child(uid).child("lastLoginDate")
                .setValue(System.currentTimeMillis());
    }

    /**
     * Сохранить в SharedPreferences
     */
    private void saveToSharedPrefs(AppUser user) {
        SharedPrefsManager prefsManager = new SharedPrefsManager(context);
        prefsManager.saveStudentData(
                0, // id не нужен для Firebase
                user.getFullName(),
                user.getPlaceLabel(),
                user.getPoints(),
                user.getLevel()
        );
        prefsManager.saveFirebaseUid(user.getUid());
        prefsManager.saveEmail(user.getEmail());
        prefsManager.saveRole(user.getRole());
        prefsManager.saveDistrict(user.getDistrict());
    }

    /**
     * Выход
     */
    public void logout() {
        mAuth.signOut();
        SharedPrefsManager prefsManager = new SharedPrefsManager(context);
        prefsManager.clearAll();
    }

    /**
     * Получить текущего пользователя
     */
    public FirebaseUser getCurrentUser() {
        return mAuth.getCurrentUser();
    }

    /**
     * Проверка авторизации
     */
    public boolean isUserLoggedIn() {
        return mAuth.getCurrentUser() != null;
    }

    /**
     * Получить UID текущего пользователя
     */
    public String getCurrentUid() {
        FirebaseUser user = mAuth.getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    /**
     * Сброс пароля
     */
    public void resetPassword(String email, AuthCallback callback) {
        mAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(null);
                    } else {
                        String error = task.getException() != null ?
                                task.getException().getMessage() : "Ошибка сброса пароля";
                        callback.onError(error);
                    }
                });
    }
}