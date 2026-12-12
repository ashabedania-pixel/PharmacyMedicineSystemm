package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.MedicineDao;
import com.scc.dao.UserDao;
import com.scc.model.Medicine;
import com.scc.model.User;

import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;

public class PharmacistMenu {
    private static final int EXPIRY_WARNING_DAYS = 30;

    private final UserDao userDao;
    private final ActivityLogDao logDao;
    private final MedicineDao medicineDao = new MedicineDao();
    private final Scanner sc;

    public PharmacistMenu(UserDao userDao, ActivityLogDao logDao, Scanner sc) {
        this.userDao = userDao;
        this.logDao = logDao;
        this.sc = sc;
    }

    public void show(User user) {
        boolean running = true;
        while (running) {
            System.out.println("\n===== PHARMACIST MENU (" + user.username() + ") =====");
            System.out.println("1. View All Medicines (stock and expiry)");
            System.out.println("2. Search Medicines");
            System.out.println("3. Register New Medicine");
            System.out.println("4. Update Medicine Details / Price");
            System.out.println("5. Add Stock");
            System.out.println("6. Deactivate / Reactivate Medicine");
            System.out.println("7. Expiry Monitor");
            System.out.println("0. Logout");
            System.out.print("Select an Option: ");

            switch (sc.nextLine().trim()) {
                case "1" -> MedicineTable.print("ALL MEDICINES", medicineDao.getAllMedicines());
                case "2" -> searchMedicines();
                case "3" -> registerMedicine(user);
                case "4" -> updateMedicine(user);
                case "5" -> addStock(user);
                case "6" -> changeStatus(user);
                case "7" -> expiryMonitor(user);
                case "0" -> running = false;
                default -> System.out.println("Invalid option!");
            }
        }
    }

    private void searchMedicines() {
        String keyword = ConsoleInput.readRequired(sc, "Enter medicine name or category to search: ");
        MedicineTable.print("SEARCH RESULTS FOR \"" + keyword + "\"", medicineDao.searchMedicines(keyword));
    }

    private void registerMedicine(User user) {
        String name = ConsoleInput.readRequired(sc, "Medicine Name (0 to cancel): ");
        if (name.equals("0")) {
            System.out.println("Registration cancelled.");
            return;
        }
        String category = ConsoleInput.readOptional(sc, "Category (Enter for General): ");
        if (category.isEmpty()) {
            category = "General";
        }
        double price = ConsoleInput.readPrice(sc, "Unit Price: ");
        int stock = ConsoleInput.readNonNegativeInt(sc, "Initial Stock Quantity: ");
        String expiry = readNotExpiredDate("Expiry Date (yyyy-MM-dd): ");

        int id = medicineDao.addMedicine(name, category, price, stock, expiry);
        if (id == -1) {
            System.out.println("Registration failed. A medicine with that name may already exist.");
            return;
        }
        System.out.println("Medicine registered with ID " + id + ".");
        logDao.logActivity(user.id(), user.username(), "MEDICINE_REGISTERED",
                "Registered medicine #" + id + " '" + name + "' (price " + String.format("%.2f", price)
                        + ", stock " + stock + ", expires " + expiry + ")");
    }

    private void updateMedicine(User user) {
        Medicine m = pickMedicine("Enter Medicine ID to update (0 to cancel): ");
        if (m == null) {
            System.out.println("Update cancelled.");
            return;
        }

        System.out.println("Press Enter on any field to keep its current value.");
        String name = ConsoleInput.readOrKeep(sc, "Name", m.name());
        String category = ConsoleInput.readOrKeep(sc, "Category", m.category());
        double price = ConsoleInput.readPriceOrKeep(sc, "Unit Price", m.price());
        String expiry = ConsoleInput.readDateOrKeep(sc, "Expiry Date (yyyy-MM-dd)", m.expiryDate());

        if (!medicineDao.updateMedicine(m.id(), name, category, price, expiry)) {
            System.out.println("Update failed. The name may already be used by another medicine.");
            return;
        }
        System.out.println("Medicine ID " + m.id() + " updated.");
        logDao.logActivity(user.id(), user.username(), "MEDICINE_UPDATED",
                "Updated medicine #" + m.id() + " '" + name + "'");
        if (price != m.price()) {
            logDao.logActivity(user.id(), user.username(), "PRICE_CHANGED",
                    "Medicine #" + m.id() + " '" + name + "' price " + String.format("%.2f", m.price())
                            + " -> " + String.format("%.2f", price));
        }
    }

