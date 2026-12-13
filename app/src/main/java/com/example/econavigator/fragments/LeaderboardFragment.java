package com.example.econavigator.fragments;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.econavigator.R;
import com.example.econavigator.adapters.LeaderboardAdapter;
import com.example.econavigator.firebase.FirebaseDataManager;
import com.example.econavigator.models.AppUser;
import com.example.econavigator.utils.SharedPrefsManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Рейтинг города Бишкек. Данные берутся из публичных профилей (publicProfiles):
 * имя, первая буква фамилии, район, баллы, уровень. Приватных данных здесь нет.
 */
public class LeaderboardFragment extends Fragment {

    private static final int TOP_LIMIT = 50;

    private RecyclerView rvLeaderboard;
    private LeaderboardAdapter adapter;
    private List<AppUser> userList;

    private Button btnCity, btnDistrict;
    private CardView cardMyRank;
    private TextView tvMyRank, tvEmpty;
    private ProgressBar progressBar;

    private SharedPrefsManager prefsManager;
    private FirebaseDataManager dataManager;

    private boolean districtMode = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_leaderboard, container, false);

        prefsManager = new SharedPrefsManager(requireContext());
        dataManager = new FirebaseDataManager();

        initViews(view);
        updateFilterButtons();
        // Данные загружает onResume(), чтобы не грузить их дважды

        return view;
    }

    private void initViews(View view) {
        rvLeaderboard = view.findViewById(R.id.rv_leaderboard);
        btnCity = view.findViewById(R.id.btn_filter_city);
        btnDistrict = view.findViewById(R.id.btn_filter_district);
        cardMyRank = view.findViewById(R.id.card_my_rank);
        tvMyRank = view.findViewById(R.id.tv_my_rank);
        tvEmpty = view.findViewById(R.id.tv_empty);
        progressBar = view.findViewById(R.id.progress_bar);

        rvLeaderboard.setLayoutManager(new LinearLayoutManager(requireContext()));
        userList = new ArrayList<>();
        adapter = new LeaderboardAdapter(requireContext(), userList, prefsManager.getFirebaseUid());
        rvLeaderboard.setAdapter(adapter);

        btnCity.setOnClickListener(v -> {
            if (districtMode) {
                districtMode = false;
                updateFilterButtons();
                loadLeaderboardData();
            }
        });

        btnDistrict.setOnClickListener(v -> {
            if (prefsManager.getDistrict().isEmpty()) {
                Toast.makeText(requireContext(),
                        "Район не указан в профиле. Выйдите и войдите снова или обновите профиль",
                        Toast.LENGTH_LONG).show();
                return;
            }
            if (!districtMode) {
                districtMode = true;
                updateFilterButtons();
                loadLeaderboardData();
            }
        });
    }

    private void updateFilterButtons() {
        styleFilterButton(btnCity, !districtMode);
        styleFilterButton(btnDistrict, districtMode);
    }

    private void styleFilterButton(Button button, boolean selected) {
        int primary = requireContext().getColor(R.color.primary);
        button.setBackgroundTintList(ColorStateList.valueOf(selected ? primary : Color.WHITE));
        button.setTextColor(selected ? Color.WHITE : primary);
    }

    private void loadLeaderboardData() {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);

        FirebaseDataManager.ListCallback<AppUser> callback = new FirebaseDataManager.ListCallback<AppUser>() {
            @Override
            public void onSuccess(List<AppUser> dataList) {
                if (!isAdded()) return; // экран уже закрыт
                progressBar.setVisibility(View.GONE);

                userList.clear();
                userList.addAll(dataList);
                adapter.notifyDataSetChanged();

                tvEmpty.setVisibility(userList.isEmpty() ? View.VISIBLE : View.GONE);
                updateMyRank();
            }

            @Override
            public void onError(String error) {
                if (!isAdded()) return;
                progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(),
                        "Не удалось загрузить рейтинг: " + error,
                        Toast.LENGTH_SHORT).show();
            }
        };

        if (districtMode) {
            dataManager.getTopUsersByDistrict(prefsManager.getDistrict(), TOP_LIMIT, callback);
        } else {
            dataManager.getTopUsers(TOP_LIMIT, callback);
        }
    }

    /** Показываем место текущего пользователя (админа в рейтинге нет). */
    private void updateMyRank() {
        if (prefsManager.isAdmin()) {
            cardMyRank.setVisibility(View.GONE);
            return;
        }

        String uid = prefsManager.getFirebaseUid();
        int rank = -1;
        for (int i = 0; i < userList.size(); i++) {
            if (uid.equals(userList.get(i).getUid())) {
                rank = i + 1;
                break;
            }
        }

        String scope = districtMode ? "в вашем районе" : "в Бишкеке";
        if (rank > 0) {
            tvMyRank.setText("Ваше место " + scope + ": " + rank + " из " + userList.size()
                    + " · " + userList.get(rank - 1).getPoints() + " баллов");
        } else {
            tvMyRank.setText("Вы пока вне топ-" + TOP_LIMIT + " " + scope
                    + " · " + prefsManager.getStudentPoints() + " баллов");
        }
        cardMyRank.setVisibility(View.VISIBLE);
    }

    @Override
    public void onResume() {
        super.onResume();
        // Баллы могли измениться после игр
        if (userList != null) {
            loadLeaderboardData();
        }
    }
}