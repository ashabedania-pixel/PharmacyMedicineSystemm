package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.UserDao;
import com.scc.model.ActivityLog;
import com.scc.model.Customer;
import com.scc.model.Medicine;
import com.scc.model.User;

import java.util.List;
import java.util.Scanner;
import java.util.Set;

public class AdminMenu {
    private final UserDao userDao;
    private final ActivityLogDao logDao;
    private final CustomerMenu customerMenu;
    private final SalesMenu salesMenu;
    private final Scanner sc;

    private static final Set<String> VALID_ROLES = Set.of("ADMIN", "PHARMACIST", "CASHIER");
    private static final Set<String> VALID_STATUSES = Set.of("APPROVED", "PENDING");

    public AdminMenu(UserDao userDao, ActivityLogDao logDao, Scanner sc,CustomerMenu customerMenu, SalesMenu salesMenu) {
        this.userDao = userDao;
        this.logDao = logDao;
        this.sc = sc;
        this.customerMenu = customerMenu;
        this.salesMenu = salesMenu;
    }

    public void show(User admin) {
        boolean running = true;
        while (running) {
            System.out.println("\n===== ADMIN MENU (" + admin.username() + ") =====");
            System.out.println("1. View All System Users");
            System.out.println("2. View Pending Registrations");
            System.out.println("3. Approve User Account");
            System.out.println("4. Update User Role and Status");
            System.out.println("5. Manage Customer Records");
            System.out.println("6. Manage Sales Records");
            System.out.println("7. Monthly Sales Report");
            System.out.println("8. View System Audit Logs");
            System.out.println("0. Logout");
            System.out.print("Select an Option: ");

            switch (sc.nextLine().trim()) {
                case "1" -> printUserTable("ALL SYSTEM USERS", userDao.getAllUsers());
                case "2" -> printUserTable("PENDING REGISTRATIONS", userDao.getPendingUser());
                case "3" -> approveUser(admin);
                case "4" -> updateUser(admin);
                case "5" -> customerMenu.show(admin);
                case "6" -> salesMenu.show(admin);
                case "7" -> salesMenu.monthlyReport();
                case "8" -> viewAuditLogsMenu();
                case "0" -> running = false;
                default -> System.out.println("Invalid option!");
            }
        }
    }

    private void approveUser(User admin) {
        List<User> pending = userDao.getPendingUser();
        printUserTable("PENDING REGISTRATIONS", pending);
        if (pending.isEmpty()) {
            return;
        }

        while (true) {
            System.out.print("Enter Target User ID to approve (0 to cancel): ");
            String input = sc.nextLine().trim();

            int id;
            try {
                id = Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Invalid input! Please enter a number.");
                continue;
            }

            if (id == 0) {
                System.out.println("Approval cancelled.");
                return;
            }

            User target = pending.stream().filter(u -> u.id() == id).findFirst().orElse(null);
            if (target == null) {
                System.out.println("ID " + id + " is not in the pending list. Try again.");
                continue;
            }

            if (userDao.approveUser(id)) {
                System.out.println("User ID " + id + " has been APPROVED.");
                logDao.logActivity(admin.id(), admin.username(), "USER_APPROVED",
                        "Approved user #" + id + " '" + target.username() + "' (" + target.roles() + ")");
            } else {
                System.out.println("Approval failed.");
            }
            return;
        }
    }

    /** Lets an admin change another user's role and status. Enter 0 at any prompt to cancel. */
    private void updateUser(User currentAdmin) {
        List<User> users = userDao.getAllUsers();
        printUserTable("ALL SYSTEM USERS", users);
        if (users.isEmpty()) {
            return;
        }

        int targetUserId;
        while (true) {
            targetUserId = readIntInput("Enter Target User ID to update (0 to cancel): ");

            if (targetUserId == 0) {
                System.out.println("Update cancelled.");
                return;
            }
            if (targetUserId == currentAdmin.id()) {
                System.out.println("WARNING: Modifying the currently active admin account is restricted.");
                continue;
            }

            final int id = targetUserId;
            if (users.stream().noneMatch(u -> u.id() == id)) {
                System.out.println("ID " + id + " does not exist. Try again.");
                continue;
            }
            break;
        }

        String newRole = readValidRole();
        if (newRole == null) {
            System.out.println("Update cancelled.");
            return;
        }

        String newStatus = readValidStatus();
        if (newStatus == null) {
            System.out.println("Update cancelled.");
            return;
        }

        if (userDao.updateUserRoleAndStatus(targetUserId, newRole, newStatus)) {
            System.out.println("User ID " + targetUserId + " updated: role=" + newRole + ", status=" + newStatus + ".");
            logDao.logActivity(currentAdmin.id(), currentAdmin.username(), "USER_UPDATED",
                    "Set user #" + targetUserId + " to role " + newRole + ", status " + newStatus);
            printUserTable("ALL SYSTEM USERS", userDao.getAllUsers());
        } else {
            System.out.println("Update failed.");
        }
    }

