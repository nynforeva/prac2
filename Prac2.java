import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

class User {
    private String name;
    private String email;
    private String role;
    private LocalDateTime registrationDate;
    private LocalDateTime lastLogin;
    private boolean isActive;
    private String department;
    private String phoneNumber;
    private List<String> permissions;

    public User(String name, String email, String role, String department, String phoneNumber) {
        this.name = name;
        this.email = email;
        this.role = role;
        this.department = department;
        this.phoneNumber = phoneNumber;
        this.registrationDate = LocalDateTime.now();
        this.lastLogin = null;
        this.isActive = true;
        this.permissions = new ArrayList<>();
        initializeDefaultPermissions();
    }

    private void initializeDefaultPermissions() {
        if ("Admin".equals(role)) {
            permissions.add("CREATE");
            permissions.add("READ");
            permissions.add("UPDATE");
            permissions.add("DELETE");
        } else if ("Manager".equals(role)) {
            permissions.add("READ");
            permissions.add("UPDATE");
        } else {
            permissions.add("READ");
        }
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
        initializeDefaultPermissions();
    }

    public LocalDateTime getRegistrationDate() {
        return registrationDate;
    }

    public LocalDateTime getLastLogin() {
        return lastLogin;
    }

    public void setLastLogin(LocalDateTime lastLogin) {
        this.lastLogin = lastLogin;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        this.isActive = active;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public List<String> getPermissions() {
        return new ArrayList<>(permissions);
    }

    public void addPermission(String permission) {
        if (!permissions.contains(permission)) {
            permissions.add(permission);
        }
    }

    public void removePermission(String permission) {
        permissions.remove(permission);
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission.toUpperCase());
    }

    @Override
    public String toString() {
        return "User{name='" + name + "', email='" + email + "', role='" + role + 
               "', department='" + department + "', active=" + isActive + 
               ", registrationDate=" + registrationDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "}";
    }
}

class UserManager {
    private List<User> users;
    private final Map<String, Integer> loginAttempts = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> lockoutTimes = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<String> auditLog = new ArrayList<>();

    public UserManager() {
        this.users = new ArrayList<>();
    }

    public void addUser(User user) {
        users.add(user);
        logAudit("User added: " + user.getEmail());
    }

    public void removeUser(String email) {
        users.removeIf(user -> user.getEmail().equals(email));
        loginAttempts.remove(email);
        lockoutTimes.remove(email);
        logAudit("User removed: " + email);
    }

    public void updateUser(String email, String newName, String newRole) {
        for (User user : users) {
            if (user.getEmail().equals(email)) {
                user.setName(newName);
                user.setRole(newRole);
                logAudit("User updated: " + email);
                break;
            }
        }
    }

    public User findUserByEmail(String email) {
        return users.stream()
                   .filter(user -> user.getEmail().equals(email))
                   .findFirst()
                   .orElse(null);
    }

    public List<User> findUsersByRole(String role) {
        return users.stream()
                   .filter(user -> user.getRole().equalsIgnoreCase(role))
                   .collect(Collectors.toList());
    }

    public List<User> findUsersByDepartment(String department) {
        return users.stream()
                   .filter(user -> user.getDepartment().equalsIgnoreCase(department))
                   .collect(Collectors.toList());
    }

    public List<User> findActiveUsers() {
        return users.stream()
                   .filter(User::isActive)
                   .collect(Collectors.toList());
    }

    public List<User> findInactiveUsers() {
        return users.stream()
                   .filter(user -> !user.isActive())
                   .collect(Collectors.toList());
    }

    public boolean authenticateUser(String email, String password) {
        if (isUserLocked(email)) {
            logAudit("Authentication failed - user locked: " + email);
            return false;
        }

        User user = findUserByEmail(email);
        if (user != null) {
            int attempts = loginAttempts.getOrDefault(email, 0);
            if (attempts >= 3) {
                lockUser(email);
                logAudit("User locked due to failed attempts: " + email);
                return false;
            }

            // Simulate password check
            if (isValidPassword(password)) {
                user.setLastLogin(LocalDateTime.now());
                loginAttempts.remove(email);
                logAudit("User authenticated: " + email);
                return true;
            } else {
                loginAttempts.put(email, attempts + 1);
                logAudit("Authentication failed: " + email);
                return false;
            }
        }
        return false;
    }

