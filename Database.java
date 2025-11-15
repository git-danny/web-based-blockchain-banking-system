import java.sql.*;
import java.util.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.concurrent.ConcurrentHashMap; // ADD THIS IMPORT

public class Database {
    private static Connection connection;
    private static final String DB_URL = "jdbc:sqlite:bank.db";
    
    // Simulate account balances for demo purposes
    private static Map<String, Double> accountBalances = new ConcurrentHashMap<>();
    
    static {
        // Initialize demo balances
        accountBalances.put("client_0", 10000.0); // Alice
        accountBalances.put("client_1", 7500.0);  // Bob
        accountBalances.put("client_2", 5000.0);  // Charlie
    }
    
    public static void initialize() {
        try {
            // Delete old database to ensure clean start
            File dbFile = new File("bank.db");
            if (dbFile.exists()) {
                dbFile.delete();
                System.out.println("🗑️ Deleted old database file");
            }
            
            connection = DriverManager.getConnection(DB_URL);
            createTables();
            createAdminUser();
            createDemoUsers();
            System.out.println("✅ Database initialized successfully");
        } catch (SQLException e) {
            System.err.println("❌ Database initialization failed: " + e.getMessage());
        }
    }
    
    private static void createTables() throws SQLException {
        String usersTable = """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT UNIQUE NOT NULL,
                password TEXT NOT NULL,
                client_id INTEGER,
                role TEXT DEFAULT 'client',
                full_name TEXT,
                email TEXT,
                phone TEXT,
                status TEXT DEFAULT 'active',
                created_at DATETIME DEFAULT CURRENT_TIMESTAMP
            )
        """;
        
        String transactionsTable = """
            CREATE TABLE IF NOT EXISTS transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER NOT NULL,
                receipt_number TEXT UNIQUE NOT NULL,
                from_account TEXT NOT NULL,
                to_account TEXT,
                amount DECIMAL(15,2) NOT NULL,
                type TEXT NOT NULL,
                digest TEXT NOT NULL,
                status TEXT DEFAULT 'pending',
                description TEXT,
                created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
                FOREIGN KEY (user_id) REFERENCES users (id)
            )
        """;
        
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(usersTable);
            stmt.execute(transactionsTable);
            System.out.println("✅ Database tables created successfully");
        }
    }
    
    private static void createAdminUser() {
        String sql = "INSERT OR IGNORE INTO users (username, password, role, full_name, email) VALUES (?, ?, ?, ?, ?)";
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            pstmt.setString(1, "admin");
            pstmt.setString(2, "admin123");
            pstmt.setString(3, "admin");
            pstmt.setString(4, "System Administrator");
            pstmt.setString(5, "admin@securetrustbank.com");
            pstmt.executeUpdate();
            System.out.println("✅ Admin user created: admin/admin123");
        } catch (SQLException e) {
            System.err.println("❌ Admin user creation error: " + e.getMessage());
        }
    }
    
    private static void createDemoUsers() {
        String[][] demoUsers = {
            {"alice", "password", "Alice Johnson", "alice@example.com", "0"},
            {"bob", "password", "Bob Smith", "bob@example.com", "1"},
            {"charlie", "password", "Charlie Brown", "charlie@example.com", "2"}
        };
        
        String sql = "INSERT OR IGNORE INTO users (username, password, role, full_name, email, client_id) VALUES (?, ?, ?, ?, ?, ?)";
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            for (String[] user : demoUsers) {
                pstmt.setString(1, user[0]);
                pstmt.setString(2, user[1]);
                pstmt.setString(3, "client");
                pstmt.setString(4, user[2]);
                pstmt.setString(5, user[3]);
                pstmt.setInt(6, Integer.parseInt(user[4]));
                pstmt.executeUpdate();
            }
            System.out.println("✅ Demo users created successfully");
        } catch (SQLException e) {
            System.err.println("❌ Demo users creation error: " + e.getMessage());
        }
    }
    
    public static Map<String, Object> authenticateUser(String username, String password) {
        String sql = "SELECT id, username, client_id, role, full_name, email, status FROM users WHERE username = ? AND password = ? AND status = 'active'";
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            pstmt.setString(1, username);
            pstmt.setString(2, password);
            
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                Map<String, Object> user = new HashMap<>();
                user.put("id", rs.getInt("id"));
                user.put("username", rs.getString("username"));
                
                // Handle NULL client_id (admin users)
                int clientId = rs.getInt("client_id");
                if (rs.wasNull()) {
                    user.put("client_id", null);
                } else {
                    user.put("client_id", clientId);
                }
                
                user.put("role", rs.getString("role"));
                user.put("full_name", rs.getString("full_name"));
                user.put("email", rs.getString("email"));
                user.put("status", rs.getString("status"));
                return user;
            }
        } catch (SQLException e) {
            System.err.println("❌ Authentication error: " + e.getMessage());
        }
        return null;
    }
    
    public static void createUser(String username, String password, int clientId, String role, String fullName, String email) {
        String sql = "INSERT OR IGNORE INTO users (username, password, client_id, role, full_name, email) VALUES (?, ?, ?, ?, ?, ?)";
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            pstmt.setString(1, username);
            pstmt.setString(2, password);
            pstmt.setInt(3, clientId);
            pstmt.setString(4, role);
            pstmt.setString(5, fullName);
            pstmt.setString(6, email);
            pstmt.executeUpdate();
            System.out.println("✅ User created: " + username + " (" + role + ")");
        } catch (SQLException e) {
            System.err.println("❌ User creation error: " + e.getMessage());
        }
    }
    
    public static boolean deleteUser(int userId) {
        String sql = "UPDATE users SET status = 'inactive' WHERE id = ?";
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            int affectedRows = pstmt.executeUpdate();
            System.out.println("✅ User deleted (inactive): " + userId);
            return affectedRows > 0;
        } catch (SQLException e) {
            System.err.println("❌ User deletion error: " + e.getMessage());
            return false;
        }
    }
    
    public static List<Map<String, Object>> getAllUsers() {
        List<Map<String, Object>> users = new ArrayList<>();
        String sql = "SELECT id, username, client_id, role, full_name, email, status, created_at FROM users ORDER BY created_at DESC";
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                Map<String, Object> user = new HashMap<>();
                user.put("id", rs.getInt("id"));
                user.put("username", rs.getString("username"));
                user.put("client_id", rs.getInt("client_id"));
                user.put("role", rs.getString("role"));
                user.put("full_name", rs.getString("full_name"));
                user.put("email", rs.getString("email"));
                user.put("status", rs.getString("status"));
                user.put("created_at", rs.getString("created_at"));
                users.add(user);
            }
        } catch (SQLException e) {
            System.err.println("❌ Users query error: " + e.getMessage());
        }
        return users;
    }
    
    public static String generateReceiptNumber() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmss");
        String timestamp = sdf.format(new java.util.Date());
        String random = String.valueOf((int)(Math.random() * 1000));
        return "RCP" + timestamp + random;
    }
    
    public static Map<String, Object> logTransaction(int userId, String fromAccount, String toAccount, 
                                   double amount, String type, String digest, String description) {
        String sql = """
            INSERT INTO transactions (user_id, receipt_number, from_account, to_account, amount, type, digest, description) 
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """;
        
        Map<String, Object> result = new HashMap<>();
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            String receiptNumber = generateReceiptNumber();
            
            pstmt.setInt(1, userId);
            pstmt.setString(2, receiptNumber);
            pstmt.setString(3, fromAccount);
            pstmt.setString(4, toAccount);
            pstmt.setDouble(5, amount);
            pstmt.setString(6, type);
            pstmt.setString(7, digest);
            pstmt.setString(8, description);
            pstmt.executeUpdate();
            
            ResultSet rs = pstmt.getGeneratedKeys();
            if (rs.next()) {
                result.put("transactionId", rs.getInt(1));
                result.put("receiptNumber", receiptNumber);
            }
            
            System.out.println("✅ Transaction logged: " + receiptNumber + " for user " + userId);
        } catch (SQLException e) {
            System.err.println("❌ Transaction logging error: " + e.getMessage());
            result.put("transactionId", -1);
            result.put("receiptNumber", "ERROR");
        }
        return result;
    }
    
    // NEW METHOD: Get transaction status by receipt number
    public static String getTransactionStatus(String receiptNumber) {
        String sql = "SELECT status FROM transactions WHERE receipt_number = ?";
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            pstmt.setString(1, receiptNumber);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                return rs.getString("status");
            }
        } catch (SQLException e) {
            System.err.println("❌ Transaction status query error: " + e.getMessage());
        }
        
        return "unknown"; // Default if not found
    }
    
    public static List<Map<String, Object>> getUserTransactions(int userId) {
        List<Map<String, Object>> transactions = new ArrayList<>();
        String sql = """
            SELECT receipt_number, from_account, to_account, amount, type, status, description, created_at 
            FROM transactions WHERE user_id = ? ORDER BY created_at DESC
        """;
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                Map<String, Object> transaction = new HashMap<>();
                transaction.put("receipt_number", rs.getString("receipt_number"));
                transaction.put("from_account", rs.getString("from_account"));
                transaction.put("to_account", rs.getString("to_account"));
                transaction.put("amount", rs.getDouble("amount"));
                transaction.put("type", rs.getString("type"));
                transaction.put("status", rs.getString("status"));
                transaction.put("description", rs.getString("description"));
                transaction.put("created_at", rs.getString("created_at"));
                transactions.add(transaction);
            }
        } catch (SQLException e) {
            System.err.println("❌ Transactions query error: " + e.getMessage());
        }
        return transactions;
    }
    
    public static List<Map<String, Object>> getAllTransactions() {
        List<Map<String, Object>> transactions = new ArrayList<>();
        String sql = """
            SELECT t.receipt_number, t.from_account, t.to_account, t.amount, t.type, t.status, 
                   t.description, t.created_at, u.username, u.full_name
            FROM transactions t
            JOIN users u ON t.user_id = u.id
            ORDER BY t.created_at DESC
        """;
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                Map<String, Object> transaction = new HashMap<>();
                transaction.put("receipt_number", rs.getString("receipt_number"));
                transaction.put("from_account", rs.getString("from_account"));
                transaction.put("to_account", rs.getString("to_account"));
                transaction.put("amount", rs.getDouble("amount"));
                transaction.put("type", rs.getString("type"));
                transaction.put("status", rs.getString("status"));
                transaction.put("description", rs.getString("description"));
                transaction.put("created_at", rs.getString("created_at"));
                transaction.put("username", rs.getString("username"));
                transaction.put("full_name", rs.getString("full_name"));
                transactions.add(transaction);
            }
        } catch (SQLException e) {
            System.err.println("❌ All transactions query error: " + e.getMessage());
        }
        return transactions;
    }
    
    public static Map<String, Object> getSystemStatistics() {
        Map<String, Object> stats = new HashMap<>();
        
        try {
            // Total users
            String usersSql = "SELECT COUNT(*) as total, COUNT(CASE WHEN role = 'admin' THEN 1 END) as admins FROM users WHERE status = 'active'";
            try (PreparedStatement pstmt = connection.prepareStatement(usersSql)) {
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    stats.put("total_users", rs.getInt("total"));
                    stats.put("admin_users", rs.getInt("admins"));
                    stats.put("client_users", rs.getInt("total") - rs.getInt("admins"));
                }
            }
            
            // Transaction stats
            String transSql = "SELECT COUNT(*) as total, COALESCE(SUM(amount), 0) as volume, COUNT(CASE WHEN status = 'completed' THEN 1 END) as completed FROM transactions";
            try (PreparedStatement pstmt = connection.prepareStatement(transSql)) {
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    stats.put("total_transactions", rs.getInt("total"));
                    stats.put("transaction_volume", rs.getDouble("volume"));
                    stats.put("completed_transactions", rs.getInt("completed"));
                }
            }
            
            // Recent activity (last 24 hours)
            String recentSql = "SELECT COUNT(*) as recent FROM transactions WHERE created_at >= datetime('now', '-1 day')";
            try (PreparedStatement pstmt = connection.prepareStatement(recentSql)) {
                ResultSet rs = pstmt.executeQuery();
                if (rs.next()) {
                    stats.put("recent_transactions", rs.getInt("recent"));
                }
            }
            
        } catch (SQLException e) {
            System.err.println("❌ Statistics query error: " + e.getMessage());
        }
        
        return stats;
    }
    
    public static void updateTransactionStatus(String digest, String status) {
        String sql = "UPDATE transactions SET status = ? WHERE digest = ?";
        
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            pstmt.setString(1, status);
            pstmt.setString(2, digest);
            pstmt.executeUpdate();
            System.out.println("✅ Updated transaction status: " + digest + " -> " + status);
        } catch (SQLException e) {
            System.err.println("❌ Transaction update error: " + e.getMessage());
        }
    }
    
    // Balance simulation methods
    public static double getAccountBalance(String account) {
        return accountBalances.getOrDefault(account, 0.0);
    }
    
    public static boolean validateTransfer(String fromAccount, String toAccount, double amount) {
        double fromBalance = getAccountBalance(fromAccount);
        double toBalance = getAccountBalance(toAccount);
        
        // Check if sender has sufficient funds
        if (fromBalance < amount) {
            System.out.println("❌ Insufficient funds: " + fromAccount + " has " + fromBalance + ", tried to send " + amount);
            return false;
        }
        
        // Check if recipient exists
        if (!accountBalances.containsKey(toAccount)) {
            System.out.println("❌ Recipient account not found: " + toAccount);
            return false;
        }
        
        return true;
    }
    
    public static void executeTransfer(String fromAccount, String toAccount, double amount) {
        if (validateTransfer(fromAccount, toAccount, amount)) {
            // Update balances
            accountBalances.put(fromAccount, accountBalances.get(fromAccount) - amount);
            accountBalances.put(toAccount, accountBalances.get(toAccount) + amount);
            
            System.out.println("✅ Transfer executed: " + fromAccount + " -> " + toAccount + " amount: " + amount);
            System.out.println("💰 New balances - " + fromAccount + ": " + accountBalances.get(fromAccount) + 
                              ", " + toAccount + ": " + accountBalances.get(toAccount));
        }
    }
}