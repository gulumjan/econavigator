package com.example.econavigator.models;

import com.google.firebase.database.Exclude;
import com.google.firebase.database.IgnoreExtraProperties;

import java.util.HashMap;
import java.util.Map;

@IgnoreExtraProperties
public class AppUser {
    public String uid;
    public String email;
    public String name;
    public String className;
    public int points;
    public int level;
    public String avatarUrl;
    public long lastLoginDate;
    public long registrationDate;
    public String role; // "user" или "admin"

    // ----- Новые поля профиля (приватные: видит только сам пользователь и админ) -----
    public String surname;      // фамилия
    public int age;             // возраст
    public String city;         // город (пока только Бишкек)
    public String district;     // район города (публичное поле, попадает в рейтинг)
    public String address;      // улица и дом (ПРИВАТНОЕ)
    public boolean profileComplete; // заполнены ли фамилия, возраст, район, адрес

    public AppUser() {
        // Default constructor required for Firebase
    }

    public AppUser(String uid, String email, String name, String className, String role) {
        this.uid = uid;
        this.email = email;
        this.name = name;
        this.className = className;
        this.points = 0;
        this.level = 1;
        this.registrationDate = System.currentTimeMillis();
        this.role = role;
    }

    // Getters and Setters
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }

    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }

    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public long getLastLoginDate() { return lastLoginDate; }
    public void setLastLoginDate(long lastLoginDate) { this.lastLoginDate = lastLoginDate; }

    public long getRegistrationDate() { return registrationDate; }
    public void setRegistrationDate(long registrationDate) { this.registrationDate = registrationDate; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getSurname() { return surname; }
    public void setSurname(String surname) { this.surname = surname; }

    public int getAge() { return age; }
    public void setAge(int age) { this.age = age; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public boolean isProfileComplete() { return profileComplete; }
    public void setProfileComplete(boolean profileComplete) { this.profileComplete = profileComplete; }

    /**
     * Полное имя для самого пользователя: "Айгуль Касымова".
     */
    @Exclude
    public String getFullName() {
        String n = (name == null) ? "" : name.trim();
        if (surname != null && !surname.trim().isEmpty()) {
            n += " " + surname.trim();
        }
        return n;
    }

    /**
     * Подпись места в профиле: "Первомайский район" (или старый класс у прежних пользователей).
     */
    @Exclude
    public String getPlaceLabel() {
        if (district != null && !district.isEmpty()) {
            return district + " район";
        }
        return className != null ? className : "";
    }

    /**
     * Имя для рейтинга: "Айгуль К." (имя и первая буква фамилии).
     * Полную фамилию другим пользователям не показываем.
     */
    @Exclude
    public String getPublicDisplayName() {
        String base = (name == null || name.trim().isEmpty()) ? "Участник" : name.trim();
        if (surname != null && !surname.trim().isEmpty()) {
            base += " " + surname.trim().substring(0, 1).toUpperCase() + ".";
        }
        return base;
    }

    /**
     * Данные для узла publicProfiles/{uid}. Ничего приватного сюда не кладём.
     */
    @Exclude
    public Map<String, Object> toPublicProfileMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("displayName", getPublicDisplayName());
        map.put("points", points);
        // Уровень считаем от баллов, чтобы он всегда совпадал с правилами базы
        int computedLevel;
        if (points >= 1000) computedLevel = 5;
        else if (points >= 600) computedLevel = 4;
        else if (points >= 300) computedLevel = 3;
        else if (points >= 100) computedLevel = 2;
        else computedLevel = 1;
        map.put("level", computedLevel);
        map.put("city", (city == null || city.isEmpty()) ? "Бишкек" : city);
        if (district != null && !district.isEmpty()) {
            map.put("district", district);
        }
        return map;
    }

    // Helper method
    public void addPoints(int points) {
        this.points += points;
        updateLevel();
    }

    private void updateLevel() {
        if (points >= 1000) level = 5;
        else if (points >= 600) level = 4;
        else if (points >= 300) level = 3;
        else if (points >= 100) level = 2;
        else level = 1;
    }

    @Exclude
    public String getLevelTitle() {
        switch (level) {
            case 5: return "⭐ Эко-герой";
            case 4: return "🌳 Эко-воин";
            case 3: return "🍀 Защитник природы";
            case 2: return "🌿 Юный эколог";
            default: return "🌱 Новичок";
        }
    }

    @Exclude
    public boolean isAdmin() {
        return "admin".equals(role);
    }
}