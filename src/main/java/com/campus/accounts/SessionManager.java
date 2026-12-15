package main.java.com.campus.accounts;

import java.util.HashMap;
import java.util.Map;

public class SessionManager {

    private static SessionManager instance;

    private final Map<String, User> users = new HashMap<>();
    private User currentUser;

    private SessionManager() {
        
        User student = new User("s1", "Ahmed", "1234", Role.STUDENT);
        User ta      = new User("t1", "Sara", "1234", Role.TA);
        User faculty = new User("f1", "Dr. Omar", "1234", Role.FACULTY);
        User staff   = new User("st1", "Mona", "1234", Role.STAFF);
        User admin   = new User("a1", "Admin", "admin", Role.ADMIN);

        faculty.addTraining("LAB_SAFETY");
        admin.addTraining("LAB_SAFETY");

        for (User u : new User[]{student, ta, faculty, staff, admin}) {
            users.put(u.getId(), u);
        }
    }

    public static SessionManager getInstance() {
        if (instance == null) {
            instance = new SessionManager();
        }
        return instance;
    }

    public boolean login(String id, String password) {
        User user = users.get(id);
        if (user != null && user.checkPassword(password)) {
            currentUser = user;
            return true;
        }
        return false;
    }

    public void logout() {
        currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }
}