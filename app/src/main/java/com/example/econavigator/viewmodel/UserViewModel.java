package com.example.econavigator.viewmodel;

import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.econavigator.models.AppUser;
import com.example.econavigator.firebase.FirebaseDataManager;

import java.util.List;

/**
 * ViewModel для управления данными студентов
 */
public class UserViewModel extends AndroidViewModel {

    private FirebaseDataManager dataManager;
    private MutableLiveData<AppUser> currentStudent;
    private MutableLiveData<List<AppUser>> topStudents;
    private MutableLiveData<String> errorMessage;

    public UserViewModel(Application application) {
        super(application);
        dataManager = new FirebaseDataManager();
        currentStudent = new MutableLiveData<>();
        topStudents = new MutableLiveData<>();
        errorMessage = new MutableLiveData<>();
    }

    // ==================== GETTERS ====================

    public LiveData<AppUser> getCurrentUser() {
        return currentStudent;
    }

    public LiveData<List<AppUser>> getTopUsers() {
        return topStudents;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    // ==================== OPERATIONS ====================

    /**
     * Загрузить данные студента
     */
    public void loadUser(String uid) {
        dataManager.getUser(uid, new FirebaseDataManager.DataCallback<AppUser>() {
            @Override
            public void onSuccess(AppUser student) {
                currentStudent.postValue(student);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    /**
     * Загрузить топ студентов
     */
    public void loadTopUsers(int limit) {
        dataManager.getTopUsers(limit, new FirebaseDataManager.ListCallback<AppUser>() {
            @Override
            public void onSuccess(List<AppUser> dataList) {
                topStudents.postValue(dataList);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    /**
     * Обновить баллы студента
     */
    public void updatePoints(String uid, int pointsToAdd) {
        dataManager.updateUserPoints(uid, pointsToAdd, new FirebaseDataManager.DataCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean success) {
                // Перезагружаем данные студента
                loadUser(uid);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }
}