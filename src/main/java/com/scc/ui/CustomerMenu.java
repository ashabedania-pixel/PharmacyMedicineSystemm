package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.CustomerDao;
import com.scc.model.Customer;
import com.scc.model.User;
import java.util.List;
import java.util.Scanner;

public class CustomerMenu {
    private CustomerDao customerDao;
    private ActivityLogDao logDao;
    private Scanner sc;

    public CustomerMenu(CustomerDao customerDao, ActivityLogDao logDao, Scanner sc) {
        this.customerDao = customerDao;
        this.logDao = logDao;
        this.sc = sc;
    }

    public void show(User user) {
        boolean running = true;
        while (running) {
            System.out.println("\n===== CUSTOMER RECORDS =====");
            System.out.println("1. View All Customers");
            System.out.println("2. Search Customers");
            System.out.println("3. Register New Customer");
            System.out.println("4. Update Customer Details");
            System.out.println("0. Back");
            System.out.print("Select an Option: ");

            switch (sc.nextLine().trim()) {
                case "1" -> viewAllCustomers();
                case "2" -> search();
                case "3" -> register(user);
                case "4" -> update(user);
                case "0" -> running = false;
                default -> System.out.println("Invalid option!");
            }
        }
    }

    public void search() {
        String keyword = ConsoleInput.readRequired(sc, "Enter customer name or contact number to search: ");
        DisplayCustomerTable(customerDao.searchCustomers(keyword), "SEARCH RESULTS FOR \"" + keyword + "\"");
    }

    public void register(User user) {
        String name = ConsoleInput.readRequired(sc, "Customer Name (0 to cancel): ");
        if (name.equals("0")) {
            System.out.println("Registration cancelled.");
            return;
        }
        String address = ConsoleInput.readOptional(sc, "Address (optional): ");
        String contact = ConsoleInput.readOptional(sc, "Contact Number (optional): ");

        int id = customerDao.addCustomer(name, address, contact);
        if (id == -1) {
            System.out.println("Registration failed.");
            return;
        }
        System.out.println("Customer registered with ID " + id + ".");
        logDao.logActivity(user.id(), user.username(), "CUSTOMER_REGISTERED",
                "Registered customer #" + id + " '" + name + "'");
    }

    private void update(User user) {
        Customer c = pickCustomer("Enter Customer ID to update (0 to cancel): ");
        if (c == null) {
            System.out.println("Update cancelled.");
            return;
        }

        System.out.println("Press Enter on any field to keep its current value.");
        String name = ConsoleInput.readOrKeep(sc, "Name", c.name());
        String address = ConsoleInput.readOrKeep(sc, "Address", c.address());
        String contact = ConsoleInput.readOrKeep(sc, "Contact Number", c.contactnumber());

        if (customerDao.updateCustomer(c.id(), name, address, contact)) {
            System.out.println("Customer ID " + c.id() + " updated.");
            logDao.logActivity(user.id(), user.username(), "CUSTOMER_UPDATED",
                    "Updated customer #" + c.id() + " '" + name + "'");
        } else {
            System.out.println("Update failed.");
        }
    }

    static void DisplayCustomerTable(List<Customer> customers, String title) {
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
                System.out.printf(rowFormat,
                        c.id(),
                        ConsoleInput.trunc(c.name(), 22),
                        ConsoleInput.trunc(c.address(), 26),
                        ConsoleInput.trunc(c.contactnumber(), 15));
            }
        }
        System.out.println(border);
    }

    private void viewAllCustomers() {
        DisplayCustomerTable(customerDao.getAllCustomers(), "CUSTOMER LISTS");
    }

    private Customer pickCustomer(String prompt) {
        List<Customer> all = customerDao.getAllCustomers();
        DisplayCustomerTable(all, "SELECT CUSTOMER");
        if (all.isEmpty()) {
            return null;
        }
        while (true) {
            int id = ConsoleInput.readInt(sc, prompt);
            if (id == 0) {
                return null;
            }
            Customer c = customerDao.getCustomerById(id);
            if (c != null) {
                return c;
            }
            System.out.println("ID " + id + " does not exist. Try again.");
        }
    }
}