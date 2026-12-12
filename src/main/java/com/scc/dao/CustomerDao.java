package com.scc.dao;

import com.scc.model.Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class CustomerDao {

    private static final String COLUMNS = "id, name, address, contact_number, status";

    public int addCustomer(String name, String address, String contactNumber) {
        String sql = "INSERT INTO customers(name, address, contact_number) VALUES(?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setString(1, name == null ? null : name.trim());
            pstmt.setString(2, address == null ? null : address.trim());
            pstmt.setString(3, contactNumber == null ? null : contactNumber.trim());
            pstmt.executeUpdate();

            try (ResultSet keys = pstmt.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        } catch (SQLException e) {
            System.err.println("Failed to add customer: " + e.getMessage());
            return -1;
        }
    }

    public boolean updateCustomer(int customerId, String name, String address, String contactNumber) {
        String sql = "UPDATE customers SET name = ?, address = ?, contact_number = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, name == null ? null : name.trim());
            pstmt.setString(2, address == null ? null : address.trim());
            pstmt.setString(3, contactNumber == null ? null : contactNumber.trim());
            pstmt.setInt(4, customerId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Failed to update customer #" + customerId + ": " + e.getMessage());
            return false;
        }
    }

    public Customer getCustomerById(int customerId) {
        List<Customer> found = query("SELECT " + COLUMNS + " FROM customers WHERE id = ?", customerId);
        return found.isEmpty() ? null : found.get(0);
    }

    public List<Customer> getAllCustomers() {
        return query("SELECT " + COLUMNS + " FROM customers ORDER BY id");
    }

    /** Finds customers whose name or contact number contains the keyword. */
    public List<Customer> searchCustomers(String keyword) {
        String safeKeyword = keyword == null ? "" : keyword.trim();
        String like = "%" + escapeLike(safeKeyword) + "%";
        return query(
                "SELECT " + COLUMNS + " FROM customers WHERE name LIKE ? ESCAPE '!' OR contact_number LIKE ? ESCAPE '!' ORDER BY id",
                like, like);
    }

    private String escapeLike(String input) {
        return input
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    private List<Customer> query(String sql, Object... params) {
        List<Customer> customers = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                pstmt.setObject(i + 1, params[i]);
            }

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    customers.add(new Customer(
                            rs.getInt("id"),
                            rs.getString("name"),
                            rs.getString("address"),
                            rs.getString("contact_number")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Database query failed: " + e.getMessage());
        }
        return customers;
    }
}