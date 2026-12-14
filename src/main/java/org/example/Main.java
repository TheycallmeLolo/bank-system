package org.example;

import java.sql.SQLException;
import java.util.InputMismatchException;
import java.util.Scanner;

public class Main {

    static class MaxAttemptsExceededException extends RuntimeException {
        MaxAttemptsExceededException(String message) {
            super(message);
        }
    }

    // Authenticate user against the database with up to 3 attempts
    static int authenticate(BankDAO bankDAO, Scanner scanner) throws SQLException {
        int maxAttempts = 3;
        int attempts = 0;

        while (attempts < maxAttempts) {
            try {
                System.out.print("Enter Your Account ID: ");
                int id = scanner.nextInt();

                System.out.print("Enter Your Password: ");
                String pass = scanner.next();

                if (bankDAO.checkLogin(id, pass)) {
                    return id;
                }

                attempts++;
                int remaining = maxAttempts - attempts;
                if (remaining > 0) {
                    System.out.println("\nLogin failed! The error might be in your Account ID or Password.");
                    System.out.println("Please try again. Remaining attempts: " + remaining + "\n");
                }

            } catch (InputMismatchException e) {
                scanner.nextLine();
                attempts++;
                int remaining = maxAttempts - attempts;
                if (remaining > 0) {
                    System.out.println("\nInvalid input! Account ID must be numbers only.");
                    System.out.println("Please try again. Remaining attempts: " + remaining + "\n");
                }
            }
        }

        throw new MaxAttemptsExceededException(
                "\nMaximum login attempts (3) exceeded! Please review your credentials first or contact the bank for assistance."
        );
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        BankDAO bankDAO = new BankDAO();
        boolean running = true;

        while (running) {
            System.out.println("\n=== BANKING SYSTEM (SQL SERVER) ===");
            System.out.println("1. Create New Account");
            System.out.println("2. Deposit");
            System.out.println("3. Withdraw");
            System.out.println("4. Transfer Money");
            System.out.println("5. Account Details");
            System.out.println("6. View Operation History (Last 10)");
            System.out.println("7. Exit");
            System.out.print("Your choice: ");

            try {
                int choice = scanner.nextInt();
                scanner.nextLine();

                switch (choice) {
                    case 1:
                        System.out.print("Enter Full Name: ");
                        String name = scanner.nextLine();

                        System.out.print("Create Password: ");
                        String pass = scanner.next();

                        System.out.print("Enter Initial Balance: ");
                        long balance = scanner.nextLong();

                        int generatedId = bankDAO.createAccount(name, pass, balance);
                        System.out.println("\nAccount created successfully!");
                        System.out.println(">>> Your Assigned Account ID is: " + generatedId + " <<<");
                        break;

                    case 2:
                        int depositId = authenticate(bankDAO, scanner);
                        System.out.print("Enter amount to Deposit: ");
                        long depAmount = scanner.nextLong();
                        bankDAO.deposit(depositId, depAmount);
                        break;

                    case 3:
                        int withdrawId = authenticate(bankDAO, scanner);
                        System.out.print("Enter amount to Withdraw: ");
                        long withAmount = scanner.nextLong();
                        bankDAO.withdraw(withdrawId, withAmount);
                        break;

                    case 4:
                        int senderId = authenticate(bankDAO, scanner);
                        System.out.print("Enter Recipient Account ID: ");
                        int recipientId = scanner.nextInt();
                        System.out.print("Enter amount to Transfer: ");
                        long transAmount = scanner.nextLong();
                        bankDAO.transfer(senderId, recipientId, transAmount);
                        break;

                    case 5:
                        int detailsId = authenticate(bankDAO, scanner);
                        bankDAO.showAccountDetails(detailsId);
                        break;

                    case 6:
                        int historyId = authenticate(bankDAO, scanner);
                        bankDAO.showHistory(historyId);
                        break;

                    case 7:
                        running = false;
                        System.out.println("Thank you for banking with us. Goodbye!");
                        break;

                    default:
                        System.out.println("Invalid choice. Please select 1 to 7.");
                }
            } catch (MaxAttemptsExceededException e) {
                System.out.println(e.getMessage());
                running = false;
            } catch (InputMismatchException e) {
                System.out.println("Input Error: Please enter valid numbers!");
                scanner.nextLine();
            } catch (IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (SQLException e) {
                System.out.println("Database Connection Error: " + e.getMessage());
            }
        }
        scanner.close();
    }
}