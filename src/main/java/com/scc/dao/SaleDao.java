package com.scc.dao;

import com.scc.model.SaleReceipt;
import com.scc.model.SaleRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class SaleDao {

    /** One row per sold item, joined with the cashier, customer and medicine names. */
    private static final String SELECT_RECORDS = """
            SELECT s.id, s.sale_date, u.username AS cashier, COALESCE(c.name, 'Walk-in Customer') AS customer,
                   m.name AS medicine, si.quantity, si.unit_price, si.quantity * si.unit_price AS line_total,
                   s.sale_status
            FROM sales s
            JOIN sale_items si ON si.sale_id = s.id
            JOIN medicines m ON m.id = si.medicine_id
            JOIN users u ON u.id = s.cashier_id
            LEFT JOIN customers c ON c.id = s.customer_id
            """;

    /**
     * Sells 'quantity' units of one medicine as a single all-or-nothing transaction:
     * stock is reduced, a sales row and a sale_items row are written, or nothing changes.
     * customerId may be null for a walk-in customer.
     * Returns a receipt, or null if the medicine/customer is missing or inactive, the medicine is expired,
     * stock is too low, or a database error occurred.
     */
    public SaleReceipt processSale(int cashierId, Integer customerId, int medicineId, int quantity) {
        if (quantity <= 0) {
            return null;
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String name;
                double price;
                try (PreparedStatement ps = conn.prepareStatement("SELECT name, price FROM medicines WHERE id = ?")) {
                    ps.setInt(1, medicineId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return null;
                        }
                        name = rs.getString("name");
                        price = rs.getDouble("price");
                    }
                }

                String customerName = "Walk-in Customer";
                if (customerId != null) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT name FROM customers WHERE id = ? AND status = 'ACTIVE'")) {
                        ps.setInt(1, customerId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                conn.rollback();
                                return null;
                            }
                            customerName = rs.getString("name");
                        }
                    }
                }

                // One UPDATE enforces every selling rule: enough stock (never negative), ACTIVE, and not expired.
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE medicines SET stock = stock - ? WHERE id = ? AND stock >= ? AND status = 'ACTIVE' "
                                + "AND (expiry_date IS NULL OR expiry_date >= date('now','localtime'))")) {
                    ps.setInt(1, quantity);
                    ps.setInt(2, medicineId);
                    ps.setInt(3, quantity);
                    if (ps.executeUpdate() == 0) {
                        conn.rollback();
                        return null;
                    }
                }

                double total = Math.round(price * quantity * 100.0) / 100.0;
                int saleId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO sales(cashier_id, customer_id, sale_date, total) "
                                + "VALUES(?, ?, datetime('now','localtime'), ?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, cashierId);
                    if (customerId == null) {
                        ps.setNull(2, Types.INTEGER);
                    } else {
                        ps.setInt(2, customerId);
                    }
                    ps.setDouble(3, total);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        saleId = keys.next() ? keys.getInt(1) : -1;
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO sale_items(sale_id, medicine_id, quantity, unit_price) VALUES(?, ?, ?, ?)")) {
                    ps.setInt(1, saleId);
                    ps.setInt(2, medicineId);
                    ps.setInt(3, quantity);
                    ps.setDouble(4, price);
                    ps.executeUpdate();
                }

                String saleDate;
                try (PreparedStatement ps = conn.prepareStatement("SELECT sale_date FROM sales WHERE id = ?")) {
                    ps.setInt(1, saleId);
                    try (ResultSet rs = ps.executeQuery()) {
                        saleDate = rs.next() ? rs.getString("sale_date") : "";
                    }
                }

                conn.commit();
                return new SaleReceipt(saleId, saleDate, customerName, name, quantity, price, total);
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
            return null;
        }
    }

    /**
     * Marks a PAID sale as 'REFUNDED' or 'VOIDED' and puts the sold units back into stock, all in one transaction.
     * Returns false if the sale does not exist, is not PAID any more, or the new status is not allowed.
     */
    public boolean updateSaleStatus(int saleId, String newStatus) {
        if (!newStatus.equals("REFUNDED") && !newStatus.equals("VOIDED")) {
            return false;
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // The "sale_status = 'PAID'" condition also stops a sale from being refunded or voided twice.
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE sales SET sale_status = ? WHERE id = ? AND sale_status = 'PAID'")) {
                    ps.setString(1, newStatus);
                    ps.setInt(2, saleId);
                    if (ps.executeUpdate() == 0) {
                        conn.rollback();
                        return false;
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE medicines SET stock = stock + (SELECT COALESCE(SUM(si.quantity), 0) FROM sale_items si "
                                + "WHERE si.sale_id = ? AND si.medicine_id = medicines.id) "
                                + "WHERE id IN (SELECT medicine_id FROM sale_items WHERE sale_id = ?)")) {
                    ps.setInt(1, saleId);
                    ps.setInt(2, saleId);
                    ps.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
            return false;
        }
    }

    /** Permanently deletes a sale (and its items) but only if it is VOIDED. Returns true if it was deleted. */
    public boolean deleteVoidedSale(int saleId) {
        String sql = "DELETE FROM sales WHERE id = ? AND sale_status = 'VOIDED'";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, saleId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
            return false;
        }
    }

    public SaleRecord getSaleById(int saleId) {
        List<SaleRecord> found = query("WHERE s.id = ?", String.valueOf(saleId));
        return found.isEmpty() ? null : found.get(0);
    }

    public List<SaleRecord> getAllSales() {
        return query("");
    }

    public List<SaleRecord> getSalesByStatus(String status) {
        return query("WHERE s.sale_status = ?", status);
    }

    public List<SaleRecord> getSalesByCashier(int cashierId) {
        return query("WHERE s.cashier_id = ?", String.valueOf(cashierId));
    }

    public List<SaleRecord> getSalesByCustomer(int customerId) {
        return query("WHERE s.customer_id = ?", String.valueOf(customerId));
    }

    /** Finds sales whose medicine or customer name contains the keyword. */
    public List<SaleRecord> searchSales(String keyword) {
        String like = "%" + keyword + "%";
        return query("WHERE m.name LIKE ? OR c.name LIKE ?", like, like);
    }

    /** All sales in one month. yearMonth must look like "2026-12". */
    public List<SaleRecord> getMonthlySales(String yearMonth) {
        return query("WHERE strftime('%Y-%m', s.sale_date) = ?", yearMonth);
    }

    private List<SaleRecord> query(String where, String... params) {
        List<SaleRecord> sales = new ArrayList<>();
        String sql = SELECT_RECORDS + where + " ORDER BY s.id DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                pstmt.setString(i + 1, params[i]);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    sales.add(new SaleRecord(rs.getInt("id"), rs.getString("sale_date"), rs.getString("cashier"),
                            rs.getString("customer"), rs.getString("medicine"), rs.getInt("quantity"),
                            rs.getDouble("unit_price"), rs.getDouble("line_total"), rs.getString("sale_status")));
                }
            }
        } catch (SQLException e) {
            System.err.println("FAILED: " + e.getMessage());
        }
        return sales;
    }
}