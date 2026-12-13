package com.example.econavigator.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.econavigator.R;
import com.example.econavigator.utils.SharedPrefsManager;
import com.example.econavigator.utils.Constants;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.List;

public class HomeFragment extends Fragment {

    private TextView tvUserName, tvPoints, tvLevel, tvToNext, tvMissionsEmpty;
    private ProgressBar progressLevel;
    private RecyclerView rvMissions;
    private SharedPrefsManager prefsManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        initViews(view);
        loadUserData();

        return view;
    }

    private void initViews(View view) {
        tvUserName = view.findViewById(R.id.tv_user_name);
        tvToNext = view.findViewById(R.id.tv_to_next);
        tvMissionsEmpty = view.findViewById(R.id.tv_missions_empty);
        tvPoints = view.findViewById(R.id.tv_points);
        tvLevel = view.findViewById(R.id.tv_level);
        progressLevel = view.findViewById(R.id.progress_level);
        rvMissions = view.findViewById(R.id.rv_missions);

        prefsManager = new SharedPrefsManager(requireContext());

        rvMissions.setLayoutManager(new LinearLayoutManager(requireContext()));
        // Пока миссий нет, показываем подпись вместо пустого места
        tvMissionsEmpty.setVisibility(
                rvMissions.getAdapter() == null || rvMissions.getAdapter().getItemCount() == 0
                        ? View.VISIBLE : View.GONE);

        // Быстрые действия
        view.findViewById(R.id.card_action_map).setOnClickListener(v -> openTab(R.id.navigation_map));
        view.findViewById(R.id.card_action_play).setOnClickListener(v -> openTab(R.id.navigation_game));
        view.findViewById(R.id.card_action_report).setOnClickListener(v -> showComingSoon());
        view.findViewById(R.id.card_action_green).setOnClickListener(v -> showComingSoon());
    }

    /** Переключить вкладку нижней панели */
    private void openTab(int menuItemId) {
        BottomNavigationView nav = requireActivity().findViewById(R.id.bottom_navigation);
        if (nav != null) {
            nav.setSelectedItemId(menuItemId);
        }
    }

    private void showComingSoon() {
        Toast.makeText(requireContext(),
                "Скоро: заявки появятся в одном из следующих обновлений",
                Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Обновляем данные при возврате на экран (после игр)
        loadUserData();
    }

    private void loadUserData() {
        String name = prefsManager.getStudentName();
        int points = prefsManager.getStudentPoints();
        int level = prefsManager.getStudentLevel();

        if (name.isEmpty()) {
            name = "Эко-герой";
            prefsManager.saveStudentData(1, name, "", 0, 1);
        }

        // В приветствии показываем только имя, без фамилии
        String firstName = name.trim().split("\\s+")[0];
        tvUserName.setText("Привет, " + firstName + "!");
        tvPoints.setText(String.valueOf(points));
        tvLevel.setText(getLevelName(level));

        // Calculate progress to next level
        int currentLevelThreshold = getLevelThreshold(level);
        int nextLevelThreshold = getLevelThreshold(level + 1);

        if (level >= 5) {
            // Максимальный уровень достигнут
            progressLevel.setProgress(100);
            tvToNext.setText("Максимальный уровень! ⭐");
        } else {
            int progress = (int) (((float) (points - currentLevelThreshold) /
                    (nextLevelThreshold - currentLevelThreshold)) * 100);
            progressLevel.setProgress(Math.max(0, Math.min(100, progress)));
            int remaining = Math.max(0, nextLevelThreshold - points);
            tvToNext.setText("До следующего уровня: " + remaining + " баллов");
        }
    }

    private String getLevelName(int level) {
        switch (level) {
            case 5: return Constants.LEVEL_5_NAME;
            case 4: return Constants.LEVEL_4_NAME;
            case 3: return Constants.LEVEL_3_NAME;
            case 2: return Constants.LEVEL_2_NAME;
            default: return Constants.LEVEL_1_NAME;
        }
    }

    private int getLevelThreshold(int level) {
        switch (level) {
            case 1: return Constants.LEVEL_1_THRESHOLD;
            case 2: return Constants.LEVEL_2_THRESHOLD;
            case 3: return Constants.LEVEL_3_THRESHOLD;
            case 4: return Constants.LEVEL_4_THRESHOLD;
            case 5: return Constants.LEVEL_5_THRESHOLD;
            default: return 10000;
        }
    }
}