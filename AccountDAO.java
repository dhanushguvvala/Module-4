import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object: ALL SQL lives here.
 * Every query uses PreparedStatement (prevents SQL injection) and
 * try-with-resources (connections are always closed).
 */
public class AccountDAO {

    // ================= CRUD =================

    /** CREATE */
    public int createAccount(String name, BigDecimal opening) throws SQLException, BankException {
        if (opening.signum() < 0) throw new BankException("Opening balance cannot be negative.");
        String sql = "INSERT INTO accounts (holder_name, balance) VALUES (?, 0)";
        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, name);
                ps.executeUpdate();
                int id;
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    id = keys.getInt(1);
                }
                if (opening.signum() > 0) {
                    applyChange(con, id, opening, "DEPOSIT");
                }
                con.commit();
                return id;
            } catch (SQLException | BankException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /** READ (one) */
    public Account findById(int id) throws SQLException {
        String sql = "SELECT account_id, holder_name, balance FROM accounts WHERE account_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Account(rs.getInt(1), rs.getString(2), rs.getBigDecimal(3));
                }
                return null;
            }
        }
    }

    /** READ (all) */
    public List<Account> findAll() throws SQLException {
        String sql = "SELECT account_id, holder_name, balance FROM accounts ORDER BY account_id";
        List<Account> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Account(rs.getInt(1), rs.getString(2), rs.getBigDecimal(3)));
            }
        }
        return list;
    }

    /** UPDATE */
    public boolean updateName(int id, String newName) throws SQLException {
        String sql = "UPDATE accounts SET holder_name = ? WHERE account_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, newName);
            ps.setInt(2, id);
            return ps.executeUpdate() > 0;
        }
    }

    /** DELETE (its transactions are removed automatically by ON DELETE CASCADE) */
    public boolean deleteAccount(int id) throws SQLException {
        String sql = "DELETE FROM accounts WHERE account_id = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    // ================= TRANSACTION LOGIC =================

    public void deposit(int id, BigDecimal amount) throws SQLException, BankException {
        requirePositive(amount);
        runInTransaction(con -> applyChange(con, id, amount, "DEPOSIT"));
    }

    public void withdraw(int id, BigDecimal amount) throws SQLException, BankException {
        requirePositive(amount);
        runInTransaction(con -> applyChange(con, id, amount.negate(), "WITHDRAWAL"));
    }

    /** Money moves out of one account and into another: both succeed or both are undone. */
    public void transfer(int fromId, int toId, BigDecimal amount) throws SQLException, BankException {
        requirePositive(amount);
        if (fromId == toId) throw new BankException("Cannot transfer to the same account.");
        runInTransaction(con -> {
            lockBoth(con, fromId, toId);
            applyChange(con, fromId, amount.negate(), "TRANSFER_OUT");
            applyChange(con, toId, amount, "TRANSFER_IN");
        });
    }

    /** Transaction history (READ from second table). */
    public List<String> history(int id) throws SQLException {
        String sql = "SELECT txn_time, type, amount, balance_after FROM transactions "
                   + "WHERE account_id = ? ORDER BY txn_id";
        List<String> rows = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(String.format("%-19s | %-12s | %12.2f | %12.2f",
                            rs.getTimestamp(1).toString().substring(0, 19),
                            rs.getString(2), rs.getBigDecimal(3), rs.getBigDecimal(4)));
                }
            }
        }
        return rows;
    }

    // ================= helpers =================

    private interface TxWork {
        void run(Connection con) throws SQLException, BankException;
    }

    /** Begin -> work -> commit, or rollback on ANY failure. */
    private void runInTransaction(TxWork work) throws SQLException, BankException {
        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                work.run(con);
                con.commit();
            } catch (SQLException | BankException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /** Lock both rows in a fixed order (lowest id first) so two transfers cannot deadlock. */
    private void lockBoth(Connection con, int a, int b) throws SQLException, BankException {
        String sql = "SELECT account_id FROM accounts WHERE account_id IN (?, ?) "
                   + "ORDER BY account_id FOR UPDATE";
        int found = 0;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, a);
            ps.setInt(2, b);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) found++;
            }
        }
        if (found != 2) throw new BankException("One or both accounts do not exist.");
    }

    /** Changes the balance by delta (+/-) and records it. Row is locked with FOR UPDATE. */
    private void applyChange(Connection con, int id, BigDecimal delta, String type)
            throws SQLException, BankException {
        BigDecimal current;
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT balance FROM accounts WHERE account_id = ? FOR UPDATE")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new BankException("Account " + id + " not found.");
                current = rs.getBigDecimal(1);
            }
        }
        BigDecimal updated = current.add(delta);
        if (updated.signum() < 0) {
            throw new BankException("Insufficient funds. Available balance: " + current);
        }
        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE accounts SET balance = ? WHERE account_id = ?")) {
            ps.setBigDecimal(1, updated);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO transactions (account_id, type, amount, balance_after) VALUES (?, ?, ?, ?)")) {
            ps.setInt(1, id);
            ps.setString(2, type);
            ps.setBigDecimal(3, delta.abs());
            ps.setBigDecimal(4, updated);
            ps.executeUpdate();
        }
    }

    private void requirePositive(BigDecimal amount) throws BankException {
        if (amount.signum() <= 0) throw new BankException("Amount must be greater than zero.");
    }
}
