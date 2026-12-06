import java.math.BigDecimal;

public class Account {
    private final int id;
    private final String holderName;
    private final BigDecimal balance;

    public Account(int id, String holderName, BigDecimal balance) {
        this.id = id;
        this.holderName = holderName;
        this.balance = balance;
    }

    public int getId() { return id; }
    public String getHolderName() { return holderName; }
    public BigDecimal getBalance() { return balance; }

    @Override
    public String toString() {
        return String.format("| %-6d | %-25s | %12.2f |", id, holderName, balance);
    }
}
