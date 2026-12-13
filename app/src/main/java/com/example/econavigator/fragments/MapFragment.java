package com.example.econavigator.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.econavigator.R;

public class MapFragment extends Fragment {

    private Button btnOpenInMaps;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_map, container, false);

        btnOpenInMaps = view.findViewById(R.id.btn_open_in_maps);
        btnOpenInMaps.setOnClickListener(v -> openInExternalMaps());

        return view;
    }


    private void openInExternalMaps() {
        // Открываем Бишкек во внешнем приложении карт
        Intent intent = new Intent(Intent.ACTION_VIEW,
                Uri.parse("geo:0,0?q=" + Uri.encode("Бишкек")));

        // Проверяем, есть ли приложения для открытия карт
        if (intent.resolveActivity(requireActivity().getPackageManager()) != null) {
            startActivity(intent);
        } else {
            // Если нет - открываем в браузере
            Intent browserIntent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode("Бишкек")));
            startActivity(browserIntent);
        }
    }
}