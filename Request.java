import java.io.*;
import java.security.*;
import java.util.*;

public class Request implements Serializable {
    private static final long serialVersionUID = 1L;
    
    public enum Operation {
        TRANSFER, BALANCE_QUERY
    }
    
    public String clientId;
    public Operation operation;
    public String fromAccount;
    public String toAccount;
    public int amount;
    public long timestamp;
    public String digest;
    
    public Request(String clientId, Operation operation, String fromAccount, 
                  String toAccount, int amount) {
        this.clientId = clientId;
        this.operation = operation;
        this.fromAccount = fromAccount;
        this.toAccount = toAccount;
        this.amount = amount;
        this.timestamp = System.currentTimeMillis();
        this.digest = calculateDigest();
    }
    
    private String calculateDigest() {
        try {
            String data = clientId + "|" + operation + "|" + fromAccount + "|" + 
                         toAccount + "|" + amount + "|" + timestamp;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(data.getBytes());
            return bytesToHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
    
    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
    
    public static Request createTransfer(String fromAccount, String toAccount, int amount, int clientId) {
        return new Request("client_" + clientId, Operation.TRANSFER, fromAccount, toAccount, amount);
    }
    
    public static Request createBalanceQuery(String account, int clientId) {
        return new Request("client_" + clientId, Operation.BALANCE_QUERY, account, null, 0);
    }
    
    public static String getClientIdFromNumber(int clientNumber) {
        return "client_" + clientNumber;
    }
    
    @Override
    public String toString() {
        return String.format("Request{client=%s, op=%s, from=%s, to=%s, amount=%d}", 
                           clientId, operation, fromAccount, toAccount, amount);
    }
}