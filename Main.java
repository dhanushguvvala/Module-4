import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

public class Main {
    private static final Scanner sc = new Scanner(System.in);
    private static final AccountDAO dao = new AccountDAO();

    public static void main(String[] args) {
        int choice;
        do {
            System.out.println("\n===== JAVA + MYSQL BANKING SYSTEM =====");
            System.out.println("1. Create Account");
            System.out.println("2. View All Accounts");
            System.out.println("3. View One Account");
            System.out.println("4. Update Account Holder Name");
            System.out.println("5. Delete Account");
            System.out.println("6. Deposit");
            System.out.println("7. Withdraw");
            System.out.println("8. Transfer");
            System.out.println("9. Transaction History");
            System.out.println("0. Exit");
            choice = readInt("Enter your choice: ");
            try {
                switch (choice) {
                    case 1 -> create();
                    case 2 -> viewAll();
                    case 3 -> viewOne();
                    case 4 -> update();
                    case 5 -> delete();
                    case 6 -> { int id = readInt("Account ID: ");
                                dao.deposit(id, readMoney("Amount: "));
                                System.out.println("Deposit successful."); }
                    case 7 -> { int id = readInt("Account ID: ");
                                dao.withdraw(id, readMoney("Amount: "));
                                System.out.println("Withdrawal successful."); }
                    case 8 -> { int from = readInt("From account ID: ");
                                int to = readInt("To account ID: ");
                                dao.transfer(from, to, readMoney("Amount: "));
                                System.out.println("Transfer successful."); }
                    case 9 -> history();
                    case 0 -> System.out.println("Goodbye!");
                    default -> System.out.println("Invalid choice.");
                }
            } catch (BankException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (SQLException e) {
                // Show a safe message to the user; details go to the console log only.
                System.out.println("Database error. Please check your connection and try again.");
                System.err.println("[DEBUG] " + e.getMessage());
            }
        } while (choice != 0);
    }

    private static void create() throws SQLException, BankException {
        String name = readString("Holder name: ");
        BigDecimal opening = readMoney("Opening balance: ");
        int id = dao.createAccount(name, opening);
        System.out.println("Account created. Your account ID is " + id);
    }

    private static void viewAll() throws SQLException {
        List<Account> list = dao.findAll();
        if (list.isEmpty()) { System.out.println("No accounts found."); return; }
        printHeader();
        list.forEach(System.out::println);
        System.out.println("+--------+---------------------------+--------------+");
    }

    private static void viewOne() throws SQLException {
        Account a = dao.findById(readInt("Account ID: "));
        if (a == null) { System.out.println("Account not found."); return; }
        printHeader();
        System.out.println(a);
        System.out.println("+--------+---------------------------+--------------+");
    }

    private static void update() throws SQLException {
        int id = readInt("Account ID: ");
        boolean ok = dao.updateName(id, readString("New holder name: "));
        System.out.println(ok ? "Updated." : "Account not found.");
    }

    private static void delete() throws SQLException {
        int id = readInt("Account ID to delete: ");
        System.out.print("Type YES to confirm: ");
        if (!sc.nextLine().trim().equals("YES")) { System.out.println("Cancelled."); return; }
        System.out.println(dao.deleteAccount(id) ? "Account deleted." : "Account not found.");
    }

    private static void history() throws SQLException {
        int id = readInt("Account ID: ");
        List<String> rows = dao.history(id);
        if (rows.isEmpty()) { System.out.println("No transactions found."); return; }
        System.out.printf("%-19s | %-12s | %12s | %12s%n", "Date & Time", "Type", "Amount", "Balance");
        System.out.println("-".repeat(63));
        rows.forEach(System.out::println);
    }

    private static void printHeader() {
        System.out.println("+--------+---------------------------+--------------+");
        System.out.printf("| %-6s | %-25s | %12s |%n", "ID", "Holder Name", "Balance");
        System.out.println("+--------+---------------------------+--------------+");
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try { return Integer.parseInt(sc.nextLine().trim()); }
            catch (NumberFormatException e) { System.out.println("Enter a valid whole number."); }
        }
    }

    private static BigDecimal readMoney(String prompt) {
        while (true) {
            System.out.print(prompt);
            try { return new BigDecimal(sc.nextLine().trim()).setScale(2, java.math.RoundingMode.HALF_UP); }
            catch (NumberFormatException e) { System.out.println("Enter a valid amount."); }
        }
    }

    private static String readString(String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = sc.nextLine().trim();
            if (!s.isEmpty()) return s;
            System.out.println("This field cannot be empty.");
        }
    }
}
