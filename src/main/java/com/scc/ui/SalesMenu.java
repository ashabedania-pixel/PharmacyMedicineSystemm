package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.SaleDao;
import com.scc.model.SaleRecord;
import com.scc.model.User;

import java.util.Collections;
import java.util.List;
import java.util.Scanner;

public class SalesMenu {
    private final SaleDao saleDao = new SaleDao();
    private final ActivityLogDao logDao;
    private final Scanner sc;

    public SalesMenu(ActivityLogDao logDao, Scanner sc) {
        this.logDao = logDao;
        this.sc = sc;
    }

    public void show(User admin) {
        boolean running = true;
        while (running) {
            System.out.println("\n===== SALES RECORDS =====");
            System.out.println("1. View All Sales");
            System.out.println("2. Search Sales (medicine or customer name)");
            System.out.println("3. Update Sale Status (Refund / Void)");
            System.out.println("4. Delete a Voided Sale");
            System.out.println("0. Back");
            System.out.print("Select an Option: ");

            switch (sc.nextLine().trim()) {
                case "1" -> SaleTable.print("ALL SALES", saleDao.getAllSales());
                case "2" -> search();
                case "3" -> updateStatus(admin);
                case "4" -> deleteVoided(admin);
                case "0" -> running = false;
                default -> System.out.println("Invalid option!");
            }
        }
    }

    /** Lists every sale in the chosen month and totals only the PAID ones. */
    public void monthlyReport() {
        String month = ConsoleInput.readMonth(sc, "Enter month to report (yyyy-MM): ");
        List<SaleRecord> sales = saleDao.getMonthlySales(month);
        Collections.reverse(sales); // oldest first reads better in a report

        SaleTable.print("MONTHLY SALES REPORT - " + month, sales);

        double paidTotal = 0;
        int paidUnits = 0;
        int paid = 0;
        int refunded = 0;
        int voided = 0;
        for (SaleRecord s : sales) {
            switch (s.status()) {
                case "PAID" -> {
                    paid++;
                    paidTotal += s.total();
                    paidUnits += s.quantity();
                }
                case "REFUNDED" -> refunded++;
                case "VOIDED" -> voided++;
                default -> { }
            }
        }
        System.out.println("PAID sales    : " + paid + " (" + paidUnits + " units)");
        System.out.println("REFUNDED sales: " + refunded);
        System.out.println("VOIDED sales  : " + voided);
        System.out.printf("TOTAL REVENUE : %.2f (PAID sales only)%n", paidTotal);
    }

    private void search() {
        String keyword = ConsoleInput.readRequired(sc, "Enter medicine or customer name to search: ");
        SaleTable.print("SEARCH RESULTS FOR \"" + keyword + "\"", saleDao.searchSales(keyword));
    }

    private void updateStatus(User admin) {
        SaleTable.print("ALL SALES", saleDao.getAllSales());

        SaleRecord sale;
        while (true) {
            int id = ConsoleInput.readInt(sc, "Enter Sale ID to update (0 to cancel): ");
            if (id == 0) {
                System.out.println("Update cancelled.");
                return;
            }
            sale = saleDao.getSaleById(id);
            if (sale == null) {
                System.out.println("Sale ID " + id + " does not exist. Try again.");
            } else if (!sale.status().equals("PAID")) {
                System.out.println("Sale ID " + id + " is already " + sale.status() + ". Only PAID sales can be changed.");
            } else {
                break;
            }
        }

        String newStatus;
        while (true) {
            System.out.print("New status [1] REFUNDED  [2] VOIDED  (0 to cancel): ");
            String choice = sc.nextLine().trim();
            if (choice.equals("0")) {
                System.out.println("Update cancelled.");
                return;
            } else if (choice.equals("1")) {
                newStatus = "REFUNDED";
                break;
            } else if (choice.equals("2")) {
                newStatus = "VOIDED";
                break;
            }
            System.out.println("Invalid choice!");
        }

        if (!ConsoleInput.confirm(sc, "Mark sale #" + sale.id() + " as " + newStatus + " and return the stock?")) {
            System.out.println("Update cancelled.");
            return;
        }

        if (saleDao.updateSaleStatus(sale.id(), newStatus)) {
            System.out.println("Sale ID " + sale.id() + " is now " + newStatus + ". Stock has been returned.");
            logDao.logActivity(admin.id(), admin.username(), "SALE_" + newStatus,
                    "Sale #" + sale.id() + " marked " + newStatus + " (" + sale.quantity() + " x "
                            + sale.medicineName() + " returned to stock)");
        } else {
            System.out.println("Update failed.");
        }
    }

    private void deleteVoided(User admin) {
        List<SaleRecord> voided = saleDao.getSalesByStatus("VOIDED");
        SaleTable.print("VOIDED SALES", voided);
        if (voided.isEmpty()) {
            return;
        }

        while (true) {
            int id = ConsoleInput.readInt(sc, "Enter Sale ID to delete permanently (0 to cancel): ");
            if (id == 0) {
                System.out.println("Delete cancelled.");
                return;
            }
            if (voided.stream().noneMatch(s -> s.id() == id)) {
                System.out.println("Sale ID " + id + " is not in the voided list. Try again.");
                continue;
            }
            if (!ConsoleInput.confirm(sc, "Permanently delete sale #" + id + "? This cannot be undone.")) {
                System.out.println("Delete cancelled.");
                return;
            }
            if (saleDao.deleteVoidedSale(id)) {
                System.out.println("Sale ID " + id + " deleted.");
                logDao.logActivity(admin.id(), admin.username(), "SALE_DELETED", "Deleted voided sale #" + id);
            } else {
                System.out.println("Delete failed.");
            }
            return;
        }
    }
}