    private int readIntInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = sc.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Invalid input! Please enter a number.");
            }
        }
    }

    private String readValidRole() {
        while (true) {
            System.out.print("Enter new Role " + VALID_ROLES.stream().sorted().toList() + " (0 to cancel): ");
            String input = sc.nextLine().trim().toUpperCase();
            if (input.equals("0")) {
                return null;
            }
            if (VALID_ROLES.contains(input)) {
                return input;
            }
            System.out.println("Invalid role! Choose ADMIN, PHARMACIST, or CASHIER.");
        }
    }

    private String readValidStatus() {
        while (true) {
            System.out.print("Enter new Status [APPROVED, PENDING] (0 to cancel): ");
            String input = sc.nextLine().trim().toUpperCase();
            if (input.equals("0")) {
                return null;
            }
            if (VALID_STATUSES.contains(input)) {
                return input;
            }
            System.out.println("Invalid status! Choose APPROVED or PENDING.");
        }
    }

    private static void printUserTable(String title, List<User> users) {
        String rowFormat = "| %-5s | %-15s | %-12s | %-10s |%n";
        String border = "+-------+-----------------+--------------+------------+";

        System.out.println("\n" + title);
        System.out.println(border);
        System.out.printf(rowFormat, "ID", "Username", "Role", "Status");
        System.out.println(border);

        if (users.isEmpty()) {
            System.out.printf("| %-51s |%n", "No records found.");
        } else {
            for (User u : users) {
                System.out.printf(rowFormat, u.id(), u.username(), u.roles(), u.status());
            }
        }
        System.out.println(border);
    }

    private void displayLogTable(List<ActivityLog> logs, String title) {
        System.out.println("\n==================================================================================================");
        System.out.println("                                   " + title);
        System.out.println("==================================================================================================");
        if (logs.isEmpty()) {
            System.out.println("-> No Audit Logs Found.");
            System.out.println("==================================================================================================");
            return;
        }

        String border = "+-------+----------+--------------------+------------------------------------------+----------------------+";
        System.out.println(border);
        System.out.printf("| %-5s | %-8s | %-18s | %-40s | %-20s |\n", "ID", "User ID", "Username", "Action", "Timestamp");
        System.out.println(border);

        for (ActivityLog log : logs) {
            System.out.printf("| %-5s | %-8s | %-18s | %-40s | %-20s |\n",
                    log.id(), log.user_id(), log.username(), log.actionType(), log.timestamp());
        }
        System.out.println(border);
    }

    static void DisplayMedicineTable(String title, List<Medicine> medicines) {
        String rowFormat = "| %-5s | %-22s | %-14s | %-10s | %-6s | %-10s | %-8s |%n";
        String border = "+-------+------------------------+----------------+------------+--------+------------+----------+";

        System.out.println("\n" + title);
        System.out.println(border);
        System.out.printf(rowFormat, "ID", "Name", "Category", "Price", "Stock", "Expiry", "Status");
        System.out.println(border);

        if (medicines.isEmpty()) {
            System.out.printf("| %-93s |%n", "No medicines found.");
        } else {
            for (Medicine m : medicines) {
                String expiry = m.expiryDate() == null ? "N/A" : m.expiryDate();
                String status = m.isExpired() ? "EXPIRED" : m.status();
                System.out.printf(rowFormat, m.id(), ConsoleInput.trunc(m.name(), 22),
                        ConsoleInput.trunc(m.category(), 14), String.format("%.2f", m.price()), m.stock(),
                        expiry, status);
            }
        }
        System.out.println(border);
    }

    static void DisplayCustomerTable(String title, List<Customer> customers) {
        String rowFormat = "| %-5s | %-22s | %-26s | %-15s | %-8s |%n";
        String border = "+-------+------------------------+----------------------------+-----------------+----------+";

        System.out.println("\n" + title);
        System.out.println(border);
        System.out.printf(rowFormat, "ID", "Name", "Address", "Contact No.", "Status");
        System.out.println(border);

        if (customers.isEmpty()) {
            System.out.printf("| %-88s |%n", "No customers found.");
        } else {
            for (Customer c : customers) {
                System.out.printf(rowFormat, c.id(), ConsoleInput.trunc(c.name(), 22),
                        ConsoleInput.trunc(c.address(), 26), ConsoleInput.trunc(c.contactnumber(), 15));
            }
        }
        System.out.println(border);
    }

    private void viewAuditLogsMenu() {
        boolean viewing = true;
        while (viewing) {
            System.out.println("\n========================================");
            System.out.println("========= SYSTEM AUDIT LOGS ============");
            System.out.println("========================================");
            System.out.println("1. View All System Logs");
            System.out.println("2. Filter Logs by User ID");
            System.out.println("3. Back to Admin Dashboard");

            int choice = readIntInput("Select Option: ");
            switch (choice) {
                case 1 -> displayLogTable(logDao.getAllLogs(), "ALL SYSTEM AUDIT LOGS");
                case 2 -> {
                    int targetUserId = readIntInput("Enter User ID to filter: ");
                    displayLogTable(logDao.getLogsByUserId(targetUserId), "LOGS FOR USER ID: " + targetUserId);
                }
                case 3 -> viewing = false;
                default -> System.out.println("[ERROR] Invalid option.");
            }
        }
    }
}