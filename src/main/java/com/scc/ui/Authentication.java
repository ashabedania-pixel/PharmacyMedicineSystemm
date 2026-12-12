package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.CustomerDao;
import com.scc.dao.UserDao;
import com.scc.model.User;

import java.util.Scanner;

public class Authentication {
    private final UserDao userDao;
    private final ActivityLogDao logDao;
    private final Scanner sc;

    public Authentication(UserDao userDao, ActivityLogDao logDao, Scanner sc) {
        this.userDao = userDao;
        this.logDao = logDao;
        this.sc = sc;
    }

    public void start() {
        boolean running = true;
        while (running) {
            System.out.println("================================");
            System.out.println(" PHARMACY MEDICINE SALES SYSTEM ");
            System.out.println("================================");
            System.out.println("1. Login");
            System.out.println("2. Register");
            System.out.println("3. Exit");
            System.out.print("Select an Option: ");

            switch (sc.nextLine().trim()) {
                case "1" -> login();
                case "2" -> register();
                case "3" -> {
                    System.out.println("Goodbye!");
                    running = false;
                }
                default -> System.out.println("Invalid option!");
            }
        }
    }

    private void register() {
        System.out.print("Enter new Username: ");
        String user = sc.nextLine().trim();
        System.out.print("Enter Password: ");
        String pass = sc.nextLine();

        if (user.isEmpty() || pass.isEmpty()) {
            System.out.println("Username and password cannot be empty!");
            return;
        }

        System.out.print("Select Role [1] Admin [2] Pharmacist [3] Cashier : ");
        String role = switch (sc.nextLine().trim()) {
            case "1" -> "ADMIN";
            case "2" -> "PHARMACIST";
            case "3" -> "CASHIER";
            default -> null;
        };

        if (role == null) {
            System.out.println("Invalid Role Selection!");
            return;
        }
        userDao.registerUser(user, pass, role);
    }

        private void login() {
            System.out.print("Enter Username: ");
            String username = sc.nextLine();
            System.out.print("Enter Password: ");
            String password = sc.nextLine();

            User user = userDao.login(username, password);

            if (user == null) {
                System.out.println("Invalid username or password.");
                return;
            }
            if (!user.status().equals("APPROVED")) {
                System.out.println("Your account is " + user.status() + ". Please wait for an admin to approve it.");
                return;
            }

            logDao.logActivity(user.id(), user.username(), "USER_LOGIN", "User logged in");
            System.out.println(" > Welcome " + user.username() + " | ROLE: " + user.roles());

            switch (user.roles()) {
                case "ADMIN" -> new AdminMenu(userDao, logDao, sc, new CustomerMenu(new CustomerDao(), logDao, sc), new SalesMenu(logDao, sc)).show(user);
                case "CASHIER" -> new CashierMenu(userDao, logDao, sc).show(user);
                case "PHARMACIST" -> new PharmacistMenu(userDao, logDao, sc).show(user);
                default -> System.out.println("Account roles not found!");
            }

            logDao.logActivity(user.id(), user.username(), "USER_LOGOUT", "User logged out");
        }
    }