import java.io.*;
import java.security.*;

public class Reply implements Serializable {
    private static final long serialVersionUID = 1L;
    
    public String clientId;
    public long timestamp;
    public String result;
    public int replicaId;
    public int viewNumber;
    public long sequenceNumber;
    public byte[] signature;
    
    public Reply(String clientId, String result, int replicaId, int viewNumber, long sequenceNumber) {
        this.clientId = clientId;
        this.result = result;
        this.replicaId = replicaId;
        this.viewNumber = viewNumber;
        this.sequenceNumber = sequenceNumber;
        this.timestamp = System.currentTimeMillis();
    }
    
    public void sign(PrivateKey privateKey) throws Exception {
        String data = clientId + "|" + result + "|" + replicaId + "|" + viewNumber + "|" + sequenceNumber;
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privateKey);
        sig.update(data.getBytes());
        this.signature = sig.sign();
    }
    
    public boolean verify(PublicKey publicKey) throws Exception {
        if (signature == null) return false;
        
        String data = clientId + "|" + result + "|" + replicaId + "|" + viewNumber + "|" + sequenceNumber;
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initVerify(publicKey);
        sig.update(data.getBytes());
        return sig.verify(signature);
    }
    
    public static Reply deserialize(byte[] data) throws IOException, ClassNotFoundException {
        try (ByteArrayInputStream bis = new ByteArrayInputStream(data);
             ObjectInputStream ois = new ObjectInputStream(bis)) {
            return (Reply) ois.readObject();
        }
    }
    
    public byte[] serialize() throws IOException {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(this);
            return bos.toByteArray();
        }
    }
    
    @Override
    public String toString() {
        return String.format("Reply{client=%s, result=%s, replica=%d, view=%d, seq=%d}", 
                           clientId, result, replicaId, viewNumber, sequenceNumber);
    }
}