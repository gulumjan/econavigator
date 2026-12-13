package com.example.econavigator.utils;

/**
 * Firebase Configuration
 * Centralized configuration for Firebase services
 */
public class FirebaseConfig {

    /**
     * Firebase Realtime Database URL
     * This is your database instance URL from Firebase Console
     */
    public static final String DATABASE_URL = "https://inst-81b86-default-rtdb.europe-west1.firebasedatabase.app/";

    /**
     * Database node names
     */
    public static final String NODE_USERS = "users";
    /** Старое название узла (до перехода на открытую регистрацию). Нужно только для переноса данных. */
    public static final String NODE_LEGACY_STUDENTS = "students";
    public static final String NODE_LEADERBOARD = "leaderboard";
    public static final String NODE_ACHIEVEMENTS = "achievements";
    public static final String NODE_MISSIONS = "missions";
    public static final String NODE_GAME_RESULTS = "game_results";

    /**
     * Публичные профили: то, что видят все авторизованные пользователи
     * (имя, первая буква фамилии, район, баллы, уровень). Адрес и возраст сюда НЕ попадают.
     */
    public static final String NODE_PUBLIC_PROFILES = "publicProfiles";

    /**
     * Город и районы Бишкека (рейтинг строится по городу, статистика по районам)
     */
    public static final String CITY_BISHKEK = "Бишкек";
    /**
     * Допустимый возраст при регистрации. Те же границы заданы в правилах базы (database.rules.json).
     * Минимальный возраст регистрации — решение по политике приложения: если поменяете,
     * поменяйте и в правилах.
     */
    public static final int MIN_AGE = 5;
    public static final int MAX_AGE = 120;

    public static final String[] DISTRICTS_BISHKEK = {
            "Первомайский",
            "Ленинский",
            "Октябрьский",
            "Свердловский"
    };

    /**
     * Роли: обычный пользователь и администратор
     */
    public static final String ROLE_USER = "user";
    /** Старое значение роли (до переименования). Считается обычным пользователем. */
    public static final String ROLE_LEGACY_STUDENT = "student";
    public static final String ROLE_ADMIN = "admin";
}