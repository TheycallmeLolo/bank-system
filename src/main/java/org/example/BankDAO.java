package org.example;

import java.sql.*;

public class BankDAO {

    // 1. Log an operation (SUCCESS or ERROR) into the history table
    public void addHistory(int userId, String status, String message) {
        String sql = "INSERT INTO history (user_id, status, message) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            stmt.setString(2, status);
            stmt.setString(3, message);
            stmt.executeUpdate();

        } catch (SQLException e) {
            System.out.println("Database Error (History): " + e.getMessage());
        }
    }

    // 2. Create a new account and return the auto-generated Identity ID
    public int createAccount(String userName, String password, long initialBalance) throws SQLException {
        if (userName == null || userName.trim().isEmpty()) {
            throw new IllegalArgumentException("User name cannot be empty.");
        }
        if (password == null || password.length() < 4) {
            throw new IllegalArgumentException("Password must be at least 4 characters long.");
        }
        if (initialBalance < 0) {
            throw new IllegalArgumentException("Initial balance cannot be negative.");
        }

        String sql = "INSERT INTO users (userName, password, balance) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, userName.trim());
            stmt.setString(2, password);
            stmt.setLong(3, initialBalance);
            stmt.executeUpdate();

            try (ResultSet rs = stmt.getGeneratedKeys()) {
                if (rs.next()) {
                    int newId = rs.getInt(1);
                    addHistory(newId, "SUCCESS", "Account created with initial balance " + initialBalance);
                    return newId;
                }
            }
        }
        throw new SQLException("Failed to create account, no ID obtained.");
    }

    // 3. Verify user login credentials
    public boolean checkLogin(int userId, String password) throws SQLException {
        String sql = "SELECT password FROM users WHERE userId = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String dbPassword = rs.getString("password");
                    if (dbPassword.equals(password)) {
                        return true;
                    } else {
                        addHistory(userId, "ERROR", "Failed login attempt (Wrong password)");
                    }
                }
            }
        }
        return false;
    }

    // 4. Deposit money into an account
    public void deposit(int userId, long amount) throws SQLException {
        if (amount <= 0) {
            addHistory(userId, "ERROR", "Failed deposit of invalid amount: " + amount);
            throw new IllegalArgumentException("Amount must be greater than 0.");
        }

        String sql = "UPDATE users SET balance = balance + ? WHERE userId = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, amount);
            stmt.setInt(2, userId);
            stmt.executeUpdate();

            addHistory(userId, "SUCCESS", "Deposited +" + amount);
            System.out.println("Deposit Done! Added: " + amount);
        }
    }

    // 5. Withdraw money from an account
    public void withdraw(int userId, long amount) throws SQLException {
        if (amount <= 0) {
            addHistory(userId, "ERROR", "Failed withdrawal of invalid amount: " + amount);
            throw new IllegalArgumentException("Amount must be greater than 0.");
        }

        long currentBalance = getBalance(userId);
        if (amount > currentBalance) {
            addHistory(userId, "ERROR", "Failed withdrawal of " + amount + " (Insufficient balance)");
            throw new IllegalArgumentException("Insufficient balance! Your balance is: " + currentBalance);
        }

        String sql = "UPDATE users SET balance = balance - ? WHERE userId = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, amount);
            stmt.setInt(2, userId);
            stmt.executeUpdate();

            addHistory(userId, "SUCCESS", "Withdrew -" + amount);
            System.out.println("Withdraw Done! Deducted: " + amount);
        }
    }

    // 6. Transfer money between two accounts using a strict Atomic Database Transaction
    public void transfer(int senderId, int recipientId, long amount) throws SQLException {
        if (senderId == recipientId) {
            addHistory(senderId, "ERROR", "Failed self-transfer attempt");
            throw new IllegalArgumentException("Cannot transfer to your own account.");
        }
        if (amount <= 0) {
            addHistory(senderId, "ERROR", "Failed transfer of invalid amount: " + amount);
            throw new IllegalArgumentException("Amount must be greater than 0.");
        }

        // Atomic check & deduct in one query (prevents negative balance & race conditions)
        String deductSql = "UPDATE users SET balance = balance - ? WHERE userId = ? AND balance >= ?";
        String addSql = "UPDATE users SET balance = balance + ? WHERE userId = ?";
        String historySql = "INSERT INTO history (user_id, status, message) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            // Start Transaction
            conn.setAutoCommit(false);

            try {
                // Step 1: Deduct from sender (only if balance is enough)
                try (PreparedStatement deductStmt = conn.prepareStatement(deductSql)) {
                    deductStmt.setLong(1, amount);
                    deductStmt.setInt(2, senderId);
                    deductStmt.setLong(3, amount);

                    int senderRowsAffected = deductStmt.executeUpdate();
                    if (senderRowsAffected == 0) {
                        throw new IllegalArgumentException("Insufficient balance or sender account not found!");
                    }
                }


                // Step 2: Add to recipient (verify recipient actually exists and got updated)
                try (PreparedStatement addStmt = conn.prepareStatement(addSql)) {
                    addStmt.setLong(1, amount);
                    addStmt.setInt(2, recipientId);

                    int recipientRowsAffected = addStmt.executeUpdate();
                    if (recipientRowsAffected == 0) {
                        // Forces immediate rollback so sender gets their money back!
                        throw new IllegalArgumentException("Recipient ID (" + recipientId + ") not found!");
                    }
                }

                // Step 3: Save both history logs INSIDE the exact same transaction
                try (PreparedStatement histStmt = conn.prepareStatement(historySql)) {
                    // Sender log
                    histStmt.setInt(1, senderId);
                    histStmt.setString(2, "SUCCESS");
                    histStmt.setString(3, "Transferred -" + amount + " to ID " + recipientId);
                    histStmt.executeUpdate();

                    // Recipient log
                    histStmt.setInt(1, recipientId);
                    histStmt.setString(2, "SUCCESS");
                    histStmt.setString(3, "Received +" + amount + " from ID " + senderId);
                    histStmt.executeUpdate();
                }

                // Step 4: Everything succeeded -> Commit all changes permanently!
                conn.commit();
                System.out.println("Transfer of " + amount + " to ID " + recipientId + " completed successfully!");

            } catch (Exception e) {
                // ANY error in Step 1, 2, or 3 triggers a full rollback!
                conn.rollback();

                // Log the failed transfer safely in a separate auto-committed call
                addHistory(senderId, "ERROR", "Transfer of " + amount + " to ID " + recipientId + " failed & rolled back: " + e.getMessage());

                // Re-throw the original exception to notify Main
                if (e instanceof SQLException) {
                    throw (SQLException) e;
                } else if (e instanceof RuntimeException) {
                    throw (RuntimeException) e;
                } else {
                    throw new SQLException("Transaction failed and rolled back.", e);
                }
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }


    // 7. Display account details
    public void showAccountDetails(int userId) throws SQLException {
        String sql = "SELECT userId, userName, balance FROM users WHERE userId = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    System.out.println("\n--- Account Details ---");
                    System.out.println("Account ID: " + rs.getInt("userId"));
                    System.out.println("User Name:  " + rs.getString("userName"));
                    System.out.println("Balance:    " + rs.getLong("balance"));
                    System.out.println("-----------------------");
                }
            }
        }
    }

    // 8. Display the last 10 operations from the database
    public void showHistory(int userId) throws SQLException {
        String sql = "SELECT TOP 10 status, message, createdAt FROM history WHERE user_id = ? ORDER BY historyId DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                System.out.println("\n=== Last 10 Operations (ID: " + userId + ") ===");
                int count = 1;
                while (rs.next()) {
                    String status = rs.getString("status");
                    String msg = rs.getString("message");
                    Timestamp time = rs.getTimestamp("createdAt");
                    System.out.println(count++ + ". [" + time + "] [" + status + "] " + msg);
                }
                if (count == 1) {
                    System.out.println("No operations found.");
                }
                System.out.println("==========================================");
            }
        }
    }

    // Private helper methods
    private long getBalance(int userId) throws SQLException {
        String sql = "SELECT balance FROM users WHERE userId = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("balance");
                }
            }
        }
        return 0;
    }

    private boolean accountExists(int userId) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE userId = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }
}