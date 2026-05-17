import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.*;

// =================================================================
// Supporting Interfaces and Classes (Moved for Compilation)
// =================================================================

interface StatProvider { String getStat(); }

class ButtonRenderer extends JButton implements TableCellRenderer {
    private String buttonText;
    ButtonRenderer(String text) {
        this.buttonText = text;
        setOpaque(true);
        setText(text);
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value,
                                                   boolean isSelected, boolean hasFocus, int row, int column) {
        // Hides button visually if column is not editable
        if (column == 8 && !table.isCellEditable(row, column)) {
            return new JPanel();
        }
        setText(buttonText);
        return this;
    }
}

// NOTE: ButtonEditor must be defined within CMSDashboard to access instance variables like openPaths, 
// OR it must be converted to an inner class. Keeping the functional structure.

// =================================================================
// CMSDASHBOARD CLASS
// =================================================================

public class CMSDashboard extends JFrame {
    private CardLayout cardLayout;
    private JPanel mainPanel;
    private HashMap<String, String> users;
    private boolean isAdmin; 

    // Stats
    private int totalEvents = 0;
    private int totalFiles = 0;

    // Data
    private final List<String[]> events = new ArrayList<>();
    private final List<String[]> clubs = new ArrayList<>(); 
    private static final String EVENTS_FILE = "events.txt";
    private static final String CLUBS_FILE = "clubs.txt"; 
    private static final String UPLOAD_DIR = "uploads";
    private static final String DOWNLOAD_CONFIG_FILE = "download_config.txt"; 
    private static String customDownloadPath = new File(System.getProperty("user.home"), "Desktop/CMS_Downloads").getAbsolutePath(); 

    private static final String[] DEPARTMENTS = new String[]{"Select Department", "CSE", "IT", "ECE", "MECH", "CIVIL", "MBA"};
    private static final String[] NEW_USER_ROLES = new String[]{"Student", "Faculty"}; 
    private static final String[] ALL_ROLES = new String[]{"Student", "Faculty", "Admin", "General User"}; // For Edit Dialog

    // Theme
    private boolean darkMode = false;
    private final Color lightBg = new Color(245, 245, 245);
    private final Color darkBg = new Color(45, 45, 45);
    private final Color accentColor = new Color(0, 150, 255); 
    private final Color SIDEBAR_BG = new Color(34, 40, 49); 
    private final Color BUTTON_NORMAL_BG = new Color(48, 56, 65); 

    // Panels (kept once)
    private JPanel dashboardPanel, usersPanel, contentPanel, searchPanel, settingsPanel;

    // Table models
    private DefaultTableModel userTableModel, eventTableModel, searchTableModel;

    // Sidebar buttons
    private JButton dashboardBtn, usersBtn, contentBtn, searchBtn, settingsBtn, logoutBtn;
    
    // Custom Inner Class for Button Editor (Required for access to openPaths)
    class ButtonEditor extends AbstractCellEditor implements TableCellEditor, ActionListener {
        private final JButton button = new JButton();
        private final JTable table;
        private final int fileColumnIndex;
        private final String mode;
        private int editingRow = -1;

        ButtonEditor(JTable table, int fileColumnIndex, String mode) {
            this.table = table;
            this.fileColumnIndex = fileColumnIndex;
            this.mode = mode;
            button.setOpaque(true);
            button.setText(mode);
            button.addActionListener(this);
        }

        @Override
        public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
            if (!table.isCellEditable(row, column)) {
                return null;
            }
            button.setText(mode);
            editingRow = row;
            return button;
        }

