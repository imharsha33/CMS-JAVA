import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HashSet;

public class AuthService {
    private static HashMap<String, String> users = new HashMap<>(); // Stores: {Email -> "HashedPassword||Name||Role"}
    public static HashSet<String> adminEmails = new HashSet<>();
    private static final String FILE_PATH = "users.txt";
    private static final String ADMIN_FILE = "admins.txt"; 

    static {
        loadUsers();
        loadAdminList();
        
        String adminEmail = "admin@university.com";
        String adminData = AuthService.hashPassword("123456") + "||Admin User||Admin";
        
        if (!users.containsKey(adminEmail) || !users.get(adminEmail).contains("||")) {
            users.put(adminEmail, adminData);
            adminEmails.add(adminEmail);
            saveUsers();
            saveAdminList();
        } else if (!adminEmails.contains(adminEmail)) {
            adminEmails.add(adminEmail);
            saveAdminList();
        }
    }

    public static HashMap<String, String> getUsers() {
        return users;
    }

    public static boolean isAdmin(String email) {
        return adminEmails.contains(email);
    }
    
    public static boolean isStudent(String email) {
        String userData = users.get(email);
        return userData != null && userData.endsWith("||Student");
    }

    public static boolean login(String email, String password) {
        if (!users.containsKey(email)) return false;
        
        String[] parts = users.get(email).split("\\|\\|");
        String storedHash = parts[0];
        
        return storedHash.equals(hashPassword(password));
    }

    // UPDATED SIGNATURE: Accepts name and role for detailed user creation
    public static boolean signup(String email, String name, String password, String role) {
        if (users.containsKey(email)) return false;
        
        String userData = hashPassword(password) + "||" + name + "||" + role;
        users.put(email, userData);
        
        if (role.equals("Admin")) {
            adminEmails.add(email);
            saveAdminList();
        }
        
        saveUsers();
        return true;
    }
    
    // REMOVED old single-parameter signup to force use of the detailed version, preventing errors.
    // However, keeping the minimal version needed for general compatibility (if used elsewhere).
    public static boolean signup(String email, String password) {
        // Default role and name for public signups if name/role are not provided
        return signup(email, "New User", password, "Student"); 
    }

    public static String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    public static void saveUsers() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(FILE_PATH))) {
            for (var entry : users.entrySet()) {
                String data = entry.getValue();
                if (!data.contains("||")) {
                    data += "||Unknown User||General User"; 
                }
                pw.println(entry.getKey() + "," + data);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void saveAdminList() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(ADMIN_FILE))) {
            for (String email : adminEmails) {
                pw.println(email);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    public static void loadAdminList() {
        adminEmails.clear();
        File file = new File(ADMIN_FILE);
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                adminEmails.add(line.trim());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void loadUsers() {
        File file = new File(FILE_PATH);
        if (!file.exists()) return;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",", 2);
                if (parts.length == 2) {
                    String email = parts[0];
                    String data = parts[1];
                    
                    if (!data.contains("||")) {
                        data += "||Unknown User||General User"; 
                    }
                    users.put(email, data);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}