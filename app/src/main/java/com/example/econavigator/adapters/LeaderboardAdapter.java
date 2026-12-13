package com.example.econavigator.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;
import com.example.econavigator.R;
import com.example.econavigator.models.AppUser;

import java.util.List;

public class LeaderboardAdapter extends RecyclerView.Adapter<LeaderboardAdapter.ViewHolder> {

    private Context context;
    private List<AppUser> studentList;
    private String currentUid; // чтобы подсветить строку самого пользователя

    public LeaderboardAdapter(Context context, List<AppUser> studentList) {
        this(context, studentList, null);
    }

    public LeaderboardAdapter(Context context, List<AppUser> studentList, String currentUid) {
        this.context = context;
        this.studentList = studentList;
        this.currentUid = currentUid;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_leaderboard, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppUser student = studentList.get(position);

        // Медали для первой тройки
        if (position == 0) holder.tvPosition.setText("🥇");
        else if (position == 1) holder.tvPosition.setText("🥈");
        else if (position == 2) holder.tvPosition.setText("🥉");
        else holder.tvPosition.setText(String.valueOf(position + 1));

        boolean isMe = currentUid != null && !currentUid.isEmpty()
                && currentUid.equals(student.getUid());
        holder.tvName.setText(isMe ? student.getName() + " (вы)" : student.getName());
        holder.card.setCardBackgroundColor(context.getResources().getColor(
                isMe ? R.color.primary_light : R.color.surface, context.getTheme()));

        String place = student.getPlaceLabel();
        holder.tvClass.setText(place.isEmpty() ? "Бишкек" : place);
        holder.tvPoints.setText(student.getPoints() + " баллов");
        holder.tvLevel.setText(student.getLevelTitle());
    }

    @Override
    public int getItemCount() {
        return studentList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        CardView card;
        TextView tvPosition, tvName, tvClass, tvPoints, tvLevel;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = (CardView) itemView;
            tvPosition = itemView.findViewById(R.id.tv_position);
            tvName = itemView.findViewById(R.id.tv_name);
            tvClass = itemView.findViewById(R.id.tv_class);
            tvPoints = itemView.findViewById(R.id.tv_points);
            tvLevel = itemView.findViewById(R.id.tv_level);
        }
    }
}