        @Override
        public Object getCellEditorValue() {
            return button.getText();
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            int viewRow = editingRow;
            int modelRow = table.convertRowIndexToModel(viewRow);
            TableModel model = table.getModel();
            if (modelRow >= 0 && modelRow < model.getRowCount()) {
                Object obj = model.getValueAt(modelRow, fileColumnIndex);
                String filePaths = obj == null ? "" : obj.toString();
                
                openPaths(filePaths, table, mode); 
            }
            fireEditingStopped();
        }
    }


    public CMSDashboard(HashMap<String, String> users, boolean isAdmin) {
        this.users = users;
        this.isAdmin = isAdmin; 

        setTitle("KALASALINGAM CMS - " + (isAdmin ? "ADMIN" : "USER"));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1050, 700); 
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        File dir = new File(UPLOAD_DIR);
        if (!dir.exists()) dir.mkdir();

        loadClubs();
        loadEvents(); 
        loadDownloadConfig(); 
        
        AuthService.loadAdminList();

        // ===== Sidebar (FIXED) =====
        JPanel sidebar = new JPanel();
        sidebar.setPreferredSize(new Dimension(220, 0)); 
        sidebar.setBackground(SIDEBAR_BG);
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("📚 CMS Dashboard", SwingConstants.CENTER);
        title.setMaximumSize(new Dimension(Integer.MAX_VALUE, title.getPreferredSize().height));
        title.setAlignmentX(Component.CENTER_ALIGNMENT); 
        title.setFont(new Font("Segoe UI", Font.BOLD, 18)); 
        title.setForeground(Color.WHITE);
        title.setBorder(BorderFactory.createEmptyBorder(20, 0, 30, 0)); 

        dashboardBtn = createSidebarButton("📊 Dashboard");
        usersBtn = createSidebarButton("👥 Users");
        contentBtn = createSidebarButton("📝 Content");
        searchBtn = createSidebarButton("🔍 Search");
        settingsBtn = createSidebarButton("⚙ Settings");
        logoutBtn = createSidebarButton("🚪 Logout");
        
        sidebar.add(title);
        
        sidebar.add(dashboardBtn);
        sidebar.add(Box.createVerticalStrut(8)); 
        
        sidebar.add(usersBtn);
        sidebar.add(Box.createVerticalStrut(8));
        
        sidebar.add(contentBtn);
        sidebar.add(Box.createVerticalStrut(8));
        
        sidebar.add(searchBtn);
        sidebar.add(Box.createVerticalStrut(8));
        
        sidebar.add(settingsBtn);
        
        sidebar.add(Box.createVerticalGlue()); 
        sidebar.add(logoutBtn);
        sidebar.add(Box.createRigidArea(new Dimension(0, 20))); 

        // ===== Main (unchanged structure) =====
        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);

        dashboardPanel = createDashboardPanel();
        usersPanel = createUsersPanel(); 
        contentPanel = createContentPanel();
        searchPanel = createSearchPanel();
        settingsPanel = createSettingsPanel();

        mainPanel.add(dashboardPanel, "dashboard");
        mainPanel.add(usersPanel, "users");
        mainPanel.add(contentPanel, "content");
        mainPanel.add(searchPanel, "search");
        mainPanel.add(settingsPanel, "settings");

        // Sidebar actions
        dashboardBtn.addActionListener(e -> switchPanel("dashboard", dashboardBtn));
        usersBtn.addActionListener(e -> switchPanel("users", usersBtn));
        contentBtn.addActionListener(e -> switchPanel("content", contentBtn));
        searchBtn.addActionListener(e -> switchPanel("search", searchBtn));
        settingsBtn.addActionListener(e -> switchPanel("settings", settingsBtn));
        
        // Logout Connection
        logoutBtn.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(this, "Are you sure you want to logout?",
                    "Logout", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                dispose();
                new AuthUI().setVisible(true); 
            }
        });

        add(sidebar, BorderLayout.WEST);
        add(mainPanel, BorderLayout.CENTER);

        switchPanel("dashboard", dashboardBtn);
    }

    // --- Utility Methods (Sidebar/Highlighting) ---

    private JButton createSidebarButton(String text) {
        JButton button = new JButton(text);
        
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45)); 
        button.setAlignmentX(Component.CENTER_ALIGNMENT); 
        
        button.setBackground(BUTTON_NORMAL_BG); 
        button.setForeground(Color.LIGHT_GRAY);
        button.setFocusPainted(false);
        button.setBorderPainted(false); 
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.setHorizontalAlignment(SwingConstants.LEFT); 
        button.setBorder(BorderFactory.createEmptyBorder(10, 25, 10, 10)); 

        button.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent evt) {
                if (button.getBackground().equals(BUTTON_NORMAL_BG)) {
                    button.setBackground(BUTTON_NORMAL_BG.brighter());
                }
            }
            public void mouseExited(MouseEvent evt) {
                if (button.getBackground().equals(BUTTON_NORMAL_BG.brighter())) {
                    button.setBackground(BUTTON_NORMAL_BG);
                }
            }
        });
        return button;
    }

    private void highlightButton(JButton active) {
        JButton[] allButtons = new JButton[]{dashboardBtn, usersBtn, contentBtn, searchBtn, settingsBtn, logoutBtn};
        
        for (JButton btn : allButtons) {
            for (MouseListener ml : btn.getMouseListeners()) {
                if (ml.getClass().isAnonymousClass()) {
                    btn.removeMouseListener(ml);
                }
            }
            
            btn.setBackground(BUTTON_NORMAL_BG);
            btn.setForeground(Color.LIGHT_GRAY);
            btn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            
            btn.addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent evt) {
                    if (btn.getBackground().equals(BUTTON_NORMAL_BG)) {
                        btn.setBackground(BUTTON_NORMAL_BG.brighter());
                    }
                }
                public void mouseExited(MouseEvent evt) {
                    if (btn.getBackground().equals(BUTTON_NORMAL_BG.brighter())) {
                        btn.setBackground(BUTTON_NORMAL_BG);
                    }
                }
            });
        }
        
        if (active != null) {
            active.setBackground(accentColor); 
            active.setForeground(Color.BLACK); 
            active.setFont(new Font("Segoe UI", Font.BOLD, 14));
            
            active.addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent evt) { active.setBackground(accentColor.brighter()); }
                public void mouseExited(MouseEvent evt) { active.setBackground(accentColor); }
            });
        }
    }

    private void switchPanel(String name, JButton btn) {
        cardLayout.show(mainPanel, name);
        highlightButton(btn);
        recomputeStats();
        refreshStats();
    }

    // --- Panel Creation Methods ---
    private JPanel createDashboardPanel() {
        JPanel panel = new JPanel(new GridLayout(2, 2, 20, 20));
        panel.setBorder(BorderFactory.createEmptyBorder(30, 30, 30, 30));
        panel.setBackground(darkMode ? darkBg : lightBg);

        panel.add(createStatCard("👥 Total Users", () -> String.valueOf(users.size()), new Color(100, 149, 237)));
        panel.add(createStatCard("📊 Events Happened", () -> String.valueOf(totalEvents), new Color(255, 140, 0)));
        panel.add(createStatCard("📂 Files Uploaded", () -> String.valueOf(totalFiles), new Color(60, 179, 113)));
        panel.add(createStatCard("⚙ Theme", () -> darkMode ? "Dark" : "Light", new Color(220, 20, 60)));

        return panel;
    }

    private JPanel createStatCard(String title, StatProvider provider, Color bgColor) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(bgColor);
        card.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));

        JLabel valueLabel = new JLabel(provider.getStat());
        valueLabel.setForeground(Color.WHITE);
        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 26));
        valueLabel.setHorizontalAlignment(SwingConstants.RIGHT);

        card.add(titleLabel, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);

        card.putClientProperty("valueLabel", valueLabel);
        card.putClientProperty("provider", provider);

        return card;
    }

    // ---------- Users Panel (FIXED: Conditional visibility and data display) ----------
    private JPanel createUsersPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(darkMode ? darkBg : lightBg);

        // UPDATED: Title reflects the new columns
        JLabel label = new JLabel("👥 Manage Users", SwingConstants.CENTER);
        label.setFont(new Font("Segoe UI", Font.BOLD, 18));
        panel.add(label, BorderLayout.NORTH);

        // UPDATED: Added Name and Type/Role columns
        userTableModel = new DefaultTableModel(new String[]{"ID", "Email", "Name", "Role"}, 0);
        loadUsersIntoTable();
        JTable table = new JTable(userTableModel);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        
        // --- Button Bar ---
        JPanel buttonBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttonBar.setBackground(panel.getBackground());

        if (isAdmin) {
            // 1. Create User Button
            JButton createBtn = new JButton("Create New User");
            createBtn.addActionListener(e -> showCreateUserDialog());
            buttonBar.add(createBtn);

            // 2. Edit User Button
            JButton editBtn = new JButton("Edit Selected User");
            editBtn.addActionListener(e -> {
                int row = table.getSelectedRow();
                if (row != -1) {
                    String email = (String) userTableModel.getValueAt(row, 1);
                    String name = (String) userTableModel.getValueAt(row, 2);
                    String role = (String) userTableModel.getValueAt(row, 3);
                    showEditUserDialog(email, name, role);
                } else {
                    JOptionPane.showMessageDialog(this, "Select a user row to edit.", "Info", JOptionPane.INFORMATION_MESSAGE);
                }
            });
            buttonBar.add(editBtn);

            // 3. Delete User Button
            JButton deleteBtn = new JButton("Delete Selected User");
            deleteBtn.addActionListener(e -> {
                int row = table.getSelectedRow();
                if (row != -1) {
                    String email = (String) userTableModel.getValueAt(row, 1);
                    if (AuthService.isAdmin(email)) {
                        JOptionPane.showMessageDialog(this, "Cannot delete an Admin account.", "Access Denied", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    int confirm = JOptionPane.showConfirmDialog(this, 
                        "Are you sure you want to delete user: " + email + "?", 
                        "Confirm Deletion", JOptionPane.YES_NO_OPTION);
                    
                    if (confirm == JOptionPane.YES_OPTION) {
                        users.remove(email);
                        try {
                            AuthService.saveUsers(); 
                        } catch (Exception ex) {
                             JOptionPane.showMessageDialog(this, "Error saving users: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                        }
                        loadUsersIntoTable();
                        recomputeStats();
                        refreshStats();
                    }
                } else {
                    JOptionPane.showMessageDialog(this, "Select a user row to delete.", "Info", JOptionPane.INFORMATION_MESSAGE);
                }
            });
            buttonBar.add(deleteBtn);
        } else {
            JLabel permissionLabel = new JLabel("You do not have permission to modify users.");
            permissionLabel.setForeground(Color.RED);
            buttonBar.add(permissionLabel);
        }
        
        panel.add(buttonBar, BorderLayout.SOUTH);
        return panel;
    }
    
    // Helper: Show dialog to create a new user (admin function)
    private void showCreateUserDialog() {
        JDialog dialog = new JDialog(this, "Create New User", true);
        dialog.setLayout(new GridBagLayout());
        dialog.setSize(450, 350);
        dialog.setLocationRelativeTo(this);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Create User Account", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        dialog.add(title, gbc);

        // Name Field (NEW)
        gbc.gridy++; gbc.gridwidth = 1;
        dialog.add(new JLabel("Name:"), gbc);
        JTextField nameField = new JTextField(20);
        gbc.gridx = 1;
        dialog.add(nameField, gbc);

        // User Type/Role Selection (NEW)
        gbc.gridy++; gbc.gridx = 0;
        dialog.add(new JLabel("Role:"), gbc);
        JComboBox<String> roleBox = new JComboBox<>(NEW_USER_ROLES);
        gbc.gridx = 1;
        dialog.add(roleBox, gbc);

        gbc.gridy++; gbc.gridx = 0;
        dialog.add(new JLabel("Email:"), gbc);
        JTextField emailField = new JTextField(20);
        gbc.gridx = 1;
        dialog.add(emailField, gbc);

        gbc.gridy++; gbc.gridx = 0;
        dialog.add(new JLabel("Password:"), gbc);
        JPasswordField passField = new JPasswordField(20);
        gbc.gridx = 1;
        dialog.add(passField, gbc);
        
        gbc.gridy++; gbc.gridx = 0; gbc.gridwidth = 2; gbc.anchor = GridBagConstraints.CENTER;
        JButton createBtn = new JButton("Create");

        createBtn.addActionListener(e -> {
            String email = emailField.getText().trim();
            String name = nameField.getText().trim();
            String password = new String(passField.getPassword());
            String role = (String) roleBox.getSelectedItem();
            
            if (email.isEmpty() || password.isEmpty() || name.isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Please fill in all fields.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            if (AuthService.signup(email, name, password, role)) {
                
                JOptionPane.showMessageDialog(dialog, "User " + email + " created with role " + role + ".", "Success", JOptionPane.INFORMATION_MESSAGE);
                loadUsersIntoTable();
                recomputeStats();
                dialog.dispose();
            } else {
                JOptionPane.showMessageDialog(dialog, "User already exists or failed to save.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        dialog.add(createBtn, gbc);
        dialog.setVisible(true);
    }

    // Helper: Show dialog to edit an existing user
    private void showEditUserDialog(String oldEmail, String oldName, String oldRole) {
        JDialog dialog = new JDialog(this, "Edit User: " + oldEmail, true);
        dialog.setLayout(new GridBagLayout());
        dialog.setSize(450, 350);
        dialog.setLocationRelativeTo(this);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Edit User Account", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        dialog.add(title, gbc);

        // Current Email (Disabled)
        gbc.gridy++; gbc.gridwidth = 1;
        dialog.add(new JLabel("Email:"), gbc);
        JTextField currentEmailField = new JTextField(oldEmail);
        currentEmailField.setEditable(false);
        gbc.gridx = 1;
        dialog.add(currentEmailField, gbc);
        
        // Name Field (NEW)
        gbc.gridy++; gbc.gridx = 0;
        dialog.add(new JLabel("Name:"), gbc);
        JTextField nameField = new JTextField(oldName, 20);
        gbc.gridx = 1;
        dialog.add(nameField, gbc);

        // Role Selection (NEW)
        gbc.gridy++; gbc.gridx = 0;
        dialog.add(new JLabel("Role:"), gbc);
        JComboBox<String> roleBox = new JComboBox<>(ALL_ROLES);
        roleBox.setSelectedItem(oldRole);
        gbc.gridx = 1;
        dialog.add(roleBox, gbc);

        // New Password Field
        gbc.gridy++; gbc.gridx = 0;
        dialog.add(new JLabel("New Password:"), gbc);
        JPasswordField newPassField = new JPasswordField(20);
        newPassField.setToolTipText("Leave blank to keep current password.");
        gbc.gridx = 1;
        dialog.add(newPassField, gbc);
        
        gbc.gridy++; gbc.gridx = 0; gbc.gridwidth = 2; gbc.anchor = GridBagConstraints.CENTER;
        JButton saveBtn = new JButton("Save Changes");

        saveBtn.addActionListener(e -> {
            String newPassword = new String(newPassField.getPassword());
            String newName = nameField.getText().trim();
            String newRole = (String) roleBox.getSelectedItem();
            
            if (newName.isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Name cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            // Get old data (hash)
            String oldData = users.get(oldEmail);
            String oldHash = oldData.split("\\|\\|")[0];
            
            // Determine the hash: either the new one or the old one
            String finalHash = newPassword.isEmpty() ? oldHash : AuthService.hashPassword(newPassword);
            
            // Update the user data string: HashedPassword||Name||Role
            users.put(oldEmail, finalHash + "||" + newName + "||" + newRole);
            
            // Update Admin list based on role change
            if (newRole.equals("Admin")) {
                AuthService.adminEmails.add(oldEmail);
            } else {
                AuthService.adminEmails.remove(oldEmail);
            }
            
            try {
                AuthService.saveUsers(); 
                AuthService.saveAdminList();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "Error saving changes: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            JOptionPane.showMessageDialog(dialog, "User details updated successfully.", "Success", JOptionPane.INFORMATION_MESSAGE);
            loadUsersIntoTable();
            dialog.dispose();
        });
        dialog.add(saveBtn, gbc);
        dialog.setVisible(true);
    }
    
    // UPDATED: Now loads Name and Role into the table
    private void loadUsersIntoTable() {
        if (userTableModel == null) return;
        userTableModel.setRowCount(0);
        int id = 1;
        for (Map.Entry<String, String> entry : users.entrySet()) {
            String email = entry.getKey();
            String userData = entry.getValue(); // HashedPassword||Name||Role
            
            String[] parts = userData.split("\\|\\|");
            
            String name = (parts.length > 1) ? parts[1] : "Unknown";
            String role = (parts.length > 2) ? parts[2] : "General User";
            
            userTableModel.addRow(new Object[]{id++, email, name, role});
        }
    }

    private void showCreateClubDialog(Component parent, JComboBox<String> clubBox) {
        JDialog dialog = new JDialog(this, "Create New Club", true); 
        dialog.setLayout(new GridBagLayout());
        dialog.setSize(450, 300);
        dialog.setLocationRelativeTo(parent);
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridwidth = 2; 

        JLabel title = new JLabel("Create Club", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        gbc.gridx = 0; gbc.gridy = 0;
        dialog.add(title, gbc);
        
        gbc.gridwidth = 1;
        
        // 1. Club Name
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.0;
        dialog.add(new JLabel("Club Name:"), gbc);
        
        gbc.gridx = 1; gbc.weightx = 1.0;
        JTextField clubNameField = new JTextField(20);
        dialog.add(clubNameField, gbc);
        
        // 2. Club Description (JTextArea)
        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.0;
        dialog.add(new JLabel("Description:"), gbc);
        
        gbc.gridx = 1; gbc.weightx = 1.0; gbc.fill = GridBagConstraints.BOTH;
        JTextArea descArea = new JTextArea(4, 20);
        descArea.setWrapStyleWord(true);
        descArea.setLineWrap(true);
        JScrollPane scrollPane = new JScrollPane(descArea);
        dialog.add(scrollPane, gbc);

        // 3. Button: Create
        gbc.gridy = 3; gbc.gridx = 0; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        JButton createBtn = new JButton("Create Club");
        
        ActionListener createAction = e -> {
            String name = clubNameField.getText().trim();
            String description = descArea.getText().trim();
            
            boolean exists = clubs.stream().anyMatch(c -> c[0].equals(name));

            if (name.isEmpty() || exists) {
                JOptionPane.showMessageDialog(dialog, "Invalid or existing club name.", "Error", JOptionPane.ERROR_MESSAGE);
            } else {
                clubs.add(new String[]{name, description}); 
                saveClubs();
                
                clubBox.addItem(name);
                clubBox.setSelectedItem(name);
                
                JOptionPane.showMessageDialog(dialog, "Club '" + name + "' created successfully.", "Success", JOptionPane.INFORMATION_MESSAGE);
                dialog.dispose();
            }
        };
        createBtn.addActionListener(createAction);
        clubNameField.addActionListener(createAction);
        
        dialog.add(createBtn, gbc);
        dialog.setVisible(true);
    }

    private JPanel createContentPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(darkMode ? darkBg : lightBg);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(panel.getBackground());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // --- Form components setup ---
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0;
        form.add(new JLabel("Event Name:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1.0; 
        JTextField eventNameField = new JTextField(20);
        form.add(eventNameField, gbc);

        gbc.gridy++; gbc.gridx = 0; gbc.weightx = 0.0;
        form.add(new JLabel("Year:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1.0;
        JComboBox<String> yearBox = new JComboBox<>(new String[]{"Select Year", "2022", "2023", "2024", "2025"});
        form.add(yearBox, gbc);
        
        gbc.gridy++; gbc.gridx = 0; gbc.weightx = 0.0;
        form.add(new JLabel("Type:"), gbc);
        gbc.gridx = 1; gbc.weightx = 1.0;
        JComboBox<String> typeBox = new JComboBox<>(new String[]{"Select Type", "Seminar", "Workshop", "Conference", "Cultural", "Sports"});
        form.add(typeBox, gbc);

        gbc.gridy++; gbc.gridx = 0; gbc.weightx = 0.0;
        form.add(new JLabel("Department:"), gbc); 
        gbc.gridx = 1; gbc.weightx = 1.0;
        JComboBox<String> deptBox = new JComboBox<>(DEPARTMENTS);
        form.add(deptBox, gbc);

        gbc.gridy++; gbc.gridx = 0; gbc.weightx = 0.0;
        form.add(new JLabel("Date (DD-MM-YYYY):"), gbc); 
        
        gbc.gridx = 1; gbc.weightx = 1.0;
        SpinnerDateModel dateModel = new SpinnerDateModel();
        JSpinner dateSpinner = new JSpinner(dateModel);
        JSpinner.DateEditor dateEditor = new JSpinner.DateEditor(dateSpinner, "dd-MM-yyyy");
        dateSpinner.setEditor(dateEditor);
        form.add(dateSpinner, gbc);

        gbc.gridy++; gbc.gridx = 0; gbc.weightx = 0.0;
        form.add(new JLabel("Club:"), gbc);
        
        JPanel clubControlPanel = new JPanel(new GridBagLayout());
        clubControlPanel.setOpaque(false);
        
        String[] clubNames = clubs.stream().map(c -> c[0]).toArray(String[]::new);
        JComboBox<String> clubBox = new JComboBox<>(clubNames);
        clubBox.insertItemAt("Select Club", 0);
        clubBox.setSelectedIndex(0);

        JButton createClubBtn = new JButton("Create Club");
        createClubBtn.addActionListener(e -> showCreateClubDialog(panel, clubBox));
        
        GridBagConstraints gbcInner = new GridBagConstraints();
        gbcInner.insets = new Insets(0, 0, 0, 5);
        gbcInner.fill = GridBagConstraints.HORIZONTAL;
        
        gbcInner.gridx = 0; gbcInner.weightx = 1.0; 
        clubControlPanel.add(clubBox, gbcInner); 
        
        gbcInner.gridx = 1; gbcInner.weightx = 0.0; 
        clubControlPanel.add(createClubBtn, gbcInner); 
        
        gbc.gridx = 1; gbc.weightx = 1.0; 
        form.add(clubControlPanel, gbc);

        gbc.gridy++; gbc.gridx = 0; gbc.weightx = 0.0;
        form.add(new JLabel("Upload Files:"), gbc);
        
        gbc.gridx = 1; gbc.weightx = 1.0;
        JButton uploadBtn = new JButton("Choose Files");
        JLabel fileLabel = new JLabel("No file chosen");
        final List<String> selectedPaths = new ArrayList<>(); 
        
        uploadBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setMultiSelectionEnabled(true);
            if (chooser.showOpenDialog(panel) == JFileChooser.APPROVE_OPTION) {
                selectedPaths.clear();
                StringBuilder names = new StringBuilder();
                for (File file : chooser.getSelectedFiles()) {
                    try {
                        String name = file.getName();
                        File dest = new File(UPLOAD_DIR, name);
                        if (dest.exists()) {
                            String base = name;
                            String ext = "";
                            int idx = name.lastIndexOf(".");
                            if (idx > 0) { base = name.substring(0, idx); ext = name.substring(idx); }
                            dest = new File(UPLOAD_DIR, base + "_" + System.currentTimeMillis() + ext);
                        }
                        Files.copy(file.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        selectedPaths.add(dest.getAbsolutePath());
                        names.append(dest.getName()).append(", ");
                    } catch (IOException ex) {
                        ex.printStackTrace();
                        JOptionPane.showMessageDialog(panel, "Failed to copy: " + file.getName(), "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
                if (names.length() > 0) names.setLength(names.length() - 2); 
                fileLabel.setText(names.length() == 0 ? "No file chosen" : names.toString());
            }
        });

        JPanel filePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        filePanel.setBackground(panel.getBackground());
        filePanel.add(uploadBtn);
        filePanel.add(fileLabel);
        form.add(filePanel, gbc);

        // --- Row 6: Submit Button ---
        gbc.gridy++; gbc.gridx = 0; gbc.gridwidth = 2;
        JButton submitBtn = new JButton("Submit Event");
        submitBtn.addActionListener(e -> {
            String name = eventNameField.getText().trim();
            String year = (String) yearBox.getSelectedItem();
            String type = (String) typeBox.getSelectedItem();
            String club = (String) clubBox.getSelectedItem(); 
            String dept = (String) deptBox.getSelectedItem(); 
            String date = new SimpleDateFormat("dd-MM-yyyy").format(dateSpinner.getValue()); 

            if (name.isEmpty() || "Select Year".equals(year) || "Select Type".equals(type) || 
                "Select Club".equals(club) || "Select Department".equals(dept)) {
                JOptionPane.showMessageDialog(panel, "⚠ Please fill all fields!", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            } 

            String joined = selectedPaths.isEmpty() ? "" : String.join(";", selectedPaths); 
            
            events.add(new String[]{name, year, type, club, dept, date, joined}); 

            // Clear form
            eventNameField.setText("");
            yearBox.setSelectedIndex(0);
            typeBox.setSelectedIndex(0);
            deptBox.setSelectedIndex(0); 
            clubBox.setSelectedIndex(0); 
            dateSpinner.setValue(new Date()); 
            selectedPaths.clear();
            fileLabel.setText("No file chosen");

            saveEvents();
            recomputeStats();
            loadEventsIntoTable(); 
            
            // --- Update search panel immediately ---
            if (searchTableModel != null) {
                String keyword = "";
                try {
                    Component searchBar = ((JPanel) searchPanel.getComponent(0)).getComponent(1);
                    if (searchBar instanceof JPanel) {
                        Component searchFieldComp = ((JPanel) searchBar).getComponent(1);
                        if (searchFieldComp instanceof JTextField) {
                            keyword = ((JTextField) searchFieldComp).getText().trim();
                        }
                    }
                } catch (ArrayIndexOutOfBoundsException | ClassCastException ignored) {
                    // Ignored
                }
                executeSearch(keyword);
            }
            // --- END OF FIX ---
            
            refreshStats();

            JOptionPane.showMessageDialog(panel, "✅ Event Added Successfully");
        });
        form.add(submitBtn, gbc);

        panel.add(form, BorderLayout.NORTH);

        // Events table 
        eventTableModel = new DefaultTableModel(new String[]{"Event Name", "Club", "Dept", "Date", "Year", "Type", "Files", "View", "Download"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                // Hide download button column for student users
                if (column == 8 && AuthService.isStudent(getCurrentUserEmail())) {
                    return false;
                }
                return column == 7 || column == 8; 
            }
            
            // Overriding to dynamically show/hide the download column header for non-admins 
            @Override
            public String getColumnName(int column) {
                if (column == 8 && AuthService.isStudent(getCurrentUserEmail())) {
                    return ""; // Hide header text
                }
                return super.getColumnName(column);
            }
        };
        JTable eventTable = new JTable(eventTableModel);
        eventTable.setRowHeight(28);
        loadEventsIntoTable();

        eventTable.getColumn("View").setCellRenderer(new ButtonRenderer("View"));
        eventTable.getColumn("View").setCellEditor(new ButtonEditor(eventTable, 6, "View")); 
        
        eventTable.getColumn("Download").setCellRenderer(new ButtonRenderer("Download"));
        eventTable.getColumn("Download").setCellEditor(new ButtonEditor(eventTable, 6, "Download")); 

        JScrollPane eventScroll = new JScrollPane(eventTable);
        panel.add(eventScroll, BorderLayout.CENTER);

        // Delete button below table (unchanged)
        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottomBar.setBackground(panel.getBackground());
        JButton deleteEventBtn = new JButton("Delete Selected Event");
        deleteEventBtn.addActionListener(e -> {
            int row = eventTable.getSelectedRow();
            if (row != -1) {
                int modelRow = eventTable.convertRowIndexToModel(row);
                int conf = JOptionPane.showConfirmDialog(this, "Delete selected event?", "Confirm", JOptionPane.YES_NO_OPTION);
                if (conf == JOptionPane.YES_OPTION) {
                    events.remove(modelRow);
                    saveEvents();
                    recomputeStats();
                    loadEventsIntoTable();
                    
                    if (searchTableModel != null) executeSearch(""); 
                    
                    refreshStats();
                }
            } else {
                JOptionPane.showMessageDialog(this, "Select an event row to delete.", "Info", JOptionPane.INFORMATION_MESSAGE);
            }
        });
        bottomBar.add(deleteEventBtn);
        panel.add(bottomBar, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createSearchPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(darkMode ? darkBg : lightBg);

        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(panel.getBackground());
        JLabel label = new JLabel("🔍 Search Events", SwingConstants.LEFT);
        label.setFont(new Font("Segoe UI", Font.BOLD, 16));
        top.add(label, BorderLayout.WEST);

        JTextField searchField = new JTextField();
        searchField.setColumns(20);
        JPanel searchBar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        searchBar.setBackground(panel.getBackground());
        searchBar.add(new JLabel("Keyword:"));
        searchBar.add(searchField);
        top.add(searchBar, BorderLayout.EAST);
        panel.add(top, BorderLayout.NORTH);

        // Search table (UPDATED COLUMN HEADERS)
        searchTableModel = new DefaultTableModel(new String[]{"Event Name", "Club", "Dept", "Date", "Year", "Type", "Files", "View", "Download"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                if (column == 8 && AuthService.isStudent(getCurrentUserEmail())) {
                    return false;
                }
                return column == 7 || column == 8; 
            }
            
            @Override
            public String getColumnName(int column) {
                if (column == 8 && AuthService.isStudent(getCurrentUserEmail())) {
                    return ""; 
                }
                return super.getColumnName(column);
            }
        };
        JTable searchTable = new JTable(searchTableModel);
        searchTable.setRowHeight(28);
        
        searchTable.getColumn("View").setCellRenderer(new ButtonRenderer("View"));
        searchTable.getColumn("View").setCellEditor(new ButtonEditor(searchTable, 6, "View")); 
        
        searchTable.getColumn("Download").setCellRenderer(new ButtonRenderer("Download"));
        searchTable.getColumn("Download").setCellEditor(new ButtonEditor(searchTable, 6, "Download")); 
        
        panel.add(new JScrollPane(searchTable), BorderLayout.CENTER);

        // Modularized search call
        Runnable loadSearch = () -> executeSearch(searchField.getText().trim());

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { loadSearch.run(); }
            public void removeUpdate(DocumentEvent e) { loadSearch.run(); }
            public void changedUpdate(DocumentEvent e) { loadSearch.run(); }
        });

        loadSearch.run(); 

        // Double-click to view files (using the view mode)
        searchTable.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = searchTable.getSelectedRow();
                    if (row != -1) {
                        int modelRow = searchTable.convertRowIndexToModel(row);
                        String filePaths = (String) searchTableModel.getValueAt(modelRow, 6); 
                        openPaths(filePaths, panel, "View");
                    }
                }
            }
        });

        return panel;
    }
    
    // --- MODULAR SEARCH METHOD (Helper for Fix) ---
    private void executeSearch(String keyword) {
        if (searchTableModel == null) return;
        keyword = keyword.toLowerCase();
        searchTableModel.setRowCount(0);
        
        for (String[] ev : events) {
            String name = ev[0].toLowerCase();
            String year = ev[1].toLowerCase();
            String type = ev[2].toLowerCase();
            String club = ev.length >= 4 ? ev[3].toLowerCase() : "";
            String dept = ev.length >= 5 ? ev[4].toLowerCase() : "";
            String date = ev.length >= 6 ? ev[5].toLowerCase() : "";
            String files = ev.length >= 7 ? ev[6] : "";

            if (name.contains(keyword) || year.contains(keyword) || type.contains(keyword) || 
                club.contains(keyword) || dept.contains(keyword) || date.contains(keyword)) {
                
                searchTableModel.addRow(new Object[]{
                    ev[0], ev[3], ev[4], ev[5], ev[1], ev[2], files, "View", "Download" 
                });
            }
        }
    }
    
    // --- Settings Panel (NEW DOWNLOAD PATH SETTER) ---
    private JPanel createSettingsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(darkMode ? darkBg : lightBg);
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("⚙ Settings");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 3;
        panel.add(title, gbc);

        // Theme Row
        gbc.gridy = 1; gbc.gridx = 0; gbc.gridwidth = 1;
        panel.add(new JLabel("Theme:"), gbc);
        
        gbc.gridx = 1; gbc.weightx = 0.5;
        JComboBox<String> themeBox = new JComboBox<>(new String[]{"Light", "Dark"});
        themeBox.setSelectedItem(darkMode ? "Dark" : "Light");
        themeBox.addActionListener(e -> {
            darkMode = themeBox.getSelectedItem().equals("Dark");
            refreshTheme();
        });
        panel.add(themeBox, gbc);
        
        // Download Path Row (NEW)
        gbc.gridy = 2; gbc.gridx = 0; gbc.weightx = 0.0;
        panel.add(new JLabel("Download Path:"), gbc);
        
        gbc.gridx = 1; gbc.weightx = 1.0;
        JLabel pathLabel = new JLabel(customDownloadPath);
        pathLabel.setToolTipText(customDownloadPath);
        panel.add(pathLabel, gbc);

        gbc.gridx = 2; gbc.weightx = 0.0;
        JButton setPathBtn = new JButton("Set Path");
        setPathBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(new File(customDownloadPath));
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setDialogTitle("Select Download Directory");
            
            if (chooser.showOpenDialog(panel) == JFileChooser.APPROVE_OPTION) {
                File selectedDir = chooser.getSelectedFile();
                customDownloadPath = selectedDir.getAbsolutePath();
                saveDownloadConfig();
                pathLabel.setText(customDownloadPath);
                pathLabel.setToolTipText(customDownloadPath);
                JOptionPane.showMessageDialog(panel, "Download path updated successfully.", "Success", JOptionPane.INFORMATION_MESSAGE);
            }
        });
        panel.add(setPathBtn, gbc);

        gbc.gridy = 3; gbc.weighty = 1.0; // Push everything else to the top
        panel.add(Box.createVerticalGlue(), gbc);
        
        return panel;
    }
    
    // --- Persistence & Config Helpers ---
    
    // Helper to get the email of the currently logged-in user (first key in the map)
    private String getCurrentUserEmail() {
        if (users.isEmpty()) return "";
        return users.keySet().iterator().next();
    }

    private void loadDownloadConfig() {
        File file = new File(DOWNLOAD_CONFIG_FILE);
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line = br.readLine();
            if (line != null && new File(line).isDirectory()) {
                customDownloadPath = line;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    private void saveDownloadConfig() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(DOWNLOAD_CONFIG_FILE))) {
            pw.println(customDownloadPath);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String[] getClubNames() {
        return clubs.stream().map(c -> c[0]).toArray(String[]::new);
    }
    
    private void saveClubs() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(CLUBS_FILE))) {
            for (String[] club : clubs) {
                pw.println(String.join("||", club));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void loadClubs() {
        clubs.clear();
        File file = new File(CLUBS_FILE);
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split("\\|\\|", -1);
                if (parts.length < 2) {
                    clubs.add(new String[]{parts[0], ""});
                } else {
                    clubs.add(parts);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void saveEvents() {
        try (PrintWriter pw = new PrintWriter(new FileWriter(EVENTS_FILE))) {
            for (String[] ev : events) {
                pw.println(String.join("||", ev));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void loadEvents() {
        events.clear();
        totalEvents = 0;
        totalFiles = 0;
        File file = new File(EVENTS_FILE);
        if (!file.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] ev = line.split("\\|\\|", -1); 
                
                if (ev.length < 7) {
                    String[] newEv = new String[7];
                    System.arraycopy(ev, 0, newEv, 0, ev.length);
                    for (int i = ev.length; i < 7; i++) {
                        newEv[i] = (i == 3) ? "Legacy Club" : (i == 4) ? "N/A Dept" : (i == 5) ? "01-01-2000" : "";
                    }
                    ev = newEv;
                }

                events.add(ev);
            }
            recomputeStats();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void loadEventsIntoTable() {
        if (eventTableModel == null) return;
        eventTableModel.setRowCount(0);

        for (String[] ev : events) {
            String club = ev.length >= 4 ? ev[3] : "N/A";
            String dept = ev.length >= 5 ? ev[4] : "N/A";
            String date = ev.length >= 6 ? ev[5] : "N/A";
            String files = ev.length >= 7 ? ev[6] : ""; 
            
            int fileCount = files.split(";").length;
            String displayFiles = (fileCount > 0 && !files.isBlank()) ? fileCount + " File(s)" : "None";

            eventTableModel.addRow(new Object[]{
                    ev[0],      // name
                    club,       // Club Name
                    dept,       // Department
                    date,       // Date
                    ev[1],      // year
                    ev[2],      // type
                    files,      // full paths (hidden in cell, index 6)
                    "View",     // View Button
                    "Download"  // Download Button
            });
        }
    }

    private void recomputeStats() {
        totalEvents = events.size();
        totalFiles = 0;
        for (String[] ev : events) {
            if (ev.length >= 7 && ev[6] != null && !ev[6].isBlank()) {
                String[] parts = ev[6].split(";");
                for (String p : parts) {
                    if (!p.isBlank()) totalFiles++;
                }
            }
        }
        if (eventTableModel != null) loadEventsIntoTable();
    }

    private void refreshStats() {
        for (Component comp : dashboardPanel.getComponents()) {
            if (comp instanceof JPanel) {
                JLabel valueLabel = (JLabel) ((JPanel) comp).getClientProperty("valueLabel");
                StatProvider provider = (StatProvider) ((JPanel) comp).getClientProperty("provider");
                if (valueLabel != null && provider != null) {
                    valueLabel.setText(provider.getStat());
                }
            }
        }
    }
    
    private void refreshTheme() {
        dashboardPanel.setBackground(darkMode ? darkBg : lightBg);
        usersPanel.setBackground(darkMode ? darkBg : lightBg);
        contentPanel.setBackground(darkMode ? darkBg : lightBg);
        searchPanel.setBackground(darkMode ? darkBg : lightBg);
        settingsPanel.setBackground(darkMode ? darkBg : lightBg);
        repaint();
    }

    private void openPaths(String filePaths, Component parent, String mode) {
        if (filePaths == null || filePaths.isBlank()) {
            JOptionPane.showMessageDialog(parent, "No files attached to this event.");
            return;
        }
        if (!Desktop.isDesktopSupported()) {
            JOptionPane.showMessageDialog(parent, "Desktop is not supported on this platform.");
            return;
        }
        
        Desktop desktop = Desktop.getDesktop();
        String[] parts = filePaths.split(";");
        boolean openedAny = false;
        
        for (String p : parts) {
            if (p == null || p.isBlank()) continue;
            File sourceFile = new File(p.trim());
            
            if (!sourceFile.exists()) {
                JOptionPane.showMessageDialog(parent, "File not found: " + sourceFile.getAbsolutePath(), "File Error", JOptionPane.ERROR_MESSAGE);
                continue;
            }
            
            try {
                if (mode.equals("View")) {
                    desktop.open(sourceFile);
                    openedAny = true;
                } else if (mode.equals("Download")) {
                    File destDir = new File(customDownloadPath);
                    if (!destDir.exists()) destDir.mkdirs(); 
                    
                    File destFile = new File(destDir, sourceFile.getName());
                    Files.copy(sourceFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    openedAny = true;
                    JOptionPane.showMessageDialog(parent, 
                        "File downloaded to: " + destFile.getAbsolutePath(), 
                        "Download Complete", JOptionPane.INFORMATION_MESSAGE);
                }
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(parent, "Failed to perform operation on file: " + sourceFile.getName(), "Operation Failed", JOptionPane.ERROR_MESSAGE);
            }
        }
        
        if (!openedAny && mode.equals("View") && parts.length > 0 && !parts[0].isBlank()) {
             JOptionPane.showMessageDialog(parent, "Could not open any of the attached files.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    // NOTE: Inner class logic has been moved out of the main class definition for compilation
}