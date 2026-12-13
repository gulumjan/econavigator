package com.example.econavigator.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.econavigator.R;
import com.example.econavigator.firebase.FirebaseAuthManager;
import com.example.econavigator.firebase.FirebaseDataManager;
import com.example.econavigator.models.AppUser;
import com.example.econavigator.utils.FirebaseConfig;
import com.example.econavigator.adapters.LeaderboardAdapter;

import java.util.ArrayList;
import java.util.List;

public class AdminDashboardActivity extends AppCompatActivity {

    private TextView tvTotalStudents, tvTotalPoints, tvAveragePoints;
    private CardView cardViewAllStudents, cardStatistics;
    private RecyclerView rvTopStudents;

    private FirebaseDataManager dataManager;
    private FirebaseAuthManager authManager;
    private LeaderboardAdapter adapter;
    private List<AppUser> studentList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Админ-панель");
        }

        initViews();
        dataManager = new FirebaseDataManager();
        authManager = new FirebaseAuthManager(this);

        loadStatistics();
        loadTopUsers();
    }

    private void initViews() {
        tvTotalStudents = findViewById(R.id.tv_total_students);
        tvTotalPoints = findViewById(R.id.tv_total_points);
        tvAveragePoints = findViewById(R.id.tv_average_points);

        cardViewAllStudents = findViewById(R.id.card_view_all_students);
        cardStatistics = findViewById(R.id.card_statistics);

        rvTopStudents = findViewById(R.id.rv_top_students);
        rvTopStudents.setLayoutManager(new LinearLayoutManager(this));

        studentList = new ArrayList<>();
        adapter = new LeaderboardAdapter(this, studentList);
        rvTopStudents.setAdapter(adapter);

        // Listeners
        cardViewAllStudents.setOnClickListener(v -> showAllStudents());
        cardStatistics.setOnClickListener(v -> showDetailedStatistics());
    }

    private void loadStatistics() {
        dataManager.getAllUsers(new FirebaseDataManager.ListCallback<AppUser>() {
            @Override
            public void onSuccess(List<AppUser> dataList) {
                int totalStudents = dataList.size();
                int totalPoints = 0;

                for (AppUser student : dataList) {
                    totalPoints += student.getPoints();
                }

                int averagePoints = totalStudents > 0 ? totalPoints / totalStudents : 0;

                tvTotalStudents.setText(String.valueOf(totalStudents));
                tvTotalPoints.setText(String.valueOf(totalPoints));
                tvAveragePoints.setText(String.valueOf(averagePoints));
            }

            @Override
            public void onError(String error) {
                Toast.makeText(AdminDashboardActivity.this,
                        "Ошибка загрузки статистики: " + error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadTopUsers() {
        dataManager.getTopUsers(10, new FirebaseDataManager.ListCallback<AppUser>() {
            @Override
            public void onSuccess(List<AppUser> dataList) {
                studentList.clear();
                studentList.addAll(dataList);
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onError(String error) {
                Toast.makeText(AdminDashboardActivity.this,
                        "Ошибка загрузки лидеров: " + error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showAllStudents() {
        dataManager.getAllUsers(new FirebaseDataManager.ListCallback<AppUser>() {
            @Override
            public void onSuccess(List<AppUser> dataList) {
                // Создаём диалог со списком всех пользователей
                String[] studentNames = new String[dataList.size()];
                for (int i = 0; i < dataList.size(); i++) {
                    AppUser student = dataList.get(i);
                    String place = student.getPlaceLabel();
                    studentNames[i] = String.format("%s%s - %d баллов",
                            student.getFullName(),
                            place.isEmpty() ? "" : " (" + place + ")",
                            student.getPoints());
                }

                new AlertDialog.Builder(AdminDashboardActivity.this)
                        .setTitle("Все пользователи (" + dataList.size() + ")")
                        .setItems(studentNames, (dialog, which) -> {
                            showStudentDetails(dataList.get(which));
                        })
                        .setPositiveButton("Закрыть", null)
                        .show();
            }

            @Override
            public void onError(String error) {
                Toast.makeText(AdminDashboardActivity.this,
                        "Ошибка: " + error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showStudentDetails(AppUser student) {
        String details = String.format(
                "Имя: %s\n" +
                        "Район: %s\n" +
                        "Возраст: %s\n" +
                        "Email: %s\n" +
                        "Баллы: %d\n" +
                        "Уровень: %d (%s)\n" +
                        "Дата регистрации: %s",
                student.getFullName(),
                student.getPlaceLabel().isEmpty() ? "не указан" : student.getPlaceLabel(),
                student.getAge() > 0 ? String.valueOf(student.getAge()) : "не указан",
                student.getEmail(),
                student.getPoints(),
                student.getLevel(),
                student.getLevelTitle(),
                new java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
                        .format(new java.util.Date(student.getRegistrationDate()))
        );

        new AlertDialog.Builder(this)
                .setTitle("Информация о пользователе")
                .setMessage(details)
                .setPositiveButton("Закрыть", null)
                .setNegativeButton("Удалить", (dialog, which) -> {
                    confirmDeleteStudent(student);
                })
                .show();
    }

    private void confirmDeleteStudent(AppUser student) {
        new AlertDialog.Builder(this)
                .setTitle("Удаление пользователя")
                .setMessage("Вы уверены, что хотите удалить " + student.getName() + "?")
                .setPositiveButton("Да, удалить", (dialog, which) -> {
                    deleteUser(student.getUid());
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void deleteUser(String uid) {
        dataManager.deleteUser(uid, new FirebaseDataManager.DataCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean data) {
                Toast.makeText(AdminDashboardActivity.this,
                        "Пользователь удалён",
                        Toast.LENGTH_SHORT).show();
                loadStatistics();
                loadTopUsers();
            }

            @Override
            public void onError(String error) {
                Toast.makeText(AdminDashboardActivity.this,
                        "Ошибка удаления: " + error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showDetailedStatistics() {
        dataManager.getAllUsers(new FirebaseDataManager.ListCallback<AppUser>() {
            @Override
            public void onSuccess(List<AppUser> dataList) {
                // Подсчитываем статистику по уровням и районам
                int[] levelCounts = new int[6]; // индексы 1-5 — уровни
                String[] districts = FirebaseConfig.DISTRICTS_BISHKEK;
                int[] districtCounts = new int[districts.length];
                int noDistrict = 0;

                for (AppUser user : dataList) {
                    int level = user.getLevel();
                    if (level >= 1 && level <= 5) {
                        levelCounts[level]++;
                    }

                    String district = user.getDistrict();
                    boolean counted = false;
                    if (district != null) {
                        for (int i = 0; i < districts.length; i++) {
                            if (districts[i].equals(district)) {
                                districtCounts[i]++;
                                counted = true;
                                break;
                            }
                        }
                    }
                    if (!counted) {
                        noDistrict++;
                    }
                }

                StringBuilder stats = new StringBuilder("📊 Статистика по уровням:\n\n")
                        .append("🌱 Новичок: ").append(levelCounts[1]).append("\n")
                        .append("🌿 Юный эколог: ").append(levelCounts[2]).append("\n")
                        .append("🍀 Защитник природы: ").append(levelCounts[3]).append("\n")
                        .append("🌳 Эко-воин: ").append(levelCounts[4]).append("\n")
                        .append("⭐ Эко-герой: ").append(levelCounts[5]).append("\n\n")
                        .append("📍 По районам Бишкека:\n\n");
                for (int i = 0; i < districts.length; i++) {
                    stats.append(districts[i]).append(": ").append(districtCounts[i]).append("\n");
                }
                stats.append("Район не указан: ").append(noDistrict);

                new AlertDialog.Builder(AdminDashboardActivity.this)
                        .setTitle("Детальная статистика")
                        .setMessage(stats.toString())
                        .setPositiveButton("Закрыть", null)
                        .show();
            }

            @Override
            public void onError(String error) {
                Toast.makeText(AdminDashboardActivity.this,
                        "Ошибка: " + error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_admin, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_refresh) {
            loadStatistics();
            loadTopUsers();
            Toast.makeText(this, "Обновлено", Toast.LENGTH_SHORT).show();
            return true;
        } else if (id == R.id.action_logout) {
            logout();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void logout() {
        new AlertDialog.Builder(this)
                .setTitle("Выход")
                .setMessage("Вы уверены, что хотите выйти?")
                .setPositiveButton("Да", (dialog, which) -> {
                    authManager.logout();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Обновляем данные при возврате на экран
        loadStatistics();
        loadTopUsers();
    }
}