    private boolean isValidPassword(String password) {
        return password != null && password.length() >= 6;
    }

    private boolean isUserLocked(String email) {
        LocalDateTime lockoutTime = lockoutTimes.get(email);
        if (lockoutTime != null) {
            long minutesSinceLockout = java.time.temporal.ChronoUnit.MINUTES.between(lockoutTime, LocalDateTime.now());
            if (minutesSinceLockout < 15) {
                return true;
            } else {
                lockoutTimes.remove(email);
                loginAttempts.remove(email);
            }
        }
        return false;
    }

    private void lockUser(String email) {
        lockoutTimes.put(email, LocalDateTime.now());
    }

    public void resetUserLockout(String email) {
        lockoutTimes.remove(email);
        loginAttempts.remove(email);
    }

    public List<User> searchUsers(Predicate<User> predicate) {
        return users.stream()
                   .filter(predicate)
                   .collect(Collectors.toList());
    }

    public void deactivateUser(String email) {
        User user = findUserByEmail(email);
        if (user != null) {
            user.setActive(false);
            logAudit("User deactivated: " + email);
        }
    }

    public void activateUser(String email) {
        User user = findUserByEmail(email);
        if (user != null) {
            user.setActive(true);
            logAudit("User activated: " + email);
        }
    }

    private void logAudit(String message) {
        String auditEntry = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + " - " + message;
        auditLog.add(auditEntry);
    }

    public List<String> getAuditLog() {
        return new ArrayList<>(auditLog);
    }

    public int getUserCountByRole(String role) {
        return (int) users.stream()
                         .filter(user -> user.getRole().equalsIgnoreCase(role))
                         .count();
    }

    public double getAverageUserAge() {
        if (users.isEmpty()) return 0.0;
        
        long totalDays = users.stream()
                             .mapToLong(user -> java.time.temporal.ChronoUnit.DAYS.between(user.getRegistrationDate(), LocalDateTime.now()))
                             .sum();
        
        return (double) totalDays / users.size() / 365.25;
    }

    public void assignPermission(String email, String permission) {
        User user = findUserByEmail(email);
        if (user != null) {
            user.addPermission(permission);
            logAudit("Permission " + permission + " assigned to user: " + email);
        }
    }

    public List<User> getUsers() {
        return new ArrayList<>(users);
    }

    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
        }
    }
}

class UserValidator {
    public static boolean isValidEmail(String email) {
        return email != null && email.contains("@") && email.contains(".");
    }

    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= 8 && 
               password.matches(".*[A-Z].*") && 
               password.matches(".*[a-z].*") && 
               password.matches(".*\\d.*");
    }

    public static boolean isValidPhoneNumber(String phone) {
        return phone != null && phone.matches("\\+?\\d{10,15}");
    }
}

class Prac2 {
    public static void main(String[] args) {
        UserManager manager = new UserManager();

        User user1 = new User("ДУРАЧЬЕВ Мадияр", "sosiska@pobeda.com", "User", "IT", "+77071234567");
        User admin1 = new User("Женис", "zhenis@zhenis.com", "Admin", "Management", "+77077654321");

        manager.addUser(user1);
        manager.addUser(admin1);

        System.out.println("Пользователи:");
        for (User user : manager.getUsers()) {
            System.out.println(user);
        }

        manager.updateUser("sosiska@pobeda.com", "Серкебаев Мадияр", "Admin");

        System.out.println("\nПосле обновления:");
        for (User user : manager.getUsers()) {
            System.out.println(user);
        }

        manager.removeUser("sosiska@pobeda.com");

        System.out.println("\nПосле удаления:");
        for (User user : manager.getUsers()) {
            System.out.println(user);
        }

        System.out.println("\nАудит лог:");
        for (String logEntry : manager.getAuditLog()) {
            System.out.println(logEntry);
        }

        manager.shutdown();
    }
}