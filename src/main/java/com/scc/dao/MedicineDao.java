package com.scc.dao;

import com.scc.model.Medicine;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class MedicineDao {

    private static final String COLUMNS = "id, name, category, price, stock, expiry_date, status";

    /** Adds a new (ACTIVE) medicine. Returns its generated ID, or -1 if it failed (e.g. duplicate name). */
    public int addMedicine(String name, String category, double price, int stock, String expiryDate) {
        String sql = "INSERT INTO medicines(name, category, price, stock, expiry_date) VALUES(?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setString(1, name);
            pstmt.setString(2, category);
            pstmt.setDouble(3, price);
            pstmt.setInt(4, stock);
            pstmt.setString(5, expiryDate);
            pstmt.executeUpdate();
            try (ResultSet keys = pstmt.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
            return -1;
        }
    }

    /** Updates a medicine's name, category, price and expiry date. Returns true if a row was updated. */
    public boolean updateMedicine(int medicineId, String name, String category, double price, String expiryDate) {
        String sql = "UPDATE medicines SET name = ?, category = ?, price = ?, expiry_date = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, name);
            pstmt.setString(2, category);
            pstmt.setDouble(3, price);
            pstmt.setString(4, expiryDate);
            pstmt.setInt(5, medicineId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
            return false;
        }
    }

    /** Adds 'quantity' units to a medicine's stock. Returns true if the medicine exists and was updated. */
    public boolean addStock(int medicineId, int quantity) {
        if (quantity <= 0) {
            return false;
        }
        String sql = "UPDATE medicines SET stock = stock + ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, quantity);
            pstmt.setInt(2, medicineId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
            return false;
        }
    }

    /** Sets a medicine's status to 'ACTIVE' or 'INACTIVE' (deactivated medicines can no longer be sold). */
    public boolean setStatus(int medicineId, String status) {
        String sql = "UPDATE medicines SET status = ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, status);
            pstmt.setInt(2, medicineId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
            return false;
        }
    }

    /** Deactivates every ACTIVE medicine whose expiry date has passed. Returns how many were deactivated. */
    public int deactivateExpired() {
        String sql = "UPDATE medicines SET status = 'INACTIVE' "
                + "WHERE status = 'ACTIVE' AND expiry_date IS NOT NULL AND expiry_date < date('now','localtime')";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            return stmt.executeUpdate(sql);
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
            return 0;
        }
    }

    public Medicine getMedicineById(int medicineId) {
        List<Medicine> found = query("SELECT " + COLUMNS + " FROM medicines WHERE id = ?", String.valueOf(medicineId));
        return found.isEmpty() ? null : found.get(0);
    }

    public List<Medicine> getAllMedicines() {
        return query("SELECT " + COLUMNS + " FROM medicines ORDER BY id");
    }

    /** Medicines that can be sold right now: ACTIVE, in stock and not expired. */
    public List<Medicine> getAvailableMedicines() {
        return query("SELECT " + COLUMNS + " FROM medicines WHERE status = 'ACTIVE' AND stock > 0 "
                + "AND (expiry_date IS NULL OR expiry_date >= date('now','localtime')) ORDER BY name");
    }

    /** Finds medicines whose name or category contains the keyword. */
    public List<Medicine> searchMedicines(String keyword) {
        String like = "%" + keyword + "%";
        return query("SELECT " + COLUMNS + " FROM medicines WHERE name LIKE ? OR category LIKE ? ORDER BY name",
                like, like);
    }

    /** ACTIVE medicines that are already expired or will expire within the given number of days. */
    public List<Medicine> getExpiringMedicines(int days) {
        return query("SELECT " + COLUMNS + " FROM medicines WHERE status = 'ACTIVE' AND expiry_date IS NOT NULL "
                        + "AND expiry_date <= date('now','localtime', ?) ORDER BY expiry_date",
                "+" + days + " days");
    }

    private List<Medicine> query(String sql, String... params) {
        List<Medicine> medicines = new ArrayList<>();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                pstmt.setString(i + 1, params[i]);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    medicines.add(new Medicine(rs.getInt("id"), rs.getString("name"), rs.getString("category"),
                            rs.getDouble("price"), rs.getInt("stock"), rs.getString("expiry_date"),
                            rs.getString("status")));
                }
            }
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
        }
        return medicines;
    }
}