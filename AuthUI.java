import java.awt.*;
import javax.swing.*;

public class AuthUI extends JFrame {
    private CardLayout cardLayout;
    private JPanel mainPanel;
    private static AuthService authService = new AuthService(); 
    private static final String[] SIGNUP_ROLES = new String[]{"Student", "Faculty"}; // Available roles for public signup

    public AuthUI() {
        setTitle("KALASALINGAM LOGIN UI");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(700, 450);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // ===== Sidebar =====
        JPanel sidebar = new JPanel();
        sidebar.setPreferredSize(new Dimension(200, 0));
        sidebar.setBackground(new Color(45, 45, 45));
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));

        JLabel welcomeLabel = new JLabel("Welcome", SwingConstants.CENTER);
        welcomeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        welcomeLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        welcomeLabel.setForeground(Color.WHITE);
        welcomeLabel.setBorder(BorderFactory.createEmptyBorder(40, 0, 30, 0));

        JButton loginNav = createNavButton("Log In");
        JButton signupNav = createNavButton("Register");

        sidebar.add(welcomeLabel);
        sidebar.add(loginNav);
        sidebar.add(Box.createVerticalStrut(20));
        sidebar.add(signupNav);

        // ===== Main Panel with CardLayout =====
        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);

        mainPanel.add(createLoginPanel(), "login");
        mainPanel.add(createSignupPanel(), "signup");

        loginNav.addActionListener(e -> cardLayout.show(mainPanel, "login"));
        signupNav.addActionListener(e -> cardLayout.show(mainPanel, "signup"));

        add(sidebar, BorderLayout.WEST);
        add(mainPanel, BorderLayout.CENTER);

        cardLayout.show(mainPanel, "login");
    }

    private JButton createNavButton(String text) {
        JButton button = new JButton(text);
        button.setMaximumSize(new Dimension(160, 40));
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setBackground(new Color(100, 149, 237));
        button.setForeground(Color.BLACK);
        button.setFocusPainted(false);
        return button;
    }

    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(30, 30, 30));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);

        JLabel titleLabel = new JLabel("KALASALINGAM LOGIN");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 20));
        titleLabel.setForeground(Color.RED);
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        panel.add(titleLabel, gbc);

        gbc.gridwidth = 1;
        gbc.gridy++;
        gbc.gridx = 0;
        JLabel emailLabel = new JLabel("Email:");
        emailLabel.setForeground(Color.WHITE);
        panel.add(emailLabel, gbc);

        gbc.gridx = 1;
        JTextField emailField = new JTextField(18);
        panel.add(emailField, gbc);

        gbc.gridy++;
        gbc.gridx = 0;
        JLabel passLabel = new JLabel("Password:");
        passLabel.setForeground(Color.WHITE);
        panel.add(passLabel, gbc);

        gbc.gridx = 1;
        JPasswordField passField = new JPasswordField(18);
        panel.add(passField, gbc);

        gbc.gridy++;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        JButton loginBtn = new JButton("Log In");
        panel.add(loginBtn, gbc);

        passField.addActionListener(e -> loginBtn.doClick());

        loginBtn.addActionListener(e -> {
            String email = emailField.getText().trim();
            String password = new String(passField.getPassword());

            if (authService.login(email, password)) {
                
                JOptionPane.showMessageDialog(this,
                            "✅ Login successful! Welcome " + email,
                            "Success",
                            JOptionPane.INFORMATION_MESSAGE);
                
                new CMSDashboard(AuthService.getUsers(), AuthService.isAdmin(email)).setVisible(true); 
                
                dispose();
                
            } else {
                JOptionPane.showMessageDialog(this,
                            "❌ Invalid email or password!",
                            "Login Failed",
                            JOptionPane.ERROR_MESSAGE);
                passField.setText("");
            }
        });

        return panel;
    }

    private JPanel createSignupPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(255, 255, 255));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);

        JLabel titleLabel = new JLabel("Sign Up");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 20));
        titleLabel.setForeground(new Color(0, 0, 0));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        panel.add(titleLabel, gbc);

        gbc.gridwidth = 1;
        
        // Name Field
        gbc.gridy++;
        gbc.gridx = 0;
        panel.add(new JLabel("Name:"), gbc);
        gbc.gridx = 1;
        JTextField nameField = new JTextField(18);
        panel.add(nameField, gbc);
        
        // Role Selection (NEW)
        gbc.gridy++;
        gbc.gridx = 0;
        panel.add(new JLabel("Role:"), gbc);
        gbc.gridx = 1;
        JComboBox<String> roleBox = new JComboBox<>(SIGNUP_ROLES);
        panel.add(roleBox, gbc);

        gbc.gridy++;
        gbc.gridx = 0;
        panel.add(new JLabel("Email:"), gbc);
        gbc.gridx = 1;
        JTextField emailField = new JTextField(18);
        panel.add(emailField, gbc);

        gbc.gridy++;
        gbc.gridx = 0;
        panel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        JPasswordField passField = new JPasswordField(18);
        panel.add(passField, gbc);

        gbc.gridy++;
        gbc.gridx = 0;
        panel.add(new JLabel("Confirm Password:"), gbc);
        gbc.gridx = 1;
        JPasswordField confirmField = new JPasswordField(18);
        panel.add(confirmField, gbc);

        gbc.gridy++;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        JButton signupBtn = new JButton("Create Account");
        panel.add(signupBtn, gbc);

        signupBtn.addActionListener(e -> {
            String name = nameField.getText().trim();
            String email = emailField.getText().trim();
            String pass = new String(passField.getPassword());
            String confirm = new String(confirmField.getPassword());
            String role = (String) roleBox.getSelectedItem(); // Get selected role

            if (name.isEmpty() || email.isEmpty() || pass.isEmpty()) {
                JOptionPane.showMessageDialog(this, "⚠️ Please fill all fields!", "Error", JOptionPane.ERROR_MESSAGE);
            } else if (!email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
                JOptionPane.showMessageDialog(this, "❌ Invalid email format!", "Error", JOptionPane.ERROR_MESSAGE);
            } else if (!pass.equals(confirm)) {
                JOptionPane.showMessageDialog(this, "❌ Passwords do not match!", "Error", JOptionPane.ERROR_MESSAGE);
            } else if (authService.signup(email, name, pass, role)) { // Pass name and role
                JOptionPane.showMessageDialog(this,
                            "✅ Signup successful for " + name + ".\nYour role is set to " + role + ".",
                            "Success",
                            JOptionPane.INFORMATION_MESSAGE);
                nameField.setText("");
                emailField.setText("");
                passField.setText("");
                confirmField.setText("");
                cardLayout.show(mainPanel, "login"); 
            } else {
                JOptionPane.showMessageDialog(this, "⚠️ User already exists!", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        return panel;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AuthUI().setVisible(true));
    }
}