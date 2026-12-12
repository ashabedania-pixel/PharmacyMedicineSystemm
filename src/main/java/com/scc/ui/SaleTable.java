package com.scc.ui;

import com.scc.model.SaleReceipt;
import com.scc.model.SaleRecord;

import java.util.List;

/** Shared console output for sales: the sales table and the printed official receipt. */
final class SaleTable {
    private SaleTable() { }

    static void print(String title, List<SaleRecord> sales) {
        String rowFormat = "| %-5s | %-19s | %-10s | %-18s | %-18s | %-4s | %-10s | %-10s | %-8s |%n";
        String border = "+-------+---------------------+------------+--------------------+--------------------+------+------------+------------+----------+";

        System.out.println("\n" + title);
        System.out.println(border);
        System.out.printf(rowFormat, "ID", "Date", "Cashier", "Customer", "Medicine", "Qty", "Unit Price", "Total", "Status");
        System.out.println(border);

        if (sales.isEmpty()) {
            System.out.printf("| %-126s |%n", "No sales found.");
        } else {
            for (SaleRecord s : sales) {
                System.out.printf(rowFormat, s.id(), s.saleDate(), ConsoleInput.trunc(s.cashierName(), 10),
                        ConsoleInput.trunc(s.customerName(), 18), ConsoleInput.trunc(s.medicineName(), 18),
                        s.quantity(), String.format("%.2f", s.unitPrice()), String.format("%.2f", s.total()),
                        s.status());
            }
        }
        System.out.println(border);
    }

    static void printReceipt(SaleReceipt r, String cashierName) {
        String line = "==========================================";
        String dash = "------------------------------------------";

        System.out.println("\n" + line);
        System.out.println("        PHARMACY MEDICINE SALES SYSTEM");
        System.out.println("              OFFICIAL RECEIPT");
        System.out.println(line);
        System.out.printf("Receipt No. : %06d%n", r.saleId());
        System.out.println("Date        : " + r.saleDate());
        System.out.println("Cashier     : " + cashierName);
        System.out.println("Customer    : " + r.customerName());
        System.out.println(dash);
        System.out.println("Medicine    : " + r.medicineName());
        System.out.println("Quantity    : " + r.quantity());
        System.out.printf("Unit Price  : %.2f%n", r.unitPrice());
        System.out.println(dash);
        System.out.printf("TOTAL       : %.2f%n", r.total());
        System.out.println(line);
        System.out.println("      Thank you! Get well soon.");
        System.out.println(line);
    }
}