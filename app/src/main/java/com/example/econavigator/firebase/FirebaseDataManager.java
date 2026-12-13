package com.example.econavigator.firebase;

import android.util.Log;
import androidx.annotation.NonNull;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.example.econavigator.models.AppUser;
import com.example.econavigator.models.FirebaseAchievement;
import com.example.econavigator.models.FirebaseMission;
import com.example.econavigator.models.GameResult;
import com.example.econavigator.utils.FirebaseConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FirebaseDataManager {

    private static final String TAG = "FirebaseDataManager";
    private DatabaseReference mDatabase;

    public interface DataCallback<T> {
        void onSuccess(T data);
        void onError(String error);
    }

    public interface ListCallback<T> {
        void onSuccess(List<T> dataList);
        void onError(String error);
    }

    public FirebaseDataManager() {
        // Адрес базы берём из одного места: FirebaseConfig
        FirebaseDatabase database = FirebaseDatabase.getInstance(FirebaseConfig.DATABASE_URL);
        this.mDatabase = database.getReference();
    }

    // ==================== STUDENT OPERATIONS ====================

    /**
     * Получить данные пользователя
     */
    public void getUser(String uid, DataCallback<AppUser> callback) {
        mDatabase.child(FirebaseConfig.NODE_USERS).child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        AppUser student = snapshot.getValue(AppUser.class);
                        if (student != null) {
                            callback.onSuccess(student);
                        } else {
                            callback.onError("Пользователь не найден");
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    /**
     * Получить данные пользователя в реальном времени
     */
    public void getUserRealtime(String uid, DataCallback<AppUser> callback) {
        mDatabase.child(FirebaseConfig.NODE_USERS).child(uid)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        AppUser student = snapshot.getValue(AppUser.class);
                        if (student != null) {
                            callback.onSuccess(student);
                        } else {
                            callback.onError("Пользователь не найден");
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    /**
     * Обновить баллы пользователя.
     * Пишем только points и level (а не всю запись), чтобы не затирать остальные поля
     * и чтобы правила базы проверяли только то, что реально меняется.
     * Порядок важен: сначала приватная запись, потом публичный профиль
     * (правила требуют, чтобы публичные баллы не превышали приватные).
     */
    public void updateUserPoints(String uid, int pointsToAdd, DataCallback<Boolean> callback) {
        getUser(uid, new DataCallback<AppUser>() {
            @Override
            public void onSuccess(AppUser student) {
                student.setUid(uid); // в старых записях поле uid может отсутствовать
                int oldLevel = student.getLevel();
                student.addPoints(pointsToAdd); // автоматически обновит уровень
                int newLevel = student.getLevel();

                Map<String, Object> privateUpdate = new HashMap<>();
                privateUpdate.put("points", student.getPoints());
                privateUpdate.put("level", student.getLevel());

                mDatabase.child(FirebaseConfig.NODE_USERS).child(uid)
                        .updateChildren(privateUpdate)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                // Публичный профиль (рейтинг)
                                updatePublicProfile(student);

                                if (newLevel > oldLevel) {
                                    Log.d(TAG, "Level up! New level: " + newLevel);
                                }

                                callback.onSuccess(true);
                            } else {
                                callback.onError("Ошибка обновления баллов");
                            }
                        });
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    // ==================== PUBLIC PROFILES ====================

    /**
     * Записать публичный профиль пользователя (то, что видно в рейтинге).
     * Приватные поля (email, возраст, адрес) сюда не попадают.
     * Админов в рейтинге нет.
     */
    public void updatePublicProfile(AppUser student) {
        if (student == null || student.getUid() == null || student.isAdmin()) {
            return;
        }
        mDatabase.child(FirebaseConfig.NODE_PUBLIC_PROFILES)
                .child(student.getUid())
                .updateChildren(student.toPublicProfileMap())
                .addOnFailureListener(e -> Log.w(TAG, "publicProfile не записан: " + e.getMessage()));
    }

    /**
     * Создать публичные профили для всех существующих пользователей.
     * Выполняется при входе админа (нужны права на чтение всех students).
     * Безопасно запускать повторно.
     */
    public void migratePublicProfiles() {
        mDatabase.child(FirebaseConfig.NODE_USERS)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        for (DataSnapshot child : snapshot.getChildren()) {
                            AppUser student = child.getValue(AppUser.class);
                            if (student == null || student.isAdmin()) {
                                continue;
                            }
                            // uid берём из ключа записи: в старых записях поле uid может отсутствовать
                            student.setUid(child.getKey());
                            updatePublicProfile(student);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Log.w(TAG, "Миграция профилей не удалась: " + error.getMessage());
                    }
                });
    }

    /**
     * Перенос старых данных: students -> users (роль "student" становится "user").
     * Нужно выполнить ОДИН РАЗ при входе админа, пока новые правила базы ещё не опубликованы
     * (после публикации узел students закрыт). Существующие записи в users не трогаем.
     */
    public void migrateLegacyStudents() {
        mDatabase.child(FirebaseConfig.NODE_LEGACY_STUDENTS)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        for (DataSnapshot child : snapshot.getChildren()) {
                            AppUser user = child.getValue(AppUser.class);
                            if (user == null) {
                                continue;
                            }
                            String uid = child.getKey();
                            user.setUid(uid);
                            if (FirebaseConfig.ROLE_LEGACY_STUDENT.equals(user.getRole())) {
                                user.setRole(FirebaseConfig.ROLE_USER);
                            }
                            DatabaseReference target = mDatabase.child(FirebaseConfig.NODE_USERS).child(uid);
                            target.addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot existing) {
                                    if (!existing.exists()) {
                                        target.setValue(user).addOnSuccessListener(v -> updatePublicProfile(user));
                                    }
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {
                                    Log.w(TAG, "Перенос " + uid + " не удался: " + error.getMessage());
                                }
                            });
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        // После публикации новых правил узел students закрыт: это нормально
                        Log.i(TAG, "Старый узел students недоступен: " + error.getMessage());
                    }
                });
    }

    /**
     * Превратить запись publicProfiles в AppUser для списка рейтинга.
     * name = публичное имя, className = район (его показывает адаптер под именем).
     */
    private AppUser publicProfileToUser(DataSnapshot child) {
        AppUser s = new AppUser();
        s.setUid(child.getKey());
        String displayName = child.child("displayName").getValue(String.class);
        s.setName(displayName != null ? displayName : "Участник");
        String district = child.child("district").getValue(String.class);
        s.setDistrict(district);
        Integer points = child.child("points").getValue(Integer.class);
        Integer level = child.child("level").getValue(Integer.class);
        s.setPoints(points != null ? points : 0);
        s.setLevel(level != null ? level : 1);
        s.setRole(FirebaseConfig.ROLE_USER);
        return s;
    }

    /**
     * Получить топ пользователей
     */
    public void getTopUsers(int limit, ListCallback<AppUser> callback) {
        Query query = mDatabase.child(FirebaseConfig.NODE_PUBLIC_PROFILES)
                .orderByChild("points")
                .limitToLast(limit);

        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<AppUser> students = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    students.add(publicProfileToUser(child));
                }
                // Сортируем по убыванию баллов
                Collections.reverse(students);
                callback.onSuccess(students);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.getMessage());
            }
        });
    }

    /**
     * Рейтинг по району: все публичные профили района, по убыванию баллов.
     * Запрос по району не умеет сортировать по баллам, поэтому сортируем здесь.
     */
    public void getTopUsersByDistrict(String district, int limit, ListCallback<AppUser> callback) {
        mDatabase.child(FirebaseConfig.NODE_PUBLIC_PROFILES)
                .orderByChild("district")
                .equalTo(district)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        List<AppUser> users = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            users.add(publicProfileToUser(child));
                        }
                        Collections.sort(users, (a, b) -> Integer.compare(b.getPoints(), a.getPoints()));
                        if (users.size() > limit) {
                            users = new ArrayList<>(users.subList(0, limit));
                        }
                        callback.onSuccess(users);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    /**
     * Получить топ пользователей в реальном времени
     */
    public void getTopUsersRealtime(int limit, ListCallback<AppUser> callback) {
        Query query = mDatabase.child(FirebaseConfig.NODE_PUBLIC_PROFILES)
                .orderByChild("points")
                .limitToLast(limit);

        query.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<AppUser> students = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    students.add(publicProfileToUser(child));
                }
                Collections.reverse(students);
                callback.onSuccess(students);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.getMessage());
            }
        });
    }

    /**
     * Получить пользователей по классу.
     * Внимание: читает приватные записи students, поэтому работает только у админа.
     */
    public void getUsersByClass(String className, ListCallback<AppUser> callback) {
        Query query = mDatabase.child(FirebaseConfig.NODE_USERS)
                .orderByChild("className")
                .equalTo(className);

        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<AppUser> students = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    AppUser student = child.getValue(AppUser.class);
                    if (student != null) {
                        students.add(student);
                    }
                }
                // Сортируем по баллам
                students.sort((s1, s2) -> Integer.compare(s2.getPoints(), s1.getPoints()));
                callback.onSuccess(students);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.getMessage());
            }
        });
    }

    // ==================== ACHIEVEMENT OPERATIONS ====================

    /**
     * Получить достижения пользователя
     */
    public void getUserAchievements(String uid, ListCallback<FirebaseAchievement> callback) {
        mDatabase.child("achievements").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        List<FirebaseAchievement> achievements = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            FirebaseAchievement achievement = child.getValue(FirebaseAchievement.class);
                            if (achievement != null) {
                                achievements.add(achievement);
                            }
                        }
                        callback.onSuccess(achievements);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    /**
     * Добавить достижение
     */
    public void addAchievement(FirebaseAchievement achievement, DataCallback<Boolean> callback) {
        mDatabase.child("achievements")
                .child(achievement.getStudentUid())
                .child(achievement.getAchievementId())
                .setValue(achievement)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(true);
                    } else {
                        callback.onError("Ошибка добавления достижения");
                    }
                });
    }

    /**
     * Разблокировать достижение
     */
    public void unlockAchievement(String uid, String achievementId, DataCallback<Boolean> callback) {
        mDatabase.child("achievements").child(uid).child(achievementId)
                .child("unlocked").setValue(true);

        mDatabase.child("achievements").child(uid).child(achievementId)
                .child("unlockedDate").setValue(System.currentTimeMillis())
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(true);
                    } else {
                        callback.onError("Ошибка разблокировки");
                    }
                });
    }

    // ==================== MISSION OPERATIONS ====================

    /**
     * Получить миссии пользователя
     */
    public void getUserMissions(String uid, ListCallback<FirebaseMission> callback) {
        mDatabase.child("missions").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        List<FirebaseMission> missions = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            FirebaseMission mission = child.getValue(FirebaseMission.class);
                            if (mission != null) {
                                missions.add(mission);
                            }
                        }
                        callback.onSuccess(missions);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    /**
     * Получить активные миссии
     */
    public void getActiveMissions(String uid, ListCallback<FirebaseMission> callback) {
        mDatabase.child("missions").child(uid)
                .orderByChild("completed")
                .equalTo(false)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        List<FirebaseMission> missions = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            FirebaseMission mission = child.getValue(FirebaseMission.class);
                            if (mission != null) {
                                missions.add(mission);
                            }
                        }
                        callback.onSuccess(missions);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    /**
     * Добавить миссию
     */
    public void addMission(FirebaseMission mission, DataCallback<Boolean> callback) {
        mDatabase.child("missions")
                .child(mission.getStudentUid())
                .child(mission.getMissionId())
                .setValue(mission)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(true);
                    } else {
                        callback.onError("Ошибка добавления миссии");
                    }
                });
    }

    /**
     * Обновить прогресс миссии
     */
    public void updateMissionProgress(String uid, String missionId, int newCount, DataCallback<Boolean> callback) {
        mDatabase.child("missions").child(uid).child(missionId)
                .child("currentCount").setValue(newCount)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(true);
                    } else {
                        callback.onError("Ошибка обновления прогресса");
                    }
                });
    }

    /**
     * Завершить миссию
     */
    public void completeMission(String uid, String missionId, DataCallback<Boolean> callback) {
        mDatabase.child("missions").child(uid).child(missionId)
                .child("completed").setValue(true);

        mDatabase.child("missions").child(uid).child(missionId)
                .child("completedDate").setValue(System.currentTimeMillis())
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(true);
                    } else {
                        callback.onError("Ошибка завершения миссии");
                    }
                });
    }

    // ==================== GAME RESULTS OPERATIONS ====================

    /**
     * Сохранить результат игры
     */
    public void saveGameResult(GameResult result, DataCallback<Boolean> callback) {
        mDatabase.child("game_results")
                .child(result.getStudentUid())
                .child(result.getResultId())
                .setValue(result)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(true);
                    } else {
                        callback.onError("Ошибка сохранения результата");
                    }
                });
    }

    /**
     * Получить историю игр пользователя
     */
    public void getGameHistory(String uid, ListCallback<GameResult> callback) {
        mDatabase.child("game_results").child(uid)
                .orderByChild("playedDate")
                .limitToLast(20)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        List<GameResult> results = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            GameResult result = child.getValue(GameResult.class);
                            if (result != null) {
                                results.add(result);
                            }
                        }
                        Collections.reverse(results);
                        callback.onSuccess(results);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    // ==================== ADMIN OPERATIONS ====================

    /**
     * Получить всех пользователей (для админа)
     */
    public void getAllUsers(ListCallback<AppUser> callback) {
        mDatabase.child(FirebaseConfig.NODE_USERS)
                .orderByChild("role")
                .equalTo(FirebaseConfig.ROLE_USER)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        List<AppUser> students = new ArrayList<>();
                        for (DataSnapshot child : snapshot.getChildren()) {
                            AppUser student = child.getValue(AppUser.class);
                            if (student != null) {
                                students.add(student);
                            }
                        }
                        callback.onSuccess(students);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        callback.onError(error.getMessage());
                    }
                });
    }

    /**
     * Удалить пользователя (для админа)
     */
    public void deleteUser(String uid, DataCallback<Boolean> callback) {
        mDatabase.child(FirebaseConfig.NODE_USERS).child(uid).removeValue()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // Удаляем публичный профиль (рейтинг)
                        mDatabase.child(FirebaseConfig.NODE_PUBLIC_PROFILES).child(uid).removeValue();
                        callback.onSuccess(true);
                    } else {
                        callback.onError("Ошибка удаления пользователя");
                    }
                });
    }
}