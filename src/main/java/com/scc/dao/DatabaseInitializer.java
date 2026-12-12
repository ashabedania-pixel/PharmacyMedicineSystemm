package com.scc.dao;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseInitializer {

    public static void initialize() {
        String users = """
                CREATE TABLE IF NOT EXISTS users (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    username TEXT NOT NULL UNIQUE,
                    password TEXT NOT NULL,
                    roles TEXT NOT NULL CHECK (roles IN ('ADMIN','PHARMACIST','CASHIER')),
                    status TEXT NOT NULL DEFAULT 'PENDING'
                )""";

        String medicines = """
                CREATE TABLE IF NOT EXISTS medicines (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE,
                    category TEXT NOT NULL DEFAULT 'General',
                    price REAL NOT NULL CHECK (price >= 0),
                    stock INTEGER NOT NULL DEFAULT 0 CHECK (stock >= 0),
                    expiry_date TEXT,
                    status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','INACTIVE'))
                )""";

        String customers = """
                CREATE TABLE IF NOT EXISTS customers (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    address TEXT NOT NULL DEFAULT '',
                    contact_number TEXT NOT NULL DEFAULT '',
                    status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','INACTIVE'))
                )""";

        String sales = """
                CREATE TABLE IF NOT EXISTS sales (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    cashier_id INTEGER NOT NULL,
                    customer_id INTEGER,
                    sale_date TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    total REAL NOT NULL DEFAULT 0,
                    sale_status TEXT NOT NULL DEFAULT 'PAID' CHECK (sale_status IN ('PAID','REFUNDED','VOIDED')),
                    FOREIGN KEY (cashier_id) REFERENCES users(id),
                    FOREIGN KEY (customer_id) REFERENCES customers(id)
                )""";

        String saleItems = """
                CREATE TABLE IF NOT EXISTS sale_items (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    sale_id INTEGER NOT NULL,
                    medicine_id INTEGER NOT NULL,
                    quantity INTEGER NOT NULL CHECK (quantity > 0),
                    unit_price REAL NOT NULL,
                    FOREIGN KEY (sale_id) REFERENCES sales(id) ON DELETE CASCADE,
                    FOREIGN KEY (medicine_id) REFERENCES medicines(id)
                )""";

        String activityLogs = """
                CREATE TABLE IF NOT EXISTS activity_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER NOT NULL,
                    username TEXT NOT NULL,
                    action_type TEXT NOT NULL,
                    description TEXT NOT NULL DEFAULT '',
                    timestamp TEXT NOT NULL DEFAULT (datetime('now','localtime')),
                    FOREIGN KEY (user_id) REFERENCES users(id)
                )""";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            // Parent tables first, so foreign keys always have something to point to.
            stmt.execute(users);
            stmt.execute(medicines);
            stmt.execute(customers);
            stmt.execute(sales);
            stmt.execute(saleItems);
            stmt.execute(activityLogs);

            addColumnIfMissing(conn, "medicines", "category", "TEXT NOT NULL DEFAULT 'General'");
            addColumnIfMissing(conn, "medicines", "expiry_date", "TEXT");
            addColumnIfMissing(conn, "medicines", "status",
                    "TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','INACTIVE'))");
            addColumnIfMissing(conn, "sales", "customer_id", "INTEGER REFERENCES customers(id)");
            addColumnIfMissing(conn, "sales", "sale_status",
                    "TEXT NOT NULL DEFAULT 'PAID' CHECK (sale_status IN ('PAID','REFUNDED','VOIDED'))");
        } catch (SQLException e) {
            System.err.println("Database initialization failed: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void addColumnIfMissing(Connection conn, String table, String column, String definition)
            throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    return;
                }
            }
        }
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }
}