    private void addStock(User user) {
        Medicine m = pickMedicine("Enter Medicine ID to restock (0 to cancel): ");
        if (m == null) {
            System.out.println("Restock cancelled.");
            return;
        }

        int quantity;
        while (true) {
            quantity = ConsoleInput.readInt(sc, "Quantity to add (0 to cancel): ");
            if (quantity == 0) {
                System.out.println("Restock cancelled.");
                return;
            }
            if (quantity > 0) {
                break;
            }
            System.out.println("Quantity must be a positive number.");
        }

        if (medicineDao.addStock(m.id(), quantity)) {
            System.out.println(quantity + " units added. New stock: " + (m.stock() + quantity) + ".");
            logDao.logActivity(user.id(), user.username(), "STOCK_UPDATED",
                    "Added " + quantity + " units to medicine #" + m.id() + " '" + m.name() + "' (stock "
                            + m.stock() + " -> " + (m.stock() + quantity) + ")");
        } else {
            System.out.println("Restock failed.");
        }
    }

    private void changeStatus(User user) {
        Medicine m = pickMedicine("Enter Medicine ID to deactivate/reactivate (0 to cancel): ");
        if (m == null) {
            System.out.println("Cancelled.");
            return;
        }

        boolean deactivating = m.status().equals("ACTIVE");
        if (!deactivating && m.isExpired()) {
            System.out.println("Cannot reactivate an expired medicine. Update its expiry date first.");
            return;
        }

        String verb = deactivating ? "Deactivate" : "Reactivate";
        if (!ConsoleInput.confirm(sc, verb + " '" + m.name() + "'?")) {
            System.out.println("Cancelled.");
            return;
        }

        String newStatus = deactivating ? "INACTIVE" : "ACTIVE";
        if (medicineDao.setStatus(m.id(), newStatus)) {
            System.out.println("Medicine ID " + m.id() + " is now " + newStatus + ".");
            logDao.logActivity(user.id(), user.username(),
                    deactivating ? "MEDICINE_DEACTIVATED" : "MEDICINE_REACTIVATED",
                    verb + "d medicine #" + m.id() + " '" + m.name() + "'");
        } else {
            System.out.println("Status change failed.");
        }
    }

    /** Lists ACTIVE medicines that are expired or close to expiring, and offers to deactivate the expired ones. */
    private void expiryMonitor(User user) {
        List<Medicine> list = medicineDao.getExpiringMedicines(EXPIRY_WARNING_DAYS);
        MedicineTable.print("EXPIRED OR EXPIRING WITHIN " + EXPIRY_WARNING_DAYS + " DAYS (ACTIVE MEDICINES)", list);

        long expired = list.stream().filter(Medicine::isExpired).count();
        if (expired > 0 && ConsoleInput.confirm(sc, "Deactivate the " + expired + " expired medicine(s) now?")) {
            int count = medicineDao.deactivateExpired();
            System.out.println(count + " expired medicine(s) deactivated.");
            logDao.logActivity(user.id(), user.username(), "MEDICINE_DEACTIVATED",
                    "Deactivated " + count + " expired medicine(s)");
        }
    }

    private Medicine pickMedicine(String prompt) {
        List<Medicine> all = medicineDao.getAllMedicines();
        MedicineTable.print("ALL MEDICINES", all);
        if (all.isEmpty()) {
            return null;
        }
        while (true) {
            int id = ConsoleInput.readInt(sc, prompt);
            if (id == 0) {
                return null;
            }
            Medicine m = medicineDao.getMedicineById(id);
            if (m != null) {
                return m;
            }
            System.out.println("ID " + id + " does not exist. Try again.");
        }
    }

    private String readNotExpiredDate(String prompt) {
        while (true) {
            String date = ConsoleInput.readDate(sc, prompt);
            if (!LocalDate.parse(date).isBefore(LocalDate.now())) {
                return date;
            }
            System.out.println("That date has already passed. Expired medicines cannot be registered.");
        }
    }
}