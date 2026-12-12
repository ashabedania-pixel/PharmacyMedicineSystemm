package com.scc.ui;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Scanner;
final class ConsoleInput {
    private ConsoleInput() { }

    static int readInt(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(sc.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Invalid input! Please enter a whole number.");
            }
        }
    }

    static int readNonNegativeInt(Scanner sc, String prompt) {
        while (true) {
            int value = readInt(sc, prompt);
            if (value >= 0) {
                return value;
            }
            System.out.println("The number cannot be negative.");
        }
    }

    static String readRequired(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = sc.nextLine().trim();
            if (!input.isEmpty()) {
                return input;
            }
            System.out.println("This field cannot be empty.");
        }
    }

    static String readOptional(Scanner sc, String prompt) {
        System.out.print(prompt);
        return sc.nextLine().trim();
    }

    static String readOrKeep(Scanner sc, String prompt, String current) {
        System.out.print(prompt + " [" + current + "] (Enter to keep): ");
        String input = sc.nextLine().trim();
        return input.isEmpty() ? current : input;
    }

    static double readPrice(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            Double value = parsePrice(sc.nextLine().trim());
            if (value != null) {
                return value;
            }
            System.out.println("Invalid price! Enter a number of 0 or more, like 12.50.");
        }
    }

    static double readPriceOrKeep(Scanner sc, String prompt, double current) {
        while (true) {
            System.out.print(prompt + " [" + String.format("%.2f", current) + "] (Enter to keep): ");
            String input = sc.nextLine().trim();
            if (input.isEmpty()) {
                return current;
            }
            Double value = parsePrice(input);
            if (value != null) {
                return value;
            }
            System.out.println("Invalid price! Enter a number of 0 or more, like 12.50.");
        }
    }

    /** Asks for a date and returns it as text in yyyy-MM-dd form. */
    static String readDate(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String date = parseDate(sc.nextLine().trim());
            if (date != null) {
                return date;
            }
            System.out.println("Invalid date! Use the format yyyy-MM-dd (e.g. 2027-06-30).");
        }
    }

    /** Like readDate, but pressing Enter keeps the current value (which may be null = no date). */
    static String readDateOrKeep(Scanner sc, String prompt, String current) {
        while (true) {
            System.out.print(prompt + " [" + (current == null ? "none" : current) + "] (Enter to keep): ");
            String input = sc.nextLine().trim();
            if (input.isEmpty()) {
                return current;
            }
            String date = parseDate(input);
            if (date != null) {
                return date;
            }
            System.out.println("Invalid date! Use the format yyyy-MM-dd (e.g. 2027-06-30).");
        }
    }

    /** Asks for a month and returns it as text in yyyy-MM form. */
    static String readMonth(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return YearMonth.parse(sc.nextLine().trim()).toString();
            } catch (DateTimeParseException e) {
                System.out.println("Invalid month! Use the format yyyy-MM (e.g. 2026-12).");
            }
        }
    }

    static boolean confirm(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt + " (y/n): ");
            String input = sc.nextLine().trim().toLowerCase();
            if (input.equals("y") || input.equals("yes")) {
                return true;
            }
            if (input.equals("n") || input.equals("no")) {
                return false;
            }
            System.out.println("Please type y or n.");
        }
    }

    /** Shortens text so it fits a table column. */
    static String trunc(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max - 2) + "..";
    }

    private static Double parsePrice(String input) {
        try {
            double value = Double.parseDouble(input);
            if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) {
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String parseDate(String input) {
        try {
            return LocalDate.parse(input).toString();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}