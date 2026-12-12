package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.CustomerDao;
import com.scc.dao.MedicineDao;
import com.scc.dao.SaleDao;
import com.scc.dao.UserDao;
import com.scc.model.Customer;
import com.scc.model.Medicine;
import com.scc.model.SaleReceipt;
import com.scc.model.User;

import java.util.List;
import java.util.Scanner;

public class CashierMenu {
    private final UserDao userDao;
    private final ActivityLogDao logDao;
    private final MedicineDao medicineDao = new MedicineDao();
    private final CustomerDao customerDao = new CustomerDao();
    private final SaleDao saleDao = new SaleDao();
    private final CustomerMenu customerMenu;
    private final Scanner sc;

    public CashierMenu(UserDao userDao, ActivityLogDao logDao, Scanner sc) {
        this.userDao = userDao;
        this.logDao = logDao;
        this.sc = sc;
        this.customerMenu = new CustomerMenu(customerDao, logDao, sc);
    }

    public void show(User user) {
        boolean running = true;
        while (running) {
            System.out.println("\n===== CASHIER MENU (" + user.username() + ") =====");
            System.out.println("1. Process Sale");
            System.out.println("2. View Available Medicines");
            System.out.println("3. Search Medicine (availability and price)");
            System.out.println("4. Register New Customer");
            System.out.println("5. Search Customers");
            System.out.println("6. View Customer Purchase History");
            System.out.println("7. View My Sales");
            System.out.println("0. Logout");
            System.out.print("Select an Option: ");

            switch (sc.nextLine().trim()) {
                case "1" -> processSale(user);
                case "2" -> MedicineTable.print("AVAILABLE MEDICINES", medicineDao.getAvailableMedicines());
                case "3" -> searchMedicines();
                case "4" -> customerMenu.register(user);
                case "5" -> customerMenu.search();
                case "6" -> viewPurchaseHistory();
                case "7" -> SaleTable.print("MY SALES (" + user.username() + ")", saleDao.getSalesByCashier(user.id()));
                case "0" -> running = false;
                default -> System.out.println("Invalid option!");
            }
        }
    }

    private void searchMedicines() {
        String keyword = ConsoleInput.readRequired(sc, "Enter medicine name or category to search: ");
        MedicineTable.print("SEARCH RESULTS FOR \"" + keyword + "\"", medicineDao.searchMedicines(keyword));
    }

    private void viewPurchaseHistory() {
        int id = ConsoleInput.readInt(sc, "Enter Customer ID (0 to cancel): ");
        if (id == 0) {
            return;
        }
        Customer customer = customerDao.getCustomerById(id);
        if (customer == null) {
            System.out.println("Customer ID " + id + " does not exist.");
            return;
        }
        SaleTable.print("PURCHASE HISTORY OF " + customer.name().toUpperCase(),
                saleDao.getSalesByCustomer(customer.id()));
    }

    /** Sells one medicine to a walk-in or registered customer and prints the official receipt. */
    private void processSale(User cashier) {
        List<Medicine> available = medicineDao.getAvailableMedicines();
        MedicineTable.print("AVAILABLE MEDICINES", available);
        if (available.isEmpty()) {
            return;
        }

        Medicine medicine;
        while (true) {
            int id = ConsoleInput.readInt(sc, "Enter Medicine ID to sell (0 to cancel): ");
            if (id == 0) {
                System.out.println("Sale cancelled.");
                return;
            }
            medicine = medicineDao.getMedicineById(id);
            if (medicine == null) {
                System.out.println("Medicine ID " + id + " does not exist. Try again.");
            } else if (!medicine.status().equals("ACTIVE")) {
                System.out.println(medicine.name() + " is deactivated and cannot be sold.");
            } else if (medicine.isExpired()) {
                System.out.println(medicine.name() + " is EXPIRED (" + medicine.expiryDate() + ") and cannot be sold.");
            } else if (medicine.stock() == 0) {
                System.out.println(medicine.name() + " is out of stock.");
            } else {
                break;
            }
        }

        int quantity;
        while (true) {
            quantity = ConsoleInput.readInt(sc, "Enter Quantity (max " + medicine.stock() + ", 0 to cancel): ");
            if (quantity == 0) {
                System.out.println("Sale cancelled.");
                return;
            }
            if (quantity < 0) {
                System.out.println("Quantity must be a positive number.");
            } else if (quantity > medicine.stock()) {
                System.out.println("Only " + medicine.stock() + " in stock.");
            } else {
                break;
            }
        }

        Integer customerId = null;
        String customerLabel = "Walk-in Customer";
        while (true) {
            int id = ConsoleInput.readInt(sc, "Customer ID (0 for walk-in, -1 to cancel): ");
            if (id == -1) {
                System.out.println("Sale cancelled.");
                return;
            }
            if (id == 0) {
                break;
            }
            Customer customer = customerDao.getCustomerById(id);
            if (customer == null) {
                System.out.println("Customer ID " + id + " does not exist. Use 'Search Customers' to find the ID.");
            } else {
                customerId = customer.id();
                customerLabel = customer.name();
                break;
            }
        }

        double total = medicine.price() * quantity;
        System.out.printf("%nSELL %d x %s @ %.2f = %.2f to %s%n", quantity, medicine.name(), medicine.price(), total,
                customerLabel);
        if (!ConsoleInput.confirm(sc, "Confirm sale?")) {
            System.out.println("Sale cancelled.");
            return;
        }

        SaleReceipt receipt = saleDao.processSale(cashier.id(), customerId, medicine.id(), quantity);
        if (receipt == null) {
            System.out.println("Sale failed. Nothing was changed.");
            return;
        }

        SaleTable.printReceipt(receipt, cashier.username());
        logDao.logActivity(cashier.id(), cashier.username(), "SALE_COMPLETED",
                "Sale #" + receipt.saleId() + ": " + quantity + " x " + medicine.name() + " = "
                        + String.format("%.2f", receipt.total()) + " (" + receipt.customerName() + ")");
    }
}