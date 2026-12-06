/** Business-rule error (bad amount, insufficient funds, account not found). */
public class BankException extends Exception {
    public BankException(String message) {
        super(message);
    }
}
