import java.security.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Config {
    public static final int N = 4; // Total replicas
    public static final int F = 1; // Maximum faulty replicas (N >= 3F + 1)
    
    // Network configuration
    public static final int BASE_PORT = 9000;
    public static final int CLIENT_MANAGER_PORT = 9100;
    
    // PBFT timeouts
    public static final int VIEW_TIMEOUT = 10000; // 10 seconds
    public static final int REQUEST_TIMEOUT = 5000; // 5 seconds
    
    // Cryptographic keys
    public static Map<Integer, KeyPair> replicaKeys = new ConcurrentHashMap<>();
    public static KeyPair clientManagerKey;
    
    // Track live replicas
    public static Set<Integer> live = ConcurrentHashMap.newKeySet();
    
    public static void initKeys() throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        
        // Generate keys for replicas
        for (int i = 0; i < N; i++) {
            replicaKeys.put(i, keyGen.generateKeyPair());
        }
        
        // Generate key for client manager
        clientManagerKey = keyGen.generateKeyPair();
        
        System.out.println("✅ Cryptographic keys initialized for " + N + " replicas");
    }
    
    public static int getReplicaPort(int replicaId) {
        return BASE_PORT + replicaId;
    }
    
    public static PublicKey getReplicaPublicKey(int replicaId) {
        return replicaKeys.get(replicaId).getPublic();
    }
    
    public static PrivateKey getReplicaPrivateKey(int replicaId) {
        return replicaKeys.get(replicaId).getPrivate();
    }
}