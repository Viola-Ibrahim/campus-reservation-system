package main.java.com.campus.accounts;

import java.util.HashSet;
import java.util.Set;

public class User {

    private final String id;
    private final String name;
    private final String password;
    private final Role role;
    private final Set<String> trainings = new HashSet<>();

    public User(String id, String name, String password, Role role) {
        this.id = id;
        this.name = name;
        this.password = password;
        this.role = role;
    }

    public String getId()   { return id; }
    public String getName() { return name; }
    public Role getRole()   { return role; }

    public boolean checkPassword(String input) {
        return password.equals(input);
    }

    public void addTraining(String training) {
        trainings.add(training);
    }

    public boolean hasTraining(String training) {
        return trainings.contains(training);
    }

    @Override
    public String toString() {
        return name + " (" + role + ")";
    }
}